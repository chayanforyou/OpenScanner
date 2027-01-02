import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.TestExecutable

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.multiplatform.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

val thirdParty = rootProject.layout.projectDirectory.dir("third_party")
val openCvIos = thirdParty.dir("opencv-ios")
val tesseract = thirdParty.dir("tesseract")
val textData = thirdParty.dir("text-data")

// Does nothing once the right version is in place.
val fetchOpenCvIos = tasks.register<Exec>("fetchOpenCvIos") {
    val stamp = openCvIos.file("VERSION").asFile
    val wanted = libs.versions.opencv.get()
    onlyIf("OpenCV $wanted for iOS is missing") { !stamp.exists() || stamp.readText().trim() != wanted }
    commandLine(rootProject.file("scripts/fetch-opencv-ios.sh").path)
}

// The script skips what is already built.
val buildTesseractIos = tasks.register<Exec>("buildTesseractIos") {
    commandLine(rootProject.file("scripts/build-tesseract.sh").path, "iphoneos", "iphonesimulator")
}

val fetchTextData = tasks.register<Exec>("fetchTextData") {
    commandLine(rootProject.file("scripts/fetch-text-data.sh").path)
    outputs.dir(textData.dir("files/tessdata"))
}

val packLicenses = tasks.register<Copy>("packLicenses") {
    from(thirdParty.dir("licenses"))
    into(textData.dir("files/licenses"))
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "io.github.chayanforyou.scanner.shared"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
        androidResources.enable = true
        withHostTest {}
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
    }

    mapOf(iosArm64() to "iphoneos", iosSimulatorArm64() to "iphonesimulator").forEach { (iosTarget, sdkName) ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }

        val coreDir = layout.buildDirectory.dir("scan-core/$sdkName")
        val buildCore = tasks.register<BuildScanCoreTask>("buildScanCore${iosTarget.name.replaceFirstChar(Char::uppercase)}") {
            dependsOn(fetchOpenCvIos, buildTesseractIos)
            sdk = sdkName
            openCvVersion = libs.versions.opencv
            openCvDir = openCvIos.dir(sdkName)
            tesseractDir = tesseract.dir(sdkName)
            sources.from(listOf("scan_core", "text_reader", "scanner_c").flatMap { listOf("src/cpp/$it.cpp", "src/cpp/$it.h") })
            outputDir = coreDir
        }
        val interop = iosTarget.compilations.getByName("main").cinterops.create("scannerCore") {
            definitionFile = file("src/cpp/scannerCore.def")
            includeDirs(file("src/cpp"))
            extraOpts("-libraryPath", coreDir.get().asFile.path, "-libraryPath", tesseract.dir("$sdkName/lib").asFile.path)
        }
        tasks.named(interop.interopProcessingTaskName) { inputs.files(buildCore) }

        // Only for the tests. The app links these through iosApp/Configuration/Config.xcconfig.
        iosTarget.binaries.withType<TestExecutable>().configureEach {
            linkerOpts("-F${openCvIos.dir(sdkName).asFile.path}", "-framework", "opencv2", "-lc++")
            listOf("Accelerate", "AVFoundation", "CoreImage", "CoreMedia", "CoreVideo").forEach { linkerOpts("-framework", it) }
        }
    }

    sourceSets {
        commonMain.dependencies {
            // Interface
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.resources)
            implementation(libs.compose.ui.tooling.preview)
            implementation(libs.androidx.lifecycle.runtime.compose)
            implementation(libs.androidx.lifecycle.viewmodel.compose)
            implementation(libs.navigation.compose)
            implementation(libs.coil.compose)

            // Kotlin
            implementation(libs.coroutines.core)
            implementation(libs.datetime)
            implementation(libs.serialization.core)
            implementation(libs.serialization.json)

            // Koin
            implementation(libs.koin.core)
            implementation(libs.koin.compose.viewmodel)

            // Storage
            implementation(libs.datastore.preferences)
            implementation(libs.room.runtime)
            implementation(libs.sqlite.bundled)
            implementation(libs.okio)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.camera.camera2)
            implementation(libs.androidx.camera.lifecycle)
            implementation(libs.androidx.camera.view)
            implementation(libs.androidx.exifinterface)
            implementation(libs.koin.android)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

dependencies {
    // Draws previews in Android Studio.
    androidRuntimeClasspath(libs.compose.ui.tooling)
    listOf("kspAndroid", "kspIosArm64", "kspIosSimulatorArm64").forEach { add(it, libs.room.compiler) }
}

compose.resources {
    packageOfResClass = "io.github.chayanforyou.scanner.resources"
    customDirectory("commonMain", fetchTextData.zip(packLicenses) { _, _ -> textData })
}

// Commit these: they are what a later version writes its migration against.
room3 {
    schemaDirectory("$rootDir/gradle/schemas")
}
