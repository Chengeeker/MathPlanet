package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// Same local origin for the animated lip and the projectile. The cheek takes the recoil.
internal fun graftMuzzle(center: Offset, radius: Float) = center + Offset(-1.24f * radius, -.50f * radius)

private val ink = Color(0xFF263540)
private val leaf = Color(0xFF288459)
private val skin = Color(0xFFA8C477)
private val highlight = Color(0xFFFFF5C9)
private val outline = Stroke(.062f, cap = StrokeCap.Round, join = StrokeJoin.Round)

// Unit-radius paths, drawn in the local coordinate system of each joint.
private object GraftPaths {
    val jacket = Path().apply {
        moveTo(-.42f, .02f)
        quadraticTo(.02f, -.28f, .46f, .03f)
        lineTo(.64f, .76f)
        lineTo(.38f, .68f)
        lineTo(.35f, .85f)
        lineTo(-.08f, .78f)
        lineTo(-.24f, .86f)
        lineTo(-.45f, .69f)
        close()
    }
    val pennant = Path().apply {
        moveTo(.88f, -1.43f)
        lineTo(1.57f, -1.28f)
        lineTo(1.36f, -1.10f)
        lineTo(1.51f, -.90f)
        lineTo(.84f, -.96f)
        close()
    }
    val sprout = Path().apply {
        moveTo(0f, 0f)
        cubicTo(-.05f, -.38f, .32f, -.53f, .76f, -.47f)
        quadraticTo(.50f, -.02f, 0f, 0f)
        close()
    }
    val pea = Path().apply {
        moveTo(-.73f, -.46f)
        cubicTo(-.81f, -1.29f, .06f, -1.65f, .57f, -1.11f)
        cubicTo(.95f, -.69f, .78f, -.03f, .29f, .14f)
        quadraticTo(-.51f, .38f, -.73f, -.46f)
        close()
    }
    val neck = Path().apply {
        moveTo(-1.24f, -.81f)
        quadraticTo(-.88f, -.65f, -.51f, -.73f)
        quadraticTo(-.61f, -.54f, -.48f, -.28f)
        quadraticTo(-.95f, -.39f, -1.24f, -.19f)
        close()
    }
    val shell = Path().apply {
        moveTo(-.68f, -.17f)
        cubicTo(-.84f, -.57f, -.78f, -1.36f, -.28f, -1.34f)
        quadraticTo(-.04f, -1.55f, .26f, -1.36f)
        cubicTo(.86f, -1.36f, .91f, -.44f, .58f, -.04f)
        cubicTo(.29f, .32f, -.55f, .27f, -.68f, -.17f)
        close()
    }
    val pepper = Path().apply {
        moveTo(-.93f, -.07f)
        cubicTo(-.39f, -.45f, -.81f, -1.25f, -.06f, -1.31f)
        cubicTo(.74f, -1.43f, .96f, -.35f, .41f, .02f)
        cubicTo(.10f, .26f, -.54f, .25f, -.93f, -.07f)
        close()
    }
}

private fun DrawScope.oval(c: Color, x: Float, y: Float, rx: Float, ry: Float) =
    drawOval(c, Offset(x - rx, y - ry), Size(2f * rx, 2f * ry))

private fun DrawScope.line(c: Color, ax: Float, ay: Float, bx: Float, by: Float, width: Float) =
    drawLine(c, Offset(ax, ay), Offset(bx, by), width, StrokeCap.Round)

private fun DrawScope.shape(path: Path, fill: Color) {
    drawPath(path, fill)
    drawPath(path, ink, style = outline)
}

