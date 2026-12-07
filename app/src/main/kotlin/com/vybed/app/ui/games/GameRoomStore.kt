package com.vybed.app.ui.games

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** One local game room (lobby entry). */
data class GameRoom(
    val id: String,
    val name: String,
    val gameKey: String,
    val hostName: String,
    val memberCount: Int,
    val seatCount: Int = 8,
    val joined: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("gameKey", gameKey)
        put("hostName", hostName)
        put("memberCount", memberCount)
        put("seatCount", seatCount)
        put("joined", joined)
    }

    companion object {
        fun fromJson(obj: JSONObject): GameRoom? {
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
            return GameRoom(
                id = id,
                name = obj.optString("name", "Game Room"),
                gameKey = obj.optString("gameKey", "girls-party"),
                hostName = obj.optString("hostName", "Host"),
                memberCount = obj.optInt("memberCount", 1),
                seatCount = obj.optInt("seatCount", 8),
                joined = obj.optBoolean("joined", false),
            )
        }
    }
}

/** Game keys a game room can host. */
val GAME_ROOM_GAMES: List<Pair<String, String>> = listOf(
    "ludo" to "Ludo",
    "girls-party" to "Girls Party",
    "greedy-girl" to "Greedy Girl",
    "fruit-party" to "Fruit Party",
)

/** Display name for a game-room game key. */
fun gameRoomGameName(gameKey: String): String =
    GAME_ROOM_GAMES.firstOrNull { it.first == gameKey }?.second ?: gameKey

/**
 * Game-room lobby store — Phase 6, LOCAL ONLY.
 *
 * The list of game rooms lives in the shared local prefs file
 * "vybed_local" (key `game_rooms_v1`) so rooms created on this phone
 * are still there on the next open. First run seeds four rooms (one
 * per game) so the lobby is never empty. Create / join / leave are
 * all local: joining marks the room joined and +1 member, leaving
 * reverses it. Voice + chat + gifts + games live together in
 * [GameRoomScreen] once a room is joined.
 */
class GameRoomStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "vybed_local",
        Context.MODE_PRIVATE,
    )

    private val _rooms = MutableStateFlow(load())
    /** All game rooms, joined rooms first. */
    val rooms: StateFlow<List<GameRoom>> = _rooms.asStateFlow()

    private fun load(): List<GameRoom> {
        val raw = prefs.getString(KEY, null)
        if (raw == null) {
            val seeded = seedRooms()
            save(seeded)
            return seeded
        }
        return try {
            val array = JSONArray(raw)
            (0 until array.length())
                .mapNotNull { GameRoom.fromJson(array.optJSONObject(it) ?: return@mapNotNull null) }
                .ifEmpty { seedRooms() }
        } catch (_: Exception) {
            seedRooms()
        }
    }

    private fun seedRooms(): List<GameRoom> = listOf(
        GameRoom("gr-seed-ludo", "Ludo Night", "ludo", "Ara", 5),
        GameRoom("gr-seed-girls", "Girls Party Live", "girls-party", "Rio", 7),
        GameRoom("gr-seed-greedy", "Greedy Girl Table", "greedy-girl", "Mia", 4),
        GameRoom("gr-seed-fruit", "Fruit Party Room", "fruit-party", "Zed", 6),
    )

    private fun save(rooms: List<GameRoom>) {
        val array = JSONArray()
        rooms.forEach { array.put(it.toJson()) }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    /** Creates a room (joined at once — the creator is in the room). */
    fun createRoom(name: String, gameKey: String, hostName: String): GameRoom {
        val room = GameRoom(
            id = "gr-${System.currentTimeMillis()}",
            name = name.ifBlank { "${gameRoomGameName(gameKey)} Room" },
            gameKey = gameKey,
            hostName = hostName,
            memberCount = 1,
            joined = true,
        )
        val next = listOf(room) + _rooms.value
        _rooms.value = next
        save(next)
        return room
    }

    /** Joins a room (+1 member). No-op when already joined. */
    fun joinRoom(id: String) {
        val next = _rooms.value.map {
            if (it.id == id && !it.joined) it.copy(joined = true, memberCount = it.memberCount + 1)
            else it
        }
        _rooms.value = next.sortedWith(compareByDescending<GameRoom> { it.joined })
        save(_rooms.value)
    }

    /** Leaves a room (−1 member, never below 1). */
    fun leaveRoom(id: String) {
        val next = _rooms.value.map {
            if (it.id == id && it.joined) {
                it.copy(joined = false, memberCount = (it.memberCount - 1).coerceAtLeast(1))
            } else it
        }
        _rooms.value = next
        save(next)
    }

    fun roomById(id: String): GameRoom? = _rooms.value.firstOrNull { it.id == id }

    companion object {
        private const val KEY = "game_rooms_v1"
    }
}
