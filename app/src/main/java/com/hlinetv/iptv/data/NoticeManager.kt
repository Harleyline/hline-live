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
    /** 卡片点缀色类型：movie（暖金）/ news（湖青）/ sport（翠绿）/ notice（冰蓝） */
    val tone: String = "notice",
    /** 可选关联频道名（预留用于后续一键直达对应频道） */
    val channel: String? = null,
)

/**
 * 远程资讯中心与系统公告管理：
 * - 优先通过国内直连 fastly.jsdelivr.net 拉取 `live-notice.json`，失败自动回退 GitHub 源站；
 * - 支持多卡片自动轮播（今晚电影 / 今日热点 / 系统公告），并完全向下兼容旧版单条 JSON 格式。
 */
object NoticeManager {
    private val NOTICE_URLS = listOf(
        "https://fastly.jsdelivr.net/gh/Harleyline/hline-home@main/live-notice.json",
        "https://raw.githubusercontent.com/Harleyline/hline-home/main/live-notice.json",
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var fetched = false

    private val defaultCards = listOf(
        SystemNotice(
            badge = "今晚电影",
            tone = "movie",
            channel = "CCTV-6 电影",
            title = "CCTV-6 电影频道晚间精选",
            body = "锁定 CCTV-6 电影频道黄金档与深夜影院，高清直连无广告，精彩大片每日轮播。",
        ),
        SystemNotice(
            badge = "系统公告",
            tone = "notice",
            title = "HLine LIVE v${BuildConfig.VERSION_NAME} 焕新升级",
            body = "全新 TiviMate 蓝灰三阶层级、中国区大区分类、多画面同屏与睡眠定时已就绪。",
        ),
    )

    private val _notices = MutableStateFlow(defaultCards)
    val notices: StateFlow<List<SystemNotice>> = _notices

    private val _notice = MutableStateFlow(defaultCards.first())
    val notice: StateFlow<SystemNotice> = _notice

    private val _rotateSeconds = MutableStateFlow(8)
    val rotateSeconds: StateFlow<Int> = _rotateSeconds

    fun fetchIfNeeded() {
        if (fetched) return
        fetched = true
        scope.launch {
            for (url in NOTICE_URLS) {
                val parsed = runCatching {
                    val raw = Downloader.getText(url)
                    parsePayload(raw)
                }.getOrNull()
                if (parsed != null && parsed.first.isNotEmpty()) {
                    _notices.value = parsed.first
                    _notice.value = parsed.first.first()
                    _rotateSeconds.value = parsed.second.coerceIn(4, 30)
                    break
                }
            }
        }
    }

    private fun parsePayload(raw: String): Pair<List<SystemNotice>, Int> {
        val obj = JSONObject(raw)
        val rotateSec = obj.optInt("rotateSec", 8)
        val cardsArr = obj.optJSONArray("cards")
        val list = ArrayList<SystemNotice>()
        if (cardsArr != null) {
            for (i in 0 until cardsArr.length()) {
                val item = cardsArr.optJSONObject(i) ?: continue
                val title = item.optString("title").trim()
                val body = item.optString("body").trim()
                if (title.isBlank() || body.isBlank()) continue
                val badge = item.optString("badge").trim().ifBlank { "资讯" }
                val tone = item.optString("tone").trim().ifBlank { "notice" }
                val channel = item.optString("channel").trim().takeIf { it.isNotEmpty() }
                list.add(SystemNotice(badge = badge, title = title, body = body, tone = tone, channel = channel))
            }
        }
        if (list.isEmpty()) {
            val title = obj.optString("title").trim()
            val body = obj.optString("body").trim()
            val badge = obj.optString("badge").trim().ifBlank { "系统公告" }
            if (title.isNotBlank() && body.isNotBlank()) {
                list.add(SystemNotice(badge = badge, title = title, body = body))
            }
        }
        return list to rotateSec
    }
}
