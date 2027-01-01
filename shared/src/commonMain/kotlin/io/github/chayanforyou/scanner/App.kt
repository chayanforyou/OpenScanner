package io.github.chayanforyou.scanner

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import io.github.chayanforyou.scanner.core.ui.AppTheme
import io.github.chayanforyou.scanner.core.ui.addPhotoLibrary
import io.github.chayanforyou.scanner.core.ui.enumArgument
import io.github.chayanforyou.scanner.domain.model.ExportFormat
import io.github.chayanforyou.scanner.domain.model.ExportQuality
import io.github.chayanforyou.scanner.domain.usecase.PageImports
import io.github.chayanforyou.scanner.feature.camera.CameraEvent
import io.github.chayanforyou.scanner.feature.camera.CameraScreen
import io.github.chayanforyou.scanner.feature.camera.CameraViewModel
import io.github.chayanforyou.scanner.feature.camera.ScanMode
import io.github.chayanforyou.scanner.feature.camera.ScanTarget
import io.github.chayanforyou.scanner.feature.collage.CollageScreen
import io.github.chayanforyou.scanner.feature.crop.CropScreen
import io.github.chayanforyou.scanner.feature.documents.DocumentsEvent
import io.github.chayanforyou.scanner.feature.documents.DocumentsScreen
import io.github.chayanforyou.scanner.feature.documents.DocumentsViewModel
import io.github.chayanforyou.scanner.feature.documents.MergeScreen
import io.github.chayanforyou.scanner.feature.enhance.EnhanceEvent
import io.github.chayanforyou.scanner.feature.enhance.EnhanceScreen
import io.github.chayanforyou.scanner.feature.enhance.EnhanceViewModel
import io.github.chayanforyou.scanner.feature.export.ExportScreen
import io.github.chayanforyou.scanner.feature.export.LongImageScreen
import io.github.chayanforyou.scanner.feature.export.PdfSettingsScreen
import io.github.chayanforyou.scanner.feature.export.PdfShareScreen
import io.github.chayanforyou.scanner.feature.export.ShareSheet
import io.github.chayanforyou.scanner.feature.guide.SplashScreen
import io.github.chayanforyou.scanner.feature.importing.ImportFilesScreen
import io.github.chayanforyou.scanner.feature.importing.SelectPhotoScreen
import io.github.chayanforyou.scanner.feature.markup.MarkupScreen
import io.github.chayanforyou.scanner.feature.markup.MarkupTool
import io.github.chayanforyou.scanner.feature.pdftools.ExtractScreen
import io.github.chayanforyou.scanner.feature.pdftools.PdfTool
import io.github.chayanforyou.scanner.feature.pdftools.PdfToolsScreen
import io.github.chayanforyou.scanner.feature.pdftools.PickDocumentScreen
import io.github.chayanforyou.scanner.feature.settings.SettingsScreen
import io.github.chayanforyou.scanner.feature.text.TextScreen
import io.github.chayanforyou.scanner.feature.viewer.DocumentScreen
import io.github.chayanforyou.scanner.feature.viewer.PageEditScreen
import io.github.chayanforyou.scanner.feature.viewer.PageScreen
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private const val NEW_PAGES = "newPages"
private const val PICKED_FILES = "pickedFiles"

private val enumArguments = mapOf(enumArgument<ScanMode>(), enumArgument<MarkupTool>(), enumArgument<ExportFormat>(), enumArgument<PdfTool>())

@Serializable
private data object HomeRoute

@Serializable
private data class FolderRoute(val folderId: String)

@Serializable
private data class CameraRoute(
    val intoDocument: String? = null,
    val folderId: String? = null,
    val replacesPage: String? = null,
    val mode: ScanMode = ScanMode.Document,
    /** The screen below keeps the pages it shows and only gets the new ones. */
    val returnsPages: Boolean = false,
) {
    val makesDocument: Boolean get() = intoDocument == null && !returnsPages
}

/** [returnsFiles] when the screen below wants the files itself, instead of a document made from them. */
@Serializable
private data class SelectPhotoRoute(val returnsFiles: Boolean = false)

@Serializable
private data class ImportFilesRoute(val returnsFiles: Boolean = false)

@Serializable
private data class CropRoute(val pageId: String, val afterImport: Boolean = false)

