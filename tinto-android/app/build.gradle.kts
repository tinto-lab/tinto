import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

val keystoreProps = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "com.tinto.android"
    compileSdk = 35

    defaultConfig {
        // Play Store package identity. Note this differs from `namespace` above
        // (the code/R-class package): `com.tinto.android` was already taken on
        // Play, so the published app uses `com.tinto.tintolab.android`. The
        // FileProvider authority derives from this via ${applicationId}.
        applicationId = "com.tinto.tintolab.android"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.0.1"

        // Google Sign-In *web* client ID (OAuth 2.0 "Web application" client from the
        // same Google Cloud project as the backend's accepted audience). Empty string
        // disables the Google button, mirroring the iOS "not configured" state.
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"173585933540-t53bosiuqdqc9kt8v4okui9muhha2mde.apps.googleusercontent.com\"")
    }

    flavorDimensions += "env"
    productFlavors {
        create("emulator") {
            dimension = "env"
            // Android emulator reaches the host machine's localhost via 10.0.2.2.
            buildConfigField("String", "BASE_URL", "\"http://10.0.2.2:8080\"")
        }
        create("device") {
            dimension = "env"
            // Physical device on the same WiFi — set LOCAL_DEVICE_IP in local.properties.
            val ip = localProps.getProperty("LOCAL_DEVICE_IP", "192.168.1.210")
            buildConfigField("String", "BASE_URL", "\"http://$ip:8080\"")
        }
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file(keystoreProps.getProperty("storeFile", ""))
            storePassword = keystoreProps.getProperty("storePassword", "")
            keyAlias = keystoreProps.getProperty("keyAlias", "")
            keyPassword = keystoreProps.getProperty("keyPassword", "")
        }
    }

    buildTypes {
        debug {}
        release {
            signingConfig = signingConfigs.getByName("release")
            buildConfigField(
                "String", "BASE_URL",
                "\"https://tinto-backend-173585933540.europe-west1.run.app\""
            )
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_25
        targetCompatibility = JavaVersion.VERSION_25
    }
    kotlin {
        jvmToolchain(25)
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// The `env` flavor dimension exists only to point *debug* builds at a local
// backend (emulator → 10.0.2.2, device → LAN IP). The `release` build type
// overrides BASE_URL to the prod Cloud Run URL regardless of flavor, so the two
// release variants would be byte-for-byte identical. Disable every release
// variant except `device` so `./gradlew bundleRelease` yields a single,
// unambiguous AAB to upload to Play.
androidComponents {
    beforeVariants { variant ->
        if (variant.buildType == "release" &&
            variant.productFlavors.any { (dimension, flavor) -> dimension == "env" && flavor != "device" }
        ) {
            variant.enable = false
        }
    }
}

dependencies {
    constraints {
        // ML Kit barcode-scanning pins firebase-components:16.1.0 (2020), whose
        // consumer ProGuard rules predate R8 full mode and let R8 strip the
        // reflectively-invoked registrar constructors, crashing
        // BarcodeScanning.getClient() in release builds. 18.0.1 is the first
        // version shipping the fixed rule (-keep ... { void <init>(); }).
        implementation("com.google.firebase:firebase-components:18.0.1")
    }

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.zxing.core)
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    implementation(libs.mlkit.barcode.scanning)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.play.services.location)
    implementation(libs.androidx.browser)
    testImplementation(libs.junit)
    debugImplementation(libs.androidx.ui.tooling)
}
