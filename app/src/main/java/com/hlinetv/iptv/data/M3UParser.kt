package com.hlinetv.iptv.data

/**
 * Parser for M3U / M3U8 playlists with the extended attributes commonly used by IPTV:
 * tvg-id, tvg-name, tvg-logo, group-title, plus #EXTVLCOPT / #KODIPROP headers.
 */
object M3UParser {

    private val attrRegex = Regex("([\\w-]+)\\s*=\\s*\"([^\"]*)\"")

    fun parse(text: String, sourceId: String): List<Channel> {
        val out = ArrayList<Channel>()
        var pendingTitle: String? = null
        var pendingAttrs: Map<String, String> = emptyMap()
        var pendingUa: String? = null
        var pendingRef: String? = null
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
                }
                line.startsWith("#EXTVLCOPT:") || line.startsWith("#KODIPROP:") -> {
                    val opt = line.substringAfter(":")
                    val key = opt.substringBefore("=").trim().lowercase()
                    val value = opt.substringAfter("=", "").trim()
                    when {
                        key.endsWith("user-agent") -> pendingUa = value
                        key.endsWith("referrer") || key.endsWith("referer") -> pendingRef = value
                    }
                }
                line.startsWith("#") -> Unit
                line.isNotEmpty() -> {
                    val name = pendingTitle
                        ?: pendingAttrs["tvg-name"]?.takeIf { it.isNotBlank() }
                        ?: "Channel ${idx + 1}"
                    out += Channel(
                        name = name,
                        url = line,
                        logo = pendingAttrs["tvg-logo"]?.takeIf { it.isNotBlank() },
                        group = pendingAttrs["group-title"]?.takeIf { it.isNotBlank() } ?: "",
                        tvgId = pendingAttrs["tvg-id"]?.takeIf { it.isNotBlank() },
                        tvgName = pendingAttrs["tvg-name"]?.takeIf { it.isNotBlank() },
                        userAgent = pendingUa,
                        referrer = pendingRef,
                        sourceId = sourceId,
                        index = idx,
                    )
                    idx++
                    pendingTitle = null
                    pendingAttrs = emptyMap()
                    pendingUa = null
                    pendingRef = null
                }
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
