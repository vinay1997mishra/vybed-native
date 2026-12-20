package com.vybed.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.vybed.app.data.ProblemReporter
import com.vybed.app.data.api.ApiClient
import com.vybed.app.data.cache.DisplayCache
import com.vybed.app.data.session.SessionStore
import com.vybed.app.data.state.AppState
import com.vybed.app.data.voice.LiveKitVoiceConfig
import com.vybed.app.data.voice.VoiceController
import com.vybed.app.ui.VybeDApp
import com.vybed.app.ui.message.MessagePushSync

/**
 * De-Fluttered MainActivity (Phase 1, Part A).
 *
 * Was `FlutterActivity` + 5 MethodChannels; now a plain `ComponentActivity`
 * + Compose entry. The old file is backed up byte-identical at
 * `flutter-original/MainActivity.kt` (md5 b37a49d1644d3222e26f9bebcb066c4b).
 *
 * The 5 old channels are now direct Kotlin APIs on this Activity:
 * - `vybed/room_service`   -> [startRoomService] / [stopRoomService]
 * - `vybed/permissions`    -> [hasVoiceRoomPermissions] /
 *                             [requestVoiceRoomPermissions]
 * - `vybed/privacy`        -> [setSecure]
 * - `vybed/push`           -> [getPushToken] / [hasNotificationPermission] /
 *                             [requestNotificationPermission]
 * - `vybed/invite_referral` -> [InviteReferral] (its own file); the resolved
 *                             code is exposed via [inviteCode] /
 *                             [lateInviteCode] flows.
 *
 * Contract (APP-ONLY, 2026-12-07 — Mr. Wrong: "Sirf app banega abhi
 * bas, na backend na server"): `AppState(context)` is LOCAL-ONLY
 * (SharedPreferences "vybed_local", no network, no token). No
 * backend construction anywhere in this file.
 * The AppState is built once in [onCreate] and passed to [VybeDApp].
 * The old backend code is parked in `parked-backend/` (gitignored,
 * local only) — restored only when Mr. Wrong says so.
 *
 * Manifest deep link (`vybed://invite/<code>`) is unchanged — no manifest
 * edit was needed (Flutter meta-data was already stripped in Phase 0).
 */
class MainActivity : ComponentActivity() {

    private val voicePermissionRequest = 744
    private val notificationPermissionRequest = 745

    /** Guard: only one voice-permission request may be active at a time. */
    private var pendingVoicePermissionResult: ((Result<Boolean>) -> Unit)? = null

    /** Guard: only one notification-permission request may be active. */
    private var pendingNotificationPermissionResult: ((Result<Boolean>) -> Unit)? = null

    /** Invite-code logic (deep link + saved code + Install Referrer). */
    private lateinit var inviteReferral: InviteReferral

    /** LiveKit voice — ek hi controller poori app ke liye (onCreate me banta hai). */
    private var voiceController: VoiceController? = null

    /** Latest resolved invite code, or null if none / not resolved yet. */
    val inviteCode get() = inviteReferral.inviteCode

    /** Invite codes arriving while the app is already running. */
    val lateInviteCode get() = inviteReferral.lateInviteCode

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Firebase init (2026-12-08 emulator crash): app khulte hi
        // "Default FirebaseApp is not initialized" par crash ho rahi
        // thi (getPushToken -> FirebaseMessaging.getInstance). Auto-init
        // (google-services.json + plugin) ab sahi hai, lekin init yahan
        // explicit bhi kar do — taaki auto-init kabhi na chale to bhi
        // app crash na ho. Pehle se initialized ho to ye no-op hai.
        // Fail ho to bhi app start honi chahiye (push bas null dega,
        // getPushToken ka guard dekho) — isliye try/catch.
        try {
            FirebaseApp.initializeApp(this)
        } catch (e: IllegalStateException) {
            // Firebase unavailable in this build; push stays off.
        }

        VybeDMessagingService.ensureChannel(this)

        // Invite codes: hand the launch intent over so source 1 (deep link)
        // can be read, then resolve (saved code / Install Referrer).
        inviteReferral = InviteReferral(this).also {
            it.launchIntent = intent
            it.resolveInitialInviteCode { /* published on inviteCode flow */ }
        }

        // Connect (2026-12-12): session store pehle, phir is app ke
        // apne backend ka client (origin obfuscated fragments se,
        // readable URL kahin nahi; har request par X-App-Id native
        // interceptor lagata hai). Token/device key har request par
        // provider se padhe jate hain.
        val sessionStore = SessionStore(this)
        val backendApi = ApiClient.create(
            tokenProvider = { sessionStore.sessionToken.value },
            deviceKeyProvider = { sessionStore.deviceKey },
        )
        val appState = AppState(this, backendApi)
        val displayCache = DisplayCache(this)

        // Ghost2 app-problem tool (2026-12-19): slow/atakna/gift/
        // awaaz ki problem sirf apne GCloud backend par jati hai.
        ProblemReporter.configure(backendApi) { appState.userId.value.orEmpty() }
        ProblemReporter.install(window)

        // LiveKit wiring (2026-12-08): ek hi VoiceController poori
        // app ke liye. Backend URL sirf BuildConfig se aata hai
        // (gradle property `livekitBackendBaseUrl`); khaali ho to
        // voice NotReady rehti hai — source me koi IP hardcode nahi.
        LiveKitVoiceConfig.backendBaseUrl =
            BuildConfig.LIVEKIT_BACKEND_BASE_URL.takeIf { it.isNotBlank() }
        val controller = VoiceController(this, sessionStore)
        voiceController = controller

