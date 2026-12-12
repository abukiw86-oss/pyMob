plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.chaquo.python")
}

android {
    namespace = "com.example.pyMob"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.pyMob"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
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

chaquopy {
    sourceSets.getByName("main").srcDir("../common_py_modules")
    defaultConfig {
        version = "3.11"
        buildPython("/home/abuki/.local/share/uv/python/cpython-3.11-linux-x86_64-gnu/bin/python3.11")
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
    implementation("androidx.compose.ui:ui-tooling-preview")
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
