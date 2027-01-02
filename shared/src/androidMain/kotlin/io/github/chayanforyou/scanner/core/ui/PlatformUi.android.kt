package io.github.chayanforyou.scanner.core.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import android.view.Window
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import coil3.ComponentRegistry
import io.github.chayanforyou.scanner.core.common.APP_NAME
import io.github.chayanforyou.scanner.core.common.attempt
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_IMAGES = 50

internal tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

private class BarIcons(var light: Boolean)

/** One for each theme on screen. The newest decides, and closing it gives the one below its colour back. */
private val barIconsOnScreen = mutableListOf<BarIcons>()

private fun showBarIcons(window: Window) {
    val light = barIconsOnScreen.lastOrNull()?.light ?: return
    WindowCompat.getInsetsController(window, window.decorView).apply {
        isAppearanceLightStatusBars = !light
        isAppearanceLightNavigationBars = !light
    }
}

@Composable
actual fun LightStatusBarIcons(light: Boolean) {
    val window = LocalView.current.context.activity()?.window ?: return
    val icons = remember { BarIcons(light) }
    DisposableEffect(window) {
        barIconsOnScreen += icons
        onDispose {
            barIconsOnScreen -= icons
            showBarIcons(window)
        }
    }
    SideEffect {
        icons.light = light
        showBarIcons(window)
    }
}

/** Any one of [permissions] is enough: Android 14 grants a different one when the user allows only some photos. */
@Composable
internal fun rememberPermissionAccess(permissions: List<String>): PermissionAccess {
    val context = LocalContext.current
    fun isGranted() = permissions.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    var granted by remember { mutableStateOf(isGranted()) }
    var refused by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = isGranted()
        refused = !granted
    }
    LifecycleResumeEffect(Unit) {
        granted = isGranted()
        onPauseOrDispose {}
    }
    return PermissionAccess(
        granted, refused,
        request = { launcher.launch(permissions.toTypedArray()) },
        openSettings = {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
        },
    )
}

@Composable
actual fun rememberPhotoAccess(): PermissionAccess = rememberPermissionAccess(
    when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
            listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> listOf(Manifest.permission.READ_MEDIA_IMAGES)
        else -> listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    },
)

private const val PDF = "application/pdf"

@Composable
actual fun rememberFilePicker(onPicked: (List<String>) -> Unit): FilePicker {
    val callback by rememberUpdatedState(onPicked)
    fun report(uris: List<Uri>) {
        if (uris.isNotEmpty()) callback(uris.map(Uri::toString))
    }
    val context = LocalContext.current
    val browser = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), ::report)
    val appPicker = rememberLauncherForActivityResult(PickFromApp, ::report)
    val apps = remember(context) {
        val packages = context.packageManager
        context.otherAppsFor(PickFromApp.request, flags = 0)
            .distinctBy { it.activityInfo.packageName }
            .asReversed()
            .map { found ->
                val component = ComponentName(found.activityInfo.packageName, found.activityInfo.name)
                val app = found.activityInfo.applicationInfo
                FileApp(app.loadLabel(packages).toString(), BitmapPainter(app.loadIcon(packages).toBitmap().asImageBitmap())) {
                    appPicker.launchIfPossible(component)
                }
            }
    }
    return FilePicker({ browser.launchIfPossible(arrayOf(PDF, "image/*")) }, apps)
}

private fun Context.otherAppsFor(request: Intent, flags: Int): List<ResolveInfo> =
    packageManager.queryIntentActivities(request, flags).filter { it.activityInfo.exported && it.activityInfo.packageName != packageName }

private fun <T> ActivityResultLauncher<T>.launchIfPossible(input: T) = openIfPossible { launch(input) }

private inline fun openIfPossible(open: () -> Unit) {
    try {
        open()
    } catch (_: ActivityNotFoundException) {
        // The app was removed or disabled since the list was made.
    } catch (_: SecurityException) {
        // The app does not let others open this activity.
    }
}

private object PickFromApp : ActivityResultContract<ComponentName, List<Uri>>() {
    val request: Intent get() = Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType(PDF)

    override fun createIntent(context: Context, input: ComponentName): Intent =
        request.setComponent(input).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)

    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> {
        if (resultCode != Activity.RESULT_OK || intent == null) return emptyList()
        val several = intent.clipData?.let { clip -> (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri } }
        return several?.takeIf { it.isNotEmpty() } ?: listOfNotNull(intent.data)
    }
}

// The image loader reads content addresses itself.
actual fun ComponentRegistry.Builder.addPhotoLibrary() = Unit

