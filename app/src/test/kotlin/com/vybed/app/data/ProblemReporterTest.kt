package com.vybed.app.data

import com.vybed.app.data.api.FakeBackendApi
import com.vybed.app.data.api.ProblemReportResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ghost2 problem report (2026-12-19): ek hi problem 60 second me
 * dobara nahi jati, route me lambi id chhupati hai, login na ho to
 * kuch nahi jata.
 */
class ProblemReporterTest {

    @Test
    fun report_sendsOnceAndDedupesRepeats() {
        val backend = FakeBackendApi()
        backend.handlers["submitProblemReport"] = { ProblemReportResponse(ok = true) }
        ProblemReporter.resetForTest()
        ProblemReporter.configure(backend) { "user-1" }
        assertTrue(
            ProblemReporter.report(
                type = "gift_stuck",
                route = "/api/gifts/send",
                durationMs = 12000L,
                giftId = "g1",
                roomId = "r1",
            ),
        )
        assertFalse(
            ProblemReporter.report(
                type = "gift_stuck",
                route = "/api/gifts/send",
                durationMs = 13000L,
                giftId = "g1",
                roomId = "r1",
            ),
        )
        // Bhejna async hai — call aane tak thoda ruko.
        val deadline = System.currentTimeMillis() + 3000L
        while (backend.callsTo("submitProblemReport").isEmpty() &&
            System.currentTimeMillis() < deadline
        ) {
            Thread.sleep(20L)
        }
        assertEquals(1, backend.callsTo("submitProblemReport").size)
        assertEquals(
            "gift_stuck",
            backend.callsTo("submitProblemReport").first().args[1],
        )
        ProblemReporter.resetForTest()
    }

    @Test
    fun report_noUserNoSend() {
        val backend = FakeBackendApi()
        ProblemReporter.resetForTest()
        ProblemReporter.configure(backend) { "" }
        assertFalse(ProblemReporter.report(type = "freeze", durationMs = 4000L))
        ProblemReporter.resetForTest()
    }

    @Test
    fun problemRoute_hidesLongIds() {
        assertEquals(
            "/api/rooms/:id/poll",
            ProblemReporter.problemRoute("/api/rooms/1234567890123456789012345/poll?x=1"),
        )
        assertEquals("/api/gifts/send", ProblemReporter.problemRoute("/api/gifts/send"))
    }
}
