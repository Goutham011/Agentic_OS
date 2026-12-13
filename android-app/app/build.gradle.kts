plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("kotlin-kapt")
    id("com.google.dagger.hilt.android")
    id("org.jetbrains.kotlin.plugin.serialization") version "1.9.23"
    id("org.jlleitschuh.gradle.ktlint") version "12.2.0"
    id("io.gitlab.arturbosch.detekt")
}

android {
    namespace = "com.agenticos.agent"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.agenticos.agent"
        minSdk = 29
        targetSdk = 34
        versionCode = (findProperty("VERSION_CODE") as? String)?.toIntOrNull() ?: 1
        versionName = (findProperty("versionName") as? String) ?: "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // BuildConfig fields for model configuration
        buildConfigField("String", "GEMMA_2B_MODEL_HASH", "\"${findProperty("GEMMA_2B_MODEL_HASH") ?: ""}\"")
        val picovoiceKey = findProperty("PICOVOICE_ACCESS_KEY") ?: System.getenv("PICOVOICE_ACCESS_KEY") ?: ""
        buildConfigField("String", "PICOVOICE_ACCESS_KEY", "\"$picovoiceKey\"")
        buildConfigField("String", "PICOVOICE_KEYWORD", "\"${findProperty("PICOVOICE_KEYWORD") ?: "jarvis"}\"")

        javaCompileOptions {
            annotationProcessorOptions {
                arguments += mapOf("room.schemaLocation" to "$projectDir/schemas")
            }
        }
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file("release.keystore")
            @Suppress("HardcodedCredentials")
            storePassword = (findProperty("KEYSTORE_PASSWORD") as? String) ?: System.getenv("KEYSTORE_PASSWORD") ?: ""
            keyAlias = (findProperty("RELEASE_KEY_ALIAS") as? String) ?: "release"
            @Suppress("HardcodedCredentials")
            keyPassword = (findProperty("KEY_PASSWORD") as? String) ?: System.getenv("KEY_PASSWORD") ?: ""
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            buildConfigField("boolean", "IS_DEBUG", "false")
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            isMinifyEnabled = false
            isDebuggable = true
            // Gates debug-only diagnostics/telemetry so release builds stay clean (SEC-2).
            buildConfigField("boolean", "IS_DEBUG", "true")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf("-opt-in=kotlin.RequiresOptIn")
    }

    buildFeatures {
        compose = true
        viewBinding = true
        dataBinding = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.10"
    }

    packaging {
        resources {
            excludes += listOf("META-INF/*.kotlin_module")
        }
    }
}

dependencies {
    // Core module (clean architecture boundary)
    implementation(project(":core"))

    // Core Android/Kotlin
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")

    // Room (kapt generates AgenticDatabase_Impl for Kotlin sources)
    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    kapt("androidx.room:room-compiler:$roomVersion")

    // SQLCipher for encrypted database
    implementation("net.zetetic:android-database-sqlcipher:4.5.0")

    // Hilt - moved kapt before implementation
    val hiltVersion = "2.48.1"
    kapt("com.google.dagger:hilt-compiler:$hiltVersion")
    implementation("com.google.dagger:hilt-android:$hiltVersion")

    // WorkManager
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    // Networking (used by ModelDownloader; Retrofit removed as unused)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.17.2")

    // Wear OS DataLayer transport (Google Play Services)
    implementation("com.google.android.gms:play-services-wearable:18.2.0")

    // MediaPipe LLM (optional on-device reasoning; rule-based fallback when model absent)
    implementation("com.google.mediapipe:tasks-genai:0.10.13")

    // Material Components
    implementation("com.google.android.material:material:1.11.0")

    // Material Icons Extended
    implementation("androidx.compose.material:material-icons-extended:1.6.7")

    // Compose - Use BOM to manage versions
    implementation(platform("androidx.compose:compose-bom:2024.02.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.0")

    // Porcupine (Wake Word)
    implementation("ai.picovoice:porcupine-android:3.0.1")

    // Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.0")

    // Testing
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.willowtreeapps.opentest4k:opentest4k:1.3.0")
    testImplementation("org.mockito.kotlin:mockito-kotlin:5.4.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.0")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    androidTestImplementation("com.google.dagger:hilt-android-testing:$hiltVersion")
}

// Hilt Gradle ID for annotation processing
kapt {
    correctErrorTypes = true
}

// Static analysis (CQ-5): ktlint (style, rules configured in .editorconfig)
// and detekt (defects) run in CI.
// detekt uses buildUponDefaultConfig + detekt-baseline.xml so only NEW
// findings fail the build; regenerate the baseline with `./gradlew detektBaseline`.
detekt {
    buildUponDefaultConfig = true
    config.setFrom(file("$rootDir/detekt.yml"))
    baseline = file("$rootDir/detekt-baseline.xml")
    reports {
        xml.required.set(true)
    }
}
