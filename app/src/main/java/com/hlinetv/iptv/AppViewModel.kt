package com.hlinetv.iptv

import android.app.Application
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

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val fileStore = FileStore(app)
    private val prefsStore = PrefsStore(app)

    private val _sources = MutableStateFlow<List<PlaylistSource>>(emptyList())
    val sources: StateFlow<List<PlaylistSource>> = _sources

    private val _channels = MutableStateFlow<List<Channel>>(emptyList())
    val channels: StateFlow<List<Channel>> = _channels

    private val _epg = MutableStateFlow<EpgData?>(null)
    val epg: StateFlow<EpgData?> = _epg

    private val _epgUrl = MutableStateFlow("")
    val epgUrl: StateFlow<String> = _epgUrl

    private val _autoplayLast = MutableStateFlow(true)
    val autoplayLast: StateFlow<Boolean> = _autoplayLast

    private val _favorites = MutableStateFlow<Set<String>>(emptySet())
    val favorites: StateFlow<Set<String>> = _favorites

    private val _recentUrls = MutableStateFlow<List<String>>(emptyList())
    val recentUrls: StateFlow<List<String>> = _recentUrls

    private val _lastChannelUrl = MutableStateFlow<String?>(null)
    val lastChannelUrl: StateFlow<String?> = _lastChannelUrl

    private val _currentChannel = MutableStateFlow<Channel?>(null)
    val currentChannel: StateFlow<Channel?> = _currentChannel

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing

    private val _epgRefreshing = MutableStateFlow(false)
    val epgRefreshing: StateFlow<Boolean> = _epgRefreshing

    /** Populated when a playlist was just pushed from the phone page. */
    val pushEvents = MutableStateFlow(0)

    init {
        _sources.value = fileStore.loadSources() ?: emptyList()
        val merged = ArrayList<Channel>()
        _sources.value.forEach { src ->
            fileStore.loadChannels(src.id)?.let { merged.addAll(it) }
        }
        _channels.value = merged
        viewModelScope.launch {
            prefsStore.flow.collect { p ->
                android.util.Log.d(
                    "HLineIptv",
                    "prefs: epg=${p.epgUrl} autoplay=${p.autoplayLast} last=${p.lastChannel} favs=${p.favorites.size} recent=${p.recentUrls.size}",
                )
                _epgUrl.value = p.epgUrl
                _autoplayLast.value = p.autoplayLast
                _favorites.value = p.favorites
                _recentUrls.value = p.recentUrls
                _lastChannelUrl.value = p.lastChannel
            }
        }
        if (_epgUrl.value.isNotBlank()) loadEpg()
    }

    // ---------- Playlists ----------

    fun addSource(url: String, name: String? = null, epgUrlHint: String? = null, onResult: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _refreshing.value = true
                val text = Downloader.getText(url)
                val id = UUID.randomUUID().toString().take(8)
                val channels = M3UParser.parse(text, id)
                if (channels.isEmpty()) throw IllegalStateException("empty playlist")
                val source = PlaylistSource(
                    id = id,
                    name = name?.takeIf { it.isNotBlank() } ?: guessName(url, channels.size),
                    url = url,
                )
                fileStore.saveChannels(id, channels)
                val newSources = _sources.value + source
                _sources.value = newSources
                fileStore.saveSources(newSources)
                _channels.value = _channels.value + channels
                if (epgUrlHint != null && _epgUrl.value.isBlank()) setEpgUrl(epgUrlHint)
                _message.value = "source_added"
                pushEvents.value++
                onResult?.invoke(true)
            } catch (e: Exception) {
                _message.value = "source_add_failed"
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
            reloadChannels()
        }
    }

    fun refreshAll() {
        viewModelScope.launch(Dispatchers.IO) {
            _refreshing.value = true
            val merged = ArrayList<Channel>()
            _sources.value.forEach { src ->
                try {
                    val text = Downloader.getText(src.url)
                    val channels = M3UParser.parse(text, src.id)
                    fileStore.saveChannels(src.id, channels)
                    merged.addAll(channels)
                } catch (_: Exception) {
                    fileStore.loadChannels(src.id)?.let { merged.addAll(it) }
                }
            }
            _channels.value = merged
            _refreshing.value = false
            if (_epgUrl.value.isNotBlank()) loadEpg()
        }
    }

    private fun reloadChannels() {
        val merged = ArrayList<Channel>()
        _sources.value.forEach { src ->
            fileStore.loadChannels(src.id)?.let { merged.addAll(it) }
        }
        _channels.value = merged
    }

    private fun guessName(url: String, channels: Int): String {
        val last = url.substringBefore("?").trimEnd('/').substringAfterLast('/')
        return last.ifBlank { "Playlist ($channels)" }
    }

    // ---------- EPG ----------

    fun setEpgUrl(url: String) {
        viewModelScope.launch {
            prefsStore.setEpgUrl(url.trim())
            if (url.isNotBlank()) loadEpg()
        }
    }

    fun setAutoplayLast(v: Boolean) {
        viewModelScope.launch { prefsStore.setAutoplayLast(v) }
    }

    fun loadEpg() {
        val url = _epgUrl.value
        if (url.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            _epgRefreshing.value = true
            try {
                val text = Downloader.getText(url)
                fileStore.saveEpgCache(text)
                _epg.value = XmltvParser.parse(text)
            } catch (_: Exception) {
                val cached = fileStore.loadEpgCache()
                if (cached != null && _epg.value == null) {
                    try {
                        _epg.value = XmltvParser.parse(cached)
                    } catch (_: Exception) {
                    }
                }
            } finally {
                _epgRefreshing.value = false
            }
        }
    }

    // ---------- Favorites / recent / last channel ----------

    fun toggleFavorite(channel: Channel) {
        viewModelScope.launch {
            val cur = _favorites.value.toMutableSet()
            if (cur.contains(channel.url)) cur.remove(channel.url) else cur.add(channel.url)
            _favorites.value = cur
            prefsStore.setFavorites(cur)
        }
    }

    fun isFavorite(channel: Channel): Boolean = _favorites.value.contains(channel.url)

    fun favoriteChannels(): List<Channel> =
        _channels.value.filter { _favorites.value.contains(it.url) }

    fun recentChannels(): List<Channel> =
        _recentUrls.value.mapNotNull { url -> _channels.value.firstOrNull { it.url == url } }

    fun recordPlayback(channel: Channel) {
        viewModelScope.launch {
            _currentChannel.value = channel
            prefsStore.setLastChannel(channel.url)
            val updated = listOf(channel.url) + _recentUrls.value.filterNot { it == channel.url }
            _recentUrls.value = updated
            prefsStore.setRecentUrls(updated)
        }
    }

    fun channelByUrl(url: String?): Channel? =
        url?.let { u -> _channels.value.firstOrNull { it.url == u } }

    fun zap(from: Channel?, direction: Int): Channel? {
        val list = _channels.value
        if (list.isEmpty()) return null
        val idx = from?.let { list.indexOfFirst { c -> c.url == it.url }.takeIf { i -> i >= 0 } }
            ?: (list.indexOfFirst { it.url == _lastChannelUrl.value }.takeIf { i -> i >= 0 } ?: -1)
        val next = if (idx < 0) 0 else (idx + direction + list.size) % list.size
        return list[next]
    }

    fun channelByNumber(number: Int): Channel? =
        _channels.value.firstOrNull { it.number == number }

    fun clearMessage() {
        _message.value = null
    }

    override fun onCleared() {
        PlayerManager.release()
        super.onCleared()
    }
}
