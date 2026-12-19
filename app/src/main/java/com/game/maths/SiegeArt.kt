package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import com.game.maths.SiegeCard.*
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal val SiegeAzure = Color(0xFF4DB9EE)
internal val SiegeCoral = Color(0xFFFF7863)

@Composable
internal fun SiegeEmblem(modifier: Modifier) {
    Canvas(modifier) {
        drawSiegeTower(center, size.minDimension * .94f, false, 0, 0f)
    }
}

internal fun DrawScope.drawSiegeCard(
    card: SiegeCard, at: Offset, diameter: Float, foe: Boolean = false,
    stride: Float = 0f, action: Float = 0f, roll: Float = 0f, windup: Float = 0f, flinch: Float = 0f
) {
    val s = diameter * .01f
    withTransform({
        translate(at.x, at.y)
        scale(if (foe) -s else s, s, Offset.Zero)
    }) { SiegePainter(this, foe, stride, action, roll, windup, flinch).render(card) }
}

internal fun DrawScope.drawSiegeTower(
    at: Offset, diameter: Float, foe: Boolean, damage: Int, kick: Float,
    flutter: Float = 0f, elevation: Float = 0f, impact: Float = 0f
) {
    val s = diameter * .01f
    withTransform({
        translate(at.x, at.y)
        scale(if (foe) -s else s, s, Offset.Zero)
    }) { SiegePainter(this, foe, flutter, kick, hurt = impact).tower(damage, elevation) }
}

/** Each side carries a banner in its own colour, but individual silhouettes,
 * equipment, projectiles and movement distinguish the roles without relying on hue. */
