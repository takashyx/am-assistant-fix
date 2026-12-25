plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Single source of truth for the version. The release tag must be "v" + appVersion.
val appVersion = "1.0.2"
val appVersionCode = appVersion.split(".").map(String::toInt).let { (major, minor, patch) ->
    require(minor < 100 && patch < 100) { "minor and patch must stay below 100: $appVersion" }
    major * 10_000 + minor * 100 + patch
}

android {
    namespace = "io.github.takashyx.amassistantfix"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "io.github.takashyx.amassistantfix"
        minSdk = 33
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersion
    }

    buildTypes {
        release {
            // Left unsigned on purpose: the release workflow signs the APK in a separate job.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    androidResources {
        generateLocaleConfig = true
        // Libraries ship many more languages. Without this, their texts would not match the app's.
        localeFilters += listOf("en", "ja")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Do not embed Google-encrypted dependency metadata; it cannot be inspected by users.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}

// Keep test output in build/ until a maintainer explicitly refreshes the tracked PNGs.
val readmeScreenshots = layout.buildDirectory.dir("readme/debug/$appVersion")
tasks.withType<Test>().configureEach {
    if (name == "testDebugUnitTest") outputs.dir(readmeScreenshots)
}

tasks.register<Exec>("updateReadmeScreenshots") {
    group = "documentation"
    description = "Render both README screenshots and record their version and checksums."
    dependsOn("testDebugUnitTest")
    workingDir(rootProject.projectDir)
    commandLine("bash", "scripts/readme-screenshots.sh", "update", "v$appVersion")
}
