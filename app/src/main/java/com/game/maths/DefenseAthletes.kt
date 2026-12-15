package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val ocean = Color(0xFF285DB7)
private val sky = Color(0xFF45C6F4)
private val mint = Color(0xFF55E3C8)
private val vermilion = Color(0xFFF05643)
private val brick = Color(0xFFA43447)
private val marigold = Color(0xFFFF9F2E)
private val plum = Color(0xFF513A87)
private val violet = Color(0xFF9659D4)
private val rose = Color(0xFFF45091)
private val steel = Color(0xFFAAC9DB)
private val helmetEdge = Stroke(.064f, join = StrokeJoin.Round)

// The opening leaves both eyes clear. The ear guard and the cage rotate with the shell.
private val helmetShell = Path().apply {
    moveTo(-.67f, -.18f)
    cubicTo(-.59f, -.59f, -.29f, -.72f, .06f, -.71f)
    cubicTo(.52f, -.70f, .74f, -.40f, .70f, .035f)
    quadraticTo(.68f, .38f, .43f, .40f)
    quadraticTo(.25f, .39f, .27f, .18f)
    lineTo(.29f, -.07f)
    quadraticTo(.29f, -.27f, .09f, -.25f)
    lineTo(-.67f, -.18f)
    close()
}
private val crownStripe = Path().apply {
    moveTo(-.38f, -.54f)
    quadraticTo(-.19f, -.46f, -.23f, -.25f)
    lineTo(-.06f, -.27f)
    quadraticTo(-.04f, -.51f, -.21f, -.63f)
    close()
}

internal fun ZombieArt.athlete() {
    when (type) {
        ZombieKind.DASHER, ZombieKind.VAULT -> sprinter()
        ZombieKind.FOOTBALL -> football()
        ZombieKind.DANCER, ZombieKind.BACKUP -> dance()
        ZombieKind.POGO -> pogo()
        else -> Unit
    }
}

private fun ZombieArt.bar(c: Color, x: Float, y: Float, endX: Float, endY: Float, width: Float) {
    line(ink, x, y, endX, endY, width + .087f)
    line(c, x, y, endX, endY, width)
}

// Outline both segments before filling them to keep the joint continuous.
private fun ZombieArt.bend(
    upper: Color, lower: Color, x: Float, y: Float, jointX: Float, jointY: Float,
    endX: Float, endY: Float, width: Float
) {
    line(ink, x, y, jointX, jointY, width + .095f)
    line(ink, jointX, jointY, endX, endY, width + .071f)
    line(lower, jointX, jointY, endX, endY, width - .02f)
    line(upper, x, y, jointX, jointY, width)
}

private fun ZombieArt.sneaker(x: Float, y: Float, c: Color, tilt: Float = 0f) {
    bar(c, x + .04f, y, x - .18f, y + .035f + tilt, .136f)
    line(cream, x + .07f, y + .052f, x - .21f, y + .089f + tilt, .05f)
}

// The planted foot travels back under the hip. Its partner folds at the knee on the return.
private fun ZombieArt.stride(
    hip: Float, swing: Float, recovery: Float, shorts: Color, shoe: Color,
    width: Float, tuck: Float = 0f
) {
    val foot = hip + .45f * swing + .18f * recovery + .1f * tuck
    val heel = 1.005f - .08f * abs(swing) - .28f * recovery - .36f * tuck
    val knee = hip + .20f * swing - .14f - .16f * recovery - .20f * tuck
    bend(shorts, cream, hip, .48f, knee, .74f - .18f * recovery - .28f * tuck, foot, heel, width)
    sneaker(foot, heel, shoe, recovery * .10f)
}

