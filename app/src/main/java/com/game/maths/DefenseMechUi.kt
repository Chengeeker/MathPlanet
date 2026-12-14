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

internal fun mechShell(stage: Int) = when (stage) {
    1 -> enamel
    2 -> Color(0xFF7493AD)
    3 -> Color(0xFF907C79)
    else -> Color(0xFFAD5944)
}

private fun smoothTravel(ms: Long): Float {
    val t = (ms / 540f).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** The roof rig crouches over a fixed impact point. The free-play rig has its own gait. */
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
    val shell = mechShell(phase)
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
        val thigh = pivot + (knee - pivot) * .66f
        drawLine(joint, pivot, thigh, .44f * unit, StrokeCap.Round)
        drawLine(gunmetal, pivot, thigh, .35f * unit, StrokeCap.Round)
        drawLine(shell, pivot, thigh, .24f * unit, StrokeCap.Round)
        piston(knee, foot, unit)
        if (side < 0 || phase < 3) {
            drawLine(shell, knee, foot, unit * .36f, StrokeCap.Round)
            drawLine(rim, knee - Offset(.12f * unit, 0f), foot - Offset(.12f * unit, 0f),
                unit * .04f, StrokeCap.Round)
        } else {
            // A torn insulated cable remains after the right greave is knocked off.
            val cable = knee + (foot - knee) * .56f + Offset(.16f * unit, 0f)
            drawLine(joint, knee, cable, .11f * unit, StrokeCap.Round)
            drawLine(hot, knee, cable, .046f * unit, StrokeCap.Round)
            drawCircle(amber, .038f * unit, cable)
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
    drawLine(joint, hip, head, 1.12f * unit, StrokeCap.Round)
    drawLine(gunmetal, hip, head, .98f * unit, StrokeCap.Round)
    drawRoundRect(joint, hip - Offset(.61f, .50f) * unit, Size(1.22f * unit, .72f * unit),
        CornerRadius(.23f * unit))
    drawRoundRect(shell, hip - Offset(.55f, .44f) * unit, Size(1.10f * unit, .60f * unit),
        CornerRadius(.18f * unit))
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
        val gauntlet = claw + (elbow - claw) * .45f
        drawLine(joint, gauntlet, claw, .42f * unit, StrokeCap.Round)
        drawLine(shell, gauntlet, claw, .32f * unit, StrokeCap.Round)
        drawCircle(joint, .27f * unit, elbow)
        drawCircle(shell, .21f * unit, elbow)
        drawCircle(gunmetal, .14f * unit, elbow)
        drawCircle(if (phase == 4) hot else amber, .086f * unit, elbow)
        val reach = .23f * unit * (1f - 2f * bow)
        for (finger in -1..1 step 2) {
            val tip = claw + Offset(finger * unit * .13f, reach)
            val hook = tip + Offset(-finger * .07f * unit, reach * .37f)
            drawLine(joint, claw, tip, .20f * unit, StrokeCap.Round)
            drawLine(joint, tip, hook, .15f * unit, StrokeCap.Round)
            drawLine(amber, claw, tip, .105f * unit, StrokeCap.Round)
            drawLine(amber, tip, hook, .065f * unit, StrokeCap.Round)
        }
        drawCircle(joint, .16f * unit, claw)
        drawCircle(shell, .1f * unit, claw)
    }
    withTransform({
        translate(head.x, head.y)
        rotate(-13f * bow + 4f * recoil, Offset.Zero)
        scale(unit, unit, Offset.Zero)
    }) {
        drawMechCabin(phase, pulse, bow, flash, boss.staggerMs > 0, boss.vulnerable)
    }
    if (phase >= 3) drawExhaust(head, unit, now, phase == 4)
}

private fun DrawScope.piston(a: Offset, b: Offset, unit: Float) {
    drawLine(joint, a, b, .32f * unit, StrokeCap.Round)
    drawLine(rim, a, b, .15f * unit, StrokeCap.Round)
    drawLine(gunmetal, a, a + (b - a) * .45f, .24f * unit, StrokeCap.Round)
}

