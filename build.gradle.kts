plugins {
    alias(libs.plugins.android.application) apply false
    // Also pins the Kotlin compiler that Android Gradle plugin 9 uses for :app.
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.compose.compiler) apply false
}

apply(from = "gradle/checks.gradle.kts")
