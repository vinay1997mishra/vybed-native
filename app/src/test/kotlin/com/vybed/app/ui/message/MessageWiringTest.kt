package com.vybed.app.ui.message

import android.content.Context
import android.content.SharedPreferences
import android.test.mock.MockContext
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.CallMuteSettingsResponse
import com.vybed.app.data.api.ClaimRedEnvelopeResponse
import com.vybed.app.data.api.DeleteConversationResponse
import com.vybed.app.data.api.DirectCall
import com.vybed.app.data.api.DirectCallResponse
import com.vybed.app.data.api.DirectMessage
import com.vybed.app.data.api.FakeBackendApi
import com.vybed.app.data.api.InboxResponse
import com.vybed.app.data.api.InboxRow
import com.vybed.app.data.api.MessageMuteResponse
import com.vybed.app.data.api.MessageThreadResponse
import com.vybed.app.data.api.OfficialMessagesResponse
import com.vybed.app.data.api.OfficialNotice
import com.vybed.app.data.api.PushDeviceResponse
import com.vybed.app.data.api.PushPreferencesResponse
import com.vybed.app.data.api.RedEnvelope
import com.vybed.app.data.api.RedEnvelopesResponse
import com.vybed.app.data.api.SendDirectMessageResponse
import com.vybed.app.data.api.SendGiftResponse
import com.vybed.app.data.api.SendRedEnvelopeResponse
import com.vybed.app.ui.gifts.GiftItem
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy

/**
 * Batch 1c wiring tests — the fake-[BackendApi] proof for the
 * MessageStore / MessagePushSync wiring (audit §3), using the
 * shared generated test fake ([FakeBackendApi]: every method
 * records its call and answers from per-method handlers, null
 * when un-stubbed — exactly the transport-failure value).
 *
 * (a) null client → local behaviour unchanged (seed inbox, local
 *     send / mute / delete / envelope claim, no server call);
 * (b) fake client → the right method is called with the right args
 *     (inbox, messageThread, sendDirectMessage, mute/delete,
 *     envelopes, calls, push register);
 * (c) null / `ok=false` / throwing response → last-known state kept
 *     and a plain-words error recorded (never a crash, never raw
 *     JSON);
 * (d) push token registered once (dedup) — second sync with the
 *     same token sends nothing, a new token registers again.
 *
 * No Robolectric / MockK in this module (see build.gradle.kts), so
 * the store's Context comes from [FakeContext] (extends the
 * concrete framework class [MockContext], overriding only
 * `getSharedPreferences` / `getApplicationContext`) with a
 * [Proxy]-backed in-memory [SharedPreferences]. [MessageStore]
 * needs no Android runtime beyond those two fakes, so these run
 * as plain JVM unit tests on CI.
 */
class MessageWiringTest {

    // ---- Fakes -------------------------------------------------------

    private fun fakePrefs(store: MutableMap<String, Any?> = mutableMapOf()): SharedPreferences {
        lateinit var editorProxy: SharedPreferences.Editor
        val editorHandler = InvocationHandler { _, method, args ->
            when (method.name) {
                "putString", "putBoolean", "putInt", "putLong", "putFloat", "putStringSet" -> {
                    store[args!![0] as String] = args[1]
                    editorProxy
                }
                "remove" -> {
                    store.remove(args!![0] as String)
                    editorProxy
                }
                "clear" -> {
                    store.clear()
                    editorProxy
                }
                "commit" -> true
                else -> null // apply() + listeners: no-op
            }
        }
        editorProxy = Proxy.newProxyInstance(
            SharedPreferences::class.java.classLoader,
            arrayOf(SharedPreferences.Editor::class.java),
            editorHandler,
        ) as SharedPreferences.Editor
        val prefsHandler = InvocationHandler { _, method, args ->
            when (method.name) {
                "getString" -> (store[args!![0] as String] as? String) ?: args[1] as? String
                "getBoolean" -> (store[args!![0] as String] as? Boolean) ?: args[1] as Boolean
                "getInt" -> (store[args!![0] as String] as? Int) ?: args[1] as Int
                "getLong" -> (store[args!![0] as String] as? Long) ?: args[1] as Long
                "getFloat" -> (store[args!![0] as String] as? Float) ?: args[1] as Float
                "getStringSet" -> {
                    @Suppress("UNCHECKED_CAST")
                    (store[args!![0] as String] as? Set<String>) ?: args[1] as? Set<String>
                }
                "contains" -> store.containsKey(args!![0] as String)
                "edit" -> editorProxy
                "getAll" -> store.toMap()
                else -> null
            }
        }
        return Proxy.newProxyInstance(
            SharedPreferences::class.java.classLoader,
            arrayOf(SharedPreferences::class.java),
            prefsHandler,
        ) as SharedPreferences
    }