// Fixed local contours. Both rigs carry the same star crest and the same pilot.
private object CabinArt {
    val crest = Path().apply {
        moveTo(0f, -.15f)
        lineTo(.046f, -.05f)
        lineTo(.16f, 0f)
        lineTo(.046f, .05f)
        lineTo(0f, .15f)
        lineTo(-.046f, .05f)
        lineTo(-.16f, 0f)
        lineTo(-.046f, -.05f)
        close()
    }
    val brow = Path().apply {
        moveTo(-.76f, .43f)
        quadraticTo(-.65f, 0f, -.27f, 0f)
        lineTo(.25f, 0f)
        quadraticTo(.68f, 0f, .76f, .43f)
        lineTo(.54f, .53f)
        lineTo(0f, .60f)
        lineTo(-.57f, .53f)
        close()
    }
    val fracture = Path().apply {
        moveTo(.31f, 0f)
        lineTo(.23f, .15f)
        lineTo(.43f, .19f)
        lineTo(.32f, .37f)
        lineTo(.50f, .53f)
    }
    val fringe = Path().apply {
        moveTo(-.37f, -.15f)
        lineTo(-.43f, -.36f)
        lineTo(-.25f, -.33f)
        lineTo(-.28f, -.49f)
        lineTo(-.065f, -.40f)
        lineTo(.08f, -.56f)
        lineTo(.13f, -.4f)
        lineTo(.32f, -.48f)
        lineTo(.31f, -.32f)
        lineTo(.44f, -.30f)
        lineTo(.34f, -.14f)
        lineTo(.14f, -.29f)
        lineTo(.05f, -.20f)
        lineTo(-.11f, -.30f)
        close()
    }
}

private fun DrawScope.drawPilot(phase: Int, pulse: Float, stunned: Boolean, flash: Float) {
    val mint = Color(0xFFA9DC90)
    val shadow = Color(0xFF62A580)
    val strained = phase >= 3 || stunned || flash > .4f
    // The driver sits behind the retractable jaw, with both hands on the controls.
    drawOval(joint, Offset(-.39f, .20f), Size(.78f, .36f))
    drawOval(rim, Offset(-.32f, .24f), Size(.64f, .28f))
    for (side in -1..1 step 2) {
        val grip = Offset(side * .27f, .39f)
        drawLine(joint, grip, Offset(.16f * side, .52f), .086f, StrokeCap.Round)
        drawCircle(joint, .097f, grip)
        drawCircle(mint, .069f, grip)
    }
    withTransform({ translate(-.025f, .018f * pulse) }) {
        drawCircle(joint, .42f, Offset.Zero)
        drawCircle(shadow, .39f, Offset.Zero)
        drawOval(mint, Offset(-.38f, -.34f), Size(.70f, .65f))
        drawPath(CabinArt.fringe, rim)
        drawPath(CabinArt.fringe, joint, style = Stroke(.032f, join = StrokeJoin.Round))
        for (side in -1..1 step 2) {
            val ear = Offset(.395f * side, .013f)
            drawRoundRect(joint, ear - Offset(.083f, .138f), Size(.166f, .276f), CornerRadius(.072f))
            drawCircle(amber, .050f, ear)
            val eye = Offset(.173f * side - .034f, -.056f)
            drawCircle(joint, .183f, eye)
            drawCircle(amber, .151f, eye)
            drawCircle(Color(0xFFFFF7DB), .126f, eye)
            if (flash > .45f || stunned) {
                for (s in -1..1 step 2) {
                    drawLine(joint, eye + Offset(.072f * side, .063f * s), eye - Offset(.049f * side, 0f),
                        .036f, StrokeCap.Round)
                }
            } else {
                val pupil = eye + Offset(-.037f, .012f)
                drawCircle(joint, if (strained) .047f else .076f, pupil)
                drawCircle(Color.White, .023f, pupil - Offset(.02f, .025f))
                val brow = if (strained) .04f else -.04f
                drawLine(joint, eye + Offset(.10f * side, -.12f + brow),
                    eye - Offset(.09f * side, .12f + brow), .044f, StrokeCap.Round)
            }
        }
        if (strained) {
            drawOval(joint, Offset(-.15f, .135f), Size(.17f, .145f))
            drawOval(hot, Offset(-.115f, .217f), Size(.105f, .052f))
        } else {
            drawRoundRect(joint, Offset(-.206f, .132f), Size(.29f, .106f), CornerRadius(.05f))
            drawRoundRect(Color.White, Offset(-.17f, .145f), Size(.087f, .055f), CornerRadius(.013f))
        }
        drawLine(joint, Offset(.38f, .09f), Offset(.21f, .188f), .036f, StrokeCap.Round)
        drawCircle(joint, .047f, Offset(.175f, .188f))
    }
}

