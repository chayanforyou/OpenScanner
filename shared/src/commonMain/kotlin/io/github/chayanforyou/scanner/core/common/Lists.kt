package io.github.chayanforyou.scanner.core.common

/** Takes [item] out and puts it where [onto] was. */
fun <T> List<T>.moved(item: T, onto: T): List<T> = toMutableList().apply { add(this@moved.indexOf(onto), removeAt(indexOf(item))) }

/** Adds [item], or takes it out if it is there. */
fun <T> Set<T>.toggled(item: T): Set<T> = if (item in this) this - item else this + item
