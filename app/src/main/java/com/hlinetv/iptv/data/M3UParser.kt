package com.hlinetv.iptv.data

import java.net.URLDecoder

/**
 * Parser for M3U / M3U8 playlists with IPTV extended attributes:
 * tvg-id, tvg-name, tvg-logo, group-title, #EXTVLCOPT / #KODIPROP headers,
 * and inline pipe headers (e.g. `http://.../live.m3u8|User-Agent=...&Referer=...`).
 */
object M3UParser {

    private val attrRegex = Regex("([\\w-]+)\\s*=\\s*\"([^\"]*)\"")

    fun parse(text: String, sourceId: String): List<Channel> {
        val trimmed = text.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        // 自动识别国内通用 TXT 直播源格式（含 ,#genre# 或不含 #EXTINF:）
        if (!trimmed.contains("#EXTINF:", ignoreCase = true) &&
            (trimmed.contains(",#genre#", ignoreCase = true) || looksLikeTxtPlaylist(trimmed))
        ) {
            return parseTxt(trimmed, sourceId)
        }
        return parseM3u(trimmed, sourceId)
    }

    private fun looksLikeTxtPlaylist(text: String): Boolean {
        var hits = 0
        for (raw in text.lineSequence().take(40)) {
            val line = raw.trim()
            val comma = line.indexOf(',')
            if (comma > 0 && comma < line.length - 1) {
                val rhs = line.substring(comma + 1).trim()
                if (rhs.startsWith("http://", true) || rhs.startsWith("https://", true) ||
                    rhs.startsWith("rtmp://", true) || rhs.startsWith("rtsp://", true)
                ) {
                    if (++hits >= 2) return true
                }
            }
        }
        return hits >= 1
    }

