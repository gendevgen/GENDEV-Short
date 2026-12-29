package com.example

import com.example.data.DataSaverMode
import com.example.engine.FormatUtils
import com.example.engine.ShortsUrlPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GendevShortUnitTest {

    @Test
    fun formatUtils_formatsBytesAndKbProperly() {
        assertEquals("512 KB", FormatUtils.formatKbSaved(512L))
        assertEquals("2.0 MB", FormatUtils.formatKbSaved(2048L))
        assertEquals("500 B", FormatUtils.formatBytes(500L))
        assertEquals("4 KB", FormatUtils.formatBytes(4096L))
    }

    @Test
    fun dataSaver_blocksTrackersWhenEnabledAndAllowsVideoStreams() {
        val blockedTracker = ShortsUrlPolicy.shouldBlockRequest(
            url = "https://googleads.g.doubleclick.net/pagead/id",
            mode = DataSaverMode.BALANCED,
            blockTrackers = true,
            isAuthFlow = false,
        )
        assertTrue(blockedTracker > 0L)

        val videoStream = ShortsUrlPolicy.shouldBlockRequest(
            url = "https://rr3---sn-abcd.googlevideo.com/videoplayback?id=123",
            mode = DataSaverMode.EXTREME,
            blockTrackers = true,
            isAuthFlow = false,
        )
        assertEquals(0L, videoStream)

        val normalMode = ShortsUrlPolicy.shouldBlockRequest(
            url = "https://googleads.g.doubleclick.net/pagead/id",
            mode = DataSaverMode.NORMAL,
            blockTrackers = true,
            isAuthFlow = false,
        )
        assertEquals(0L, normalMode)
    }

    @Test
    fun authFlow_neverBlocksGoogleLoginRequests() {
        val blocked = ShortsUrlPolicy.shouldBlockRequest(
            url = "https://googleads.g.doubleclick.net/something",
            mode = DataSaverMode.EXTREME,
            blockTrackers = true,
            isAuthFlow = true,
        )
        assertEquals(0L, blocked)
    }

    @Test
    fun cleanUserAgent_removesWebViewToken() {
        val raw = "Mozilla/5.0 (Linux; Android 14; Pixel 8; wv) AppleWebKit/537.36 Version/4.0 Chrome/126.0.0.0 Mobile Safari/537.36"
        val cleaned = ShortsUrlPolicy.cleanUserAgent(raw)
        assertFalse(cleaned.contains("; wv"))
        assertFalse(cleaned.contains("Version/4.0"))
        assertTrue(cleaned.contains("Chrome/126.0.0.0"))
    }
}
