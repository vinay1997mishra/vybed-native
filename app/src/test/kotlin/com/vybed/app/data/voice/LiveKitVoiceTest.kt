package com.vybed.app.data.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * LiveKit voice tests — pure logic, no Android runtime, no engine,
 * no network:
 *
 * - [liveKitRoomNameForRoom] / [liveKitRoomNameForCall]: room aur
 *   DM call ke naam alag-alag prefix se bante hain, taaki room aur
 *   call kabhi ek LiveKit room me na milein.
 * - [parseLiveKitTokenResponse]: token endpoint ka JSON — valid,
 *   ok:false, adhura, aur galat JSON.
 * - [LiveKitVoiceConfig]: backend URL default null hai (Phase 4
 *   config se set karega); tab tak join NotReady deta hai.
 */
class LiveKitVoiceTest {

    @Test
    fun roomNames_roomAndCallNeverCollide() {
        assertEquals("room-91000001", liveKitRoomNameForRoom("91000001"))
        assertEquals("call-abc123", liveKitRoomNameForCall("abc123"))
        // Ek hi id room me aur call me alag naam deti hai.
        assertFalse(liveKitRoomNameForRoom("42") == liveKitRoomNameForCall("42"))
    }

    @Test
    fun parseTokenResponse_valid() {
        val parsed = parseLiveKitTokenResponse(
            """{"ok":true,"token":"tok-xyz","url":"ws://1.2.3.4:7880","room":"room-7","identity":"91000001"}""",
        )
        assertTrue(parsed?.ok == true)
        assertEquals("tok-xyz", parsed?.token)
        assertEquals("ws://1.2.3.4:7880", parsed?.url)
        assertEquals("room-7", parsed?.room)
        assertEquals("91000001", parsed?.identity)
    }

    @Test
    fun parseTokenResponse_okFalseAndUnknownFields() {
        val parsed = parseLiveKitTokenResponse(
            """{"ok":false,"error":"forbidden","extra_future_field":123}""",
        )
        assertFalse(parsed?.ok == true)
        // Unknown fields ignore hote hain (VybeDJson ignoreUnknownKeys).
        assertEquals("", parsed?.token)
    }

    @Test
    fun parseTokenResponse_urlNullParses() {
        // Backend par LIVEKIT_URL set nahi ho to url null aata hai —
        // parse fail nahi hona chahiye, token phir bhi valid hota hai.
        val parsed = parseLiveKitTokenResponse(
            """{"ok":true,"token":"tok-xyz","url":null,"room":"room-7","identity":"91000001","livekit_configured":true,"expires_in_seconds":21600}""",
        )
        assertTrue(parsed?.ok == true)
        assertEquals("tok-xyz", parsed?.token)
        assertNull(parsed?.url)
    }

    @Test
    fun parseTokenResponse_malformedIsNull() {
        assertNull(parseLiveKitTokenResponse("not json"))
        assertNull(parseLiveKitTokenResponse(""))
        assertNull(parseLiveKitTokenResponse("""{"ok":true,"token":}"""))
    }

    @Test
    fun configDefaults_backendNotConfiguredYet() {
        assertNull(LiveKitVoiceConfig.backendBaseUrl)
    }

    @Test
    fun noiseCaptureOptions_allPakkaOn() {
        // Background noise pakka on (2026-12-19).
        assertTrue(NOISE_CAPTURE_OPTIONS.noiseSuppression)
        assertTrue(NOISE_CAPTURE_OPTIONS.echoCancellation)
        assertTrue(NOISE_CAPTURE_OPTIONS.autoGainControl)
        assertTrue(NOISE_CAPTURE_OPTIONS.highPassFilter)
        assertTrue(NOISE_CAPTURE_OPTIONS.typingNoiseDetection)
    }

    @Test
    fun micPublishFailedMessage_isSmallAndGeneric() {
        // User ko sirf chhota generic message — server/engine ka
        // naam ya technical detail kabhi nahi.
        assertEquals("Mic could not turn on, try again", MIC_PUBLISH_FAILED_MESSAGE)
        assertFalse(MIC_PUBLISH_FAILED_MESSAGE.contains("LiveKit", ignoreCase = true))
        assertFalse(MIC_PUBLISH_FAILED_MESSAGE.contains("publish", ignoreCase = true))
        assertFalse(MIC_PUBLISH_FAILED_MESSAGE.contains("track", ignoreCase = true))
    }
}
