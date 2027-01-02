package io.github.chayanforyou.scanner.feature.collage

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val collageModule = module {
    viewModel { p -> CollageViewModel(p.get(), get(), get(), get()) }
}
