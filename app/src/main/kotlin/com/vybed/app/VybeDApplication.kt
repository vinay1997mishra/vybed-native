package com.vybed.app

import android.app.Application

/**
 * Native Application class.
 * Flutter wale manifest me `android:name="${applicationName}"` placeholder tha
 * (Flutter tool apni Application class substitute karta tha) — native me
 * yahi real class hai.
 */
class VybeDApplication : Application() {
    override fun onCreate() {
        super.onCreate()
    }
}
