plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.tarn"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "app.tarn"
        minSdk = 26
        targetSdk = 36
        versionCode = 15
        versionName = "0.6.0"
    }

    // Play Protect blocks downloaded APKs that declare a notification listener, so the
    // standard build leaves it out. Install the previews build from a computer with adb.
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
            // Signed with the local debug key so it installs directly. Replace before publishing.
            signingConfig = signingConfigs.getByName("debug")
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
