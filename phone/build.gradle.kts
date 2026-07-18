plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ftvvoice.phone"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.ftvvoice.phone"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.1"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }

    packaging {
        resources.excludes += setOf("META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*")
    }
}

dependencies {
    implementation("com.squareup.okhttp3:okhttp:4.12.0")          // Whisper STT + TV bridge calls
    implementation("com.anthropic:anthropic-java:2.34.0")          // Claude intent parsing
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.0.4")
}