private class SiegePainter(
    scope: DrawScope, foe: Boolean, private val step: Float, private val kick: Float,
    private val roll: Float = 0f, private val draw: Float = 0f, private val hurt: Float = 0f
) : GardenArt(scope) {
    private val side = if (foe) SiegeCoral else SiegeAzure
    private val deep = if (foe) Color(0xFFB23850) else Color(0xFF315EAC)
    private val steel = Color(0xFF7F96B3)
    private val tin = Color(0xFFE3F0EC)
    private val bark = Color(0xFF754035)
    private val wood = Color(0xFFC77B43)
    private val sun = Color(0xFFFF9A28)
    private val orange = Color(0xFFFF7627)
    private val fire = Color(0xFFE6462D)
    private val plum = Color(0xFF7948AD)
    private val iris = Color(0xFFB394FF)
    private val mint = Color(0xFF5CDBAD)
    private val leaf = Color(0xFF378E65)
    private val ice = Color(0xFF8FF1FC)
    private val teal = Color(0xFF3C9FB5)

    private fun rivets(a: Float, b: Float, y: Float) {
        dot(ink, a, y, 2.2f)
        dot(ink, b, y, 2.2f)
    }

    private fun jewel(x: Float, y: Float, r: Float, color: Color = gold) {
        poly(color, x, y - r, x + .75f * r, y, x, y + r, x - .75f * r, y, edge = 2.4f)
        poly(cream, x, y - .7f * r, x + .15f * r, y, x - .42f * r, y)
    }

    private fun sparkle(x: Float, y: Float, r: Float, c: Color) {
        poly(c, x, y - r, x + .2f * r, y - .22f * r, x + r * .86f, y,
            x + .2f * r, y + .2f * r, x, y + r, x - .2f * r, y + .2f * r,
            x - r * .86f, y, x - .2f * r, y - .2f * r)
    }

    private fun wheel(x: Float, y: Float, r: Float) {
        dot(ink, x, y, r)
        dot(steel, x, y, r * .72f)
        dot(ink, x, y, r * .47f)
        val dx = cos(roll) * r * .55f
        val dy = sin(roll) * r * .55f
        line(gold, x - dx, y - dy, x + dx, y + dy, r * .24f)
        line(tin, x + dy, y - dx, x - dy, y + dx, r * .14f)
        dot(cream, x, y, r * .19f)
    }

    private fun eye(x: Float, y: Float, r: Float = 4f) {
        if (hurt > .45f) {
            line(ink, x - r, y - .27f * r, x + r, y + .18f * r, .75f * r)
        } else {
            oval(ink, x, y, r, 1.34f * r)
            dot(Color.White, x + .28f * r, y - .38f * r, .48f * r)
        }
    }

    private fun legs() {
        for (s in listOf(-1f, 1f)) {
            val stride = s * step
            val foot = s * 11f + stride * 12f + kick * s * 4f
            val sole = 37f - 7f * stride.coerceAtLeast(0f)
            val knee = 9f * s + 5f + stride * 6f
            line(ink, s * 10f, 15f, knee, 27f, 10f)
            line(ink, knee, 27f, foot, sole, 9f)
            box(deep, foot - 7f, sole - 5f, 18f, 10f, 4f, 3.4f)
            line(side, foot - 2f, sole - 1f, foot + 6f, sole - 1f, 2.3f)
        }
    }

    private fun crest(x: Float, y: Float, size: Float) {
        poly(side, x - size, y - size, x + size, y - size, x + .89f * size, y + .45f * size,
            x, y + 1.2f * size, x - .9f * size, y + .46f * size, edge = 3f)
        jewel(x, y, size * .72f)
    }

    private fun plume(x: Float, y: Float) {
        val bend = -4f * step + 8f * hurt
        poly(side, x - 1f, y + 4f, x - 15f, y - 13f, x - 29f, y - 8f + bend,
            x - 18f, y - 3f + bend, x - 21f, y + 5f + bend, x - 7f, y + 11f, edge = 3.1f)
        dot(gold, x, y + 3f, 5f, 2.6f)
    }

    private fun dartDog() {
        val wag = 9f * step - 8f * kick
        poly(gold, -20f, 15f, -41f, 7f + wag, -46f, -7f + wag, -35f, -4f + wag,
            -29f, 3f, -20f, 2f, edge = 3.3f)
        box(deep, -37f, 22f, 68f, 10f, 5f, 4f)
        wheel(-22f, 34f, 10f)
        wheel(19f, 34f, 10f)
        oval(side, -9f, 11f, 23f, 15f, 4f)
        poly(wood, 8f, -19f, 20f, -38f, 26f, -17f, edge = 4f)
        oval(gold, 9f, -7f, 25f, 21f, 4f)
        scope.withTransform({ rotate(24f * step + 32f * kick - 16f * hurt, Offset(-11f, -17f)) }) {
            oval(bark, -12f, -5f, 10f, 17f, 3.5f)
        }
        oval(cream, 25f + 3f * kick, 1f, 14f, 10f, 3f)
        dot(ink, 36f + 3f * kick, -3f, 5.5f)
        eye(16f, -11f)
        poly(side, -14f, -20f, -6f, -31f, 12f, -32f, 28f, -25f, 33f, -18f, edge = 3f)
        val toe = 11f + 9f * step + 8f * kick
        line(ink, 4f, 11f, toe, 23f, 10f)
        line(gold, 4f, 11f, toe, 23f, 5f)
        box(cream, toe - 6f, 18f, 14f, 8f, 4f, 2.5f)
        box(side, -10f, 9f, 30f, 8f, 4f, 3f)
        jewel(5f, 16f, 6f)
    }

    private fun kettle() {
        legs()
        box(deep, -26f, -4f, 50f, 35f, 9f, 4f)
        poly(orange, -15f, 25f, -13f, 9f, -6f, 13f, 0f, 1f, 10f, 16f, 5f, 25f, edge = 3.2f)
        poly(gold, -10f, 23f, -5f, 15f, 0f, 19f, 3f, 24f)
        box(side, -27f, -29f, 52f, 30f, 12f, 4f)
        plume(0f, -28f)
        box(ink, -13f, -17f, 35f, 13f, 6f)
        for (i in 0..2) line(gold, -5f + i * 10f, -13f, -5f + i * 10f, -8f, 3.4f)
        val hand = -27f - 6f * step
        box(steel, hand - 7f, -4f + 5f * step, 17f, 20f, 6f, 3.5f)
        dot(tin, hand, 1f + 5f * step, 3.6f)
        val x = 25f + kick * 10f - draw * 4f - hurt * 6f
        scope.withTransform({ rotate(6f * step - 19f * kick + 12f * hurt, Offset(x, 10f)) }) {
            poly(tin, x - 13f, -3f, x + 15f, -7f, x + 15f, 20f, x + 3f, 33f,
                x - 12f, 25f, edge = 4f)
            crest(x + 2f, 11f, 10f)
            if (hurt > 0f) sparkle(x + 11f, 7f, hurt * 13f, Color.White)
        }
    }

    private fun archer() {
        legs()
        for (i in 0..2) {
            val x = -38f + 7f * i
            val y = -14f - i * 6f
            line(ink, x + 13f, 18f, x, y, 4f)
            poly(leaf, x, y + 5f, x - 5f, y, x - 3f, y - 8f, x + 4f, y - 4f, edge = 2f)
        }
        oval(leaf, -6f, 14f, 21f, 18f, 3.5f)
        oval(leaf, -4f, -7f, 25f, 25f, 4f)
        oval(cream, 2f, -5f, 20f, 16f, 3.3f)
        eye(-4f, -5f)
        eye(12f, -5f)
        plume(-6f, -29f)
        box(side, -24f, 7f, 36f, 10f, 4f, 2.7f)
        val x = 20f + kick * 5f + draw * 3f - hurt * 4f
        val half = 24f - draw * 4f
        val notch = x - 14f - 14f * draw + 10f * kick
        val belly = 18f + 3f * draw
        arc(ink, x - 5f, 6f, belly, half, -90f, 180f, 8f)
        arc(wood, x - 5f, 6f, belly, half, -90f, 180f, 4f)
        line(ink, x - 5f, 6f - half, notch, 6f, 2f)
        line(ink, x - 5f, 6f + half, notch, 6f, 2f)
        if (kick == 0f) {
            line(ink, notch, 6f, notch + 34f, 6f, 4f)
            poly(gold, notch + 29f, 0f, notch + 40f, 6f, notch + 29f, 12f, edge = 2f)
        }
        line(ink, -13f, 17f, notch - 2f, 10f, 9f)
        line(leaf, -13f, 17f, notch - 2f, 10f, 5f)
        dot(cream, notch - 1f, 9f, 5f, 2.7f)
    }

    private fun bell() {
        legs()
        oval(gold, -3f, 16f, 19f, 16f, 4f)
        oval(gold, -2f, -5f, 27f, 23f, 4f)
        dot(cream, -12f, -13f, 7f)
        eye(-4f, -5f, 5f)
        eye(14f, -5f, 5f)
        arc(ink, 6f, 4f, 5f, 4f, 6f, 168f, 2.5f)
        poly(side, -22f, -17f, -11f, -32f, -2f, -42f, 14f, -34f, 19f, -18f, edge = 4f)
        dot(cream, -12f, -32f, 6.5f, 2.6f)
        box(side, -26f, 11f, 44f, 10f, 5f, 3.6f)
        jewel(-4f, 21f, 7f)
        val y = 6f - kick * 18f + 9f * draw + 4f * step
        line(ink, 16f, 19f, 32f, y, 7f)
        dot(orange, 31f, y, 11f, 3.3f)
        line(bark, 23f, y + 3f, 39f, y, 2.5f)
    }

    private fun cannon() {
        val shift = -kick * 11f + draw * 4f
        box(wood, -34f, 13f, 58f, 19f, 6f, 4f)
        oval(orange, -4f, 1f, 31f, 25f, 4f)
        for (s in listOf(-1f, 1f)) oval(sun, -5f + s * 10f, 0f, 11f, 22f, 2.8f)
        poly(leaf, -17f, -18f, -21f, -33f, -6f, -28f, 3f, -39f, 7f, -27f, 22f, -32f, 11f, -15f,
            edge = 3.3f)
        poly(steel, 3f + shift, -8f, 29f + shift, -21f, 38f + shift, 0f, 12f + shift, 11f, edge = 4f)
        oval(steel, 32f + shift, -10f, 10f, 15f, 3.5f)
        oval(ink, 36f + shift, -10f, 5f, 10f)
        if (kick > 0f) sparkle(42f + shift, -14f, kick * 15f, gold)
        wheel(-22f, 28f, 14f)
        wheel(17f, 28f, 14f)
        crest(-8f, 8f, 10f)
    }

    private fun rhino() {
        wheel(-23f, 27f, 15f)
        wheel(13f, 27f, 15f)
        box(steel, -39f, -4f, 64f, 28f, 9f, 4f)
        poly(side, -38f, 3f, -33f, -16f, -13f, -28f, 7f, -25f, 21f, -9f, 10f, 6f, edge = 4f)
        line(tin, -29f, -12f, -14f, -20f, 4f)
        poly(cream, 8f + kick * 4f, 9f, 40f + kick * 5f, -15f, 34f + kick * 5f, 12f,
            21f, 20f, edge = 4f)
        box(deep, -12f, -9f, 36f, 26f, 8f, 3.7f)
        oval(gold, 7f, 2f, 6f, 5f)
        line(ink, 0f, -4f, 17f, -8f, 4f)
        rivets(-31f, -21f, 11f)
        plume(-11f, -28f)
    }

    private fun lantern() {
        for (s in listOf(1f, -1f)) {
            poly(ice, s * 10f, 8f, s * 33f, 12f, s * 39f, 23f + 6f * step,
                s * 25f, 21f, s * 16f, 34f, edge = 3.5f)
        }
        oval(teal, 0f, 2f, 25f, 28f, 4f)
        oval(ice, 2f, 0f, 19f, 24f)
        poly(side, -31f, -15f, -17f, -25f, -10f, -27f, -2f, -42f, 8f, -27f, 19f, -23f,
            31f, -15f, edge = 3.7f)
        eye(-5f, -1f)
        eye(12f, -1f)
        sparkle(4f, 12f, 8f, Color.White)
        box(deep, -19f, 20f, 38f, 8f, 4f, 2.8f)
        jewel(4f * step, 35f, 7f, ice)
        if (kick > 0f) sparkle(33f, -5f, 12f * kick, Color.White)
    }

    private fun drummer() {
        legs()
        oval(mint, -3f, -6f, 27f, 23f, 4f)
        eye(-10f, -5f)
        eye(8f, -5f)
        arc(ink, -2f, 3f, 6f, 4f, 10f, 160f, 2.4f)
        box(cream, -27f, -29f, 48f, 15f, 6f, 3.2f)
        poly(leaf, -4f, -19f, -18f, -28f, -20f, -40f, -7f, -38f, 0f, -31f,
            14f, -39f, 10f, -26f, edge = 2.8f)
        box(deep, -19f, 10f, 50f, 23f, 6f, 3.7f)
        for (i in -1..1) line(gold, 1f + i * 13f, 14f, 8f + i * 13f, 29f, 3.5f)
        oval(cream, 6f, 10f, 25f, 7f, 3f)
        for (s in listOf(-1f, 1f)) {
            val y = -9f + 17f * kick + 3f * step * s
            line(ink, 2f + s * 27f, 20f, 4f + s * 31f, y, 5f)
            dot(side, 4f + s * 31f, y, 6f, 2.6f)
        }
    }

    private fun airship(heavy: Boolean) {
        val hull = if (heavy) plum else side
        for (s in listOf(-1f, 1f)) line(ink, s * 23f, 1f, s * 14f, 26f, 4f)
        poly(cream, -33f, -16f, -46f, -25f, -45f, -1f, -30f, -5f, edge = 3f)
        oval(hull, -1f, -12f, 36f, 24f, 4f)
        oval(if (heavy) iris else tin, -1f, -13f, 18f, 22f, 3f)
        oval(hull, 1f, -12f, 8f, 21f)
        arc(cream, 0f, -12f, 27f, 17f, 212f, 54f, 4f)
        box(deep, -23f, 17f, 44f, 18f, 7f, 4f)
        box(steel, 13f - kick * 8f, 20f, 23f, 10f, 3f, 3f)
        if (heavy) {
            for (s in listOf(1f, -1f)) poly(gold, s * 15f, 7f, s * 42f, 0f, s * 31f, 14f,
                s * 22f, 13f, s * 26f, 23f, edge = 3f)
            poly(gold, -8f, -10f, 7f, -28f, 5f, -15f, 14f, -15f, -2f, 4f, 0f, -10f, edge = 2.8f)
        }
        jewel(-6f, 25f, 7f)
        val pitch = 4f + 11f * abs(step)
        line(ink, -25f - step * 3f, 25f - pitch, -25f + step * 3f, 25f + pitch, 5.4f)
        line(tin, -25f - step * 3f, 25f - pitch, -25f + step * 3f, 25f + pitch, 2.3f)
        dot(gold, -25f, 25f, 4f)
    }

    private fun badger() {
        legs()
        oval(deep, -2f, 14f, 20f, 18f, 3.5f)
        oval(steel, 1f, -7f, 27f, 25f, 4f)
        for (s in listOf(1f, -1f)) {
            dot(ink, s * 20f, -22f, 9f)
            dot(tin, s * 20f, -22f, 5f)
            oval(ink, 4f + s * 11f, -5f, 9f, 10f)
            dot(gold, 5f + s * 11f, -5f, 3f)
            val x = s * 32f
            val y = s * kick * 9f
            poly(tin, x, -16f + y, s * 43f, 3f + y, x + s * 4f, 24f + y, s * 23f, 28f + y,
                x, 12f + y, edge = 3f)
            dot(wood, s * 20f, 19f, 7f, 3.3f)
        }
        poly(cream, -3f, -27f, 9f, -27f, 6f, -7f, 13f, 7f, -7f, 8f, 1f, -7f)
        oval(ink, 4f, 5f, 5f, 3f)
        box(side, -19f, 10f, 39f, 9f, 3f, 3f)
        jewel(0f, 21f, 5f)
    }

    private fun roller() {
        wheel(-18f, 21f, 19f)
        wheel(17f, 21f, 19f)
        box(steel, -40f, -17f, 77f, 32f, 8f, 4f)
        box(side, -24f, -29f, 45f, 36f, 8f, 4f)
        box(ink, -15f, -15f, 30f, 12f, 4f)
        for (i in 0..2) line(gold, 8f * (i - 1), -12f, 8f * (i - 1), -7f, 3.3f)
        poly(gold, -18f, -22f, -21f, -42f, -7f, -35f, 0f, -46f, 8f, -35f,
            21f, -41f, 17f, -22f, edge = 3.4f)
        for (s in listOf(1f, -1f)) {
            box(wood, s * 34f - 10f, -5f - kick * 15f, 20f, 25f, 5f, 3.8f)
            rivets(s * 34f - 4f, s * 34f + 4f, 4f - kick * 15f)
        }
    }

    private fun barge() {
        oval(steel, -4f, 4f, 35f, 25f, 4f)
        poly(teal, -44f, -4f, -18f, 13f, 17f, 12f, 41f, 1f, 29f, 28f, -20f, 32f,
            -34f, 24f, edge = 4f)
        oval(ice, 0f, -6f, 23f, 18f, 3.4f)
        eye(-4f, -6f)
        eye(13f, -6f)
        poly(deep, -21f, -17f, -30f, -36f, -10f, -32f, 0f, -42f, 14f, -32f,
            29f, -37f, 22f, -18f, edge = 3.7f)
        jewel(1f, -30f, 7f)
        for (i in -1..1) {
            dot(bark, i * 18f, 19f, 8f, 2.3f)
            dot(gold, i * 18f, 19f, 5f + kick * 2f)
        }
        for (i in -1..1) arc(ice, i * 21f, 41f + step * 3f, 12f, 7f, 190f, 160f, 5f)
    }

    private fun magic(card: SiegeCard) {
        when (card) {
            METEOR -> {
                poly(fire, 24f, -41f, 18f, -17f, 40f, -29f, 32f, 0f, 5f, 34f,
                    -28f, 31f, -35f, 1f, -16f, -20f, -15f, -9f, edge = 4f)
                poly(gold, 23f, -13f, 13f, 17f, -19f, 32f, -28f, 9f, 8f, -20f, 3f, 0f)
                dot(bark, -11f, 13f, 19f, 3.6f)
                poly(orange, -25f, 4f, -12f, -1f, -1f, 8f, -14f, 7f, -11f, 18f, edge = 2.1f)
                sparkle(24f, 26f, 9f, gold)
            }
            GUST -> for (j in 0..2) {
                val y = (j - 1) * 19f
                val x = (if (j == 1) 25f else 8f)
                arc(ink, x, y - 4f, 10f, 10f, 155f, 291f, 12f)
                arc(ice, x, y - 4f, 10f, 10f, 155f, 291f, 6f)
                line(ink, -33f, y + 6f, x, y + 6f, 12f)
                line(ice, -33f, y + 6f, x, y + 6f, 6f)
            }
            WARD -> {
                poly(plum, 0f, -39f, 34f, -27f, 30f, 15f, 0f, 41f, -30f, 15f, -34f, -27f, edge = 4f)
                poly(iris, 0f, -29f, 25f, -19f, 22f, 10f, 0f, 31f, -23f, 10f, -25f, -19f, edge = 2.4f)
                jewel(0f, -2f, 16f, ice)
                sparkle(29f, -28f, 11f, Color.White)
                sparkle(-24f, 13f, 6f, cream)
            }
            else -> Unit
        }
    }

    fun render(card: SiegeCard) = when (card) {
        HOUND -> dartDog()
        GUARD -> kettle()
        BOW -> archer()
        PACK -> bell()
        MORTAR -> cannon()
        RAM -> rhino()
        FROST -> lantern()
        MEDIC -> drummer()
        GLIDER -> airship(false)
        BLADE -> badger()
        ROLLER -> roller()
        BARGE -> barge()
        FLAGSHIP -> airship(true)
        METEOR, GUST, WARD -> magic(card)
    }

    fun tower(damage: Int, elevation: Float) {
        box(steel, -35f, 28f, 70f, 13f, 4f, 3.8f)
        box(tin, -28f, -7f, 56f, 39f, 4f, 3.7f)
        for (i in 0..2) {
            val y = 3f + i * 10f
            line(steel, -26f, y, 26f, y, 1.6f)
            for (x in listOf(-18f, 11f)) {
                val shift = if (i % 2 == 0) 5f else 0f
                line(steel, x + shift, y - 9f, x + shift, y, 1.6f)
            }
        }
        box(steel, -22f, -32f, 44f, 31f, 4f, 3.5f)
        // Split pennant and gold finial. A hit folds the pennant before it opens again.
        val wave = step * 4f + hurt * 7f
        line(ink, -6f, -26f, -6f, -46f, 4f)
        poly(side, -6f, -46f, 6f, -45f, 21f, -46f + wave, 15f, -40f + wave,
            22f, -35f + wave, 8f, -34f, -6f, -35f, edge = 2.2f)
        dot(gold, -6f, -46f, 2.8f, 1.7f)
        line(cream, -1f, -43f, 7f, -42f, 1.7f)
        box(ink, -12f, -26f, 26f, 14f, 6f)
        dot(gold, 5f, -19f, 5f)
        box(deep, -33f, -15f, 66f, 13f, 3f, 3.8f)
        for (i in -1..1) box(side, i * 25f - 7f, -21f, 14f, 11f, 2f, 3f)
        scope.withTransform({ rotate(elevation, Offset(15f, -5f)) }) {
            val shift = -kick * 8f
            box(steel, 12f + shift, -11f, 30f, 12f, 3f, 3.6f)
            line(tin, 18f + shift, -8f, 31f + shift, -8f, 2f)
            box(ink, 34f + shift, -14f, 10f, 18f, 3f)
            if (kick > 0f) sparkle(45f + shift, -5f, kick * 13f, gold)
        }
        crest(0f, 14f, 13f)
        if (hurt > 0f) {
            arc(cream, 0f, 14f, 16f, 16f, 30f, 285f, hurt * 5f)
            sparkle(23f, 6f, hurt * 11f, gold)
        }
        if (damage >= 1) {
            line(ink, -26f, 7f, -17f, 14f, 2.4f)
            line(ink, -17f, 14f, -21f, 24f, 2.4f)
        }
        if (damage >= 2) {
            line(ink, 25f, 13f, 16f, 26f, 2.4f)
            for (i in 0..2) dot(Color(0xB7544C61), -26f - i * 4f, -17f - i * 8f, 5f + i)
        }
    }
}
