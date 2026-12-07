package com.vybed.app.ui.gifts

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Backpack — owned gifts (Store bag), Phase 5, Part AB. LOCAL ONLY.
 *
 * Owned gifts live in the shared local prefs file "vybed_local", key
 * "backpack_state_v1", as a JSON array of {giftId, count,
 * expiresAtMillis}. Sending a backpack gift consumes one owned copy
 * instead of coins (see [RoomViewModel.sendGiftToRecipients] —
 * `fromBackpack = true`); expired copies can never be sent.
 *
 * Seed (first run only, clearly local): Rose x5 (7 days), Crown x2
 * (7 days), Lucky Coin x3 (3 days). "Lucky Coin" is a local-only gift
 * (id "lucky-coin") — it is not in the Worker catalogue, so
 * [giftItemForOwned] maps it to a local [GiftItem].
 */
data class OwnedGift(
    val giftId: String,
    val count: Int,
    val expiresAtMillis: Long,
) {
    /** True once the expiry time has passed. */
    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean =
        nowMillis >= expiresAtMillis
}

private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

/** Local-only Lucky Coin gift (seed item — not in the Worker catalogue). */
val LOCAL_LUCKY_COIN = GiftItem(
    id = "lucky-coin",
    name = "Lucky Coin",
    emoji = "\uD83E\uDE99",
    coinCost = 777L,
    vipLevel = 0,
    category = "lucky",
)

/** Maps an owned gift to its catalogue item (local fallback for unknowns). */
fun giftItemForOwned(owned: OwnedGift): GiftItem =
    giftById(owned.giftId)
        ?: if (owned.giftId == LOCAL_LUCKY_COIN.id) LOCAL_LUCKY_COIN
        else GiftItem(
            id = owned.giftId,
            name = "Gift",
            emoji = "\uD83C\uDF81",
            coinCost = 0L,
            vipLevel = 0,
            category = "backpack",
        )

class BackpackStore(context: Context) {
    companion object {
        private const val KEY_BACKPACK = "backpack_state_v1"
        private var instance: BackpackStore? = null

        /** Singleton per process — one source of truth for the backpack. */
        fun get(context: Context): BackpackStore =
            instance ?: BackpackStore(context.applicationContext).also { instance = it }
    }

    private val prefs = context.applicationContext
        .getSharedPreferences("vybed_local", Context.MODE_PRIVATE)

    private val _owned = MutableStateFlow(loadOwned())
    /** Owned gifts (never expired — expired copies are pruned on load). */
    val owned: StateFlow<List<OwnedGift>> = _owned.asStateFlow()

    private fun loadOwned(): List<OwnedGift> {
        val raw = prefs.getString(KEY_BACKPACK, null)
        if (raw == null) {
            // First run — seed the local demo backpack, then persist it.
            val seeded = listOf(
                OwnedGift("rose", 5, System.currentTimeMillis() + 7 * DAY_MILLIS),
                OwnedGift("crown", 2, System.currentTimeMillis() + 7 * DAY_MILLIS),
                OwnedGift(LOCAL_LUCKY_COIN.id, 3, System.currentTimeMillis() + 3 * DAY_MILLIS),
            )
            save(seeded)
            return seeded
        }
        return try {
            val array = JSONArray(raw)
            val now = System.currentTimeMillis()
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val owned = OwnedGift(
                        giftId = obj.optString("giftId"),
                        count = obj.optInt("count"),
                        expiresAtMillis = obj.optLong("expiresAtMillis"),
                    )
                    if (owned.giftId.isNotEmpty() && owned.count > 0 && !owned.isExpired(now)) {
                        add(owned)
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun save(owned: List<OwnedGift>) {
        val array = JSONArray()
        owned.forEach {
            array.put(
                JSONObject()
                    .put("giftId", it.giftId)
                    .put("count", it.count)
                    .put("expiresAtMillis", it.expiresAtMillis),
            )
        }
        prefs.edit().putString(KEY_BACKPACK, array.toString()).apply()
    }

    private fun updateAndSave(next: List<OwnedGift>) {
        _owned.value = next
        save(next)
    }

    /** How many usable copies of [giftId] are owned (0 when none/expired). */
    fun countOf(giftId: String): Int =
        _owned.value.firstOrNull { it.giftId == giftId }?.count ?: 0

    /**
     * Consumes one owned copy of [giftId]. Returns false (and changes
     * nothing) when no usable copy is owned.
     */
    fun useGift(giftId: String): Boolean {
        val current = _owned.value
        val entry = current.firstOrNull { it.giftId == giftId } ?: return false
        if (entry.count <= 0 || entry.isExpired()) return false
        val next = if (entry.count == 1) {
            current - entry
        } else {
            current.map {
                if (it.giftId == giftId) it.copy(count = it.count - 1) else it
            }
        }
        updateAndSave(next)
        return true
    }

    /**
     * Removes one owned copy of [giftId] without using it (the
     * Backpack "Remove" action). Works even on expired copies.
     * Returns false when nothing is owned.
     */
    fun removeGift(giftId: String): Boolean {
        val current = _owned.value
        val entry = current.firstOrNull { it.giftId == giftId } ?: return false
        val next = if (entry.count <= 1) {
            current - entry
        } else {
            current.map {
                if (it.giftId == giftId) it.copy(count = it.count - 1) else it
            }
        }
        updateAndSave(next)
        return true
    }

    /**
     * Adds [count] copies of [giftId], valid for [daysValid] days from
     * now. Merges with an existing entry (counts add, expiry extends).
     */
    fun addGift(giftId: String, count: Int, daysValid: Long) {
        if (count <= 0 || daysValid <= 0) return
        val now = System.currentTimeMillis()
        val expiresAt = now + daysValid * DAY_MILLIS
        val current = _owned.value
        val existing = current.firstOrNull { it.giftId == giftId }
        val next = if (existing == null) {
            current + OwnedGift(giftId, count, expiresAt)
        } else {
            current.map {
                if (it.giftId == giftId) {
                    it.copy(
                        count = it.count + count,
                        expiresAtMillis = maxOf(it.expiresAtMillis, expiresAt),
                    )
                } else {
                    it
                }
            }
        }
        updateAndSave(next)
    }
}
