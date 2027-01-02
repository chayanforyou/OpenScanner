package io.github.chayanforyou.scanner.engine

import io.github.chayanforyou.scanner.domain.engine.CameraFrame
import io.github.chayanforyou.scanner.domain.engine.Detection
import io.github.chayanforyou.scanner.domain.engine.ImageSize
import io.github.chayanforyou.scanner.domain.engine.ScanEngine
import io.github.chayanforyou.scanner.domain.engine.ScanEngineException
import io.github.chayanforyou.scanner.domain.model.PageEdits
import io.github.chayanforyou.scanner.domain.model.Quad
import io.github.chayanforyou.scanner.engine.nativelib.NativeScanCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual fun createScanEngine(): ScanEngine = OpenCvScanEngine()

internal class OpenCvScanEngine : ScanEngine {
    // One job at a time: a full-size page takes over 100 MB of native memory and OpenCV already uses every core.
    private val dispatcher = Dispatchers.Default.limitedParallelism(1)

    override suspend fun detectPage(imagePath: String): Detection = run { NativeScanCore.detect(imagePath).toDetection() }

    override suspend fun detectPage(frame: CameraFrame): Detection = run {
        with(frame) { NativeScanCore.detectFrame(pixels, width, height, rowBytes, quarterTurns, blueFirst) }.toDetection()
    }

    override suspend fun render(
        sourcePath: String,
        targetPath: String,
        edits: PageEdits,
        maxSide: Int,
        jpegQuality: Int,
    ): ImageSize = run {
        NativeScanCore.render(
            sourcePath, targetPath, edits.quad.toFloatArray(), edits.quarterTurns, edits.filter.nativeId,
            edits.brightness, edits.contrast, edits.details, maxSide, jpegQuality,
        ).toSize()
    }

    override suspend fun clearPaper(sourcePath: String, targetPath: String) = run { NativeScanCore.clearPaper(sourcePath, targetPath) }

    override suspend fun recompress(sourcePath: String, targetPath: String, maxSide: Int, jpegQuality: Int) = run {
        NativeScanCore.recompress(sourcePath, targetPath, maxSide, jpegQuality).toSize()
    }

    private suspend fun <T> run(block: () -> T): T = withContext(dispatcher) {
        try {
            block()
        } catch (e: RuntimeException) {
            throw ScanEngineException(e.message ?: "Scan engine failed")
        }
    }

    private fun FloatArray.toDetection() =
        Detection(Quad.fromValues { this[it] }, this[8])

    private fun Long.toSize() = ImageSize((this ushr 32).toInt(), this.toInt())
}
