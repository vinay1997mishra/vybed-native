package com.vybed.app.data.state

import android.content.Context
import android.content.SharedPreferences
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.SaveProfileRequest
import com.vybed.app.data.api.SaveProfileResponse
import com.vybed.app.data.api.UserProfile
import com.vybed.app.data.api.WalletResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * LOCAL PLACEHOLDER — backend later, jab Mr. Wrong kahe.
 *
 * APP-ONLY AppState (2026-12-07, Mr. Wrong: "Sirf app banega abhi bas,
 * na backend na server"). No network, no token, no server session.
 * Everything here lives in the local SharedPreferences file
 * "vybed_local" on this phone only.
 *
 * Placeholder balances: coins = 9,000,000 on first run (LOCAL DEMO
 * balance, $1 scale FINAL for this app — so sending gifts works offline; clearly
 * labelled local, never real money), diamonds = 120 (Dart default),
 * vipLevel = 0.
 *
 * BATCH 1e WIRING (no live connection yet): [AppState] takes an
 * OPTIONAL [BackendApi] (`backendApi`, default null = disconnected).
 * With no client every behaviour below is exactly the local-only
 * behaviour it always was. With a client attached (connect time),
 * [refreshWallet] pulls coins/diamonds from `wallet()`,
 * [syncProfileToServer] pushes profile fields via `saveUserProfile`
 * (+ `setUserLanguage`), [bindGoogleOnServer] links Google via
 * `bindGoogleIdentity`, and [applyServerSession] applies a server
 * session (real user id, never a generated "local-" id). A null or
 * not-ok answer always keeps the last-known local state — never a
 * crash, never raw JSON. No live token, no live socket, no server
 * call happens while `backendApi` is null.
 *
 * DO NOT add any backend method here beyond profile/refresh/login
 * session (Batch 1e scope) and do NOT import anything from the
 * parked backend packages.
 * The parked backend lives in `parked-backend/` (gitignored, local
 * only) and is restored only when Mr. Wrong says so.
 */
class AppState(context: Context, private val backendApi: BackendApi? = null) {

    companion object {
        /** Local-only prefs file — never shared with any server. */
        const val PREFS_NAME: String = "vybed_local"

        /** Fresh-state diamonds, matching the Dart `AppState` default. */
        const val FRESH_DIAMONDS: Long = 120L

        private const val KEY_LOGGED_IN = "logged_in"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_PROVIDER = "provider"
        private const val KEY_DATE_OF_BIRTH = "date_of_birth"
        private const val KEY_COUNTRY_CODE = "country_code"
        private const val KEY_COUNTRY_NAME = "country_name"
        private const val KEY_GENDER = "gender"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_COINS = "coins"
        private const val KEY_DIAMONDS = "diamonds"
        private const val KEY_VIP_LEVEL = "vip_level"
        private const val KEY_ROLE_TAG = "role_tag"
        private const val KEY_BGM_VOLUME = "bgm_volume"
        private const val KEY_BGM_MUTED = "bgm_muted"
        private const val KEY_ROOM_THEME_PREFIX = "room_theme_"
        private const val KEY_WALLET_TX = "wallet_tx_v1"

        /** Local demo balance, $1 = 9,000,000 coins scale (FINAL). Local only. */
        const val LOCAL_DEMO_COINS: Long = 9_000_000L

        /** Wallet ledger is capped at the newest 100 entries. */
        const val MAX_TRANSACTIONS: Int = 100
    }

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Application context, for singleton stores that need one (GiftHistoryStore). */
    val appContext: Context = context.applicationContext

    /**
     * The attached server client, if the connect step supplied one
     * (null = disconnected). Screens that sync with the server (e.g.
     * the Blocklist screen's unblock) read it through here instead of
     * growing their own client.
     */
    fun backendApi(): BackendApi? = backendApi

    private val _reloginMessage = MutableStateFlow<String?>(null)
    /** Clear message shown on the Google login screen after the
     *  server rejects an old session (re-login required). */
    val reloginMessage: StateFlow<String?> = _reloginMessage.asStateFlow()

    private val _isAuthenticated = MutableStateFlow(false)
    /** True once a local sign-in has happened (or was restored). */
    val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    private val _userId = MutableStateFlow<String?>(null)
    val userId: StateFlow<String?> = _userId.asStateFlow()

    private val _displayName = MutableStateFlow<String?>(null)
    val displayName: StateFlow<String?> = _displayName.asStateFlow()

    private val _authProvider = MutableStateFlow(
        prefs.getString(KEY_PROVIDER, null)?.takeIf { it.isNotBlank() } ?: "google",
    )
    /**
     * Sign-in provider label — "google" (Google-only login; local only,
     * nothing is sent anywhere). Older installs may still carry the
     * legacy "email" label until they bind Google; the Bind Account
     * screen reads this; [bindGoogle] flips it to "google".
     */
    val authProvider: StateFlow<String> = _authProvider.asStateFlow()

    private val _coins = MutableStateFlow(0L)
    val coins: StateFlow<Long> = _coins.asStateFlow()

    private val _transactions = MutableStateFlow<List<WalletTx>>(emptyList())
    /** Wallet ledger, newest first (last 100). Local only. */
    val transactions: StateFlow<List<WalletTx>> = _transactions.asStateFlow()

    init {
        // Load the persisted coin balance, or seed the local demo
        // balance on first run (key absent — never re-seed after that,
        // so spending is never undone by a restart).
        val firstRun = !prefs.contains(KEY_COINS)
        if (firstRun) {
            _coins.value = LOCAL_DEMO_COINS
            prefs.edit().putLong(KEY_COINS, LOCAL_DEMO_COINS).apply()
        } else {
            _coins.value = prefs.getLong(KEY_COINS, 0L).coerceAtLeast(0L)
        }
        com.vybed.app.data.api.SessionRelogin.onReloginRequired = {
            com.vybed.app.data.session.SessionStore(appContext)
                .clearSessionToken()
            if (_isAuthenticated.value) signOut()
            _reloginMessage.value = "Please sign in again with Google."
        }
        _transactions.value = loadTransactions()
        if (firstRun && _transactions.value.isEmpty()) {
            // First run only: record where the demo balance came from.
            addTransaction(
                label = "Welcome bonus +9,000,000 coins (local demo)",
                coinsDelta = LOCAL_DEMO_COINS,
                diamondsDelta = 0L,
            )
        }
    }

    private fun loadTransactions(): List<WalletTx> {
        val raw = prefs.getString(KEY_WALLET_TX, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    if (id.isEmpty()) continue
                    add(
                        WalletTx(
                            id = id,
                            timeMillis = obj.optLong("timeMillis"),
                            label = obj.optString("label"),
                            coinsDelta = obj.optLong("coinsDelta"),
                            diamondsDelta = obj.optLong("diamondsDelta"),
                        ),
                    )
                }
            }.sortedByDescending { it.timeMillis }.take(MAX_TRANSACTIONS)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveTransactions(transactions: List<WalletTx>) {
        val array = JSONArray()
        transactions.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id)
                    .put("timeMillis", it.timeMillis)
                    .put("label", it.label)
                    .put("coinsDelta", it.coinsDelta)
                    .put("diamondsDelta", it.diamondsDelta),
            )
        }
        prefs.edit().putString(KEY_WALLET_TX, array.toString()).apply()
    }

    /**
     * Adjusts the coin balance by [delta] (negative = spend) and
     * persists it. Returns false — and changes NOTHING — when the
     * result would go below 0. Gifts cut coins through here, so an
     * unaffordable send never changes the balance.
     */
    fun adjustCoins(delta: Long): Boolean {
        val next = applyCoinDelta(_coins.value, delta) ?: return false
        _coins.value = next
        prefs.edit().putLong(KEY_COINS, next).apply()
        return true
    }

    /**
     * Adjusts the diamond balance by [delta] (negative = spend) and
     * persists it. Returns false — and changes NOTHING — when the
     * result would go below 0. Diamond exchange cuts through here.
     */
    fun adjustDiamonds(delta: Long): Boolean {
        val next = _diamonds.value + delta
        if (next < 0L) return false
        _diamonds.value = next
        prefs.edit().putLong(KEY_DIAMONDS, next).apply()
        return true
    }

    /**
     * Records one wallet ledger entry (newest first, last 100 kept)
     * and persists it. Local only.
     */
    fun addTransaction(label: String, coinsDelta: Long, diamondsDelta: Long) {
        val entry = WalletTx(
            id = UUID.randomUUID().toString(),
            timeMillis = System.currentTimeMillis(),
            label = label,
            coinsDelta = coinsDelta,
            diamondsDelta = diamondsDelta,
        )
        val next = (listOf(entry) + _transactions.value).take(MAX_TRANSACTIONS)
        _transactions.value = next
        saveTransactions(next)
    }

    // Diamonds persist too (key absent = fresh-install default 120).
    private val _diamonds = MutableStateFlow(
        if (prefs.contains(KEY_DIAMONDS)) {
            prefs.getLong(KEY_DIAMONDS, FRESH_DIAMONDS).coerceAtLeast(0L)
        } else {
            FRESH_DIAMONDS
        },
    )
    val diamonds: StateFlow<Long> = _diamonds.asStateFlow()

    private val _vipLevel = MutableStateFlow(
        prefs.getInt(KEY_VIP_LEVEL, 0).coerceIn(0, 18),
    )
    val vipLevel: StateFlow<Int> = _vipLevel.asStateFlow()

    // Role tag on the ID (coin-seller / merchant / ...), server-set.
    private val _roleTag = MutableStateFlow(
        prefs.getString(KEY_ROLE_TAG, null)?.takeIf { it.isNotBlank() },
    )
    val roleTag: StateFlow<String?> = _roleTag.asStateFlow()

    // Phase 8: the app language IS a flow now (Settings showed a
    // placeholder before — AppState stored it in prefs but exposed
    // nothing). Default "English", like the Flutter app.
    private val _language = MutableStateFlow(
        prefs.getString(KEY_LANGUAGE, "English")?.takeIf { it.isNotBlank() }
            ?: "English",
    )
    val language: StateFlow<String> = _language.asStateFlow()

    /**
     * Sets the local app language (persisted). The picker only offers
     * the Flutter 8-language list; anything else falls back to
     * "English". Local only — the UI strings stay English in this
     * build (full i18n strings ship with the server-backed app).
     */
    fun setLanguage(language: String) {
        val safe = language.trim().ifEmpty { "English" }
        _language.value = safe
        prefs.edit().putString(KEY_LANGUAGE, safe).apply()
    }

    /**
     * Sets the local VIP level (persisted). Used by the welcome pack
     * (VIP1 free for 15 days). The full app sets VIP from the server;
     * locally this is the only writer.
     */
    fun setVipLevel(level: Int) {
        val safe = level.coerceIn(0, 18)
        _vipLevel.value = safe
        prefs.edit().putInt(KEY_VIP_LEVEL, safe).apply()
    }

    private val _bgmVolume = MutableStateFlow(
        prefs.getFloat(KEY_BGM_VOLUME, 0.7f).coerceIn(0f, 1f),
    )
    /** BGM volume 0.0–1.0, persisted across restarts (Part C, G13). */
    val bgmVolume: StateFlow<Float> = _bgmVolume.asStateFlow()

    private val _bgmMuted = MutableStateFlow(
        prefs.getBoolean(KEY_BGM_MUTED, false),
    )
    /** BGM muted, persisted across restarts (Part C, G13). */
    val bgmMuted: StateFlow<Boolean> = _bgmMuted.asStateFlow()

    /** Sets the BGM volume (persisted). */
    fun setBgmVolume(volume: Float) {
        val safe = volume.coerceIn(0f, 1f)
        _bgmVolume.value = safe
        prefs.edit().putFloat(KEY_BGM_VOLUME, safe).apply()
    }

    /** Sets the BGM mute state (persisted). */
    fun setBgmMuted(muted: Boolean) {
        _bgmMuted.value = muted
        prefs.edit().putBoolean(KEY_BGM_MUTED, muted).apply()
    }

    /**
     * Room theme chosen for a room, persisted per room id (Mr. Wrong,
     * 2026-12-08 ~13:52 IST: theme show hote hi gayab nahi honi
     * chahiye — room wapas aane par bhi wahi theme rahe). Raw stored
     * string; callers normalise it (unknown ids fall back to OFFICIAL).
     * Null when no theme was ever chosen for this room.
     */
    fun savedRoomThemeId(roomId: String): String? =
        prefs.getString(KEY_ROOM_THEME_PREFIX + roomId, null)?.takeIf { it.isNotBlank() }

    /** Persists the room theme chosen for a room id. */
    fun saveRoomThemeId(roomId: String, themeId: String) {
        prefs.edit().putString(KEY_ROOM_THEME_PREFIX + roomId, themeId).apply()
    }

    private val _avatarKey = MutableStateFlow<String?>(null)
    val avatarKey: StateFlow<String?> = _avatarKey.asStateFlow()

    /**
     * Restores the locally saved login — reads only the "vybed_local"
     * logged-in flag + saved name/id. NO network call of any kind.
     * Returns true when a local login was restored.
     */
    suspend fun restoreSession(): Boolean {
        if (!prefs.getBoolean(KEY_LOGGED_IN, false)) return false
        val savedUserId = prefs.getString(KEY_USER_ID, null)?.trim().orEmpty()
        if (savedUserId.isEmpty()) return false
        _userId.value = savedUserId
        _displayName.value = prefs.getString(KEY_DISPLAY_NAME, null)?.trim()
            ?.takeIf { it.isNotEmpty() }
        _authProvider.value =
            prefs.getString(KEY_PROVIDER, null)?.takeIf { it.isNotBlank() } ?: "google"
        _isAuthenticated.value = true
        return true
    }

    /**
     * Local sign-in (no server): marks the user authenticated, generates
     * a local user id ("local-" + random) and saves the flag + name to
     * prefs. `provider` is only the local label ("google" for Google-only
     * login; legacy installs may still carry "email") — nothing is
     * sent anywhere.
     */
    fun localSignIn(displayName: String, provider: String) {
        val localId = "local-" + UUID.randomUUID().toString()
        prefs.edit()
            .putBoolean(KEY_LOGGED_IN, true)
            .putString(KEY_USER_ID, localId)
            .putString(KEY_DISPLAY_NAME, displayName)
            .putString(KEY_PROVIDER, provider)
            .apply()
        _userId.value = localId
        _displayName.value = displayName
        _authProvider.value = provider
        _isAuthenticated.value = true
        // Re-seed the local demo balance when the prefs were wiped
        // (e.g. sign-out cleared them) — same first-run rule as init.
        if (!prefs.contains(KEY_COINS)) {
            _coins.value = LOCAL_DEMO_COINS
            prefs.edit().putLong(KEY_COINS, LOCAL_DEMO_COINS).apply()
            if (_transactions.value.isEmpty()) {
                addTransaction(
                    label = "Welcome bonus +9,000,000 coins (local demo)",
                    coinsDelta = LOCAL_DEMO_COINS,
                    diamondsDelta = 0L,
                )
            }
        }
    }

    /**
     * Applies a SERVER session (Batch 1e wiring): the real user id from
     * the session response — never a generated "local-" id — plus the
     * display name, provider and, when the server sent them, the coin /
     * diamond balances and VIP level. Returns false — and changes
     * NOTHING — when the server user has no id. Local sign-in
     * ([localSignIn]) stays untouched for the disconnected path.
     */
    fun applyServerSession(user: UserProfile, provider: String): Boolean {
        val serverId = user.id.trim()
        if (serverId.isEmpty()) return false
        prefs.edit()
            .putBoolean(KEY_LOGGED_IN, true)
            .putString(KEY_USER_ID, serverId)
            .putString(KEY_DISPLAY_NAME, user.displayName)
            .putString(KEY_PROVIDER, provider)
            .apply()
        _userId.value = serverId
        _displayName.value = user.displayName
        _authProvider.value = provider
        _isAuthenticated.value = true
        _avatarKey.value = user.avatarKey?.takeIf { it.isNotBlank() }
        user.language?.takeIf { it.isNotBlank() }?.let { _language.value = it }
        setServerBalances(user.coins, user.diamonds)
        user.vipLevel?.let { setVipLevel(it) }
        _roleTag.value = user.roleTag?.takeIf { it.isNotBlank() }
        prefs.edit().putString(KEY_ROLE_TAG, _roleTag.value).apply()
        return true
    }

    /**
     * Sets coin/diamond balances ABSOLUTELY from the server (null =
     * leave that balance alone) and persists them. Only the server
     * refresh path uses this; local spending still goes through
     * [adjustCoins]/[adjustDiamonds].
     */
    private fun setServerBalances(coins: Long?, diamonds: Long?) {
        if (coins != null && coins >= 0L) {
            _coins.value = coins
            prefs.edit().putLong(KEY_COINS, coins).apply()
        }
        if (diamonds != null && diamonds >= 0L) {
            _diamonds.value = diamonds
            prefs.edit().putLong(KEY_DIAMONDS, diamonds).apply()
        }
    }

    /**
     * Saves the first-login profile locally (name, DOB, country, gender,
     * language) and updates the flows. Avatar is NOT handled here —
     * it stays local-only until the avatar work lands.
     */
    fun applyLocalProfile(
        displayName: String,
        dateOfBirth: String,
        countryCode: String?,
        countryName: String?,
        gender: String?,
        language: String?,
    ) {
        prefs.edit()
            .putString(KEY_DISPLAY_NAME, displayName)
            .putString(KEY_DATE_OF_BIRTH, dateOfBirth)
            .putString(KEY_COUNTRY_CODE, countryCode)
            .putString(KEY_COUNTRY_NAME, countryName)
            .putString(KEY_GENDER, gender)
            .putString(KEY_LANGUAGE, language)
            .apply()
        _displayName.value = displayName
        // Keep the language flow in sync with the profile form.
        if (!language.isNullOrBlank()) _language.value = language
    }

    /**
     * Pushes the profile to the server (Batch 1e wiring, `POST
     * /api/users/profile` + best-effort `setUserLanguage`). Returns
     * true only when the server accepted the profile. Returns false —
     * and changes NOTHING server-side — when there is no client, no
     * user id, or the answer is missing/not-ok; the local profile
     * (saved by [applyLocalProfile] first) is the last-known state
     * and stays exactly as it is.
     */
    suspend fun syncProfileToServer(
        displayName: String,
        dateOfBirth: String,
        countryCode: String?,
        countryName: String?,
        flagEmoji: String?,
        gender: String?,
        language: String?,
    ): Boolean {
        val userId = _userId.value ?: return false
        val saved = saveProfileOnServer(
            backendApi,
            SaveProfileRequest(
                userId = userId,
                displayName = displayName,
                dateOfBirth = dateOfBirth,
                countryCode = countryCode,
                countryName = countryName,
                flagEmoji = flagEmoji,
                gender = gender,
                language = language,
            ),
        ) != null
        if (saved && !language.isNullOrBlank()) {
            // Best-effort: the language preference is a separate
            // server call (Flutter `saveLanguagePreference`); a
            // failure here never fails the profile save itself.
            runCatching { backendApi?.setUserLanguage(userId, language) }
        }
        return saved
    }

    /**
     * Bind account (Phase 8 follow-up): link the local Google account to
     * this VybeD ID. Local only — flips the provider label to "google"
     * and persists it. The server-side link (`bindGoogleAccount` in
     * Flutter) syncs after the backend connects; until then the local
     * link is what the Bind Account screen shows. No-op when already
     * linked.
     */
    fun bindGoogle(): Boolean {
        if (_authProvider.value == "google") return false
        prefs.edit().putString(KEY_PROVIDER, "google").apply()
        _authProvider.value = "google"
        return true
    }

    /**
     * Links Google on the SERVER (Batch 1e wiring, `POST
     * /api/account/bind-google`). Needs a real Google ID token — the
     * live Google sign-in supplies it at connect time; there is no
     * token to send while disconnected, so this returns false then.
     * On success the local provider flips to "google" too (same as
     * [bindGoogle]). A null/not-ok answer keeps the local state.
     */
    suspend fun bindGoogleOnServer(idToken: String): Boolean {
        val api = backendApi ?: return false
        val response = runCatching { api.bindGoogleIdentity(idToken) }.getOrNull()
        if (response?.ok != true) return false
        bindGoogle()
        return true
    }

    /**
     * Changes the local user id — Owner Panel "Change my ID"
     * (Mr. Wrong, 2026-12-08 — FINAL): the room ID IS the owner ID,
     * so the caller ([RoomViewModel.changeOwnerId]) moves the room id
     * to this same number at once. Persists KEY_USER_ID, so a login
     * restore ([restoreSession]) keeps the new id. Returns false —
     * and changes NOTHING — when the id is invalid
     * ([normalizeOwnerId]); returns true when the id is already the
     * current one (nothing to persist). Local only — the server syncs
     * it when the backend connects.
     */
    fun updateUserId(newId: String): Boolean {
        val normalized = normalizeOwnerId(newId) ?: return false
        if (normalized == _userId.value) return true
        prefs.edit().putString(KEY_USER_ID, normalized).apply()
        _userId.value = normalized
        return true
    }

    /** Signs out: clears the local flag + saved profile, resets all flows. */
    fun signOut() {
        prefs.edit().clear().apply()
        resetFlows()
    }

    /**
     * Refreshes the wallet from the server (Batch 1e wiring, `GET
     * /api/wallet/{userId}`): coins + diamonds become the server
     * values. With no client attached this is still the local no-op
     * it always was — balances stay as they are. A null or not-ok
     * answer keeps the last-known balances.
     */
    suspend fun refreshWallet() {
        val balances = fetchWalletBalances(backendApi, _userId.value) ?: return
        setServerBalances(balances.first, balances.second)
    }

    private fun resetFlows() {
        _isAuthenticated.value = false
        _userId.value = null
        _displayName.value = null
        _authProvider.value = "google"
        _coins.value = 0L
        _transactions.value = emptyList()
        _diamonds.value = FRESH_DIAMONDS
        _vipLevel.value = 0
        _roleTag.value = null
        _avatarKey.value = null
    }
}

