package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** The projectile's head follows the weapon. The tail, feathers and curved
 * pressure fronts follow its velocity rather than staying horizontal. */
internal fun DrawScope.tribeMissile(
    origin: Offset, target: Offset, d: Float, p: Float, unit: TribeUnit?, foe: TribeFoe?,
    site: TribeSite, aim: Float
) {
    val tower = unit == null && foe == null && site.type == TribeBuilding.TOWER
    val arrow = tower || unit == TribeUnit.ARCHER
    val lift = d * if (tower) .336f else .453f
    val position = tribeFlight(origin, target, p, lift)
    val velocity = target - origin - Offset(0f, 4f * (1f - 2f * p) * lift)
    val angle = atan2(velocity.y, velocity.x) * (180f / PI.toFloat())
    if (arrow) {
        val length = if (tower) d * .91f * TRIBE_WARRIOR_SCALE * (.84f + site.level * .05f) * 40f
        else d * TRIBE_SOLDIER_SIZE * TRIBE_WARRIOR_SCALE * 39f
        rotate(aim + (angle - aim) * tribeEase(p, 0f, .17f), position) { tribeArrow(position, length) }
        return
    }

    val tint = when {
        foe == TribeFoe.INK -> Color(0xFFE9ABFF)
        foe != null -> TribePoppy
        unit == TribeUnit.RIDER || unit == TribeUnit.SHIELD -> TribeMint
        else -> StarGold
    }
    for (i in 3 downTo 1) {
        if (p <= i * .033f) continue
        val wake = tribeFlight(origin, target, p - i * .033f, lift)
        drawCircle(tint.copy(.59f), d * (.052f - .009f * i), wake)
    }
    val r = .01f * d
    withTransform({
        translate(position.x, position.y)
        rotate(angle, Offset.Zero)
        scale(r, r, Offset.Zero)
    }) { TribeProjectile(this).paint(tint, unit, foe, site.type, p) }
}

private class TribeProjectile(scope: DrawScope) : GardenArt(scope) {
    fun paint(tint: Color, unit: TribeUnit?, foe: TribeFoe?, base: TribeBuilding, p: Float) {
        when {
            unit == TribeUnit.SHIELD -> {
                arc(ink, -18f, 0f, 18f, 20f, -67f, 134f, 9f)
                arc(tint, -18f, 0f, 18f, 20f, -67f, 134f, 5f)
                arc(cream, -28f, 0f, 18f, 15f, -61f, 122f, 3.5f)
            }
            unit == TribeUnit.RIDER || foe == TribeFoe.KITE -> {
                poly(cream, 0f, 0f, -24f, -11f, -17f, -4f, -34f, -4f, -17f, 7f, -4f, 5f, edge = 2.6f)
                line(TribeHarbor, -5f, 1f, -23f, -1f, 2.5f)
            }
            foe == TribeFoe.CLAW -> for (s in -1..1 step 2) {
                arc(tint, -19f, s * 6f, 17f, 11f, -63f, 116f, 5f)
                arc(cream, -19f, s * 6f, 17f, 11f, -63f, 116f, 2f)
            }
            foe == TribeFoe.SHELL || unit == TribeUnit.RAM -> scope.rotate(p * 318f, Offset(-9f, 0f)) {
                poly(TribeDeck, -18f, -4f, -9f, -11f, 1f, -4f, -1f, 6f, -10f, 10f, -18f, 4f, edge = 3f)
                poly(tint, -15f, -4f, -8f, -8f, -3f, -4f, -10f, 1f)
            }
            foe == TribeFoe.INK -> {
                oval(Color(0xFF473891), -12f, 0f, 12f, 10f, 2.8f)
                dot(tint, -7f, -4f, 3.5f)
                dot(Color(0xFF473891), -27f, 4f, 4f)
            }
            base == TribeBuilding.LAMP -> {
                line(tint, -31f, 0f, 0f, 0f, 8f)
                line(cream, -24f, 0f, 0f, 0f, 3.4f)
                line(cream, -6f, -7f, -6f, 7f, 3.4f)
            }
            else -> {
                dot(TribeTeak, -10f, 0f, 10f, 2.4f)
                dot(tint, -9f, 0f, 7f)
                dot(cream, -6f, -4f, 2.4f)
            }
        }
    }
}

internal fun DrawScope.tribeHit(point: Offset, d: Float, elapsed: Float, home: Boolean) {
    if (elapsed < 0f || elapsed >= 4.2f) return
    val t = elapsed / 4.2f
    val side = if (home) 1f else -1f
    val tint = if (home) TribePoppy else StarGold
    drawCircle(Color.White.copy((1f - t) * .92f), (.04f + .19f * t) * d, point,
        style = Stroke(d * .038f * (1f - t)))
    for (i in -2..2) {
        val a = i * .71f
        val dir = Offset(side * cos(a), sin(a))
        val root = point + dir * ((.02f + .22f * t) * d)
        val tip = root + dir * ((.15f + i % 2 * .04f) * (1f - t) * d)
        drawLine(tint.copy(1f - t), root, tip, d * .043f, StrokeCap.Round)
        drawCircle(TribeSand.copy(1f - t), d * .02f, tip)
    }
}

/** A contact splash and spreading foam remain visible as the foe ducks
 * below the water. All droplets return to the same waterline. */
internal fun DrawScope.tribeSplash(point: Offset, d: Float, elapsed: Float) {
    if (elapsed <= 0f || elapsed >= 8f) return
    val t = elapsed / 8f
    val foam = tribePulse(t, 0f, .38f, 1f)
    val w = (.16f + .45f * t) * d
    drawOval(TribeMint.copy(foam), point - Offset(w, .052f * d), Size(w * 2f, d * .106f),
        style = Stroke(.031f * d))
    for (side in -1..1 step 2) {
        for (i in 0..4) {
            val p = ((t - i * .033f) * 1.34f).coerceIn(0f, 1f)
            val height = (.25f + (i % 3) * .103f) * d
            val reach = (.18f + .081f * i) * p * d
            val drop = point + Offset(side * reach, -4f * p * (1f - p) * height)
            drawCircle(if (i % 2 == 0) Color.White else TribeMint, (.024f + i * .006f) * foam * d, drop)
        }
    }
}
