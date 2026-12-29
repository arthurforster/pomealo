import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.mealie.client"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "app.pomealo"
        minSdk = 26
        targetSdk = 37
        versionCode = 5
        versionName = "1.1.0"
    }

    // Schlüssel und Passwort liegen nur lokal in signing/ und nie im Repo.
    val signing =
        Properties().apply {
            rootProject
                .file("signing/signing.properties")
                .takeIf { it.exists() }
                ?.inputStream()
                ?.use(::load)
        }
    signingConfigs {
        create("release") {
            storeFile = rootProject.file("signing/pomealo-release.jks")
            storePassword = signing.getProperty("password")
            keyAlias = signing.getProperty("alias")
            keyPassword = signing.getProperty("password")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Ohne den Schlüssel (er liegt absichtlich nicht im Repo) wird mit dem Debug-Schlüssel
            // signiert.
            signingConfig =
                signingConfigs.getByName("release").takeIf {
                    it.storeFile?.exists() == true && it.storePassword != null
                } ?: signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    packaging.resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "DebugProbesKt.bin")
    androidResources {
        // Aus den Ordnern values-… entsteht die Sprachauswahl des Systems. Welche Sprache values/
        // enthält, steht in res/resources.properties.
        generateLocaleConfig = true
        // Nur unsere Sprachen, nicht die aller Bibliotheken.
        localeFilters += "en"
        localeFilters +=
            file("src/main/res")
                .list()
                .orEmpty()
                .filter { it.startsWith("values-") }
                .map { it.removePrefix("values-") }
                .filter { it.matches(Regex("""[a-z]{2,3}(-r[A-Z]{2})?|b\+.+""")) }
    }
    testOptions.unitTests {
        isIncludeAndroidResources = true
        all { t ->
            t.maxHeapSize = "2g"
            t.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            // Für die Bildschirm-Tour: ./gradlew :app:testDebugUnitTest --tests '*ScreenTour*'
            // -Ptour.script=… (siehe ScreenTour.kt)
            providers.gradlePropertiesPrefixedBy("tour.").get().forEach { (k, v) ->
                t.systemProperty(k, v)
            }
            providers.gradlePropertiesPrefixedBy("robolectric.").get().forEach { (k, v) ->
                t.systemProperty(k, v)
            }
        }
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose-stability.conf"))
}

kotlin {
    compilerOptions {
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "androidx.compose.animation.ExperimentalSharedTransitionApi",
            "androidx.compose.foundation.ExperimentalFoundationApi",
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "kotlinx.coroutines.ExperimentalCoroutinesApi",
            "kotlinx.coroutines.FlowPreview",
        )
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.compose.material3)
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.lifecycle)
    implementation(libs.androidx.lifecycle.vm)
    implementation(libs.androidx.lifecycle.nav3)
    implementation(libs.nav3.runtime)
    implementation(libs.nav3.ui)
    implementation(libs.androidx.splash)
    implementation(libs.androidx.shapes)
    implementation(libs.androidx.palette)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.coil.compose)
    implementation(libs.coil.okhttp)
    implementation(libs.okhttp)
    implementation(libs.serialization.json)
    implementation(libs.coroutines.android)
    implementation(libs.haze)
    implementation(libs.haze.blur)
    implementation(libs.reorderable)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.test)
}