    private class FakeContext(prefs: SharedPreferences) : MockContext() {
        private val prefsField = prefs
        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = prefsField
        override fun getApplicationContext(): Context = this
    }

    /** A [FakeBackendApi] with [handlers] installed, keyed by method name. */
    private fun fakeWith(
        handlers: Map<String, (List<Any?>) -> Any?> = emptyMap(),
    ): FakeBackendApi = FakeBackendApi().also { fake ->
        fake.handlers.putAll(handlers)
    }

    private fun store(
        api: BackendApi? = null,
        userId: String? = "me-1",
        prefsStore: MutableMap<String, Any?> = mutableMapOf(),
    ): Pair<MessageStore, MutableMap<String, Any?>> =
        MessageStore(FakeContext(fakePrefs(prefsStore)), api, userId) to prefsStore

    private fun callsNamed(fake: FakeBackendApi, name: String): List<List<Any?>> =
        fake.callsTo(name).map { it.args }

    // ---- Pure mapping helpers ----------------------------------------

    @Test
    fun mapInboxRows_mapsFields() {
        val rows = mapInboxRows(
            listOf(
                InboxRow(id = "u1", name = "Asha", preview = "hi there", unread = 3, muted = true),
                InboxRow(id = "u2", name = "Ben", preview = "", unread = 0),
            ),
        )
        assertEquals(2, rows.size)
        assertEquals("Asha", rows[0].name)
        assertEquals("hi there", rows[0].lastMessage)
        assertEquals(3, rows[0].unread)
        assertTrue(rows[0].muted)
        assertFalse(rows[1].muted)
    }

    @Test
    fun mergeThreadMessages_serverWins_localOnlyKept_cpInviteSkipped() {
        val local = listOf(
            DmMessage(id = "local-1", text = "seed hello", fromMe = false),
            DmMessage(id = "local-2", text = "my note", fromMe = true, serverId = "srv-1"),
        )
        val server = listOf(
            DirectMessage(id = "srv-1", senderUserId = "me-1", receiverUserId = "u1", text = "my note (server)", readAt = 1_700_000_000_000L),
            DirectMessage(id = "srv-2", senderUserId = "u1", receiverUserId = "me-1", text = "reply"),
            DirectMessage(id = "srv-3", senderUserId = "u1", receiverUserId = "me-1", kind = "cp_invite", text = "CP?"),
        )
        val merged = mergeThreadMessages(local, server, "me-1")
        // local-1 kept, srv-1 replaced in place, srv-2 appended, cp_invite skipped.
        assertEquals(listOf("local-1", "srv-1", "srv-2"), merged.map { it.id })
        assertEquals("my note (server)", merged[1].text)
        assertEquals(DmStatus.SEEN, merged[1].deliveryStatus())
        assertEquals("reply", merged[2].text)
    }

