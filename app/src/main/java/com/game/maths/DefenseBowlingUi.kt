package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val honey = Color(0xFFFFD368)
private val sparks = Color(0xFFFFF4AC)
private val cinder = Color(0xFFFF692B)
private val shell = Color(0xFF663922)

/** The same shell, face and markings are used on the card and during play. */
internal fun DrawScope.drawBowlingNut(kind: NutKind, c: Offset, r: Float) {
    val hot = kind == NutKind.EXPLOSIVE
    if (kind == NutKind.GIANT) {
        drawCircle(Color(0xFF153865), r, c)
        drawCircle(Color(0xFF72DEFC), r * .86f, c)
        drawCircle(Color(0xFF24436B), r * .65f, c)
        for (dx in listOf(-.3f, .1f)) for (sign in listOf(-1, 1))
            drawLine(Color.White, c + Offset(dx * r, sign * r * .28f),
                c + Offset((dx + .28f) * r, 0f), .1f * r, StrokeCap.Round)
        return
    }
    val rim = if (hot) Color(0xFF801F2D) else shell
    val grain = if (hot) honey else Color(0xFFA85D29)
    fun at(x: Float, y: Float) = c + Offset(x * r, y * r)
    drawCircle(rim, r, c)
    drawCircle(if (hot) Color(0xFFD83328) else Color(0xFFC18042), r * .92f, at(0f, -.025f))
    drawOval(if (hot) Color(0xFFFF6444) else Color(0xFFEBAF62), at(-.81f, -.91f), Size(1.56f * r, 1.58f * r))
    drawArc(if (hot) Color(0xFFFFAE65) else Color(0xFFFFDB95), 210f, 62f, false,
        at(-.79f, -.8f), Size(1.5f * r, 1.6f * r), style = Stroke(r * .1f, cap = StrokeCap.Round))
    for (side in -1..1 step 2) {
        val s = side.toFloat()
        if (hot) {
            drawLine(grain, at(s * .88f, -.2f), at(s * .62f, .16f), r * .12f)
            drawLine(grain, at(s * .62f, .16f), at(s * .83f, .12f), r * .12f)
            drawLine(grain, at(s * .83f, .12f), at(s * .52f, .63f), r * .12f)
        } else {
            drawArc(grain, if (side > 0) -27f else 139f, 68f, false,
                at(-.7f, -.92f), Size(1.4f * r, 1.92f * r), style = Stroke(r * .08f, cap = StrokeCap.Round))
        }
        val eye = at(s * .25f, -.1f)
        drawCircle(Color.White, r * .215f, eye)
        drawCircle(rim, r * .118f, eye + Offset(.045f * r, 0f))
        drawCircle(Color.White, r * .042f, eye + Offset(.085f * r, -.045f * r))
        if (hot) drawLine(rim, at(s * .07f, -.21f), at(s * .46f, -.44f), r * .115f, StrokeCap.Round)
    }
    drawArc(rim, 18f, 144f, false, at(-.28f, .12f), Size(.56f * r, .36f * r),
        style = Stroke(r * .09f, cap = StrokeCap.Round))
    if (!hot) drawRect(Color(0xFFFFF4E2), at(-.07f, .26f), Size(.15f * r, .16f * r))
}

internal fun DrawScope.drawRollingNut(nut: RollingNut, w: Float, h: Float) {
    val r = min(w, h) * if (nut.kind == NutKind.GIANT) .47f else .34f
    val ground = Offset(nut.x * w, (nut.lane + .85f) * h)
    val c = ground - Offset(0f, r * (1f + nut.lift * .64f))
    val shadow = r * (1f - .32f * nut.lift)
    drawOval(Color(0x55312521), ground - Offset(shadow, .18f * shadow), Size(shadow * 2, shadow * .36f))
    val hot = nut.kind == NutKind.EXPLOSIVE
    val trail = if (hot) cinder else sparks
    repeat(3) { i ->
        val p = (nut.x * 1.65f + i / 3f) % 1f
        val dust = ground - Offset((.5f + p * 1.36f) * r, (.12f + p * (.27f + .1f * i)) * r)
        drawCircle(trail.copy(alpha = .78f * (1f - p)), r * (.09f + p * .17f), dust)
    }
    val squash = .22f * nut.compression
    scale(1f - squash, 1f + squash * .55f, c) {
        // Convert the actual horizontal displacement into turns, including the stop on impact.
        rotate((nut.x - .2f) * w / r * (180f / Math.PI.toFloat()), c) {
            drawBowlingNut(nut.kind, c, r)
            repeat(2) { i ->
                drawArc(trail, i * 180f, 64f, false, c - Offset(1.1f * r, 1.1f * r),
                    Size(2.2f * r, 2.2f * r), style = Stroke(.055f * r, cap = StrokeCap.Round))
            }
        }
    }
}

internal fun DrawScope.drawNutImpact(c: Offset, maxRadius: Float, progress: Float, explosive: Boolean) {
    val expansion = (1f - 2.2f * progress).coerceAtLeast(0f)
    val radius = maxRadius * (1f - .8f * expansion * expansion)
    val fade = 1f - progress * progress
    if (explosive) {
        repeat(8) { i ->
            val angle = i * Math.PI.toFloat() / 4
            val plume = c + Offset(cos(angle), sin(angle)) * (radius * .58f)
            drawCircle(cinder.copy(alpha = .82f * fade), radius * .44f, plume)
            drawCircle(honey.copy(alpha = fade), radius * .29f, plume)
        }
        drawCircle(sparks.copy(alpha = fade), radius * .68f, c)
    }
    drawCircle((if (explosive) honey else Color.White).copy(alpha = fade), radius * .83f, c,
        style = Stroke(radius * (.04f + .14f * fade)))
    repeat(10) { i ->
        val angle = i * Math.PI.toFloat() / 5 + .18f
        val direction = Offset(cos(angle), sin(angle))
        val end = c + direction * (radius * (1.25f - .25f * (i % 2)))
        val chip = end + Offset(0f, progress * progress * radius * .68f)
        drawLine((if (i % 2 == 0) sparks else honey).copy(alpha = fade),
            end - direction * radius * .38f, end, radius * .1f, StrokeCap.Round)
        drawLine((if (explosive) cinder else shell).copy(alpha = fade), chip,
            chip + Offset(-direction.y, direction.x) * radius * .15f, radius * .09f, StrokeCap.Round)
    }
}
