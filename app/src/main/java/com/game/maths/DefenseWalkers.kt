package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.game.maths.ZombieKind.*
import kotlin.math.abs
import kotlin.math.sin

private val coral = Color(0xFFF46551)
private val navy = Color(0xFF385674)
private val leather = Color(0xFF905644)
private val steel = Color(0xFF83A5B8)
private val glint = Color(0xFFCDE5E8)
private val amber = Color(0xFFED983F)

private fun ZombieArt.arm(x: Float, y: Float, sleeve: Color) {
    line(ink, .20f, .28f, x, y, .29f)
    line(sleeve, .20f, .28f, x, y, .174f)
    dot(skin, x, y, .14f, .056f)
}

private fun ZombieArt.ladder() {
    // The rails sit in front of the leading shoulder even when the unit is mirrored.
    for (i in 0..5) {
        val y = -.88f + i * .36f
        val x = -.99f + y * .24f
        line(ink, x, y, x + .49f, y, .135f)
        line(glint, x, y, x + .49f, y, .07f)
    }
    for (i in 0..1) {
        val x = -1.25f + .49f * i
        line(ink, x, -1.10f, x + .52f, 1.03f, .17f)
        line(amber, x, -1.10f, x + .52f, 1.03f, .094f)
        dot(cream, x, -1.10f, .036f)
    }
}

internal fun ZombieArt.pickaxe() {
    line(ink, -.08f, .85f, -.96f, -.34f, .177f)
    line(amber, -.08f, .85f, -.96f, -.34f, .095f)
    // Curved, tapered steel crossbar with a metal socket around the handle.
    poly(steel, -1.35f, .22f, -1.28f, -.14f, -1.07f, -.42f, -.77f, -.60f,
        -.51f, -.64f, -.75f, -.47f, -.97f, -.27f, -1.15f, -.09f, edge = .058f)
    line(glint, -1.21f, -.15f, -1.07f, -.34f, .056f)
    line(leather, -1.02f, -.46f, -.87f, -.25f, .164f)
    line(gold, -1.02f, -.46f, -.87f, -.25f, .08f)
}

private fun ZombieArt.heldGear(kind: ZombieKind) {
    when (kind) {
        LADDER -> ladder()
        DIGGER -> pickaxe()
        SCREEN -> {
            box(glint, -1.15f, -.91f, .82f, 1.97f, .06f, .09f)
            box(navy, -1.04f, -.8f, .60f, 1.24f, .025f, .041f)
            for (i in 0..2) line(steel, -.92f + .18f*i, -.8f, -.92f + .18f*i, .44f, .033f)
            for (i in 0..4) line(steel, -1.03f, -.66f + .23f*i, -.45f, -.66f + .23f*i, .029f)
            box(steel, -1.04f, .53f, .60f, .42f, .025f)
            dot(gold, -.48f, .29f, .074f, .036f)
        }
        NEWSPAPER -> {
            poly(cream, -1.24f, -.02f, -.69f, .06f, -.08f, -.08f, .12f, .63f,
                -.54f, .84f, -1.09f, .70f, edge = .06f)
            line(steel, -.69f, .08f, -.55f, .78f, .04f)
            line(ink, -1.1f, .11f, -.8f, .16f, .07f)
            box(steel, -1.04f, .23f, .29f, .26f, .03f)
            for (i in 0..3) line(navy, -.5f + i*.023f, .19f+i*.13f, -.17f + i*.023f, .10f+i*.13f, .04f)
        }
        JACK -> {
            val top = if (boxOpen) -.57f + .09f * sin(phase * 4f) else -.27f + .07f * sin(phase * 2f)
            if (boxOpen) {
                dot(Color(0x66FF673F), -.74f, top, .41f)
                for (i in -1..1) line(gold, -.74f + i*.21f, top-.27f, -.74f + i*.34f, top-.47f, .064f)
            }
            line(ink, -.73f, .19f, -.86f, -.03f, .07f)
            line(ink, -.86f, -.03f, -.74f, top, .07f)
            dot(gold, -.74f, top, .21f, .055f)
            dot(ink, -.82f, top - .036f, .031f)
            dot(ink, -.66f, top - .036f, .031f)
            arc(ink, -.74f, top + .01f, .086f, .072f, 12f, 156f, .036f)
            box(if (boxOpen && sin(phase * 4f) > 0f) gold else coral, -.89f, .18f, .76f, .62f, .085f, .085f)
            box(gold, -.94f, .10f, .85f, .18f, .04f, .048f)
            poly(cream, -.51f, .30f, -.33f, .52f, -.51f, .71f, -.69f, .52f)
            dot(ink, -.51f, .51f, .064f)
        }
        else -> Unit
    }
}