    @Test
    fun mergeThreadMessages_localSeenNeverMovesBackwards() {
        val local = listOf(
            DmMessage(id = "l1", text = "hi", fromMe = true, delivered = true, readAt = 100L, serverId = "srv-1"),
        )
        val server = listOf(
            DirectMessage(id = "srv-1", senderUserId = "me-1", receiverUserId = "u1", text = "hi", readAt = null),
        )
        val merged = mergeThreadMessages(local, server, "me-1")
        assertEquals(DmStatus.SEEN, merged.single().deliveryStatus())
        assertEquals(100L, merged.single().readAt)
    }

    @Test
    fun mergeEnvelopeRows_replacesByEnvelopeId_keepsLocalClaim() {
        val local = listOf(
            DmMessage(id = "m-local", kind = DmKind.ENVELOPE, envelopeTotal = 1000L, envelopeSlots = 2, envelopeClaimed = true, envelopeClaimedAmount = 500L),
            DmMessage(id = "env:e1", kind = DmKind.ENVELOPE, envelopeTotal = 200L, envelopeSlots = 1, envelopeId = "e1"),
        )
        val server = listOf(
            RedEnvelope(id = "e1", senderUserId = "u1", receiverUserId = "me-1", amount = 200L, status = "open", claimedByMe = false),
            RedEnvelope(id = "e2", senderUserId = "me-1", receiverUserId = "u1", amount = 300L, status = "claimed", claimedByMe = true),
        )
        val merged = mergeEnvelopeRows(local, server, "me-1")
        assertEquals(3, merged.size)
        assertTrue(merged[0].envelopeClaimed) // local claim kept
        assertEquals(500L, merged[0].envelopeClaimedAmount)
        assertEquals("e2", merged[2].envelopeId)
        assertTrue(merged[2].envelopeClaimed)
        assertEquals(300L, merged[2].envelopeClaimedAmount)
    }

    @Test
    fun mapServerError_mapsKnownCodes_andNullMeansUnreachable() {
        assertEquals("Message blocked", mapServerError("content_blocked"))
        assertEquals(
            "You need to follow each other to send messages",
            mapServerError("friends_required"),
        )
        assertEquals("Red envelopes need VIP6", mapServerError("vip6_required_for_red_envelope"))
        assertEquals("Couldn't reach the server", mapServerError(null))
        assertEquals("some_new_code", mapServerError("some_new_code"))
    }

    // ---- (a) null client → local behaviour unchanged ------------------

    @Test
    fun nullClient_seedInbox_sendMuteDeleteClaim_allLocal() = runTest {
        val (store) = store(api = null)
        assertFalse(store.isConnected)
        assertEquals(6, store.state.value.conversations.size)

        assertTrue(store.sendMessage("dm_aarav", "hello local"))
        val sent = store.messagesFor("dm_aarav").last()
        assertEquals("hello local", sent.text)
        assertNull(sent.serverId)

        store.toggleMuteRemote("dm_aarav")
        assertTrue(store.conversation("dm_aarav")?.muted == true)
        store.toggleMuteRemote("dm_aarav")
        assertFalse(store.conversation("dm_aarav")?.muted == true)

        assertTrue(store.deleteConversationRemote("dm_meera"))
        assertNull(store.conversation("dm_meera"))

        assertTrue(store.sendEnvelope("dm_aarav", 1000L, 2))
        val envelope = store.messagesFor("dm_aarav").last { it.kind == DmKind.ENVELOPE }
        assertEquals(500L, store.claimEnvelope("dm_aarav", envelope.id))
        assertNull(envelope.envelopeId)

        store.refreshInbox()
        assertEquals(5, store.state.value.conversations.size) // delete above kept
        assertFalse(store.syncPushToken("tok-1"))
        assertNull(store.checkIncomingCall())
        assertNull(store.takeLastError())
    }

    // ---- (b) fake client → right method, right args -------------------

