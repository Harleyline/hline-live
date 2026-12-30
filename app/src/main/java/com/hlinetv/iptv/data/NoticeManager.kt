package com.hlinetv.iptv.data

import android.content.Context
import androidx.compose.runtime.Immutable
import com.hlinetv.iptv.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
data class SystemNotice(
    val id: String,
    val badge: String,
    val title: String,
    val body: String,
    /** 卡片点缀色类型：movie（暖金）/ news（湖青）/ sport（翠绿）/ ad（紫金推广）/ notice（冰蓝公告） */
    val tone: String = "notice",
    /** 关联电视台名称（如 "CCTV-6 电影"），支持一键直达观看或预约开播换台 */
    val channel: String? = null,
    /** 节目开播时间（格式 "HH:mm"，如 "19:44"），未开播时支持一键预约，到点弹换台提醒 */
    val startTime: String? = null,
    /** 预约节目具体名称（如 "谈判专家"） */
    val programTitle: String? = null,
    /** 是否允许用户通过遥控器隐藏（系统公告默认 true，商业推广可设为 false） */
    val dismissible: Boolean = false,
    /** 商业合作/推广卡片落地二维码链接（按 OK 弹出扫码卡片） */
    val qrUrl: String? = null,
    /** 是否置顶优先展示 */
    val pinned: Boolean = false,
)

/**
 * 远程互动资讯中心与系统公告管理：
 * - 支持国内直连 fastly.jsdelivr.net 优先拉取，失败自动回退 GitHub 源站；
 * - 系统公告默认排第一条且支持遥控按 OK 永久隐藏（按 id 持久化，新版本新 id 自动再展示）；
 * - 电影/赛事卡片支持一键直达频道或预约提醒；预留 `tone = "ad"` 商业推广与二维码落地页能力。
 */
object NoticeManager {
    private const val PREFS = "hline_notice_prefs"
    private const val KEY_DISMISSED = "dismissed_ids"
    /** 首页轮播区最多同时展示 5 张卡片；隐藏某张后，候选池中的后续卡片自动替补上场。 */
    const val MAX_VISIBLE_CARDS = 5

    private val NOTICE_URLS = listOf(
        "https://fastly.jsdelivr.net/gh/Harleyline/hline-home@main/live-notice.json",
        "https://raw.githubusercontent.com/Harleyline/hline-home/main/live-notice.json",
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var fetched = false
    private var dismissedIds = HashSet<String>()
    private var rawCards: List<SystemNotice> = emptyList()

    private val defaultCards = listOf(
        SystemNotice(
            id = "notice-v${BuildConfig.VERSION_NAME}",
            badge = "系统公告",
            tone = "notice",
            title = "HLine LIVE v${BuildConfig.VERSION_NAME} 焕新升级",
            body = "全新全屏毛玻璃选台、三栏设置中心与互动资讯卡已上线。按 OK 可隐藏公告，替补卡自动补位。",
            dismissible = true,
            pinned = true,
        ),
        SystemNotice(
            id = "movie-default-cctv6",
            badge = "今晚电影",
            tone = "movie",
            channel = "CCTV-6 电影",
            dismissible = true,
            title = "CCTV-6 电影频道晚间精选",
            body = "锁定 CCTV-6 电影频道黄金档与深夜影院，按 OK 键一键直达观看。",
        ),
        SystemNotice(
            id = "sport-default-cctv5",
            badge = "体坛焦点",
            tone = "sport",
            channel = "CCTV-5 体育",
            dismissible = true,
            title = "CCTV-5 体育赛事直播",
            body = "精选热门体育赛事直播与体坛快讯全天放送，按 OK 一键直达体育频道。",
        ),
        SystemNotice(
            id = "drama-default-cctv8",
            badge = "黄金剧场",
            tone = "movie",
            channel = "CCTV-8 电视剧",
            dismissible = true,
            title = "CCTV-8 电视剧 · 黄金强档",
            body = "热播大剧与口碑佳作每晚多集连播，高清直达，按 OK 立即观看。",
        ),
        SystemNotice(
            id = "news-default-cctv13",
            badge = "新闻直达",
            tone = "news",
            channel = "CCTV-13 新闻",
            dismissible = true,
            title = "实时新闻联播与整点资讯",
            body = "24 小时滚动国内外要闻与突发直播，按 OK 键一键直达 CCTV-13 新闻频道。",
        ),
    )

    private val _notices = MutableStateFlow(defaultCards)
    val notices: StateFlow<List<SystemNotice>> = _notices

    private val _rotateSeconds = MutableStateFlow(8)
    val rotateSeconds: StateFlow<Int> = _rotateSeconds

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saved = prefs.getStringSet(KEY_DISMISSED, emptySet()).orEmpty()
        dismissedIds = HashSet(saved)
        if (rawCards.isEmpty()) rawCards = defaultCards
        publishVisible()
    }