internal fun DrawScope.drawGraftZombie(
    zombie: DefenseZombieUnit, center: Offset, radius: Float, frame: Int,
    charge: Float = 0f, recoil: Float = 0f, swimming: Boolean = false
) {
    val bud = zombie.bud ?: return
    val winding = charge.coerceIn(0f, 1f)
    val kick = recoil.coerceIn(0f, 1f)
    // Footfall follows distance travelled so a stopped or frozen unit cannot walk in place.
    val gait = zombie.id.toFloat() - zombie.x * 24f
    val step = sin(gait)
    val lift = cos(gait)
    val ripple = if (swimming) sin(zombie.specialMs * .005f + zombie.id) else 0f
    val rise = if (swimming) ripple * .06f else -.055f * abs(step)
    val bite = sin((zombie.actionMs / 260f).coerceIn(0f, 1f) * 3.14159f)
    val lunge = .12f * kick - .12f * bite
    withTransform({
        translate(center.x, center.y)
        scale(radius, radius, Offset.Zero)
    }) {
        if (swimming) {
            oval(Color(0x6649A6BA), 0f, .99f, 1.14f, .23f)
            oval(Color(0xFFCB7337), 0f, .73f + rise, 1.04f, .31f)
        } else {
            oval(Color(0x402B4040), .02f, 1.11f, .83f, .14f)
            for (side in -1..1 step 2) {
                val foot = .28f * side + .23f * side * step
                val heel = 1.07f - .13f * (-side * lift).coerceAtLeast(0f)
                line(ink, side * .20f, .64f, foot, heel, .29f)
                line(Color(0xFF52657D), side * .20f, .63f, foot, heel, .18f)
                oval(ink, foot - .09f, heel, .25f, .11f)
            }
        }
        withTransform({ translate(lunge * .52f, rise) }) {
            val hand = .35f + .13f * step - .08f * bite
            line(ink, -.25f, .25f, -.90f, hand, .26f)
            line(Color(0xFF655052), -.25f, .25f, -.90f, hand, .17f)
            oval(ink, -.96f, hand, .23f, .15f)
            oval(skin, -.96f, hand, .18f, .11f)
            shape(GraftPaths.jacket, if (zombie.friendly) leaf else Color(0xFF87604D))
            line(Color(0xFFD5B77B), -.32f, .16f, -.19f, .33f, .09f)
            line(Color(0xFFD5B77B), .04f, .17f, -.19f, .33f, .09f)
            line(ink, -.19f, .36f, -.30f, .68f, .19f)
            line(Color(0xFFEF6252), -.19f, .36f, -.30f, .68f, .12f)
            if (zombie.type == ZombieKind.SIGNAL) {
                line(ink, .63f, .68f, .89f, -1.47f, .10f)
                shape(GraftPaths.pennant, Color(0xFFE45455))
                drawCircle(highlight, .095f, Offset(1.12f, -1.18f))
            }
            val wrist = if (zombie.type == ZombieKind.SIGNAL) .64f else .12f + step * .18f
            line(ink, .37f, .18f, .55f, .52f, .31f)
            line(ink, .55f, .52f, wrist, .60f, .26f)
            line(Color(0xFFAE805F), .37f, .18f, .55f, .52f, .21f)
            line(Color(0xFFAE805F), .55f, .52f, wrist, .60f, .16f)
            oval(ink, wrist, .60f, .18f, .16f)
            oval(skin, wrist, .60f, .135f, .12f)
            if (zombie.type == ZombieKind.SHELL && !zombie.equipmentRemoved && zombie.armor > 0) {
                line(ink, .34f, .17f, .50f, .39f, .42f)
                line(Color(0xFFF68633), .34f, .17f, .50f, .39f, .32f)
                line(highlight, .33f, .38f, .56f, .22f, .075f)
            }
            if (swimming) {
                drawArc(ink, 0f, 180f, false, Offset(-.91f, .39f), Size(1.82f, .58f), style = Stroke(.36f))
                drawArc(Color(0xFFFFC355), 0f, 180f, false, Offset(-.91f, .39f), Size(1.82f, .58f), style = Stroke(.26f))
                drawCircle(Color(0xFFFFDA71), .24f, Offset(-.81f, .65f))
                oval(Color(0xFFDA713C), -1.03f, .69f, .16f, .08f)
                drawCircle(ink, .05f, Offset(-.88f, .58f))
                line(Color(0xFFACF3FA), .25f, 1.13f, .79f + .12f * ripple, 1.13f, .055f)
            }
        }
        withTransform({ translate(lunge, rise) }) {
            when (bud) {
                DefensePlant.WALL -> shellHead(zombie.armor, bite)
                DefensePlant.JALAPENO -> pepperHead(winding, frame, bite)
                else -> peaHead(bud == DefensePlant.DOUBLE, winding, kick)
            }
        }
        if (bud == DefensePlant.PEA || bud == DefensePlant.DOUBLE) {
            drawLeftMuzzle(bud == DefensePlant.DOUBLE, winding, kick)
        }
    }
}

private fun DrawScope.sprout(x: Float, y: Float, angle: Float) {
    withTransform({ translate(x, y); rotate(angle, Offset.Zero) }) {
        shape(GraftPaths.sprout, leaf)
        line(Color(0xFF8AD36A), .12f, -.10f, .51f, -.35f, .05f)
    }
}

private fun DrawScope.eye(x: Float, y: Float, size: Float, tilt: Float) {
    oval(ink, x, y, size, size * 1.16f)
    oval(highlight, x, y, size * .82f, size * .98f)
    drawCircle(ink, size * .45f, Offset(x - size * .36f, y + size * .10f))
    drawCircle(Color.White, size * .13f, Offset(x - size * .23f, y - size * .05f))
    line(ink, x - size * .84f, y - size * .90f + tilt, x + size * .78f, y - size * .90f - tilt, .075f)
}