private fun ZombieArt.hat(kind: ZombieKind) {
    when (kind) {
        SHELL -> {
            poly(amber, -.61f, -.84f, -.25f, -1.40f, -.09f, -1.40f, .40f, -.84f, edge=.067f)
            poly(cream, -.435f, -1.10f, .18f, -1.10f, .055f, -1.24f, -.34f, -1.24f)
            box(coral, -.75f, -.92f, 1.27f, .17f, .073f, .055f)
        }
        HEAVY -> {
            poly(steel, -.71f, -.73f, -.57f, -1.36f, .36f, -1.36f, .48f, -.73f, edge=.075f)
            line(glint, -.39f, -1.24f, -.47f, -.91f, .12f)
            box(glint, -.77f, -.83f, 1.31f, .13f, .055f, .06f)
            arc(navy, .06f, -1.17f, .38f, .31f, 4f, 123f, .04f)
            dot(ink, .41f, -1.15f, .064f)
        }
        DIGGER -> {
            arc(ink, .14f, -.72f, .53f, .43f, 180f, 180f, .21f)
            arc(amber, .14f, -.72f, .51f, .42f, 180f, 180f, .12f)
            box(amber, -.33f, -1.14f, .94f, .42f, .2f)
            box(gold, -.54f, -.82f, 1.33f, .16f, .068f, .06f)
            dot(navy, -.23f, -.99f, .211f, .044f)
            dot(Color(0xFFFFF9B8), -.25f, -1f, .127f)
        }
        else -> Unit
    }
}

private fun ZombieArt.flag() {
    line(ink, .73f, -1.31f, .73f, .75f, .135f)
    line(gold, .73f, -1.31f, .73f, .75f, .059f)
    dot(gold, .73f, -1.36f, .089f, .048f)
    val flap = .08f*sin(phase)
    poly(coral, .73f, -1.24f, 1.44f, -1.24f + flap, 1.29f, -.95f + flap,
        1.47f, -.67f + flap, .73f, -.67f, edge=.067f)
    dot(cream, 1.03f, -.95f, .16f)
    dot(ink, .98f, -.95f, .061f)
    dot(ink, 1.10f, -.95f, .045f)
}

// The toy box can be taken by a magnet even though it has no armor of its own.
internal fun ZombieKind.carriesProp(armor: Int, removed: Boolean) = !removed && when (this) {
    JACK -> true
    DIGGER, LADDER, SCREEN, NEWSPAPER -> armor > 0
    else -> false
}