@Composable
actual fun rememberImagePicker(onPicked: (List<String>) -> Unit): () -> Unit {
    val callback by rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_IMAGES)) { uris ->
        if (uris.isNotEmpty()) callback(uris.map(Uri::toString))
    }
    return remember(launcher) {
        { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    }
}

private fun sendIntent(mimeType: String, severalFiles: Boolean) =
    Intent(if (severalFiles) Intent.ACTION_SEND_MULTIPLE else Intent.ACTION_SEND).setType(mimeType)

private fun Context.sendFiles(paths: List<String>, mimeType: String): Intent {
    val uris = ArrayList(paths.map { FileProvider.getUriForFile(this, "$packageName.files", File(it)) })
    val send = sendIntent(mimeType, severalFiles = uris.size > 1)
    if (uris.size == 1) send.putExtra(Intent.EXTRA_STREAM, uris.first()) else send.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // The chooser shows a preview and hands on read access only for URIs in the clip.
    send.clipData = ClipData.newUri(contentResolver, "Scan", uris.first()).apply {
        uris.drop(1).forEach { addItem(ClipData.Item(it)) }
    }
    return send
}

@Composable
actual fun rememberFileSharer(): (paths: List<String>, mimeType: String) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { paths, mimeType -> context.startActivity(Intent.createChooser(context.sendFiles(paths, mimeType), null)) }
    }
}

@Composable
actual fun rememberShareTargets(mimeType: String, severalFiles: Boolean): List<ShareTarget>? {
    val context = LocalContext.current
    return produceState<List<ShareTarget>?>(null, context, mimeType, severalFiles) {
        value = withContext(Dispatchers.IO) {
            val packages = context.packageManager
            context.otherAppsFor(sendIntent(mimeType, severalFiles), PackageManager.MATCH_DEFAULT_ONLY)
                .map { app ->
                    val activity = ComponentName(app.activityInfo.packageName, app.activityInfo.name)
                    ShareTarget(
                        app.loadLabel(packages).toString(), app.activityInfo.applicationInfo.loadLabel(packages).toString(), activity.packageName,
                        BitmapPainter(app.loadIcon(packages).toBitmap().asImageBitmap()),
                    ) { paths ->
                        openIfPossible { context.startActivity(context.sendFiles(paths, mimeType).setComponent(activity)) }
                    }
                }
        }
    }.value
}

@Composable
actual fun rememberTextSharer(): (text: String) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { text -> context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)) }
    }
}

actual fun plainTextClip(text: String): ClipEntry = ClipEntry(ClipData.newPlainText("Text", text))

@Composable
actual fun rememberFileSaver(onResult: (saved: Boolean?) -> Unit): (paths: List<String>, mimeType: String) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val callback by rememberUpdatedState(onResult)
    // Survives the activity being recreated while the system dialog is open.
    var pending by rememberSaveable { mutableStateOf(emptyList<String>()) }

    fun copy(target: Uri?, createChild: ((Uri, File) -> Uri?)?) {
        val files = pending.map(::File)
        if (target == null) return callback(null)
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                attempt({
                    files.forEach { file ->
                        val uri = if (createChild == null) target else createChild(target, file)
                        val out = uri?.let { context.contentResolver.openOutputStream(it, "w") }
                            ?: throw IOException("No output for ${file.name}")
                        out.use { o -> file.inputStream().use { it.copyTo(o) } }
                    }
                    true
                }) {
                    false
                }
            }
            callback(saved)
        }
    }

    val single = rememberLauncherForActivityResult(CreateFile) { copy(it, null) }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        copy(tree) { root, file -> context.createIn(root, file.name, "image/jpeg") }
    }
    return { paths, mimeType ->
        pending = paths
        try {
            if (paths.size == 1) single.launch(mimeType to File(paths.first()).name) else folder.launch(null)
        } catch (_: ActivityNotFoundException) {
            callback(false)
        }
    }
}

private fun folderOf(tree: Uri): Uri = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))

private fun Context.createIn(tree: Uri, name: String, mimeType: String): Uri? =
    DocumentsContract.createDocument(contentResolver, folderOf(tree), mimeType, name)

/** Like CreateDocument, but the MIME type can differ per launch. */
private object CreateFile : ActivityResultContract<Pair<String, String>, Uri?>() {
    override fun createIntent(context: Context, input: Pair<String, String>): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(input.first)
            .putExtra(Intent.EXTRA_TITLE, input.second)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent?.data.takeIf { resultCode == Activity.RESULT_OK }
}

@Composable
actual fun rememberGallerySaver(onResult: (saved: Boolean) -> Unit): (List<Picture>) -> Unit {
    val callback by rememberUpdatedState(onResult)
    // Before Android 10 writing to the gallery needs access to all files, so the user picks the place instead.
    val saveElsewhere = rememberFileSaver { saved -> if (saved != null) callback(saved) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return { pictures ->
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) saveElsewhere(pictures.map(Picture::path), "image/jpeg")
        else scope.launch { callback(withContext(Dispatchers.IO) { context.addToGallery(pictures) }) }
    }
}

