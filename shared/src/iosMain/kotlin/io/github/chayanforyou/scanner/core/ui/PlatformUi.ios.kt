package io.github.chayanforyou.scanner.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import androidx.lifecycle.compose.LifecycleResumeEffect
import coil3.ComponentRegistry
import io.github.chayanforyou.scanner.data.PhotoFetcher
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSBundle
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.Photos.PHAccessLevelAddOnly
import platform.Photos.PHAccessLevelReadWrite
import platform.Photos.PHAssetCreationRequest
import platform.Photos.PHAssetResourceCreationOptions
import platform.Photos.PHAssetResourceTypePhoto
import platform.Photos.PHAuthorizationStatusAuthorized
import platform.Photos.PHAuthorizationStatusDenied
import platform.Photos.PHAuthorizationStatusLimited
import platform.Photos.PHAuthorizationStatusRestricted
import platform.Photos.PHPhotoLibrary
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerConfigurationSelectionOrdered
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.popoverPresentationController
import platform.UniformTypeIdentifiers.UTTypeImage
import platform.UniformTypeIdentifiers.UTTypePDF
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_group_create
import platform.darwin.dispatch_group_enter
import platform.darwin.dispatch_group_leave
import platform.darwin.dispatch_group_notify

private const val MAX_IMAGES = 50L

internal fun topController(): UIViewController? {
    val windows = UIApplication.sharedApplication.windows.filterIsInstance<UIWindow>()
    var top = (windows.firstOrNull { it.isKeyWindow() } ?: windows.firstOrNull())?.rootViewController
    while (top?.presentedViewController != null) top = top.presentedViewController
    return top
}

// UIKit derives the icon colour from what lies behind the status bar.
@Composable
actual fun LightStatusBarIcons(light: Boolean) = Unit

/** [status] is null until the user has been asked. */
@Composable
internal fun rememberPermissionAccess(status: () -> Boolean?, ask: (done: () -> Unit) -> Unit): PermissionAccess {
    var allowed by remember { mutableStateOf(status()) }
    LifecycleResumeEffect(Unit) {
        allowed = status()
        onPauseOrDispose {}
    }
    return PermissionAccess(
        granted = allowed == true,
        refused = allowed == false,
        request = { ask { dispatch_async(dispatch_get_main_queue()) { allowed = status() } } },
        openSettings = {
            NSURL.URLWithString(UIApplicationOpenSettingsURLString)?.let {
                UIApplication.sharedApplication.openURL(it, emptyMap<Any?, Any>(), null)
            }
        },
    )
}

@Composable
actual fun rememberPhotoAccess(): PermissionAccess = rememberPermissionAccess(
    status = {
        when (PHPhotoLibrary.authorizationStatusForAccessLevel(PHAccessLevelReadWrite)) {
            PHAuthorizationStatusAuthorized, PHAuthorizationStatusLimited -> true
            PHAuthorizationStatusDenied, PHAuthorizationStatusRestricted -> false
            else -> null
        }
    },
    ask = { done -> PHPhotoLibrary.requestAuthorizationForAccessLevel(PHAccessLevelReadWrite) { done() } },
)

@Composable
actual fun rememberFilePicker(onPicked: (List<String>) -> Unit): FilePicker {
    val callback by rememberUpdatedState(onPicked)
    val delegate = remember { OpenDelegate { callback(it) } }
    return FilePicker(
        browse = {
            val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypePDF, UTTypeImage), asCopy = true)
            picker.allowsMultipleSelection = true
            picker.delegate = delegate
            topController()?.presentViewController(picker, animated = true, completion = null)
        },
        apps = emptyList(),
    )
}

private class OpenDelegate(private val onPicked: (List<String>) -> Unit) : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
        didPickDocumentsAtURLs.filterIsInstance<NSURL>().mapNotNull { it.absoluteString }.takeIf { it.isNotEmpty() }?.let(onPicked)
    }
}

actual fun ComponentRegistry.Builder.addPhotoLibrary() {
    add(PhotoFetcher.Factory)
}

@Composable
actual fun rememberImagePicker(onPicked: (List<String>) -> Unit): () -> Unit {
    val callback by rememberUpdatedState(onPicked)
    // The picker holds its delegate weakly, so it has to be remembered here.
    val delegate = remember { PickerDelegate { callback(it) } }
    return {
        val configuration = PHPickerConfiguration().apply {
            selectionLimit = MAX_IMAGES
            selection = PHPickerConfigurationSelectionOrdered
            filter = PHPickerFilter.imagesFilter
        }
        val picker = PHPickerViewController(configuration)
        picker.delegate = delegate
        topController()?.presentViewController(picker, animated = true, completion = null)
    }
}

