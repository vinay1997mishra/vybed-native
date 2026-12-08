plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// NOTE: google-services plugin NOT applied in Phase 0 — VybeD ka
// google-services.json abhi mila nahi (workspace me mila file Tinni Star ka
// hai: package com.tinnistar.app — use copy NAHI kiya). FCM ke liye
// firebase-messaging dependency kaafi hai compile ke liye; google-services
// plugin + json Phase 1 me, jab VybeD ki config milegi.
// NOTE (Phase 1, Part A — google-services.json hunt, 2026-12-07): poora
// workspace dobara search kiya — VybeD (com.vybed.app) ka json KAHIN nahi
// mila: ~/workspace/vybed-work/apps/mobile/android/app/ me nahi, aur
// ~/workspace/**/google-services.json me sirf ek file hai —
// ~/workspace/user/files/google-services.json — jo Tinni Star ki hai
// (project tinni-star-dfd8f, package com.tinnistar.app). BLOCKER: naya
// Firebase project NAHI banana (approval chahiye); plugin tabhi lagega
// jab VybeD ki config milegi.
// DEBUG-SUFFIX CLASH (recorded, suffix change NAHI kiya): debug build me
// applicationIdSuffix ".debug" hai — google-services plugin json me
// "com.vybed.app.debug" wala client dhoondhega; json me sirf
// "com.vybed.app" hua to build FAIL hoga ("No matching client found").
// Tab Firebase console me debug package bhi register karna hoga.

android {
    // Phase 0 DECISION (explicit, chup-chaap nahi): compile/target SDK 35.
    // Flutter app compileSdk/targetSdk 37 bolta hai, lekin platform
    // android-37 kahin available nahi hai — na public stable repository me
    // (repository2-1.xml me max android-36 hai, 2026-12-07 ko verify kiya),
    // na disk par, aur sdkmanager is environment ke egress proxy se remote
    // repo fetch nahi kar pata (doTunneling failure; canary channel bhi
    // try kiya). Isliye v1 milestone SDK 35 par (platform 35 rev 2 +
    // build-tools 35.0.0 — dono pehle se installed hain). 36/37 par
    // uthana ek line ka change hai, jab platform mil jayega.
    namespace = "com.vybed.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.vybed.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        create("release") {
            // Same env-var mechanism as the Flutter app / CI.
            // Keystore repo me NAHI hai; values CI secrets se aati hain.
            val keystorePath = System.getenv("ANDROID_KEYSTORE_PATH")
            if (!keystorePath.isNullOrBlank()) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "2.0.21"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // --- AndroidX + Compose (UI toolkit: Jetpack Compose, PLAN §2) ---
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    // Extended Material icons (Groups, Explore, Mail, People, CameraAlt,
    // CardGiftcard, ChevronRight, Celebration, DeleteSweep, EmojiEvents,
    // Verified, WorkspacePremium) — NOT in icons-core; without this the
    // build fails with "Unresolved reference" (PR #2 CI, run 47827699191).
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // --- Coroutines + serialization ---
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // --- Networking (BackendApi, PLAN §3): Retrofit + OkHttp ---
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-kotlinx-serialization:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // --- SVGA gifts (Phase 8 follow-up): real SVGA playback, Flutter parity ---
    // Verified 2026-12-07 from the official repo (svga/SVGAPlayer-Android,
    // ARCHIVED — no maintenance): README hosts the AAR on JitPack as
    // `com.github.yyued:SVGAPlayer-Android` and the latest release is 2.5.12
    // (GitHub releases page, "fix crash"). Pinned to 2.5.12 — never `latest`.
    // Flutter uses flutter_svga ^0.0.14 (Dart player); native needs the
    // Android player for the same `gifts/svga/*.svga` R2 files.
    implementation("com.github.yyued:SVGAPlayer-Android:2.5.12")

    // --- Images (Coil + SVG for medals/frames) ---
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-svg:2.7.0")
    // --- GIF avatars (Phase 8 follow-up): animated user DPs ---
    // coil-gif 2.7.0 matches coil-compose 2.7.0. The global ImageLoader
    // (VybeDApplication) registers ImageDecoderDecoder on API 28+ and
    // GifDecoder below it, so a .gif DP animates; static images are
    // unaffected. Without this dep every DP stayed an initial tile.
    implementation("io.coil-kt:coil-gif:2.7.0")

    // --- Media (BGM/KTV + video gifts): Media3/ExoPlayer ---
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-session:1.4.1")
    implementation("androidx.media3:media3-common:1.4.1")

    // --- Prefs (v1: FlutterSharedPreferences file hi use hoga; DataStore baad me) ---
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // --- Google Sign-In (web client id server se: GET /api/auth/config) ---
    implementation("com.google.android.gms:play-services-auth:21.2.0")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")

    // --- Play Billing (4 coin packs; verify POST /api/play/verify — pehle consume kabhi nahi) ---
    implementation("com.android.billingclient:billing-ktx:7.1.1")

    // --- Voice (Agora RTC native SDK — token POST /agora/token se milta hai) ---
    implementation("io.agora.rtc:full-sdk:4.4.0")

    // --- Voice (LiveKit — Agora ki jagah, self-hosted server) ---
    // LiveKit Android SDK 2.31.0 — latest stable, Maven Central se
    // verify kiya (2026-12-08). Token POST {backend}/api/livekit/token
    // se milta hai (LiveKitVoiceClient). Agora code ko chhua NAHI gaya
    // — LiveKit side-by-side hai; switch ek flag se hota hai
    // (LiveKitVoiceConfig.useLiveKit). Sirf audio chahiye — camera
    // kabhi enable nahi hoti.
    implementation("io.livekit:livekit-android:2.31.0")

    // --- FCM (VybeDMessagingService — pehle se Kotlin, copy as-is) ---
    // Same version as the Flutter app (24.1.2).
    implementation("com.google.firebase:firebase-messaging:24.1.2")

    // --- Install Referrer (invite code through install) ---
    implementation("com.android.installreferrer:installreferrer:2.2")

    // --- Tests ---
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.09.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// TODO (Phase 5/8 — coordinates verify karke add karna, abhi guess karke
// build fail nahi karna):
// - SVGAPlayer Android (gift SVGA animations, R2 gifts/svga/*.svga)
// - Tencent VAP Android (transparent VIP frame videos, vap/vip<N>-<animal>.mp4)
// - SceneView / Filament (3D glTF previews — store + gift 3D view)
