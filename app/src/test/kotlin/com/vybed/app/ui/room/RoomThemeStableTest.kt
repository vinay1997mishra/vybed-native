package com.vybed.app.ui.room

import androidx.compose.ui.graphics.Color
import com.vybed.app.ui.party.RoomItem
import com.vybed.app.ui.theme.VybeDColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Room-theme stability regression tests (Mr. Wrong, 2026-12-08
 * ~13:52 IST: "Room theme bhi show hote hi gayab ho ja rahi hai").
 *
 * The Flutter bug: the room theme (dragon/official) shows, then
 * vanishes right away. Native must never do that. Verified by code
 * inspection: only TWO writes to `themeId` exist in the whole app —
 * the initial value (now the persisted choice, default OFFICIAL) and
 * [RoomViewModel.setTheme] (always normalised). No poll, refresh,
 * settings open/close, recomposition, or owner-id change touches
 * `themeId`, and [roomThemeBackground] renders every unknown id as
 * the OFFICIAL deep purple, never transparent.
 *
 * What these tests pin (pure JVM, no Android runtime):
 * - "dark" / blank / unknown id → OFFICIAL (never stored, never shown
 *   as something else), and normalising twice changes nothing.
 * - Every known theme renders its own opaque colour; unknown ids
 *   render exactly the OFFICIAL colour — the background can never
 *   go transparent / vanish.
 * - A chosen theme survives the state transitions that happen while
 *   the room is open (any other field changing, owner-id change).
 *
 * What this file does NOT cover (needs a phone / Robolectric, not a
 * plain JVM test): constructing a real RoomViewModel needs an Android
 * Context + SharedPreferences (AppState). The persistence itself —
 * [com.vybed.app.data.state.AppState.savedRoomThemeId] /
 * [com.vybed.app.data.state.AppState.saveRoomThemeId] (per-room key
 * `room_theme_<roomId>`, written by `setTheme`, read at init) — is
 * the same SharedPreferences pattern as BGM volume/mute, and CI
 * (not local) runs these tests.
 */
class RoomThemeStableTest {

    private fun baseState(themeId: String = RoomTheme.OFFICIAL.id) = RoomUiState(
        room = RoomItem(
            id = "10000001",
            displayId = null,
            name = "Music Room",
            ownerName = "Owner",
            ownerUserId = "owner1",
            online = 3,
            seatCount = 12,
            avatarKey = null,
            partyMode = "",
            roomMode = "Friends-making Party",
            vipOnlyLevel = 0,
        ),
        seatedUserIds = setOf("owner1"),
        muted = false,
        messages = emptyList(),
        roomName = "Music Room",
        seatCount = 12,
        roomMode = "Friends-making Party",
        joinMode = JoinMode.DIRECT,
        themeId = themeId,
        vipOnlyLevel = 0,
        announcement = "",
        isPrivate = false,
        publicScreenEnabled = false,
        giftCombo = 0,
        lastGiftName = null,
        bgmPlaying = false,
        bgmMuted = false,
        bgmVolume = 0.7f,
        bgmRepeat = BgmRepeat.OFF,
        bgmTrackIndex = 0,
        bgmBroadcast = false,
        soundMuted = false,
        blockGiftEffects = false,
        blockFrameEffects = false,
        blockEntryEffects = false,
        blockVehicleEffects = false,
        counterEnabled = true,
        counterValue = 0,
        bannedUserIds = emptySet(),
        mutedUserIds = emptySet(),
        adminUserIds = emptySet(),
        lockedSeats = emptySet(),
        seatRequests = emptyList(),
        seatInvites = emptyList(),
        luckyPrice = 0,
        luckyRange = "1-9",
        luckyJoinedIds = emptySet(),
        luckyNumbers = emptyMap(),
        luckyPhase = LuckyPhase.IDLE,
        luckyJoinOpen = false,
        luckyJoinEndsAt = 0L,
        luckyDrawEndsAt = 0L,
        luckyPot = 0L,
        luckyPayout = null,
        luckyRecords = emptyList(),
        luckyError = null,
        pouchActive = false,
        pouchTotalCoins = 0,
        pouchSlots = 1,
        pouchClaimed = false,
        rocketLevel = 1,
        rocketLaunched = false,
        rocketChestClaimed = false,
        rocketRecords = emptyList(),
        dmMessages = emptyList(),
        reported = false,
    )