private fun ZombieArt.sprinter() {
    val vault = type == ZombieKind.VAULT
    val jumping = vault && jumpingMs > 0L
    val held = vault && (!jumped || jumping)
    val t = if (jumping) (1f - jumpingMs.toFloat() / POLE_JUMP_MS).coerceIn(0f, 1f) else 0f
    val tuck = if (jumping) lift else 0f
    val reach = if (jumping) .23f else if (vault && jumped) .55f else 1f
    val step = if (biting) .34f else sin(phase + 1.03f) * reach
    val swing = if (biting || jumping) 0f else cos(phase + 1.03f) * reach
    val rise = if (biting) 0f else -.065f * abs(step)
    val color = if (vault) marigold else sky
    val suit = if (friendly) mint else if (vault) vermilion else ocean

    stride(.01f, -step, swing.coerceAtLeast(0f), ink, suit, .153f, tuck)
    stride(.24f, step, (-swing).coerceAtLeast(0f), suit, color, .176f, tuck)
    val far = if (biting) 1f else -step
    val farX = .04f - .82f * far
    bend(suit, shade, -.22f, .04f + rise, .09f - .62f * far, .34f + rise, farX, .09f + rise, .155f)
    dot(skin, farX, .09f + rise, .137f, .047f)
    // A slanted singlet follows the forward lean, even after the vaulter has landed.
    poly(suit, -.42f, -.09f + rise, .20f, -.16f + rise,
        .47f, .46f, -.14f, .59f, -.40f, .28f, edge = .066f)
    poly(color, -.30f, .04f + rise, .05f, -.07f + rise, .32f, .35f, -.10f, .47f)
    line(cream, -.16f, .42f, .29f, .23f, .073f)
    if (held) {
        val release = ((t - .56f) / .44f).coerceIn(0f, 1f)
        val handX = .03f + .15f * tuck + .38f * release
        val handY = .38f + rise - .24f * tuck - .11f * release
        bend(color, skin, .19f, .015f + rise, .48f, .27f + rise, handX, handY, .17f)
        // Rotate through the grip, then separate the pole from the open hand.
        val angle = .04f + 2.91f * t
        val length = (1.69f - .73f * sin(angle)) * (1f - release * release)
        val dx = cos(angle) * length
        val dy = sin(angle) * length
        val x = handX + release * .46f
        val y = handY + release * .12f
        bar(gold, x - dx, y + dy, x + dx, y - dy, .096f)
        line(cream, x - dx * .85f, y + dy * .85f - .02f, x + dx * .88f, y - dy * .88f - .02f, .035f)
        line(ocean, x - dx * .83f, y + dy * .83f, x - dx, y + dy, .105f)
        line(ocean, x + dx * .83f, y - dy * .83f, x + dx, y - dy, .105f)
        dot(skin, handX, handY, .15f, .052f)
        line(shade, handX - .04f, handY - .03f, handX + .06f, handY - .05f, .045f)
    } else {
        val wristX = if (biting) -.59f else .11f - .645f * step
        val elbow = if (biting) -.05f else .31f - .42f * step
        bend(color, skin, .24f, .015f + rise, elbow, .28f + rise, wristX, .09f + rise, .161f)
        dot(skin, wristX, .09f + rise, .14f, .047f)
    }

    val hx = if (vault) -.17f else -.235f
    val hy = -.46f + rise
    if (!vault) {
        // Swept-back hood and a split scarf give the lightweight runner a horizontal silhouette.
        poly(sky, .06f, -.06f + rise, .91f, -.26f + rise, .67f, -.08f + rise,
            .97f, .01f + rise, .24f, .12f + rise, edge = .05f)
        oval(ocean, hx + .10f, hy - .09f, .575f, .53f, .06f)
        arc(sky, hx + .10f, hy - .09f, .45f, .42f, 230f, 89f, .097f)
    }
    face(hx, hy, .505f)
    if (vault) {
        poly(vermilion, hx + .27f, hy - .30f, hx + .97f, hy - .47f, hx + .79f, hy - .28f,
            hx + .96f, hy - .12f, hx + .32f, hy - .19f, edge = .052f)
        bar(cream, hx - .42f, hy - .295f, hx + .40f, hy - .33f, .14f)
        line(vermilion, hx - .41f, hy - .29f, hx + .39f, hy - .33f, .065f)
    } else {
        dot(sky, hx + .465f, hy - .02f, .20f, .056f)
        poly(cream, hx + .30f, hy + .02f, hx + .57f, hy - .16f, hx + .52f, hy - .03f,
            hx + .67f, hy - .05f, hx + .39f, hy + .13f, hx + .44f, hy + .01f)
    }
}

