plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// ┌──────────────────────────────────────────────────────────┐
// │  APP BUILD & VERSION SETTINGS                            │
// │  Sets the app version (1.2.3), turns on BuildConfig, and │
// │  stores Developer Name & GitHub URL for the About card.  │
// └──────────────────────────────────────────────────────────┘
android {
    namespace = "com.example.webviewapp"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.webviewapp"
        minSdk = 24
        targetSdk = 35
        versionCode = 6
        versionName = "1.2.3"

        buildConfigField("String", "DEVELOPER_NAME", "\"Vamsi Krishna B\"")
        buildConfigField("String", "GITHUB_URL", "\"https://github.com/CryptoOutlook\"")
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
