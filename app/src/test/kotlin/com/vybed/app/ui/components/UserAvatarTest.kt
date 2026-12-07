package com.vybed.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * GIF DP tests (Phase 8 follow-up — pure logic, no Android runtime):
 *
 * - [avatarInitial]: first letter upper-cased, "?" when there is no name.
 * - [gifDecoderKind]: platform ImageDecoder on API 28+, Coil GifDecoder below.
 * - [isGifUrl]: `.gif` detection ignoring query/fragment, case-insensitive.
 */
class UserAvatarTest {

    @Test
    fun avatarInitial_firstLetterUpperCased() {
        assertEquals("A", avatarInitial("arjun"))
        assertEquals("V", avatarInitial("VybeD"))
        assertEquals("M", avatarInitial("  meera  "))
    }

    @Test
    fun avatarInitial_missingNameIsQuestionMark() {
        assertEquals("?", avatarInitial(null))
        assertEquals("?", avatarInitial(""))
        assertEquals("?", avatarInitial("   "))
    }

    @Test
    fun gifDecoderKind_api28PlusUsesImageDecoder() {
        assertEquals("imageDecoder", gifDecoderKind(28))
        assertEquals("imageDecoder", gifDecoderKind(35))
    }

    @Test
    fun gifDecoderKind_belowApi28UsesGifDecoder() {
        assertEquals("gif", gifDecoderKind(27))
        assertEquals("gif", gifDecoderKind(24))
    }

    @Test
    fun isGifUrl_detectsGifExtension() {
        assertTrue(isGifUrl("https://example.com/dp/123.gif"))
        assertTrue(isGifUrl("https://example.com/dp/123.GIF"))
        assertTrue(isGifUrl("https://example.com/dp/123.gif?size=large"))
        assertTrue(isGifUrl("https://example.com/dp/123.gif#frame"))
    }

    @Test
    fun isGifUrl_rejectsNonGifAndBlank() {
        assertFalse(isGifUrl("https://example.com/dp/123.jpg"))
        assertFalse(isGifUrl("https://example.com/dp/123.png"))
        assertFalse(isGifUrl("https://example.com/dp/123.gifx"))
        assertFalse(isGifUrl(null))
        assertFalse(isGifUrl(""))
        assertFalse(isGifUrl("   "))
    }
}
