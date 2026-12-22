plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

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
        versionCode = 4
        versionName = "0.4"
        ndk.abiFilters += "arm64-v8a"
        externalNativeBuild.cmake {
            targets += "katago"
            // Always optimized: a debug engine would be unusable, and would measure nothing.
            arguments += listOf("-DCMAKE_BUILD_TYPE=Release", "-DANDROID_STL=c++_static")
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
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)

    testImplementation(libs.junit)
}
