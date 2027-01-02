package io.github.chayanforyou.scanner.domain.usecase

import io.github.chayanforyou.scanner.domain.engine.ScanEngine
import io.github.chayanforyou.scanner.domain.engine.SheetPainter
import io.github.chayanforyou.scanner.domain.model.CardKind
import io.github.chayanforyou.scanner.domain.model.CardSide
import io.github.chayanforyou.scanner.domain.model.PageEdits
import io.github.chayanforyou.scanner.domain.model.ScanFilter
import io.github.chayanforyou.scanner.domain.pdf.readJpegInfo
import io.github.chayanforyou.scanner.domain.repository.IdGenerator
import io.github.chayanforyou.scanner.domain.repository.ImageImporter
import io.github.chayanforyou.scanner.domain.repository.ImageStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

private const val CARD_SIDE = 1800

/** Puts all sides of a card on one A4 sheet. */
class CopyCards(
    private val importer: ImageImporter,
    private val engine: ScanEngine,
    private val images: ImageStore,
    private val painter: SheetPainter,
    private val ids: IdGenerator,
) {
    private fun newPath(name: String) = images.previewPath("${name}_${ids.newId()}.jpg")

    /** Finds the card in a photo. The side keeps an upright copy of the photo. */
    suspend fun findCard(photo: String, card: CardKind): CardSide = withContext(Dispatchers.IO) {
        val upright = newPath("side")
        try {
            importer.import(photo, upright)
            val aspect = readJpegInfo(images.read(upright)).aspectRatio
            CardSide(upright, card.cut(engine.detectPage(upright).takeIf { it.found }?.quad, aspect))
        } catch (e: Throwable) {
            images.delete(upright)
            throw e
        }
    }

    /** Returns the image of the sheet. */
    suspend fun drawSheet(sides: List<CardSide>, card: CardKind, filter: ScanFilter): String {
        val cards = sides.map { newPath("card") }
        try {
            sides.zip(cards) { side, path -> engine.render(side.photo, path, PageEdits(quad = side.quad, quarterTurns = side.quarterTurns, filter = filter), CARD_SIDE, 95) }
            return newPath("sheet").also { sheet -> painter.paintSheet(sheet, card.placed(sides).zip(cards) { place, path -> place.copy(path = path) }) }
        } finally {
            cards.forEach(images::delete)
        }
    }
}