/** One wallet ledger entry (local only — coins/diamonds movement). */
data class WalletTx(
    val id: String,
    val timeMillis: Long,
    val label: String,
    val coinsDelta: Long,
    val diamondsDelta: Long,
)

/**
 * Pure coin math (unit-testable): applies [delta] to [balance].
 * Returns the new balance, or null when it would go below 0 —
 * callers change nothing in that case.
 */
fun applyCoinDelta(balance: Long, delta: Long): Long? {
    val next = balance + delta
    return if (next < 0L) null else next
}

/**
 * Owner ID validation + normalization (Mr. Wrong, 2026-12-08
 * ~13:43 IST — FINAL; supersedes the "1–9 digits" brief in the
 * first version of this task):
 *
 * - 1-digit IDs ("5", "7") ARE allowed — NO minimum length and NO
 *   maximum length cap. Digits only.
 * - Empty rejects; letters / symbols reject.
 * - All-zeros ("0", "000") reject: normalizing strips leading zeros
 *   and nothing is left ("koi digits hi nahi bachte").
 * - Leading zeros are stripped on normalize ("05" -> "5"), so the
 *   stored id is never padded — a 1-digit id shows as-is, like the
 *   internal id (no padding, no minimum length).
 *
 * Returns the id to store, or null when the input is not a usable id.
 * Pure + unit-testable (no Android runtime).
 */
