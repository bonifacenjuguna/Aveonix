import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

// The release key lives outside the project (tools/make_key.ps1), so zips and Git never carry it.
// Without it, debug builds work as before and the release APK is left unsigned.
val signingFile = File(System.getProperty("user.home"), ".avefiles/keystore.properties")
val signing = Properties().apply { if (signingFile.isFile) signingFile.reader().use { load(it) } }

android {
    namespace = "app.avefiles"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "app.avefiles"
        minSdk = 26
        targetSdk = 36
        versionCode = 200
        versionName = "1.78.32-alpha"
        if (file("src/main/cpp/lame").exists()) ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    // MP3 is built only when LAME's source is in src/main/cpp/lame.
    if (file("src/main/cpp/lame").exists()) externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt") } }

    signingConfigs {
        if (signingFile.isFile) create("release") {
            storeFile = signingFile.parentFile.resolve(signing.getProperty("storeFile"))
            storePassword = signing.getProperty("storePassword")
            keyAlias = signing.getProperty("keyAlias")
            keyPassword = signing.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            // Lets a debug build live next to a future release build.
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Both languages are installed, so switching works for Play downloads too.
    bundle {
        language { enableSplit = false }
    }

    lint {
        // The en-GB and en-US folders hold only the words that differ.
        disable += "MissingTranslation"
        abortOnError = true
        checkDependencies = true
        // New library releases should not fail an unrelated build; Dependabot reports them.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }
}

dependencies {
    implementation(project(":core"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.compose.material3)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(libs.coroutines.android)
}