/** [scanMode], [folderId] and [addsToDocument] lead back to the camera the pages came from. */
@Serializable
private data class EnhanceRoute(
    val documentId: String,
    val pageIds: List<String>,
    val afterImport: Boolean,
    val fromCamera: Boolean = false,
    val scanMode: ScanMode = ScanMode.Document,
    val folderId: String? = null,
    val addsToDocument: Boolean = false,
) {
    /** What the pages are reviewed for. */
    val mode: ScanMode get() = scanMode.takeIf { it.checksBorders } ?: ScanMode.Document

    val camera: CameraRoute get() = CameraRoute(documentId.takeIf { addsToDocument }, folderId, mode = scanMode)
}

@Serializable
private data class DocumentRoute(val documentId: String, val asGrid: Boolean = false)

@Serializable
private data class MergeRoute(val documentIds: List<String>, val folderId: String?)

@Serializable
private data class PageRoute(val documentId: String, val index: Int)

@Serializable
private data class PageEditRoute(val documentId: String, val index: Int)

@Serializable
private data class MarkupRoute(val documentId: String, val tool: MarkupTool, val pageId: String? = null, val endsInDocument: Boolean = false)

@Serializable
private data class CollageRoute(val documentId: String)

@Serializable
private data class ExportRoute(val documentId: String, val format: ExportFormat = ExportFormat.Pdf, val compressed: Boolean = false)

/** Without [pageIds] all pages are read. [endsInDocument] when the pages are new and their document has not been shown yet. */
@Serializable
private data class TextRoute(
    val documentId: String,
    val pageIds: List<String> = emptyList(),
    val asWord: Boolean = false,
    val endsInDocument: Boolean = false,
)

@Serializable
private data class PdfShareRoute(val documentId: String)

@Serializable
private data object PdfSettingsRoute

@Serializable
private data class LongImageRoute(val documentId: String)

@Serializable
private data object PdfToolsRoute

@Serializable
private data class PickDocumentRoute(val tool: PdfTool)

@Serializable
private data class ExtractRoute(val documentId: String)

/** Hands on what an import screen above this one picked, once. */
@Composable
private fun NavBackStackEntry.OnFilesPicked(action: (List<String>) -> Unit) {
    val picked by savedStateHandle.getStateFlow(PICKED_FILES, emptyList<String>()).collectAsStateWithLifecycle()
    LaunchedEffect(picked) {
        if (picked.isNotEmpty()) {
            savedStateHandle[PICKED_FILES] = emptyList<String>()
            action(picked)
        }
    }
}

private const val SPLASH_FADE_MILLIS = 200
private const val SCREEN_SLIDE_MILLIS = 250
private const val SCREEN_FADE_MILLIS = 150
private const val SCREEN_SLIDE_PART = 10

@Composable
fun App() {
    setSingletonImageLoaderFactory { context -> ImageLoader.Builder(context).components { addPhotoLibrary() }.build() }
    AppTheme {
        var splashing by rememberSaveable { mutableStateOf(true) }
        Crossfade(splashing, Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), tween(SPLASH_FADE_MILLIS)) {
            if (it) SplashScreen { splashing = false } else MainScreens()
        }
    }
}

