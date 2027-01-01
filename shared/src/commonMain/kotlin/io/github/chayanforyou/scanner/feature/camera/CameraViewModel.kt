package io.github.chayanforyou.scanner.feature.camera

import androidx.lifecycle.viewModelScope
import io.github.chayanforyou.scanner.core.common.ImportProgress
import io.github.chayanforyou.scanner.core.common.MviViewModel
import io.github.chayanforyou.scanner.core.common.attempt
import io.github.chayanforyou.scanner.core.common.importFailure
import io.github.chayanforyou.scanner.domain.engine.CameraFrame
import io.github.chayanforyou.scanner.domain.engine.ScanEngine
import io.github.chayanforyou.scanner.domain.engine.ScanEngineException
import io.github.chayanforyou.scanner.domain.model.AppSettings
import io.github.chayanforyou.scanner.domain.model.BorderHabit
import io.github.chayanforyou.scanner.domain.model.CardKind
import io.github.chayanforyou.scanner.domain.model.CardSide
import io.github.chayanforyou.scanner.domain.model.Quad
import io.github.chayanforyou.scanner.domain.model.ScanFilter
import io.github.chayanforyou.scanner.domain.repository.AppClock
import io.github.chayanforyou.scanner.domain.repository.IdGenerator
import io.github.chayanforyou.scanner.domain.repository.ImageImporter
import io.github.chayanforyou.scanner.domain.repository.ImageStore
import io.github.chayanforyou.scanner.domain.repository.SettingsRepository
import io.github.chayanforyou.scanner.domain.usecase.CopyCards
import io.github.chayanforyou.scanner.domain.usecase.ImportImages
import io.github.chayanforyou.scanner.domain.usecase.PhotoContent
import io.github.chayanforyou.scanner.domain.usecase.PhotoCut
import io.github.chayanforyou.scanner.domain.usecase.ReplacePage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.Serializable

enum class CaptureMode(val label: String) { Single("Single"), Batch("Batch") }

/** How many pages of a book one photo shows. */
enum class BookSpread(val label: String) { Single("Single"), Double("Double") }

/** What is photographed, and what for. */
@Serializable
enum class ScanMode(val label: String) {
    Document("Scan"), Text("Extract Text"), Word("To Word"), Sign("Sign"), Erase("Smart Erase"), IdCards("ID Cards"), Book("Book");

    /** The text of the pages is wanted, not their picture. */
    val readsText: Boolean get() = this == Text || this == Word

    /** The outline is not drawn on the live picture but shown on the photo, where it can be corrected. */
    val checksBorders: Boolean get() = readsText || this == Sign

    /** Photos that are already there serve as well as new ones. */
    val importsImages: Boolean get() = this == Document || checksBorders || this == Erase
    val importsFiles: Boolean get() = importsImages && this != Erase

    /** Documents made for one purpose are named after it. */
    val title: String? get() = label.takeIf { this == Word || this == Sign }
}

/** The outline on a photo just taken, which waits for the user's yes. */
data class PhotoBorder(val path: String, val found: Quad, val quad: Quad, val autoCrop: Boolean)

enum class FlashMode(val label: String) { On("On"), Off("Off"), Auto("Auto"), Torch("Stay On") }

/** Where scanned pages go. Without a document, a new one is made in the folder. */
data class ScanTarget(val documentId: String? = null, val folderId: String? = null, val replacesPage: String? = null, val mode: ScanMode = ScanMode.Document)

/** The sheet with all sides of a card, before it becomes a page. [plain] shows it without its filter. */
data class CardSheet(
    val title: String,
    val sides: List<CardSide>,
    val filter: ScanFilter = ScanFilter.Lighten,
    val drawn: String? = null,
    val plain: String? = null,
    val drawing: Boolean = true,
)

data class CameraState(
    val scanMode: ScanMode = ScanMode.Document,
    val card: CardKind = CardKind.IdCard,
    /** The kind of card is settled and its sides are being photographed. */
    val copyingCard: Boolean = false,
    val mode: CaptureMode = CaptureMode.Single,
    val spread: BookSpread = BookSpread.Double,
    val flash: FlashMode = FlashMode.Off,
    val settings: AppSettings = AppSettings(),
    val tracker: PageTracker = PageTracker(),
    /** The camera has started to deliver pictures. */
    val live: Boolean = false,
    val photos: List<String> = emptyList(),
    val border: PhotoBorder? = null,
    val sheet: CardSheet? = null,
    /** The side on the sheet that is photographed again. */
    val retakenSide: Int? = null,
    val capturing: Boolean = false,
    val importing: ImportProgress? = null,
) {
    val busy: Boolean get() = capturing || importing != null || border != null || showsSheet

    val showsSheet: Boolean get() = sheet != null && retakenSide == null

    /** Until the first photo the way of scanning can still be changed. */
    val choosing: Boolean get() = photos.isEmpty() && !busy && !copyingCard

    val choosingCard: Boolean get() = scanMode == ScanMode.IdCards && !copyingCard

    /** The side of the card that is photographed next. */
    val cardSide: String? get() = card.sides.getOrNull(retakenSide ?: photos.size).takeIf { copyingCard }

    /** More photos can follow, until the user says that all are taken. */
    val collects: Boolean get() = when (scanMode) {
        ScanMode.IdCards, ScanMode.Erase -> false
        ScanMode.Book -> true
        else -> mode == CaptureMode.Batch
    }

    val checksBorder: Boolean get() = scanMode.checksBorders && !collects && settings.borderHabit != BorderHabit.Later

    /** Photos were taken, and more can follow. */
    val collecting: Boolean get() = photos.isNotEmpty() && !isComplete(photos.size)

    fun isComplete(photoCount: Int): Boolean = if (scanMode == ScanMode.IdCards) photoCount >= card.sides.size else !collects
}

