package io.github.chayanforyou.scanner.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.ClipEntry
import coil3.ComponentRegistry

/** Status bar icon colour. The scan workspace is dark even when the system theme is light. */
@Composable
expect fun LightStatusBarIcons(light: Boolean)

class PermissionAccess(val granted: Boolean, val refused: Boolean, val request: () -> Unit, val openSettings: () -> Unit)

/** Access to all photos, or to those the user allows. */
@Composable
expect fun rememberPhotoAccess(): PermissionAccess

/** [apps] are other apps that can hand over a file; iOS does not tell which there are. */
class FilePicker(val browse: () -> Unit, val apps: List<FileApp>)

class FileApp(val name: String, val icon: Painter, val open: () -> Unit)

/** Picks PDF and image files; nothing is reported when the user cancels. */
@Composable
expect fun rememberFilePicker(onPicked: (List<String>) -> Unit): FilePicker

/** Lets the image loader show the addresses of the photo library. */
expect fun ComponentRegistry.Builder.addPhotoLibrary()

/** Returns a launcher for the system photo picker, which needs no photo access; nothing is reported when the user cancels. */
@Composable
expect fun rememberImagePicker(onPicked: (List<String>) -> Unit): () -> Unit

@Composable
expect fun rememberFileSharer(): (paths: List<String>, mimeType: String) -> Unit

/** [name] says what the app does with the files, such as "Chats" of Messenger. */
class ShareTarget(val name: String, val appName: String, val packageName: String, val icon: Painter, val send: (paths: List<String>) -> Unit)

/** Apps that take such files: null while they are looked up, none on iOS, which does not tell which there are. */
@Composable
expect fun rememberShareTargets(mimeType: String, severalFiles: Boolean): List<ShareTarget>?

@Composable
expect fun rememberTextSharer(): (text: String) -> Unit

expect fun plainTextClip(text: String): ClipEntry

class Picture(val path: String, val fileName: String)

/** Puts copies among the photos of the device. */
@Composable
expect fun rememberGallerySaver(onResult: (saved: Boolean) -> Unit): (List<Picture>) -> Unit

/** [usual] says where files go without a chosen folder, [chosen] is the name of that folder. */
class SaveFolder(val usual: String, val chosen: String?, val choose: () -> Unit)

/** Lets the user choose the folder for [rememberLocalSaver]. [folder] is the address of the present one. Null on iOS, which asks for a place each time. */
@Composable
expect fun rememberSaveFolder(folder: String?, onChosen: (folder: String) -> Unit): SaveFolder?

/**
 * Puts copies in [folder]. Without one they go to a folder of the app among the downloads, or where the user chooses on systems
 * that have no such place. Nothing is reported when cancelled.
 */
@Composable
expect fun rememberLocalSaver(folder: String?, onResult: (saved: Boolean) -> Unit): (paths: List<String>, mimeType: String) -> Unit

/** Lets the user choose where to keep copies. [onResult] gets null when cancelled. */
@Composable
expect fun rememberFileSaver(onResult: (saved: Boolean?) -> Unit): (paths: List<String>, mimeType: String) -> Unit

@Composable
expect fun rememberAppVersion(): String
