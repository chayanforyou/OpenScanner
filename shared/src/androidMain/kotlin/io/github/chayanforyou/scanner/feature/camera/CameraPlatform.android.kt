package io.github.chayanforyou.scanner.feature.camera

import android.Manifest
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.media.MediaActionSound
import android.os.Build
import android.view.KeyEvent
import android.view.Surface
import androidx.annotation.OptIn
import androidx.camera.camera2.Camera2Config
import androidx.camera.camera2.interop.cameraCharacteristics
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraXConfig
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ExperimentalCameraProviderConfiguration
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.chayanforyou.scanner.core.ui.PermissionAccess
import io.github.chayanforyou.scanner.core.ui.activity
import io.github.chayanforyou.scanner.core.ui.rememberPermissionAccess
import io.github.chayanforyou.scanner.domain.engine.CameraFrame
import io.github.chayanforyou.scanner.domain.model.FlashMode
import io.github.chayanforyou.scanner.domain.model.PhotoSize
import java.io.File
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

private val FRAME_SIZE = android.util.Size(640, 480)

@Composable
actual fun CameraPreview(
    flash: FlashMode,
    photoSize: PhotoSize?,
    onFrame: (read: () -> CameraFrame) -> Unit,
    onCamera: (PhotoCamera?) -> Unit,
    onVolumeButton: (() -> Unit)?,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnFrame by rememberUpdatedState(onFrame)
    val currentOnCamera by rememberUpdatedState(onCamera)
    val controller = remember(context) { scanController(context).apply { usePhotoSize(photoSize) } }
    var sizeInUse by remember { mutableStateOf(photoSize) }
    val preview = remember(context) {
        PreviewView(context).apply {
            // A SurfaceView would not follow the screen's enter and exit animations.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FIT_CENTER
            this.controller = controller
        }
    }
    var ready by remember { mutableStateOf(false) }

    DisposableEffect(controller, lifecycleOwner) {
        val frames = Executors.newSingleThreadExecutor()
        val main = ContextCompat.getMainExecutor(context)
        var disposed = false
        controller.initializationFuture.addListener({
            if (disposed) return@addListener
            val cameraInfo = try {
                if (controller.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) controller.bindToLifecycle(lifecycleOwner)
                controller.cameraInfo
            } catch (_: RuntimeException) {
                null
            }
            ready = cameraInfo != null
            if (cameraInfo != null) {
                controller.setImageAnalysisAnalyzer(frames) { image ->
                    image.use {
                        val degrees = cameraInfo.getSensorRotationDegrees(preview.display?.rotation ?: Surface.ROTATION_0)
                        currentOnFrame { it.toFrame(degrees / 90) }
                    }
                }
            }
            currentOnCamera(if (cameraInfo != null) ControllerCamera(controller, context, cameraInfo.photoSizes()) else null)
        }, main)
        onDispose {
            disposed = true
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
            frames.shutdown()
        }
    }
    LaunchedEffect(flash, ready) {
        if (!ready) return@LaunchedEffect
        controller.imageCaptureFlashMode = when (flash) {
            FlashMode.On -> ImageCapture.FLASH_MODE_ON
            FlashMode.Auto -> ImageCapture.FLASH_MODE_AUTO
            FlashMode.Off, FlashMode.Torch -> ImageCapture.FLASH_MODE_OFF
        }
        controller.enableTorch(flash == FlashMode.Torch)
    }
    LaunchedEffect(photoSize) {
        if (photoSize == sizeInUse) return@LaunchedEffect
        controller.usePhotoSize(photoSize)
        sizeInUse = photoSize
    }
    if (onVolumeButton != null) VolumeButtons(onVolumeButton)
    AndroidView({ preview }, modifier)
}

/** A window of its own, such as a dialog, gets its keys itself, so there the buttons still change the volume. */
@Composable
private fun VolumeButtons(onPress: () -> Unit) {
    val view = LocalView.current
    val currentOnPress by rememberUpdatedState(onPress)
    DisposableEffect(view) {
        val listener = ViewCompat.OnUnhandledKeyEventListenerCompat { _, event ->
            val isVolume = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
            // A button held down repeats, but takes one photo.
            if (isVolume && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) currentOnPress()
            isVolume
        }
        ViewCompat.addOnUnhandledKeyEventListener(view, listener)
        onDispose { ViewCompat.removeOnUnhandledKeyEventListener(view, listener) }
    }
}

