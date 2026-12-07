package com.vybed.app.ui.gifts

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Custom gifts — locally-created gifts, Phase 5, Part AB. LOCAL ONLY.
 *
 * Lives in the shared local prefs file "vybed_local", key
 * "custom_gifts_v1", as a JSON array of {id, name, coinCost, emoji,
 * createdAtMillis}. Shown in the Custom category of the gift panel.
 * Nothing here is ever sent to a server.
 */
data class CustomGift(
    val id: String,
    val name: String,
    val coinCost: Long,
    val emoji: String,
    val createdAtMillis: Long,
) {
    /** Custom gifts render as catalogue gifts in the panel grid. */
    fun toGiftItem(): GiftItem = GiftItem(
        id = id,
        name = name,
        emoji = emoji,
        coinCost = coinCost,
        vipLevel = 0,
        category = "custom",
    )
}

class CustomGiftStore(context: Context) {
    companion object {
        private const val KEY_CUSTOM_GIFTS = "custom_gifts_v1"
        private var instance: CustomGiftStore? = null

        /** Singleton per process — one source of truth for custom gifts. */
        fun get(context: Context): CustomGiftStore =
            instance ?: CustomGiftStore(context.applicationContext).also { instance = it }
    }

    private val prefs = context.applicationContext
        .getSharedPreferences("vybed_local", Context.MODE_PRIVATE)

    private val _gifts = MutableStateFlow(loadGifts())
    /** Locally-created custom gifts, newest first. */
    val gifts: StateFlow<List<CustomGift>> = _gifts.asStateFlow()

    private fun loadGifts(): List<CustomGift> {
        val raw = prefs.getString(KEY_CUSTOM_GIFTS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val name = obj.optString("name")
                    if (id.isEmpty() || name.isEmpty()) continue
                    add(
                        CustomGift(
                            id = id,
                            name = name,
                            coinCost = obj.optLong("coinCost"),
                            emoji = obj.optString("emoji").ifEmpty { "\u2728" },
                            createdAtMillis = obj.optLong("createdAtMillis"),
                        ),
                    )
                }
            }.sortedByDescending { it.createdAtMillis }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun save(gifts: List<CustomGift>) {
        val array = JSONArray()
        gifts.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("coinCost", it.coinCost)
                    .put("emoji", it.emoji)
                    .put("createdAtMillis", it.createdAtMillis),
            )
        }
        prefs.edit().putString(KEY_CUSTOM_GIFTS, array.toString()).apply()
    }

    /**
     * Creates a custom gift. Blank names and negative costs are
     * rejected (returns null, nothing is saved).
     */
    fun create(name: String, coinCost: Long, emoji: String): CustomGift? {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() || coinCost < 0) return null
        val gift = CustomGift(
            id = "custom-" + UUID.randomUUID().toString(),
            name = trimmedName,
            coinCost = coinCost,
            emoji = emoji.trim().ifEmpty { "\u2728" },
            createdAtMillis = System.currentTimeMillis(),
        )
        val next = (listOf(gift) + _gifts.value).sortedByDescending { it.createdAtMillis }
        _gifts.value = next
        save(next)
        return gift
    }

    /** Deletes a custom gift by id (no-op when the id is unknown). */
    fun delete(id: String) {
        val next = _gifts.value.filterNot { it.id == id }
        if (next.size == _gifts.value.size) return
        _gifts.value = next
        save(next)
    }
}
