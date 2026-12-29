buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        // AGP 9 brings its own Kotlin; this lifts it to the version of the Compose compiler. Keep
        // in
        // step with `kotlin` in gradle/libs.versions.toml.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0")
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
