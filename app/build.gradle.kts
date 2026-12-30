import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

// Build-Zeitstempel: wird als BuildConfig.BUILD_TAG in den App-Log-Header geschrieben,
// damit sich in Diagnosen eindeutig sagen lässt, welcher Build (Debug-APK) läuft.
val buildTime = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

// Release signing credentials from signing.properties (NEVER commit this file).
val signingPropsFile = rootProject.file("signing.properties")
val signingProps = Properties().apply {
    if (signingPropsFile.exists()) {
        signingPropsFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.mailchat"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.florescu.mailchat"
        minSdk = 26
        targetSdk = 36
        versionCode = 108
        versionName = "4.1"
        // Build-Zeitstempel für den App-Log-Header (siehe buildTime oben).
        buildConfigField("String", "BUILD_TAG", "\"$buildTime\"")
        ndk {
            // 64-bit ARM only; 32-bit ARM compatibility is intentionally dropped.
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file(signingProps.getProperty("storeFile", ""))
            storePassword = signingProps.getProperty("storePassword", "")
            keyAlias = signingProps.getProperty("keyAlias", "")
            keyPassword = signingProps.getProperty("keyPassword", "")
        }
    }

    buildTypes {
        release {
            // Enable R8 minification + obfuscation + resource shrinking so the Google Play
            // "code optimization" metric (obfuscation) is above the 25 % threshold.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Only sign when credentials are present (keeps local builds without the file working).
            if (signingPropsFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    packaging {
        resources {
            // JavaMail and bcmail both ship mailcap; one copy is sufficient for Android.
            pickFirsts += "META-INF/mailcap"
            excludes += "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
            excludes += "META-INF/versions/9/module-info.class"
            excludes += "META-INF/versions/11/module-info.class"
            // BC 1.87 ships an identical META-INF/LICENSE.md in bcprov, bcpg and bcutil
            excludes += "META-INF/LICENSE.md"
        }
    }

    compileOptions {
        // Core-Library-Desugaring: Lucenes Hunspell-Paket (lucene-analysis-common) nutzt
        // Java-9+-APIs (List.of/Map.of/Set.of, String.isBlank/strip), die auf Android
        // (minSdk 26) ohne Desugaring fehlen.
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.add("-Xskip-metadata-version-check")
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Hilt 2.58's hilt-compiler pins kotlin-metadata-jvm 2.2.20, whose reader caps at
// metadata version 2.3.0 — but ML Kit genai-prompt ships Kotlin 2.4.0 metadata.
// Force a newer reader (2.4.21, reads up to ~2.5) so Hilt can process those classes.
configurations.configureEach {
    resolutionStrategy {
        force("org.jetbrains.kotlin:kotlin-metadata-jvm:2.4.21")
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")
    implementation("androidx.navigation:navigation-compose:2.7.6")
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    // SQLCipher for Android: full Room database encryption, including existing plaintext DB migration.
    implementation("net.zetetic:sqlcipher-android:4.22.0@aar")
    implementation("androidx.sqlite:sqlite:2.7.0")
    implementation("com.google.dagger:hilt-android:2.58")
    ksp("com.google.dagger:hilt-android-compiler:2.58")
    // androidx.hilt 1.2.0: 1.4.0 pulls lifecycle 2.11.0 transitively, which demands
    // compileSdk 37 + AGP 9.1+. 1.2.0 stays within the AGP 8.x / compileSdk 36 baseline.
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")
    implementation("com.sun.mail:javax.mail:1.6.2")
    implementation("org.jsoup:jsoup:1.18.1")
    implementation("io.coil-kt:coil-compose:2.5.0")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    implementation("androidx.hilt:hilt-work:1.2.0")
    ksp("androidx.hilt:hilt-compiler:1.2.0")
    implementation("androidx.datastore:datastore-preferences:1.0.0")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.fragment:fragment-ktx:1.8.1")
    implementation("androidx.security:security-crypto:1.1.0")
    implementation("net.lingala.zip4j:zip4j:2.11.5")
    implementation("org.bouncycastle:bcpg-jdk18on:1.87")
    implementation("org.bouncycastle:bcprov-jdk18on:1.87")
    implementation("org.bouncycastle:bcmail-jdk18on:1.87")
    implementation("com.google.zxing:core:3.5.2")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    // OpenPDF 1.3.45: PDF-Erzeugung/Verschlüsselung für den "Als PDF speichern"-Export.
    // Bewusst 1.3.x (Java-8-Bytecode, Android-tauglich); 2.x/4.x sind Java-11/17 und ziehen icu4j.
    implementation("com.github.librepdf:openpdf:1.3.45")
    // Core-Library-Desugaring-Runtime (siehe compileOptions.isCoreLibraryDesugaringEnabled).
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    // Lucene Hunspell: pure-Java-Implementierung des Hunspell-Algorithmus (Affix- +
    // Komposita-Verarbeitung), genutzt für die Rechtschreibprüfung mit dem igerman98-
    // Wörterbuch (de_DE). Apache-2.0-Lizenz, kompatibel zu GPLv3. lucene-core wird nur
    // für die von hunspell genutzten Store/Util-Klassen benötigt.
    // WICHTIG: lucene-core 9.10.0 wird als GEPATCHTES Jar aus app/libs/ eingebunden.
    // Grund: org.apache.lucene.util.Constants.<clinit> ruft Runtime.version() (Java-9-API)
    // auf, was auf dem Zielgeraet (ART ohne Runtime.version()) mit NoSuchMethodError
    // abbricht und die deutsche Woerterbuch-Ladung stumm deaktiviert. Die beiden
    // @Deprecated-Felder JVM_VERSION/JVM_SPEC_VERSION wurden auf System.getProperty
    // umgestellt (werden von keiner anderen Lucene-Klasse referenziert). Der Maven-
    // Bezug von lucene-core wird ueber analysis-common per exclude verhindert.
    implementation(files("libs/lucene-core-9.10.0-android.jar"))
    implementation("org.apache.lucene:lucene-analysis-common:9.10.0") {
        exclude(group = "org.apache.lucene", module = "lucene-core")
    }
    implementation(project(":ai"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.mockito:mockito-core:5.10.0")
    testImplementation("org.json:json:20231013")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.10.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// Keep the GitHub documents shown in Settings in sync with the repository files.
// The generated asset directory is populated before Android merges app assets.
val includeCybersecurityDoc by tasks.registering(Copy::class) {
    from(rootProject.file("cybersecurity.md"))
    // The WebViews use these exact GitHub Pages HTML files as offline fallbacks. Keeping the copies
    // in generated assets avoids maintaining separate, manually edited HTML documents.
    from(rootProject.file("docs/cybersecurity.html")) {
        into("legal")
    }
    from(rootProject.file("docs/features.html")) {
        into("legal")
    }
    // Language-specific documents used by CybersecurityScreen and FeatureListScreen.
    from(rootProject.file("docs/de/cybersecurity.html")) {
        into("legal/de")
    }
    from(rootProject.file("docs/de/features.html")) {
        into("legal/de")
    }
    from(rootProject.file("docs/en/cybersecurity.html")) {
        into("legal/en")
    }
    from(rootProject.file("docs/en/features.html")) {
        into("legal/en")
    }
    into(layout.buildDirectory.dir("generated/assets"))
}
android.sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("generated/assets"))
tasks.named("preBuild") {
    dependsOn(includeCybersecurityDoc)
}