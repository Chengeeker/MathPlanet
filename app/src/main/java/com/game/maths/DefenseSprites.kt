package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.min

@Composable
private fun portraitClock(key: Any, animate: Boolean): androidx.compose.runtime.LongState {
    val clock = remember(key, animate) { mutableLongStateOf(0L) }
    if (animate) LaunchedEffect(key) {
        val start = withFrameMillis { it }
        while (true) {
            clock.longValue = withFrameMillis { it } - start
            kotlinx.coroutines.delay(30L)
        }
    }
    return clock
}

@Composable
internal fun PlantPortrait(type: DefensePlant, modifier: Modifier = Modifier, animate: Boolean = false) {
    val clock = portraitClock(type, animate)
    Canvas(modifier.semantics { contentDescription = type.title }) {
        val time = clock.longValue
        val cycle = time % 3600L
        val action = if (animate && cycle in 1150L..1550L) (1550L - cycle) / 400f else 0f
        val bite = if (type == DefensePlant.CHOMPER && action > 0f) 1f - action else 0f
        val mature = !animate || cycle >= 1600L
        val scared = type == DefensePlant.SCAREDY && cycle in 1700L..2699L
        val demo = animate && type == DefensePlant.CACTUS
        val stretch = if (demo) (min(cycle - 800L, 2400L - cycle).toFloat() / CACTUS_STRETCH_MS)
            .coerceIn(0f, 1f) else 0f
        val base = if (demo) center.copy(y = size.height * .63f) else center
        drawPlantGlyph(type, base, size.minDimension * (if (demo) .34f else .427f), bite, action,
            (time / 16).toInt(), mature = mature, scared = scared, stretch = stretch)
    }
}

@Composable
internal fun ZombiePortrait(type: ZombieKind, modifier: Modifier = Modifier, animate: Boolean = false) {
    val clock = portraitClock(type, animate)
    Canvas(modifier.semantics { contentDescription = type.title }) {
        val time = clock.longValue
        val shape = type.shape
        val hop = if (type == ZombieKind.POGO) pogoLift(time) else 0f
        val space = if (type == ZombieKind.POGO && animate) .4f else 0f
        val r = .94f * min(size.width / (2f * shape.width), size.height / (shape.top + shape.bottom + space))
        val y = center.y + r * ((shape.top - shape.bottom + space) * .5f - hop * space)
        drawZombieArt(type, Offset(center.x, y), r, time = time, lift = hop)
    }
}
