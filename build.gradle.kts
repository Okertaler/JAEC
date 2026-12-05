plugins {
    // AGP 8.13.2: KSP 2.3.x enforces AGP >= 8.12 (needs AndroidComponentsExtension.addKspConfigurations,
    // added in AGP 8.9). Latest stable 8.x; AGP 9.x would require Gradle 9.x.
    id("com.android.application") version "8.13.2" apply false
    id("com.android.library") version "8.13.2" apply false
    // Kotlin 2.3.21 (K2 compiler): required by KSP 2.3.x (KGP >= 2.2.10) and the
    // Compose compiler plugin. Also lets the build read the Kotlin 2.4.x metadata
    // shipped by the ML Kit genai-prompt (AICore) library.
    id("org.jetbrains.kotlin.android") version "2.3.21" apply false
    // Compose compiler plugin (Kotlin 2.x): replaces the old composeOptions block.
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.21" apply false
    id("com.google.devtools.ksp") version "2.3.15" apply false
    // Hilt 2.58: last release compatible with AGP 8.x (2.59+ hard-require AGP 9). Its
    // hilt-compiler uses the new org.jetbrains.kotlin:kotlin-metadata-jvm reader (2.2.20),
    // which can read the Kotlin 2.4.x metadata pulled in by ML Kit genai-prompt.
    id("com.google.dagger.hilt.android") version "2.58" apply false
}