@Composable
actual fun rememberSaveFolder(folder: String?, onChosen: (folder: String) -> Unit): SaveFolder? {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) {
            context.keepAccessTo(tree)
            onChosen(tree.toString())
        }
    }
    val name by produceState<String?>(null, context, folder) { value = folder?.let { withContext(Dispatchers.IO) { context.folderName(it.toUri()) } } }
    val usual = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) "Ask every time" else "${Environment.DIRECTORY_DOWNLOADS}/$APP_NAME"
    return SaveFolder(usual, if (folder == null) null else name ?: "Chosen folder") { openIfPossible { picker.launch(folder?.toUri()) } }
}

private const val FOLDER_ACCESS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

/** Otherwise the access ends with the process. Gives up the folder chosen before. */
private fun Context.keepAccessTo(tree: Uri) {
    contentResolver.takePersistableUriPermission(tree, FOLDER_ACCESS)
    contentResolver.persistedUriPermissions.filter { it.uri != tree }.forEach { contentResolver.releasePersistableUriPermission(it.uri, FOLDER_ACCESS) }
}

/** Null when the folder is gone. */
private fun Context.folderName(tree: Uri): String? = attempt({
    contentResolver.query(folderOf(tree), arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null }
}) { null }

@Composable
actual fun rememberLocalSaver(folder: String?, onResult: (saved: Boolean) -> Unit): (paths: List<String>, mimeType: String) -> Unit {
    val callback by rememberUpdatedState(onResult)
    // As for the gallery: before Android 10 the user picks the place instead.
    val saveElsewhere = rememberFileSaver { saved -> if (saved != null) callback(saved) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }

    fun save(write: () -> Boolean) {
        if (saving) return  // A second tap would leave a second copy.
        saving = true
        scope.launch {
            val saved = withContext(Dispatchers.IO) { write() }
            saving = false
            callback(saved)
        }
    }

    return { paths, mimeType ->
        if (folder != null) save { context.addToFolder(folder.toUri(), paths, mimeType) }
        else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) saveElsewhere(paths, mimeType)
        else save { context.addToDownloads(paths, mimeType) }
    }
}

/** Keeps all files or none. A name that is taken gets a number. */
private fun Context.addToFolder(tree: Uri, paths: List<String>, mimeType: String): Boolean {
    val added = mutableListOf<Uri>()
    return attempt({
        paths.map(::File).forEach { file ->
            val uri = createIn(tree, file.name, mimeType) ?: throw IOException("No place for ${file.name}")
            added += uri
            val out = contentResolver.openOutputStream(uri, "w") ?: throw IOException("No output for ${file.name}")
            out.use { file.inputStream().use { input -> input.copyTo(it) } }
        }
        true
    }) {
        added.forEach { attempt<Unit>({ DocumentsContract.deleteDocument(contentResolver, it) }) {} }
        false
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
private fun Context.addToGallery(pictures: List<Picture>): Boolean =
    addToMedia(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, Environment.DIRECTORY_PICTURES, "image/jpeg", pictures.map { File(it.path) to it.fileName })

@RequiresApi(Build.VERSION_CODES.Q)
private fun Context.addToDownloads(paths: List<String>, mimeType: String): Boolean =
    addToMedia(MediaStore.Downloads.EXTERNAL_CONTENT_URI, Environment.DIRECTORY_DOWNLOADS, mimeType, paths.map { path -> File(path).let { it to it.name } })

/** Needs no permission. Keeps all of [files], each with the name to give it, or none. A name that is taken gets a number. */
@RequiresApi(Build.VERSION_CODES.Q)
private fun Context.addToMedia(collection: Uri, directory: String, mimeType: String, files: List<Pair<File, String>>): Boolean {
    val added = mutableListOf<Uri>()
    return attempt({
        files.forEach { (file, name) ->
            val entry = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$directory/$APP_NAME")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(collection, entry) ?: throw IOException("No place for $name")
            added += uri
            val out = contentResolver.openOutputStream(uri, "w") ?: throw IOException("No output for $name")
            out.use { file.inputStream().use { input -> input.copyTo(it) } }
        }
        val finished = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
        added.forEach { contentResolver.update(it, finished, null, null) }
        true
    }) {
        added.forEach { contentResolver.delete(it, null, null) }
        false
    }
}

@Composable
actual fun rememberAppVersion(): String {
    val context = LocalContext.current
    return remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
}
