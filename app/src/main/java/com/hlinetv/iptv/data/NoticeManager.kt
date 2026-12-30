package com.hlinetv.iptv.data

import androidx.compose.runtime.Immutable
import com.hlinetv.iptv.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

@Immutable
data class SystemNotice(
    val badge: String,
    val title: String,
    val body: String,
)

/**
 * 远程系统公告/消息管理：
 * 默认展示版本迭代动态，启动后静默拉取 GitHub 上的 `live-notice.json`，
 * 后续可随时远程推送系统更新说明、直播源维护通知或运营卡片，无需重新打包。
 */
object NoticeManager {
    private const val NOTICE_URL =
        "https://raw.githubusercontent.com/Harleyline/hline-home/main/live-notice.json"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var fetched = false

    private val defaultNotice = SystemNotice(
        badge = "系统公告",
        title = "HLine LIVE v${BuildConfig.VERSION_NAME} 焕新升级",
        body = "全新 TiviMate 蓝灰三阶层级与丝滑交互、中国区大区分类、多画面同屏与睡眠定时已就绪。",
    )

    private val _notice = MutableStateFlow(defaultNotice)
    val notice: StateFlow<SystemNotice> = _notice

    fun fetchIfNeeded() {
        if (fetched) return
        fetched = true
        scope.launch {
            runCatching {
                val raw = Downloader.getText(NOTICE_URL)
                val obj = JSONObject(raw)
                val title = obj.optString("title").trim()
                val body = obj.optString("body").trim()
                val badge = obj.optString("badge").trim().ifBlank { "系统公告" }
                if (title.isNotBlank() && body.isNotBlank()) {
                    _notice.value = SystemNotice(badge = badge, title = title, body = body)
                }
            }
        }
    }
}