internal fun DrawScope.drawMechCabin(
    phase: Int, pulse: Float, bow: Float = 0f, flash: Float = 0f,
    stunned: Boolean = false, vulnerable: Boolean = false
) {
    val shell = mechShell(phase)
    val lamp = when {
        stunned -> cyan
        phase == 4 -> hot
        vulnerable -> amber
        else -> cyan
    }
    drawCircle(joint, .82f, Offset.Zero)
    drawCircle(gunmetal, .75f, Offset.Zero)
    drawCircle(if (vulnerable) Color(0xFF8B3D29) else joint, .67f, Offset.Zero)
    drawCircle(lamp, .61f, Offset.Zero, style = Stroke(.055f))
    drawCircle(Color(0xFF34637A), .565f, Offset.Zero)
    drawPilot(phase, pulse, stunned, flash)
    drawArc(rim.copy(alpha = .85f), 200f, 46f, false, Offset(-.537f, -.537f), Size(1.074f, 1.074f),
        style = Stroke(.036f, cap = StrokeCap.Round))

    val top = -.85f - bow * .37f
    val bottom = .296f + bow * .335f
    withTransform({ translate(0f, top) }) {
        drawPath(CabinArt.brow, shell)
        drawPath(CabinArt.brow, joint, style = Stroke(.063f, join = StrokeJoin.Round))
        drawLine(rim, Offset(-.28f, .09f), Offset(.12f, .09f), .039f, StrokeCap.Round)
        drawLine(joint, Offset(-.53f, .351f), Offset(.53f, .351f), .135f, StrokeCap.Round)
        drawLine(lamp, Offset(-.53f, .351f), Offset(.53f, .351f), .056f, StrokeCap.Round)
        withTransform({ translate(0f, .351f) }) {
            drawCircle(joint, .215f, Offset.Zero)
            drawCircle(gunmetal, .177f, Offset.Zero)
            drawPath(CabinArt.crest, amber)
        }
        if (phase >= 2) {
            drawPath(CabinArt.fracture, joint, style = Stroke(.072f, join = StrokeJoin.Round))
            if (phase >= 3) drawPath(CabinArt.fracture, hot, style = Stroke(.032f))
        }
    }
    drawRoundRect(joint, Offset(-.735f, bottom), Size(1.47f, .55f), CornerRadius(.20f))
    drawRoundRect(shell, Offset(-.675f, bottom + .057f), Size(1.35f, .43f), CornerRadius(.15f))
    drawRoundRect(joint, Offset(-.47f, bottom + .107f), Size(.94f, .33f), CornerRadius(.105f))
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
    if (phase == 4) {
        drawLine(joint, Offset(-.59f, bottom + .11f), Offset(-.37f, bottom + .51f), .10f, StrokeCap.Round)
        drawLine(amber, Offset(-.59f, bottom + .11f), Offset(-.37f, bottom + .51f), .037f)
    }
    if (vulnerable) {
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
            val extent = min(1f, (RoofMech.ORB_START_X - x) * 1.6f)
            val trail = center + Offset((.7f + t * extent) * r, sin(4f * i + t * 2f) * r * .57f)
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
