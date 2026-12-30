package com.hlinetv.iptv

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hlinetv.iptv.data.Channel
import com.hlinetv.iptv.data.Downloader
import com.hlinetv.iptv.data.EpgData
import com.hlinetv.iptv.data.FileStore
import com.hlinetv.iptv.data.M3UParser
import com.hlinetv.iptv.data.PlaylistSource
import com.hlinetv.iptv.data.PrefsStore
import com.hlinetv.iptv.data.XmltvParser
import com.hlinetv.iptv.player.PlayerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

@Immutable
data class ToastEvent(
    val id: Long,
    val messageRes: Int,
    val suffix: String? = null,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val fileStore = FileStore(app)
    private val prefsStore = PrefsStore(app)
    private val toastSeq = AtomicLong(0L)

    @Volatile
    private var lastFetchedEpgUrl: String? = null

    @Volatile
    private var channelUrlIndex: Map<String, Channel> = emptyMap()

    @Volatile
    private var channelNumberIndex: Map<Int, Channel> = emptyMap()

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized

    private val _sources = MutableStateFlow<List<PlaylistSource>>(emptyList())
    val sources: StateFlow<List<PlaylistSource>> = _sources

    private val _sourceChannelCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val sourceChannelCounts: StateFlow<Map<String, Int>> = _sourceChannelCounts

    private val _channels = MutableStateFlow<List<Channel>>(emptyList())
    val channels: StateFlow<List<Channel>> = _channels

    private val _groups = MutableStateFlow<List<String>>(emptyList())
    val groups: StateFlow<List<String>> = _groups

    private val _epg = MutableStateFlow<EpgData?>(null)
    val epg: StateFlow<EpgData?> = _epg

    private val _epgUrl = MutableStateFlow("")
    val epgUrl: StateFlow<String> = _epgUrl

    private val _autoplayLast = MutableStateFlow(true)
    val autoplayLast: StateFlow<Boolean> = _autoplayLast

    private val _showEpgTimeline = MutableStateFlow(false)
    val showEpgTimeline: StateFlow<Boolean> = _showEpgTimeline

    private val _favorites = MutableStateFlow<Set<String>>(emptySet())
    val favorites: StateFlow<Set<String>> = _favorites

    private val _recentUrls = MutableStateFlow<List<String>>(emptyList())
    val recentUrls: StateFlow<List<String>> = _recentUrls

    private val _lastChannelUrl = MutableStateFlow<String?>(null)
    val lastChannelUrl: StateFlow<String?> = _lastChannelUrl

    private val _currentChannel = MutableStateFlow<Channel?>(null)
    val currentChannel: StateFlow<Channel?> = _currentChannel

    private val _toast = MutableStateFlow<ToastEvent?>(null)
    val toast: StateFlow<ToastEvent?> = _toast

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing

    private val _epgRefreshing = MutableStateFlow(false)
    val epgRefreshing: StateFlow<Boolean> = _epgRefreshing

    /** Incremented when a playlist was pushed from the phone page. */
    val pushEvents = MutableStateFlow(0)

    companion object {
        const val DEFAULT_SOURCE_ID = "main"
        const val DEFAULT_SOURCE_NAME = "HLine 直播源"
        const val DEFAULT_SOURCE_URL =
            "https://fastly.jsdelivr.net/gh/Harleyline/hline-home@main/playlist-filtered.m3u8"
        const val DEFAULT_SOURCE_FALLBACK_URL =
            "https://raw.githubusercontent.com/Harleyline/hline-home/main/playlist-filtered.m3u8"
    }

    private suspend fun downloadPlaylistText(url: String): String {
        val candidates = if (url == DEFAULT_SOURCE_URL || url == DEFAULT_SOURCE_FALLBACK_URL) {
            listOf(DEFAULT_SOURCE_URL, DEFAULT_SOURCE_FALLBACK_URL)
        } else {
            listOf(url)
        }
        var lastError: Throwable? = null
        for (u in candidates) {
            try {
                val txt = Downloader.getText(u)
                if (txt.isNotBlank()) return txt
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw lastError ?: IllegalStateException("Empty playlist")
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            var loadedSources = fileStore.loadSources()
            var justSeeded = false
            val merged = ArrayList<Channel>()
            val counts = HashMap<String, Int>()
            if (loadedSources.isNotEmpty()) {
                // 旧版安装已保存的 GitHub 源站地址自动静默升级为国内直连 fastly.jsdelivr.net CDN
                var migrated = false
                loadedSources = loadedSources.map { src ->
                    if (src.url == DEFAULT_SOURCE_FALLBACK_URL) {
                        migrated = true
                        src.copy(url = DEFAULT_SOURCE_URL)
                    } else src
                }
                if (migrated) fileStore.saveSources(loadedSources)
                prefsStore.markDefaultSourceSeeded()
                _sources.value = loadedSources
                loadedSources.forEach { src ->
                    val chs = fileStore.loadChannels(src.id)
                    counts[src.id] = chs.size
                    merged.addAll(chs)
                }
            } else if (!prefsStore.isDefaultSourceSeeded()) {
                // 首次安装自动接入国内直连官方直播源（CDN 优先 + GitHub 兜底），开箱即看
                val seeded = runCatching {
                    val text = downloadPlaylistText(DEFAULT_SOURCE_URL)
                    val parsed = M3UParser.parse(text, DEFAULT_SOURCE_ID)
                    if (parsed.isNotEmpty()) {
                        val src = PlaylistSource(
                            id = DEFAULT_SOURCE_ID,
                            name = DEFAULT_SOURCE_NAME,
                            url = DEFAULT_SOURCE_URL,
                        )
                        loadedSources = listOf(src)
                        _sources.value = loadedSources
                        fileStore.saveSources(loadedSources)
                        fileStore.saveChannels(src.id, parsed)
                        counts[src.id] = parsed.size
                        merged.addAll(parsed)
                        prefsStore.markDefaultSourceSeeded()
                        justSeeded = true
                        true
                    } else {
                        false
                    }
                }.getOrDefault(false)
                if (!seeded) {
                    _sources.value = emptyList()
                }
            } else {
                _sources.value = emptyList()
            }
            publishChannels(merged, counts)
            _isInitialized.value = true

            // 若本地已有远程源，启动后在后台静默同步最新 GitHub 直播源
            if (loadedSources.isNotEmpty() && !justSeeded) {
                refreshAll(silent = true)
            }

            val cachedEpg = fileStore.loadEpgCache()
            if (!cachedEpg.isNullOrBlank()) {
                runCatching { XmltvParser.parse(cachedEpg) }.getOrNull()?.let { parsed ->
                    if (_epg.value == null) _epg.value = parsed
                }
            }
        }

        viewModelScope.launch {
            prefsStore.flow.collect { p ->
                _epgUrl.value = p.epgUrl
                _autoplayLast.value = p.autoplayLast
                _showEpgTimeline.value = p.showEpgTimeline
                _favorites.value = p.favorites
                _recentUrls.value = p.recentUrls
                _lastChannelUrl.value = p.lastChannel
                if (p.epgUrl.isNotBlank() && p.epgUrl != lastFetchedEpgUrl) {
                    lastFetchedEpgUrl = p.epgUrl
                    loadEpg(p.epgUrl, silent = true)
                }
            }
        }
    }

    private fun normalizeChannelKey(name: String): String =
        name.trim().lowercase().replace(Regex("[\\s\\-_]+"), "")

    /**
     * 同分组 + 同名频道自动聚合成单条频道并保留全部备选线路（backupUrls），
     * 消除列表重复项并支持播放断流自动切备源与手动切线。
     */
    private fun publishChannels(raw: List<Channel>, counts: Map<String, Int>) {
        val mergedMap = LinkedHashMap<String, Channel>(raw.size)
        val mergedBackups = HashMap<String, LinkedHashSet<String>>(raw.size)

        for (ch in raw) {
            if (ch.isYoutube) continue
            val key = "${ch.group.trim().lowercase()}::${normalizeChannelKey(ch.name)}"
            val existing = mergedMap[key]
            if (existing == null) {
                mergedMap[key] = ch
                val urls = LinkedHashSet<String>()
                ch.backupUrls.forEach { if (it.isNotBlank() && it != ch.url) urls.add(it) }
                mergedBackups[key] = urls
            } else {
                val urls = mergedBackups.getOrPut(key) { LinkedHashSet() }
                if (ch.url.isNotBlank() && ch.url != existing.url && urls.size < 11) {
                    urls.add(ch.url)
                }
                ch.backupUrls.forEach { u ->
                    if (u.isNotBlank() && u != existing.url && urls.size < 11) urls.add(u)
                }
                // 补齐缺失台标或 tvgId
                if ((existing.logo.isNullOrBlank() && !ch.logo.isNullOrBlank()) ||
                    (existing.tvgId.isNullOrBlank() && !ch.tvgId.isNullOrBlank())
                ) {
                    mergedMap[key] = existing.copy(
                        logo = existing.logo?.takeIf { it.isNotBlank() } ?: ch.logo,
                        tvgId = existing.tvgId?.takeIf { it.isNotBlank() } ?: ch.tvgId,
                    )
                }
            }
        }

        val numbered = ArrayList<Channel>(mergedMap.size)
        val byUrl = HashMap<String, Channel>(raw.size * 2)
        val byNum = HashMap<Int, Channel>(mergedMap.size * 2)
        val groupSet = LinkedHashSet<String>()

        mergedMap.entries.forEachIndexed { i, (key, ch) ->
            val backups = mergedBackups[key]?.toList().orEmpty()
            val withNum = ch.copy(globalNumber = i + 1, backupUrls = backups)
            numbered.add(withNum)
            withNum.allUrls.forEach { u -> byUrl.putIfAbsent(u, withNum) }
            byNum[withNum.globalNumber] = withNum
            groupSet.add(withNum.group.ifBlank { "" })
        }

        channelUrlIndex = byUrl
        channelNumberIndex = byNum
        _sourceChannelCounts.value = counts
        _groups.value = groupSet.sortedWith(compareBy<String> { it.isBlank() }.thenBy { it })
        _channels.value = numbered
    }

    fun showToast(messageRes: Int, suffix: String? = null) {
        _toast.value = ToastEvent(toastSeq.incrementAndGet(), messageRes, suffix)
    }

    fun clearToast() {
        _toast.value = null
    }

    // ---------- Playlists ----------

    fun addSource(
        url: String,
        name: String? = null,
        epgUrlHint: String? = null,
        onResult: ((Boolean) -> Unit)? = null,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _refreshing.value = true
                val text = Downloader.getText(url)
                val id = UUID.randomUUID().toString().take(8)
                val parsed = M3UParser.parse(text, id)
                if (parsed.isEmpty()) throw IllegalStateException("empty playlist")
                val source = PlaylistSource(
                    id = id,
                    name = name?.takeIf { it.isNotBlank() } ?: guessName(url, parsed.size),
                    url = url,
                )
                fileStore.saveChannels(id, parsed)
                val newSources = _sources.value + source
                _sources.value = newSources
                fileStore.saveSources(newSources)

                val newCounts = _sourceChannelCounts.value.toMutableMap()
                newCounts[id] = parsed.size
                publishChannels(_channels.value + parsed, newCounts)

                if (!epgUrlHint.isNullOrBlank() && _epgUrl.value.isBlank()) {
                    setEpgUrl(epgUrlHint)
                }
                showToast(R.string.source_added)
                pushEvents.value++
                onResult?.invoke(true)
            } catch (_: Exception) {
                showToast(R.string.source_add_failed)
                onResult?.invoke(false)
            } finally {
                _refreshing.value = false
            }
        }
    }

    fun removeSource(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            fileStore.deleteChannels(id)
            val newSources = _sources.value.filterNot { it.id == id }
            _sources.value = newSources
            fileStore.saveSources(newSources)
            reloadChannelsFromDisk(newSources)
            showToast(R.string.source_removed)
        }
    }

    fun refreshAll(silent: Boolean = false) {
        if (_refreshing.value) return
        viewModelScope.launch(Dispatchers.IO) {
            if (!silent) _refreshing.value = true
            val merged = ArrayList<Channel>()
            val counts = HashMap<String, Int>()
            var anyUpdated = false
            _sources.value.forEach { src ->
                try {
                    val text = downloadPlaylistText(src.url)
                    val chs = M3UParser.parse(text, src.id)
                    if (chs.isNotEmpty()) {
                        fileStore.saveChannels(src.id, chs)
                        counts[src.id] = chs.size
                        merged.addAll(chs)
                        anyUpdated = true
                    } else {
                        val fallback = fileStore.loadChannels(src.id)
                        counts[src.id] = fallback.size
                        merged.addAll(fallback)
                    }
                } catch (_: Exception) {
                    val fallback = fileStore.loadChannels(src.id)
                    counts[src.id] = fallback.size
                    merged.addAll(fallback)
                }
            }
            if (anyUpdated || !silent) {
                publishChannels(merged, counts)
            }
            if (!silent) {
                _refreshing.value = false
                showToast(R.string.source_refreshed)
                if (_epgUrl.value.isNotBlank()) loadEpg(_epgUrl.value, silent = true)
            }
        }
    }

    private fun reloadChannelsFromDisk(sourcesList: List<PlaylistSource>) {
        val merged = ArrayList<Channel>()
        val counts = HashMap<String, Int>()
        sourcesList.forEach { src ->
            val chs = fileStore.loadChannels(src.id)
            counts[src.id] = chs.size
            merged.addAll(chs)
        }
        publishChannels(merged, counts)
    }

    private fun guessName(url: String, channels: Int): String {
        val last = url.substringBefore("?").trimEnd('/').substringAfterLast('/')
        return last.ifBlank { "Playlist ($channels)" }
    }

    // ---------- EPG ----------

    fun setEpgUrl(url: String) {
        val trimmed = url.trim()
        viewModelScope.launch {
            prefsStore.setEpgUrl(trimmed)
            if (trimmed.isNotBlank()) {
                lastFetchedEpgUrl = trimmed
                loadEpg(trimmed, silent = false)
            } else {
                lastFetchedEpgUrl = null
                _epg.value = null
            }
        }
    }

    fun setAutoplayLast(v: Boolean) {
        viewModelScope.launch { prefsStore.setAutoplayLast(v) }
    }

    fun setShowEpgTimeline(v: Boolean) {
        viewModelScope.launch { prefsStore.setShowEpgTimeline(v) }
    }

    fun loadEpg(targetUrl: String = _epgUrl.value, silent: Boolean = false) {
        if (targetUrl.isBlank() || _epgRefreshing.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _epgRefreshing.value = true
            try {
                val text = Downloader.getText(targetUrl)
                fileStore.saveEpgCache(text)
                _epg.value = XmltvParser.parse(text)
                if (!silent) showToast(R.string.epg_updated)
            } catch (_: Exception) {
                if (_epg.value == null) {
                    fileStore.loadEpgCache()?.let { cached ->
                        runCatching { XmltvParser.parse(cached) }.getOrNull()?.let { _epg.value = it }
                    }
                }
                if (!silent) showToast(R.string.epg_failed)
            } finally {
                _epgRefreshing.value = false
            }
        }
    }

    // ---------- Favorites / recent / last channel ----------

    fun toggleFavorite(channel: Channel) {
        viewModelScope.launch {
            val cur = _favorites.value.toMutableSet()
            val added = if (cur.contains(channel.url)) {
                cur.remove(channel.url)
                false
            } else {
                cur.add(channel.url)
                true
            }
            _favorites.value = cur
            prefsStore.setFavorites(cur)
            showToast(if (added) R.string.fav_added else R.string.fav_removed, " · ${channel.name}")
        }
    }

    fun isFavorite(channel: Channel): Boolean = _favorites.value.contains(channel.url)

    fun recentChannelsOrdered(): List<Channel> =
        _recentUrls.value.mapNotNull { url -> channelUrlIndex[url] }

    fun recordPlayback(channel: Channel) {
        viewModelScope.launch {
            _currentChannel.value = channel
            prefsStore.setLastChannel(channel.url)
            val updated = listOf(channel.url) + _recentUrls.value.filterNot { it == channel.url }
            _recentUrls.value = updated
            prefsStore.setRecentUrls(updated)
        }
    }

    fun channelByUrl(url: String?): Channel? = url?.let { channelUrlIndex[it] }

    fun channelByNumber(number: Int): Channel? = channelNumberIndex[number]

    fun zap(from: Channel?, direction: Int, pool: List<Channel>? = null): Channel? {
        val list = if (!pool.isNullOrEmpty()) pool else _channels.value
        if (list.isEmpty()) return null
        val idx = from?.let { list.indexOfFirst { c -> c.url == it.url }.takeIf { i -> i >= 0 } }
            ?: list.indexOfFirst { it.url == _lastChannelUrl.value }.takeIf { i -> i >= 0 }
            ?: -1
        val next = if (idx < 0) 0 else (idx + direction + list.size) % list.size
        return list[next]
    }

    override fun onCleared() {
        PlayerManager.release()
        super.onCleared()
    }
}
