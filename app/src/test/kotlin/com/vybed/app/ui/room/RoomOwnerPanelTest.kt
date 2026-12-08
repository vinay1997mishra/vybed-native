package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Room Owner Panel tests (Phase 8 follow-up — pure logic, no Android
 * runtime). Mr. Wrong's rules (2026-12-08 — FINAL):
 *
 * - Delete: ONLY the room owner, only their OWN room, only from the
 *   Room Owner Panel.
 * - Ban: ONLY the room owner, only from the Room Owner Panel (never
 *   for admins); a banned user cannot come back; unban is in the panel.
 */
class RoomOwnerPanelTest {

    @Test
    fun isRoomOwnerId_exactIdMatchOnly() {
        assertTrue(isRoomOwnerId("user_1", "user_1"))
        assertFalse(isRoomOwnerId("user_2", "user_1"))
        assertFalse(isRoomOwnerId("local-user", "user_aarav"))
        assertFalse(isRoomOwnerId("", "user_1"))
    }

    @Test
    fun canDeleteRoom_ownerOnly() {
        assertTrue(canDeleteRoom(true))
        assertFalse(canDeleteRoom(false))
    }

    @Test
    fun canBanUser_ownerOnlyNeverAdmin() {
        assertTrue(canBanUser(true))
        assertFalse(canBanUser(false))
    }

    @Test
    fun canClearChat_ownerOrAdminOnly() {
        assertTrue(canClearChat(true, false))
        assertTrue(canClearChat(false, true))
        assertTrue(canClearChat(true, true))
        assertFalse(canClearChat(false, false))
    }

    @Test
    fun canManageRoom_ownerOrAdminOnly() {
        assertTrue(canManageRoom(true, false))
        assertTrue(canManageRoom(false, true))
        assertTrue(canManageRoom(true, true))
        assertFalse(canManageRoom(false, false))
    }

    @Test
    fun canMakeVipOnly_vip10PlusOnly() {
        assertFalse(canMakeVipOnly(0))
        assertFalse(canMakeVipOnly(9))
        assertTrue(canMakeVipOnly(10))
        assertTrue(canMakeVipOnly(18))
    }

    @Test
    fun banUserIds_addsAndIsIdempotent() {
        val once = banUserIds(emptySet(), "user_9")
        assertEquals(setOf("user_9"), once)
        assertEquals(setOf("user_9"), banUserIds(once, "user_9"))
        assertEquals(setOf("user_9", "user_10"), banUserIds(once, "user_10"))
    }

    @Test
    fun unbanUserIds_removesAndIsNoopWhenAbsent() {
        assertEquals(emptySet<String>(), unbanUserIds(setOf("user_9"), "user_9"))
        assertEquals(setOf("user_9"), unbanUserIds(setOf("user_9"), "user_10"))
        assertEquals(emptySet<String>(), unbanUserIds(emptySet(), "user_9"))
    }

    @Test
    fun isUserBanned_matchesSet() {
        assertTrue(isUserBanned(setOf("user_9"), "user_9"))
        assertFalse(isUserBanned(setOf("user_9"), "user_10"))
        assertFalse(isUserBanned(emptySet(), "user_9"))
    }

    @Test
    fun canSitDown_bannedUserCannotComeBack() {
        assertFalse(canSitDown(setOf("user_9"), "user_9"))
        assertTrue(canSitDown(setOf("user_9"), "user_10"))
        assertTrue(canSitDown(emptySet(), "user_9"))
    }

    @Test
    fun banThenUnban_restoresSitDown() {
        val banned = banUserIds(emptySet(), "user_9")
        assertFalse(canSitDown(banned, "user_9"))
        val unbanned = unbanUserIds(banned, "user_9")
        assertTrue(canSitDown(unbanned, "user_9"))
    }
}
