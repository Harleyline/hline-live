package com.hlinetv.iptv.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.hlinetv.iptv.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val current: String) : UpdateState
    data class Available(
        val latestVersion: String,
        val apkUrl: String,
        val releaseNotes: String = "",
    ) : UpdateState
    data class Downloading(val latestVersion: String, val progress: Int) : UpdateState
    data class Error(val message: String) : UpdateState
}

/**
 * HLine LIVE 在线检查更新与 APK 下载安装器（对齐 HLine Home 体验）。
 * 检测 GitHub 仓库 `Harleyline/hline-live` 最新 Release 版本与 APK 下载地址。
 */
object AppUpdater {
    private const val REPO = "Harleyline/hline-live"
    private const val RELEASE_API = "https://api.github.com/repos/$REPO/releases/latest"
    private const val VERSION_TXT_URL = "https://github.com/$REPO/releases/latest/download/version.txt"
    private const val FALLBACK_APK_URL = "https://github.com/$REPO/releases/latest/download/HLine-LIVE.apk"

    val currentVersion: String = BuildConfig.VERSION_NAME

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state

    fun checkForUpdate() {
        if (_state.value is UpdateState.Checking || _state.value is UpdateState.Downloading) return
        _state.value = UpdateState.Checking
        scope.launch {
            try {
                // 1. 优先查询 GitHub Releases API（可同时获取版本号、APK 资产地址与更新说明）
                val apiResult = runCatching { fetchFromReleasesApi() }.getOrNull()
                val latestVer: String?
                val apkUrl: String
                val notes: String

                if (apiResult != null) {
                    latestVer = apiResult.first
                    apkUrl = apiResult.second
                    notes = apiResult.third
                } else {
                    // 2. 兜底读取 releases/latest/download/version.txt
                    val txt = fetchText(VERSION_TXT_URL)?.trim()?.removePrefix("v")?.removePrefix("V")
                    latestVer = txt?.takeIf { it.matches(Regex("\\d+(\\.\\d+)*")) }
                    apkUrl = FALLBACK_APK_URL
                    notes = ""
                }

                if (latestVer == null) {
                    _state.value = UpdateState.UpToDate(currentVersion)
                    return@launch
                }

                if (isNewer(latestVer, currentVersion)) {
                    _state.value = UpdateState.Available(
                        latestVersion = latestVer,
                        apkUrl = apkUrl,
                        releaseNotes = notes,
                    )
                } else {
                    _state.value = UpdateState.UpToDate(currentVersion)
                }
            } catch (t: Throwable) {
                _state.value = UpdateState.Error(t.message ?: "Network error")
            }
        }
    }

    fun downloadAndInstall(context: Context, available: UpdateState.Available) {
        if (_state.value is UpdateState.Downloading) return
        _state.value = UpdateState.Downloading(available.latestVersion, 0)
        scope.launch {
            try {
                val req = Request.Builder()
                    .url(available.apkUrl)
                    .header("User-Agent", "HLine-LIVE/$currentVersion")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                    val body = resp.body ?: throw IllegalStateException("Empty APK body")
                    val total = body.contentLength()
                    val outDir = context.externalCacheDir ?: context.cacheDir
                    val outFile = File(outDir, "hline-live-update.apk")
                    if (outFile.exists()) outFile.delete()

                    body.byteStream().use { input ->
                        FileOutputStream(outFile).use { output ->
                            val buf = ByteArray(16 * 1024)
                            var readSum = 0L
                            var lastPct = -1
                            while (true) {
                                val n = input.read(buf)
                                if (n <= 0) break
                                output.write(buf, 0, n)
                                readSum += n
                                if (total > 0) {
                                    val pct = ((readSum * 100) / total).toInt().coerceIn(0, 100)
                                    if (pct != lastPct) {
                                        lastPct = pct
                                        _state.value = UpdateState.Downloading(available.latestVersion, pct)
                                    }
                                }
                            }
                        }
                    }

                    launchInstaller(context, outFile)
                    _state.value = available
                }
            } catch (t: Throwable) {
                _state.value = UpdateState.Error(t.message ?: "Download failed")
            }
        }
    }

    private fun launchInstaller(context: Context, apkFile: File) {
        val uri: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        } else {
            Uri.fromFile(apkFile)
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }

    private fun fetchFromReleasesApi(): Triple<String, String, String>? {
        val body = fetchText(RELEASE_API) ?: return null
        val json = JSONObject(body)
        val tag = json.optString("tag_name").trim().removePrefix("v").removePrefix("V")
        if (!tag.matches(Regex("\\d+(\\.\\d+)*"))) return null
        var apkUrl = FALLBACK_APK_URL
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                val name = a.optString("name")
                val dl = a.optString("browser_download_url")
                if (name.endsWith(".apk", ignoreCase = true) && dl.startsWith("http")) {
                    apkUrl = dl
                    break
                }
            }
        }
        val notes = json.optString("body").trim().take(240)
        return Triple(tag, apkUrl, notes)
    }

    private fun fetchText(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "HLine-LIVE/$currentVersion")
            .header("Accept", "application/vnd.github+json")
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.string()
        }
    }

    internal fun isNewer(candidate: String, current: String): Boolean {
        val a = candidate.split('.').map { it.toIntOrNull() ?: 0 }
        val b = current.split('.').map { it.toIntOrNull() ?: 0 }
        val len = maxOf(a.size, b.size)
        for (i in 0 until len) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av > bv
        }
        return false
    }
}
