import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Release signing: a keystore.properties outside the repo (storeFile, storePassword, keyAlias, keyPassword).
// Path from -PghostboardKeys=… or ~/.ghostboard-keys/keystore.properties. Without it, release builds are unsigned.
val keyProps = Properties().apply {
    val f = file((findProperty("ghostboardKeys") as String?) ?: "${System.getProperty("user.home")}/.ghostboard-keys/keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "dev.ghostboard"
    compileSdk = 36
    defaultConfig {
        applicationId = "dev.ghostboard"
        minSdk = 28 // ClipboardManager.clearPrimaryClip()
        targetSdk = 36
        versionCode = 13
        versionName = "0.7.2"
        ndk { abiFilters += "arm64-v8a" } // ponytail: phones only; add x86_64 for Intel emulators
        externalNativeBuild { cmake { arguments += listOf("-DCMAKE_BUILD_TYPE=Release", "-DANDROID_STL=c++_static") } }
    }
    signingConfigs {
        if (keyProps.isNotEmpty()) create("release") {
            storeFile = file(keyProps.getProperty("storeFile"))
            storePassword = keyProps.getProperty("storePassword")
            keyAlias = keyProps.getProperty("keyAlias")
            keyPassword = keyProps.getProperty("keyPassword")
        }
    }
    ndkVersion = "28.2.13676358"
    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt"); version = "3.22.1" } }
    buildTypes {
        release {
            isMinifyEnabled = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}

kotlin { jvmToolchain(17) }

dependencies {
    // Zero runtime dependencies on purpose: nothing to phone home.
    testImplementation("junit:junit:4.13.2")
}
