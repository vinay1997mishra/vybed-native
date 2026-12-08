package com.vybed.app.ui.call

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests for the ringtone list + in-app player (Batch 2, §3.3 rows
 * 54-57). The player runs against a fake [CallAudioBackend] — the
 * Media3 backend is compile-checked by CI only (ExoPlayer needs
 * Android). Tone ids/names verified from `call/call_ringtone.dart`.
 */
class CallRingtoneTest {

    private class FakeBackend : CallAudioBackend {
        val calls = mutableListOf<String>()
        var released = false

        override fun playLoop(rawResId: Int) {
            calls += "loop:$rawResId"
        }

        override fun playOnce(rawResId: Int) {
            calls += "once:$rawResId"
        }

        override fun stop() {
            calls += "stop"
        }

        override fun release() {
            released = true
        }
    }

    @Test
    fun callRingtones_fourTonesInFlutterOrder() {
        assertEquals(
            listOf("classic", "chime", "melody", "gentle"),
            CALL_RINGTONES.map { it.id },
        )
        assertEquals(
            listOf("Classic Bell", "Chime", "Melody", "Gentle Tone"),
            CALL_RINGTONES.map { it.name },
        )
    }

    @Test
    fun callRingtones_durationsMeasuredFromBundledFiles() {
        // ffprobe, 2026-12-08: classic 5.44 s, chime 6.84 s,
        // melody 7.02 s, gentle 8.04 s.
        assertEquals(
            mapOf("classic" to 5_440L, "chime" to 6_840L, "melody" to 7_020L, "gentle" to 8_040L),
            CALL_RINGTONES.associate { it.id to it.durationMillis },
        )
    }

    @Test
    fun defaultRingtone_isClassic() {
        assertEquals("classic", DEFAULT_CALL_RINGTONE_ID)
        assertEquals("classic", callRingtoneForId(DEFAULT_CALL_RINGTONE_ID).id)
    }

    @Test
    fun callRingtoneForId_unknownFallsBackToClassic() {
        assertEquals("chime", callRingtoneForId("chime").id)
        assertEquals("classic", callRingtoneForId("bogus").id)
        assertEquals("classic", callRingtoneForId("").id)
    }

    @Test
    fun player_startLoopsSelectedTone() {
        val backend = FakeBackend()
        val player = CallRingtonePlayer(backend)
        assertFalse(player.isPlaying)

        player.start("melody")
        assertTrue(player.isPlaying)
        assertEquals(
            listOf("loop:${callRingtoneForId("melody").rawResId}"),
            backend.calls,
        )

        player.stop()
        assertFalse(player.isPlaying)
        assertEquals("stop", backend.calls.last())
    }

    @Test
    fun player_previewPlaysOnceAndFallsBackToClassic() {
        val backend = FakeBackend()
        val player = CallRingtonePlayer(backend)

        player.preview("gentle")
        assertTrue(player.isPlaying)
        assertEquals(
            listOf("once:${callRingtoneForId("gentle").rawResId}"),
            backend.calls,
        )

        player.preview("bogus-id")
        assertEquals(
            "once:${callRingtoneForId("classic").rawResId}",
            backend.calls.last(),
        )
    }

    @Test
    fun player_releaseStopsAndReleasesBackend() {
        val backend = FakeBackend()
        val player = CallRingtonePlayer(backend)
        player.start("classic")
        player.release()
        assertFalse(player.isPlaying)
        assertTrue(backend.released)
    }
}
