plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.okult.voice"
    compileSdk = 35
    androidResources { noCompress += listOf("onnx", "bin") }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        applicationId = "com.okult.voice.studio"
        ndk { abiFilters += "arm64-v8a" }
        minSdk = 29
        targetSdk = 35
        versionCode = 6
        versionName = "4.0-beta"
    }
}

android { kotlinOptions { jvmTarget = "17" } }
dependencies { implementation(files("libs/sherpa-onnx-1.13.8.aar")) }
dependencies { testImplementation("junit:junit:4.13.2") }
