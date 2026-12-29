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

        val youtubeiApi = ShortsUrlPolicy.shouldBlockRequest(
            url = "https://m.youtube.com/youtubei/v1/next?prettyPrint=false",
            mode = DataSaverMode.EXTREME,
            blockTrackers = true,
            isAuthFlow = false,
        )
        assertEquals(0L, youtubeiApi)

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

    @Test
    fun preloadBatchTracker_rollsOverAtVideoTenAndRepeats() {
        val tracker = com.example.engine.PreloadBatchTracker(initialBatchSize = 10)

        for (i in 1..9) {
            val res = tracker.onVideoVisited("short_$i")
            assertEquals(1, res.batchNumber)
            assertEquals(i, res.positionInBatch)
            assertFalse(res.rolloverTriggered)
        }

        // Duplicate ID must not advance batch counter
        val dup = tracker.onVideoVisited("short_5")
        assertFalse(dup.isNewVideo)
        assertEquals(9, dup.positionInBatch)

        // Reaching video #10 triggers batch #2 rollover immediately
        val tenth = tracker.onVideoVisited("short_10")
        assertTrue(tenth.rolloverTriggered)
        assertEquals(2, tenth.batchNumber)
        assertEquals(0, tenth.positionInBatch)
        assertEquals(10, tenth.totalWatched)

        // Watching videos #11..#20 triggers batch #3
        for (i in 11..19) {
            val res = tracker.onVideoVisited("short_$i")
            assertEquals(2, res.batchNumber)
            assertFalse(res.rolloverTriggered)
        }
        val twentieth = tracker.onVideoVisited("short_20")
        assertTrue(twentieth.rolloverTriggered)
        assertEquals(3, twentieth.batchNumber)
        assertEquals(20, twentieth.totalWatched)
    }

    @Test
    fun preloadBatchTracker_manualTriggerStartsNextBatch() {
        val tracker = com.example.engine.PreloadBatchTracker(initialBatchSize = 10)
        tracker.onVideoVisited("vid_a")
        tracker.onVideoVisited("vid_b")
        val manual = tracker.triggerManualNextBatch()
        assertTrue(manual.rolloverTriggered)
        assertEquals(2, manual.batchNumber)
        assertEquals(0, manual.positionInBatch)
    }

    @Test
    fun topicClassifier_distinguishesSkillAndFunnyShorts() {
        val coding = com.example.engine.TopicClassifier.classify("Tips Coding Kotlin Cepat")
        assertEquals(com.example.data.ShortCategory.CODING, coding)
        assertTrue(coding.isSkill)

        val funny = com.example.engine.TopicClassifier.classify("Kucing lucu bikin ngakak")
        assertEquals(com.example.data.ShortCategory.LUCU, funny)
        assertTrue(funny.isFunny)

        val fromBreakUrl = com.example.engine.TopicClassifier.classify(
            title = "Video acak",
            url = "https://m.youtube.com/hashtag/shortslucu",
        )
        assertEquals(com.example.data.ShortCategory.LUCU, fromBreakUrl)

        assertTrue(ShortsUrlPolicy.isShortsOrRootUrl("https://m.youtube.com/hashtag/shortslucu"))
    }

    @Test
    fun blinkActionDetector_triggersOnlyOnIntentionalDoubleBlinkWithCooldown() {
        val detector = com.example.engine.BlinkActionDetector()

        // Single natural blink -> no trigger
        assertFalse(detector.onEyeProbabilities(0.9f, 0.9f, 1_000L))
        assertFalse(detector.onEyeProbabilities(0.1f, 0.1f, 1_100L))
        assertFalse(detector.onEyeProbabilities(0.9f, 0.9f, 1_260L))

        // Second blink within 1150ms -> triggers!
        assertFalse(detector.onEyeProbabilities(0.05f, 0.08f, 1_520L))
        assertTrue(detector.onEyeProbabilities(0.92f, 0.90f, 1_700L))

        // Immediate follow-up blinks during cooldown -> ignored
        assertFalse(detector.onEyeProbabilities(0.1f, 0.1f, 1_950L))
        assertFalse(detector.onEyeProbabilities(0.9f, 0.9f, 2_100L))
        assertFalse(detector.onEyeProbabilities(0.1f, 0.1f, 2_300L))
        assertFalse(detector.onEyeProbabilities(0.9f, 0.9f, 2_450L))
    }

    @Test
    fun blinkActionDetector_ignoresSlowEyeClosureAndNullProbabilities() {
        val detector = com.example.engine.BlinkActionDetector()

        // Null probabilities never trigger
        assertFalse(detector.onEyeProbabilities(null, 0.1f, 1_000L))
        assertFalse(detector.onEyeProbabilities(0.1f, null, 1_200L))

        // Very slow closure (>950ms, e.g. resting eyes) -> ignored
        assertFalse(detector.onEyeProbabilities(0.1f, 0.1f, 2_000L))
        assertFalse(detector.onEyeProbabilities(0.9f, 0.9f, 3_400L))

        // Next quick blink alone should not pair with the slow closure
        assertFalse(detector.onEyeProbabilities(0.1f, 0.1f, 3_650L))
        assertFalse(detector.onEyeProbabilities(0.9f, 0.9f, 3_800L))
    }
}