fun normalizeOwnerId(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || !trimmed.all { it.isDigit() }) return null
    return trimmed.trimStart('0').ifEmpty { null }
}

/** True when [id] is a usable owner id (see [normalizeOwnerId]). */
fun isValidOwnerId(id: String): Boolean = normalizeOwnerId(id) != null

// ---------------------------------------------------------------------------
// Batch 1e wiring helpers — pure / suspend, JVM-testable (WalletWiringTest).
// Every helper takes the OPTIONAL client: null = disconnected, the
// caller keeps its exact local-only behaviour. A null answer, a
// not-ok answer, or a thrown exception all mean "keep last-known
// state" — the helper returns null and never throws.
// ---------------------------------------------------------------------------

/**
 * Pure mapping: server wallet balances from a `wallet()` answer, or
 * null when the answer is missing, not-ok, or has no usable wallet
 * row (coins/diamonds absent).
 */
fun walletBalancesFromResponse(response: WalletResponse?): Pair<Long, Long>? {
    if (response?.ok != true) return null
    val wallet = response.wallet ?: return null
    val coins = wallet.coins ?: return null
    val diamonds = wallet.diamonds ?: return null
    return coins to diamonds
}

/** Server wallet balances for [userId] (`GET /api/wallet/{userId}`). */
suspend fun fetchWalletBalances(api: BackendApi?, userId: String?): Pair<Long, Long>? {
    if (api == null || userId.isNullOrBlank()) return null
    val response = runCatching { api.wallet(userId) }.getOrNull()
    return walletBalancesFromResponse(response)
}

/**
 * Server profile save (`POST /api/users/profile`), ok-gated: the
 * response only, or null when there is no client, no answer, or the
 * server said not-ok.
 */
suspend fun saveProfileOnServer(
    api: BackendApi?,
    request: SaveProfileRequest,
): SaveProfileResponse? {
    if (api == null) return null
    val response = runCatching { api.saveUserProfile(request) }.getOrNull()
    return response?.takeIf { it.ok }
}