private fun DrawScope.peaHead(double: Boolean, charge: Float, kick: Float) {
    sprout(.39f, -.90f, if (double) 4f + 12f * kick else 22f + 9f * kick)
    if (double) sprout(.52f, -.70f, 37f + 16f * kick)
    val colour = if (double) Color(0xFF34AA82) else Color(0xFF84C951)
    val light = if (double) Color(0xFF6DE6A9) else Color(0xFFA8E36A)
    withTransform({ scale(1f + .07f * charge, 1f + .08f * charge - .06f * kick, Offset.Zero) }) {
        shape(GraftPaths.pea, colour)
        oval(light, -.08f, -.78f, .55f, .50f)
        oval(highlight, -.20f, -1.17f, .14f, .045f)
        eye(-.46f, -.85f, .15f, -.04f)
        eye(.02f, -.74f, .26f, (if (double) .11f else .04f) + .06f * charge)
        oval(leaf, .45f, -.36f, .10f, .07f)
        oval(leaf, .33f, -.21f, .055f, .04f)
        line(ink, -.37f, -.21f, -.06f, -.18f, .07f)
        line(highlight, -.26f, -.16f, -.25f, -.06f, .09f)
    }
}

private fun DrawScope.drawLeftMuzzle(double: Boolean, charge: Float, kick: Float) {
    val mouth = graftMuzzle(Offset.Zero, 1f)
    val light = if (double) Color(0xFF85F1BD) else Color(0xFFAEED68)
    val fill = if (double) Color(0xFF2EA882) else Color(0xFF84C951)
    drawPath(GraftPaths.neck, fill)
    line(ink, -1.22f, -.80f, -.61f, -.71f, .059f)
    line(ink, -1.21f, -.21f, -.48f, -.29f, .059f)
    if (double) {
        line(ink, -.83f, -.76f, -.83f, -.26f, .15f)
        line(highlight, -.83f, -.74f, -.83f, -.28f, .08f)
    }
    val flare = .05f * charge + .09f * kick
    oval(ink, mouth.x, mouth.y, .241f + flare, .39f + flare)
    oval(light, mouth.x, mouth.y, .188f + flare, .33f + flare)
    oval(Color(0xFF183635), mouth.x, mouth.y, .12f + flare, .25f + flare)
    if (charge > 0f) {
        oval(light, mouth.x, mouth.y, .115f * charge, .16f * charge)
        drawCircle(highlight, .064f * charge, mouth)
    }
    if (kick > 0f) {
        for (sign in -1..1 step 2) {
            line(highlight, -1.49f, -.5f + sign * .18f, -1.49f - kick * .22f, -.50f + sign * .32f, .068f * kick)
        }
    }
}

private fun DrawScope.jaw(bite: Float) {
    oval(ink, -.21f, -.20f, .32f, .10f + .09f * bite)
    line(highlight, -.37f, -.27f, -.36f, -.20f, .095f)
    line(highlight, -.10f, -.14f + .06f * bite, -.09f, -.20f + .06f * bite, .10f)
}

private fun DrawScope.shellHead(armor: Int, bite: Float) {
    shape(GraftPaths.shell, Color(0xFFB5794E))
    oval(Color(0xFFE2AB65), -.11f, -.66f, .57f, .66f)
    line(Color(0xFFFFDB94), -.47f, -1.06f, -.29f, -1.21f, .08f)
    drawArc(Color(0xFF86563F), -58f, 122f, false, Offset(-.48f, -1.36f), Size(1.07f, 1.51f), style = Stroke(.06f))
    eye(-.46f, -.73f, .175f, -.065f)
    eye(.02f, -.66f, .245f, .11f)
    jaw(bite)
    if (armor < 190) {
        line(ink, .18f, -1.37f, -.04f, -1.19f, .07f)
        line(ink, -.04f, -1.19f, .13f, -1.11f, .07f)
        if (armor < 95) line(ink, .13f, -1.11f, .09f, -.91f, .07f)
    }
    if (armor <= 0) {
        line(ink, .68f, -.23f, .31f, -.34f, .08f)
        line(ink, .31f, -.34f, .39f, -.14f, .08f)
        line(ink, .39f, -.14f, .22f, .12f, .08f)
    }
}

private fun DrawScope.pepperHead(charge: Float, frame: Int, bite: Float) {
    val heat = charge * (.74f + .26f * sin(frame * .32f))
    if (charge > 0f) drawCircle(Color(0x66FF8129), .83f + .24f * heat, Offset(0f, -.54f))
    line(ink, -.01f, -1.23f, .17f, -1.62f, .22f)
    line(leaf, -.01f, -1.23f, .17f, -1.62f, .11f)
    shape(GraftPaths.pepper, Color(0xFFBD3948))
    oval(Color(0xFFFB6048), -.01f, -.70f, .48f, .52f)
    oval(Color(0xFFFFAC67), .19f, -1.05f, .12f, .065f)
    sprout(-.02f, -1.29f, 54f)
    eye(-.41f, -.72f, .16f, -.055f)
    eye(.04f, -.62f, .24f, .11f)
    jaw(bite)
    if (charge > 0f) {
        drawPath(GraftPaths.pepper, Color(0xFFFFDB62), style = Stroke(.04f + .10f * heat))
        for (i in 0..2) {
            val t = (frame % 26 / 26f + i * .34f) % 1f
            drawCircle(highlight, .09f * (1f - t) * charge, Offset(.62f + .21f * t, -.50f - t))
        }
    }
}