@OptIn(ExperimentalForeignApi::class)
private class PickerDelegate(private val onPicked: (List<String>) -> Unit) :
    NSObject(), PHPickerViewControllerDelegateProtocol {

    override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
        picker.dismissViewControllerAnimated(true, completion = null)
        val results = didFinishPicking.filterIsInstance<PHPickerResult>()
        if (results.isEmpty()) return
        val copies = arrayOfNulls<String>(results.size)
        val group = dispatch_group_create()
        results.forEachIndexed { i, result ->
            dispatch_group_enter(group)
            result.itemProvider.loadFileRepresentationForTypeIdentifier("public.image") { url, _ ->
                // The provided file disappears when this block returns.
                val target = NSURL.fileURLWithPath(NSTemporaryDirectory() + NSUUID().UUIDString)
                val copied = url != null && NSFileManager.defaultManager.copyItemAtURL(url, target, null)
                dispatch_async(dispatch_get_main_queue()) {
                    if (copied) copies[i] = target.absoluteString
                    dispatch_group_leave(group)
                }
            }
        }
        dispatch_group_notify(group, dispatch_get_main_queue()) {
            copies.filterNotNull().takeIf { it.isNotEmpty() }?.let(onPicked)
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberFileSharer(): (paths: List<String>, mimeType: String) -> Unit = remember {
    { paths, _ -> share(paths.map { NSURL.fileURLWithPath(it) }) }
}

@Composable
actual fun rememberShareTargets(mimeType: String, severalFiles: Boolean): List<ShareTarget>? = emptyList()

@Composable
actual fun rememberTextSharer(): (text: String) -> Unit = remember { { text -> share(listOf(text)) } }

private const val NO_ARROW: ULong = 0u

@OptIn(ExperimentalForeignApi::class)
private fun share(items: List<*>) {
    val host = topController()
    val sheet = UIActivityViewController(items, null)
    // iPad shows the sheet as a popover and crashes without an anchor.
    host?.view?.let { view ->
        sheet.popoverPresentationController?.sourceView = view
        sheet.popoverPresentationController?.sourceRect = view.bounds.useContents { CGRectMake(size.width / 2, size.height / 2, 0.0, 0.0) }
        sheet.popoverPresentationController?.permittedArrowDirections = NO_ARROW
    }
    host?.presentViewController(sheet, animated = true, completion = null)
}

@OptIn(ExperimentalComposeUiApi::class)
actual fun plainTextClip(text: String): ClipEntry = ClipEntry.withPlainText(text)

@Composable
actual fun rememberFileSaver(onResult: (saved: Boolean?) -> Unit): (paths: List<String>, mimeType: String) -> Unit {
    val callback by rememberUpdatedState(onResult)
    val delegate = remember { SaveDelegate { callback(it) } }
    return { paths, _ ->
        val picker = UIDocumentPickerViewController(forExportingURLs = paths.map { NSURL.fileURLWithPath(it) }, asCopy = true)
        picker.delegate = delegate
        topController()?.presentViewController(picker, animated = true, completion = null)
    }
}

@Composable
actual fun rememberSaveFolder(folder: String?, onChosen: (folder: String) -> Unit): SaveFolder? = null

/** iOS has no shared folder for downloads. */
@Composable
actual fun rememberLocalSaver(folder: String?, onResult: (saved: Boolean) -> Unit): (paths: List<String>, mimeType: String) -> Unit =
    rememberFileSaver { saved -> if (saved != null) onResult(saved) }

private class SaveDelegate(private val onResult: (Boolean?) -> Unit) : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) = onResult(true)

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) = onResult(null)
}

@Composable
actual fun rememberGallerySaver(onResult: (saved: Boolean) -> Unit): (List<Picture>) -> Unit {
    val callback by rememberUpdatedState(onResult)
    return { pictures ->
        // A refusal makes the changes fail, which is reported like any other failure.
        PHPhotoLibrary.requestAuthorizationForAccessLevel(PHAccessLevelAddOnly) {
            PHPhotoLibrary.sharedPhotoLibrary().performChanges({
                pictures.forEach { picture ->
                    val options = PHAssetResourceCreationOptions().apply { originalFilename = picture.fileName }
                    PHAssetCreationRequest.creationRequestForAsset()
                        .addResourceWithType(PHAssetResourceTypePhoto, NSURL.fileURLWithPath(picture.path), options)
                }
            }) { saved, _ -> dispatch_async(dispatch_get_main_queue()) { callback(saved) } }
        }
    }
}

@Composable
actual fun rememberAppVersion(): String = remember { NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "" }
