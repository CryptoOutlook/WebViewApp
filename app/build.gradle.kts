plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// ┌──────────────────────────────────────────────────────────┐
// │  APP BUILD & VERSION SETTINGS                            │
// │  Sets the app version (1.2.1), turns on BuildConfig so   │
// │  the app can read your version and developer name, and   │
// │  stores your name for the About section.                 │
// └──────────────────────────────────────────────────────────┘
android {
    namespace = "com.example.webviewapp"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.webviewapp"
        minSdk = 24
        targetSdk = 35
        versionCode = 4
        versionName = "1.2.1"

        // Replace "Your Name" below with your actual name
        buildConfigField("String", "DEVELOPER_NAME", "\"Vamsi Krishna B\"")
    }

    // Turns on BuildConfig generation so Kotlin files can read
    // BuildConfig.VERSION_NAME and BuildConfig.DEVELOPER_NAME
    buildFeatures {
        buildConfig = true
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
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
}
