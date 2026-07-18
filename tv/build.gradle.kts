plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ftvvoice.tv"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.ftvvoice.tv"
        minSdk = 22          // Fire OS 5 (older sticks) and up
        targetSdk = 34
        versionCode = 2
        versionName = "0.3"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
}

dependencies {
    implementation("org.nanohttpd:nanohttpd:2.3.1")
}
