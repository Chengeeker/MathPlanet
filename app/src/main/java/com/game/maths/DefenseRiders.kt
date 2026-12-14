package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.cos
import kotlin.math.sin

private val coral = Color(0xFFFC6253)
private val lagoon = Color(0xFF148B9D)
private val denim = Color(0xFF4166AB)
private val steel = Color(0xFF829BBB)
private val foam = Color(0xFFC8FBFF)
private val tire = Color(0xFF30415B)
private val orange = Color(0xFFF78B35)
private const val water = .79f

// Cached outlines in the rider's local coordinates. Wheels, hands and fins move separately.
private object RiderShapes {
    val bonnet = Path().apply {
        moveTo(-1.40f, .68f)
        lineTo(-1.40f, .11f)
        quadraticTo(-1.39f, -.07f, -.71f, -.10f)
        lineTo(-.47f, -.10f)
        lineTo(-.26f, .27f)
        lineTo(1.33f, .27f)
        lineTo(1.33f, .73f)
        close()
    }
    val hull = Path().apply {
        moveTo(-1.86f, .03f)
        quadraticTo(-1.44f, .03f, -1.08f, .34f)
        quadraticTo(.67f, .28f, 1.78f, -.16f)
        lineTo(1.65f, .57f)
        quadraticTo(1.60f, .80f, 1.19f, .82f)
        lineTo(-1.11f, .82f)
        quadraticTo(-1.68f, .79f, -1.86f, .03f)
        close()
    }
    val dolphin = Path().apply {
        moveTo(-1.60f, .36f)
        quadraticTo(-1.55f, .27f, -1.26f, .24f)
        cubicTo(-1.06f, -.28f, -.20f, -.13f, .41f, .14f)
        quadraticTo(.58f, -.02f, .86f, -.05f)
        lineTo(.74f, .31f)
        quadraticTo(.94f, .47f, 1.16f, .49f)
        lineTo(1.13f, .64f)
        cubicTo(.25f, .69f, -.59f, 1.13f, -1.30f, .58f)
        quadraticTo(-1.64f, .59f, -1.60f, .36f)
        close()
    }
    val belly = Path().apply {
        moveTo(-1.35f, .52f)
        cubicTo(-.75f, .54f, -.26f, .22f, .74f, .65f)
        quadraticTo(-.79f, 1.01f, -1.35f, .52f)
        close()
    }
    val fluke = Path().apply {
        moveTo(0f, 0f)
        quadraticTo(.15f, -.42f, .53f, -.42f)
        quadraticTo(.48f, -.16f, .30f, 0f)
        quadraticTo(.46f, .14f, .45f, .39f)
        quadraticTo(.09f, .29f, 0f, 0f)
        close()
    }
}

private val rim = Stroke(.069f, join = StrokeJoin.Round)

private fun ZombieArt.paint(path: Path, color: Color) {
    scope.drawPath(path, color)
    scope.drawPath(path, ink, style = rim)
}

internal fun ZombieArt.rider() {
    when (type) {
        ZombieKind.ZAMBONI, ZombieKind.CATAPULT -> vehicle(type == ZombieKind.ZAMBONI)
        ZombieKind.BOBSLED -> sled()
        ZombieKind.DUCK -> duckFloat()
        ZombieKind.SNORKEL -> snorkel()
        ZombieKind.DOLPHIN -> dolphinRider()
        else -> Unit
    }
}

private fun ZombieArt.helmet(x: Float, y: Float, r: Float, color: Color) {
    val cy = y - r * .38f
    scope.clipRect(x - r * 1.17f, cy - r, x + r * 1.17f, cy) {
        oval(color, x, cy, r * 1.02f, r * .81f, r * .12f)
        arc(cream, x + .08f * r, cy, .40f * r, .79f * r, 266f, 96f, .17f * r)
    }
    line(ink, x - 1.13f * r, cy, x + .98f * r, cy, r * .21f)
    line(color, x - 1.10f * r, cy - .06f * r, x + .96f * r, cy - .06f * r, r * .13f)
}

