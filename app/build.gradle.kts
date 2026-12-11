plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "dev.ghostboard"
    compileSdk = 36
    defaultConfig {
        applicationId = "dev.ghostboard"
        minSdk = 28 // ClipboardManager.clearPrimaryClip()
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }
    buildTypes {
        release { isMinifyEnabled = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt")) }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}

kotlin { jvmToolchain(17) }

dependencies {
    // Zero runtime dependencies on purpose: nothing to phone home.
    testImplementation("junit:junit:4.13.2")
}
