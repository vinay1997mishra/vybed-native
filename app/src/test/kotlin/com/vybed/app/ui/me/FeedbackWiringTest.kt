package com.vybed.app.ui.me

import com.vybed.app.data.api.FakeBackendApi
import com.vybed.app.data.api.FeedbackHistoryResponse
import com.vybed.app.data.api.FeedbackRow
import com.vybed.app.data.api.SubmitFeedbackResponse
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wiring tests for the Batch 1d feedback work (audit §5.16).
 *
 * The Context-free helpers in FeedbackScreen.kt, with a
 * [FakeBackendApi] standing in for the server:
 * (a) null client -> no call, false / null returned;
 * (b) fake client -> the right BackendApi method, right args;
 * (c) null / not-ok response -> false / null, local list kept.
 */
class FeedbackWiringTest {

    private val userId = "user-1"

    @Test
    fun `submit with null api returns false and makes no call`() = runTest {
        assertFalse(submitFeedbackViaApi(null, userId, "General", "hello"))
    }

    @Test
    fun `submit calls submitFeedback with user category message and device info`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["submitFeedback"] = {
            SubmitFeedbackResponse(
                ok = true,
                feedback = FeedbackRow(id = "f1", category = "Bug report", message = "App crashes", createdAt = 1_767_000_000_000L),
            )
        }
        assertTrue(submitFeedbackViaApi(fake, userId, "Bug report", "App crashes", "Pixel 8 / Android 14"))
        assertEquals(
            listOf(userId, "Bug report", "App crashes", "Pixel 8 / Android 14", null),
            fake.lastCall("submitFeedback")?.args,
        )
    }

    @Test
    fun `submit not-ok and null responses return false`() = runTest {
        val fake = FakeBackendApi()
        // No handler: the fake returns null (transport failure).
        assertFalse(submitFeedbackViaApi(fake, userId, "General", "hello"))
        assertTrue(fake.wasCalled("submitFeedback"))
        // Not-ok: an error body, also false.
        fake.handlers["submitFeedback"] = { SubmitFeedbackResponse(ok = false, error = "feedback_too_short") }
        assertFalse(submitFeedbackViaApi(fake, userId, "General", "hi"))
    }

    @Test
    fun `history calls feedbackHistory and maps rows newest first`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["feedbackHistory"] = {
            FeedbackHistoryResponse(
                ok = true,
                feedback = listOf(
                    FeedbackRow(id = "f2", category = "Feature request", message = "Dark mode", createdAt = 1_767_000_000_000L),
                    FeedbackRow(id = "f1", category = "Bug report", message = "Crash on open", createdAt = 1_766_000_000_000L),
                ),
            )
        }
        val history = feedbackHistoryViaApi(fake, userId)
        assertEquals(listOf(userId), fake.lastCall("feedbackHistory")?.args)
        assertEquals(2, history!!.size)
        assertEquals("Feature request", history[0].category)
        assertEquals("Dark mode", history[0].text)
        assertEquals("Bug report", history[1].category)
        // Dates use the same "yyyy-MM-dd HH:mm" shape as the local list.
        assertTrue(history[0].date.matches(Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}""")))
    }

    @Test
    fun `history null and not-ok responses return null to keep the local list`() = runTest {
        val fake = FakeBackendApi()
        assertNull(feedbackHistoryViaApi(fake, userId))
        assertTrue(fake.wasCalled("feedbackHistory"))
        fake.handlers["feedbackHistory"] = { FeedbackHistoryResponse(ok = false, error = "forbidden") }
        assertNull(feedbackHistoryViaApi(fake, userId))
        assertNull(feedbackHistoryViaApi(null, userId))
    }

    @Test
    fun `feedbackItemFromRow defaults a blank category to General`() {
        val item = feedbackItemFromRow(FeedbackRow(id = "f1", category = "", message = "x", createdAt = 1_767_000_000_000L))
        assertEquals("General", item.category)
        assertEquals("x", item.text)
        assertTrue(item.date.matches(Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}""")))
    }

    @Test
    fun `device info names the device and the Android version`() {
        val info = feedbackDeviceInfo()
        assertTrue(info.contains("Android"))
    }
}
