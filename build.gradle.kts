// Versions are pinned to exactly what the shipped app-debug.apk was built with
// (read from META-INF/*.version and app-metadata.properties inside the APK).
plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}
