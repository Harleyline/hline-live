package com.hlinetv.iptv.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request as NpRequest
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.util.concurrent.TimeUnit

/**
 * Resolves YouTube video / live URLs into a playable stream URL
 * (HLS preferred for live channels) using NewPipeExtractor.
 */
object YouTubeExtractor {

    data class Result(val url: String, val isHls: Boolean)

    private class OkHttpDownloader : Downloader() {
        private val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        override fun execute(request: NpRequest): Response {
            val b = okhttp3.Request.Builder().url(request.url())
            request.headers().forEach { (k, vs) -> vs.forEach { v -> b.header(k, v) } }
            when (request.httpMethod()) {
                "POST" -> b.post(
                    okhttp3.RequestBody.create(null, request.dataToSend() ?: ByteArray(0))
                )
                "HEAD" -> b.head()
                else -> b.get()
            }
            client.newCall(b.build()).execute().use { resp ->
                return Response(
                    resp.code,
                    resp.message,
                    resp.headers.toMultimap(),
                    resp.body?.string() ?: "",
                    resp.request.url.toString(),
                )
            }
        }
    }

    @Volatile
    private var initialized = false

    private fun ensureInit() {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    NewPipe.init(OkHttpDownloader())
                    initialized = true
                }
            }
        }
    }

    suspend fun resolve(rawUrl: String): Result? = withContext(Dispatchers.IO) {
        ensureInit()
        try {
            val info = StreamInfo.getInfo(ServiceList.YouTube, rawUrl)
            val hls = info.hlsUrl
            val dash = info.dashMpdUrl
            when {
                !hls.isNullOrEmpty() -> Result(hls, isHls = true)
                !dash.isNullOrEmpty() -> Result(dash, isHls = false)
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }
}
