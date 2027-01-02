package io.github.chayanforyou.scanner.feature.enhance

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val enhanceModule = module {
    viewModel { p -> EnhanceViewModel(p[0], p[1], p[2], get(), get(), get(), get(), get(), get()) }
}