    @Test
    fun fakeClient_refreshInbox_replacesWithServerRows() = runTest {
        val fake = fakeWith(
            mapOf(
                "inbox" to { _: List<Any?> ->
                    InboxResponse(
                        ok = true,
                        inbox = listOf(
                            InboxRow(id = "u1", name = "Asha", preview = "hey", unread = 2),
                            InboxRow(id = "u2", name = "Ben", preview = "yo", muted = true),
                        ),
                    )
                },
            ),
        )
        val (store) = store(api = fake)
        store.refreshInbox()
        assertEquals(listOf("u1", "u2"), store.state.value.conversations.map { it.id })
        assertEquals("Asha", store.state.value.conversations[0].name)
        assertEquals(2, store.state.value.conversations[0].unread)
        assertTrue(store.state.value.conversations[1].muted)
        assertEquals(listOf(listOf("me-1")), callsNamed(fake, "inbox"))
    }

    @Test
    fun fakeClient_refreshThread_mergesAndSeenComesFromServer() = runTest {
        val fake = fakeWith(
            mapOf(
                "messageThread" to { _: List<Any?> ->
                    MessageThreadResponse(
                        ok = true,
                        messages = listOf(
                            DirectMessage(
                                id = "srv-1", senderUserId = "me-1", receiverUserId = "dm_meera",
                                text = "hello back", readAt = 1_700_000_000_000L,
                            ),
                            DirectMessage(
                                id = "srv-2", senderUserId = "dm_meera", receiverUserId = "me-1",
                                text = "reply!",
                            ),
                        ),
                    )
                },
            ),
        )
        val (store) = store(api = fake)
        store.refreshThread("dm_meera")
        val messages = store.messagesFor("dm_meera")
        // Seeded local row kept + 2 server rows appended.
        assertEquals(3, messages.size)
        assertEquals(DmStatus.SEEN, messages[1].deliveryStatus())
        assertEquals("reply!", messages[2].text)
    }

    @Test
    fun fakeClient_sendMessage_callsApiWithRightArgs_andStampsServerId() = runTest {
        val fake = fakeWith(
            mapOf(
                "sendDirectMessage" to { _: List<Any?> ->
                    SendDirectMessageResponse(ok = true, messageId = "srv-99")
                },
            ),
        )
        val (store) = store(api = fake)
        assertTrue(store.sendMessage("dm_aarav", "hello"))
        assertEquals(
            listOf(listOf("me-1", "dm_aarav", "hello", null)),
            callsNamed(fake, "sendDirectMessage"),
        )
        val sent = store.messagesFor("dm_aarav").last()
        assertEquals("hello", sent.text)
        assertEquals("srv-99", sent.serverId)
    }

    @Test
    fun fakeClient_sendGift_callsSendGiftWithNullRoom_andStampsEventId() = runTest {
        val fake = fakeWith(
            mapOf(
                "sendGift" to { _: List<Any?> -> SendGiftResponse(ok = true, eventId = "evt-1") },
            ),
        )
        val (store) = store(api = fake)
        val gift = GiftItem(id = "rose", name = "Rose", emoji = "🌹", coinCost = 100L, vipLevel = 0, category = "normal")
        assertTrue(store.sendGiftMessage("dm_aarav", gift))
        val giftCall = callsNamed(fake, "sendGift").single()
        assertEquals(null, giftCall[0]) // roomId null = DM gift
        assertEquals(listOf("me-1", "dm_aarav", "rose", 100L), giftCall.subList(1, 5))
        val sent = store.messagesFor("dm_aarav").last { it.kind == DmKind.GIFT }
        assertEquals("evt-1", sent.serverId)
    }

    @Test
    fun fakeClient_toggleMute_usesServerMuteList() = runTest {
        val fake = fakeWith(
            mapOf(
                "muteMessageUser" to { _: List<Any?> ->
                    MessageMuteResponse(ok = true, mutedUserIds = listOf("dm_aarav"))
                },
                "unmuteMessageUser" to { _: List<Any?> ->
                    MessageMuteResponse(ok = true, mutedUserIds = emptyList())
                },
            ),
        )
        val (store) = store(api = fake)
        store.toggleMuteRemote("dm_aarav")
        assertEquals(listOf(listOf("me-1", "dm_aarav")), callsNamed(fake, "muteMessageUser"))
        assertTrue(store.conversation("dm_aarav")?.muted == true)
        store.toggleMuteRemote("dm_aarav")
        assertEquals(listOf(listOf("me-1", "dm_aarav")), callsNamed(fake, "unmuteMessageUser"))
        assertFalse(store.conversation("dm_aarav")?.muted == true)
    }

