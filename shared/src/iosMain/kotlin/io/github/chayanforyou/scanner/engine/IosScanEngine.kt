package io.github.chayanforyou.scanner.engine

import io.github.chayanforyou.scanner.domain.engine.CameraFrame
import io.github.chayanforyou.scanner.domain.engine.Detection
import io.github.chayanforyou.scanner.domain.engine.ImageSize
import io.github.chayanforyou.scanner.domain.engine.ScanEngine
import io.github.chayanforyou.scanner.domain.engine.ScanEngineException
import io.github.chayanforyou.scanner.domain.model.PageEdits
import io.github.chayanforyou.scanner.domain.model.Quad
import io.github.chayanforyou.scanner.engine.core.scanner_clear_paper
import io.github.chayanforyou.scanner.engine.core.scanner_detect
import io.github.chayanforyou.scanner.engine.core.scanner_detect_frame
import io.github.chayanforyou.scanner.engine.core.scanner_recompress
import io.github.chayanforyou.scanner.engine.core.scanner_render
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.FloatVar
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.MemScope
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.refTo
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual fun createScanEngine(): ScanEngine = IosScanEngine()

internal const val ERROR_SIZE = 512
private const val DETECTION_VALUES = 9

/** Same C++ core as Android, reached through cinterop instead of JNI. */
@OptIn(ExperimentalForeignApi::class)
internal class IosScanEngine : ScanEngine {
    // One job at a time, for the same memory reason as on Android.
    private val dispatcher = Dispatchers.Default.limitedParallelism(1)

    override suspend fun detectPage(imagePath: String): Detection = native { error ->
        val values = allocArray<FloatVar>(DETECTION_VALUES)
        check(scanner_detect(imagePath, values, error, ERROR_SIZE), error)
        values.toDetection()
    }

    override suspend fun detectPage(frame: CameraFrame): Detection = native { error ->
        val values = allocArray<FloatVar>(DETECTION_VALUES)
        val ok = frame.pixels.asUByteArray().usePinned {
            scanner_detect_frame(
                it.addressOf(0), frame.width, frame.height, frame.rowBytes, frame.quarterTurns,
                if (frame.blueFirst) 1 else 0, values, error, ERROR_SIZE,
            )
        }
        check(ok, error)
        values.toDetection()
    }

    override suspend fun render(
        sourcePath: String,
        targetPath: String,
        edits: PageEdits,
        maxSide: Int,
        jpegQuality: Int,
    ): ImageSize = native { error ->
        val width = alloc<IntVar>()
        val height = alloc<IntVar>()
        check(
            scanner_render(
                sourcePath, targetPath, edits.quad.toFloatArray().refTo(0), edits.quarterTurns, edits.filter.nativeId,
                edits.brightness, edits.contrast, edits.details, maxSide, jpegQuality, width.ptr, height.ptr, error, ERROR_SIZE,
            ),
            error,
        )
        ImageSize(width.value, height.value)
    }

    override suspend fun clearPaper(sourcePath: String, targetPath: String) = native { error ->
        check(scanner_clear_paper(sourcePath, targetPath, error, ERROR_SIZE), error)
    }

    override suspend fun recompress(
        sourcePath: String,
        targetPath: String,
        maxSide: Int,
        jpegQuality: Int,
    ): ImageSize = native { error ->
        val width = alloc<IntVar>()
        val height = alloc<IntVar>()
        check(scanner_recompress(sourcePath, targetPath, maxSide, jpegQuality, width.ptr, height.ptr, error, ERROR_SIZE), error)
        ImageSize(width.value, height.value)
    }

    private suspend fun <T> native(block: MemScope.(error: CPointer<ByteVar>) -> T): T =
        withContext(dispatcher) { memScoped { block(allocArray(ERROR_SIZE)) } }

    private fun CPointer<FloatVar>.toDetection() =
        Detection(Quad.fromValues { this[it] }, this[8])

    private fun check(ok: Int, error: CPointer<ByteVar>) {
        if (ok == 0) throw ScanEngineException(error.toKString())
    }
}
