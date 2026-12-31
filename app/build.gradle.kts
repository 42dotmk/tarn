plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.tarn"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "com.codechem.tarnview"
        minSdk = 26
        targetSdk = 36
        versionCode = 28
        versionName = "0.8.10"
    }

    // Published builds are signed with the key these variables point at; see "Release" in the README.
    // Without them the local debug key is used, which can't replace a published build.
    val keystore = providers.environmentVariable("TARNVIEW_KEYSTORE_FILE").orNull
    if (keystore != null) signingConfigs.create("published") {
        storeFile = file(keystore)
        storePassword = providers.environmentVariable("TARNVIEW_KEYSTORE_PASSWORD").get()
        keyAlias = "tarnview"
        keyPassword = storePassword
    }

    // Play Protect blocks downloaded APKs that declare a notification listener, so the
    // standard build leaves it out. The previews build goes to Google Play, or on a phone with adb.
    flavorDimensions += "notifications"
    productFlavors {
        create("standard") {
            dimension = "notifications"
            isDefault = true
            buildConfigField("boolean", "PREVIEWS", "false")
        }
        create("previews") {
            dimension = "notifications"
            buildConfigField("boolean", "PREVIEWS", "true")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("published") ?: signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
        aidl = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Screen tests also save pictures to build/shots.
        unitTests.all { it.systemProperty("roborazzi.test.record", "true") }
    }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.coroutines.android)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.compose.ui.test)
}
