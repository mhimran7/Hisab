plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Firebase is optional at build time (APP BUILD KIT, Part 11 E3). The plugins
// are applied only when google-services.json is present, which happens in M8.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
    apply(plugin = "com.google.firebase.crashlytics")
}

android {
    namespace = "com.hisabnest.app"
    // Play requires targetSdk 36 (Android 16) for new apps;
    // compileSdk matches so API 36 behaviour is what CI checks.
    compileSdk = 36

    defaultConfig {
        applicationId = "com.hisabnest.app"
        minSdk = 26
        targetSdk = 36
        // 14: bundles 12 and 13 were already uploaded to Play
        // Console (13 is the closed-testing draft), so the logo
        // update needs a fresh versionCode.
        versionCode = 17
        versionName = "1.0.0"

        vectorDrawables {
            useSupportLibrary = true
        }

        // Size: no legacy density launcher PNGs. minSdk is 26, so
        // every supported phone uses the adaptive icon in
        // mipmap-anydpi-v26; the old mdpi..xxxhdpi PNG set (~184KB)
        // could never be selected and only rode along in the APK/AAB
        // density splits.

        // Size: the app ships English + Bangla only, so strip the
        // dozens of library locales (AppCompat/Material/Firebase)
        // that would otherwise ride along in every APK.
        resConfigs("en", "bn", "hi", "ur", "ar", "es", "fr")

        // Size: drop 32-bit x86 native libraries (SQLCipher/CameraX);
        // arm64 + armv7 cover phones, x86_64 covers emulators/ChromeOS.
        // The Play AAB additionally splits per ABI, so each phone
        // downloads only its own native code.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    // M12 release signing. CI decodes the upload keystore from the
    // KEYSTORE_BASE64 GitHub secret into a file and passes its path
    // plus passwords through the environment (see RELEASE.md). The
    // keystore and passwords never live in the repository. Without
    // those variables the release build falls back to debug signing
    // so it still succeeds for testing — a debug-signed AAB cannot
    // be uploaded to Play Console, and CI logs a clear warning.
    val releaseKeystorePath = System.getenv("KEYSTORE_PATH")
    val hasReleaseKeystore = !releaseKeystorePath.isNullOrBlank() &&
        file(releaseKeystorePath).exists()

    signingConfigs {
        // Stable debug signing: debug.p12 is a committed DEBUG-ONLY
        // keystore (password "android") so the test APK SHA-1 never
        // changes between CI runs and Google Sign-In keeps working.
        // Never use it for release.
        getByName("debug") {
            storeFile = rootProject.file("debug.p12")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
            storeType = "PKCS12"
        }
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = file(releaseKeystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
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

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        // M8: version name/code for Crashlytics keys and FCM device doc.
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/*.version"
            excludes += "/META-INF/*.kotlin_module"
            excludes += "kotlin/**"
            excludes += "DebugProbesKt.bin"
            // Size: Maven POM/properties metadata inside dependency
            // jars is build-time only; nothing reads it at runtime.
            // (META-INF/services entries are NOT excluded — coroutines
            // and Credential Manager load through ServiceLoader.)
            excludes += "META-INF/maven/**"
        }
        // Native libraries stay compressed in the APK/AAB; Play
        // extracts only the ABI the phone needs.
        jniLibs {
            useLegacyPackaging = false
        }
    }

    // The app has its own English/Bangla language switch, so both
    // languages must ship in the base module: with Play language
    // splits, a phone set to English would never download the
    // Bangla strings and choosing Bangla in-app would silently
    // fall back to English. Two languages are small; ABI and
    // density splits stay on.
    bundle {
        language {
            enableSplit = false
        }
    }

    lint {
        abortOnError = false
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    implementation(libs.navigation.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.hilt.android)
    implementation(libs.hilt.navigation.compose)
    ksp(libs.hilt.compiler)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.datastore.preferences)
    implementation(libs.sqlcipher.android)
    implementation(libs.sqlite.ktx)

    // M8 Firebase (kit Part 11 E3): libraries are always on the
    // classpath so the code compiles, but every call is guarded by
    // FirebaseAvailability and the google-services/Crashlytics Gradle
    // plugins above only apply when google-services.json exists.
    // Without that file the app is a fully offline guest app.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.config)
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.analytics)
    // Google Sign-In via Credential Manager (works on minSdk 26
    // through Play services; no legacy GoogleSignInClient).
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)

    // Loyalty-card scan only: CameraX preview/analysis + UNBUNDLED
    // ML Kit barcode model (Play services downloads the model once;
    // ~200KB in-app instead of ~2.4MB + native libs per ABI for the
    // bundled variant; frames never leave the phone). ZXing core
    // only generates QR/other-format images for display; Code 128 /
    // EAN-13 keep the hand-drawn renderer.
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.barcode.scanning)
    // AI chat photo upload: on-device OCR (unbundled, see above).
    implementation(libs.mlkit.text.recognition)
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
}