internal fun ZombieArt.walker(drawLostGear: Boolean = true) {
    val fur = type == YETI
    val equipped = !removed && armor > 0
    val carrying = type.carriesProp(armor, removed)
    val wave = sin(phase)
    val stride = if (biting || surfacing) 0f else wave * if (angry) .39f else .255f
    val bob = when {
        biting -> .04f * sin(phase * 3)
        surfacing -> .035f * wave
        else -> -.045f * abs(wave)
    }
    val suit = when {
        friendly -> Color(0xFF248877)
        sledSeat >= 0 -> Color(0xFF2878B0)
        fur -> Color(0xFFE8F5FC)
        type == BALLOON -> navy
        type == DIGGER -> Color(0xFF477A91)
        type == LADDER -> amber
        type == JACK -> Color(0xFFB76499)
        type == NEWSPAPER -> Color(0xFF796299)
        else -> leather
    }
    val headX = if (carrying) .19f else -.12f
    val headY = -.47f + bob
    if (!swimming) for (sign in -1..1 step 2) {
        val x = .07f + sign*(.19f + stride)
        val y = 1.06f - .13f * (sign*stride).coerceAtLeast(0f) * 3
        line(ink, .03f + .15f*sign, .53f, x, y, .28f)
        line(if (fur) glint else navy, .03f + .15f*sign, .53f, x, y, .16f)
        box(ink, x - .28f, y - .09f, .44f, .21f, .092f)
        line(steel, x-.20f, y-.025f, x-.09f, y-.025f, .044f)
    }
    if (type == SIGNAL) flag()
    if (carrying) {
        val farX = if (type == DIGGER) -.69f else -.8f
        val farY = if (type == DIGGER) .035f else .25f
        line(ink, .06f, .17f, farX, farY, .23f)
        dot(shade, farX, farY, .136f, .052f)
    } else {
        line(ink, -.19f, .13f, -.78f, .27f + stride, .26f)
        line(suit, -.2f, .13f, -.73f, .26f + stride, .145f)
        dot(shade, -.84f, .25f + stride, .142f, .05f)
    }
    if (fur) {
        poly(glint, -.57f, -.19f, -.77f, .43f, -.5f, .40f, -.57f, .78f, -.17f, .66f, .07f, .87f,
            .31f, .69f, .67f, .79f, .57f, .44f, .84f, .53f, .62f, -.26f, edge=.075f)
        oval(suit, .02f, .13f, .57f, .55f)
        poly(suit, -.75f, -.29f, -.67f, -1.04f, -.39f, -.93f, -.26f, -1.19f, -.02f, -1.01f,
            .3f, -1.18f, .41f, -.94f, .65f, -.97f, .71f, -.25f, .47f, .15f, -.44f, .25f, edge=.065f)
    } else {
        box(suit, -.33f, -.04f+bob, .87f, .81f, .18f, .083f)
        if (type == DIGGER || type == LADDER) {
            for (i in 0..1) line(gold, -.17f+i*.46f, .05f, -.14f+i*.46f, .57f, .09f)
            box(navy, -.30f, .51f, .82f, .16f, .055f)
        } else if (type == BALLOON) {
            line(gold, .27f, .02f, -.12f, .71f, .11f)
            box(steel, -.32f, .54f, .83f, .13f, .05f)
        } else {
            poly(cream, -.3f, .02f, .22f, .02f, -.12f, .67f)
            poly(coral, -.13f, .11f, -.02f, .14f, -.11f, .52f, -.21f, .61f, -.26f, .47f)
        }
    }
    face(headX, headY, if (carrying || fur) .54f else .601f, angry)
    if (fur) {
        poly(Color.White, -.76f, -.27f, -.43f, -.18f, .04f, -.20f, .43f, -.32f, .29f, .09f,
            .12f, .02f, -.1f, .27f, -.37f, .03f, -.57f, .12f, edge=.042f)
    } else if (sledSeat >= 0) {
        sledHelmet(headX, headY)
    } else if (type == JACK) {
        val y = headY - .31f
        poly(Color(0xFFB76499), headX-.48f, y, headX-.58f, y-.26f, headX-.20f, y-.19f,
            headX+.035f, y-.39f, headX+.22f, y-.18f, headX+.57f, y-.24f, headX+.45f, y, edge=.058f)
        line(gold, headX-.45f, y, headX+.43f, y, .085f)
        dot(gold, headX+.035f, y-.39f, .08f, .04f)
    } else if (type == DIGGER) {
        // The headlamp stays on the miner when the magnet pulls away the pickaxe.
        scope.withTransform({ translate(headX - .19f, bob) }) { hat(DIGGER) }
    } else if (equipped && (type == SHELL || type == HEAVY)) {
        hat(type)
    } else {
        line(ink, headX-.12f, headY-.54f, headX-.20f, headY-.69f, .066f)
        line(ink, headX-.08f, headY-.54f, headX+.06f, headY-.67f, .063f)
    }
    if (angry) {
        line(ink, -.59f, -.78f, -.22f, -.59f, .105f)
        line(ink, .21f, -.81f, -.11f, -.59f, .105f)
    }
    if (type == NEWSPAPER && !angry) {
        for (x in listOf(-.10f, .29f)) dot(Color(0x566EDBF2), x, headY-.054f, .204f, .054f)
    }
    if (carrying) heldGear(type)
    when {
        carrying -> arm(when (type) {
            DIGGER -> -.46f
            JACK -> -.16f
            else -> -.36f
        }, .38f, suit)
        type == SIGNAL -> arm(.71f, .31f, suit)
        surfacing -> arm(.32f, .45f + bob, suit)
        else -> arm(.46f - stride, .62f - abs(stride)*.46f, suit)
    }
    if (swimming) {
        oval(amber, .01f, .68f, .85f, .32f, .075f)
        arc(gold, .01f, .62f, .73f, .20f, 8f, 164f, .17f)
        arc(glint, 0f, .84f, .94f, .22f, 7f, 155f, .065f)
    }
    if (gearLostMs > 0L && removed && drawLostGear) {
        val t = 1f - gearLostMs / 650f
        scope.rotate(-72f * t, Offset(-.86f, -.15f)) {
            with(scope) {
                withTransform({
                    translate(-.85f - .32f*t, .64f*t*t - .3f)
                    scale(.52f*(1f-t*.58f), .52f*(1f-t*.58f), Offset.Zero)
                }) {
                    if (type == SHELL || type == HEAVY) hat(type) else heldGear(type)
                }
            }
        }
    }
}

