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
    stride: Float = 0f, action: Float = 0f, roll: Float = 0f, windup: Float = 0f, flinch: Float = 0f,
    pose: SiegePose? = null, facesLeft: Boolean = foe
) {
    val s = diameter * .01f
    withTransform({
        translate(at.x, at.y)
        scale(if (facesLeft) -s else s, s, Offset.Zero)
    }) {
        SiegePainter(this, foe, pose?.sway ?: stride, pose?.strike ?: action, roll,
            pose?.load ?: windup, pose?.pain ?: flinch, pose).render(card)
    }
}

internal fun DrawScope.drawSiegeTower(
    at: Offset, diameter: Float, foe: Boolean, damage: Int, kick: Float,
    flutter: Float = 0f, elevation: Float = 0f, impact: Float = 0f, breach: Float = 0f
) {
    val s = diameter * .01f
    withTransform({
        translate(at.x, at.y)
        scale(if (foe) -s else s, s, Offset.Zero)
    }) { SiegePainter(this, foe, flutter, kick, hurt = impact).tower(damage, elevation, breach) }
}

/** Each side carries a banner in its own colour, but individual silhouettes,
 * equipment, projectiles and movement distinguish the roles without relying on hue. */
private class SiegePainter(
    scope: DrawScope, private val foe: Boolean, private val step: Float, private val kick: Float,
    private val roll: Float = 0f, private val draw: Float = 0f, private val hurt: Float = 0f,
    private val pose: SiegePose? = null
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
    private val aim = (pose?.aimDegrees ?: 0f) - (pose?.lean ?: 0f)
    private val fallen = pose?.fallen ?: 0f
    private val contact = pose?.contact ?: 0f
    private val reach = pose?.let { (it.reach - it.shift).coerceIn(37f, 75f) } ?: 46f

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
        val angle = pose?.let { siegeWheelAngle(it.travel, r) } ?: roll
        val dx = cos(angle) * r * .57f
        val dy = sin(angle) * r * .57f
        line(gold, x - dx, y - dy, x + dx, y + dy, r * .24f)
        line(tin, x + dy, y - dx, x - dy, y + dx, r * .14f)
        dot(cream, x, y, r * .19f)
        dot(gold, x + dx, y + dy, r * .18f)
    }

    private fun eye(x: Float, y: Float, r: Float = 4f) {
        if (fallen > .15f) {
            line(ink, x - r, y - r, x + r, y + r, .67f * r)
            line(ink, x + r, y - r, x - r, y + r, .67f * r)
        } else if (hurt > .45f) {
            line(ink, x - r, y - .27f * r, x + r, y + .18f * r, .75f * r)
        } else {
            oval(ink, x, y, r, 1.34f * r)
            dot(Color.White, x + .28f * r, y - .38f * r, .48f * r)
        }
    }

    private fun legs(card: SiegeCard) {
        val gait = pose?.gait ?: siegeGait(card, 0f, 1f)
        for (s in -1..1 step 2) {
            val f = if (s > 0) gait.near else gait.far
            val hip = Offset(s * 5f + (pose?.shift ?: 0f), 10f - (pose?.rise ?: 0f))
            val ankle = Offset(f.x + s * 5f * fallen, 37f - f.lift * (1f - fallen))
            val knee = siegeKnee(hip, ankle, if (card == GUARD) 16.3f else 17f)
            val shade = if (s < 0) deep else side
            line(ink, hip.x, hip.y, knee.x, knee.y, 10f)
            line(ink, knee.x, knee.y, ankle.x, ankle.y, 10.5f)
            line(if (s < 0) steel else tin, knee.x, knee.y, ankle.x, ankle.y, 4.8f)
            dot(shade, knee.x, knee.y, 4.5f, 2.6f)
            scope.withTransform({ rotate(f.roll - s * 19f * fallen, ankle) }) {
                box(deep, ankle.x - 7f, ankle.y - 5f, 18f, 10f, 4f, 3f)
                line(shade, ankle.x - 3f, ankle.y - 1f, ankle.x + 6f, ankle.y - 1f, 3.2f)
                line(ink, ankle.x - 5f, ankle.y + 5f, ankle.x + 9f, ankle.y + 5f, 2.3f)
            }
        }
    }

    /** The rear paw pushes against the road, while the front paw grips the deck.
     * Both axles remain on the pavement through the dog's leap to bite. */
    private fun board() {
        val push = pose?.let { siegeFoot(it.travel, 78f, 16f, true) }
        val drive = pose?.skating ?: 0f
        val paw = Offset(-24f + ((push?.x ?: 0f) - 7f) * drive,
            20f + (17f - (push?.lift ?: 0f)) * drive)
        val hip = Offset(-16f + (pose?.shift ?: 0f), 10f - (pose?.rise ?: 0f))
        val knee = siegeKnee(hip, paw, 14f)
        line(ink, hip.x, hip.y, knee.x, knee.y, 11f)
        line(ink, knee.x, knee.y, paw.x, paw.y, 10f)
        line(gold, hip.x, hip.y, knee.x, knee.y, 6f)
        line(gold, knee.x, knee.y, paw.x, paw.y, 5f)
        oval(cream, paw.x, paw.y, 7f, 5f, 2.6f)
        wheel(-22f, 33f, 10f)
        wheel(19f, 33f, 10f)
        box(deep, -37f, 22f, 68f, 9f, 4f, 3f)
        line(side, -33f, 24f, 25f, 24f, 2.5f)
    }

    private fun crest(x: Float, y: Float, size: Float) {
        if (foe) {
            poly(side, x - size, y - size, x, y - .62f * size, x + size, y - size,
                x + .78f * size, y + .68f * size, x, y + 1.17f * size,
                x - .78f * size, y + .68f * size, edge = 3f)
            for (s in -1..1 step 2) line(gold, x + .52f * size * s, y - size * .16f,
                x, y + .36f * size, size * .32f)
            return
        }
        poly(side, x - size, y - size, x + size, y - size, x + .89f * size, y + .45f * size,
            x, y + 1.2f * size, x - .9f * size, y + .46f * size, edge = 3f)
        jewel(x, y, size * .72f)
    }

    private fun plume(x: Float, y: Float) {
        val bend = -6f * step + 8f * hurt + 9f * fallen + 6f * draw - 5f * kick
        if (foe) poly(side, x + 1f, y + 3f, x - 9f, y - 15f + bend * .4f,
            x - 15f, y - 7f, x - 28f, y - 14f + bend, x - 17f, y + 7f + bend,
            x - 4f, y + 10f, edge = 3.1f)
        else poly(side, x - 1f, y + 4f, x - 15f, y - 13f, x - 29f, y - 8f + bend,
            x - 18f, y - 3f + bend, x - 21f, y + 5f + bend, x - 7f, y + 11f, edge = 3.1f)
        dot(gold, x, y + 3f, 5f, 2.6f)
    }

    private fun dartDog() {
        val wag = 10f * step - 9f * kick + 11f * fallen
        poly(gold, -20f, 15f, -41f, 7f + wag, -46f, -7f + wag, -35f, -4f + wag,
            -29f, 3f, -20f, 2f, edge = 3.3f)
        oval(side, -9f, 11f, 23f, 15f, 4f)
        val snap = ((reach - 42f) * .56f).coerceIn(-2f, 10f) * kick - 3f * draw
        scope.withTransform({
            translate(snap, -3f * kick)
            rotate(-5f * step - 11f * draw + aim * kick, Offset(4f, 3f))
        }) {
            poly(wood, 8f, -19f, 20f, -38f, 26f, -17f, edge = 4f)
            oval(gold, 9f, -7f, 25f, 21f, 4f)
            scope.withTransform({ rotate(25f * step + 40f * kick - 18f * hurt - 20f * contact, Offset(-11f, -17f)) }) {
                oval(bark, -12f, -5f, 10f, 17f, 3.5f)
            }
            val jaw = 3f * (1f - kick) + 8f * draw + 1.8f * step
            oval(ink, 25f, 5f + jaw * .5f, 12f, 6f + .5f * jaw)
            oval(cream, 25f, 10f + jaw, 10f, 4f, 2.5f)
            if (jaw > 4f) poly(cream, 26f, 4f, 32f, 4f, 29f, 11f)
            oval(cream, 25f, 1f, 14f, 8f, 3f)
            dot(ink, 36f, -3f, 5.5f)
            eye(16f, -11f)
            poly(side, -14f, -20f, -6f, -31f, 12f, -32f, 28f, -25f, 33f, -18f, edge = 3f)
        }
        box(side, -10f, 9f, 30f, 8f, 4f, 3f)
        jewel(5f, 16f, 6f)
    }

    private fun kettle() {
        box(deep, -26f, -4f, 50f, 27f, 9f, 4f)
        poly(orange, -14f, 19f, -13f, 7f, -6f, 11f, 0f, 1f, 10f, 14f, 5f, 19f, edge = 3f)
        poly(gold, -10f, 18f, -5f, 12f, 0f, 15f, 3f, 18f)
        box(side, -27f, -29f, 52f, 30f, 12f, 4f)
        plume(0f, -28f)
        box(ink, -13f, -17f, 35f, 13f, 6f)
        for (i in 0..2) {
            val x = -5f + i * 10f
            line(gold, x, -13f + 4f * hurt, x, -8f, 3.4f)
        }
        val hand = -26f - 7f * step - 5f * kick
        val handY = 7f * step - 5f * draw + 8f * fallen
        box(steel, hand - 7f, -4f + handY, 17f, 20f, 6f, 3.5f)
        dot(tin, hand, 1f + handY, 3.6f)
        val x = 25f + (reach - 40f) * kick - draw * 6f - hurt * 4f
        scope.withTransform({
            rotate(7f * step + 16f * draw + aim * kick - 9f * contact + 10f * hurt + 21f * fallen, Offset(9f, 9f))
        }) {
            line(ink, 10f, 13f, x, 9f, 13f)
            line(steel, 10f, 13f, x, 9f, 6f)
            poly(tin, x - 13f, -3f, x + 15f, -7f, x + 15f, 20f, x + 3f, 33f,
                x - 12f, 25f, edge = 4f)
            crest(x + 2f, 11f, 10f)
            if (hurt > 0f) sparkle(x + 11f, 7f, hurt * 13f, Color.White)
        }
    }

    private fun archer() {
        scope.withTransform({ rotate(-7f * step + 8f * hurt, Offset(-22f, 12f)) }) {
            for (i in 0..2) {
                val x = -38f + 7f * i
                val y = -14f - i * 6f
                line(ink, x + 13f, 18f, x, y, 4f)
                poly(leaf, x, y + 5f, x - 5f, y, x - 3f, y - 8f, x + 4f, y - 4f, edge = 2f)
            }
        }
        oval(leaf, -6f, 12f, 21f, 14f, 3.5f)
        oval(leaf, -4f, -7f, 25f, 25f, 4f)
        oval(cream, 2f, -5f, 20f, 16f, 3.3f)
        eye(-4f, -5f)
        eye(12f, -5f)
        // The archer has a long folded hood and a feather instead of a helmet.
        poly(leaf, -27f, -16f, -12f, -29f, -19f, -42f + 6f * step, 6f, -34f,
            20f, -17f, -3f, -23f, edge = 3.2f)
        poly(side, -10f, -25f, 4f, -45f - 4f * draw, 10f, -40f, 3f, -26f, edge = 2.6f)
        box(side, -24f, 7f, 36f, 10f, 4f, 2.7f)
        val x = 20f + kick * 3f + draw * 4f - hurt * 4f
        val half = 24f - draw * 4f
        val notch = x - 12f - 19f * draw + 9f * kick
        val belly = 18f + 3f * draw
        val up = (pose?.nocked ?: 1f)
        scope.withTransform({ rotate(aim + 7f * step + 29f * fallen, Offset(19f, 5f)) }) {
            line(ink, 10f, 10f, x + 9f, 5f, 9f)
            line(leaf, 10f, 10f, x + 9f, 5f, 4f)
            arc(ink, x - 5f, 5f, belly, half, -90f, 180f, 8f)
            arc(wood, x - 5f, 5f, belly, half, -90f, 180f, 4f)
            line(ink, x - 5f, 5f - half, notch, 5f, 2.4f)
            line(ink, x - 5f, 5f + half, notch, 5f, 2.4f)
            if (up > 0f && kick == 0f) {
                val tip = notch + 40f * up
                line(ink, notch, 5f, tip - 3f, 5f, 4f)
                poly(gold, tip - 10f, -1f, tip, 5f, tip - 10f, 11f, edge = 2f)
            }
            val wrist = notch - 2f - 20f * kick
            val elbow = -14f - 14f * draw - 7f * kick
            line(ink, -11f, 14f, elbow, 15f, 10f)
            line(ink, elbow, 15f, wrist, 8f, 9f)
            line(leaf, elbow, 15f, wrist, 8f, 5f)
            dot(cream, wrist, 8f, 5f, 2.7f)
        }
    }

    private fun bell() {
        oval(gold, -3f, 13f, 19f, 13f, 4f)
        oval(gold, -2f, -5f, 27f, 23f, 4f)
        dot(cream, -12f, -13f, 7f)
        eye(-4f, -5f, 5f)
        eye(14f, -5f, 5f)
        arc(ink, 6f, 4f, 5f, 4f, 6f, 168f, 2.5f)
        poly(side, -22f, -17f, -11f, -32f, -2f, -42f, 14f, -34f, 19f, -18f, edge = 4f)
        dot(cream, -12f, -32f, 6.5f, 2.6f)
        box(side, -26f, 11f, 44f, 10f, 5f, 3.6f)
        jewel(-4f, 21f, 7f)
        val x = 31f + (reach - 42f) * kick
        scope.withTransform({ rotate(-47f * draw + aim * kick + 12f * step + 34f * fallen, Offset(11f, 16f)) }) {
            line(ink, 13f, 16f, x, 4f, 7f)
            dot(gold, x + 4f * step - 5f * contact, 15f, 4f, 2f)
            poly(orange, x - 12f, 11f, x - 8f, 4f, x - 7f, -5f, x, -9f,
                x + 7f, -5f, x + 8f, 4f, x + 12f, 11f, edge = 3.2f)
            line(cream, x - 8f, 7f, x + 8f, 7f, 2.5f)
        }
    }

    private fun cannon() {
        val shift = -kick * 11f + draw * 4f
        oval(orange, -4f, 1f, 31f, 25f, 4f)
        for (s in -1..1 step 2) oval(sun, -5f + s * 10f, 0f, 11f, 22f, 2.8f)
        poly(leaf, -17f, -18f, -21f, -33f, -6f, -28f, 3f, -39f, 7f, -27f, 22f, -32f, 11f, -15f,
            edge = 3.3f)
        scope.withTransform({ rotate(if (pose == null) -19f else aim, Offset(3f, -1f)) }) {
            box(steel, 3f + shift, -11f, 35f, 20f, 5f, 4f)
            line(tin, 13f + shift, -7f, 27f + shift, -7f, 3f)
            oval(steel, 36f + shift, -1f, 9f, 15f, 3.5f)
            oval(ink, 39f + shift, -1f, 5f, 10f)
            if (draw > 0f) dot(orange, 40f + shift, -1f, 4f * draw)
            if (kick > 0f) sparkle(42f + shift, -1f, kick * 19f, gold)
        }
        crest(-8f, 8f, 10f)
    }

    private fun rhino() {
        box(steel, -39f, -4f, 64f, 28f, 9f, 4f)
        poly(side, -38f, 3f, -33f, -16f, -13f, -28f, 7f, -25f, 21f, -9f, 10f, 6f, edge = 4f)
        line(tin, -29f, -12f, -14f, -20f, 4f)
        val horn = (reach - 40f) * kick - 7f * draw
        scope.withTransform({ rotate(17f * draw + aim * kick, Offset(12f, 10f)) }) {
            box(ink, 13f, 0f, 18f + horn, 16f, 3f)
            line(steel, 18f, 5f, 29f + horn, 5f, 6f)
            poly(cream, 13f + horn, 9f, 41f + horn, -13f, 35f + horn, 12f,
                21f + horn, 20f, edge = 4f)
        }
        box(deep, -12f, -9f, 36f, 26f, 8f, 3.7f)
        oval(gold, 7f, 2f, 6f, 5f)
        line(ink, 0f, -4f, 17f, -8f, 4f)
        rivets(-31f, -21f, 11f)
        plume(-11f, -28f)
    }

    private fun lantern() {
        for (s in -1..1 step 2) {
            val spread = -7f * draw + 11f * kick - 12f * fallen
            poly(ice, s * 10f, 8f, s * 33f, 12f, s * (39f + spread), 23f + 6f * step - spread,
                s * 25f, 21f, s * 16f, 34f, edge = 3.5f)
        }
        oval(teal, 0f, 2f, 25f, 28f, 4f)
        oval(ice, 2f, 0f, 19f, 24f)
        poly(side, -31f, -15f, -17f, -25f, -10f, -27f, -2f, -42f, 8f, -27f, 19f, -23f,
            31f, -15f, edge = 3.7f)
        eye(-5f, -1f)
        eye(12f, -1f)
        sparkle(4f, 12f, 8f + 5f * draw, Color.White)
        box(deep, -19f, 20f, 38f, 8f, 4f, 2.8f)
        jewel(4f * step, 35f, 7f, ice)
        if (kick > 0f) sparkle(33f, -5f, 12f * kick, Color.White)
    }

    private fun drummer() {
        oval(mint, -3f, -6f, 27f, 23f, 4f)
        eye(-10f, -5f)
        eye(8f, -5f)
        arc(ink, -2f, 3f, 6f, 4f, 10f, 160f, 2.4f)
        box(cream, -27f, -29f, 48f, 15f, 6f, 3.2f)
        poly(leaf, -4f, -19f, -18f, -28f, -20f, -40f, -7f, -38f, 0f, -31f,
            14f, -39f, 10f, -26f, edge = 2.8f)
        box(cream, -8f, -31f, 21f, 17f, 6f, 2.5f)
        line(leaf, -3f, -22f, 8f, -22f, 4.6f)
        line(leaf, 2.5f, -27f, 2.5f, -17f, 4.6f)
        box(deep, -19f, 10f, 50f, 17f, 6f, 3.7f)
        for (i in -1..1) line(gold, 1f + i * 13f, 13f, 8f + i * 13f, 24f, 3.5f)
        oval(cream, 6f, 10f + 3f * kick, 25f, 6f, 3f)
        for (s in -1..1 step 2) {
            val pivot = Offset(3f + s * 26f, 18f)
            val muzzle = Offset(3f + s * 30f, -2f).siegeTurn(pivot,
                s * (35f * draw - 69f * kick) + 10f * step + s * 36f * fallen)
            line(ink, pivot.x, pivot.y, muzzle.x, muzzle.y, 5f)
            dot(side, muzzle.x, muzzle.y, 6f, 2.6f)
            if (kick > 0f) sparkle(5f + s * 12f, 8f, kick * 11f, gold)
        }
    }

    private fun airship(heavy: Boolean) {
        for (s in -1..1 step 2) line(ink, s * 23f, 1f, s * 14f, 26f, 4f)
        val fin = 9f * step + 7f * kick
        if (heavy) {
            // A thunderhead with three independent lobes and forked lightning.
            val charge = draw - kick
            oval(plum, -21f, -5f, 20f, 18f, 4f)
            oval(plum, 19f, -8f, 22f, 21f, 4f)
            oval(plum, -4f, -17f - 3f * charge, 23f, 24f, 4f)
            oval(plum, -1f, -5f, 30f, 18f)
            arc(iris, -4f, -14f, 19f, 21f, 206f, 79f, 4f)
            for (s in -1..1 step 2) {
                val tip = 25f + 7f * step + 8f * charge
                poly(gold, s * 17f, 4f, s * 45f, fin, s * 33f, 11f + fin,
                    s * 38f, 12f + fin, s * 25f, tip, s * 23f, 12f, edge = 3f)
            }
            poly(gold, -11f, -9f, 6f, -32f, 5f, -16f, 16f, -16f, -3f, 7f, 0f, -9f, edge = 3f)
            if (draw > 0f) sparkle(8f, -20f, 15f * draw, cream)
        } else {
            poly(cream, -33f, -16f, -46f, -25f + fin, -45f, -1f + fin, -30f, -5f, edge = 3f)
            oval(side, -1f, -12f, 36f, 24f, 4f)
            oval(tin, -1f, -13f, 18f, 22f, 3f)
            oval(side, 1f, -12f, 8f, 21f)
            arc(cream, 0f, -12f, 27f, 17f, 212f, 54f, 4f)
        }
        box(deep, -23f, 17f, 44f, 18f, 7f, 4f)
        scope.withTransform({ rotate(aim, Offset(13f, 25f)) }) {
            box(steel, 13f - kick * 8f, 20f, 24f, 10f, 3f, 3f)
            if (kick > 0f) sparkle(37f - kick * 8f, 25f, kick * 15f, if (heavy) iris else gold)
        }
        jewel(-6f, 25f, 7f)
        if (heavy) return
        val pitch = 4f + 11f * abs(step)
        line(ink, -25f - step * 3f, 25f - pitch, -25f + step * 3f, 25f + pitch, 5.4f)
        line(tin, -25f - step * 3f, 25f - pitch, -25f + step * 3f, 25f + pitch, 2.3f)
        dot(gold, -25f, 25f, 4f)
    }

    private fun badger() {
        oval(deep, -2f, 12f, 20f, 14f, 3.5f)
        oval(steel, 1f, -7f, 27f, 25f, 4f)
        for (s in -1..1 step 2) {
            dot(ink, s * 20f, -22f, 9f)
            dot(tin, s * 20f, -22f, 5f)
            oval(ink, 4f + s * 11f, -5f, 9f, 10f)
            if (hurt < .45f) dot(gold, 5f + s * 11f, -5f, 3f)
            else line(gold, 1f + s * 11f, -4f, 8f + s * 11f, -6f, 2.8f)
            val pivot = Offset(s * 19f, 13f)
            val sweep = s * (-38f * draw + 69f * kick - 4f * step + 42f * fallen)
            val arm = (reach - 54f).coerceIn(-5f, 16f) * kick
            val x = s * 32f
            scope.withTransform({
                translate(s * arm, 0f)
                rotate(sweep + aim * kick, pivot)
            }) {
                poly(tin, x, -20f, s * 43f, 3f, x + s * 4f, 24f, s * 23f, 28f,
                    x, 12f, edge = 3f)
            }
            line(ink, pivot.x, pivot.y, pivot.x + s * arm, pivot.y, 9f)
            dot(wood, pivot.x + s * arm, pivot.y, 7f, 3.3f)
        }
        poly(cream, -3f, -27f, 9f, -27f, 6f, -7f, 13f, 7f, -7f, 8f, 1f, -7f)
        oval(ink, 4f, 5f, 5f, 3f)
        box(side, -19f, 10f, 39f, 9f, 3f, 3f)
        jewel(0f, 21f, 5f)
    }

    private fun roller() {
        box(steel, -40f, -17f, 77f, 32f, 8f, 4f)
        box(side, -24f, -29f, 45f, 36f, 8f, 4f)
        box(ink, -15f, -15f, 30f, 12f, 4f)
        dot(gold, 2f, -9f, 8f, 3f)
        if (hurt > .45f) line(ink, -3f, -9f, 7f, -9f, 3f)
        else dot(ink, 5f, -9f, 3.9f)
        poly(gold, -18f, -22f, -21f, -42f, -7f, -35f, 0f, -46f, 8f, -35f,
            21f, -41f, 17f, -22f, edge = 3.4f)
        for (s in -1..1 step 2) {
            val hammer = s * (34f + (reach - 44f) * kick)
            val y = 15f * kick - 23f * draw + s * 3f * step - 4f * contact
            line(ink, s * 25f, 1f, hammer, y + 4f, 11f)
            box(wood, hammer - 10f, -5f + y, 20f, 25f, 5f, 3.8f)
            box(tin, hammer - 12f, 11f + y, 24f, 8f, 3f, 3f)
            rivets(hammer - 4f, hammer + 4f, 4f + y)
        }
    }

    private fun barge() {
        val tail = -15f + 9f * step + 6f * kick
        poly(teal, -36f, 9f, -48f, tail - 7f, -38f, tail - 2f, -30f, tail - 15f,
            -26f, tail + 2f, -32f, 4f, edge = 3f)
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
            dot(gold, i * 18f, 19f, 5f + kick * 2f - draw * 2f)
            if (kick > 0f) sparkle(i * 18f, 15f, 9f * kick, cream)
        }
        for (i in -1..1) arc(ice, i * 21f, 39f + step * 4f * i, 12f, 7f, 190f, 160f, 5f)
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

    fun render(card: SiegeCard) {
        // Contacts are drawn before the upper body. A flinch bends a leg or
        // compresses the suspension without sliding the soles or axles.
        when {
            card.walker -> legs(card)
            card == HOUND -> board()
            card == MORTAR -> {
                box(wood, -34f, 13f, 58f, 19f, 6f, 4f)
                wheel(-22f, 29f, 14f)
                wheel(17f, 29f, 14f)
            }
            card == RAM -> {
                wheel(-23f, 28f, 15f)
                wheel(13f, 28f, 15f)
            }
            card == ROLLER -> {
                wheel(-18f, 24f, 19f)
                wheel(17f, 24f, 19f)
            }
        }
        if (pose == null) torso(card) else scope.withTransform({
            translate(pose.shift, -pose.rise)
            rotate(pose.lean, Offset(0f, 15f))
        }) { torso(card) }
        if (card == HOUND) {
            val shoulder = Offset(5f + (pose?.shift ?: 0f), 11f - (pose?.rise ?: 0f))
            line(ink, shoulder.x, shoulder.y, 15f, 21f, 10f)
            line(gold, shoulder.x, shoulder.y, 15f, 21f, 5f)
            box(cream, 9f, 17f, 14f, 8f, 4f, 2.5f)
        }
    }

    private fun torso(card: SiegeCard) = when (card) {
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

    fun tower(damage: Int, elevation: Float, breach: Float) {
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
        if (breach > 0f) scope.withTransform({
            translate(-10f * breach, 27f * breach * breach)
            rotate(-25f * breach, Offset(-13f, -6f))
        }) { battlement(elevation) } else battlement(elevation)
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

    private fun battlement(elevation: Float) {
        box(steel, -22f, -32f, 44f, 31f, 4f, 3.5f)
        // Split pennant and gold finial. A hit folds the pennant before it opens again.
        val wave = step * 5f + hurt * 10f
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
    }
}
