// AGP 9 has built-in Kotlin support, so the kotlin-android plugin is not applied.
// Putting KGP on the classpath pins the Kotlin version AGP uses, which must match
// the Compose compiler plugin version.
buildscript {
    dependencies {
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.room) apply false
}
