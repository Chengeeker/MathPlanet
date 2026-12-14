package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.sin

private val earth = Color(0xFF9C5A39)
private val clay = Color(0xFFD78F51)
private val crumb = Color(0xFFFFC479)
private val seam = Color(0xFF543530)

/** The moving ridge and the opening share the same contact point as the miner's feet. */
internal fun ZombieArt.tunnel(unit: DefenseZombieUnit) {
    val floor = ZombieShape.TOOL.bottom
    if (unit.underground) {
        // Dirt trails the digger to the right. The head of the ridge rolls with each stroke.
        val stroke = sin(phase * 2f)
        oval(seam, .54f, floor-.07f, 1.49f, .18f)
        for (i in 4 downTo 0) {
            val x = i * .53f - .28f
            val r = .52f - .076f * i
            val y = floor - r * (.44f + .19f * sin(phase * 2f - 1.2f*i))
            oval(earth, x, y, r*1.20f, r*.78f, .06f)
            oval(clay, x-.11f*r, y-.19f*r, r*.94f, r*.52f)
            arc(crumb, x, y, r*.80f, r*.55f, 209f, 51f, .064f)
        }
        line(seam, -.72f, floor-.15f, -.34f, floor-.29f-.06f*stroke, .069f)
        line(seam, -.34f, floor-.29f-.06f*stroke, -.22f, floor-.12f, .069f)
        for (i in 0..2) {
            val t = ((unit.animationMs + i * 140L) % 420L) / 420f
            val h = (.25f + .09f * i) * (4f * t * (1f-t))
            dot(if (i == 1) clay else earth, -.65f + t * 1.58f, floor-.48f-h, .086f, .043f)
        }
        return
    }

    val left = unit.emergingMs / DIGGER_EMERGE_MS.toFloat()
    val opening = (left * 3f).coerceAtMost(1f)
    oval(earth, 0f, floor-.09f, 1.10f*opening, .28f*opening, .075f*opening)
    oval(seam, 0f, floor-.09f, .89f*opening, .19f*opening)
    // Reveal the lamp, head, then body above the rim, without scaling the figure.
    scope.clipRect(-2f, -2f, 2f, floor) {
        withTransform({ translate(0f, unit.emergeDepth) }) {
            walker(drawLostGear = false)
        }
    }
    if (removed && gearLostMs > 0L) {
        val t = 1f - gearLostMs / 650f
        scope.withTransform({
            translate(-.16f - .72f*t, floor - .42f - 1.5f*t)
            rotate(108f*t, Offset.Zero)
            val shrink = .74f * (1f - t*t)
            scale(shrink, shrink, Offset.Zero)
        }) { pickaxe() }
    }
    for (side in -1..1 step 2) {
        val x = .78f*side
        oval(clay, x, floor-.04f, .41f*opening, .21f*opening, .057f*opening)
        dot(earth, x*.59f, floor+.04f, .13f*opening, .048f*opening)
        val t = 1f - left
        dot(clay, x*(.42f + 1.49f*t), floor-.21f - 4f*t*left, .126f*left, .046f*left)
    }
}
