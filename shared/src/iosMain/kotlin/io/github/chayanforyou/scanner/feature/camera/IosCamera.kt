package io.github.chayanforyou.scanner.feature.camera

import io.github.chayanforyou.scanner.domain.engine.CameraFrame
import io.github.chayanforyou.scanner.domain.model.FlashMode
import io.github.chayanforyou.scanner.domain.model.PhotoSize
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.cValue
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.AVFoundation.*
import platform.AVKit.AVCaptureEventInteraction
import platform.AVKit.AVCaptureEventPhase
import platform.CoreFoundation.CFRetain
import platform.CoreGraphics.CGRectZero
import platform.CoreMedia.CMSampleBufferGetImageBuffer
import platform.CoreMedia.CMSampleBufferRef
import platform.CoreMedia.CMVideoFormatDescriptionGetDimensions
import platform.CoreVideo.CVPixelBufferGetBaseAddress
import platform.CoreVideo.CVPixelBufferGetBytesPerRow
import platform.CoreVideo.CVPixelBufferGetHeight
import platform.CoreVideo.CVPixelBufferGetWidth
import platform.CoreVideo.CVPixelBufferLockBaseAddress
import platform.CoreVideo.CVPixelBufferUnlockBaseAddress
import platform.CoreVideo.kCVPixelBufferLock_ReadOnly
import platform.CoreVideo.kCVPixelBufferPixelFormatTypeKey
import platform.CoreVideo.kCVPixelFormatType_32BGRA
import platform.Foundation.CFBridgingRelease
import platform.Foundation.NSError
import platform.Foundation.NSValue
import platform.Foundation.writeToFile
import platform.QuartzCore.CATransaction
import platform.UIKit.UIDevice
import platform.UIKit.UIDeviceOrientation
import platform.UIKit.UIInterfaceOrientationLandscapeLeft
import platform.UIKit.UIInterfaceOrientationLandscapeRight
import platform.UIKit.UIInterfaceOrientationPortraitUpsideDown
import platform.UIKit.UIView
import platform.UIKit.addInteraction
import platform.UIKit.removeInteraction
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create
import platform.posix.memcpy
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Rear camera with a live view, frames for page detection and full-size photos. */
@OptIn(ExperimentalForeignApi::class)
internal class IosCamera private constructor(
    private val device: AVCaptureDevice,
    input: AVCaptureDeviceInput,
    onFrame: (read: () -> CameraFrame) -> Unit,
) : PhotoCamera {
    private val session = AVCaptureSession()
    private val sessionQueue = dispatch_queue_create("camera.session", null)
    private val photoOutput = AVCapturePhotoOutput()
    private val frameOutput = AVCaptureVideoDataOutput()
    private val frameReader = FrameReader(onFrame)

    // AVFoundation holds this weakly while a photo is being taken.
    private var photoReceiver: PhotoReceiver? = null
    private var photoOrientation = AVCaptureVideoOrientationPortrait

    var flash = FlashMode.Off
        set(value) {
            field = value
            setTorch(value == FlashMode.Torch)
        }

    private val formats = device.formats.filterIsInstance<AVCaptureDeviceFormat>()
    private val photoFormat: AVCaptureDeviceFormat
    override val photoSizes: List<PhotoSize>

    val view: UIView = PreviewView(AVCaptureVideoPreviewLayer(session = session), frameOutput)

    // Only there while the camera runs: it holds the camera, which would otherwise never be freed.
    private var volumeButtons: AVCaptureEventInteraction? = null

    var onVolumeButton: (() -> Unit)? = null
        set(value) {
            field = value
            volumeButtons?.enabled = value != null
        }

    init {
        session.beginConfiguration()
        session.sessionPreset = AVCaptureSessionPresetPhoto
        if (session.canAddInput(input)) session.addInput(input)
        if (session.canAddOutput(photoOutput)) session.addOutput(photoOutput)
        if (session.canAddOutput(frameOutput)) {
            session.addOutput(frameOutput)
            frameOutput.videoSettings = mapOf(CFBridgingRelease(CFRetain(kCVPixelBufferPixelFormatTypeKey)) to kCVPixelFormatType_32BGRA)
            frameOutput.alwaysDiscardsLateVideoFrames = true
            // Screen-sized frames are plenty for finding edges, and cheap to copy.
            frameOutput.automaticallyConfiguresOutputBufferDimensions = false
            frameOutput.deliversPreviewSizedOutputBuffers = true
            frameOutput.setSampleBufferDelegate(frameReader, dispatch_queue_create("camera.frames", null))
        }
        session.commitConfiguration()
        photoFormat = device.activeFormat
        photoSizes = formats.flatMap { it.photoSizes() }.usable()
    }

    fun usePhotoSize(size: PhotoSize?) {
        val wanted = photoSizes.chosen(size) ?: return
        dispatch_async(sessionQueue) {
            session.beginConfiguration()
            session.sessionPreset = AVCaptureSessionPresetPhoto
            val format = if (wanted in photoFormat.photoSizes()) photoFormat else formats.sharpestFor(wanted)
            if (format != photoFormat && device.lockForConfiguration(null)) {
                device.activeFormat = format
                device.unlockForConfiguration()
            }
            if (wanted in device.activeFormat.photoSizes()) {
                photoOutput.maxPhotoDimensions = cValue { width = wanted.width; height = wanted.height }
            }
            session.commitConfiguration()
        }
    }

    fun start() {
        val buttons = AVCaptureEventInteraction { event ->
            if (event?.phase == AVCaptureEventPhase.AVCaptureEventPhaseBegan) onVolumeButton?.invoke()
        }
        buttons.enabled = onVolumeButton != null
        view.addInteraction(buttons)
        volumeButtons = buttons
        UIDevice.currentDevice.beginGeneratingDeviceOrientationNotifications()
        dispatch_async(sessionQueue) {
            session.startRunning()
            // A torch set before the session runs is switched off again when it starts.
            dispatch_async(dispatch_get_main_queue()) { setTorch(flash == FlashMode.Torch) }
        }
    }

    fun stop() {
        volumeButtons?.let(view::removeInteraction)
        volumeButtons = null
        UIDevice.currentDevice.endGeneratingDeviceOrientationNotifications()
        frameOutput.setSampleBufferDelegate(null, null)
        dispatch_async(sessionQueue) { session.stopRunning() }
    }

    override suspend fun takePhoto(targetPath: String, withSound: Boolean) = suspendCancellableCoroutine { result ->
        val connection = photoOutput.connectionWithMediaType(AVMediaTypeVideo)
        if (connection == null || !session.running) {
            result.resumeWithException(PhotoException("Camera is not ready"))
            return@suspendCancellableCoroutine
        }
        photoOrientation = heldOrientation() ?: photoOrientation
        connection.videoOrientation = photoOrientation
        val settings = AVCapturePhotoSettings.photoSettingsWithFormat(mapOf<Any?, Any?>(AVVideoCodecKey to AVVideoCodecTypeJPEG))
        val wanted = when (flash) {
            FlashMode.On -> AVCaptureFlashModeOn
            FlashMode.Auto -> AVCaptureFlashModeAuto
            FlashMode.Off, FlashMode.Torch -> AVCaptureFlashModeOff
        }
        // Asking for a mode the device lacks raises an exception.
        if (photoOutput.supportedFlashModes.any { (it as? Number)?.toLong() == wanted }) settings.flashMode = wanted
        settings.maxPhotoDimensions = photoOutput.maxPhotoDimensions
        if (photoOutput.shutterSoundSuppressionSupported) settings.shutterSoundSuppressionEnabled = !withSound
        val receiver = PhotoReceiver(targetPath) { error ->
            dispatch_async(dispatch_get_main_queue()) {
                photoReceiver = null
                if (error == null) result.resume(Unit) else result.resumeWithException(PhotoException(error))
            }
        }
        photoReceiver = receiver
        photoOutput.capturePhotoWithSettings(settings, receiver)
    }

    private fun setTorch(on: Boolean) {
        if (!device.hasTorch || !device.lockForConfiguration(null)) return
        device.torchMode = if (on) AVCaptureTorchModeOn else AVCaptureTorchModeOff
        device.unlockForConfiguration()
    }

    companion object {
        fun open(onFrame: (read: () -> CameraFrame) -> Unit): IosCamera? {
            val device = AVCaptureDevice.defaultDeviceWithDeviceType(
                AVCaptureDeviceTypeBuiltInWideAngleCamera, AVMediaTypeVideo, AVCaptureDevicePositionBack,
            ) ?: return null
            val input = AVCaptureDeviceInput.deviceInputWithDevice(device, null) ?: return null
            return IosCamera(device, input, onFrame)
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun AVCaptureDeviceFormat.photoSizes(): List<PhotoSize> = supportedMaxPhotoDimensions.filterIsInstance<NSValue>()
    .map { value -> value.CMVideoDimensionsValue.useContents { PhotoSize(width, height) } }

@OptIn(ExperimentalForeignApi::class)
private fun AVCaptureDeviceFormat.frameSize(): PhotoSize =
    CMVideoFormatDescriptionGetDimensions(formatDescription).useContents { PhotoSize(width, height) }

/** The live picture comes in the format too: it must have the shape of the photo, and enough detail. */
private fun List<AVCaptureDeviceFormat>.sharpestFor(size: PhotoSize): AVCaptureDeviceFormat =
    filter { size in it.photoSizes() }.maxWith(compareBy({ it.frameSize().isWide == size.isWide }, { it.frameSize().pixels }))

/** The screen stays upright, so a sideways photo is recognised by how the phone is held. Null while it lies flat. */
private fun heldOrientation(): AVCaptureVideoOrientation? = when (UIDevice.currentDevice.orientation) {
    UIDeviceOrientation.UIDeviceOrientationPortrait -> AVCaptureVideoOrientationPortrait
    UIDeviceOrientation.UIDeviceOrientationPortraitUpsideDown -> AVCaptureVideoOrientationPortraitUpsideDown
    // Device and video name the two landscapes from opposite sides.
    UIDeviceOrientation.UIDeviceOrientationLandscapeLeft -> AVCaptureVideoOrientationLandscapeRight
    UIDeviceOrientation.UIDeviceOrientationLandscapeRight -> AVCaptureVideoOrientationLandscapeLeft
    else -> null
}

@OptIn(ExperimentalForeignApi::class)
private class PreviewView(
    private val preview: AVCaptureVideoPreviewLayer,
    private val frameOutput: AVCaptureVideoDataOutput,
) : UIView(CGRectZero.readValue()) {
    init {
        preview.videoGravity = AVLayerVideoGravityResizeAspect
        layer.addSublayer(preview)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        preview.setFrame(bounds)
        CATransaction.commit()
        // An iPad may refuse to stay upright; preview and frames then turn with its screen.
        val orientation = when (window?.windowScene?.interfaceOrientation) {
            UIInterfaceOrientationLandscapeLeft -> AVCaptureVideoOrientationLandscapeLeft
            UIInterfaceOrientationLandscapeRight -> AVCaptureVideoOrientationLandscapeRight
            UIInterfaceOrientationPortraitUpsideDown -> AVCaptureVideoOrientationPortraitUpsideDown
            else -> AVCaptureVideoOrientationPortrait
        }
        preview.connection?.videoOrientation = orientation
        frameOutput.connectionWithMediaType(AVMediaTypeVideo)?.videoOrientation = orientation
    }
}

@OptIn(ExperimentalForeignApi::class)
private class FrameReader(private val onFrame: (read: () -> CameraFrame) -> Unit) :
    NSObject(), AVCaptureVideoDataOutputSampleBufferDelegateProtocol {

    override fun captureOutput(output: AVCaptureOutput, didOutputSampleBuffer: CMSampleBufferRef?, fromConnection: AVCaptureConnection) {
        val image = CMSampleBufferGetImageBuffer(didOutputSampleBuffer) ?: return
        onFrame {
            CVPixelBufferLockBaseAddress(image, kCVPixelBufferLock_ReadOnly)
            try {
                val rowBytes = CVPixelBufferGetBytesPerRow(image).toInt()
                val height = CVPixelBufferGetHeight(image).toInt()
                val source = checkNotNull(CVPixelBufferGetBaseAddress(image))
                val pixels = ByteArray(rowBytes * height)
                // readBytes copies one byte at a time, which took over a second per frame on an iPhone 11.
                pixels.usePinned { memcpy(it.addressOf(0), source, pixels.size.toULong()) }
                CameraFrame(pixels, CVPixelBufferGetWidth(image).toInt(), height, rowBytes, quarterTurns = 0, blueFirst = true)
            } finally {
                CVPixelBufferUnlockBaseAddress(image, kCVPixelBufferLock_ReadOnly)
            }
        }
    }
}

private class PhotoReceiver(private val targetPath: String, private val onDone: (error: String?) -> Unit) :
    NSObject(), AVCapturePhotoCaptureDelegateProtocol {

    override fun captureOutput(output: AVCapturePhotoOutput, didFinishProcessingPhoto: AVCapturePhoto, error: NSError?) {
        val written = didFinishProcessingPhoto.fileDataRepresentation()?.writeToFile(targetPath, atomically = true) ?: false
        onDone(if (written) null else error?.localizedDescription ?: "Capture failed")
    }
}
