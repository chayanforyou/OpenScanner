package io.github.chayanforyou.scanner.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import io.github.chayanforyou.scanner.core.ui.AppTopBar
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.resources.Res

private enum class LibraryLicense(val libraries: String, val file: String) {
    Apache("OpenCV, Tesseract, Kotlin, Compose, AndroidX, Koin, Coil, Okio, oneTBB, ADE, FlatBuffers, KleidiCV and cpufeatures", "apache-2.0.txt"),
    Leptonica("Leptonica", "leptonica.txt"),
    LibJpegTurbo("libjpeg-turbo", "libjpeg-turbo.txt"),
    LibPng("libpng", "libpng.txt"),
    LibTiff("LibTIFF", "libtiff.txt"),
    LibWebP("libwebp", "libwebp.txt"),
    OpenJpeg("OpenJPEG", "openjpeg.txt"),
    OpenExr("OpenEXR", "openexr.txt"),
    Zlib("zlib", "zlib.txt"),
    Protobuf("Protocol Buffers", "protobuf.txt"),
    Carotene("Carotene", "carotene.txt"),
    Kaze("KAZE and AKAZE", "kaze.txt"),
    SoftFloat("SoftFloat and FDLIBM", "softfloat.txt"),
    IttNotify("Intel ITT", "ittnotify.txt"),
}

@Composable
fun LicensesScreen(onBack: () -> Unit) = Scaffold(topBar = { AppTopBar("Open source licenses", onBack) }) { padding ->
    LazyColumn(Modifier.padding(padding).padding(horizontal = Space.l), verticalArrangement = Arrangement.spacedBy(Space.xxl)) {
        items(LibraryLicense.entries) { LicenseText(it) }
    }
}

@Composable
private fun LicenseText(license: LibraryLicense) {
    val text by produceState("", license) { value = Res.readBytes("files/licenses/${license.file}").decodeToString().withoutLineWraps() }
    Column(Modifier.padding(vertical = Space.l), Arrangement.spacedBy(Space.m)) {
        Text(license.libraries, style = MaterialTheme.typography.titleMedium)
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

/** The files are wrapped for a wide screen; only their paragraphs are kept. */
private fun String.withoutLineWraps() = trim().split(Regex("\n\\s*\n")).joinToString("\n\n") { it.trim().replace(Regex("\\s*\n\\s*"), " ") }