private fun ZombieArt.gridHelmet(shell: Color, battered: Boolean) {
    scope.drawPath(helmetShell, shell)
    scope.drawPath(helmetShell, ink, style = helmetEdge)
    scope.drawPath(crownStripe, cream)
    arc(cream.copy(alpha = .7f), .06f, -.16f, .47f, .42f, 268f, 54f, .05f)
    dot(brick, .48f, .115f, .145f)
    dot(cream, .48f, .115f, .078f)
    if (battered) {
        line(ink, .31f, -.40f, .17f, -.25f, .052f)
        line(ink, .17f, -.25f, .34f, -.19f, .052f)
        line(ink, .34f, -.19f, .21f, -.06f, .052f)
    }
    // The face guard sits below the eyes. Leave enough space between bars for the grin.
    bar(steel, -.66f, .15f, -.57f, .43f, .055f)
    bar(steel, -.57f, .43f, .18f, .43f, .055f)
    bar(steel, .18f, .43f, .39f, .16f, .055f)
    bar(cream, -.66f, .15f, .39f, .16f, .05f)
}

private fun ZombieArt.football() {
    val step = if (biting) .36f else sin(phase - 1.1f)
    val swing = if (biting) 0f else cos(phase - 1.1f)
    val rise = -.05f * abs(step)
    val jersey = if (friendly) mint else vermilion
    val guarded = armor > 0 && !removed
    stride(.045f, -step, swing.coerceAtLeast(0f), brick, ink, .221f)
    stride(.32f, step, (-swing).coerceAtLeast(0f), cream, brick, .24f)
    val farX = if (biting) -.90f else -.59f + .34f * step
    bend(brick, steel, -.36f, .08f + rise, -.58f + .22f * step, .39f, farX, .19f, .196f)
    dot(cream, farX, .19f, .184f, .063f)
    // Rounded pads cap a broad yoke. The white number is part of the jersey.
    oval(brick, -.41f, .08f + rise, .314f, .234f, .065f)
    poly(jersey, -.54f, -.05f + rise, .48f, -.15f + rise, .63f, .16f,
        .48f, .57f, -.17f, .64f, -.39f, .40f, edge = .07f)
    line(brick, -.17f, .54f, .44f, .48f, .11f)
    line(cream, -.19f, .24f, .083f, .21f, .101f)
    line(cream, .083f, .21f, -.039f, .45f, .101f)
    val wristX = if (biting) -.28f else .55f - .37f * step
    val wristY = .44f - .17f * abs(step)
    bend(brick, steel, .44f, .14f + rise, .52f - .23f * step, .49f, wristX, wristY, .205f)
    dot(cream, wristX, wristY, .177f, .06f)
    oval(jersey, .46f, .053f + rise, .37f, .274f, .067f)
    arc(cream, .46f, .053f + rise, .303f, .19f, 340f, 97f, .081f)
    line(gold, .49f, -.10f + rise, .66f, -.034f + rise, .062f)
    val hx = -.276f
    val hy = -.404f + rise
    face(hx, hy, .51f, grin = !guarded)
    if (guarded) {
        scope.translate(hx, hy) { gridHelmet(jersey, armor < ZombieKind.FOOTBALL.armor / 2) }
    } else {
        poly(ink, hx - .23f, hy - .417f, hx - .24f, hy - .57f, hx - .08f, hy - .495f,
            hx + .03f, hy - .65f, hx + .12f, hy - .48f, hx + .30f, hy - .56f, hx + .24f, hy - .39f)
        bar(cream, hx - .26f, hy - .36f, hx + .055f, hy - .32f, .092f)
        if (gearLostMs > 0L) {
            val t = (1f - gearLostMs / 650f).coerceIn(0f, 1f)
            val factor = .56f * (1f - t * t)
            scope.withTransform({
                translate(.53f + .37f * t, -.53f - .31f * sin(3.14f * t) + 1.22f * t * t)
                rotate(160f * t, Offset.Zero)
                scale(factor, factor, Offset.Zero)
            }) { gridHelmet(jersey, false) }
        }
    }
}

