package com.vybed.app

import android.app.Application
import android.net.http.HttpResponseCache
import com.opensource.svgaplayer.SVGAParser
import java.io.File

/**
 * Native Application class.
 * Flutter wale manifest me `android:name="${applicationName}"` placeholder tha
 * (Flutter tool apni Application class substitute karta tha) — native me
 * yahi real class hai.
 */
class VybeDApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // SVGA (Phase 8 follow-up): the official README requires
        // `SVGAParser.shareParser()` to be init'ed with a context before
        // any parse, and recommends an HttpResponseCache because the
        // parser itself manages no cache (it uses URLConnection).
        runCatching { SVGAParser.shareParser().init(this) }
        runCatching {
            val cacheDir = File(cacheDir, "http")
            HttpResponseCache.install(cacheDir, 128L * 1024L * 1024L)
        }
    }
}
