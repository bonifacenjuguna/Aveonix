plugins {
    alias(libs.plugins.kotlin.jvm)
}

// Pure Kotlin: no Android imports, so these tests run in seconds on any machine.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.commonmark)
    implementation(libs.commonmark.autolink)
    implementation(libs.commonmark.frontmatter)
    implementation(libs.commonmark.strikethrough)
    implementation(libs.commonmark.tables)
    implementation(libs.commonmark.anchor)
    implementation(libs.commonmark.tasks)
    testImplementation(libs.junit)
}