        // Batch 1c push hand-off ONLY: hand the FCM token to the
        // push-sync orchestrator ([MessagePushSync.noteToken]). No
        // BackendApi is built here and nothing is sent — the Message
        // tab runs MessagePushSync.sync() once the connect step
        // supplies an api + user id, and the sync dedups (register
        // once, never twice).
        getPushToken { token -> MessagePushSync.noteToken(token) }

        setContent {
            VybeDApp(appState, sessionStore, controller, backendApi, displayCache)
        }
    }

    override fun onResume() {
        super.onResume()
        ProblemReporter.setResumed(true)
    }

    override fun onPause() {
        ProblemReporter.setResumed(false)
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Later invite codes flow to the app via InviteReferral.lateInviteCode.
        inviteReferral.handleNewIntent(intent)
    }

    // ------------------------------------------------------------------
    // Room foreground service (was: vybed/room_service start/stop)
    // ------------------------------------------------------------------

    fun startRoomService() {
        val intent = Intent(this, VybeDRoomForegroundService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    fun stopRoomService() {
        stopService(Intent(this, VybeDRoomForegroundService::class.java))
    }

    // ------------------------------------------------------------------
    // Voice-room permissions (was: vybed/permissions)
    //
    // Voice permissions only (Android 12+ Bluetooth lives here).
    // POST_NOTIFICATIONS is NOT bundled: it has its own flow below
    // (push), so the voice check must not re-prompt for it.
    // ------------------------------------------------------------------

    private fun voiceRoomPermissions(): Array<String> {
        val permissions = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        return permissions.toTypedArray()
    }

    // BLUETOOTH_CONNECT, checked on its own (Android audit 2026-11-22):
    // on Android 12+ LiveKit routes Bluetooth headsets only with this
    // permission, and the old hasVoiceRoomPermissions() never looked
    // at it — a user who granted the mic long ago was never
    // re-prompted for Bluetooth, so headset audio silently failed.
    private fun hasBluetoothConnectPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun hasVoiceRoomPermissions(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        return checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED &&
            hasBluetoothConnectPermission()
    }

    /**
     * Requests the still-missing voice-room permissions.
     * Result is `true` when all are granted after the request.
     * Fails with `IllegalStateException("permission_busy: …")` if a
     * request is already active (old channel error code `permission_busy`).
     */
    fun requestVoiceRoomPermissions(onResult: (Result<Boolean>) -> Unit) {
        if (hasVoiceRoomPermissions()) {
            onResult(Result.success(true))
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            onResult(Result.success(true))
            return
        }
        if (pendingVoicePermissionResult != null) {
            onResult(
                Result.failure(
                    IllegalStateException(
                        "permission_busy: Permission request is already active."
                    )
                )
            )
            return
        }
        pendingVoicePermissionResult = onResult
        // Request only the permissions still missing. The old code
        // requested the whole bundle every time, but early-returned
        // on the mic alone — so a user who granted the mic earlier
        // was never prompted for BLUETOOTH_CONNECT on Android 12+.
        val missing = voiceRoomPermissions().filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            pendingVoicePermissionResult = null
            onResult(Result.success(hasVoiceRoomPermissions()))
            return
        }
        requestPermissions(missing.toTypedArray(), voicePermissionRequest)
    }

    // ------------------------------------------------------------------
    // Privacy — screen protection (was: vybed/privacy setSecure)
    // ------------------------------------------------------------------

    fun setSecure(enabled: Boolean) {
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    // ------------------------------------------------------------------
    // Push — FCM token + notification permission (was: vybed/push)
    // ------------------------------------------------------------------

    /** FCM token, or null if fetching it failed. */
    fun getPushToken(onToken: (String?) -> Unit) {
        val messaging = try {
            FirebaseMessaging.getInstance()
        } catch (e: IllegalStateException) {
            // Firebase is not initialized in this build (no
            // google-services.json): push is unavailable, but the
            // app must still start. Report a null token.
            onToken(null)
            return
        }
        messaging.token
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    onToken(task.result)
                } else {
                    onToken(null)
                }
            }
    }

    fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    /**
     * Requests POST_NOTIFICATIONS (API 33+).
     * Result is `true` when granted after the request.
     * Fails with `IllegalStateException("permission_busy: …")` if a
     * request is already active (old channel error code `permission_busy`).
     */
    fun requestNotificationPermission(onResult: (Result<Boolean>) -> Unit) {
        if (hasNotificationPermission()) {
            onResult(Result.success(true))
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            onResult(Result.success(true))
            return
        }
        if (pendingNotificationPermissionResult != null) {
            onResult(
                Result.failure(
                    IllegalStateException(
                        "permission_busy: Notification permission request is already active."
                    )
                )
            )
            return
        }
        pendingNotificationPermissionResult = onResult
        requestPermissions(
            arrayOf(Manifest.permission.POST_NOTIFICATIONS),
            notificationPermissionRequest
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == notificationPermissionRequest) {
            pendingNotificationPermissionResult?.invoke(
                Result.success(hasNotificationPermission())
            )
            pendingNotificationPermissionResult = null
            return
        }
        if (requestCode != voicePermissionRequest) return
        pendingVoicePermissionResult?.invoke(
            Result.success(hasVoiceRoomPermissions())
        )
        pendingVoicePermissionResult = null
    }

    override fun onDestroy() {
        pendingVoicePermissionResult = null
        pendingNotificationPermissionResult = null
        voiceController?.release()
        super.onDestroy()
    }
}
