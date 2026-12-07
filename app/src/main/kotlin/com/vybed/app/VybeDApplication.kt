package com.vybed.app

import android.app.Application
import android.net.http.HttpResponseCache
import android.os.Build
import coil.Coil
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.decode.SvgDecoder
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
        // GIF DP (Phase 8 follow-up): the global Coil loader must know
        // how to decode animated GIFs, or every DP stays a static tile.
        // API 28+ uses the platform ImageDecoder (hardware-backed, also
        // animates WebP); below 28 the Coil GifDecoder does it. SvgDecoder
        // stays registered for the SVG medal/frame assets (coil-svg dep).
        // Pure selector lives in ui.components.gifDecoderKind (tested).
        runCatching {
            Coil.setImageLoader(
                ImageLoader.Builder(this)
                    .components {
                        if (Build.VERSION.SDK_INT >= 28) {
                            add(ImageDecoderDecoder.Factory())
                        } else {
                            add(GifDecoder.Factory())
                        }
                        add(SvgDecoder.Factory())
                    }
                    .build(),
            )
        }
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
