plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.tanvircyber.phantom"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.tanvircyber.phantom"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    // keep video/gifs uncompressed so the WebView can stream them straight from assets
    androidResources { noCompress += listOf("mp4", "gif") }
}
