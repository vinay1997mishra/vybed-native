package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Room entry gate (2026-12-21): dusre room me entry safal hone par
 * hi pehla (minimized) room exit hoga. Backend join ka faisla yahi
 * pure function deta hai — password codes par entry dialog (pehla
 * room safe), block/kick/baaki fail par entry denied (pehla room
 * bilkul safe), sirf join ok par entry confirm.
 */
class RoomEntryGateTest {

    @Test
    fun joinOkConfirmsEntry() {
        assertEquals(
            EntryJoinOutcome.CONFIRMED,
            entryJoinOutcome(ok = true, error = null),
        )
    }

    @Test
    fun passwordCodesAskPasswordFirstRoomSafe() {
        for (code in listOf(
            "room_locked",
            "room_password_required",
            "room_password_invalid",
        )) {
            assertEquals(
                code,
                EntryJoinOutcome.PASSWORD,
                entryJoinOutcome(ok = false, error = code),
            )
        }
    }

    @Test
    fun blockKickAndOtherFailsDenyEntryFirstRoomSafe() {
        for (code in listOf(
            "room_blacklisted",
            "room_kicked",
            "room_blocked",
            "room_banned",
            "room_vip_only",
            "room_country_mismatch",
            "room_join_prohibited",
            "room_not_found",
            "entry_failed",
        )) {
            assertEquals(
                code,
                EntryJoinOutcome.DENIED,
                entryJoinOutcome(ok = false, error = code),
            )
        }
        // Transport fail (null response/error) bhi confirm nahi.
        assertEquals(
            EntryJoinOutcome.DENIED,
            entryJoinOutcome(ok = false, error = null),
        )
    }
}
