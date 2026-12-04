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
        applicationId = "com.okult.voice"
        ndk { abiFilters += "x86_64" }
        minSdk = 29
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        targetSdk = 35
        versionCode = 5
        versionName = "3.1"
    }
}

android { kotlinOptions { jvmTarget = "17" } }
dependencies { implementation(files("libs/sherpa-onnx-1.13.8.aar")) }
dependencies { testImplementation("junit:junit:4.13.2") }

dependencies {
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:core:1.6.1")
}
