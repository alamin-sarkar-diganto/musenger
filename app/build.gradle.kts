import java.io.File

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Same signing key as the owner's other apps (fingerprint-gated on delivery).
val signingDir = File(rootDir, "../lite-agent/signing")
val keystoreFile = File(signingDir, "lite-agent.p12")
val keystorePassword = File(signingDir, "keystore-password.txt")
    .takeIf { it.exists() }?.readText()?.trim().orEmpty()

android {
    namespace = "com.musenger.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.musenger.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0-skeleton"
    }

    signingConfigs {
        create("owner") {
            if (keystoreFile.exists()) {
                storeFile = keystoreFile
                storePassword = keystorePassword
                keyAlias = "lite-agent"
                keyPassword = keystorePassword
                storeType = "PKCS12"
            }
        }
    }

    buildTypes {
        debug {
            if (keystoreFile.exists()) signingConfig = signingConfigs.getByName("owner")
        }
        release {
            isMinifyEnabled = false
            if (keystoreFile.exists()) signingConfig = signingConfigs.getByName("owner")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
}
