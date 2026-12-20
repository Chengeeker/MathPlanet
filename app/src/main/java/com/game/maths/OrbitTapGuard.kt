package com.game.maths

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * One finger can hit two different controls when the first tap replaces the panel.
 * Compare screen coordinates across the activity and the separate Compose dialog
 * windows. Repeated taps on an unchanged keypad, deck or field stay instantaneous.
 */
internal class OrbitTapGuard {
    private var layer: Any? = null
    private var x = 0f
    private var y = 0f
    private var last = 0L

    fun block(target: Any, time: Long, xDp: Float, yDp: Float): Boolean {
        val dx = xDp - x
        val dy = yDp - y
        val repeated = layer != null && layer != target && time - last in 0L..450L &&
            dx * dx + dy * dy <= 28f * 28f
        if (!repeated) {
            x = xDp
            y = yDp
            layer = target
        }
        // A third rapid press must not slip through a blocked second press.
        last = time
        return repeated
    }

    fun released(time: Long) {
        last = maxOf(last, time)
    }
}

private class OrbitTouchOrigin(var coordinates: LayoutCoordinates? = null)

@Composable
internal fun Modifier.orbitTapBoundary(guard: OrbitTapGuard, layer: () -> Any): Modifier {
    val currentLayer by rememberUpdatedState(layer)
    val origin = remember { OrbitTouchOrigin() }
    return onGloballyPositioned { origin.coordinates = it }.pointerInput(guard) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val position = origin.coordinates?.takeIf { it.isAttached }?.localToScreen(down.position)
            val block = position != null && position.isSpecified && position.x.isFinite() && position.y.isFinite() &&
                guard.block(currentLayer(), down.uptimeMillis, position.x / density, position.y / density)
            if (block) down.consume()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                // A second finger on a sibling button must not be able to change
                // the shop, stage or target while the first finger is still down.
                event.changes.forEach { if (block || it.id != down.id) it.consume() }
                val held = event.changes.any { it.pressed }
                if (!held) guard.released(event.changes.first().uptimeMillis)
            } while (held)
        }
    }
}

// Read at pointer down. These panels can change after an animation while the same
// board and the same game instance are still on screen.
internal fun OrbitGame.touchPage(): Any = when (this) {
    is EstateGame -> Triple(phase, inspection, active)
    is BeaconGame -> Triple(battle.live, towerCell to tower?.level, sale to guide)
    is PetGame -> Triple(scene, book, confirming to captured)
    is TribeGame -> Triple(page, decision, when (page) {
        TribePage.HOME -> Triple(cell, recipe, island.site(cell))
        TribePage.TRAIN -> trainee to island.rank(trainee)
        else -> Unit
    })
    is SiegeGame -> album
    is ChessGame -> choosing
    else -> Unit
}
