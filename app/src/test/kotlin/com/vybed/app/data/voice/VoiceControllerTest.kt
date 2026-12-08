package com.vybed.app.data.voice

import com.vybed.app.data.session.deviceKeyFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * LiveKit wiring tests (2026-12-08) — pure logic, no Android
 * runtime, no engine, no network:
 *
 * - [voiceJoinReady]: join ki koshish sirf tab jab backend URL +
 *   session JWT + device id teenon hon. Koi bhi ek missing ho to
 *   join ki koshish hi nahi hoti (network ko chhua bhi nahi jata).
 * - [deviceKeyFor]: stored device key wapas milta hai; khaali ho
 *   to naya UUID banta hai.
 */
class VoiceControllerTest {

    @Test
    fun joinReady_allPresent() {
        assertTrue(voiceJoinReady("http://1.2.3.4:8080", "sess-abc", "dev-123"))
    }

    @Test
    fun joinReady_missingBackendUrl() {
        assertFalse(voiceJoinReady(null, "sess-abc", "dev-123"))
        assertFalse(voiceJoinReady("", "sess-abc", "dev-123"))
        assertFalse(voiceJoinReady("   ", "sess-abc", "dev-123"))
    }

    @Test
    fun joinReady_missingSessionToken() {
        // Login nahi hua — voice join ki koshish hi nahi hoti.
        assertFalse(voiceJoinReady("http://1.2.3.4:8080", null, "dev-123"))
        assertFalse(voiceJoinReady("http://1.2.3.4:8080", "", "dev-123"))
    }

    @Test
    fun joinReady_missingDeviceId() {
        assertFalse(voiceJoinReady("http://1.2.3.4:8080", "sess-abc", null))
        assertFalse(voiceJoinReady("http://1.2.3.4:8080", "sess-abc", ""))
    }

    @Test
    fun joinReady_allMissing() {
        assertFalse(voiceJoinReady(null, null, null))
    }

    @Test
    fun deviceKeyFor_storedKeyKept() {
        assertEquals("dev-123", deviceKeyFor("dev-123"))
        // Aas-paas ki khaali jagah hat jati hai, key wahi rehti hai.
        assertEquals("dev-123", deviceKeyFor("  dev-123  "))
    }

    @Test
    fun deviceKeyFor_blankGeneratesUuid() {
        val first = deviceKeyFor(null)
        val second = deviceKeyFor("")
        assertTrue(first.isNotBlank())
        assertTrue(second.isNotBlank())
        // Har baar naya UUID — do khaali call ek key nahi deti.
        assertNotEquals(first, second)
    }
}
