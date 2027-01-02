import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val appVersion = providers.gradleProperty("appVersion").get()
// One APK for every processor, or a smaller one with -PappAbi=arm64-v8a.
val appAbis = providers.gradleProperty("appAbi").map { listOf(it) }.getOrElse(listOf("arm64-v8a", "armeabi-v7a", "x86_64"))

// Holds passwords, so git ignores it. Without it the release build is left unsigned.
val signingFile = rootProject.file("keystore.properties")

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

android {
    namespace = "io.github.chayanforyou.scanner"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }
    ndkVersion = libs.versions.android.ndk.get()

    defaultConfig {
        applicationId = "io.github.chayanforyou.scanner"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        // Goes up by one with every release, like CURRENT_PROJECT_VERSION on iOS. F-Droid reads it from here.
        versionCode = 5
        versionName = appVersion

        ndk {
            abiFilters += appAbis
        }
        externalNativeBuild {
            cmake {
                arguments += listOf("-DANDROID_STL=c++_shared", "-DGRADLE_HOME=${gradle.gradleUserHomeDir}")
                cppFlags += "-std=c++17"
            }
        }
    }

    signingConfigs {
        if (signingFile.exists()) {
            val signing = Properties().apply { signingFile.inputStream().use { load(it) } }
            create("release") {
                storeFile = file(signing.getProperty("storeFile"))
                storePassword = signing.getProperty("storePassword")
                keyAlias = signing.getProperty("keyAlias")
                keyPassword = signing.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
        prefab = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    // Built here because the multiplatform library plugin has no CMake support. The sources live in :shared.
    externalNativeBuild {
        cmake {
            path = file("../shared/src/cpp/CMakeLists.txt")
            version = libs.versions.android.cmake.get()
        }
    }

    // Google encrypts this list, so F-Droid cannot check it and rejects the APK.
    dependenciesInfo {
        includeInApk = false
    }

    packaging {
        // OpenCV's AAR and our own library ship the same NDK runtime.
        jniLibs.pickFirsts += "**/libc++_shared.so"
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

base {
    archivesName = "OpenScanner-$appVersion"
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.android)
    implementation(libs.opencv)
}

// The script skips what is already built.
val buildTesseractAndroid = tasks.register<Exec>("buildTesseractAndroid") {
    environment("ANDROID_NDK", androidComponents.sdkComponents.ndkDirectory.get().asFile.path)
    environment("CMAKE", androidComponents.sdkComponents.sdkDirectory.get().file("cmake/${libs.versions.android.cmake.get()}/bin/cmake").asFile.path)
    commandLine(listOf(rootProject.file("scripts/build-tesseract.sh").path) + appAbis)
}
tasks.matching { it.name.startsWith("configureCMake") }.configureEach { dependsOn(buildTesseractAndroid) }
