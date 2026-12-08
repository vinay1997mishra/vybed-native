package com.vybed.app.ui.me

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for feedback screenshots (Flutter `mine_social_screens.dart:639,696`). */
class FeedbackScreenshotTest {

    @Test
    fun feedbackScreenshotContentType_jpgPngWebpOnly() {
        assertEquals("image/jpeg", feedbackScreenshotContentType("shot.jpg"))
        assertEquals("image/jpeg", feedbackScreenshotContentType("shot.JPEG"))
        assertEquals("image/png", feedbackScreenshotContentType("shot.png"))
        assertEquals("image/webp", feedbackScreenshotContentType("shot.webp"))
        assertNull(feedbackScreenshotContentType("shot.gif"))
        assertNull(feedbackScreenshotContentType("shot"))
        assertNull(feedbackScreenshotContentType("shot.bmp"))
    }

    @Test
    fun isFeedbackScreenshotTooLarge_fiveMbLimit() {
        assertEquals(5L * 1024L * 1024L, FEEDBACK_SCREENSHOT_MAX_BYTES)
        assertFalse(isFeedbackScreenshotTooLarge(5L * 1024L * 1024L))
        assertTrue(isFeedbackScreenshotTooLarge(5L * 1024L * 1024L + 1L))
    }

    @Test
    fun feedbackScreenshotKey_shape() {
        assertEquals(
            "users/u1/misc/feedback-123.png",
            feedbackScreenshotKey("u1", 123L, "png"),
        )
    }

    @Test
    fun isValidFeedbackMessage_minThreeChars() {
        assertFalse(isValidFeedbackMessage(""))
        assertFalse(isValidFeedbackMessage("ab"))
        assertFalse(isValidFeedbackMessage("   "))
        assertTrue(isValidFeedbackMessage("abc"))
        assertTrue(isValidFeedbackMessage("  abc  "))
    }

    @Test
    fun canSubmitCrashReport_maxFivePerHour() {
        assertEquals(5, CRASH_REPORTS_PER_HOUR)
        val now = 10_000_000L
        assertTrue(canSubmitCrashReport(emptyList(), now))
        assertTrue(canSubmitCrashReport(listOf(now - 1_000L), now))
        assertTrue(
            canSubmitCrashReport(
                listOf(now - 1_000L, now - 2_000L, now - 3_000L, now - 4_000L),
                now,
            ),
        )
        assertFalse(
            canSubmitCrashReport(
                listOf(now - 1_000L, now - 2_000L, now - 3_000L, now - 4_000L, now - 5_000L),
                now,
            ),
        )
        // Reports older than an hour do not count.
        assertTrue(
            canSubmitCrashReport(
                List(5) { now - 3_600_000L - 1L },
                now,
            ),
        )
    }
}
