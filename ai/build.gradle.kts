import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.mailchat.ai"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.add("-Xskip-metadata-version-check")
    }
}

dependencies {
    // LiteRT-LM 0.21.0 uses Java 25 class files (major 69). The current D8/AGP
    // combination must be verified by the build; 32-bit ARM is intentionally unsupported.
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.21.0") {
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk8")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk7")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-reflect")
        exclude(group = "org.jetbrains.kotlinx", module = "kotlinx-coroutines-core")
        exclude(group = "org.jetbrains.kotlinx", module = "kotlinx-coroutines-core-jvm")
        exclude(group = "org.jetbrains.kotlinx", module = "kotlinx-coroutines-android")
    }
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    // ML Kit GenAI Prompt API: access to Android's AICore system service, which runs
    // Gemma 4 (E2B/E4B) on the device NPU, system-managed (no model download, low power).
    // Used as the preferred on-device backend when available (e.g. AICore Developer Preview
    // devices); LiteRT-LM (GPU) remains the universal fallback.
    implementation("com.google.mlkit:genai-prompt:1.0.0-beta5")
    // On-device transcription of recorded audio files (MP3/WAV/FLAC/M4A/OGG).
    // This is separate from the Prompt API, which currently exposes text/image parts only.
    implementation("com.google.mlkit:genai-speech-recognition:1.0.0-beta1")
}
