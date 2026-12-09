// ROADLENS AI — app module (Phase 03 foundation)
// Stack: Kotlin + Jetpack Compose + CameraX + LiteRT (D1, D2).
// Vision deps (LiteRT, ML Kit) are declared now so Phase 04 wires them
// into the interfaces in ai.roadlens.vision — no inference runs yet.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "ai.roadlens"
    compileSdk = 35

    defaultConfig {
        applicationId = "ai.roadlens"
        // LiteRT 2.x requires minSdk 23; 26 keeps the CameraX/ML Kit surface modern.
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-phase03"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

// Kotlin 2.4.0 rejects the old kotlinOptions.jvmTarget — it now lives in
// the top-level kotlin block (CI run #8 failure: compilerOptions is not
// resolvable inside android {}).
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // Core + Compose
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)

    // Camera (D1)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    // Local storage: sessions (Room) + settings (DataStore). D8: local-only.
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)

    // Vision runtime + OCR (D2, D6) — declared now, wired in Phase 04/06.
    implementation(libs.litert)
    implementation(libs.litert.gpu)
    implementation(libs.mlkit.text.recognition)
}
