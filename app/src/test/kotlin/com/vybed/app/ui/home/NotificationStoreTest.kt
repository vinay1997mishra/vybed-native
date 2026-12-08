package com.vybed.app.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the notification panel store (Part A).
 * No Android framework needed: parse / serialize / mark-read /
 * unread-count / add / seed are all plain Kotlin. The prefs-backed
 * [NotificationStore] wrapper is compile-checked by CI only.
 */
class NotificationStoreTest {

    private val now = 1_769_000_000_000L

    private fun item(id: String, unread: Int = 0, at: Long = now) =
        NotificationItem(
            id = id, name = "User $id", preview = "Preview $id",
            unread = unread, time = "Now",
            kind = NotificationKind.DM, receivedAtMillis = at,
        )

    @Test
    fun parseNotifications_emptyAndBadGiveEmpty() {
        assertEquals(emptyList<NotificationItem>(), parseNotifications(null))
        assertEquals(emptyList<NotificationItem>(), parseNotifications(""))
        assertEquals(emptyList<NotificationItem>(), parseNotifications("[]"))
        assertEquals(emptyList<NotificationItem>(), parseNotifications("not json"))
    }

    @Test
    fun parseNotifications_roundTripsAndSortsNewestFirst() {
        val items = listOf(item("n1", 1, now), item("n2", 2, now + 3000L), item("n3", 0, now + 2000L))
        val parsed = parseNotifications(serializeNotifications(items))
        assertEquals(listOf("n2", "n3", "n1"), parsed.map { it.id })
        assertEquals(listOf(2, 0, 1), parsed.map { it.unread })
        assertEquals(listOf("Preview n2", "Preview n3", "Preview n1"), parsed.map { it.preview })
    }

    @Test
    fun parseNotifications_badRowsSkippedAndKindPreserved() {
        val raw = "[" +
            "{\"id\":\"ok1\",\"name\":\"VybeD Official\",\"preview\":\"Hi\"," +
            "\"unread\":1,\"time\":\"Today\",\"kind\":\"SYSTEM\",\"received_at\":$now}," +
            "{\"name\":\"No id here\",\"preview\":\"x\"}," +
            "{\"id\":\"ok2\",\"name\":\"Aarav\",\"preview\":\"Yo\"," +
            "\"unread\":0,\"time\":\"Now\",\"kind\":\"DM\",\"received_at\":${now - 1000L}}]"
        val parsed = parseNotifications(raw)
        assertEquals(listOf("ok1", "ok2"), parsed.map { it.id })
        assertEquals(NotificationKind.SYSTEM, parsed[0].kind)
        assertEquals(NotificationKind.DM, parsed[1].kind)
    }

    @Test
    fun seedNotifications_hasOfficialPlusDmRowsAndUnreadTotal() {
        val seeded = seedNotifications(now)
        assertEquals(4, seeded.size)
        assertEquals(listOf("notif_dm_aarav", "notif_dm_kabir", "notif_dm_meera", "notif_official_welcome"), seeded.map { it.id })
        assertEquals(NotificationKind.SYSTEM, seeded.last().kind)
        assertTrue(seeded.dropLast(1).all { it.kind == NotificationKind.DM })
        assertEquals(7, unreadNotificationCount(seeded))
        // Newest first: Aarav (now) on top, official (an hour ago) last.
        assertEquals(now, seeded.first().receivedAtMillis)
        assertEquals(now - 60 * 60_000L, seeded.last().receivedAtMillis)
    }

    @Test
    fun unreadNotificationCount_sumsRows() {
        assertEquals(0, unreadNotificationCount(emptyList()))
        assertEquals(6, unreadNotificationCount(listOf(item("a", 2), item("b", 0), item("c", 4))))
    }

    @Test
    fun markNotificationRead_clearsOnlyThatRow() {
        val items = listOf(item("a", 2), item("b", 3), item("c", 0))
        val marked = markNotificationRead(items, "b")
        assertEquals(listOf(2, 0, 0), marked.map { it.unread })
        assertEquals(2, unreadNotificationCount(marked))
        // Unknown id: list unchanged.
        assertEquals(items, markNotificationRead(items, "nope"))
        // Already-read row: list unchanged.
        assertEquals(items, markNotificationRead(items, "c"))
    }

    @Test
    fun markAllNotificationsRead_clearsEverything() {
        val items = listOf(item("a", 2), item("b", 3))
        val marked = markAllNotificationsRead(items)
        assertEquals(listOf(0, 0), marked.map { it.unread })
        assertEquals(0, unreadNotificationCount(marked))
        assertEquals(emptyList<Int>(), markAllNotificationsRead(emptyList()).map { it.unread })
    }

    @Test
    fun addNotification_prependsDedupesAndCapsAt50() {
        var items: List<NotificationItem> = emptyList()
        for (i in 1..55) {
            items = addNotification(items, item("n$i", 1, now + i * 1000L))
        }
        assertEquals(MAX_NOTIFICATIONS, items.size)
        assertEquals("n55", items.first().id)
        assertEquals("n6", items.last().id)
        // Same id again replaces (no duplicate) and moves to the top.
        items = addNotification(items, item("n10", 5, now + 99_000L))
        assertEquals(50, items.size)
        assertEquals(1, items.count { it.id == "n10" })
        assertEquals("n10", items.first().id)
        assertEquals(5, items.first().unread)
    }
}
