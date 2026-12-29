buildscript {
    dependencies {
        // AGP 9 Kotlin'i yerleşik getirir; bu satır kullanılacak Kotlin sürümünü sabitler.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}
