package com.game.maths

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

private val joint = Color(0xFF17263C)
private val gunmetal = Color(0xFF364E69)
private val enamel = Color(0xFF80ADC5)
private val rim = Color(0xFFD3F1F3)
private val amber = Color(0xFFFFBC50)
private val hot = Color(0xFFFF653E)
private val cyan = Color(0xFF63EBFF)

private fun smoothTravel(ms: Long): Float {
    val t = (ms / 540f).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Stationary roof finale only. Keep the free-play walker on its own small sprite. */
internal fun DrawScope.drawFinaleMech(boss: RoofMech, now: Long, w: Float, h: Float) {
    // The counter extends exposedMs, but must never restart the descent animation.
    val bow = if (boss.vulnerable)
        smoothTravel(min(now - boss.castStartedAtMs, boss.exposedMs)) else 0f
    val flash = boss.hitMs / 160f
    val recoil = 4f * flash * (1f - flash)
    val pulse = sin((now % 1200L) * (2f * PI.toFloat() / 1200f))
    val idle = .025f * pulse * (1f - bow)
    val unit = min(.94f * w, 1.08f * h)
    val phase = boss.phase
    val shell = when (phase) {
        1 -> enamel
        2 -> Color(0xFF7493AD)
        3 -> Color(0xFF907C79)
        else -> Color(0xFFAD5944)
    }
    val hip = Offset((8f + .12f * bow) * w, (2.38f + idle + 1.04f * bow) * h)
    // Every lobbed shot aimed at the mech lands at (7.9, 2.5).
    val head = Offset((8.03f - .13f * bow) * w + .065f * recoil * unit,
        (1.09f + idle + 1.41f * bow) * h - .04f * recoil * unit)
    drawOval(joint.copy(alpha = .53f), Offset(7.02f * w, 4.47f * h), Size(1.96f * w, .45f * h))
    for (side in -1..1 step 2) {
        val foot = Offset((8f + side * .51f) * w, 4.56f * h)
        val knee = Offset((8f + side * (.49f + .18f * bow)) * w, (3.38f + .6f * bow) * h)
        val pivot = hip + Offset(side * .24f * unit, 0f)
        piston(pivot, knee, unit)
        piston(knee, foot, unit)
        if (side < 0 || phase < 3) {
            drawLine(shell, knee, foot, unit * .36f, StrokeCap.Round)
            drawLine(rim, knee - Offset(.12f * unit, 0f), foot - Offset(.12f * unit, 0f),
                unit * .04f, StrokeCap.Round)
        }
        drawCircle(joint, .25f * unit, knee)
        drawCircle(gunmetal, .20f * unit, knee)
        drawCircle(if (phase == 4) hot else amber, .115f * unit, knee)
        drawCircle(joint, .05f * unit, knee)
        drawRoundRect(joint, foot - Offset(.42f, .26f) * unit, Size(.8f * unit, .48f * unit), CornerRadius(.13f * unit))
        drawRoundRect(shell, foot - Offset(.38f, .21f) * unit, Size(.72f * unit, .27f * unit), CornerRadius(.09f * unit))
        repeat(3) { i ->
            val start = foot + Offset(-.28f + i * .17f, .01f) * unit
            drawLine(joint, start, start + Offset(.07f, -.15f) * unit, .057f * unit, StrokeCap.Round)
        }
    }
    // The waist sinks as the knees spread. The cylinder shortens behind the opened jaw.
    drawLine(joint, hip, head, .94f * unit, StrokeCap.Round)
    drawLine(gunmetal, hip, head, .78f * unit, StrokeCap.Round)
    for (i in 0..2) {
        val c = hip + Offset(0f, .04f - i * .19f) * unit
        drawLine(joint, c - Offset(.30f * unit, 0f), c + Offset(.30f * unit, 0f), unit * .115f, StrokeCap.Round)
        drawLine(if (phase >= 3) hot else cyan, c - Offset(.22f * unit, 0f), c + Offset(.22f * unit, 0f),
            unit * .048f, StrokeCap.Round)
    }
    // Servo arms fold up behind the head as the cockpit pitches towards the lawn.
    for (side in -1..1 step 2) {
        val elbow = Offset((8f + side * .71f) * w, (2.05f + .33f * bow + idle) * h)
        val claw = Offset((8f + side * .69f) * w, (2.73f - 1.21f * bow + idle) * h)
        piston(hip, elbow, unit * .83f)
        piston(elbow, claw, unit * .83f)
        drawCircle(joint, .22f * unit, elbow)
        drawCircle(shell, .17f * unit, elbow)
        drawCircle(amber, .08f * unit, elbow)
        val reach = .23f * unit * (1f - 2f * bow)
        for (finger in -1..1 step 2) {
            val tip = claw + Offset(finger * unit * .13f, reach)
            drawLine(joint, claw, tip, .17f * unit, StrokeCap.Round)
            drawLine(amber, claw, tip, .09f * unit, StrokeCap.Round)
        }
        drawCircle(joint, .16f * unit, claw)
        drawCircle(shell, .1f * unit, claw)
    }
    withTransform({
        translate(head.x, head.y)
        rotate(-13f * bow + 4f * recoil, Offset.Zero)
        scale(unit, unit, Offset.Zero)
    }) {
        drawCockpit(boss, shell, bow, pulse, flash)
    }
    if (phase >= 3) drawExhaust(head, unit, now, phase == 4)
}

private fun DrawScope.piston(a: Offset, b: Offset, unit: Float) {
    drawLine(joint, a, b, .32f * unit, StrokeCap.Round)
    drawLine(rim, a, b, .15f * unit, StrokeCap.Round)
    drawLine(gunmetal, a, a + (b - a) * .45f, .24f * unit, StrokeCap.Round)
}

/** Local coordinates in units of the head radius. The pilot stays in the same seat
 * while the two halves of the protective mask separate to expose the amber target. */
private fun DrawScope.drawCockpit(boss: RoofMech, shell: Color, bow: Float, pulse: Float, flash: Float) {
    val phase = boss.phase
    val stunned = boss.staggerMs > 0
    val lamp = when {
        stunned -> cyan
        phase == 4 -> hot
        boss.vulnerable -> amber
        else -> cyan
    }
    drawCircle(joint, .82f, Offset.Zero)
    drawCircle(gunmetal, .75f, Offset.Zero)
    drawCircle(if (boss.vulnerable) Color(0xFF8B3D29) else joint, .65f, Offset.Zero)
    drawCircle(lamp, .61f, Offset.Zero, style = Stroke(.055f))
    drawCircle(Color(0xFF34637A), .52f, Offset.Zero)
    // Mint-green pilot with dark earcups, glancing down the lanes to the left.
    val face = Offset(-.035f, .025f + pulse * .014f)
    drawCircle(joint, .42f, face)
    drawCircle(Color(0xFF9BBA78), .38f, face)
    drawCircle(Color(0xFFBFD889), .336f, face - Offset(.028f, .036f))
    for (sign in -1..1 step 2) {
        val ear = face + Offset(.37f * sign, .018f)
        drawRoundRect(joint, ear - Offset(.082f, .145f), Size(.164f, .29f), CornerRadius(.07f))
        drawCircle(amber, .048f, ear)
        val eye = face + Offset(.135f * sign, -.06f)
        if (flash > .5f || stunned) {
            drawLine(joint, eye + Offset(.072f * sign, -.064f), eye - Offset(.048f * sign, 0f), .036f, StrokeCap.Round)
            drawLine(joint, eye + Offset(.072f * sign, .064f), eye - Offset(.048f * sign, 0f), .036f, StrokeCap.Round)
        } else {
            drawOval(Color.White, eye - Offset(.121f, .144f), Size(.242f, .288f))
            drawCircle(joint, .075f, eye - Offset(.038f, -.012f))
            drawCircle(Color.White, .023f, eye - Offset(.052f, .019f))
            val slope = if (phase >= 3) .048f else -.06f
            drawLine(joint, eye + Offset(.082f * sign, -.126f + slope),
                eye - Offset(.095f * sign, .126f + slope), .037f, StrokeCap.Round)
        }
    }
    drawOval(joint, face + Offset(-.104f, .122f), Size(.16f, if (phase >= 3 || stunned) .14f else .07f))
    drawArc(rim.copy(alpha = .85f), 206f, 59f, false, Offset(-.48f, -.48f), Size(.96f, .96f),
        style = Stroke(.036f, cap = StrokeCap.Round))

    val top = -.81f - bow * .41f
    val bottom = .14f + bow * .49f
    // A low brow and a slotted chin make a closed, armoured face while upright.
    val brow = Path().apply {
        moveTo(-.78f, top + .48f)
        quadraticTo(-.62f, top - .05f, -.22f, top)
        lineTo(.27f, top)
        quadraticTo(.65f, top, .76f, top + .48f)
        lineTo(.56f, top + .63f)
        lineTo(0f, top + .71f)
        lineTo(-.60f, top + .60f)
        close()
    }
    drawPath(brow, shell)
    drawPath(brow, joint, style = Stroke(.058f, join = StrokeJoin.Round))
    drawLine(rim, Offset(-.27f, top + .10f), Offset(.12f, top + .10f), .039f, StrokeCap.Round)
    drawRoundRect(joint, Offset(-.23f, top + .235f), Size(.46f, .22f), CornerRadius(.105f))
    drawLine(lamp, Offset(-.126f, top + .345f), Offset(.126f, top + .345f), .095f, StrokeCap.Round)
    drawRoundRect(joint, Offset(-.77f, bottom), Size(1.54f, .62f), CornerRadius(.20f))
    drawRoundRect(shell, Offset(-.70f, bottom + .064f), Size(1.40f, .49f), CornerRadius(.157f))
    drawRoundRect(joint, Offset(-.47f, bottom + .132f), Size(.94f, .35f), CornerRadius(.105f))
    for (i in -2..2) {
        val x = i * .172f
        if (phase >= 3 && i >= 1) {
            drawLine(hot, Offset(x, bottom + .22f), Offset(x - .08f, bottom + .39f), .052f, StrokeCap.Round)
        } else {
            drawLine(rim, Offset(x, bottom + .215f), Offset(x, bottom + .38f), .095f, StrokeCap.Round)
        }
    }
    for (side in -1..1 step 2) {
        val axis = Offset(side * .71f, -.04f)
        drawCircle(joint, .17f, axis)
        drawCircle(if (side > 0 && phase >= 3) hot else amber, .114f, axis)
        drawCircle(gunmetal, .046f, axis)
    }
    if (phase >= 2) {
        val crack = Path().apply {
            moveTo(.32f, top)
            lineTo(.23f, top + .18f)
            lineTo(.43f, top + .20f)
            lineTo(.31f, top + .43f)
            lineTo(.55f, top + .60f)
        }
        drawPath(crack, joint, style = Stroke(.067f, join = StrokeJoin.Round))
        if (phase >= 3) drawPath(crack, hot, style = Stroke(.028f))
    }
    if (phase == 4) {
        drawLine(joint, Offset(-.59f, bottom + .11f), Offset(-.37f, bottom + .60f), .10f, StrokeCap.Round)
        drawLine(amber, Offset(-.59f, bottom + .11f), Offset(-.37f, bottom + .60f), .037f)
    }
    if (boss.vulnerable) {
        // A segmented ring marks the open cockpit independently of the orb colour.
        val radius = .70f + .025f * pulse
        val ring = if (stunned) cyan else amber
        repeat(4) { i ->
            drawArc(ring, i * 90f + 13f, 64f, false, Offset(-radius, -radius), Size(radius * 2, radius * 2),
                style = Stroke(.061f, cap = StrokeCap.Round))
        }
    }
    if (flash > 0f) {
        drawCircle(Color.White.copy(alpha = flash * .58f), .57f, Offset.Zero)
        repeat(7) { i ->
            rotate(i * 51.43f, Offset.Zero) {
                val start = .42f + .36f * (1f - flash)
                drawLine(Color.White.copy(alpha = flash), Offset(0f, start), Offset(0f, start + .22f),
                    .055f, StrokeCap.Round)
            }
        }
    }
}

// The countdown ring stays anchored to the affected row, including when the pilot
// is in a different lane. Trailing motes appear only once the orb is moving left.
internal fun DrawScope.drawMechOrb(boss: RoofMech, center: Offset, cell: Float) {
    val charge = 1f - boss.warningMs.toFloat() / RoofMech.CHARGE_MS
    val r = .47f * cell
    val fire = boss.kind == OrbKind.FIRE
    val glow = if (fire) hot else cyan
    val x = boss.ballX
    if (x == null) {
        drawCircle(joint, r, center, style = Stroke(.091f * r))
        drawArc(glow, -90f, 360f * charge, false, center - Offset(r, r),
            Size(r * 2, r * 2), style = Stroke(.078f * r, cap = StrokeCap.Round))
    } else {
        repeat(5) { i ->
            val t = ((RoofMech.ORB_START_X - x) * .93f + i * .20f) % 1f
            val trail = center + Offset((.7f + t) * r, sin(4f * i + t * 2f) * r * .57f)
            drawCircle(glow.copy(alpha = .85f * (1f - t)), r * (.19f - .13f * t), trail)
        }
    }
    val radius = r * (.5f + .50f * charge)
    withTransform({
        translate(center.x, center.y)
        scale(radius, radius, Offset.Zero)
    }) {
        drawCircle(glow.copy(alpha = .26f), 1.12f, Offset.Zero)
        drawCircle(joint, .97f, Offset.Zero)
        drawCircle(glow, .89f, Offset.Zero)
        drawCircle(if (fire) Color(0xFFDA3628) else Color(0xFF287FC0), .74f, Offset.Zero)
        if (fire) {
            val flame = Path().apply {
                moveTo(-.09f, -.70f)
                quadraticTo(.43f, -.34f, .28f, .025f)
                quadraticTo(.46f, -.04f, .46f, -.22f)
                cubicTo(.93f, .70f, -.46f, .99f, -.55f, .22f)
                quadraticTo(-.60f, -.04f, -.31f, -.31f)
                lineTo(-.30f, -.10f)
                quadraticTo(.005f, -.30f, -.09f, -.70f)
                close()
            }
            drawPath(flame, Color(0xFFFFDB5D))
            drawOval(Color.White, Offset(-.29f, .085f), Size(.50f, .52f))
        } else {
            repeat(6) { i ->
                rotate(60f * i, Offset.Zero) {
                    drawLine(Color.White, Offset.Zero, Offset(0f, -.65f), .086f, StrokeCap.Round)
                    for (side in -1..1 step 2) drawLine(Color.White, Offset(0f, -.31f),
                        Offset(.16f * side, -.50f), .078f, StrokeCap.Round)
                }
            }
        }
    }
}

private fun DrawScope.drawExhaust(head: Offset, unit: Float, now: Long, critical: Boolean) {
    val vent = head + Offset(.60f, -.45f) * unit
    repeat(if (critical) 7 else 4) { i ->
        val t = ((now + i * 173L) % 1150L) / 1150f
        val drift = .077f * sin(8f * t + i)
        val puff = vent + Offset(drift, -t * 1.06f) * unit
        drawCircle(joint.copy(alpha = (1f - t) * .77f), (.065f + .19f * t) * unit, puff)
        if (critical) drawCircle(if (i % 2 == 0) amber else hot, .05f * unit * (1f - t),
            puff + Offset(.12f * unit, 0f))
    }
}