    /**
     * 解析国内通用 TXT 直播源：
     * - `分组名,#genre#` 切换当前分组
     * - `频道名,http://url1#http://url2|User-Agent=...` 支持 # 多线路拼接与管道符 Header
     */
    private fun parseTxt(text: String, sourceId: String): List<Channel> {
        val out = ArrayList<Channel>()
        var currentGroup = ""
        var idx = 0
        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) return@forEach
            val comma = line.indexOf(',')
            if (comma <= 0 || comma >= line.length - 1) return@forEach
            val left = line.substring(0, comma).trim()
            val right = line.substring(comma + 1).trim()
            if (right.equals("#genre#", ignoreCase = true)) {
                currentGroup = left
                return@forEach
            }
            if (left.isEmpty() || right.isEmpty()) return@forEach
            // 支持国内 TXT 源常见的 `#` 分隔多线路写法
            val urlParts = right.split('#').map { it.trim() }.filter {
                it.startsWith("http://", true) || it.startsWith("https://", true) ||
                    it.startsWith("rtmp://", true) || it.startsWith("rtsp://", true) ||
                    it.startsWith("rtp://", true) || it.startsWith("udp://", true)
            }
            if (urlParts.isEmpty()) return@forEach
            for (rawUrl in urlParts) {
                val pipeIdx = rawUrl.indexOf('|')
                val cleanUrl = if (pipeIdx > 0) rawUrl.substring(0, pipeIdx).trim() else rawUrl
                // 过滤无法直连播放的 YouTube 频道
                if (cleanUrl.contains("youtube.com/", ignoreCase = true) ||
                    cleanUrl.contains("youtu.be/", ignoreCase = true)
                ) continue
                var ua: String? = null
                var ref: String? = null
                var origin: String? = null
                var cookie: String? = null
                if (pipeIdx > 0 && pipeIdx + 1 < rawUrl.length) {
                    parseHeaderPairs(rawUrl.substring(pipeIdx + 1)).forEach { (hk, hv) ->
                        when (hk) {
                            "user-agent" -> ua = hv
                            "referer", "referrer" -> ref = hv
                            "origin" -> origin = hv
                            "cookie" -> cookie = hv
                        }
                    }
                }
                out += Channel(
                    name = left,
                    url = cleanUrl,
                    group = currentGroup,
                    userAgent = ua,
                    referrer = ref,
                    origin = origin,
                    cookie = cookie,
                    sourceId = sourceId,
                    index = idx++,
                )
            }
        }
        return out
    }

    private fun parseM3u(text: String, sourceId: String): List<Channel> {
        val out = ArrayList<Channel>()
        var pendingTitle: String? = null
        var pendingAttrs: Map<String, String> = emptyMap()
        var pendingUa: String? = null
        var pendingRef: String? = null
        var pendingOrigin: String? = null
        var pendingCookie: String? = null
        var idx = 0

        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("#EXTINF:") -> {
                    val rest = line.substringAfter("#EXTINF:")
                    val comma = firstUnquotedComma(rest)
                    val attrPart = if (comma >= 0) rest.substring(0, comma) else rest
                    val title = if (comma >= 0) rest.substring(comma + 1).trim() else ""
                    pendingAttrs = attrRegex.findAll(attrPart)
                        .associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                    pendingTitle = title.ifBlank { null }
                    pendingUa = null
                    pendingRef = null
                    pendingOrigin = null
                    pendingCookie = null
                }
                line.startsWith("#EXTVLCOPT:") || line.startsWith("#KODIPROP:") -> {
                    val opt = line.substringAfter(":")
                    val key = opt.substringBefore("=").trim().lowercase()
                    val value = opt.substringAfter("=", "").trim()
                    when {
                        key.endsWith("user-agent") -> pendingUa = value.ifBlank { null }
                        key.endsWith("referrer") || key.endsWith("referer") -> pendingRef = value.ifBlank { null }
                        key.endsWith("origin") -> pendingOrigin = value.ifBlank { null }
                        key.endsWith("cookie") -> pendingCookie = value.ifBlank { null }
                        key.endsWith("stream_headers") -> {
                            parseHeaderPairs(value).forEach { (hk, hv) ->
                                when (hk) {
                                    "user-agent" -> if (pendingUa == null) pendingUa = hv
                                    "referer", "referrer" -> if (pendingRef == null) pendingRef = hv
                                    "origin" -> if (pendingOrigin == null) pendingOrigin = hv
                                    "cookie" -> if (pendingCookie == null) pendingCookie = hv
                                }
                            }
                        }
                    }
                }
                line.startsWith("#") -> Unit
                line.isNotEmpty() -> {
                    // Split inline pipe headers: `http://.../index.m3u8|User-Agent=...&Referer=...`
                    val pipeIdx = line.indexOf('|')
                    val cleanUrl = if (pipeIdx > 0) line.substring(0, pipeIdx).trim() else line
                    // 过滤无法直连播放的 YouTube 频道
                    if (cleanUrl.contains("youtube.com/", ignoreCase = true) ||
                        cleanUrl.contains("youtu.be/", ignoreCase = true)
                    ) {
                        pendingTitle = null
                        pendingAttrs = emptyMap()
                        pendingUa = null
                        pendingRef = null
                        pendingOrigin = null
                        pendingCookie = null
                        return@forEach
                    }
                    var ua = pendingUa
                    var ref = pendingRef
                    var origin = pendingOrigin
                    var cookie = pendingCookie
                    if (pipeIdx > 0 && pipeIdx + 1 < line.length) {
                        parseHeaderPairs(line.substring(pipeIdx + 1)).forEach { (hk, hv) ->
                            when (hk) {
                                "user-agent" -> ua = hv
                                "referer", "referrer" -> ref = hv
                                "origin" -> origin = hv
                                "cookie" -> cookie = hv
                            }
                        }
                    }

                    val name = pendingTitle
                        ?: pendingAttrs["tvg-name"]?.takeIf { it.isNotBlank() }
                        ?: "Channel ${idx + 1}"
                    out += Channel(
                        name = name,
                        url = cleanUrl,
                        logo = pendingAttrs["tvg-logo"]?.takeIf { it.isNotBlank() },
                        group = pendingAttrs["group-title"]?.takeIf { it.isNotBlank() } ?: "",
                        tvgId = pendingAttrs["tvg-id"]?.takeIf { it.isNotBlank() },
                        tvgName = pendingAttrs["tvg-name"]?.takeIf { it.isNotBlank() },
                        userAgent = ua,
                        referrer = ref,
                        origin = origin,
                        cookie = cookie,
                        sourceId = sourceId,
                        index = idx,
                    )
                    idx++
                    pendingTitle = null
                    pendingAttrs = emptyMap()
                    pendingUa = null
                    pendingRef = null
                    pendingOrigin = null
                    pendingCookie = null
                }
            }
        }
        return out
    }

    private fun parseHeaderPairs(raw: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        raw.split('&').forEach { part ->
            val eq = part.indexOf('=')
            if (eq > 0) {
                val k = part.substring(0, eq).trim().lowercase()
                val rawV = part.substring(eq + 1).trim()
                val v = runCatching { URLDecoder.decode(rawV, "UTF-8") }.getOrDefault(rawV).trim()
                if (k.isNotEmpty() && v.isNotEmpty()) out[k] = v
            }
        }
        return out
    }

    /** Index of the first comma that is not inside double quotes, or -1. */
    private fun firstUnquotedComma(s: String): Int {
        var inQuotes = false
        for (i in s.indices) {
            when (s[i]) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) return i
            }
        }
        return -1
    }
}