private fun ZombieArt.driver(x: Float, y: Float, hat: Color, suit: Color) {
    // Seat, bent knee and steering column sit behind the vehicle's side wall.
    box(tire, x + .28f, y + .37f, .36f, .65f, .14f, .066f)
    line(ink, x + .05f, y + .92f, x - .44f, y + .78f, .33f)
    line(denim, x + .05f, y + .92f, x - .44f, y + .78f, .20f)
    box(suit, x - .29f, y + .22f, .71f, .73f, .24f, .065f)
    line(cream, x - .19f, y + .45f, x - .12f, y + .82f, .09f)
    val wheel = x - .68f
    line(ink, wheel - .10f, .36f, wheel, .05f, .09f)
    line(ink, wheel + .07f, -.15f, wheel - .09f, .21f, .105f)
    line(ink, x + .18f, y + .53f, x - .12f, .19f, .25f)
    line(suit, x + .18f, y + .53f, x - .12f, .19f, .13f)
    line(ink, x - .12f, .19f, wheel, .01f, .22f)
    line(shade, x - .12f, .19f, wheel, .01f, .12f)
    oval(skin, wheel, .01f, .14f, .117f, .05f)
    face(x, y, .495f, true)
    helmet(x, y, .50f, hat)
}

private fun ZombieArt.wheel(x: Float, y: Float, r: Float) {
    dot(tire, x, y, r, .075f)
    dot(steel, x, y, r * .64f, .047f)
    // Leftward motion decreases worldX, so each rim turns counter-clockwise.
    val angle = worldX / (type.shape.scale * r)
    for (i in 0..2) {
        val a = angle + 2.0944f * i
        line(foam, x, y, x + cos(a) * r * .50f, y + sin(a) * r * .50f, .042f)
    }
    dot(ink, x, y, r * .26f)
}

private fun ZombieArt.vehicle(ice: Boolean) {
    val bounce = .025f * sin(worldX * 22f)
    oval(Color(0x40334C64), 0f, 1.06f, 1.50f, .13f)
    box(tire, -1.28f, .42f, 2.61f, .45f, .12f, .064f)
    if (ice) {
        box(steel, .94f, -.23f, .42f, .75f, .13f, .067f)
        box(foam, 1f, -.11f, .30f, .30f, .08f)
        driver(.25f, -.52f + bounce, gold, denim)
        paint(RiderShapes.bonnet, coral)
        box(Color(0xFFAC3A49), -1.33f, .49f, 2.57f, .19f, .045f)
        box(cream, -1.32f, .08f, .21f, .18f, .045f, .038f)
        for (i in 0..2) line(ink, -.95f + i * .12f, .09f, -.98f + i * .12f, .25f, .05f)
        dot(denim, .09f, .49f, .275f, .052f)
        for (i in 0..2) {
            val dx = .18f * cos(1.0472f * i)
            val dy = .18f * sin(1.0472f * i)
            line(foam, .09f - dx, .49f - dy, .09f + dx, .49f + dy, .048f)
        }
        poly(steel, -1.36f, .38f, -1.12f, .47f, -1.23f, 1.04f, -1.64f, 1.04f, edge = .07f)
        line(foam, -1.36f, .52f, -1.53f, .95f, .075f)
        box(lagoon, 1.15f, .62f, .29f, .46f, .07f, .06f)
        for (i in 0..2) {
            val t = ((phase / 6.2832f + i / 3f) % 1f + 1f) % 1f
            dot(foam, 1.45f + .19f * t, 1.06f - .34f * sin(t * 3.1416f), .068f * (1f - t))
        }
    } else {
        driver(-.47f, -.52f + bounce, coral, lagoon)
        throwingArm()
        box(gold, -1.48f, .29f, 2.95f, .46f, .14f, .073f)
        box(orange, -1.42f, .52f, 2.83f, .17f, .07f)
        box(cream, -1.53f, .34f, .20f, .23f, .065f, .05f)
        for (i in 0..1) {
            val x = -.20f + .26f * i
            line(ink, x - .06f, .49f, x + .06f, .40f, .069f)
            line(ink, x - .06f, .49f, x + .06f, .58f, .069f)
        }
    }
    wheel(if (ice) -.74f else -.96f, .76f, .365f)
    wheel(.83f, .72f, .405f)
}