internal fun ZombieArt.suspended(holdingBalloon: Boolean = true) {
    val sway = sin(phase * .5f)
    if (type == BALLOON) {
        // A single taut cord ends in the raised fist. Legs trail the suspended hips.
        val drop = if (holdingBalloon) 0f else 1f - lift
        val straighten = ((drop - .65f) / .35f).coerceIn(0f, 1f)
        val grip = .39f + .08f*sway + .47f * drop
        val fistY = -.46f + .89f * drop * drop
        if (holdingBalloon) {
            line(ink, grip, -.46f, .31f, -.75f, .055f)
            oval(coral, .31f, -1.22f, .48f, .54f, .07f)
            arc(Color(0xFFFFC2A1), .31f, -1.2f, .34f, .42f, 192f, 62f, .087f)
            poly(coral, .31f, -.77f, .21f, -.61f, .42f, -.62f, edge=.038f)
        }
        line(ink, .21f, .38f, grip, fistY, .225f)
        line(navy, .21f, .38f, grip, fistY, .129f)
        dot(skin, grip, fistY, .15f, .057f)
        for (i in 0..1) {
            val x = .62f - (.44f + .42f*i) * drop
            val y = .74f + (.08f*sway - .29f*i) * (1f-drop)
            val footX = x + (.28f + .08f*i) * (1f-drop)
            val footY = y - .20f + .22f*drop
            line(ink, .18f, .48f, x, y, .25f)
            line(ink, x, y, footX, footY, .227f)
            line(steel, .25f, .51f, x, y, .115f)
            box(navy, footX-.15f, footY-.15f, .24f, .39f, .095f, .057f)
        }
        oval(navy, .01f, .42f-.22f*straighten, .53f-.1f*straighten, .30f+.14f*straighten, .073f)
        line(gold, .12f, .18f-.28f*straighten, -.02f, .62f, .108f)
        line(ink, -.19f, .46f, -.67f, .79f + .07f*sway, .20f)
        dot(skin, -.69f, .79f + .07f*sway, .135f, .047f)
        face(-.44f + .31f*drop, -.037f - .25f*drop - .34f*straighten, .50f + .09f*drop, !holdingBalloon)
        return
    }
    // Attach the elastic line to a harness on the back, clear of the eyes.
    line(ink, .43f, -1.36f, .43f, -.29f, .139f)
    line(gold, .43f, -1.36f, .43f, -.29f, .068f)
    for (i in 0..1) {
        val x = .56f + .22f*i
        line(ink, .28f, .08f, x, .41f + .18f*i, .25f)
        line(ink, x, .41f + .18f*i, .91f, -.06f + .12f*i, .205f)
        line(steel, .28f, .08f, x, .41f + .18f*i, .12f)
        box(leather, .76f, -.26f+.15f*i, .28f, .34f, .09f, .049f)
    }
    box(navy, -.26f, -.34f, .92f, .71f, .24f, .08f)
    line(amber, .34f, -.28f, .15f, .32f, .148f)
    dot(gold, .43f, -.32f, .134f, .06f)
    for (i in 0..1) {
        val x = -.78f + i*.92f
        val y = if (actionMs > 0) .91f else .71f + .12f*sway
        line(ink, x*.62f, .09f, x, y, .215f)
        line(navy, x*.62f, .09f, x, y, .11f)
        dot(skin, x, y, .142f, .049f)
    }
    face(-.38f, -.34f, .55f, true)
    arc(coral, -.38f, -.35f, .553f, .53f, 181f, 158f, .119f)
}
