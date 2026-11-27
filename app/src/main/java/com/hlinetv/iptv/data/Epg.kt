package com.hlinetv.iptv.data

import android.util.Xml
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class Programme(
    val title: String,
    val desc: String?,
    val startMs: Long,
    val endMs: Long,
)

/**
 * Parsed XMLTV guide: programmes indexed by channel id, plus an alias table
 * mapping normalized display names to channel ids so channels without a tvg-id
 * can still be matched by name.
 */
class EpgData(
    val programmes: Map<String, List<Programme>>,
    private val aliases: Map<String, String>,
) {
    private fun normalized(s: String): String =
        s.trim().lowercase().replace(Regex("\\s+"), "").replace(Regex("[（(].*?[)）]"), "")

    fun forChannel(channel: Channel): List<Programme> {
        val id = channel.tvgId
        if (id != null && programmes.containsKey(id)) return programmes[id].orEmpty()
        val aliasId = aliases[normalized(channel.tvgName ?: channel.name)] ?: return emptyList()
        return programmes[aliasId].orEmpty()
    }

    fun nowNext(channel: Channel, nowMs: Long): Pair<Programme?, Programme?> {
        val list = forChannel(channel)
        val current = list.firstOrNull { nowMs >= it.startMs && nowMs < it.endMs }
        val idx = list.indexOf(current)
        val next = if (idx >= 0 && idx + 1 < list.size) list[idx + 1] else null
        return current to next
    }
}

object XmltvParser {

    fun parse(text: String): EpgData {
        val programmes = HashMap<String, MutableList<Programme>>()
        val aliases = HashMap<String, String>()

        val parser = Xml.newPullParser()
        parser.setInput(text.reader())
        var event = parser.eventType
        var channelTvId: String? = null
        var progChannel: String? = null
        var progStart = 0L
        var progStop = 0L
        var progTitle: String? = null
        var progDesc: String? = null
        var textTarget = 0 // 0 none, 1 title, 2 desc, 3 display-name

        while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            when (event) {
                org.xmlpull.v1.XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "channel" -> channelTvId = parser.getAttributeValue(null, "id")
                        "display-name" -> textTarget = 3
                        "programme" -> {
                            progChannel = parser.getAttributeValue(null, "channel")
                            progStart = parseTime(parser.getAttributeValue(null, "start"))
                            progStop = parseTime(parser.getAttributeValue(null, "stop"))
                            progTitle = null
                            progDesc = null
                        }
                        "title" -> textTarget = 1
                        "desc" -> textTarget = 2
                    }
                }
                org.xmlpull.v1.XmlPullParser.TEXT -> {
                    val t = parser.text?.trim().orEmpty()
                    if (t.isNotEmpty()) {
                        when (textTarget) {
                            1 -> progTitle = (progTitle ?: "") + t
                            2 -> progDesc = (progDesc ?: "") + t
                            3 -> if (channelTvId != null) {
                                val key = t.trim().lowercase().replace(Regex("\\s+"), "")
                                if (key.isNotEmpty()) aliases.putIfAbsent(key, channelTvId)
                            }
                        }
                    }
                }
                org.xmlpull.v1.XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "channel" -> channelTvId = null
                        "display-name" -> textTarget = 0
                        "title" -> textTarget = 0
                        "desc" -> textTarget = 0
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

        // Sort each channel's schedule by start time.
        programmes.values.forEach { it.sortBy { p -> p.startMs } }
        return EpgData(programmes, aliases)
    }

    /** XMLTV time: 20261127200000 +0800 (tz part optional). */
    private fun parseTime(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0
        val digits = raw.take(14).takeWhile { it.isDigit() }
        if (digits.length < 12) return 0
        val fmt = SimpleDateFormat(if (digits.length == 14) "yyyyMMddHHmmss" else "yyyyMMddHHmm", Locale.US)
        val tzPart = raw.drop(14).trim()
        fmt.timeZone = if (tzPart.isNotEmpty()) {
            // "+0800", "-0500", "GMT+8" etc.
            val m = Regex("([+-])(\\d{1,2})[:?]?([0-9]{0,2})").find(tzPart.replace("GMT", "").trim())
            if (m != null) {
                val sign = if (m.groupValues[1] == "-") "-" else "+"
                val h = m.groupValues[2].padStart(2, '0')
                val min = m.groupValues[3].padStart(2, '0').take(2)
                TimeZone.getTimeZone("GMT$sign$h:$min")
            } else {
                TimeZone.getDefault()
            }
        } else {
            TimeZone.getDefault()
        }
        return try {
            fmt.parse(digits)?.time ?: 0
        } catch (_: Exception) {
            0
        }
    }
}