    fun dismiss(context: Context, noticeId: String) {
        if (noticeId.isBlank()) return
        dismissedIds.add(noticeId)
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_DISMISSED, HashSet(dismissedIds))
            .apply()
        publishVisible()
    }

    private fun publishVisible() {
        val primary = rawCards.filterNot { it.id in dismissedIds }
        // 若远端（如 CDN 旧缓存）有效卡片不足 5 张，自动用内置卡片按频道/ID 去重补齐，保证满 5 卡展示
        val merged = if (primary.size < MAX_VISIBLE_CARDS) {
            val seenIds = primary.map { it.id }.toHashSet()
            val seenChannels = primary.mapNotNull { it.channel }.toHashSet()
            val extras = defaultCards.filter { card ->
                card.id !in dismissedIds &&
                    card.id !in seenIds &&
                    (card.channel == null || card.channel !in seenChannels)
            }
            primary + extras
        } else {
            primary
        }
        val filtered = merged
            .sortedByDescending { it.pinned }
            .take(MAX_VISIBLE_CARDS)
        _notices.value = filtered
    }

    fun fetchIfNeeded(context: Context) {
        init(context)
        if (fetched) return
        fetched = true
        scope.launch {
            for (url in NOTICE_URLS) {
                val parsed = runCatching {
                    val raw = Downloader.getText(url)
                    parsePayload(raw)
                }.getOrNull()
                if (parsed != null && parsed.first.isNotEmpty()) {
                    rawCards = parsed.first
                    _rotateSeconds.value = parsed.second.coerceIn(4, 30)
                    publishVisible()
                    break
                }
            }
        }
    }

    private fun parsePayload(raw: String): Pair<List<SystemNotice>, Int> {
        val obj = JSONObject(raw)
        val rotateSec = obj.optInt("rotateSec", 8)
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val cardsArr = obj.optJSONArray("cards")
        val list = ArrayList<SystemNotice>()
        if (cardsArr != null) {
            for (i in 0 until cardsArr.length()) {
                val item = cardsArr.optJSONObject(i) ?: continue
                val expireAt = item.optString("expireAt").trim()
                if (expireAt.isNotEmpty() && expireAt < today) continue
                val title = item.optString("title").trim()
                val body = item.optString("body").trim()
                if (title.isBlank() || body.isBlank()) continue
                val badge = item.optString("badge").trim().ifBlank { "资讯" }
                val tone = item.optString("tone").trim().ifBlank { "notice" }
                val id = item.optString("id").trim().ifBlank { "$tone:$title" }
                val channel = item.optString("channel").trim().takeIf { it.isNotEmpty() }
                val startTime = item.optString("startTime").trim().takeIf { it.matches(Regex("\\d{2}:\\d{2}")) }
                val programTitle = item.optString("programTitle").trim().takeIf { it.isNotEmpty() }
                val qrUrl = item.optString("qrUrl").trim().takeIf { it.isNotEmpty() }
                val dismissible = item.optBoolean("dismissible", tone == "notice")
                val pinned = item.optBoolean("pinned", tone == "notice")
                list.add(
                    SystemNotice(
                        id = id,
                        badge = badge,
                        title = title,
                        body = body,
                        tone = tone,
                        channel = channel,
                        startTime = startTime,
                        programTitle = programTitle,
                        dismissible = dismissible,
                        qrUrl = qrUrl,
                        pinned = pinned,
                    )
                )
            }
        }
        if (list.isEmpty()) {
            val title = obj.optString("title").trim()
            val body = obj.optString("body").trim()
            val badge = obj.optString("badge").trim().ifBlank { "系统公告" }
            if (title.isNotBlank() && body.isNotBlank()) {
                list.add(
                    SystemNotice(
                        id = "legacy:$title",
                        badge = badge,
                        title = title,
                        body = body,
                        dismissible = true,
                        pinned = true,
                    )
                )
            }
        }
        return list to rotateSec
    }
}
