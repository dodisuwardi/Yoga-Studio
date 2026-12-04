plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "id.yoga.studio"
    compileSdk = 35

    defaultConfig {
        applicationId = "id.yoga.studio"
        minSdk = 26          // Android 8.0+, pakai java.time tanpa desugaring
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Untuk uji coba: APK release ditandatangani dengan debug key.
            // Ganti dengan keystore sendiri sebelum dibagikan luas.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        checkReleaseBuilds = false
    }
}

// Tidak ada dependency eksternal: hanya Android SDK + Kotlin stdlib.