private fun ZombieArt.throwingArm() {
    // The engine clears its 2300 ms cycle when the ball actually leaves the cup.
    val progress = ((specialMs - 1640L) / 660f).coerceIn(0f, 1f)
    val release = if (actionMs > 0L && specialMs < 500L) 1f - specialMs / 500f else 0f
    val angle = .22f + .27f * progress - .91f * release * release
    val x = .83f + sin(angle)
    val y = .19f - cos(angle)
    line(ink, .52f, .30f, .83f, .11f, .34f)
    line(ink, .83f, .19f, x, y, .20f)
    line(steel, .83f, .19f, x, y, .10f)
    dot(denim, .83f, .19f, .205f, .065f)
    dot(cream, .83f, .19f, .075f)
    if (release == 0f) {
        dot(orange, x, y - .075f, .25f, .058f)
        line(ink, x - .22f, y - .075f, x + .22f, y - .075f, .04f)
        arc(ink, x + .14f, y - .07f, .17f, .24f, 235f, -116f, .04f)
        dot(cream, x - .11f, y - .18f, .045f)
    }
    arc(ink, x, y - .08f, .30f, .29f, 9f, 162f, .12f)
    arc(steel, x, y - .08f, .30f, .29f, 9f, 162f, .052f)
}

private val crewColors = listOf(coral, Color(0xFFFFC754), Color(0xFF3FC6B7), Color(0xFFA58AF6))

internal fun ZombieArt.sledHelmet(x: Float, y: Float) {
    helmet(x, y, .61f, crewColors[sledSeat])
}

private fun ZombieArt.sled() {
    val glide = sin(phase)
    line(ink, -1.42f, 1f, 1.66f, 1f, .16f)
    line(steel, -1.42f, .98f, 1.64f, .98f, .06f)
    arc(ink, -1.42f, .69f, .38f, .31f, 90f, 87f, .16f)
    for (i in 3 downTo 0) {
        val x = -1.20f + i * .80f
        val y = -.17f - i * .158f + .036f * sin(phase - i * .69f)
        line(ink, x + .12f, y + .20f, x + .22f, .87f, .43f)
        box(denim, x - .21f, y + .14f, .62f, .60f, .19f, .052f)
        line(ink, x + .09f, y + .35f, x - .30f, y + .46f, .16f)
        dot(skin, x - .30f, y + .46f, .092f, .04f)
        face(x, y, .359f, i % 2 == 0)
        helmet(x, y, .36f, crewColors[i])
    }
    paint(RiderShapes.hull, if (armor > 0) Color(0xFF197AB2) else steel)
    line(foam, -1.26f, .56f, 1.44f, .34f, .075f)
    if (armor > 0) {
        poly(gold, .17f, .20f, -.29f, .56f, -.03f, .54f, -.14f, .82f,
            .36f, .39f, .06f, .42f, edge = .05f)
    } else {
        line(ink, -.19f, .34f, .01f, .49f, .073f)
        line(ink, .01f, .49f, -.13f, .65f, .073f)
    }
    line(foam, 1.52f, .87f, 1.83f, .73f + .095f * glide, .065f)
    line(foam, 1.65f, .95f, 1.90f, .92f, .059f)
}

private fun ZombieArt.wake(width: Float) {
    val ripple = .065f * sin(phase)
    oval(Color(0x444CE5EF), 0f, water + .02f, width, .15f)
    line(foam, -width, water, -.35f + ripple, water, .065f)
    line(foam, .14f + ripple, water + .015f, width, water + .015f, .062f)
    line(Color(0xA8D8FEFF), -.48f - ripple, water + .16f, .31f, water + .16f, .04f)
}

private fun ZombieArt.duckFloat() {
    val bob = .049f * sin(phase)
    scope.clipRect(-1.15f, -1.2f, 1.15f, water) {
        oval(orange, .05f, .49f + bob, .97f, .31f, .065f)
        box(denim, -.29f, .05f + bob, .86f, .73f, .23f, .07f)
        face(.09f, -.39f + bob, .612f, true)
        helmet(.09f, -.39f + bob, .59f, lagoon)
        oval(gold, .02f, .67f + bob, 1.02f, .27f, .058f)
        arc(cream, .09f, .72f + bob, .83f, .24f, 272f, 54f, .052f)
        dot(gold, -.69f, .30f + bob, .314f, .064f)
        oval(orange, -.97f, .35f + bob, .16f, .10f, .043f)
        dot(ink, -.78f, .22f + bob, .071f)
        dot(cream, -.81f, .20f + bob, .023f)
        oval(orange, -.61f, .39f + bob, .10f, .052f)
        val reach = .19f + .13f * cos(phase)
        line(ink, .39f, .19f + bob, reach, .48f + bob, .255f)
        line(denim, .39f, .19f + bob, reach, .48f + bob, .14f)
        oval(skin, reach, .50f + bob, .16f, .13f, .057f)
    }
    wake(1.07f)
}

