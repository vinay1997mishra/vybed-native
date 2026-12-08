package com.vybed.app.ui.me

import android.content.Context
import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Friends list (Batch 2 part 4, NEW file, LOCAL ONLY).
 *
 * Flutter loads friends from the server (`backend.friends` —
 * `mine_social_screens.dart:1514`, used for CP invites to mutual
 * friends). There is no server connection in this build, so the
 * native list is local-only: friends are added here by internal ID
 * and kept on this phone (same `vybed_local` prefs as everything
 * else). IDs follow the app-wide rule — internal IDs only, never a
 * leading 0. Removing a friend is local too. When the backend
 * connects, this store is replaced by the server list (Batch 4).
 */

/** One local friend: internal user id + display name. */
data class LocalFriend(val userId: String, val displayName: String)

/**
 * A friend id is a valid internal id: digits only, no leading zero.
 * (App-wide ID rule: "No ID ever gets a leading 0"; display the
 * internal ID, never the public/padded form.)
 */
fun isValidFriendId(id: String): Boolean =
    Regex("^[1-9][0-9]*$").matches(id.trim())

/** Adds [friend] unless the id is already listed (dedup by id). */
fun addFriendToList(friends: List<LocalFriend>, friend: LocalFriend): List<LocalFriend> {
    if (friends.any { it.userId == friend.userId }) return friends
    return friends + friend
}

/** Removes the friend with [userId]. */
fun removeFriendFromList(friends: List<LocalFriend>, userId: String): List<LocalFriend> =
    friends.filter { it.userId != userId }

/** Local friends store (prefs-backed, JSON array). */
class FriendsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun friends(): List<LocalFriend> {
        val raw = prefs.getString(KEY_FRIENDS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val obj = array.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id").trim()
                val name = obj.optString("name").trim().ifBlank { id }
                if (id.isEmpty()) null else LocalFriend(id, name)
            }
        }.getOrElse { emptyList() }
    }

    fun addFriend(friend: LocalFriend): Boolean {
        if (!isValidFriendId(friend.userId)) return false
        save(addFriendToList(friends(), friend))
        return true
    }

    fun removeFriend(userId: String) {
        save(removeFriendFromList(friends(), userId))
    }

    private fun save(friends: List<LocalFriend>) {
        val array = JSONArray()
        friends.forEach { array.put(JSONObject().put("id", it.userId).put("name", it.displayName)) }
        prefs.edit().putString(KEY_FRIENDS, array.toString()).apply()
    }

    companion object {
        const val PREFS_NAME: String = "vybed_local"
        const val KEY_FRIENDS: String = "friends_list_v1"
    }
}

@Composable
fun FriendsListScreen(navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val store = remember { FriendsStore(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var friends by remember { mutableStateOf(store.friends()) }
    var newId by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "Friends", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))
            MeLocalNote("Local friends list — add friends by their VybeD ID. Stored only on this phone.")
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = newId,
                onValueChange = { newId = it },
                label = { Text("Friend's VybeD ID", color = VybeDColors.Muted) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = TextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = VybeDColors.PurpleMid,
                    unfocusedContainerColor = VybeDColors.PurpleMid,
                    focusedIndicatorColor = VybeDColors.Gold,
                    unfocusedIndicatorColor = VybeDColors.PurpleLight,
                    cursorColor = VybeDColors.Gold,
                ),
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("Name (optional)", color = VybeDColors.Muted) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = TextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = VybeDColors.PurpleMid,
                    unfocusedContainerColor = VybeDColors.PurpleMid,
                    focusedIndicatorColor = VybeDColors.Gold,
                    unfocusedIndicatorColor = VybeDColors.PurpleLight,
                    cursorColor = VybeDColors.Gold,
                ),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VybeDColors.Gold)
                    .clickable {
                        navGuard.tryNavigate {
                            val id = newId.trim()
                            if (!isValidFriendId(id)) {
                                notice("Enter a valid VybeD ID (digits, no leading 0).")
                                return@tryNavigate
                            }
                            if (store.addFriend(LocalFriend(id, newName.trim().ifBlank { id }))) {
                                friends = store.friends()
                                newId = ""
                                newName = ""
                                notice("Friend added (local only).")
                            } else {
                                notice("Could not add this friend.")
                            }
                        }
                    }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Add friend",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(20.dp))

            if (friends.isEmpty()) {
                Text(
                    "No friends yet — add your first friend by ID above.",
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                )
            } else {
                MeSectionLabel("Your friends (${friends.size})")
                Spacer(modifier = Modifier.height(8.dp))
                friends.forEach { friend ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleMid)
                            .padding(vertical = 10.dp, horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        UserAvatar(
                            imageUrl = null,
                            displayName = friend.displayName,
                            modifier = Modifier.size(40.dp),
                            fontSize = 16.sp,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                friend.displayName,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "ID: ${friend.userId}",
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                            )
                        }
                        Text(
                            text = "Remove",
                            color = VybeDColors.Danger,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                navGuard.tryNavigate {
                                    store.removeFriend(friend.userId)
                                    friends = store.friends()
                                    notice("Friend removed (local only).")
                                }
                            },
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