sealed interface CameraEvent {
    data class SettingsLoaded(val settings: AppSettings) : CameraEvent
    data class SettingsChanged(val settings: AppSettings) : CameraEvent
    data class ModeSelected(val mode: CaptureMode) : CameraEvent
    data class SpreadSelected(val spread: BookSpread) : CameraEvent
    data class ScanModeSelected(val mode: ScanMode) : CameraEvent
    data class CardSelected(val card: CardKind) : CameraEvent
    data object CardStarted : CameraEvent
    data class FlashSelected(val flash: FlashMode) : CameraEvent
    data class FrameChecked(val page: Quad?, val aspect: Float) : CameraEvent
    data object ShutterPressed : CameraEvent
    data class PhotoTaken(val path: String) : CameraEvent
    data object PhotoFailed : CameraEvent
    data class BorderFound(val path: String, val quad: Quad) : CameraEvent
    data class BorderMoved(val quad: Quad) : CameraEvent
    data class AutoCropSwitched(val on: Boolean) : CameraEvent
    data object BorderAccepted : CameraEvent
    data object PhotoRejected : CameraEvent
    data class SheetArranged(val title: String, val sides: List<CardSide>) : CameraEvent
    data class SheetDrawn(val drawn: String, val plain: String?) : CameraEvent
    data class SidesChanged(val sides: List<CardSide>) : CameraEvent
    data class SheetFilterChosen(val filter: ScanFilter) : CameraEvent
    data class SheetRenamed(val title: String) : CameraEvent
    data class SideRetaken(val index: Int) : CameraEvent
    data object RetakeCancelled : CameraEvent
    data class SheetAccepted(val addsWatermark: Boolean) : CameraEvent
    data object BatchFinished : CameraEvent
    data object BatchDiscarded : CameraEvent
    data class ImagesPicked(val uris: List<String>) : CameraEvent
    data class ImportAdvanced(val progress: ImportProgress) : CameraEvent
    data object ImportFailed : CameraEvent
}

sealed interface CameraEffect {
    data class TakePhoto(val targetPath: String) : CameraEffect
    data class ReviewPages(val documentId: String, val pageIds: List<String>, val mode: ScanMode, val addsWatermark: Boolean = false) : CameraEffect
    data class Message(val text: String) : CameraEffect
}

