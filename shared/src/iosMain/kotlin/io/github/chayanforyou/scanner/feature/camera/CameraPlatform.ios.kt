package io.github.chayanforyou.scanner.feature.camera

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import io.github.chayanforyou.scanner.core.ui.PermissionAccess
import io.github.chayanforyou.scanner.core.ui.rememberPermissionAccess
import io.github.chayanforyou.scanner.core.ui.topController
import io.github.chayanforyou.scanner.domain.engine.CameraFrame
import io.github.chayanforyou.scanner.domain.model.FlashMode
import io.github.chayanforyou.scanner.domain.model.PhotoSize
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusDenied
import platform.AVFoundation.AVAuthorizationStatusRestricted
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.requestAccessForMediaType
import platform.Foundation.NSProcessInfo
import platform.UIKit.UIViewController
import platform.UIKit.attemptRotationToDeviceOrientation
import platform.UIKit.setNeedsUpdateOfSupportedInterfaceOrientations

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun CameraPreview(
    flash: FlashMode,
    photoSize: PhotoSize?,
    onFrame: (read: () -> CameraFrame) -> Unit,
    onCamera: (PhotoCamera?) -> Unit,
    onVolumeButton: (() -> Unit)?,
    modifier: Modifier,
) {
    val currentOnFrame by rememberUpdatedState(onFrame)
    val currentOnCamera by rememberUpdatedState(onCamera)
    val camera = remember { IosCamera.open { currentOnFrame(it) } }
    DisposableEffect(camera) {
        currentOnCamera(camera)
        camera?.start()
        onDispose { camera?.stop() }
    }
    if (camera == null) return
    LaunchedEffect(flash) { camera.flash = flash }
    LaunchedEffect(photoSize) { camera.usePhotoSize(photoSize) }
    SideEffect { camera.onVolumeButton = onVolumeButton }
    UIKitView(factory = { camera.view }, modifier = modifier, properties = UIKitInteropProperties(interactionMode = null))
}

@Composable
actual fun rememberCameraAccess(): PermissionAccess = rememberPermissionAccess(
    status = {
        when (AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)) {
            AVAuthorizationStatusAuthorized -> true
            AVAuthorizationStatusDenied, AVAuthorizationStatusRestricted -> false
            else -> null
        }
    },
    ask = { done -> AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { done() } },
)

/** Read by the app delegate, which is where iOS asks which orientations are allowed. */
@OptIn(ExperimentalForeignApi::class)
object CaptureOrientation {
    var portraitOnly = false
        internal set(value) {
            field = value
            if (NSProcessInfo.processInfo.operatingSystemVersion.useContents { majorVersion } >= 16) {
                topController()?.setNeedsUpdateOfSupportedInterfaceOrientations()
            } else {
                UIViewController.attemptRotationToDeviceOrientation()
            }
        }
}

@Composable
actual fun HiddenStatusBar() = Unit

@Composable
actual fun CaptureWindow() {
    DisposableEffect(Unit) {
        CaptureOrientation.portraitOnly = true
        onDispose { CaptureOrientation.portraitOnly = false }
    }
}
