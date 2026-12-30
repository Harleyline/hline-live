package com.hlinetv.iptv

import com.hlinetv.iptv.data.Channel
import com.hlinetv.iptv.data.M3UParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 验证 P0 核心功能：国内 .txt 直播源解析、# 多线路拆分、管道符 Header 与 M3U 回归兼容性。
 */
class P0FeaturesTest {

    @Test
    fun parseTxtGenreAndMultiLineHashUrls() {
        val txt = """
            央视频道,#genre#
            CCTV-1 综合,http://example.com/cctv1-a.m3u8#http://example.com/cctv1-b.m3u8#http://example.com/cctv1-c.m3u8
            CCTV-2 财经,http://example.com/cctv2.m3u8|User-Agent=HLineTest&Referer=http://ref.example.com

            卫视频道,#genre#
            湖南卫视,http://example.com/hn1.m3u8
            湖南卫视,http://example.com/hn2.m3u8
        """.trimIndent()

        val channels = M3UParser.parse(txt, sourceId = "src-txt")
        assertEquals(6, channels.size)

        val cctv1 = channels.filter { it.name == "CCTV-1 综合" }
        assertEquals(3, cctv1.size)
        assertTrue(cctv1.all { it.group == "央视频道" && it.sourceId == "src-txt" })
        assertEquals(
            listOf(
                "http://example.com/cctv1-a.m3u8",
                "http://example.com/cctv1-b.m3u8",
                "http://example.com/cctv1-c.m3u8",
            ),
            cctv1.map { it.url },
        )

        val cctv2 = channels.first { it.name == "CCTV-2 财经" }
        assertEquals("http://example.com/cctv2.m3u8", cctv2.url)
        assertEquals("HLineTest", cctv2.userAgent)
        assertEquals("http://ref.example.com", cctv2.referrer)

        val hnLines = channels.filter { it.name == "湖南卫视" }
        assertEquals(2, hnLines.size)
        assertTrue(hnLines.all { it.group == "卫视频道" })
    }

    @Test
    fun parseStandardM3uStillWorks() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="cctv1" tvg-name="CCTV1" group-title="央视",CCTV-1
            http://example.com/m3u-cctv1.m3u8
        """.trimIndent()

        val channels = M3UParser.parse(m3u, sourceId = "src-m3u")
        assertEquals(1, channels.size)
        assertEquals("央视", channels[0].group)
        assertEquals("CCTV-1", channels[0].name)
        assertEquals("http://example.com/m3u-cctv1.m3u8", channels[0].url)
    }

    @Test
    fun channelAllUrlsCombinesPrimaryAndBackups() {
        val ch = Channel(
            name = "Test",
            group = "G",
            url = "http://a.m3u8",
            backupUrls = listOf("http://b.m3u8", "http://c.m3u8"),
        )
        assertEquals(
            listOf("http://a.m3u8", "http://b.m3u8", "http://c.m3u8"),
            ch.allUrls,
        )
    }
}
