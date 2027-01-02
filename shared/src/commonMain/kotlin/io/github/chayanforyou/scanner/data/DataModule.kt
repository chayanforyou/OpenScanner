package io.github.chayanforyou.scanner.data

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room3.RoomDatabase
import io.github.chayanforyou.scanner.core.common.formatNewDocumentTitle
import io.github.chayanforyou.scanner.core.ui.MakeMarkFills
import io.github.chayanforyou.scanner.core.ui.MatchLetters
import io.github.chayanforyou.scanner.data.db.AppDatabase
import io.github.chayanforyou.scanner.data.db.open
import io.github.chayanforyou.scanner.domain.engine.MarkPainter
import io.github.chayanforyou.scanner.domain.engine.SheetPainter
import io.github.chayanforyou.scanner.domain.repository.AppClock
import io.github.chayanforyou.scanner.domain.repository.DocumentRepository
import io.github.chayanforyou.scanner.domain.repository.FolderRepository
import io.github.chayanforyou.scanner.domain.repository.IdGenerator
import io.github.chayanforyou.scanner.domain.repository.ImageStore
import io.github.chayanforyou.scanner.domain.repository.SettingsRepository
import io.github.chayanforyou.scanner.domain.repository.SignatureRepository
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.SYSTEM
import org.koin.core.module.Module
import org.koin.dsl.module

expect val platformDataModule: Module

@OptIn(ExperimentalUuidApi::class)
internal object UuidGenerator : IdGenerator {
    override fun newId(): String = Uuid.random().toHexString()
}

internal object SystemClock : AppClock {
    override fun now(): Long = Clock.System.now().toEpochMilliseconds()
    override fun newDocumentTitle(name: String): String = formatNewDocumentTitle(now(), name)
}

val dataModule = module {
    includes(platformDataModule)
    single<CoroutineDispatcher> { Dispatchers.IO }
    single<IdGenerator> { UuidGenerator }
    single<AppClock> { SystemClock }
    single { get<RoomDatabase.Builder<AppDatabase>>().open(get()) }
    single { get<AppDatabase>().documentDao() }
    single { get<AppDatabase>().folderDao() }
    single { get<AppDatabase>().settingDao() }
    single { FileImageStore(get(), FileSystem.SYSTEM, get()) }
    single<ImageStore> { get<FileImageStore>() }
    single<DocumentRepository> { RoomDocumentRepository(get(), get(), get(), get(), get()) }
    single<FolderRepository> { RoomFolderRepository(get(), get(), get()) }
    single<SignatureRepository> { RoomSignatureRepository(get()) }
    single<MarkPainter> { ComposeMarkPainter(get(), get(), get(), get()) }
    single { MakeMarkFills(get(), get()) }
    single { MatchLetters(get(), get()) }
    single<SheetPainter> { ComposeSheetPainter(get(), get()) }
    single {
        PreferenceDataStoreFactory.createWithPath(ReplaceFileCorruptionHandler { emptyPreferences() }) { get<StorageRoots>().files.toPath() / SETTINGS_FILE }
    }
    single<SettingsRepository> { DataStoreSettingsRepository(get()) }
}
