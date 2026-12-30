plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val vitekVersionName = (project.findProperty("vitekVersionName") as String?) ?: "20261228.1.1"
val vitekVersionCode = (project.findProperty("vitekVersionCode") as String?)?.toIntOrNull() ?: 1

val releaseKeystorePath = System.getenv("ANDROID_KEYSTORE_PATH").orEmpty()
val releaseKeystorePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD").orEmpty()
val releaseKeyAlias = System.getenv("ANDROID_KEY_ALIAS").orEmpty()
val releaseKeyPassword = System.getenv("ANDROID_KEY_PASSWORD").orEmpty()
val hasReleaseSigning =
    releaseKeystorePath.isNotEmpty() &&
        releaseKeystorePassword.isNotEmpty() &&
        releaseKeyAlias.isNotEmpty() &&
        releaseKeyPassword.isNotEmpty() &&
        file(releaseKeystorePath).exists()

android {
    namespace = "io.github.thebinh9905.vitek"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.thebinh9905.vitek"
        minSdk = 26
        targetSdk = 35
        versionCode = vitekVersionCode
        versionName = vitekVersionName

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
        externalNativeBuild {
            cmake {
                arguments += "-DANDROID_STL=none"
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("../core-jni/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    // offline: the original promise, no network code and no INTERNET permission (F-Droid).
    // smart: adds the opt-in Gemini panel. Separate applicationId, so no one gains INTERNET by updating.
    flavorDimensions += "edition"
    productFlavors {
        create("offline") {
            dimension = "edition"
            isDefault = true
        }
        create("smart") {
            dimension = "edition"
            applicationIdSuffix = ".smart"
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            // Host build of the JNI bridge, so the real typing engine runs in JVM tests.
            System.getenv("VITEK_JNI_LIB_DIR")?.let { test.systemProperty("java.library.path", it) }
            System.getenv("VITEK_SCREENSHOT_DIR")?.let { test.environment("VITEK_SCREENSHOT_DIR", it) }
        }
    }

    buildFeatures {
        compose = true
    }

    packaging {
        jniLibs {
            // Required for Android 15+/16+ 16 KB memory page alignment
            useLegacyPackaging = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKeystorePath)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.01.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.core:core-ktx:1.15.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}
