plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// CI passes the Release tag vX.Y.Z as -PreleaseVersion=X.Y.Z; the Client only
// offers an update when versionCode grows, so it is derived from the tag.
val releaseVersion = providers.gradleProperty("releaseVersion").orNull
val releaseVersionCode = releaseVersion?.let {
    val parts = it.split(".").map(String::toInt)
    require(parts.size == 3 && parts[1] < 100 && parts[2] < 100) {
        "releaseVersion must be X.Y.Z with Y and Z below 100, got $it"
    }
    parts[0] * 10000 + parts[1] * 100 + parts[2]
}
val appKeystorePath = System.getenv("APP_KEYSTORE_PATH")

android {
    namespace = "dev.apoena.analogy"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.apoena.analogy"
        minSdk = 35
        targetSdk = 36
        versionCode = releaseVersionCode ?: 1
        versionName = releaseVersion ?: "0.0.0-dev"

        // Clock tracing names every app you open, so it is never on by default. Build a tracing
        // APK only for a reproduction session: ./gradlew installDebug -PtraceClock=true
        buildConfigField(
            "boolean",
            "TRACE_CLOCK",
            (providers.gradleProperty("traceClock").orNull == "true").toString(),
        )
    }

    signingConfigs {
        if (appKeystorePath != null) {
            create("release") {
                storeFile = file(appKeystorePath)
                storePassword = System.getenv("APP_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("APP_KEY_ALIAS")
                keyPassword = System.getenv("APP_KEY_PASSWORD")
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        // Native code only for arm64 in the release (every phone of the last years); debug adds
        // x86_64 so the same build runs on the emulator.
        debug {
            ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            ndk { abiFilters += listOf("arm64-v8a") }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