private fun ZombieArt.dance() {
    val lead = type == ZombieKind.DANCER
    val beat = cos(phase)
    val sway = .112f * sin(phase)
    val up = .5f + .5f * beat
    val headY = (if (lead) -.391f else -.32f) - .087f * abs(beat)
    val jacket = if (friendly) mint else if (lead) rose else ocean
    val trim = if (lead) gold else mint
    val pants = if (lead) plum else ink

    // Both dancers change feet on the same beat. The leader points and the chorus answers.
    for (side in -1..1 step 2) {
        val kick = (-beat * side).coerceAtLeast(0f)
        val ankle = sway + side * (.27f + .36f * kick)
        val y = 1.015f - .35f * kick
        bend(pants, pants, sway + .13f * side, .49f, sway + side * .23f - .074f,
            .72f - .25f * kick, ankle, y, .187f)
        sneaker(ankle, y, trim)
    }
    val leftX = sway - .88f
    val leftY = .25f - .76f * up
    bend(jacket, shade, sway - .20f, .06f, sway - .60f, .31f - .44f * up, leftX, leftY, .172f)
    if (lead) bar(skin, leftX, leftY, leftX - .10f, leftY - .239f, .082f)
    dot(skin, leftX, leftY, .139f, .05f)
    val rightX = sway + if (lead) .36f else .84f
    val rightY = if (lead) .42f else -.50f + .70f * up
    bend(jacket, skin, sway + .26f, .095f, sway + .64f, if (lead) .19f else -.18f + .54f * up,
        rightX, rightY, .163f)
    dot(skin, rightX, rightY, .145f, .05f)
    poly(jacket, sway - .34f, .024f, sway + .32f, -.025f, sway + .446f, .61f,
        sway + .07f, .49f, sway - .07f, .61f, sway - .40f, .545f, edge = .061f)
    poly(cream, sway - .287f, .03f, sway + .23f, .03f, sway, .397f)
    bar(plum, sway - .29f, .48f, sway + .30f, .461f, .073f)
    dot(trim, sway, .335f, .114f, .039f)
    val hx = sway - .088f
    if (lead) {
        oval(plum, hx + .05f, headY - .19f, .64f, .493f, .057f)
        dot(violet, hx - .37f, headY - .345f, .248f, .05f)
        dot(violet, hx + .02f, headY - .437f, .256f, .049f)
        dot(violet, hx + .403f, headY - .29f, .254f, .049f)
        face(hx, headY, .478f, grin = true)
        bar(gold, hx - .40f, headY - .286f, hx + .39f, headY - .337f, .10f)
        poly(cream, hx + .26f, headY - .56f, hx + .335f, headY - .39f,
            hx + .49f, headY - .34f, hx + .33f, headY - .283f,
            hx + .27f, headY - .15f, hx + .20f, headY - .27f,
            hx + .04f, headY - .33f, hx + .20f, headY - .398f, edge = .032f)
        if (actionMs > 0L && !biting) {
            val y = -.62f + .11f * beat
            dot(gold, .79f, y, .135f, .046f)
            bar(gold, .88f, y, .88f, y - .35f, .074f)
            line(gold, .89f, y - .35f, 1.067f, y - .25f, .094f)
        }
    } else {
        oval(ocean, hx + .014f, headY - .28f, .50f, .347f, .054f)
        face(hx, headY, .438f, grin = true)
        bar(mint, hx - .54f, headY - .253f, hx + .31f, headY - .30f, .129f)
        dot(plum, hx + .40f, headY - .065f, .193f, .055f)
        dot(mint, hx + .40f, headY - .065f, .09f)
    }
}