    @Test
    fun fakeClient_delete_callsApi_andRemovesRow() = runTest {
        val fake = fakeWith(
            mapOf(
                "deleteConversation" to { _: List<Any?> ->
                    DeleteConversationResponse(ok = true, deleted = 3L)
                },
            ),
        )
        val (store) = store(api = fake)
        assertTrue(store.deleteConversationRemote("dm_meera"))
        assertEquals(listOf(listOf("me-1", "dm_meera")), callsNamed(fake, "deleteConversation"))
        assertNull(store.conversation("dm_meera"))
    }

    @Test
    fun fakeClient_envelopeSendAndClaim_useServerIdsAndServerAmount() = runTest {
        val fake = fakeWith(
            mapOf(
                "sendInboxRedEnvelope" to { _: List<Any?> ->
                    SendRedEnvelopeResponse(ok = true, envelopeId = "env-9")
                },
                "claimInboxRedEnvelope" to { _: List<Any?> ->
                    ClaimRedEnvelopeResponse(ok = true, amount = 700L)
                },
            ),
        )
        val (store) = store(api = fake)
        assertTrue(store.sendEnvelopeMessage("dm_aarav", 1000L, 2))
        assertEquals(
            listOf(listOf("me-1", "dm_aarav", 1000L)),
            callsNamed(fake, "sendInboxRedEnvelope"),
        )
        val envelope = store.messagesFor("dm_aarav").last { it.kind == DmKind.ENVELOPE }
        assertEquals("env-9", envelope.envelopeId)
        // Server amount (700) wins over the local even split (500).
        assertEquals(700L, store.claimEnvelopeMessage("dm_aarav", envelope.id))
        assertEquals(
            listOf(listOf("me-1", "env-9")),
            callsNamed(fake, "claimInboxRedEnvelope"),
        )
        assertTrue(store.messagesFor("dm_aarav").first { it.id == envelope.id }.envelopeClaimed)
    }

    @Test
    fun fakeClient_refreshOfficial_replacesFeed() = runTest {
        val fake = fakeWith(
            mapOf(
                "officialMessages" to { _: List<Any?> ->
                    OfficialMessagesResponse(
                        ok = true,
                        notices = listOf(OfficialNotice(id = "n1", title = "News", body = "Body")),
                    )
                },
            ),
        )
        val (store) = store(api = fake)
        store.refreshOfficial()
        assertEquals(listOf("n1"), store.state.value.official.map { it.id })
        assertEquals("News", store.state.value.official.single().title)
    }

    @Test
    fun fakeClient_refreshEnvelopes_mergesServerRows() = runTest {
        val fake = fakeWith(
            mapOf(
                "inboxRedEnvelopes" to { _: List<Any?> ->
                    RedEnvelopesResponse(
                        ok = true,
                        envelopes = listOf(
                            RedEnvelope(
                                id = "e1", senderUserId = "dm_aarav", receiverUserId = "me-1",
                                amount = 400L, status = "open",
                            ),
                        ),
                    )
                },
            ),
        )
        val (store) = store(api = fake)
        store.refreshEnvelopes("dm_aarav")
        val envelope = store.messagesFor("dm_aarav").firstOrNull { it.envelopeId == "e1" }
        assertEquals(400L, envelope?.envelopeTotal)
        assertEquals(1, envelope?.envelopeSlots)
    }