@Composable
private fun MainScreens() {
    val nav = rememberNavController()

    // A second tap during a transition would otherwise navigate twice, or pop one screen too many.
    fun NavBackStackEntry.once(action: () -> Unit) {
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) action()
    }

    // Results can arrive while the entry is not resumed, for example under a system dialog.
    fun back(entry: NavBackStackEntry) {
        if (nav.currentBackStackEntry?.id == entry.id) nav.popBackStack()
    }

    /** Pages added from an open document return to it instead of stacking a second copy. */
    fun showDocument(id: String) {
        if (nav.currentBackStackEntry != null && !nav.popBackStack(DocumentRoute(id), inclusive = false)) nav.navigate(DocumentRoute(id))
    }

    val pageImports = koinInject<PageImports>()
    val scope = rememberCoroutineScope()
    var opening by remember { mutableStateOf(false) }
    var sharedDocument by rememberSaveable { mutableStateOf<String?>(null) }

    fun openImport(files: List<String>, folderId: String?, closesCamera: Boolean, onSinglePhoto: () -> Unit) {
        if (opening) return
        opening = true
        scope.launch {
            try {
                val import = pageImports.start(files, folderId) ?: return@launch onSinglePhoto()
                nav.popBackStack()
                if (closesCamera) nav.popBackStack()
                nav.navigate(DocumentRoute(import.documentId, import.asGrid))
            } finally {
                opening = false
            }
        }
    }

    /** Several files or a PDF for a new document open as its pages at once; the screen below handles all else. */
    fun returnFiles(entry: NavBackStackEntry, files: List<String>, returnsFiles: Boolean) {
        val below = nav.previousBackStackEntry ?: return
        val folder = if (below.destination.hasRoute<FolderRoute>()) below.toRoute<FolderRoute>() else null
        val camera = if (below.destination.hasRoute<CameraRoute>()) below.toRoute<CameraRoute>() else null
        val opensPages = !returnsFiles && (folder != null || camera?.makesDocument == true || below.destination.hasRoute<HomeRoute>())
        fun handDown() {
            below.savedStateHandle[PICKED_FILES] = files
            back(entry)
        }
        if (opensPages) openImport(files, folder?.folderId ?: camera?.folderId, closesCamera = camera != null, onSinglePhoto = ::handDown)
        else handDown()
    }

    fun NavBackStackEntry.importImages(returnsFiles: Boolean = false) = once { nav.navigate(SelectPhotoRoute(returnsFiles)) }
    fun NavBackStackEntry.importFiles(returnsFiles: Boolean = false) = once { nav.navigate(ImportFilesRoute(returnsFiles)) }

    NavHost(
        nav, HomeRoute, Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        enterTransition = { slideInHorizontally(tween(SCREEN_SLIDE_MILLIS)) { it / SCREEN_SLIDE_PART } + fadeIn(tween(SCREEN_FADE_MILLIS)) },
        exitTransition = { slideOutHorizontally(tween(SCREEN_SLIDE_MILLIS)) { -it / SCREEN_SLIDE_PART } },
        popEnterTransition = { slideInHorizontally(tween(SCREEN_SLIDE_MILLIS)) { -it / SCREEN_SLIDE_PART } },
        popExitTransition = { slideOutHorizontally(tween(SCREEN_SLIDE_MILLIS)) { it / SCREEN_SLIDE_PART } + fadeOut(tween(SCREEN_FADE_MILLIS)) },
    ) {
        composable<HomeRoute> { entry ->
            val viewModel = koinViewModel<DocumentsViewModel> { parametersOf(null) }
            entry.OnFilesPicked { viewModel.send(DocumentsEvent.ImagesPicked(it)) }
            DocumentsScreen(
                viewModel,
                onOpenDocument = { entry.once { nav.navigate(DocumentRoute(it)) } },
                onOpenFolder = { entry.once { nav.navigate(FolderRoute(it)) } },
                onOpenCamera = { entry.once { nav.navigate(CameraRoute(mode = it)) } },
                onImportImages = { entry.importImages() },
                onImportFiles = { entry.importFiles() },
                onReviewPages = { documentId, pageIds -> nav.navigate(EnhanceRoute(documentId, pageIds, afterImport = true)) },
                onExportDocument = { entry.once { sharedDocument = it } },
                onPdfTools = { entry.once { nav.navigate(PdfToolsRoute) } },
                onPdfTool = { entry.once { nav.navigate(PickDocumentRoute(it)) } },
                onMergeDocuments = { entry.once { nav.navigate(MergeRoute(it, folderId = null)) } },
                onBack = null,
                settings = { SettingsScreen(koinViewModel(), Modifier.padding(bottom = it.calculateBottomPadding())) },
            )
        }
        composable<FolderRoute> { entry ->
            val route = entry.toRoute<FolderRoute>()
            val viewModel = koinViewModel<DocumentsViewModel> { parametersOf(route.folderId) }
            entry.OnFilesPicked { viewModel.send(DocumentsEvent.ImagesPicked(it)) }
            DocumentsScreen(
                viewModel,
                onOpenDocument = { entry.once { nav.navigate(DocumentRoute(it)) } },
                onOpenFolder = {},
                onOpenCamera = { entry.once { nav.navigate(CameraRoute(folderId = route.folderId, mode = it)) } },
                onImportImages = { entry.importImages() },
                onImportFiles = { entry.importFiles() },
                onReviewPages = { documentId, pageIds -> nav.navigate(EnhanceRoute(documentId, pageIds, afterImport = true)) },
                onExportDocument = {},
                onPdfTools = { entry.once { nav.navigate(PdfToolsRoute) } },
                onPdfTool = { entry.once { nav.navigate(PickDocumentRoute(it)) } },
                onMergeDocuments = { entry.once { nav.navigate(MergeRoute(it, route.folderId)) } },
                onBack = { back(entry) },
            )
        }
        composable<CameraRoute>(enumArguments) { entry ->
            val route = entry.toRoute<CameraRoute>()
            val viewModel = koinViewModel<CameraViewModel> {
                parametersOf(ScanTarget(route.intoDocument, route.folderId, route.replacesPage, route.mode))
            }
            entry.OnFilesPicked { viewModel.send(CameraEvent.ImagesPicked(it)) }
            fun returnPages(pageIds: List<String>) {
                nav.previousBackStackEntry?.savedStateHandle?.set(NEW_PAGES, pageIds)
                back(entry)
            }
            CameraScreen(
                viewModel,
                onImportImages = entry::importImages,
                onImportFiles = entry::importFiles,
                onReviewPages = { (documentId, pageIds, mode, addsWatermark) ->
                    fun markup(tool: MarkupTool) = MarkupRoute(documentId, tool, pageIds.singleOrNull(), endsInDocument = true)
                    val next: Any? = when {
                        addsWatermark -> markup(MarkupTool.Watermark)
                        mode == ScanMode.Erase -> markup(MarkupTool.Erase)
                        mode == ScanMode.IdCards -> null
                        else -> EnhanceRoute(documentId, pageIds, afterImport = true, fromCamera = true, mode, route.folderId, addsToDocument = route.intoDocument != null)
                    }
                    when {
                        route.returnsPages -> returnPages(pageIds)
                        next != null -> nav.navigate(next) { popUpTo<CameraRoute> { inclusive = true } }
                        else -> {
                            back(entry)
                            showDocument(documentId)
                        }
                    }
                },
                onBack = { back(entry) },
            )
        }
        composable<SelectPhotoRoute> { entry ->
            val returnsFiles = entry.toRoute<SelectPhotoRoute>().returnsFiles
            SelectPhotoScreen(koinViewModel(), onImport = { returnFiles(entry, it, returnsFiles) }, onBack = { back(entry) })
        }
        composable<ImportFilesRoute> { entry ->
            val returnsFiles = entry.toRoute<ImportFilesRoute>().returnsFiles
            entry.OnFilesPicked { returnFiles(entry, it, returnsFiles) }
            ImportFilesScreen(onPicked = { returnFiles(entry, it, returnsFiles) }, onOpenPhotos = { entry.importImages(returnsFiles) }, onBack = { back(entry) })
        }
        composable<CropRoute> { entry ->
            val route = entry.toRoute<CropRoute>()
            CropScreen(
                koinViewModel { parametersOf(route.pageId) },
                afterImport = route.afterImport,
                onSaved = { back(entry) },
                onBack = { back(entry) },
            )
        }
        composable<EnhanceRoute>(enumArguments) { entry ->
            val route = entry.toRoute<EnhanceRoute>()
            val viewModel = koinViewModel<EnhanceViewModel> { parametersOf(route.documentId, route.pageIds) }
            val newPages by entry.savedStateHandle.getStateFlow(NEW_PAGES, emptyList<String>()).collectAsStateWithLifecycle()
            LaunchedEffect(newPages) { viewModel.includePages(newPages) }
            entry.OnFilesPicked { viewModel.send(EnhanceEvent.ImagesPicked(it)) }
            EnhanceScreen(
                viewModel,
                afterImport = route.afterImport,
                fromCamera = route.fromCamera,
                mode = route.mode,
                onAdd = { entry.once { nav.navigate(CameraRoute(route.documentId, returnsPages = true)) } },
                onImportImages = { entry.importImages() },
                onRetake = { entry.once { nav.navigate(CameraRoute(route.documentId, replacesPage = it, mode = route.mode, returnsPages = true)) } },
                onCrop = { entry.once { nav.navigate(CropRoute(it, route.afterImport)) } },
                onExtractText = { entry.once { nav.navigate(TextRoute(route.documentId, listOf(it))) } },
                onSign = { entry.once { nav.navigate(MarkupRoute(route.documentId, MarkupTool.Sign, it)) } },
                onSaved = { pageIds ->
                    // Text that is not wanted after all leads back to the pages it was read from.
                    if (route.mode != ScanMode.Text) back(entry)
                    when {
                        route.mode.readsText -> nav.navigate(TextRoute(route.documentId, pageIds, route.mode == ScanMode.Word, endsInDocument = true))
                        route.mode == ScanMode.Sign -> nav.navigate(MarkupRoute(route.documentId, MarkupTool.Sign, pageIds.singleOrNull(), endsInDocument = true))
                        route.afterImport -> showDocument(route.documentId)
                    }
                },
                onDiscarded = {
                    back(entry)
                    if (route.fromCamera) nav.navigate(route.camera)
                },
                onBack = { back(entry) },
            )
        }
        composable<DocumentRoute> { entry ->
            val (documentId, asGrid) = entry.toRoute<DocumentRoute>()
            DocumentScreen(
                koinViewModel { parametersOf(documentId) },
                startsAsGrid = asGrid,
                onOpenPage = { entry.once { nav.navigate(PageRoute(documentId, it)) } },
                onEdit = { entry.once { nav.navigate(PageEditRoute(documentId, index = 0)) } },
                onAddPages = { entry.once { nav.navigate(CameraRoute(intoDocument = documentId)) } },
                onToWord = { entry.once { nav.navigate(TextRoute(documentId, asWord = true)) } },
                onExtractText = { entry.once { nav.navigate(TextRoute(documentId)) } },
                onCollage = { entry.once { nav.navigate(CollageRoute(documentId)) } },
                onCompress = { entry.once { nav.navigate(ExportRoute(documentId, compressed = true)) } },
                onMerge = { entry.once { nav.navigate(MergeRoute(listOf(documentId), folderId = null)) } },
                onSign = { entry.once { nav.navigate(MarkupRoute(documentId, MarkupTool.Sign)) } },
                onShare = { entry.once { sharedDocument = documentId } },
                onBack = { back(entry) },
            )
        }
        composable<MergeRoute> { entry ->
            val route = entry.toRoute<MergeRoute>()
            MergeScreen(
                koinViewModel { parametersOf(route.documentIds, route.folderId) },
                onMerged = { nav.navigate(DocumentRoute(it)) { popUpTo<MergeRoute> { inclusive = true } } },
                onBack = { back(entry) },
            )
        }
        composable<PageRoute> { entry ->
            val route = entry.toRoute<PageRoute>()
            PageScreen(
                koinViewModel { parametersOf(route.documentId) },
                startIndex = route.index,
                onEdit = { entry.once { nav.navigate(PageEditRoute(route.documentId, it)) } },
                onToWord = { entry.once { nav.navigate(TextRoute(route.documentId, listOf(it), asWord = true)) } },
                onShare = { entry.once { sharedDocument = route.documentId } },
                onBack = { back(entry) },
            )
        }
        composable<PageEditRoute> { entry ->
            val route = entry.toRoute<PageEditRoute>()
            PageEditScreen(
                koinViewModel { parametersOf(route.documentId) },
                startIndex = route.index,
                onRetake = { entry.once { nav.navigate(CameraRoute(route.documentId, replacesPage = it, returnsPages = true)) } },
                onCrop = { entry.once { nav.navigate(CropRoute(it)) } },
                onFilter = { entry.once { nav.navigate(EnhanceRoute(route.documentId, listOf(it), afterImport = false)) } },
                onMarkup = { pageId, tool -> entry.once { nav.navigate(MarkupRoute(route.documentId, tool, pageId)) } },
                onCollage = { entry.once { nav.navigate(CollageRoute(route.documentId)) } },
                onShare = { entry.once { sharedDocument = route.documentId } },
                onClose = { back(entry) },
            )
        }
        composable<MarkupRoute>(enumArguments) { entry ->
            val route = entry.toRoute<MarkupRoute>()
            MarkupScreen(
                koinViewModel { parametersOf(route.documentId, route.tool, route.pageId) },
                onClose = {
                    back(entry)
                    if (route.endsInDocument) showDocument(route.documentId)
                },
            )
        }
        composable<TextRoute> { entry ->
            val route = entry.toRoute<TextRoute>()
            TextScreen(
                koinViewModel { parametersOf(route.documentId, route.pageIds) },
                route.asWord,
                newScan = route.endsInDocument && !route.asWord,
                onSaved = {
                    back(entry)
                    if (route.endsInDocument) {
                        nav.popBackStack<EnhanceRoute>(inclusive = true)
                        showDocument(route.documentId)
                    }
                },
                onClose = {
                    back(entry)
                    if (route.endsInDocument && route.asWord) showDocument(route.documentId)
                },
            )
        }
        composable<CollageRoute> { entry ->
            CollageScreen(
                koinViewModel { parametersOf(entry.toRoute<CollageRoute>().documentId) },
                onSaved = { nav.navigate(DocumentRoute(it)) { popUpTo<CollageRoute> { inclusive = true } } },
                onBack = { back(entry) },
            )
        }
        composable<ExportRoute>(enumArguments) { entry ->
            val route = entry.toRoute<ExportRoute>()
            ExportScreen(
                koinViewModel { parametersOf(route.documentId, route.format, ExportQuality.Small.takeIf { route.compressed }) }, onBack = { back(entry) },
            )
        }
        composable<PdfShareRoute> { entry ->
            PdfShareScreen(
                koinViewModel { parametersOf(entry.toRoute<PdfShareRoute>().documentId, ExportFormat.Pdf, null) },
                onPreferences = { entry.once { nav.navigate(PdfSettingsRoute) } },
                onBack = { back(entry) },
            )
        }
        composable<PdfSettingsRoute> { entry -> PdfSettingsScreen(koinViewModel(), onBack = { back(entry) }) }
        composable<LongImageRoute> { entry ->
            LongImageScreen(
                koinViewModel { parametersOf(entry.toRoute<LongImageRoute>().documentId, ExportFormat.LongImage, null) },
                onSaved = { nav.navigate(DocumentRoute(it)) { popUpTo<LongImageRoute> { inclusive = true } } },
                onBack = { back(entry) },
            )
        }
        composable<PdfToolsRoute> { entry ->
            PdfToolsScreen(onOpen = { entry.once { nav.navigate(PickDocumentRoute(it)) } }, onBack = { back(entry) })
        }
        composable<PickDocumentRoute>(enumArguments) { entry ->
            val tool = entry.toRoute<PickDocumentRoute>().tool
            PickDocumentScreen(
                tool, koinInject(), onBack = { back(entry) },
                onPicked = { documentId ->
                    entry.once {
                        nav.navigate(
                            when (tool) {
                                PdfTool.ToImages -> ExportRoute(documentId, ExportFormat.Jpeg)
                                PdfTool.ToLongImage -> ExportRoute(documentId, ExportFormat.LongImage)
                                PdfTool.Compress -> ExportRoute(documentId, compressed = true)
                                PdfTool.Sign -> MarkupRoute(documentId, MarkupTool.Sign)
                                PdfTool.Watermark -> MarkupRoute(documentId, MarkupTool.Watermark)
                                PdfTool.Merge -> MergeRoute(listOf(documentId), folderId = null)
                                PdfTool.Extract -> ExtractRoute(documentId)
                                PdfTool.Reorder -> DocumentRoute(documentId, asGrid = true)
                            },
                        )
                    }
                },
            )
        }
        composable<ExtractRoute> { entry ->
            ExtractScreen(
                koinViewModel { parametersOf(entry.toRoute<ExtractRoute>().documentId) },
                onExtracted = { nav.navigate(DocumentRoute(it)) { popUpTo<ExtractRoute> { inclusive = true } } },
                onBack = { back(entry) },
            )
        }
    }
    sharedDocument?.let { documentId ->
        // Without an owner of its own the view model would outlive the sheet and show old pages the next time.
        val owner = remember { object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() } }
        DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
        ShareSheet(
            koinViewModel(viewModelStoreOwner = owner) { parametersOf(documentId, ExportFormat.Pdf, null) },
            onSharePdf = { nav.navigate(PdfShareRoute(documentId)) },
            onShareWord = { nav.navigate(TextRoute(documentId, asWord = true)) },
            onShareLongImage = { nav.navigate(LongImageRoute(documentId)) },
            onDismiss = { sharedDocument = null },
        )
    }
}
