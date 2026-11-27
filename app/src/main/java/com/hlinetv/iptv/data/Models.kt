package com.hlinetv.iptv.data

import kotlinx.serialization.Serializable

@Serializable
data class PlaylistSource(
    val id: String,
    val name: String,
    val url: String,
)

@Serializable
data class Channel(
    val name: String,
    val url: String,
    val logo: String? = null,
    val group: String = "",
    val tvgId: String? = null,
    val tvgName: String? = null,
    val userAgent: String? = null,
    val referrer: String? = null,
    val sourceId: String = "",
    val index: Int = 0,
) {
    val isYoutube: Boolean
        get() = url.contains("youtube.com/", ignoreCase = true) ||
            url.contains("youtu.be/", ignoreCase = true)

    /** Channels are numbered from 1 in playlist order. */
    val number: Int get() = index + 1
}
