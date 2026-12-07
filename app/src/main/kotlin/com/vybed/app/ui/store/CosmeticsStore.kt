package com.vybed.app.ui.store

import android.content.Context
import com.vybed.app.data.state.AppState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** One owned cosmetic (Store bag item). `expiresAtMillis` 0 = permanent. */
data class OwnedCosmetic(
    val itemId: String,
    val expiresAtMillis: Long,
) {
    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean =
        expiresAtMillis > 0L && nowMillis >= expiresAtMillis
}

private const val DAY_MILLIS: Long = 24L * 60L * 60L * 1000L

/**
 * Human-readable remaining time for an owned cosmetic.
 * Pure, unit-testable.
 */
fun cosmeticRemainingText(expiresAtMillis: Long, nowMillis: Long): String {
    if (expiresAtMillis <= 0L) return "Permanent"
    val left = expiresAtMillis - nowMillis
    if (left <= 0L) return "Expired"
    val days = left / DAY_MILLIS
    if (days >= 1L) {
        val hours = (left % DAY_MILLIS) / (60L * 60L * 1000L)
        return if (hours > 0L) "%dd %dh left".format(days, hours) else "%dd left".format(days)
    }
    val hours = left / (60L * 60L * 1000L)
    if (hours >= 1L) return "%dh left".format(hours)
    val minutes = left / (60L * 1000L)
    return "%dm left".format(minutes.coerceAtLeast(1L))
}

/**
 * Store bag — owned cosmetics + equipped item per kind.
 * Phase 7, Part 3 (LOCAL ONLY, no backend). Same pattern as the
 * Phase 5 BackpackStore: one JSON doc in "vybed_local", key
 * `store_state_v1`. One item equipped per kind at a time; expired
 * items can never be equipped. Buying is free (every Worker price is
 * 0 coins) — the purchase is recorded, nothing is ever charged.
 */
class CosmeticsStore(context: Context) {
    companion object {
        const val KEY_STORE_JSON: String = "store_state_v1"
    }

    private val prefs = context.applicationContext
        .getSharedPreferences(AppState.PREFS_NAME, Context.MODE_PRIVATE)

    private data class State(
        val owned: List<OwnedCosmetic>,
        val equipped: Map<String, String>,
    )

    private fun load(): State {
        val raw = prefs.getString(KEY_STORE_JSON, null) ?: return State(emptyList(), emptyMap())
        return runCatching {
            val obj = JSONObject(raw)
            val owned = mutableListOf<OwnedCosmetic>()
            val arr = obj.optJSONArray("owned") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isNotEmpty()) {
                    owned += OwnedCosmetic(id, o.optLong("expiresAt"))
                }
            }
            val equipped = mutableMapOf<String, String>()
            val eq = obj.optJSONObject("equipped") ?: JSONObject()
            val keys = eq.keys()
            while (keys.hasNext()) {
                val kind = keys.next()
                val id = eq.optString(kind)
                if (id.isNotEmpty()) equipped[kind] = id
            }
            State(owned, equipped)
        }.getOrElse { State(emptyList(), emptyMap()) }
    }

    private fun save(state: State) {
        val ownedArr = JSONArray()
        state.owned.forEach {
            ownedArr.put(JSONObject().put("id", it.itemId).put("expiresAt", it.expiresAtMillis))
        }
        val equippedObj = JSONObject()
        state.equipped.forEach { (kind, id) -> equippedObj.put(kind, id) }
        prefs.edit()
            .putString(KEY_STORE_JSON, JSONObject().put("owned", ownedArr).put("equipped", equippedObj).toString())
            .apply()
        _owned.value = state.owned
        _equipped.value = state.equipped
    }

    private val initial = load()
    private val _owned = MutableStateFlow(initial.owned)
    val owned: StateFlow<List<OwnedCosmetic>> = _owned.asStateFlow()
    private val _equipped = MutableStateFlow(initial.equipped)
    val equipped: StateFlow<Map<String, String>> = _equipped.asStateFlow()

    fun isOwned(itemId: String, nowMillis: Long = System.currentTimeMillis()): Boolean =
        _owned.value.any { it.itemId == itemId && !it.isExpired(nowMillis) }

    fun isEquipped(itemId: String): Boolean = _equipped.value.containsValue(itemId)

    fun equippedFor(kind: String): String? = _equipped.value[kind]

    /**
     * Buys [item] (free — all Worker prices are 0). Returns false when
     * already owned (unexpired) or when the item is reward-only
     * (rocket-chest frames are inventory-only rewards, not buyable).
     */
    fun buy(item: StoreItem): Boolean {
        if (item.rewardOnly) return false
        val now = System.currentTimeMillis()
        if (isOwned(item.id, now)) return false
        val expiresAt = if (item.permanent) 0L else now + item.durationDays * DAY_MILLIS
        val next = _owned.value.filterNot { it.itemId == item.id } +
            OwnedCosmetic(item.id, expiresAt)
        save(State(next, _equipped.value))
        return true
    }

    /** Equips an owned, unexpired item (one per kind). Returns false otherwise. */
    fun equip(item: StoreItem): Boolean {
        if (!isOwned(item.id)) return false
        val next = _equipped.value.toMutableMap()
        next[item.kind] = item.id
        save(State(_owned.value, next))
        return true
    }

    /** Takes off the equipped item of [kind] (if any). */
    fun unequip(kind: String) {
        if (!_equipped.value.containsKey(kind)) return
        val next = _equipped.value.toMutableMap()
        next.remove(kind)
        save(State(_owned.value, next))
    }
}