internal fun reduceCamera(state: CameraState, event: CameraEvent): CameraState = when (event) {
    is CameraEvent.SettingsLoaded -> state.copy(settings = event.settings)
    is CameraEvent.ModeSelected -> if (state.choosing) state.copy(mode = event.mode) else state
    is CameraEvent.SpreadSelected -> if (state.choosing) state.copy(spread = event.spread) else state
    is CameraEvent.ScanModeSelected -> if (state.choosing) state.copy(scanMode = event.mode) else state
    is CameraEvent.CardSelected -> state.copy(card = event.card)
    CameraEvent.CardStarted -> state.copy(copyingCard = true)
    is CameraEvent.FlashSelected -> state.copy(flash = event.flash)
    is CameraEvent.FrameChecked -> state.copy(tracker = state.tracker.seen(event.page, event.aspect), live = true)
    CameraEvent.ShutterPressed -> state.copy(capturing = true, tracker = state.tracker.captured())
    is CameraEvent.PhotoTaken -> if (state.checksBorder) state.copy(photos = listOf(event.path)) else state.copy(
        capturing = false,
        photos = state.photos + event.path,
        importing = if (state.isComplete(state.photos.size + 1)) ImportProgress(0, 1) else null,
    )
    CameraEvent.PhotoFailed -> state.copy(capturing = false)
    is CameraEvent.BorderFound -> state.copy(
        capturing = false, photos = listOf(event.path),
        border = PhotoBorder(event.path, event.quad, if (state.settings.autoCrop) event.quad else Quad.Full, state.settings.autoCrop),
    )
    is CameraEvent.BorderMoved -> if (event.quad.isValid) state.copy(border = state.border?.copy(quad = event.quad)) else state
    is CameraEvent.AutoCropSwitched -> state.copy(border = state.border?.run { copy(quad = if (event.on) found else Quad.Full, autoCrop = event.on) })
    CameraEvent.BorderAccepted -> state.copy(importing = ImportProgress(0, 1))
    CameraEvent.PhotoRejected -> state.copy(photos = emptyList(), border = null, capturing = false)
    is CameraEvent.SheetArranged -> state.copy(
        importing = null, retakenSide = null, photos = event.sides.map { it.photo },
        sheet = state.sheet?.copy(sides = event.sides, plain = null, drawing = true) ?: CardSheet(event.title, event.sides),
    )
    is CameraEvent.SheetDrawn -> state.copy(sheet = state.sheet?.copy(drawn = event.drawn, plain = event.plain, drawing = false))
    is CameraEvent.SidesChanged -> state.copy(sheet = state.sheet?.copy(sides = event.sides, plain = null, drawing = true))
    is CameraEvent.SheetFilterChosen -> state.copy(sheet = state.sheet?.copy(filter = event.filter, drawing = true))
    is CameraEvent.SheetRenamed -> state.copy(sheet = state.sheet?.copy(title = event.title))
    is CameraEvent.SideRetaken -> state.copy(retakenSide = event.index)
    CameraEvent.RetakeCancelled -> state.copy(retakenSide = null)
    is CameraEvent.SheetAccepted -> state.copy(importing = ImportProgress(0, 1))
    CameraEvent.BatchFinished -> state.copy(importing = ImportProgress(0, state.photos.size))
    CameraEvent.BatchDiscarded -> state.copy(photos = emptyList(), copyingCard = false, sheet = null, retakenSide = null)
    is CameraEvent.ImagesPicked -> state.copy(importing = ImportProgress(0, event.uris.size))
    is CameraEvent.ImportAdvanced -> state.copy(importing = event.progress)
    CameraEvent.ImportFailed -> state.copy(importing = null, photos = emptyList(), border = null, copyingCard = false, sheet = null, retakenSide = null)
    is CameraEvent.SettingsChanged -> state
}