    @Test
    fun fakeClient_incomingCall_ringingPublished_nonRingingCleared() = runTest {
        var state = "ringing"
        val fake = fakeWith(
            mapOf(
                "incomingDirectCall" to { _: List<Any?> ->
                    DirectCallResponse(
                        ok = true,
                        call = DirectCall(id = "call-1", state = state),
                    )
                },
            ),
        )
        val (store) = store(api = fake)
        assertEquals("call-1", store.checkIncomingCall()?.id)
        assertEquals("call-1", store.incomingCall.value?.id)
        assertEquals(listOf(listOf("me-1")), callsNamed(fake, "incomingDirectCall"))
        state = "ended"
        assertNull(store.checkIncomingCall())
        assertNull(store.incomingCall.value)
    }

    @Test
    fun fakeClient_callMethods_passThroughWithRightArgs() = runTest {
        val fake = fakeWith(
            mapOf(
                "startDirectCall" to { _: List<Any?> ->
                    DirectCallResponse(ok = true, call = DirectCall(id = "c1", state = "ringing"))
                },
                "respondDirectCall" to { _: List<Any?> -> DirectCallResponse(ok = true) },
                "directCallStatus" to { _: List<Any?> ->
                    DirectCallResponse(ok = true, call = DirectCall(id = "c1", state = "active"))
                },
                "endDirectCall" to { _: List<Any?> -> DirectCallResponse(ok = true) },
                "callMuteSettings" to { _: List<Any?> ->
                    CallMuteSettingsResponse(ok = true, muteAll = true, ringtone = "chime")
                },
                "muteCallUser" to { _: List<Any?> -> CallMuteSettingsResponse(ok = true) },
                "setCallMuteSettings" to { _: List<Any?> ->
                    CallMuteSettingsResponse(ok = true, muteAll = true)
                },
            ),
        )
        val (store) = store(api = fake)
        assertEquals("c1", store.startDirectCall("dm_aarav")?.call?.id)
        assertEquals(listOf(listOf("me-1", "dm_aarav")), callsNamed(fake, "startDirectCall"))
        assertTrue(store.respondDirectCall("c1", accept = true)?.ok == true)
        assertEquals(listOf(listOf("me-1", "c1", true)), callsNamed(fake, "respondDirectCall"))
        assertEquals("active", store.directCallStatus("c1")?.call?.state)
        assertEquals(listOf(listOf("me-1", "c1")), callsNamed(fake, "directCallStatus"))
        assertTrue(store.endDirectCall("c1")?.ok == true)
        assertEquals("chime", store.loadCallMuteSettings()?.ringtone)
        assertTrue(store.muteCallsFor("dm_aarav")?.ok == true)
        assertEquals(listOf(listOf("me-1", "dm_aarav")), callsNamed(fake, "muteCallUser"))
        assertTrue(store.setCallMuteSettings(muteAll = true)?.muteAll == true)
        assertEquals(listOf(listOf("me-1", true, null)), callsNamed(fake, "setCallMuteSettings"))
    }

    // ---- (c) null / error / throw → last-known state kept ------------

    @Test
    fun nullResponse_keepsLastKnownState() = runTest {
        // No handlers at all: every call returns null (offline).
        val (store) = store(api = FakeBackendApi())
        val before = store.state.value
        store.refreshInbox()
        store.refreshThread("dm_aarav")
        store.refreshOfficial()
        assertEquals(before, store.state.value)
        assertFalse(store.sendMessage("dm_aarav", "never sent"))
        assertTrue(store.messagesFor("dm_aarav").none { it.text == "never sent" })
        assertEquals("Couldn't reach the server", store.takeLastError())
        assertNull(store.takeLastError())
        store.toggleMuteRemote("dm_aarav")
        assertFalse(store.conversation("dm_aarav")?.muted == true)
        assertFalse(store.deleteConversationRemote("dm_aarav"))
        assertEquals(before.conversations.size, store.state.value.conversations.size)
    }

