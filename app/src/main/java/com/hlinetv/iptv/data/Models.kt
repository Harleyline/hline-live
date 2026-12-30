package com.hlinetv.iptv.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class PlaylistSource(
    val id: String,
    val name: String,
    val url: String,
)

@Immutable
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
    val origin: String? = null,
    val cookie: String? = null,
    val sourceId: String = "",
    val index: Int = 0,
    val globalNumber: Int = 0,
    /** 聚合后的同频道备选线路（支持断流自动切源与手动切线）。 */
    val backupUrls: List<String> = emptyList(),
) {
    /** 当前频道的全部可用线路（主线路 + 备选线路）。 */
    val allUrls: List<String>
        get() = if (backupUrls.isEmpty()) listOf(url) else buildList(1 + backupUrls.size) {
            add(url)
            addAll(backupUrls)
        }

    val isYoutube: Boolean
        get() = url.contains("youtube.com/", ignoreCase = true) ||
            url.contains("youtu.be/", ignoreCase = true)

    /** Global 1-based channel number across all loaded playlists. */
    val number: Int
        get() = if (globalNumber > 0) globalNumber else index + 1

    /** Stable unique key for LazyColumn items. */
    val stableKey: String
        get() = "$sourceId:$index"
}
