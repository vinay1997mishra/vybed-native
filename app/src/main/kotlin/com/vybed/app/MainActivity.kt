package com.vybed.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * Phase 0 stub — sirf project build karne ke liye.
 *
 * Asli MainActivity Flutter wali thi (FlutterActivity + 5 MethodChannels);
 * uski byte-identical copy `flutter-original/MainActivity.kt` me rakhi hai
 * (md5 b37a49d1644d3222e26f9bebcb066c4b).
 * Phase 1 me use de-Flutter karke yahan wapas likha jayega:
 * ComponentActivity + invite-code logic (deep link + Install Referrer)
 * + permissions/push/privacy/room-service direct Kotlin APIs.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        VybeDMessagingService.ensureChannel(this)
        setContent {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1E0B33)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "VybeD", color = Color(0xFFD4AF37))
            }
        }
    }
}
