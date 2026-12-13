package com.vybed.app.data.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Singing grade tests (pure logic, no Android runtime):
 * - [detectPitch]: saaf sur ki pitch sahi, chup/shor par koi pitch nahi.
 * - [SingingGradeTracker]: lagatar saaf gaane par grade, chup par gayab.
 * - Grade letter / note naam.
 */
class SingingGradeTest {

    private fun sine(freqHz: Double, sampleRate: Int = 16000, size: Int = 1024): FloatArray =
        FloatArray(size) { i -> (0.5 * sin(2 * PI * freqHz * i / sampleRate)).toFloat() }

    @Test
    fun detectPitch_cleanSine() {
        val frame = detectPitch(sine(440.0), 16000)
        assertTrue(frame.voiced)
        assertTrue("pitch ${frame.pitchHz}", frame.pitchHz in 425.0..455.0)
        assertEquals("A4", noteNameForPitch(frame.pitchHz))
    }

    @Test
    fun detectPitch_lowVoice() {
        val frame = detectPitch(sine(130.81), 16000)
        assertTrue(frame.voiced)
        assertTrue("pitch ${frame.pitchHz}", frame.pitchHz in 124.0..138.0)
    }

    @Test
    fun detectPitch_silenceAndNoise_noGrade() {
        assertTrue(!detectPitch(FloatArray(1024), 16000).voiced)
        val random = Random(42)
        val noise = FloatArray(1024) { (random.nextFloat() - 0.5f) * 0.6f }
        assertTrue(!detectPitch(noise, 16000).voiced)
        // Bahut halki awaz (music bleed jaisi) bhi voiced nahi.
        val quiet = FloatArray(1024) { i ->
            (0.004 * sin(2 * PI * 440.0 * i / 16000)).toFloat()
        }
        assertTrue(!detectPitch(quiet, 16000).voiced)
    }

    @Test
    fun tracker_stableSinging_givesHighGrade() {
        val tracker = SingingGradeTracker()
        var state: SingingGradeState? = null
        repeat(30) { state = tracker.onFrame(detectPitch(sine(440.0), 16000)) }
        assertNotNull(state)
        assertTrue("score ${state!!.score}", state!!.score >= 85)
        assertEquals("S", state!!.grade)
        assertEquals("A4", state!!.note)
    }

    @Test
    fun tracker_shortSound_noGradeYet() {
        val tracker = SingingGradeTracker()
        // 3 frame = 240ms — grade ke liye kaafi nahi.
        repeat(3) {
            assertNull(tracker.onFrame(detectPitch(sine(440.0), 16000)))
        }
    }

    @Test
    fun tracker_silence_gradeDisappears() {
        val tracker = SingingGradeTracker()
        repeat(20) { tracker.onFrame(detectPitch(sine(440.0), 16000)) }
        var state: SingingGradeState? = null
        repeat(20) { state = tracker.onFrame(PitchFrame(0.0, 0.0, 0.0)) }
        assertNull(state)
    }

    @Test
    fun tracker_melodyChange_keepsGrade() {
        val tracker = SingingGradeTracker()
        var state: SingingGradeState? = null
        // C4 -> E4 -> G4: note badalna grade nahi girata.
        for (freq in listOf(261.63, 329.63, 392.0)) {
            repeat(12) { state = tracker.onFrame(detectPitch(sine(freq), 16000)) }
        }
        assertNotNull(state)
        assertTrue("score ${state!!.score}", state!!.score >= 70)
    }

    @Test
    fun gradeLetters() {
        assertEquals("S", gradeLetterForScore(90))
        assertEquals("A", gradeLetterForScore(75))
        assertEquals("B", gradeLetterForScore(60))
        assertEquals("C", gradeLetterForScore(40))
        assertEquals("", noteNameForPitch(0.0))
    }
}
