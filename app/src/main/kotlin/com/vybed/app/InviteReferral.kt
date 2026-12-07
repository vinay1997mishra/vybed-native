package com.vybed.app

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Invite-code logic — de-Fluttered port of the invite-referral part of the
 * old Flutter `MainActivity` (`flutter-original/MainActivity.kt`, byte-identical
 * backup, md5 b37a49d1644d3222e26f9bebcb066c4b — DO NOT modify that file).
 *
 * Pure Android, no Flutter: the old `vybed/invite_referral` MethodChannel is
 * gone. The resolved code is exposed to the app through flows instead:
 * - [inviteCode]: latest resolved code (null until resolution finishes).
 * - [lateInviteCode]: codes arriving while the app is already running
 *   (a new deep-link intent) — the old `invokeMethod("inviteCode", …)` push.
 *
 * A valid code is exactly 7 digits, first digit 1–9 (`^[1-9]\d{6}$`).
 * Sources, in order:
 * 1. Launch / deep-link intent URI — `vybed://invite/<code>`,
 *    `https://…/invite/<code>`, or a `?invite_code=` query param.
 * 2. Saved code in SharedPreferences `vybed_referral` (`pending_invite_code`).
 * 3. Google Play Install Referrer — queried at most once
 *    (`install_referrer_queried` flag; SERVICE_UNAVAILABLE leaves the flag
 *    unset so it retries on the next launch).
 *
 * Codes are persisted with `apply()`, exactly like the original.
 */
class InviteReferral(context: Context) {

    private val appContext: Context = context.applicationContext

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _inviteCode = MutableStateFlow<String?>(null)

    /** Latest resolved invite code, or null if none / not resolved yet. */
    val inviteCode: StateFlow<String?> = _inviteCode.asStateFlow()

    private val _lateInviteCode = MutableSharedFlow<String>(extraBufferCapacity = 1)

    /** Invite codes that arrive while the app is already running. */
    val lateInviteCode: SharedFlow<String> = _lateInviteCode.asSharedFlow()

    /**
     * Resolves the initial invite code, following the source order above.
     * The callback runs synchronously for sources 1 and 2 (and when the
     * referrer was already queried); it runs asynchronously when the Play
     * Install Referrer has to be queried. The resolved code (or null) is
     * also published on [inviteCode].
     */
    fun resolveInitialInviteCode(onResolved: (String?) -> Unit) {
        // 1. Direct code from the launch / deep-link intent.
        // MainActivity passes its launch intent here via [launchIntent].
        val directCode = inviteCodeFromUri(launchIntent?.data)
        if (directCode != null) {
            saveInviteCode(directCode)
            _inviteCode.value = directCode
            onResolved(directCode)
            return
        }

        // 2. Previously saved code.
        val savedCode = validInviteCode(prefs.getString(CODE_KEY, null))
        if (savedCode != null) {
            _inviteCode.value = savedCode
            onResolved(savedCode)
            return
        }

        // 3. Install Referrer — at most once.
        if (prefs.getBoolean(QUERIED_KEY, false)) {
            _inviteCode.value = null
            onResolved(null)
            return
        }

        val client = InstallReferrerClient.newBuilder(appContext).build()
        client.startConnection(object : InstallReferrerStateListener {
            override fun onInstallReferrerSetupFinished(responseCode: Int) {
                when (responseCode) {
                    InstallReferrerClient.InstallReferrerResponse.OK -> {
                        val code = try {
                            inviteCodeFromInstallReferrer(
                                client.installReferrer.installReferrer
                            )
                        } catch (_: Exception) {
                            null
                        }
                        prefs.edit().putBoolean(QUERIED_KEY, true).apply()
                        if (code != null) saveInviteCode(code)
                        client.endConnection()
                        _inviteCode.value = code
                        onResolved(code)
                    }
                    InstallReferrerClient.InstallReferrerResponse.FEATURE_NOT_SUPPORTED -> {
                        prefs.edit().putBoolean(QUERIED_KEY, true).apply()
                        client.endConnection()
                        _inviteCode.value = null
                        onResolved(null)
                    }
                    else -> {
                        client.endConnection()
                        // SERVICE_UNAVAILABLE can be temporary; allow a
                        // retry next launch (flag stays unset).
                        _inviteCode.value = null
                        onResolved(null)
                    }
                }
            }

            override fun onInstallReferrerServiceDisconnected() = Unit
        })
    }

    /**
     * Handles a new intent while the activity is alive (called from
     * `MainActivity.onNewIntent`). Returns the invite code if the intent
     * carried one, and emits it on [lateInviteCode] (and updates
     * [inviteCode]); returns null otherwise.
     */
    fun handleNewIntent(intent: Intent): String? {
        val code = inviteCodeFromUri(intent.data) ?: return null
        saveInviteCode(code)
        _inviteCode.value = code
        _lateInviteCode.tryEmit(code)
        return code
    }

    /** The launch intent, set by MainActivity so source 1 can be read. */
    internal var launchIntent: Intent? = null

    private fun validInviteCode(value: String?): String? {
        val code = value?.trim().orEmpty()
        return if (Regex("^[1-9]\\d{6}$").matches(code)) code else null
    }

    private fun inviteCodeFromUri(uri: Uri?): String? {
        if (uri == null) return null
        if (uri.scheme == "vybed" && uri.host == "invite") {
            return validInviteCode(uri.pathSegments.firstOrNull())
        }
        val segments = uri.pathSegments
        if ((uri.scheme == "http" || uri.scheme == "https") &&
            segments.size >= 2 && segments[0] == "invite"
        ) {
            return validInviteCode(segments[1])
        }
        return validInviteCode(uri.getQueryParameter("invite_code"))
    }

    private fun saveInviteCode(code: String) {
        prefs.edit().putString(CODE_KEY, code).apply()
    }

    private fun inviteCodeFromInstallReferrer(rawReferrer: String?): String? {
        val raw = rawReferrer?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return try {
            val uri = Uri.parse("https://vybed.invalid/?$raw")
            validInviteCode(uri.getQueryParameter("invite_code"))
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val PREFS_NAME = "vybed_referral"
        const val CODE_KEY = "pending_invite_code"
        const val QUERIED_KEY = "install_referrer_queried"
    }
}
