plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.wifiwatchdog"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.wifiwatchdog"
        minSdk = 31          // Android 12
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // Shizuku API: lets the app run "svc wifi enable/disable" with shell privileges (no root)
    implementation("dev.rikka.shizuku:api:13.1.5")
    // Provider class referenced by the manifest; it lives in a separate artifact
    implementation("dev.rikka.shizuku:provider:13.1.5")
}
