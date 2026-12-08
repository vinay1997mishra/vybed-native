package com.vybed.app.ui.room

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.party.RoomItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Instrumented gate tests for the RoomAdminSheet actions + the
 * VIP-only room setting (Part C, G3 + G4). The ViewModel needs a real
 * [AppState] (prefs-backed), so these live in androidTest; the pure
 * rules ([canManageRoom], [canMakeVipOnly]) are unit-tested in
 * `RoomOwnerPanelTest`.
 *
 * Runs on a device/emulator (`connectedDebugAndroidTest`); on GitHub
 * CI it is only compile-checked, like the other androidTests.
 */
class RoomAdminGateTest {

    private lateinit var context: Context
    private lateinit var appState: AppState

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(AppState.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        appState = AppState(context)
    }

    private fun room(ownerUserId: String) = RoomItem(
        id = "room-1",
        displayId = "10000001",
        name = "Gate Test Room",
        ownerName = "Owner",
        ownerUserId = ownerUserId,
        online = 3,
        seatCount = 8,
        avatarKey = null,
        partyMode = "party",
        roomMode = "Friends-making Party",
        vipOnlyLevel = 0,
    )

    @Test
    fun guestCannotKickMuteOrMakeAdmin() {
        // Owner id has no "user_" prefix and is not the local user, so
        // the local user is a plain guest here.
        val vm = RoomViewModel(room("owner_1"), appState)
        val seated = vm.uiState.value.seatedUserIds
        assertTrue("local-guest-1" in seated)

        assertFalse(vm.kickUser("local-guest-1"))
        assertTrue("local-guest-1" in vm.uiState.value.seatedUserIds)

        assertFalse(vm.toggleMuteUser("local-guest-1"))
        assertTrue(vm.uiState.value.mutedUserIds.isEmpty())

        assertFalse(vm.toggleAdmin("local-guest-1"))
        assertTrue(vm.uiState.value.adminUserIds.isEmpty())
    }

    @Test
    fun ownerCanKickMuteAndMakeAdmin() {
        // Exact owner match: the local user ("local-user") owns the room.
        val vm = RoomViewModel(room("local-user"), appState)

        assertTrue(vm.kickUser("local-guest-1"))
        assertFalse("local-guest-1" in vm.uiState.value.seatedUserIds)

        assertTrue(vm.toggleMuteUser("local-guest-2"))
        assertTrue("local-guest-2" in vm.uiState.value.mutedUserIds)

        assertTrue(vm.toggleAdmin("local-guest-2"))
        assertTrue("local-guest-2" in vm.uiState.value.adminUserIds)
    }

    @Test
    fun bgmVolumeAndMute_persistAcrossRestart() {
        val vm = RoomViewModel(room("local-user"), appState)
        vm.setBgmVolume(0.3f)
        vm.toggleBgmMute()
        assertEquals(0.3f, appState.bgmVolume.value)
        assertTrue(appState.bgmMuted.value)

        // A fresh AppState (app restart) restores the saved values, and
        // a fresh ViewModel starts from them.
        val restarted = AppState(context)
        assertEquals(0.3f, restarted.bgmVolume.value)
        assertTrue(restarted.bgmMuted.value)
        val vm2 = RoomViewModel(room("local-user"), restarted)
        assertEquals(0.3f, vm2.uiState.value.bgmVolume)
        assertTrue(vm2.uiState.value.bgmMuted)
    }

    @Test
    fun setVipOnlyLevel_needsVip10() {
        val vm = RoomViewModel(room("local-user"), appState)
        assertEquals(0, appState.vipLevel.value)

        assertFalse(vm.setVipOnlyLevel(5))
        assertEquals(0, vm.uiState.value.vipOnlyLevel)

        // Turning it off is always allowed, even below VIP10.
        assertTrue(vm.setVipOnlyLevel(0))
        assertEquals(0, vm.uiState.value.vipOnlyLevel)

        appState.setVipLevel(10)
        assertTrue(vm.setVipOnlyLevel(5))
        assertEquals(5, vm.uiState.value.vipOnlyLevel)

        appState.setVipLevel(9)
        assertFalse(vm.setVipOnlyLevel(12))
        assertEquals(5, vm.uiState.value.vipOnlyLevel)
    }
}
