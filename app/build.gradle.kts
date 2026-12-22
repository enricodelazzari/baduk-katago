plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// The release workflow sets these; see README.md.
val releaseVersion: String? = providers.environmentVariable("RELEASE_VERSION").orNull?.ifEmpty { null }
val releaseCode: String? = providers.environmentVariable("RELEASE_CODE").orNull?.ifEmpty { null }
val keystore: String? = providers.environmentVariable("ANDROID_KEYSTORE").orNull
val keystorePassword: String? = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").orNull

android {
    namespace = "baduk.katago"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    ndkVersion = "29.0.14206865"

    defaultConfig {
        applicationId = "io.github.enricodelazzari.baduk.katago"
        minSdk = 26
        targetSdk = 36
        versionCode = releaseCode?.toInt() ?: 10
        versionName = releaseVersion ?: "0.10"
        ndk.abiFilters += "arm64-v8a"
        externalNativeBuild.cmake {
            targets += "katago"
            // Always optimized: a debug engine would be unusable, and would measure nothing.
            arguments += listOf("-DCMAKE_BUILD_TYPE=Release", "-DANDROID_STL=c++_static")
        }
    }

    signingConfigs {
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = keystorePassword
                keyAlias = "baduk"
                keyPassword = keystorePassword
            }
        }
    }

    buildTypes {
        release {
            // Without the real key the app can still be tried, but not updated.
            signingConfig = signingConfigs.getByName(if (keystore != null) "release" else "debug")
        }
    }

    externalNativeBuild.cmake {
        path = file("../engine/CMakeLists.txt")
        version = "3.22.1"
    }

    // Android only runs programs that were installed as native libraries, as separate files.
    packaging.jniLibs.useLegacyPackaging = true

    // Lets the user choose the language in the settings of the phone, from Android 13.
    androidResources.generateLocaleConfig = true

    buildFeatures {
        aidl = true
        compose = true
    }

    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)

    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