private fun ZombieArt.snorkel() {
    val diving = submerged
    val bob = .044f * sin(phase)
    val cy = if (diving) .91f + bob else -.14f + bob
    val top = if (diving) -.18f + bob else -1.08f + bob
    scope.clipRect(-1.15f, -1.2f, 1.15f, water) {
        if (!diving) {
            oval(denim, .03f, .68f, .59f, .43f, .074f)
            face(-.09f, cy, .64f, true)
        }
        line(ink, .60f, cy + .24f, .74f, top, .208f)
        line(gold, .60f, cy + .24f, .74f, top, .105f)
        box(coral, .59f, top - .06f, .33f, .22f, .06f, .055f)
        val glass = cy - .066f
        box(lagoon, -.80f, glass - .26f, 1.33f, .52f, .22f, .074f)
        box(Color(0x666AE5FA), -.74f, glass - .20f, 1.21f, .40f, .16f)
        if (!diving) {
            for (eye in 0..1) {
                val x = -.44f + .51f * eye
                oval(cream, x, glass, .168f, .166f)
                dot(ink, x - .064f, glass, .086f)
                line(foam, x + .06f, glass - .13f, x + .14f, glass - .04f, .032f)
            }
            line(ink, -.12f, cy + .34f, .55f, cy + .40f, .148f)
            dot(gold, -.18f, cy + .34f, .119f, .056f)
        }
    }
    for (i in 0..1) {
        val t = (.50f + .50f * sin(phase + i * 2.8f))
        dot(Color(0x99D6FFFF), -.94f + .08f * t, .48f - t * .54f, .035f + t * .067f)
    }
    wake(.98f)
}

private fun ZombieArt.dolphinRider() {
    val airborne = jumpingMs > 0L
    val bob = .035f * sin(phase)
    if (jumped && !airborne) {
        // After vaulting the unit swims the rest of the lane without its mount.
        val reach = -.65f + .26f * cos(phase)
        oval(lagoon, .07f, .49f, .53f, .36f, .068f)
        line(ink, .07f, .42f, reach, .61f + bob, .225f)
        line(skin, .07f, .42f, reach, .61f + bob, .12f)
        face(-.09f, -.13f + bob, .52f, true)
        helmet(-.09f, -.13f + bob, .54f, coral)
        wake(1f)
        return
    }
    val pitch = if (airborne) (jumpingMs / 560f - .5f) * 14f else 2f * sin(phase)
    scope.withTransform({ rotate(pitch, Offset.Zero) }) {
        box(lagoon, -.37f, -.34f + bob, .67f, .66f, .16f, .058f)
        face(-.24f, -.52f + bob, .446f, true)
        helmet(-.24f, -.52f + bob, .46f, coral)
        withTransform({
            translate(1.09f, .54f)
            rotate(21f * sin(phase), Offset.Zero)
        }) { paint(RiderShapes.fluke, denim) }
        paint(RiderShapes.dolphin, Color(0xFF559DEA))
        drawPath(RiderShapes.belly, foam)
        dot(ink, -.95f, .24f, .115f)
        dot(cream, -.985f, .20f, .038f)
        line(ink, -1.55f, .46f, -1.21f, .44f, .037f)
        poly(denim, -.60f, .50f, -.05f, .93f, -.20f, .52f, edge = .055f)
        line(ink, .025f, -.02f, .15f, .39f, .269f)
        line(orange, .025f, -.02f, .15f, .39f, .156f)
        oval(ink, .10f, .41f, .20f, .10f)
        line(ink, -.05f, -.19f, -.56f, .029f, .19f)
        line(lagoon, -.05f, -.19f, -.56f, .029f, .102f)
        dot(skin, -.58f, .052f, .121f, .05f)
    }
    if (!airborne) wake(1.19f)
}
