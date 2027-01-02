package io.github.chayanforyou.scanner.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import io.github.chayanforyou.scanner.domain.model.AppSettings
import io.github.chayanforyou.scanner.domain.model.BookSpread
import io.github.chayanforyou.scanner.domain.model.CaptureMode
import io.github.chayanforyou.scanner.domain.model.CollageLayout
import io.github.chayanforyou.scanner.domain.model.FlashMode
import io.github.chayanforyou.scanner.domain.model.Ink
import io.github.chayanforyou.scanner.domain.model.PhotoSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.MutableStateFlow

class DataStoreSettingsRepositoryTest {
    private class MemoryStore : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) = transform(data.value).also { data.value = it }
    }

    @Test
    fun choicesOutliveTheApp() {
        val store = MemoryStore()
        val chosen = AppSettings(
            autoCapture = true, cameraGrid = true, cameraSound = false, photoSize = PhotoSize(3264, 2448),
            flash = FlashMode.Auto, captureMode = CaptureMode.Batch, bookSpread = BookSpread.Single,
            pageGrid = true, collageLayout = CollageLayout.Six, brush = Ink(-16711936, 0.5f, 0.3f), signaturePen = Ink(-16777216, 1f, 0.12f),
            smartEraseSize = 0.9f, eraserSize = 0.1f, saveFolder = "content://documents/tree/primary%3AScans",
        )
        DataStoreSettingsRepository(store).update { chosen }
        assertEquals(chosen, DataStoreSettingsRepository(store).settings.value)
    }
}
