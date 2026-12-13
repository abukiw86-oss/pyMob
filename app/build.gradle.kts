import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.chaquo.python")
}

// ---------------------------------------------------------------------------
// Build Python
//
// Chaquopy needs a host CPython 3.11 to prepare the bundled interpreter.
// Set -Ppymob.buildPython=/path/to/python3.11 or PYMOB_BUILD_PYTHON to
// override. The list below keeps the build portable across common setups.
// ---------------------------------------------------------------------------
val hostPython = sequenceOf(
    providers.gradleProperty("pymob.buildPython").orNull,
    providers.environmentVariable("PYMOB_BUILD_PYTHON").orNull,
    "/home/abuki/.local/share/uv/python/cpython-3.11-linux-x86_64-gnu/bin/python3.11",
    "/usr/bin/python3.11",
    "/usr/local/bin/python3.11",
).filterNotNull()
    .firstOrNull { it == "python3.11" || File(it).canExecute() }
    ?: "python3.11"

// ---------------------------------------------------------------------------
// Release signing
//
// keystore.properties is intentionally git-ignored. Keep a backup of it and
// of the keystore: both are required to publish updates to the same app.
// ---------------------------------------------------------------------------
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.isFile) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}
val hasReleaseSigning = keystorePropertiesFile.isFile &&
    !keystoreProperties.getProperty("storeFile").isNullOrBlank()

android {
    namespace = "com.abuki.pyMob"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.abuki.pyMob"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
        resourceConfigurations += listOf("en")
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Share the release key locally so a release APK can be installed
            // over a debug build without wiping the student's projects.
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a", "x86_64")
            // Keep a universal APK for sharing; per-ABI APKs and the AAB are
            // much smaller for actual distribution.
            isUniversalApk = true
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
    }

    lint {
        // Release builds are validated by tests and by the debug lint run;
        // skipping lintVital keeps assembleRelease from downloading the
        // multi-hundred-megabyte lint toolchain on every CI machine.
        checkReleaseBuilds = false
    }

    dependenciesInfo {
        // The dependency metadata is only used by Play Console tooling and is
        // not needed by the APK itself.
        includeInApk = false
        includeInBundle = false
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/*.kotlin_module",
                "META-INF/*.version",
                "DebugProbesKt.bin",
                "kotlin-tooling-metadata.json",
            )
        }
    }

    sourceSets.getByName("main") {
        assets.srcDir(layout.buildDirectory.dir("generated/pymob-assets"))
    }
}

// Bundle the shared world library without keeping a second copy in the repo.
val copyBundledWorlds = tasks.register<Sync>("copyBundledWorlds") {
    from(rootProject.layout.projectDirectory.dir("common_worlds")) {
        include("*.wld")
    }
    into(layout.buildDirectory.dir("generated/pymob-assets/worlds"))
}

tasks.matching { it.name.startsWith("merge") && it.name.endsWith("Assets") }.configureEach {
    dependsOn(copyBundledWorlds)
}

// Lint reads the generated asset directory as well. Without this dependency
// Gradle's task validation rejects the release build because
// generateReleaseLintVitalReportModel could run before the worlds are copied.
tasks.configureEach {
    if (name.contains("Lint")) {
        dependsOn(copyBundledWorlds)
    }
}

chaquopy {
    sourceSets.getByName("main").srcDir("../common_py_modules")
    defaultConfig {
        version = "3.11"
        buildPython(hostPython)
        pip {
            install("pillow==11.0.0")
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.11.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")
    implementation("androidx.documentfile:documentfile:1.0.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
