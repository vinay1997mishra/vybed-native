pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // JitPack — SVGAPlayer-Android ONLY (Phase 8 follow-up, SVGA gifts).
        // Verified 2026-12-07: official repo svga/SVGAPlayer-Android README
        // ("We host aar file on JitPack") + latest release 2.5.12
        // (GitHub releases page). Repo is ARCHIVED (no maintenance) —
        // pinned version, never `latest`.
        maven { url = uri("https://jitpack.io") }
    }
}
rootProject.name = "vybed-native"
include(":app")
