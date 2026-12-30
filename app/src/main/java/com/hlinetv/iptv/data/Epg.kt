package com.hlinetv.iptv.data

import android.util.Xml
import androidx.compose.runtime.Immutable
import org.xmlpull.v1.XmlPullParser
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@Immutable
data class Programme(
    val title: String,
    val desc: String?,
    val startMs: Long,
    val endMs: Long,
)

/**
 * Parsed XMLTV guide: programmes indexed by channel id, plus an alias table
 * mapping normalized display names to channel ids so channels without a tvg-id
 * can still be matched by name. Lookups use binary search for O(log N) speed.
 */
@Immutable
class EpgData(
    val programmes: Map<String, List<Programme>>,
    private val aliases: Map<String, String>,
    val loadedAtMs: Long = System.currentTimeMillis(),
) {
    val channelCount: Int get() = programmes.size

    fun forChannel(channel: Channel): List<Programme> {
        val id = channel.tvgId
        if (!id.isNullOrBlank()) {
            programmes[id]?.let { return it }
            aliases[normalizeName(id)]?.let { mapped ->
                programmes[mapped]?.let { return it }
            }
        }
        val aliasId = aliases[normalizeName(channel.tvgName ?: channel.name)]
            ?: aliases[normalizeName(channel.name)]
            ?: return emptyList()
        return programmes[aliasId].orEmpty()
    }

    /** Returns programmes overlapping [windowStartMs, windowEndMs) using binary search. */
    fun forWindow(channel: Channel, windowStartMs: Long, windowEndMs: Long): List<Programme> {
        val list = forChannel(channel)
        if (list.isEmpty()) return emptyList()
        var lo = 0
        var hi = list.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (list[mid].endMs <= windowStartMs) lo = mid + 1 else hi = mid
        }
        if (lo >= list.size || list[lo].startMs >= windowEndMs) return emptyList()
        val out = ArrayList<Programme>(8)
        var i = lo
        while (i < list.size && list[i].startMs < windowEndMs) {
            val p = list[i]
            if (p.endMs > windowStartMs) out.add(p)
            i++
        }
        return out
    }

    fun nowNext(channel: Channel, nowMs: Long): Pair<Programme?, Programme?> {
        val list = forChannel(channel)
        if (list.isEmpty()) return null to null
        var lo = 0
        var hi = list.size - 1
        var candidate = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (list[mid].startMs <= nowMs) {
                candidate = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        if (candidate >= 0) {
            val cur = list[candidate]
            val next = if (candidate + 1 < list.size) list[candidate + 1] else null
            return if (nowMs < cur.endMs) cur to next else null to next
        }
        return null to list.firstOrNull()
    }

    companion object {
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val BRACKET_REGEX = Regex("[（(].*?[)）]")

        internal fun normalizeName(s: String): String =
            BRACKET_REGEX.replace(WHITESPACE_REGEX.replace(s.trim().lowercase(), ""), "")
    }
}

object XmltvParser {

    private val TZ_REGEX = Regex("([+-])(\\d{1,2})[:?]?([0-9]{0,2})")

    fun parse(text: String): EpgData {
        val programmes = HashMap<String, MutableList<Programme>>()
        val aliases = HashMap<String, String>()
        val fmt14 = SimpleDateFormat("yyyyMMddHHmmss", Locale.US)
        val fmt12 = SimpleDateFormat("yyyyMMddHHmm", Locale.US)
        val tzCache = HashMap<String, TimeZone>()
        val defaultTz = TimeZone.getDefault()

        val parser = Xml.newPullParser()
        parser.setInput(text.reader())
        var event = parser.eventType
        var channelTvId: String? = null
        var progChannel: String? = null
        var progStart = 0L
        var progStop = 0L
        var progTitle: String? = null
        var progDesc: String? = null
        var textTarget = 0

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "channel" -> {
                            channelTvId = parser.getAttributeValue(null, "id")
                            channelTvId?.let { id ->
                                val norm = EpgData.normalizeName(id)
                                if (norm.isNotEmpty()) aliases.putIfAbsent(norm, id)
                            }
                        }
                        "display-name" -> textTarget = 3
                        "programme" -> {
                            progChannel = parser.getAttributeValue(null, "channel")
                            progStart = parseTime(parser.getAttributeValue(null, "start"), fmt14, fmt12, tzCache, defaultTz)
                            progStop = parseTime(parser.getAttributeValue(null, "stop"), fmt14, fmt12, tzCache, defaultTz)
                            progTitle = null
                            progDesc = null
                        }
                        "title" -> textTarget = 1
                        "desc" -> textTarget = 2
                    }
                }
                XmlPullParser.TEXT -> {
                    val t = parser.text?.trim().orEmpty()
                    if (t.isNotEmpty()) {
                        when (textTarget) {
                            1 -> progTitle = if (progTitle == null) t else progTitle + t
                            2 -> progDesc = if (progDesc == null) t else progDesc + t
                            3 -> channelTvId?.let { id ->
                                val key = EpgData.normalizeName(t)
                                if (key.isNotEmpty()) aliases.putIfAbsent(key, id)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "channel" -> channelTvId = null
                        "display-name", "title", "desc" -> textTarget = 0
                        "programme" -> {
                            val ch = progChannel
                            if (ch != null && progStart > 0) {
                                programmes.getOrPut(ch) { ArrayList() }.add(
                                    Programme(
                                        title = progTitle ?: "",
                                        desc = progDesc,
                                        startMs = progStart,
                                        endMs = if (progStop > progStart) progStop else progStart + 30 * 60_000L,
                                    )
                                )
                            }
                            progChannel = null
                            progTitle = null
                            progDesc = null
                        }
                    }
                }
            }
            event = parser.next()
        }

        programmes.values.forEach { it.sortBy { p -> p.startMs } }
        return EpgData(programmes, aliases)
    }

    private fun parseTime(
        raw: String?,
        fmt14: SimpleDateFormat,
        fmt12: SimpleDateFormat,
        tzCache: HashMap<String, TimeZone>,
        defaultTz: TimeZone,
    ): Long {
        if (raw.isNullOrBlank()) return 0L
        var digitLen = 0
        val maxLen = minOf(14, raw.length)
        while (digitLen < maxLen && raw[digitLen].isDigit()) digitLen++
        if (digitLen < 12) return 0L
        val digits = raw.substring(0, digitLen)
        val tzPart = if (raw.length > digitLen) raw.substring(digitLen).trim() else ""
        val tz = if (tzPart.isEmpty()) {
            defaultTz
        } else {
            tzCache.getOrPut(tzPart) {
                val m = TZ_REGEX.find(tzPart.replace("GMT", "").trim())
                if (m != null) {
                    val sign = if (m.groupValues[1] == "-") "-" else "+"
                    val h = m.groupValues[2].padStart(2, '0')
                    val min = m.groupValues[3].padStart(2, '0').take(2)
                    TimeZone.getTimeZone("GMT$sign$h:$min")
                } else {
                    defaultTz
                }
            }
        }
        val fmt = if (digitLen == 14) fmt14 else fmt12
        fmt.timeZone = tz
        return try {
            fmt.parse(digits)?.time ?: 0L
        } catch (_: Exception) {
            0L
        }
    }
}
