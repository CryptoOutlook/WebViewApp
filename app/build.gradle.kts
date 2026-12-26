plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// ┌──────────────────────────────────────────────────────────┐
// │  APP BUILD & VERSION SETTINGS                            │
// │  Sets the app version (1.2.2), turns on BuildConfig so   │
// │  the app can read your version and developer name.       │
// └──────────────────────────────────────────────────────────┘
android {
    namespace = "com.example.webviewapp"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.webviewapp"
        minSdk = 24
        targetSdk = 35
        versionCode = 5
        versionName = "1.2.2"

        // Replace "Your Name" below with your actual name
        buildConfigField("String", "DEVELOPER_NAME", "\"Your Name\"")
    }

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