// Only the rear camera is used. Looking for the others too makes the start slower, by seconds when one of them is broken.
@OptIn(ExperimentalCameraProviderConfiguration::class)
private val useRearCameraOnly by lazy {
    ProcessCameraProvider.configureInstance(
        CameraXConfig.Builder.fromConfig(Camera2Config.defaultConfig())
            .setAvailableCamerasLimiter(CameraSelector.DEFAULT_BACK_CAMERA).build(),
    )
}

private fun scanController(context: Context) = useRearCameraOnly.let { LifecycleCameraController(context) }.apply {
    setEnabledUseCases(CameraController.IMAGE_CAPTURE or CameraController.IMAGE_ANALYSIS)
    imageAnalysisOutputImageFormat = ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888
    imageCaptureMode = ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
}

/** The live picture and the frames take the shape of the photo, so that all three show the same part of the scene. */
private fun CameraController.usePhotoSize(size: PhotoSize?) {
    val ratio = if (size?.isWide == true) AspectRatio.RATIO_16_9 else AspectRatio.RATIO_4_3
    fun selector() = ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy(ratio, AspectRatioStrategy.FALLBACK_RULE_AUTO))
    previewResolutionSelector = selector().build()
    imageCaptureResolutionSelector = selector().setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
        .setResolutionFilter { sizes, _ -> sizes.sortedByDescending { it.width == size?.width && it.height == size.height } }.build()
    imageAnalysisResolutionSelector = selector()
        .setResolutionStrategy(ResolutionStrategy(FRAME_SIZE, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build()
}

private fun CameraInfo.photoSizes(): List<PhotoSize> =
    cameraCharacteristics[CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP]
        ?.getOutputSizes(ImageFormat.JPEG).orEmpty().map { PhotoSize(it.width, it.height) }.usable()

private fun ImageProxy.toFrame(quarterTurns: Int): CameraFrame {
    val plane = planes[0]
    val bytes = ByteArray(plane.buffer.remaining()).also(plane.buffer::get)
    return CameraFrame(bytes, width, height, plane.rowStride, quarterTurns, blueFirst = false)
}

private fun soundIsRequired() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && MediaActionSound.mustPlayShutterSound()

private class ControllerCamera(
    private val controller: CameraController,
    private val context: Context,
    override val photoSizes: List<PhotoSize>,
) : PhotoCamera {
    private val sound = MediaActionSound()

    override suspend fun takePhoto(targetPath: String, withSound: Boolean) = suspendCancellableCoroutine { result ->
        val callback = object : ImageCapture.OnImageSavedCallback {
            override fun onCaptureStarted() {
                if (withSound || soundIsRequired()) sound.play(MediaActionSound.SHUTTER_CLICK)
            }

            override fun onImageSaved(output: ImageCapture.OutputFileResults) = result.resume(Unit)
            override fun onError(exception: ImageCaptureException) =
                result.resumeWithException(PhotoException(exception.message ?: "Capture failed"))
        }
        try {
            controller.takePicture(
                ImageCapture.OutputFileOptions.Builder(File(targetPath)).build(), ContextCompat.getMainExecutor(context), callback,
            )
        } catch (e: IllegalStateException) {
            result.resumeWithException(PhotoException(e.message ?: "Camera is not ready"))
        }
    }
}

@Composable
actual fun rememberCameraAccess(): PermissionAccess = rememberPermissionAccess(listOf(Manifest.permission.CAMERA))

@Composable
actual fun HiddenStatusBar() {
    val view = LocalView.current
    LaunchedEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).hide(WindowInsetsCompat.Type.statusBars())
    }
}

@Composable
actual fun CaptureWindow() {
    val view = LocalView.current
    DisposableEffect(view) {
        val activity = view.context.activity() ?: return@DisposableEffect onDispose {}
        val bars = WindowCompat.getInsetsController(activity.window, view)
        val orientation = activity.requestedOrientation
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        bars.hide(WindowInsetsCompat.Type.statusBars())
        onDispose {
            activity.requestedOrientation = orientation
            bars.show(WindowInsetsCompat.Type.statusBars())
        }
    }
}
