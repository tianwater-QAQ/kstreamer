pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
    plugins {
        kotlin("jvm") version "1.9.24"
        kotlin("android") version "1.9.24"
        id("com.android.library") version "8.2.2"
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "kstreamer"

// :core is pure Kotlin/JVM — always built and unit-tested (CI, laptops, servers).
include(":core")

// :android needs the Android SDK; only wire it in where the SDK is available
// (e.g. on the maintainer's Mac with a real device). This lets `:core:test`
// run anywhere without an Android toolchain.
val hasAndroidSdk = !System.getenv("ANDROID_HOME").isNullOrBlank() ||
    !System.getenv("ANDROID_SDK_ROOT").isNullOrBlank() ||
    file("local.properties").exists()
if (hasAndroidSdk) {
    include(":android")
}