class CameraViewModel(
    private val target: ScanTarget,
    private val engine: ScanEngine,
    private val importer: ImageImporter,
    private val importImages: ImportImages,
    private val copyCards: CopyCards,
    private val replacePage: ReplacePage,
    private val images: ImageStore,
    private val settings: SettingsRepository,
    private val ids: IdGenerator,
    private val clock: AppClock,
) : MviViewModel<CameraState, CameraEvent, CameraEffect>(
    CameraState(target.mode, mode = if (target.documentId == null || target.replacesPage != null) CaptureMode.Single else CaptureMode.Batch), ::reduceCamera,
) {
    private val frameCheck = Mutex()
    private var drawing: Job? = null

    init {
        settings.settings.onEach { send(CameraEvent.SettingsLoaded(it)) }.launchIn(viewModelScope)
    }

    fun pressShutter() {
        if (!current.busy && !current.choosingCard) send(CameraEvent.ShutterPressed)
    }

    /** Called on the camera's thread for every frame. Frames that arrive during a check are skipped without being read. */
    fun checkFrame(read: () -> CameraFrame) {
        if (current.busy || !frameCheck.tryLock()) return
        val frame = try {
            read()
        } catch (e: RuntimeException) {
            frameCheck.unlock()
            throw e
        }
        viewModelScope.launch {
            try {
                val page = engine.detectPage(frame).takeIf { it.found }?.quad
                send(CameraEvent.FrameChecked(page, frame.uprightAspect))
                if (current.settings.autoCapture && current.scanMode != ScanMode.IdCards && current.tracker.readyToCapture) pressShutter()
            } catch (_: ScanEngineException) {
                send(CameraEvent.FrameChecked(null, frame.uprightAspect))
            } finally {
                frameCheck.unlock()
            }
        }
    }

    override fun handle(event: CameraEvent) {
        when (event) {
            is CameraEvent.SettingsChanged -> settings.update { event.settings }
            CameraEvent.ShutterPressed -> emit(CameraEffect.TakePhoto(images.previewPath("photo_${ids.newId()}.jpg")))
            is CameraEvent.PhotoTaken -> if (current.importing != null) importPhotos() else if (current.checksBorder) findBorder(event.path)
            CameraEvent.BorderAccepted -> importPhotos()
            is CameraEvent.SheetArranged, is CameraEvent.SidesChanged, is CameraEvent.SheetFilterChosen -> drawSheet()
            is CameraEvent.SheetAccepted -> importSheet(event.addsWatermark)
            CameraEvent.PhotoFailed -> emit(CameraEffect.Message("The photo could not be taken"))
            CameraEvent.BatchFinished -> importPhotos()
            is CameraEvent.ImagesPicked -> viewModelScope.launch { import(event.uris, current.pageContent, title = current.scanMode.title?.let(clock::newDocumentTitle)) }
            else -> Unit
        }
    }

    private val CameraState.pageContent get() = if (scanMode == ScanMode.Erase) PhotoContent.AsItIs else PhotoContent.Page

    private fun findBorder(photo: String) {
        viewModelScope.launch {
            val upright = images.previewPath("photo_${ids.newId()}.jpg")
            attempt({
                importer.import("file://$photo", upright)
                send(CameraEvent.BorderFound(upright, engine.detectPage(upright).quad))
                images.delete(photo)
            }) {
                images.delete(upright)
                retake()
                emit(CameraEffect.Message("The photo could not be read. Try again."))
            }
        }
    }

    fun retake() {
        deletePhotos()
        send(CameraEvent.PhotoRejected)
    }

    fun discardBatch() {
        deletePhotos()
        send(CameraEvent.BatchDiscarded)
    }

    private fun importPhotos() {
        val photos = current.photos.map { "file://$it" }
        viewModelScope.launch {
            when {
                current.scanMode == ScanMode.IdCards -> arrangeCard(photos)
                current.scanMode == ScanMode.Book && current.spread == BookSpread.Double -> import(photos, PhotoContent.OpenBook)
                else -> import(photos, current.pageContent, current.border?.quad, current.scanMode.title?.let(clock::newDocumentTitle), asDrafts = current.scanMode != ScanMode.Erase)
            }
        }
    }

    private suspend fun arrangeCard(photos: List<String>) {
        val (card, sheet, retaken) = Triple(current.card, current.sheet, current.retakenSide)
        attempt({
            val sides = if (sheet != null && retaken != null) sheet.sides.mapIndexed { i, side -> if (i == retaken) copyCards.findCard(photos.last(), card) else side }
            else photos.map { copyCards.findCard(it, card) }
            val used = sides.map { it.photo }
            val unused = current.photos - used.toSet()
            send(CameraEvent.SheetArranged(clock.newDocumentTitle(card.label), sides))
            unused.forEach(images::delete)
        }) {
            emit(CameraEffect.Message("The card could not be copied. Try again."))
            if (sheet != null) send(CameraEvent.SheetArranged(sheet.title, sheet.sides)) else giveUp()
        }
    }

    private fun drawSheet() {
        val sheet = current.sheet ?: return
        val card = current.card
        drawing?.cancel()
        drawing = viewModelScope.launch {
            attempt({
                val drawn = copyCards.drawSheet(sheet.sides, card, sheet.filter)
                send(CameraEvent.SheetDrawn(drawn, sheet.plain))
                sheet.drawn?.let(images::delete)
                if (sheet.plain == null) send(CameraEvent.SheetDrawn(drawn, copyCards.drawSheet(sheet.sides, card, ScanFilter.Original)))
            }) { emit(CameraEffect.Message("The sheet could not be drawn")) }
        }
    }

    private fun importSheet(addsWatermark: Boolean) {
        viewModelScope.launch {
            drawing?.join()
            val sheet = current.sheet
            val drawn = sheet?.drawn
            if (drawn == null) send(CameraEvent.ImportFailed)
            else import(listOf("file://$drawn"), PhotoContent.AsItIs, title = sheet.title, addsWatermark = addsWatermark)
        }
    }

    private suspend fun import(sources: List<String>, content: PhotoContent, quad: Quad? = null, title: String? = null, addsWatermark: Boolean = false, asDrafts: Boolean = false) {
        val cut = PhotoCut(quad, filter = ScanFilter.Original.takeIf { current.scanMode == ScanMode.Text })
        val result = importImages(sources, target.documentId, target.folderId, content, cut, title, asDrafts) { done, total -> send(CameraEvent.ImportAdvanced(ImportProgress(done, total))) }
        if (result.failed > 0) emit(CameraEffect.Message(importFailure(result.failed, result.total)))
        val documentId = result.documentId
        if (documentId != null && result.pageIds.isNotEmpty()) {
            target.replacesPage?.let { replacePage(documentId, it, result.pageIds) }
            emit(CameraEffect.ReviewPages(documentId, result.pageIds, current.scanMode, addsWatermark))
        } else {
            giveUp()
        }
    }

    private fun giveUp() {
        deletePhotos()
        send(CameraEvent.ImportFailed)
    }

    private fun deletePhotos() {
        drawing?.cancel()
        current.photos.forEach(images::delete)
        current.sheet?.run { listOfNotNull(drawn, plain).forEach(images::delete) }
    }

    override fun onCleared() = deletePhotos()
}
