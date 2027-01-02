package io.github.chayanforyou.scanner.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.chayanforyou.scanner.domain.model.AppSettings
import io.github.chayanforyou.scanner.domain.model.Ink
import io.github.chayanforyou.scanner.domain.model.PhotoSize
import io.github.chayanforyou.scanner.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

internal const val SETTINGS_FILE = "settings.preferences_pb"

/**
 * Blocks for its few values on purpose: the first frame needs the saved ones, and a change must be on disk
 * before the app can be killed.
 */
class DataStoreSettingsRepository(private val store: DataStore<Preferences>) : SettingsRepository {
    private val _settings = MutableStateFlow(runBlocking { store.data.first() }.asTexts().toSettings())
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    override fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        if (next == _settings.value) return
        _settings.value = next
        runBlocking { store.edit { it.put(next) } }
    }
}

private fun Preferences.asTexts(): Map<String, String> = asMap().entries.associate { (key, value) -> key.name to value.toString() }

private fun MutablePreferences.put(settings: AppSettings) = settings.asTexts().forEach { (name, text) -> this[stringPreferencesKey(name)] = text }

private fun AppSettings.asTexts(): Map<String, String> = mapOf(
    "defaultFilter" to defaultFilter.name,
    "pageSize" to pageSize.name,
    "quality" to quality.name,
    "saveFolder" to saveFolder.orEmpty(),
    "autoCrop" to autoCrop.toString(),
    "gridLayout" to gridLayout.toString(),
    "sort" to sort.name,
    "autoCapture" to autoCapture.toString(),
    "cameraGrid" to cameraGrid.toString(),
    "cameraSound" to cameraSound.toString(),
    "photoSize" to photoSize?.toString().orEmpty(),
    "flash" to flash.name,
    "captureMode" to captureMode.name,
    "bookSpread" to bookSpread.name,
    "borderHabit" to borderHabit.name,
    "pageGrid" to pageGrid.toString(),
    "collageLayout" to collageLayout.name,
    "brush" to brush.asText(),
    "signaturePen" to signaturePen.asText(),
    "smartEraseSize" to smartEraseSize.toString(),
    "eraserSize" to eraserSize.toString(),
    "textLanguages" to textLanguages.asNames(),
    "seenGuides" to seenGuides.asNames(),
    "recentShareApps" to recentShareApps.joinToString(" "),
)

private fun Map<String, String>.toSettings(): AppSettings {
    val base = AppSettings()
    return AppSettings(
        defaultFilter = this["defaultFilter"].asEnum(base.defaultFilter),
        pageSize = this["pageSize"].asEnum(base.pageSize),
        quality = this["quality"].asEnum(base.quality),
        saveFolder = this["saveFolder"]?.ifEmpty { null },
        autoCrop = this["autoCrop"].asBoolean(base.autoCrop),
        gridLayout = this["gridLayout"].asBoolean(base.gridLayout),
        sort = this["sort"].asEnum(base.sort),
        autoCapture = this["autoCapture"].asBoolean(base.autoCapture),
        cameraGrid = this["cameraGrid"].asBoolean(base.cameraGrid),
        cameraSound = this["cameraSound"].asBoolean(base.cameraSound),
        photoSize = this["photoSize"]?.let(PhotoSize::parse),
        flash = this["flash"].asEnum(base.flash),
        captureMode = this["captureMode"].asEnum(base.captureMode),
        bookSpread = this["bookSpread"].asEnum(base.bookSpread),
        borderHabit = this["borderHabit"].asEnum(base.borderHabit),
        pageGrid = this["pageGrid"].asBoolean(base.pageGrid),
        collageLayout = this["collageLayout"].asEnum(base.collageLayout),
        brush = this["brush"].asInk(),
        signaturePen = this["signaturePen"].asInk(),
        smartEraseSize = this["smartEraseSize"]?.toFloatOrNull() ?: base.smartEraseSize,
        eraserSize = this["eraserSize"]?.toFloatOrNull() ?: base.eraserSize,
        textLanguages = this["textLanguages"].asEnums(),
        seenGuides = this["seenGuides"].asEnums(),
        recentShareApps = this["recentShareApps"].orEmpty().split(' ').filter(String::isNotEmpty),
    )
}

private fun String?.asBoolean(default: Boolean): Boolean = this?.toBooleanStrictOrNull() ?: default

private fun Ink?.asText(): String = if (this == null) "" else "$color $opacity $size"

private fun String?.asInk(): Ink? {
    val (color, opacity, size) = orEmpty().split(' ').takeIf { it.size == 3 } ?: return null
    return Ink(color.toIntOrNull() ?: return null, opacity.toFloatOrNull() ?: return null, size.toFloatOrNull() ?: return null)
}

private fun Set<Enum<*>>.asNames(): String = joinToString(" ") { it.name }

private inline fun <reified T : Enum<T>> String?.asEnums(): Set<T> {
    val names = orEmpty().split(' ')
    return enumValues<T>().filter { it.name in names }.toSet()
}

private inline fun <reified T : Enum<T>> String?.asEnum(default: T): T =
    enumValues<T>().firstOrNull { it.name == this } ?: default
