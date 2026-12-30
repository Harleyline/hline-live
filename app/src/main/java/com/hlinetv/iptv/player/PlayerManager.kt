package com.hlinetv.iptv.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import com.hlinetv.iptv.data.Channel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.net.URLDecoder
import java.util.concurrent.atomic.AtomicLong

enum class PlaybackState {
    IDLE,
    RESOLVING,
    BUFFERING,
    PLAYING,
    RECONNECTING,
    ERROR,
}

enum class ActiveEngine {
    NONE,
    EXO,
}

@OptIn(UnstableApi::class)
enum class AspectMode(val labelZh: String, val labelEn: String, val resizeMode: Int) {
    FIT("原始比例", "Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    FILL("铺满屏幕", "Fill", AspectRatioFrameLayout.RESIZE_MODE_FILL),
    ZOOM("裁切全屏", "Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
}

@Immutable
data class AudioTrackOption(
    val id: String,
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val selected: Boolean,
)

/**
 * 纯净 ExoPlayer IPTV 直播播放管理器：
 * - 支持内联管道符请求头（`url|User-Agent=...&Referer=...`）
 * - 支持静默后台 3 档协议/UA 重试 + 同频道多线路自动切换
 * - 支持画面比例、硬解/软解切换与多音轨选择
 */
@OptIn(UnstableApi::class)
object PlayerManager {

    const val DEFAULT_UA = "VLC/3.0.20 LibVLC/3.0.20"
    private const val CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private const val LAVF_UA = "Lavf/60.16.100"

    private val crashHandler = CoroutineExceptionHandler { _, t ->
        setFailure("EXO-999", buildDiagnosticSummary("Uncaught: ${t.javaClass.simpleName}: ${t.message.orEmpty().take(80)}"))
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + crashHandler)
    private val playSeq = AtomicLong(0L)
    private var playJob: Job? = null
    private var retryJob: Job? = null

    private var directRetryTier = 0
    private val exoFailNotes = ArrayList<String>()

    @Volatile
    var currentChannel: Channel? = null
        private set

    @Volatile
    private var backgroundChannel: Channel? = null
    @Volatile
    private var backgroundLineIndex: Int = 0

    @Volatile private var activeCleanUrl: String = ""
    @Volatile private var activeStreamUserAgent: String? = null
    @Volatile private var activeStreamCookie: String? = null
    @Volatile private var activeStreamReferer: String? = null
    @Volatile private var activeStreamOrigin: String? = null

    private var player: ExoPlayer? = null

    private val _playingChannel = MutableStateFlow<Channel?>(null)
    val playingChannel: StateFlow<Channel?> = _playingChannel

    private val _playbackState = MutableStateFlow(PlaybackState.IDLE)
    val playbackState: StateFlow<PlaybackState> = _playbackState

    private val _activeEngine = MutableStateFlow(ActiveEngine.NONE)
    val activeEngine: StateFlow<ActiveEngine> = _activeEngine

    private val _videoQuality = MutableStateFlow<String?>(null)
    val videoQuality: StateFlow<String?> = _videoQuality

    private val _statusHint = MutableStateFlow<String?>(null)
    val statusHint: StateFlow<String?> = _statusHint

    private val _errorCode = MutableStateFlow<String?>(null)
    val errorCode: StateFlow<String?> = _errorCode

    private val _errorDetail = MutableStateFlow<String?>(null)
    val errorDetail: StateFlow<String?> = _errorDetail

    private val _activeLineIndex = MutableStateFlow(0)
    val activeLineIndex: StateFlow<Int> = _activeLineIndex

    private val _totalLines = MutableStateFlow(1)
    val totalLines: StateFlow<Int> = _totalLines

    private val _aspectMode = MutableStateFlow(AspectMode.FIT)
    val aspectMode: StateFlow<AspectMode> = _aspectMode

    private val _preferSoftwareDecode = MutableStateFlow(false)
    val preferSoftwareDecode: StateFlow<Boolean> = _preferSoftwareDecode

    private val _audioTracks = MutableStateFlow<List<AudioTrackOption>>(emptyList())
    val audioTracks: StateFlow<List<AudioTrackOption>> = _audioTracks

    private val _playerVersion = MutableStateFlow(0)
    val playerVersion: StateFlow<Int> = _playerVersion

    private val listener = object : Player.Listener {
        override fun onTracksChanged(tracks: Tracks) {
            if (_activeEngine.value != ActiveEngine.EXO) return
            val options = ArrayList<AudioTrackOption>()
            tracks.groups.forEachIndexed { gIdx, group ->
                if (group.type != C.TRACK_TYPE_AUDIO) return@forEachIndexed
                for (tIdx in 0 until group.length) {
                    if (!group.isTrackSupported(tIdx)) continue
                    val fmt = group.getTrackFormat(tIdx)
                    val lang = fmt.language?.takeIf { it.isNotBlank() && it != "und" }
                    val lbl = fmt.label?.takeIf { it.isNotBlank() }
                    val ch = fmt.channelCount.takeIf { it > 0 }?.let { "${it}ch" }
                    val name = listOfNotNull(lbl, lang?.uppercase(), ch).joinToString(" · ")
                        .ifBlank { "Track ${options.size + 1}" }
                    options.add(
                        AudioTrackOption(
                            id = "$gIdx:$tIdx",
                            label = name,
                            groupIndex = gIdx,
                            trackIndex = tIdx,
                            selected = group.isTrackSelected(tIdx),
                        )
                    )
                }
            }
            _audioTracks.value = options
        }

        override fun onPlaybackStateChanged(state: Int) {
            if (_activeEngine.value != ActiveEngine.EXO) return
            when (state) {
                Player.STATE_BUFFERING -> {
                    if (_playbackState.value != PlaybackState.RESOLVING &&
                        _playbackState.value != PlaybackState.RECONNECTING
                    ) {
                        _playbackState.value = PlaybackState.BUFFERING
                    }
                }
                Player.STATE_READY -> {
                    directRetryTier = 0
                    _errorCode.value = null
                    _errorDetail.value = null
                    _statusHint.value = null
                    _playbackState.value = PlaybackState.PLAYING
                }
                Player.STATE_ENDED -> {
                    attemptDirectFallback("EXO-402", "Stream ended")
                }
                Player.STATE_IDLE -> {
                    if (_playbackState.value == PlaybackState.PLAYING) {
                        _playbackState.value = PlaybackState.IDLE
                    }
                }
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (_activeEngine.value != ActiveEngine.EXO) return
            val h = videoSize.height
            _videoQuality.value = when {
                h >= 2100 -> "4K"
                h >= 1000 -> "1080p"
                h >= 700 -> "720p"
                h >= 500 -> "540p"
                h > 0 -> "SD"
                else -> null
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (_activeEngine.value != ActiveEngine.EXO) return
            val httpCode = findHttpStatusCode(error)
            val errDesc = if (httpCode != null) "HTTP $httpCode (${error.errorCodeName})" else error.errorCodeName
            exoFailNotes.add("T$directRetryTier:${httpCode?.let { "HTTP$it" } ?: error.errorCodeName}")
            attemptDirectFallback("EXO-401", errDesc)
        }
    }

    private fun findHttpStatusCode(t: Throwable?): Int? {
        var cur = t
        var depth = 0
        while (cur != null && depth < 8) {
            if (cur is HttpDataSource.InvalidResponseCodeException) return cur.responseCode
            cur = cur.cause
            depth++
        }
        return null
    }

    fun ensure(context: Context): ExoPlayer {
        val existing = player
        if (existing != null) return existing
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 10_000,
                /* maxBufferMs = */ 45_000,
                /* bufferForPlaybackMs = */ 800,
                /* bufferForPlaybackAfterRebufferMs = */ 2_000,
            )
            .build()
        val renderersFactory = DefaultRenderersFactory(context.applicationContext)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(
                if (_preferSoftwareDecode.value) {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                } else {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                }
            )
        val newPlayer = ExoPlayer.Builder(context.applicationContext, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(HeadersDataSourceFactory()))
            .setLoadControl(loadControl)
            .build()
        newPlayer.addListener(listener)
        player = newPlayer
        return newPlayer
    }

    fun setAspectMode(mode: AspectMode) {
        _aspectMode.value = mode
    }

    fun setSoftwareDecode(context: Context, enabled: Boolean) {
        if (_preferSoftwareDecode.value == enabled) return
        _preferSoftwareDecode.value = enabled
        val ch = currentChannel
        val lineIdx = _activeLineIndex.value
        player?.removeListener(listener)
        player?.release()
        player = null
        ensure(context)
        _playerVersion.value++
        if (ch != null) {
            play(context, ch, lineIndex = lineIdx)
        }
    }

    fun selectAudioTrack(option: AudioTrackOption) {
        val p = player ?: return
        val group = p.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        p.trackSelectionParameters = p.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .addOverride(TrackSelectionOverride(group.mediaTrackGroup, listOf(option.trackIndex)))
            .build()
    }

    fun switchLine(context: Context, index: Int) {
        val ch = currentChannel ?: return
        val urls = ch.allUrls
        if (index !in urls.indices) return
        play(context, ch, lineIndex = index)
    }

    fun play(context: Context, channel: Channel, lineIndex: Int = 0) {
        val p = ensure(context)
        val seq = playSeq.incrementAndGet()
        playJob?.cancel()
        retryJob?.cancel()
        directRetryTier = 0
        exoFailNotes.clear()

        val urls = channel.allUrls
        val safeLine = lineIndex.coerceIn(0, (urls.size - 1).coerceAtLeast(0))
        _activeLineIndex.value = safeLine
        _totalLines.value = urls.size
        _audioTracks.value = emptyList()

        activeStreamUserAgent = null
        activeStreamCookie = null
        activeStreamReferer = null
        activeStreamOrigin = null
        activeCleanUrl = ""
        currentChannel = channel
        _playingChannel.value = channel
        _videoQuality.value = null
        _statusHint.value = null
        _errorCode.value = null
        _errorDetail.value = null

        playJob = scope.launch {
            try {
                val activeUrl = urls[safeLine]
                _activeEngine.value = ActiveEngine.EXO
                prepareDirectHeaders(channel, activeUrl)
                val isHls = activeCleanUrl.contains(".m3u8", ignoreCase = true)
                startStream(p, activeCleanUrl, forceHls = isHls)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (playSeq.get() != seq) return@launch
                setFailure("EXO-999", buildDiagnosticSummary("Play crash: ${t.javaClass.simpleName}: ${t.message.orEmpty().take(80)}"))
            }
        }
    }

    private fun prepareDirectHeaders(ch: Channel, rawUrl: String = ch.url) {
        val pipeIdx = rawUrl.indexOf('|')
        activeCleanUrl = if (pipeIdx > 0) rawUrl.substring(0, pipeIdx).trim() else rawUrl.trim()
        var ua = ch.userAgent
        var ref = ch.referrer
        var origin = ch.origin
        var cookie = ch.cookie
        if (pipeIdx > 0 && pipeIdx + 1 < rawUrl.length) {
            rawUrl.substring(pipeIdx + 1).split('&').forEach { part ->
                val eq = part.indexOf('=')
                if (eq > 0) {
                    val k = part.substring(0, eq).trim().lowercase()
                    val vRaw = part.substring(eq + 1).trim()
                    val v = runCatching { URLDecoder.decode(vRaw, "UTF-8") }.getOrDefault(vRaw).trim()
                    when (k) {
                        "user-agent" -> if (v.isNotEmpty()) ua = v
                        "referer", "referrer" -> if (v.isNotEmpty()) ref = v
                        "origin" -> if (v.isNotEmpty()) origin = v
                        "cookie" -> if (v.isNotEmpty()) cookie = v
                    }
                }
            }
        }
        activeStreamUserAgent = ua
        activeStreamReferer = ref
        activeStreamOrigin = origin
        activeStreamCookie = cookie
    }

    private fun setFailure(code: String, detail: String) {
        _statusHint.value = null
        _errorCode.value = code
        _errorDetail.value = detail
        _playbackState.value = PlaybackState.ERROR
    }

    private fun buildDiagnosticSummary(primaryReason: String): String {
        val parts = ArrayList<String>(3)
        parts.add(primaryReason)
        if (exoFailNotes.isNotEmpty()) {
            parts.add("Exo: ${exoFailNotes.joinToString(", ")}")
        }
        val ch = currentChannel
        if (ch != null) {
            val host = runCatching { Uri.parse(activeCleanUrl.ifBlank { ch.url }).host }.getOrNull()
            if (!host.isNullOrBlank()) parts.add("Host: $host")
        }
        return parts.joinToString("\n")
    }

    fun retry(context: Context) {
        val ch = currentChannel ?: return
        play(context, ch, lineIndex = _activeLineIndex.value)
    }

    private fun startStream(p: ExoPlayer, uri: String, forceHls: Boolean = false) {
        try {
            _playbackState.value = PlaybackState.BUFFERING
            val builder = MediaItem.Builder().setUri(uri)
            if (forceHls) {
                builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            } else if (uri.contains(".mpd", ignoreCase = true)) {
                builder.setMimeType(MimeTypes.APPLICATION_MPD)
            }
            p.setMediaItem(builder.build())
            p.volume = 1f
            p.prepare()
            p.playWhenReady = true
        } catch (t: Throwable) {
            setFailure("EXO-400", "${t.javaClass.simpleName}: ${t.message ?: "Invalid stream URL"}")
        }
    }

    /**
     * 静默后台兼容重试 + 自动切换同频道备选线路，不向用户弹出内部协议提示。
     */
    private fun attemptDirectFallback(code: String, reason: String) {
        val ch = currentChannel
        val p = player
        if (ch == null || p == null) {
            setFailure(code, buildDiagnosticSummary(reason))
            return
        }
        if (directRetryTier >= 2) {
            val urls = ch.allUrls
            val nextLine = _activeLineIndex.value + 1
            if (nextLine < urls.size) {
                directRetryTier = 0
                _activeLineIndex.value = nextLine
                val seq = playSeq.get()
                _statusHint.value = null
                _playbackState.value = PlaybackState.BUFFERING
                retryJob?.cancel()
                retryJob = scope.launch {
                    delay(120)
                    if (playSeq.get() != seq) return@launch
                    prepareDirectHeaders(ch, urls[nextLine])
                    val isHls = activeCleanUrl.contains(".m3u8", ignoreCase = true)
                    startStream(p, activeCleanUrl, forceHls = isHls)
                }
                return
            }
            setFailure(code, buildDiagnosticSummary(reason))
            return
        }
        directRetryTier++
        val tier = directRetryTier
        val seq = playSeq.get()
        _statusHint.value = null
        _playbackState.value = PlaybackState.BUFFERING
        retryJob?.cancel()
        retryJob = scope.launch {
            delay(120)
            if (playSeq.get() != seq) return@launch
            val url = activeCleanUrl.ifBlank { ch.url }
            when (tier) {
                1 -> {
                    activeStreamUserAgent = CHROME_UA
                    startStream(p, url, forceHls = true)
                }
                else -> {
                    activeStreamUserAgent = LAVF_UA
                    startStream(p, url, forceHls = false)
                }
            }
        }
    }

    fun pause() {
        // 取消正在进行的切台/静默重试协程，防止退后台后 120ms 回调再次拉起播放出声
        playSeq.incrementAndGet()
        playJob?.cancel()
        retryJob?.cancel()
        player?.let { p ->
            p.volume = 0f
            p.playWhenReady = false
            p.pause()
        }
    }

    fun resume() {
        if (_activeEngine.value == ActiveEngine.EXO) {
            player?.let { p ->
                p.volume = 1f
                p.playWhenReady = true
            }
        }
    }

    /**
     * 退到后台（例如按 Home 键回到 HLine Home 桌面）时彻底释放 ExoPlayer 与硬件解码器，
     * 既杜绝后台声音残留，也避免在单解码器电视上抢占桌面航拍壁纸的硬件解码器。
     */
    fun suspendToBackground() {
        val ch = currentChannel
        val line = _activeLineIndex.value
        backgroundChannel = ch
        backgroundLineIndex = line
        playSeq.incrementAndGet()
        playJob?.cancel()
        retryJob?.cancel()
        player?.let { p ->
            p.volume = 0f
            p.playWhenReady = false
            p.removeListener(listener)
            p.stop()
            p.release()
        }
        player = null
        _playerVersion.value++
    }

    /**
     * 从后台重新切回前台时自动恢复上次正在播放的频道。
     */
    fun resumeFromBackground(context: Context) {
        val ch = backgroundChannel
        if (ch != null) {
            val line = backgroundLineIndex
            backgroundChannel = null
            play(context, ch, lineIndex = line)
        } else {
            resume()
        }
    }

    fun stop() {
        backgroundChannel = null
        playSeq.incrementAndGet()
        playJob?.cancel()
        retryJob?.cancel()
        player?.let { p ->
            p.volume = 0f
            p.playWhenReady = false
            p.stop()
            p.clearMediaItems()
        }
        currentChannel = null
        exoFailNotes.clear()
        activeCleanUrl = ""
        activeStreamUserAgent = null
        activeStreamCookie = null
        activeStreamReferer = null
        activeStreamOrigin = null
        _playingChannel.value = null
        _activeEngine.value = ActiveEngine.NONE
        _videoQuality.value = null
        _statusHint.value = null
        _errorCode.value = null
        _errorDetail.value = null
        _playbackState.value = PlaybackState.IDLE
    }

    fun release() {
        backgroundChannel = null
        playSeq.incrementAndGet()
        playJob?.cancel()
        retryJob?.cancel()
        player?.let { p ->
            p.volume = 0f
            p.playWhenReady = false
            p.removeListener(listener)
            p.stop()
            p.release()
        }
        player = null
        currentChannel = null
        exoFailNotes.clear()
        activeCleanUrl = ""
        activeStreamUserAgent = null
        activeStreamCookie = null
        activeStreamReferer = null
        activeStreamOrigin = null
        _playingChannel.value = null
        _activeEngine.value = ActiveEngine.NONE
        _videoQuality.value = null
        _statusHint.value = null
        _errorCode.value = null
        _errorDetail.value = null
        _playbackState.value = PlaybackState.IDLE
    }

    private class HeadersDataSourceFactory : DataSource.Factory {
        override fun createDataSource(): DataSource {
            val ch = currentChannel
            val ua = (activeStreamUserAgent ?: ch?.userAgent ?: DEFAULT_UA)
                .replace("\r", "").replace("\n", "").trim().ifBlank { DEFAULT_UA }
            val factory = DefaultHttpDataSource.Factory()
                .setUserAgent(ua)
                .setConnectTimeoutMs(12_000)
                .setReadTimeoutMs(15_000)
                .setAllowCrossProtocolRedirects(true)
            val headers = HashMap<String, String>()
            val ref = (activeStreamReferer ?: ch?.referrer)?.replace("\r", "")?.replace("\n", "")?.trim()
            if (!ref.isNullOrBlank()) headers["Referer"] = ref
            val origin = (activeStreamOrigin ?: ch?.origin)?.replace("\r", "")?.replace("\n", "")?.trim()
            if (!origin.isNullOrBlank()) headers["Origin"] = origin
            val cookie = (activeStreamCookie ?: ch?.cookie)?.replace("\r", "")?.replace("\n", "")?.trim()
            if (!cookie.isNullOrBlank()) headers["Cookie"] = cookie
            if (headers.isNotEmpty()) {
                factory.setDefaultRequestProperties(headers)
            }
            return factory.createDataSource()
        }
    }
}
