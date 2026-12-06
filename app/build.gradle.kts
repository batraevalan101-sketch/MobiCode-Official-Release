plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.mobicode.agent"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.mobicode.agent"   // unchanged -> installs over the old build when signed with the same key
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "0.2"

        // Feature flags (docs/compatibility.md). Both default to ON as *available* modules;
        // the user can still switch them off at runtime in Settings -> "Модули".
        // Setting both to false makes the app behave exactly like 0.1.
        buildConfigField("boolean", "FEATURE_CHATS", "true")
        buildConfigField("boolean", "FEATURE_MEMORY", "true")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    // Same set (and versions) as the original APK: no new UI kits.
    val composeBom = platform("androidx.compose:compose-bom:2024.09.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")            // android.jar only has stubs for org.json
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
}
