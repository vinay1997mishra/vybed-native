package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Speaking ring tests (Flutter `_LiveMicWaves` / `_LiveMicWavePainter`
 * parity — pure logic, no Android runtime, no engine, no network):
 *
 * - [speakingRingColorArgb]: standard purple -> teal, VIP16+ gold ->
 *   bright gold, factor `0.30 + level * 0.70`.
 * - [speakingWaveAlpha] / [speakingWaveRadiusPx]: wave fade + radius.
 * - [speakingRingEdgeStrokePx] / [speakingWaveStrokePx]: stroke widths.
 */
class SpeakingRingTest {

    @Test
    fun ringColor_standard_levelZero() {
        // Factor 0.30: purple (139,124,255) -> teal (86,242,194).
        assertEquals(0xFF7B9FEDL, speakingRingColorArgb(0, 0f))
    }

    @Test
    fun ringColor_standard_levelOne_isTeal() {
        assertEquals(SPEAKING_RING_TEAL_ARGB, speakingRingColorArgb(0, 1f))
    }

    @Test
    fun ringColor_gold_levelZero() {
        // Factor 0.30: gold (212,175,55) -> bright gold (255,213,74).
        assertEquals(0xFFE1BA3DL, speakingRingColorArgb(16, 0f))
    }

    @Test
    fun ringColor_gold_levelOne_isBrightGold() {
        assertEquals(SPEAKING_RING_GOLD_BRIGHT_ARGB, speakingRingColorArgb(18, 1f))
    }

    @Test
    fun ringColor_belowGoldThreshold_isStandard() {
        assertEquals(
            speakingRingColorArgb(0, SPEAKING_RING_LEVEL),
            speakingRingColorArgb(15, SPEAKING_RING_LEVEL),
        )
        assertNotEquals(
            speakingRingColorArgb(0, SPEAKING_RING_LEVEL),
            speakingRingColorArgb(16, SPEAKING_RING_LEVEL),
        )
    }

    @Test
    fun waveAlpha_fadesOut() {
        assertEquals(0.71f, speakingWaveAlpha(0f, 0.75f), 0.001f)
        assertEquals(0f, speakingWaveAlpha(1f, 0.75f), 0.001f)
        // Max clamp 0.88 (level 1, progress 0 -> 0.20 + 0.68).
        assertEquals(0.88f, speakingWaveAlpha(0f, 1f), 0.001f)
    }

    @Test
    fun waveRadius_expandsWithProgress() {
        assertEquals(30f, speakingWaveRadiusPx(30f, 0f, 12f), 0.001f)
        assertEquals(36f, speakingWaveRadiusPx(30f, 0.5f, 12f), 0.001f)
        assertEquals(42f, speakingWaveRadiusPx(30f, 1f, 12f), 0.001f)
    }

    @Test
    fun strokeWidths_compactIsThinner() {
        assertEquals(2.0875f, speakingRingEdgeStrokePx(false, 0.75f), 0.001f)
        assertEquals(1.7875f, speakingRingEdgeStrokePx(true, 0.75f), 0.001f)
        assertEquals(2.0375f, speakingWaveStrokePx(false, 0.75f), 0.001f)
        assertEquals(1.5625f, speakingWaveStrokePx(true, 0.75f), 0.001f)
    }
}
