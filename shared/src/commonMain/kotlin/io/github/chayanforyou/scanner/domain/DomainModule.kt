package io.github.chayanforyou.scanner.domain

import io.github.chayanforyou.scanner.domain.usecase.CopyCards
import io.github.chayanforyou.scanner.domain.usecase.CopyPages
import io.github.chayanforyou.scanner.domain.usecase.EditPage
import io.github.chayanforyou.scanner.domain.usecase.ExportDocument
import io.github.chayanforyou.scanner.domain.usecase.ExportText
import io.github.chayanforyou.scanner.domain.usecase.FinishDrafts
import io.github.chayanforyou.scanner.domain.usecase.ImportImages
import io.github.chayanforyou.scanner.domain.usecase.MakeCollage
import io.github.chayanforyou.scanner.domain.usecase.MergeDocuments
import io.github.chayanforyou.scanner.domain.usecase.PageImports
import io.github.chayanforyou.scanner.domain.usecase.ReadPageText
import io.github.chayanforyou.scanner.domain.usecase.RenderPage
import io.github.chayanforyou.scanner.domain.usecase.RenderPreview
import io.github.chayanforyou.scanner.domain.usecase.ReplacePage
import io.github.chayanforyou.scanner.domain.usecase.SaveLongImage
import io.github.chayanforyou.scanner.engine.phoneLanguageTags
import org.koin.dsl.module

val domainModule = module {
    factory { RenderPage(get(), get(), get()) }
    single { EditPage(get(), get()) }
    single { FinishDrafts(get(), get(), get()) }
    factory { ReplacePage(get()) }
    single { RenderPreview(get(), get(), get()) }
    factory { ReadPageText(get(), get(), ::phoneLanguageTags) }
    factory { ExportText(get(), get()) }
    factory { ExportDocument(get(), get(), get(), get(), get()) }
    factory { SaveLongImage(get(), get(), get(), get()) }
    factory { ImportImages(get(), get(), get(), get(), get(), get(), get(), get()) }
    factory { CopyCards(get(), get(), get(), get(), get()) }
    factory { MakeCollage(get(), get(), get(), get(), get(), get()) }
    factory { CopyPages(get(), get(), get(), get()) }
    factory { MergeDocuments(get(), get()) }
    single { PageImports(get(), get(), get(), get(), get()) }
}
