package com.hlinetv.iptv.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.hlinetv.iptv.data.Channel
import com.hlinetv.iptv.data.YouTubeExtractor

/**
 * Single shared ExoPlayer instance. Data sources read the current channel's
 * per-channel HTTP headers (from #EXTVLCOPT) at creation time.
 */
object PlayerManager {

    const val DEFAULT_UA = "VLC/3.0.20 LibVLC/3.0.20"

    @Volatile
    var currentChannel: Channel? = null
        private set

    private var player: ExoPlayer? = null

    fun ensure(context: Context): ExoPlayer {
        val existing = player
        if (existing != null) return existing
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 30_000,
                /* maxBufferMs = */ 120_000,
                /* bufferForPlaybackMs = */ 1_500,
                /* bufferForPlaybackAfterRebufferMs = */ 4_000,
            )
            .build()
        val newPlayer = ExoPlayer.Builder(context.applicationContext)
            .setMediaSourceFactory(DefaultMediaSourceFactory(HeadersDataSourceFactory()))
            .setLoadControl(loadControl)
            .build()
        player = newPlayer
        return newPlayer
    }

    fun release() {
        player?.release()
        player = null
    }

    suspend fun play(channel: Channel, onResolved: (ExoPlayer) -> Unit): Boolean {
        currentChannel = channel
        val p = player ?: return false
        val url = if (channel.isYoutube) {
            val resolved = YouTubeExtractor.resolve(channel.url) ?: return false
            resolved.url
        } else {
            channel.url
        }
        val item = MediaItem.Builder().setUri(url).build()
        p.setMediaItem(item)
        p.prepare()
        p.playWhenReady = true
        onResolved(p)
        return true
    }

    fun pause() {
        player?.playWhenReady = false
    }

    fun resume() {
        player?.playWhenReady = true
    }

    private class HeadersDataSourceFactory : DataSource.Factory {
        override fun createDataSource(): DataSource {
            val ch = currentChannel
            val factory = DefaultHttpDataSource.Factory()
                .setUserAgent(ch?.userAgent ?: DEFAULT_UA)
                .setConnectTimeoutMs(15_000)
                .setReadTimeoutMs(15_000)
                .setAllowCrossProtocolRedirects(true)
            ch?.referrer?.let { factory.setDefaultRequestProperties(mapOf("Referer" to it)) }
            return factory.createDataSource()
        }
    }
}
