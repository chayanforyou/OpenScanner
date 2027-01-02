package io.github.chayanforyou.scanner.feature.camera

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.chayanforyou.scanner.core.ui.PermissionAccess
import io.github.chayanforyou.scanner.domain.engine.CameraFrame
import io.github.chayanforyou.scanner.domain.model.FlashMode
import io.github.chayanforyou.scanner.domain.model.PhotoSize

class PhotoException(message: String) : Exception(message)

interface PhotoCamera {
    /** Largest first. */
    val photoSizes: List<PhotoSize>

    /** Writes one photo to [targetPath], or throws [PhotoException]. In some countries the sound cannot be turned off. */
    suspend fun takePhoto(targetPath: String, withSound: Boolean)
}

/**
 * The live picture of the rear camera, fitted inside [modifier].
 * Photos have the size [photoSize], or the largest when it is null or this camera lacks it.
 * [onCamera] gets the camera once it runs, or null when this device has none.
 * [onVolumeButton] is called when either volume button goes down. While it is null the buttons change the volume.
 */
@Composable
expect fun CameraPreview(
    flash: FlashMode,
    photoSize: PhotoSize?,
    onFrame: (read: () -> CameraFrame) -> Unit,
    onCamera: (PhotoCamera?) -> Unit,
    onVolumeButton: (() -> Unit)?,
    modifier: Modifier = Modifier,
)

@Composable
expect fun rememberCameraAccess(): PermissionAccess

/** Holds the phone upright and hides the status bar while the camera is open. */
@Composable
expect fun CaptureWindow()

/** For what opens over the camera in a window of its own, which would bring the status bar back. */
@Composable
expect fun HiddenStatusBar()
