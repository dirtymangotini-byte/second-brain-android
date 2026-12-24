plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

// The GitHub Actions run number is embedded so the in-app updater can tell a newer
// build of the same version apart. Local builds get 0.
val buildNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0

android {
    namespace = "com.dirtymangotini.secondbrain"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.dirtymangotini.secondbrain"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "0.4.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // With the orchestrator, each test starts with clean app data and its own process.
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
        buildConfigField("int", "BUILD_NUMBER", buildNumber.toString())
    }

    // A fixed debug key, committed in the repo, so every APK has the same signature
    // and the in-app updater can install over the previous build. This is a debug key
    // for sideloaded builds, not a Play Store upload key.
    signingConfigs {
        getByName("debug") {
            storeFile = file("second-brain-debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets {
        // Room schema JSON is on the debug test classpath for the real migration test.
        getByName("debug").assets.srcDir("$projectDir/schemas")
        // The repo-root CHANGELOG.md is copied into generated assets before the APK is built,
        // so CHANGELOG.md and Settings → What's new read from one bundled source.
        getByName("main").assets.srcDir(layout.buildDirectory.dir("generated/changelogAssets"))
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
        // Each instrumented test gets its own process and clean app data, so the P1, P2 and
        // P3 journeys do not leak notes or provider settings into each other.
        execution = "ANDROIDX_TEST_ORCHESTRATOR"
    }
}

ksp {
    // Exports the Room schema next to the app, so migration tests create a real old database.
    arg("room.schemaLocation", "$projectDir/schemas")
}

val copyChangelog by tasks.registering(Copy::class) {
    description = "Copies the repo-root CHANGELOG.md into app assets as changelog.md."
    from(rootProject.file("CHANGELOG.md"))
    into(layout.buildDirectory.dir("generated/changelogAssets"))
    rename { "changelog.md" }
}

// Make asset merges (and preBuild) wait for the single-source changelog copy.
tasks.named("preBuild") { dependsOn(copyChangelog) }
tasks.whenTaskAdded {
    if (name.startsWith("merge") && name.endsWith("Assets")) dependsOn(copyChangelog)
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    testImplementation("org.json:json:20240303")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.room:room-testing:2.6.1")
    testImplementation("org.robolectric:robolectric:4.14.1")

    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:core-ktx:1.6.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestUtil("androidx.test:orchestrator:1.5.1")
}
