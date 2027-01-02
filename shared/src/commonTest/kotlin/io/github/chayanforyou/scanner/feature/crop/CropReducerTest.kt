package io.github.chayanforyou.scanner.feature.crop

import io.github.chayanforyou.scanner.domain.model.NormPoint
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.model.PageEdits
import io.github.chayanforyou.scanner.domain.model.Quad
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class CropReducerTest {
    private val page = Page("1", "d", 0, "", "", "", 1, 1, PageEdits())
    private val state = reduceCrop(CropState(), CropEvent.Loaded(page))
    private val inner = Quad(NormPoint(.1f, .1f), NormPoint(.9f, .1f), NormPoint(.9f, .9f), NormPoint(.1f, .9f))

    @Test
    fun impossibleShapeIsIgnored() {
        val good = reduceCrop(state, CropEvent.QuadChanged(inner))
        assertEquals(good, reduceCrop(good, CropEvent.QuadChanged(inner.withCorner(0, NormPoint(1f, 1f)))))
    }

    @Test
    fun fourTurnsAreNoChange() {
        val turned = reduceCrop(state, CropEvent.Turned(-1))
        assertEquals(3, turned.item?.turns)
        assertEquals(true, turned.item?.changed)
        assertEquals(false, reduceCrop(turned, CropEvent.Turned(1)).item?.changed)
    }

    @Test
    fun failedDetectionKeepsTheOutline() {
        val adjusted = reduceCrop(state, CropEvent.QuadChanged(inner))
        val done = reduceCrop(reduceCrop(adjusted, CropEvent.Detect), CropEvent.Detected(null))
        assertEquals(inner, done.item?.quad)
        assertFalse(done.detecting)
    }

    @Test
    fun detectionReplacesTheOutline() =
        assertEquals(inner, reduceCrop(state, CropEvent.Detected(inner)).item?.quad)
}
