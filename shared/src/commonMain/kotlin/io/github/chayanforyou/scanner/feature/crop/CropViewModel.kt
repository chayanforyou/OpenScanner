package io.github.chayanforyou.scanner.feature.crop

import androidx.lifecycle.viewModelScope
import io.github.chayanforyou.scanner.core.common.MviViewModel
import io.github.chayanforyou.scanner.core.common.attempt
import io.github.chayanforyou.scanner.domain.engine.ScanEngine
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.model.Quad
import io.github.chayanforyou.scanner.domain.repository.DocumentRepository
import io.github.chayanforyou.scanner.domain.usecase.EditPage
import kotlinx.coroutines.launch

/** [quad] is always in the coordinates of the untouched original; [turns] is applied on top. */
data class CropItem(val page: Page, val quad: Quad, val turns: Int) {
    val changed: Boolean get() = quad != page.edits.quad || turns != page.edits.quarterTurns
}

data class CropState(
    val item: CropItem? = null,
    val detecting: Boolean = false,
    val saving: Boolean = false,
) {
    fun updateItem(change: (CropItem) -> CropItem) = copy(item = item?.let(change))
}

sealed interface CropEvent {
    data class Loaded(val page: Page) : CropEvent
    data class QuadChanged(val quad: Quad) : CropEvent
    data class Turned(val quarterTurns: Int) : CropEvent
    data object WholeImage : CropEvent
    data object Detect : CropEvent
    data class Detected(val quad: Quad?) : CropEvent
    data object Save : CropEvent
    data object SaveFailed : CropEvent
}

data object CropSaved

internal fun reduceCrop(state: CropState, event: CropEvent): CropState = when (event) {
    is CropEvent.Loaded -> state.copy(item = event.page.let { CropItem(it, it.edits.quad, it.edits.quarterTurns) })
    // A crossed or collapsed shape cannot be flattened, so the handle simply stops there.
    is CropEvent.QuadChanged -> if (event.quad.isValid) state.updateItem { it.copy(quad = event.quad) } else state
    is CropEvent.Turned -> state.updateItem { it.copy(turns = (it.turns + event.quarterTurns).mod(4)) }
    CropEvent.WholeImage -> state.updateItem { it.copy(quad = Quad.Full) }
    CropEvent.Detect -> state.copy(detecting = true)
    is CropEvent.Detected -> state.copy(detecting = false).updateItem { it.copy(quad = event.quad ?: it.quad) }
    CropEvent.Save -> state.copy(saving = true)
    CropEvent.SaveFailed -> state.copy(saving = false)
}

class CropViewModel(
    pageId: String,
    private val documents: DocumentRepository,
    private val engine: ScanEngine,
    private val editPage: EditPage,
) : MviViewModel<CropState, CropEvent, CropSaved>(CropState(), ::reduceCrop) {
    init {
        viewModelScope.launch {
            documents.page(pageId)?.let { send(CropEvent.Loaded(it)) }
        }
    }

    override fun handle(event: CropEvent) {
        when (event) {
            CropEvent.Detect -> detect()
            CropEvent.Save -> save()
            else -> Unit
        }
    }

    private fun detect() {
        val photo = current.item?.page?.originalPath ?: return send(CropEvent.Detected(null))
        viewModelScope.launch {
            val found = attempt({ engine.detectPage(photo) }) { null }
            send(CropEvent.Detected(found?.quad?.takeIf { found.found }))
            if (found?.found != true) tell("No page edges found. Drag the corners instead.")
        }
    }

    private fun save() {
        launchOrTell("The crop could not be saved. Check free storage and try again.", { send(CropEvent.SaveFailed) }) {
            current.item?.takeIf { it.changed }?.let { item ->
                editPage(item.page.id) { it.copy(quad = item.quad, quarterTurns = item.turns) }
            }
            emit(CropSaved)
        }
    }
}
