package io.github.chayanforyou.scanner.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.MotionDurationScale

/**
 * Runs from 0 to 1 every [millis], over and over.
 * It keeps running when the device reduces motion, where an ordinary animation would stand still at its end.
 */
@Composable
fun rememberLoop(millis: Int): State<Float> = produceState(0f, millis) {
    val start = withFrameMillis { it }
    while (true) withFrameMillis { value = (it - start) % millis / millis.toFloat() }
}

/** Lets an animation run in full when the device reduces motion. For guides, where the movement is what explains. */
object FullMotion : MotionDurationScale {
    override val scaleFactor = 1f
}
