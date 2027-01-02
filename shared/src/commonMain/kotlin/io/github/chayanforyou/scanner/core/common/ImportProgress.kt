package io.github.chayanforyou.scanner.core.common

data class ImportProgress(val done: Int, val total: Int) {
    val finished: Boolean get() = done == total
}