    @Test
    fun darkIdFallsBackToOfficial() {
        // The server-side "dark" id must never reach the UI as a theme.
        assertEquals(RoomTheme.OFFICIAL.id, normalizeThemeId("dark"))
        assertEquals(RoomTheme.OFFICIAL.id, normalizeThemeId(""))
        assertEquals(RoomTheme.OFFICIAL.id, normalizeThemeId("no-such-theme"))
        assertEquals(RoomTheme.OFFICIAL.id, normalizeThemeId("official"))
    }

    @Test
    fun normalizeIsIdempotent() {
        // Setting a theme twice (or re-normalising a stored value on
        // re-entry) must never drift to another theme.
        for (id in listOf("official", "midnight", "golden", "ocean", "dark", "", "nope")) {
            val once = normalizeThemeId(id)
            assertEquals("normalize($id) must be stable", once, normalizeThemeId(once))
        }
        assertEquals("midnight", normalizeThemeId("midnight"))
        assertEquals("golden", normalizeThemeId("golden"))
        assertEquals("ocean", normalizeThemeId("ocean"))
    }

    @Test
    fun backgroundNeverVanishes() {
        // Every known theme renders its own opaque colour; every
        // unknown id renders exactly the OFFICIAL colour — never
        // transparent, never another theme.
        assertEquals(VybeDColors.PurpleDeep, roomThemeBackground(RoomTheme.OFFICIAL.id))
        assertEquals(Color(0xFF0D0620), roomThemeBackground(RoomTheme.MIDNIGHT.id))
        assertEquals(Color(0xFF2A1A05), roomThemeBackground(RoomTheme.GOLDEN.id))
        assertEquals(Color(0xFF061A2A), roomThemeBackground(RoomTheme.OCEAN.id))
        for (unknown in listOf("dark", "", "no-such-theme", "DARK", "Official")) {
            val bg = roomThemeBackground(unknown)
            assertEquals("unknown id $unknown must render OFFICIAL", VybeDColors.PurpleDeep, bg)
            assertEquals("background must stay opaque", 1f, bg.alpha, 0.001f)
        }
        // Known themes are opaque too — the background can never
        // disappear into transparency.
        for (theme in RoomTheme.entries) {
            assertEquals(theme.id, 1f, roomThemeBackground(theme.id).alpha, 0.001f)
        }
    }

    @Test
    fun themeSurvivesOtherStateChanges() {
        // Any other field changing (gift combo, mute, seats) must not
        // touch the theme — the theme shows and stays.
        val state = baseState(themeId = "midnight")
        val changed = state.copy(giftCombo = 77, muted = true, seatCount = 24)
        assertEquals("midnight", changed.themeId)
    }

    @Test
    fun themeSurvivesOwnerIdChange() {
        // Room ID = owner ID sync re-ids the room, but the theme is
        // untouched by it — changing my ID must never reset the theme.
        val state = baseState(themeId = "golden")
        val changed = state.withOwnerIdChanged(setOf("owner1"), "92000002")
        assertEquals("golden", changed.themeId)
        assertEquals("92000002", changed.room.roomNumber)
    }

    @Test
    fun officialIsDistinctFromOtherThemes() {
        // Guard against a future edit collapsing the themes into one
        // colour (which would make "theme" meaningless even if it
        // never vanished).
        val colours = RoomTheme.entries.map { roomThemeBackground(it.id) }.toSet()
        assertEquals(RoomTheme.entries.size, colours.size)
        assertNotEquals(
            roomThemeBackground(RoomTheme.OFFICIAL.id),
            roomThemeBackground(RoomTheme.MIDNIGHT.id),
        )
    }
}
