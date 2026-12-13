plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "ai.moonshine.egyptianstt"
    compileSdk = 35

    defaultConfig {
        applicationId = "ai.moonshine.egyptianstt"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.1.0"
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    // A keystore is not committed. Put app/local-release.jks here to sign a release build,
    // otherwise release is left unsigned and assembleDebug is the installable one.
    val localKey = file("local-release.jks")
    if (localKey.exists()) {
        signingConfigs {
            create("local") {
                storeFile = localKey
                storePassword = System.getenv("TAFRIG_KEYSTORE_PASSWORD") ?: "localdev"
                keyAlias = System.getenv("TAFRIG_KEY_ALIAS") ?: "local"
                keyPassword = System.getenv("TAFRIG_KEY_PASSWORD") ?: "localdev"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (localKey.exists()) {
                signingConfig = signingConfigs.getByName("local")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.moonshine.voice)
    implementation(libs.appcompat)
    implementation(libs.material)
}
