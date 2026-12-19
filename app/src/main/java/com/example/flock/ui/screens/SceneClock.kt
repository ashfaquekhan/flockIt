package com.example.flock.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * v137: drawn on a layer of its own: when it changes, only it is drawn again. Without it every drawing of the page shares the page's one
 * layer, so a fan turning or a handle under the finger drew every chart of the page again, each frame.
 */
fun Modifier.ownLayer(): Modifier = graphicsLayer()

/**
 * v137: the seconds that move a drawing. It stands still while the drawing is scrolled off the screen (as the birds' window since v68).
 * [mod] goes on the drawing: it tells the clock whether it is seen, and gives it its own layer.
 */
class SceneClock {
    /** seconds; read it while drawing, not while composing */
    var t by mutableFloatStateOf(0f)
    var seen by mutableStateOf(true)
    val mod: Modifier = Modifier.onGloballyPositioned { seen = it.boundsInWindow().height > 1f }.ownLayer()
}

@Composable
fun rememberSceneClock(on: Boolean = true): SceneClock {
    val c = remember { SceneClock() }
    val seen = c.seen
    if (on && seen) LaunchedEffect(Unit) { while (true) withFrameNanos { c.t = (it / 1_000_000L % 600_000L) / 1000f } }
    return c
}
