plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.gms.google-services")
}

// google-services (2026-12-08): VybeD ki sahi config mil gayi —
// app/google-services.json, project darkvibex, isme com.vybed.app
// client hai (purani file me sirf com.darkvibex.app tha). Isi liye
// plugin ab lagaya gaya.
// DEBUG SUFFIX HATAYA (2026-12-08): debug build ka applicationIdSuffix
// ".debug" hata diya — google-services plugin json me
// "com.vybed.app.debug" wala client dhoondhta aur build FAIL hota
// ("No matching client found"). Suffix hatane se debug bhi wahi
// package (com.vybed.app) use karta hai jo Google Cloud me "VybeD
// Android" OAuth client par registered hai — debug me Google login
// bhi usi client se chalega. Debug aur release ek saath install
// nahi honge (ek hi package), ye jaan-bujh kar hai.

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
        // LiveKit wiring (2026-12-08): GCP backend ka base URL, build
        // time par config se aata hai (`-PlivekitBackendBaseUrl=...`).
        // Source me koi IP hardcode NAHI hai — khaali ho to voice
        // NotReady rehti hai. CI default (khaali) se build hota hai.
        buildConfigField(
            "String",
            "LIVEKIT_BACKEND_BASE_URL",
            "\"${project.findProperty("livekitBackendBaseUrl") ?: ""}\"",
        )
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
        // Debug ka koi applicationIdSuffix NAHI hai (2026-12-08):
        // google-services plugin + Google login dono ko package
        // com.vybed.app chahiye — ".debug" se build fail hota tha.
    }

    // APK size (2026-12-16): per-ABI split APKs, no universal APK.
    // Native libs (voice) har ABI me alag bade .so lete hain; universal
    // file me sab ABI ek saath the isliye size ~73MB tha. Ab arm64
    // phone ko sirf arm64 wala milega; x86_64 split sirf emulator
    // debug ke liye CI artifact me rehta hai, release me publish nahi.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = false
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
        // LiveKit wiring (2026-12-08): BuildConfig.LIVEKIT_BACKEND_BASE_URL
        // ke liye chahiye (gradle property se aata hai, source me IP nahi).
        buildConfig = true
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
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    // --- Play Billing (4 coin packs; verify POST /api/play/verify — pehle consume kabhi nahi) ---
    implementation("com.android.billingclient:billing-ktx:7.1.1")

    // --- Voice (LiveKit ONLY — Agora 2026-12-08 ko poora hataya gaya) ---
    // LiveKit Android SDK 2.31.0 (Maven Central). Token POST
    // {backend}/api/livekit/token se milta hai (LiveKitVoiceClient).
    // Self-hosted server, LiveKit Cloud paid wala NAHI. Sirf audio —
    // camera kabhi enable nahi hoti.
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