// The platform, handle and spring belong to one stick, including when it is knocked loose.
private fun ZombieArt.jumpStick(deck: Float, grip: Float) {
    val x = -.085f
    bar(steel, x, grip, x, 1.072f, .094f)
    bar(marigold, x - .52f, grip, x + .52f, grip, .128f)
    line(cream, x - .119f, grip - .023f, x + .105f, grip - .023f, .04f)
    bar(plum, x - .475f, deck, x + .475f, deck, .115f)
    val pitch = (1.04f - deck) / 4f
    for (i in 0..2) {
        val y = deck + pitch * (i + 1)
        bar(gold, x - .145f, y + .26f * pitch, x + .145f, y - .26f * pitch, .048f)
    }
    box(ink, x - .178f, 1.018f, .356f, .155f, .074f)
    line(marigold, x - .105f, 1.07f, x + .105f, 1.07f, .042f)
}

private fun ZombieArt.pogo() {
    val stretch = if (removed) 0f else lift.coerceIn(0f, 1f)
    val deck = .716f - .19f * stretch
    val seat = if (removed) .49f else deck - .245f
    val grip = .156f - .056f * stretch
    val suit = if (friendly) mint else violet
    if (removed) {
        val step = if (biting) .37f else sin(phase) * .63f
        stride(-.077f, -step, 0f, plum, marigold, .17f)
        stride(.19f, step, 0f, suit, marigold, .17f)
    } else {
        for (side in -1..1 step 2) {
            val x = .32f * side
            bend(plum, steel, .034f + .12f * side, seat - .025f, .57f * side,
                seat - .04f, x, deck - .13f, .17f)
            sneaker(x, deck - .12f, marigold)
        }
    }
    poly(suit, -.295f, -.108f, .37f, -.146f, .387f, seat, .055f, seat + .10f,
        -.267f, seat, edge = .067f)
    line(mint, -.23f, .045f, .08f, seat - .027f, .096f)
    line(mint, .08f, seat - .027f, .31f, .035f, .096f)
    if (removed) {
        bend(suit, shade, -.20f, .036f, -.45f, .31f, -.665f, .225f, .166f)
        dot(skin, -.665f, .225f, .14f, .051f)
        bend(suit, skin, .29f, .073f, .521f, .256f, .40f, .44f, .156f)
        dot(skin, .40f, .44f, .14f, .051f)
        if (gearLostMs > 0L) {
            val t = (1f - gearLostMs / 650f).coerceIn(0f, 1f)
            val factor = .41f * (1f - t * t)
            scope.withTransform({
                translate(.59f + .13f * t, -.32f + .94f * t * t)
                rotate(-26f - 159f * t, Offset.Zero)
                scale(factor, factor, Offset.Zero)
                translate(.085f, -.62f)
            }) { jumpStick(.56f, .07f) }
        }
    } else {
        bend(suit, shade, -.22f, .044f, -.583f, grip + .143f, -.45f, grip, .161f)
        bend(suit, skin, .31f, .031f, .61f, grip + .122f, .255f, grip, .171f)
        jumpStick(deck, grip)
        for (i in 0..1) {
            val x = if (i == 0) -.45f else .255f
            dot(skin, x, grip, .141f, .05f)
            line(shade, x - .051f, grip - .039f, x + .034f, grip - .057f, .04f)
        }
    }
    val y = -.466f - .061f * stretch
    oval(marigold, .024f, y - .173f, .557f, .46f, .057f)
    face(-.046f, y, .466f, grin = !removed)
    bar(gold, -.507f, y - .27f, .444f, y - .304f, .12f)
    line(cream, -.299f, y - .45f, -.162f, y - .519f, .069f)
    dot(vermilion, .439f, y - .058f, .148f, .046f)
    dot(cream, .439f, y - .058f, .063f)
}