    @Test
    fun errorResponse_sendBlocked_keepsState_andMapsError() = runTest {
        val fake = fakeWith(
            mapOf(
                "sendDirectMessage" to { _: List<Any?> ->
                    SendDirectMessageResponse(ok = false, error = "content_blocked")
                },
                "sendInboxRedEnvelope" to { _: List<Any?> ->
                    SendRedEnvelopeResponse(ok = false, error = "vip6_required_for_red_envelope")
                },
                "muteMessageUser" to { _: List<Any?> ->
                    MessageMuteResponse(ok = false, error = "invalid_mute_target")
                },
            ),
        )
        val (store) = store(api = fake)
        val countBefore = store.messagesFor("dm_aarav").size
        assertFalse(store.sendMessage("dm_aarav", "blocked text"))
        assertEquals(countBefore, store.messagesFor("dm_aarav").size)
        assertEquals("Message blocked", store.takeLastError())
        assertFalse(store.sendEnvelopeMessage("dm_aarav", 1000L, 2))
        assertTrue(store.messagesFor("dm_aarav").none { it.kind == DmKind.ENVELOPE })
        assertEquals("Red envelopes need VIP6", store.takeLastError())
        store.toggleMuteRemote("dm_aarav")
        assertFalse(store.conversation("dm_aarav")?.muted == true)
        assertEquals("You can't mute yourself", store.takeLastError())
    }

    @Test
    fun throwingApi_keepsLastKnownState() = runTest {
        val fake = fakeWith(
            mapOf(
                "sendDirectMessage" to { _: List<Any?> -> throw RuntimeException("boom") },
                "inbox" to { _: List<Any?> -> throw RuntimeException("boom") },
            ),
        )
        val (store) = store(api = fake)
        assertFalse(store.sendMessage("dm_aarav", "x"))
        assertTrue(store.messagesFor("dm_aarav").none { it.text == "x" })
        store.refreshInbox()
        assertEquals(6, store.state.value.conversations.size)
        assertEquals("Couldn't reach the server", store.takeLastError())
    }

    @Test
    fun errorResponse_claim_keepsEnvelopeUnclaimed() = runTest {
        val fake = fakeWith(
            mapOf(
                "sendInboxRedEnvelope" to { _: List<Any?> ->
                    SendRedEnvelopeResponse(ok = true, envelopeId = "env-1")
                },
                "claimInboxRedEnvelope" to { _: List<Any?> ->
                    ClaimRedEnvelopeResponse(ok = false, error = "envelope_expired_claimed_or_not_for_you")
                },
            ),
        )
        val (store) = store(api = fake)
        assertTrue(store.sendEnvelopeMessage("dm_aarav", 1000L, 2))
        val envelope = store.messagesFor("dm_aarav").last { it.kind == DmKind.ENVELOPE }
        assertNull(store.claimEnvelopeMessage("dm_aarav", envelope.id))
        assertFalse(store.messagesFor("dm_aarav").first { it.id == envelope.id }.envelopeClaimed)
        assertEquals("Envelope expired or already claimed", store.takeLastError())
    }

    // ---- (d) push token registered once (dedup) ----------------------

    @Test
    fun pushSync_registersOnce_secondSyncSendsNothing() = runTest {
        val fake = fakeWith(
            mapOf(
                "registerPushDevice" to { _: List<Any?> -> PushDeviceResponse(ok = true, enabled = true) },
            ),
        )
        val prefsStore = mutableMapOf<String, Any?>()
        val sync = MessagePushSync(api = fake, userId = "me-1", prefs = fakePrefs(prefsStore))
        assertTrue(sync.sync("tok-1"))
        assertTrue(sync.sync("tok-1"))
        assertTrue(sync.sync("tok-1"))
        assertEquals(1, callsNamed(fake, "registerPushDevice").size)
        assertEquals(
            listOf(listOf("me-1", "tok-1", true, null)),
            callsNamed(fake, "registerPushDevice"),
        )
        // Persisted, so a fresh orchestrator (app restart) also skips it.
        val restarted = MessagePushSync(api = fake, userId = "me-1", prefs = fakePrefs(prefsStore))
        assertTrue(restarted.sync("tok-1"))
        assertEquals(1, callsNamed(fake, "registerPushDevice").size)
    }

