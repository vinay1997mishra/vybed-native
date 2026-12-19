package com.vybed.app.data

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.FrameMetrics
import android.view.Window
import com.vybed.app.BuildConfig
import com.vybed.app.data.api.BackendApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Ghost2 app-problem tool (2026-12-19): slow screen / atakna / slow
 * request / gift rukna / awaaz tootna / voice join fail / mic fail
 * app ke andar se hi apne GCloud backend route
 * (`POST /api/ghost2/problem-report`) par jata hai — Cloudflare
 * direct kabhi nahi. Chat text, awaaz ya pic kabhi nahi jati, sirf
 * type, screen/route, samay aur code. Ek hi problem 60 second me
 * dobara nahi jati, aur report kabhi app ko slow ya crash nahi
 * karti (fire-and-forget, sab runCatching ke andar).
 */
object ProblemReporter {

    private var backend: BackendApi? = null
    private var userIdProvider: (() -> String)? = null
    private var installed = false
    private var resumed = false
    private var lastTickMs = 0L
    private val sentAt = mutableMapOf<String, Long>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // Lazy: unit test me Android Looper nahi hota, object load par
    // Handler banega to test hi gir jayega (CI 2026-12-19).
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    fun configure(backend: BackendApi, userId: () -> String) {
        this.backend = backend
        this.userIdProvider = userId
    }

    /** Slow screen (frame 700ms+) + atakna (main thread 3.5s+ ruka). */
    fun install(window: Window) {
        if (installed) return
        installed = true
        runCatching {
            window.addOnFrameMetricsAvailableListener(
                { _, metrics, _ ->
                    val totalMs =
                        metrics.getMetric(FrameMetrics.TOTAL_DURATION) / 1_000_000L
                    if (resumed && totalMs >= 700L) {
                        report(type = "slow_screen", durationMs = totalMs)
                    }
                },
                mainHandler,
            )
        }
        lastTickMs = System.currentTimeMillis()
        mainHandler.postDelayed(object : Runnable {
            override fun run() {
                val now = System.currentTimeMillis()
                val gap = now - lastTickMs
                lastTickMs = now
                if (resumed && gap >= 3500L) {
                    report(type = "freeze", durationMs = gap)
                }
                mainHandler.postDelayed(this, 1000L)
            }
        }, 1000L)
    }

    /** Background se wapas aane par purana gap freeze nahi ginna. */
    fun setResumed(value: Boolean) {
        resumed = value
        lastTickMs = System.currentTimeMillis()
    }

    /**
     * Ek problem report. True = bhejna shuru hua, false = 60 second
     * dedupe ya login/backend abhi nahi. Kabhi throw nahi karta.
     */
    fun report(
        type: String,
        route: String = "",
        durationMs: Long? = null,
        errorCode: String = "",
        giftId: String = "",
        roomId: String = "",
    ): Boolean {
        return try {
            val api = backend ?: return false
            val userId = userIdProvider?.invoke()?.trim().orEmpty()
            if (userId.isEmpty()) return false
            val key = "$type|$route|$errorCode|$giftId"
            val now = System.currentTimeMillis()
            synchronized(sentAt) {
                val last = sentAt[key]
                if (last != null && now - last < 60_000L) return false
                sentAt[key] = now
            }
            scope.launch {
                runCatching {
                    api.submitProblemReport(
                        userId = userId,
                        type = type,
                        route = route,
                        durationMs = durationMs,
                        errorCode = errorCode,
                        giftId = giftId,
                        roomId = roomId,
                        deviceInfo = "${Build.MODEL}, Android ${Build.VERSION.RELEASE}",
                        appVersion = BuildConfig.VERSION_NAME,
                    )
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Route me lambi id chhupa do: `/api/rooms/<id>/poll` -> `:id`. */
    fun problemRoute(path: String): String =
        path.substringBefore('?').split('/').joinToString("/") { part ->
            if (part.length > 24) ":id" else part
        }

    fun resetForTest() {
        backend = null
        userIdProvider = null
        synchronized(sentAt) { sentAt.clear() }
    }
}
