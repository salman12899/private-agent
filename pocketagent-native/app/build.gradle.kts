plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "dev.pocketagent.nativeapp"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.pocketagent.nativeapp"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.3.0"
        ndk { abiFilters += listOf("arm64-v8a") }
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
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.19.1")
}