    @Test
    fun pushSync_newToken_registersAgain() = runTest {
        val fake = fakeWith(
            mapOf(
                "registerPushDevice" to { _: List<Any?> -> PushDeviceResponse(ok = true, enabled = true) },
            ),
        )
        val sync = MessagePushSync(api = fake, userId = "me-1", prefs = fakePrefs())
        assertTrue(sync.sync("tok-1"))
        assertTrue(sync.sync("tok-2"))
        assertEquals(2, callsNamed(fake, "registerPushDevice").size)
        assertEquals("tok-2", callsNamed(fake, "registerPushDevice")[1][1])
    }

    @Test
    fun pushSync_disconnectedOrBlankToken_neverCalls() = runTest {
        val fake = fakeWith(
            mapOf(
                "registerPushDevice" to { _: List<Any?> -> PushDeviceResponse(ok = true, enabled = true) },
            ),
        )
        val noApi = MessagePushSync(api = null, userId = "me-1", prefs = fakePrefs())
        assertFalse(noApi.sync("tok-1"))
        val sync = MessagePushSync(api = fake, userId = "me-1", prefs = fakePrefs())
        assertFalse(sync.sync(null))
        assertFalse(sync.sync("   "))
        assertTrue(fake.calls.isEmpty())
        val noUser = MessagePushSync(api = fake, userId = null, prefs = fakePrefs())
        assertFalse(noUser.sync("tok-1"))
        assertTrue(fake.calls.isEmpty())
    }

    @Test
    fun pushSync_serverReject_retriesNextSync() = runTest {
        val fake = fakeWith(
            mapOf(
                "registerPushDevice" to { _: List<Any?> -> PushDeviceResponse(ok = false, error = "invalid_push_device") },
            ),
        )
        val sync = MessagePushSync(api = fake, userId = "me-1", prefs = fakePrefs())
        assertFalse(sync.sync("tok-1"))
        assertFalse(sync.sync("tok-1"))
        assertEquals(2, callsNamed(fake, "registerPushDevice").size)
    }

    @Test
    fun pushSync_setMessagePushEnabled_callsApi_onlyWhenConnected() = runTest {
        val fake = fakeWith(
            mapOf(
                "setMessagePushEnabled" to { _: List<Any?> ->
                    PushPreferencesResponse(ok = true, messageEnabled = false)
                },
            ),
        )
        val sync = MessagePushSync(api = fake, userId = "me-1", prefs = fakePrefs())
        assertTrue(sync.setMessagePushEnabled(false))
        assertEquals(listOf(listOf("me-1", false)), callsNamed(fake, "setMessagePushEnabled"))
        val noApi = MessagePushSync(api = null, userId = "me-1", prefs = fakePrefs())
        assertFalse(noApi.setMessagePushEnabled(false))
        assertEquals(1, callsNamed(fake, "setMessagePushEnabled").size)
    }

    @Test
    fun pushSync_pendingToken_handoffUsedByStoreSync() = runTest {
        val fake = fakeWith(
            mapOf(
                "registerPushDevice" to { _: List<Any?> -> PushDeviceResponse(ok = true, enabled = true) },
            ),
        )
        val (store) = store(api = fake)
        try {
            MessagePushSync.noteToken("tok-9")
            assertTrue(store.syncPushToken())
            assertEquals(listOf(listOf("me-1", "tok-9", true, null)), callsNamed(fake, "registerPushDevice"))
            // Second sync (dedup): no second call.
            assertTrue(store.syncPushToken())
            assertEquals(1, callsNamed(fake, "registerPushDevice").size)
            // Blank hand-off never overwrites the token.
            MessagePushSync.noteToken("")
            assertEquals("tok-9", MessagePushSync.pendingToken)
        } finally {
            MessagePushSync.clearPendingToken()
        }
    }
}
