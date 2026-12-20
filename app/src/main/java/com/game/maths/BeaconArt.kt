package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import com.game.maths.BeaconKind.*
import kotlin.math.cos
import kotlin.math.sin

private val teal = Color(0xFF48C9B3)
private val moss = Color(0xFF429D61)
private val indigo = Color(0xFF6063AC)
private val cyan = Color(0xFF7AD8FB)
private val ember = Color(0xFFFF754F)
private val red = Color(0xFFDC4F56)
private val shade = Color(0xFF4C4579)
private val soot = Color(0xFF65558C)
private val pink = Color(0xFFFFACBD)
private val metal = Color(0xFFA4BED0)
private val frost = Color(0xFFBFF5FF)
private val violet = Color(0xFFBC9AFF)
private val brass = Color(0xFFBC7743)

internal val BeaconKind.tint: Color get() = when (this) {
    ARROW -> Color(0xFFFFD264)
    ICE -> cyan
    BOMB -> ember
    RAY -> pink
    FORK -> violet
    WIND -> teal
}

@Composable
internal fun BeaconEmblem(modifier: Modifier) {
    Canvas(modifier) { beaconSprite(center, size.minDimension * .48f) { lamp() } }
}

internal fun DrawScope.beaconSprite(point: Offset, radius: Float, paint: BeaconArt.() -> Unit) {
    if (radius <= 0f) return
    val sprite = BeaconArt(this)
    withTransform({
        translate(point.x, point.y)
        scale(radius, radius, Offset.Zero)
    }) { sprite.paint() }
}

internal class BeaconArt(scope: DrawScope) : GardenArt(scope) {
    fun star(x: Float, y: Float, r: Float, c: Color = gold) {
        poly(c, x, y - r, x + .30f * r, y - .29f * r, x + .98f * r, y - .21f * r,
            x + .49f * r, y + .24f * r, x + .59f * r, y + .86f * r, x, y + .58f * r,
            x - .59f * r, y + .86f * r, x - .49f * r, y + .24f * r,
            x - .98f * r, y - .21f * r, x - .30f * r, y - .29f * r, edge = r * .13f)
    }

    private fun eyes(
        x: Float, y: Float, s: Float, happy: Boolean = false, look: Offset = Offset.Zero, wince: Float = 0f
    ) {
        for (i in -1..1 step 2) {
            val a = x + i * .24f * s
            if (wince > .64f) {
                line(ink, a + .112f * s * i, y - .092f * s, a - .070f * s * i, y, .070f * s)
                line(ink, a + .112f * s * i, y + .092f * s, a - .070f * s * i, y, .070f * s)
            } else {
                val h = (1f - wince * .64f) * s
                if (!happy) oval(cream, a, y, .164f * s, .197f * h)
                val pupil = a + .053f * look.x * s
                val mid = y + (.01f + .05f * look.y) * h
                oval(ink, pupil, mid, .092f * s, .124f * h)
                dot(Color.White, pupil - .025f * s, mid - .041f * h, .036f * s)
            }
            if (happy) oval(pink, x + .40f * i * s, y + .154f * s, .072f * s, .041f * s)
        }
        if (happy) arc(ink, x, y + .104f * s, s * .116f, s * .106f, 10f, 160f, s * .043f)
    }

    /** A cut crystal is also the currency symbol on the workbench. */
    fun crystal(x: Float, y: Float, r: Float) {
        poly(cyan, x, y - r, x + .722f * r, y - .21f * r, x + .54f * r, y + .55f * r,
            x, y + r, x - .54f * r, y + .55f * r, x - .72f * r, y - .21f * r, edge = .11f * r)
        poly(Color.White, x, y - .89f * r, x - .19f * r, y - .13f * r, x - .642f * r, y - .211f * r)
        poly(teal, x + .66f * r, y - .176f * r, x, y + .87f * r, x - .19f * r, y - .13f * r)
        poly(indigo, x + .654f * r, y - .112f * r, x, y + .914f * r, x + .49f * r, y + .514f * r)
        line(frost, x - .50f * r, y - .141f * r, x + .58f * r, y - .176f * r, .089f * r)
    }

    fun lamp(wing: Float = 0f, danger: Boolean = false, shock: Float = 0f) {
        oval(ink.copy(.32f), 0f, .86f, .71f, .107f)
        for (i in -1..1 step 2) {
            val s = i.toFloat()
            val flap = wing * .18f
            poly(frost, .39f * s, -.10f, .99f * s, -.33f - flap, .87f * s, .03f - flap,
                .97f * s, .07f - flap, .77f * s, .38f - flap * .66f, .51f * s, .55f, edge = .052f)
            line(cyan, .52f * s, .29f, .78f * s, .07f - flap, .068f)
        }
        dot(ink, 0f, -.717f, .226f)
        dot(gold, 0f, -.717f, .159f)
        dot(ink, 0f, -.717f, .078f)
        box(brass, -.575f, -.39f, 1.15f, 1.09f, .23f, .071f)
        box(gold, -.49f, -.33f, .98f, .94f, .21f, .043f)
        oval(if (danger) Color(0xFFFFC9A0) else cream, 0f, .109f, .414f, .36f)
        if (shock > .34f) {
            eyes(0f, .04f, .83f, wince = 1f)
            oval(ink, 0f, .23f, .08f, .073f)
        } else if (danger) {
            for (s in -1..1 step 2) {
                oval(ink, s * .19f, .051f, .071f, .123f)
                line(ink, s * .12f, -.142f, s * .28f, -.084f, .043f)
            }
            oval(ink, 0f, .219f, .067f, .092f)
        } else eyes(0f, .059f, .85f, true)
        box(indigo, -.646f, .585f, 1.292f, .221f, .115f, .065f)
        poly(indigo, -.74f, -.355f, -.32f, -.718f, .32f, -.718f, .74f, -.355f,
            .55f, -.224f, -.55f, -.224f, edge = .068f)
        line(violet, -.46f, -.448f, -.269f, -.614f, .08f)
        star(0f, -.48f, .253f)
        dot(gold, 0f, .734f, .143f, .058f)
    }

    fun gate(exit: Offset) {
        oval(ink.copy(.38f), 0f, .69f, .92f, .23f)
        oval(ink, 0f, .04f, .81f, .83f)
        oval(shade, 0f, .09f, .662f, .68f)
        oval(Color(0xFF251938), 0f, .19f, .506f, .566f)
        for (i in -1..1 step 2) {
            box(soot, i * .68f - .128f, .06f, .256f, .649f, .08f, .051f)
            box(indigo, i * .68f - .179f, .54f, .358f, .216f, .052f, .047f)
            box(violet, i * .68f - .163f, .021f, .326f, .138f, .047f, .047f)
            dot(violet, i * .53f, -.21f, .087f)
        }
        arc(violet, 0f, .08f, .60f, .65f, 224f, 92f, .076f)
        poly(soot, -.24f, -.84f, .24f, -.84f, .145f, -.477f, -.145f, -.477f, edge = .045f)
        poly(pink, 0f, -.811f, .128f, -.689f, 0f, -.513f, -.128f, -.689f, edge = .035f)
        // A fixed arch and a sign pointing down the first stretch of road.
        // Reserve blinking eyes for actual, targetable enemies.
        val center = Offset(0f, .16f)
        val across = Offset(-exit.y, exit.x)
        val point = center + exit * .30f
        val tail = center - exit * .29f
        line(cream, tail.x, tail.y, point.x, point.y, .13f)
        for (s in -1..1 step 2) {
            val end = center + across * (.23f * s)
            line(cream, end.x, end.y, point.x, point.y, .13f)
        }
    }

    fun obstacle(kind: BeaconBlock, damage: Float = 0f) {
        oval(ink.copy(.33f), 0f, .675f, .88f, .17f)
        for (i in -1..1 step 2) {
            line(ink, .58f * i, .20f, .74f * i, -.384f, .19f)
            crystal(.693f * i, -.30f + .14f * i, .406f)
        }
        when (kind) {
            BeaconBlock.ROCK -> {
                poly(metal, -.75f, .602f, -.92f, .112f, -.5f, -.56f, .274f, -.66f,
                    .884f, .042f, .72f, .638f, edge = .066f)
                poly(Color(0xFF7086A6), -.75f, .567f, -.31f, -.071f, .49f, -.121f, .84f, .042f, .698f, .60f)
                poly(frost, -.5f, -.51f, .27f, -.61f, .428f, -.21f, -.27f, -.18f)
                line(ink, .19f, .625f, .093f, .25f, .062f)
                line(ink, .093f, .25f, -.089f, .21f, .059f)
            }
            BeaconBlock.CHEST -> {
                box(brass, -.78f, -.52f, 1.56f, 1.179f, .208f, .066f)
                box(red, -.68f, -.417f, 1.36f, .451f, .076f)
                for (i in -1..1 step 2) box(gold, i * .486f - .08f, -.499f, .16f, 1.07f, .045f, .044f)
                box(gold, -.80f, -.081f, 1.6f, .191f, .073f, .052f)
                star(0f, .112f, .286f)
                crystal(0f, .112f, .155f)
                line(cream, -.242f, -.241f, .124f, -.241f, .049f)
            }
            BeaconBlock.VINE -> {
                for (i in -1..1) {
                    val y = if (i == 0) -.312f else .078f
                    oval(moss, i * .481f, y, .421f, .478f, .052f)
                    oval(teal, i * .481f, y - .137f, .335f, .265f)
                }
                oval(moss, 0f, .24f, .637f, .482f, .059f)
                for (i in -1..1) star(i * .418f, if (i == 0) -.179f else .228f, .184f)
            }
        }
        if (damage > .12f) {
            line(ink, -.54f, -.29f, -.27f, -.09f, .047f)
            line(ink, -.27f, -.09f, -.45f, .03f, .047f)
            if (damage > .54f) line(ink, -.45f, .03f, -.27f, .414f, .047f)
        }
    }

    private fun longbow(angle: Float, recoil: Float, tension: Float) {
        val length = beaconBarrelLength(recoil, tension)
        val string = .20f - .397f * tension + recoil * .117f
        val reach = .674f - .064f * tension
        scope.withTransform({
            translate(0f, -.103f)
            rotate(angle * 57.29578f, Offset.Zero)
        }) {
            for (side in -1..1 step 2) {
                val tip = .131f - tension * .149f
                val bend = .40f - tension * .061f
                line(ink, tip, reach * side, string, 0f, .084f)
                line(cream, tip, reach * side, string, 0f, .04f)
                for (pass in 0..1) {
                    val width = if (pass == 0) .203f else .097f
                    val color = if (pass == 0) ink else gold
                    line(color, tip, reach * side, bend, .43f * side, width)
                    line(color, bend, .43f * side, .506f, 0f, width)
                }
                dot(brass, tip, reach * side, .106f, .047f)
            }
            line(ink, string, 0f, length, 0f, .158f)
            line(cream, string, 0f, length, 0f, .078f)
            poly(gold, length + .14f, 0f, length - .16f, -.164f, length - .124f, 0f,
                length - .16f, .164f, edge = .059f)
        }
    }

    private fun cannonTip(angle: Float, c: Color, recoil: Float, tension: Float) {
        val r = .292f
        val x = cos(angle)
        val y = sin(angle)
        val length = beaconBarrelLength(recoil, tension)
        val endX = x * length
        val endY = y * length - .103f
        line(ink, 0f, -.103f, endX, endY, r * 2.06f)
        line(c, 0f, -.103f, endX, endY, r * 1.55f)
        line(cream, -.06f * y, -.103f + .06f * x, endX - .06f * y, endY + .06f * x, .045f)
        dot(c, endX, endY, r, .061f)
        dot(ink, endX, endY, r * .49f)
        if (tension > 0f) dot(cream, endX, endY, .066f * tension)
        if (recoil > .30f) {
            val blast = .22f * recoil
            poly(cream, endX - y * blast, endY + x * blast,
                endX + x * blast * 1.9f, endY + y * blast * 1.9f,
                endX + y * blast, endY - x * blast, edge = .035f)
        }
    }

    fun tower(kind: BeaconKind, level: Int, angle: Float = -.4f, recoil: Float = 0f,
              spin: Float = 0f, assembly: Float = 1f, tension: Float = 0f) {
        val paint = kind.tint
        oval(ink.copy(.37f), 0f, .70f, .862f, .205f)
        box(shade, -.59f, .18f, 1.18f, .493f, .126f, .064f)
        for (i in -1..1 step 2) {
            val dx = i * (.552f + .18f * (1f - assembly))
            box(brass, dx - .109f, .102f, .218f, .474f, .069f, .048f)
            dot(gold, dx, .374f, .057f)
        }
        oval(paint, 0f, .237f, .606f, .269f, .066f)
        val y = -.159f + recoil * .087f + .19f * (1f - assembly) - .041f * tension
        when (kind) {
            ARROW -> {
                dot(brass, 0f, y, .434f, .067f)
                longbow(angle, recoil, tension)
                dot(gold, 0f, y, .295f, .059f)
                star(0f, y, .20f, cream)
            }
            ICE -> {
                val skirt = .598f + recoil * .122f - .068f * tension
                val sway = sin(recoil * 6.28f) * recoil * .235f
                dot(gold, 0f, y - .598f, .169f, .052f)
                dot(cyan, 0f, y - .10f, .48f, .061f)
                poly(cyan, -.47f, y - .132f, -.48f, y + .07f, -skirt, y + .328f,
                    skirt, y + .328f, .48f, y + .07f, .47f, y - .132f)
                for (s in -1..1 step 2) {
                    line(ink, .48f * s, y - .105f, skirt * s, y + .317f, .065f)
                }
                dot(gold, sway, .317f, .151f, .053f)
                box(frost, -skirt, y + .323f, 2f * skirt, .173f, .089f, .066f)
                for (i in 0..2) {
                    val x = cos(i * 1.0472f + .47f * recoil) * .326f
                    val dy = sin(i * 1.0472f + .47f * recoil) * .326f
                    line(Color.White, x, dy + y, -x, y - dy, .083f)
                }
            }
            BOMB -> {
                dot(red, 0f, y, .555f, .079f)
                poly(gold, -.35f, -.63f, -.205f + recoil * .09f, -.97f + recoil * .16f,
                    -.054f, -.68f, .111f, -.87f - recoil * .12f, .30f, -.59f, edge = .064f)
                cannonTip(angle, ember, recoil, tension)
                dot(ember, 0f, y, .298f, .054f)
                arc(cream, -.06f, y - .045f, .15f, .15f, 196f, 72f, .073f)
            }
            RAY -> {
                poly(pink, 0f, y - .761f, .582f, y - .08f, 0f, y + .56f, -.582f, y - .08f, edge = .064f)
                poly(cream, -.447f, y - .09f, 0f, y - .63f, -.164f, y - .042f)
                poly(red, .042f, y + .43f, .445f, y - .066f, .21f, y - .09f)
                dot(Color.White, .116f, y - .132f, .098f + .152f * recoil + .081f * tension)
                if (recoil > 0f) for (i in -1..1 step 2) {
                    line(cream, .34f * i, y - .11f, (.34f + .47f * recoil) * i, y - .11f, .084f)
                }
            }
            FORK -> {
                oval(indigo, 0f, y, .688f, .381f, .069f)
                for (i in -1..1) dot(violet, (.409f + .103f * recoil) * i,
                    y - (if (i == 0) .24f else .067f), .318f, .053f)
                oval(violet, 0f, y, .56f, .26f)
                poly(gold, -.012f, y - .44f, .298f, y - .44f, .126f, y - .14f, .41f, y - .14f,
                    -.14f, y + .50f, -.033f, y + .069f, -.345f, y + .069f, edge = .049f)
            }
            WIND -> {
                dot(moss, 0f, y, .367f, .062f)
                for (i in 0..3) {
                    val dir = spin + i * 1.5708f
                    val x = cos(dir)
                    val dy = sin(dir)
                    poly(teal, 0f, y, x * .724f, y + dy * .724f, .644f * x - .36f * dy, y + .644f * dy + .36f * x,
                        .226f * x - .227f * dy, y + .226f * dy + .227f * x, edge = .055f)
                }
                dot(gold, 0f, y, .215f, .065f)
            }
        }
        repeat(level) { i ->
            val hop = if (i + 1 == level) .29f * sin(assembly * 3.14159f) else 0f
            star((i * 2 - level + 1) * .234f, .581f - hop, .228f + hop * .22f)
        }
    }

    fun monster(
        kind: BeaconFoe, step: BeaconStride? = null, forward: Offset = Offset.Zero,
        hit: Offset = Offset.Zero, hurt: Float = 0f, rush: Boolean = false,
        falling: Float = 0f, casting: Float = 0f, ankle: ((BeaconFoot) -> BeaconAnkle)? = null
    ) {
        val base = when (kind) {
            BeaconFoe.PUFF, BeaconFoe.DROP -> soot
            BeaconFoe.RUNNER -> red
            BeaconFoe.SHELL -> indigo
            BeaconFoe.ECHO -> violet
            BeaconFoe.FROST -> cyan
            BeaconFoe.TWIN, BeaconFoe.CHIEF -> shade
            BeaconFoe.MENDER -> teal
        }
        val color = lerp(if (rush) ember else base, cream, .34f * hurt)
        val hover = kind == BeaconFoe.ECHO || kind == BeaconFoe.FROST || kind == BeaconFoe.CHIEF
        val heavy = kind == BeaconFoe.SHELL || kind == BeaconFoe.CHIEF
        val run = kind == BeaconFoe.RUNNER
        val jump = step?.lift ?: 0f
        val shift = step?.weight ?: 0f
        val lag = if (step == null) 0f else sin(step.angle - .81f)
        val sail = if (hover && step != null) sin(step.angle * 1.4f) else 0f
        val lean = if (rush || run) .137f else .064f
        val dx = forward.x * lean + shift * .048f + hit.x * hurt * (if (heavy) .11f else .19f)
        val dy = when {
            hover -> -.066f - .10f * sail
            heavy -> -.069f * jump
            run -> -.185f * jump
            else -> -.127f * jump
        } + .076f * hurt * (hit.y + 1f) + .35f * falling
        val tilt = shift * (if (heavy) 2f else 4f) + forward.x * lean * 39f +
            hit.x * (hurt * 13f + falling * 27f)
        val squash = (if (hover) 0f else .046f - .077f * jump) + .142f * hurt + .44f * falling
        val fade = 1f - falling
        oval(ink.copy(.27f * fade), 0f, .775f, (.67f - .082f * jump) * fade, .137f)
        if (hover) {
            for (i in -1..1 step 2) {
                val x = dx + i * .26f - forward.x * .094f
                val y = .493f + dy + i * shift * .084f
                oval(if (kind == BeaconFoe.CHIEF) gold else color, x, y, .143f, .173f, .065f)
            }
        } else {
            fun boot(leg: Int, foot: BeaconFoot?) {
                val side = leg.toFloat()
                val reach = (foot?.lead ?: 0f) * (step?.stride ?: 0f) / kind.radius
                val lift = (foot?.lift ?: 0f) * (if (run) .32f else .232f)
                val anchor = if (foot == null) null else ankle?.invoke(foot)
                val vertical = kotlin.math.abs(anchor?.directionY ?: forward.y)
                val spread = if (step == null) .32f else .135f + .185f * vertical
                val ankleX = side * spread + (anchor?.x ?: (forward.x * reach))
                val ankleY = .711f + .049f * side - lift + (anchor?.y ?: (forward.y * reach))
                val hipX = dx * .67f + side * .18f
                val kneeX = (hipX + ankleX) * .50f + forward.x * (.078f + lift * .50f)
                val kneeY = .225f + ankleY * .36f + dy * .58f - lift * .4f
                val toeX = ankleX + forward.x * .055f
                val toeY = ankleY + (foot?.toe ?: 0f) * .092f
                line(ink, hipX, .243f + dy, kneeX, kneeY, .151f)
                line(ink, kneeX, kneeY, ankleX, ankleY, .136f)
                oval(ink, toeX, toeY, .19f, .137f)
                val shoe = if (kind == BeaconFoe.SHELL) metal else if (leg == -1) shade else color
                oval(shoe, toeX, toeY - .023f, .136f, .067f)
                if (leg == 1) line(cream, toeX - .09f, toeY + .043f, toeX + .09f, toeY + .043f, .038f)
            }
            boot(-1, step?.rear)
            boot(1, step?.front)
        }
        // Only the torso rolls. Supporting feet and the ground shadow stay put.
        scope.withTransform({
            translate(dx, dy)
            rotate(tilt, Offset.Zero)
            scale(1f + squash * .45f, 1f - squash, Offset.Zero)
        }) {
            for (i in -1..1 step 2) {
                val s = i.toFloat()
                when (kind) {
                    BeaconFoe.RUNNER -> {
                        val midX = s * .411f - forward.x * .091f
                        val tipX = s * (.49f + .091f * lag) - forward.x * (.22f + .10f * jump) - hit.x * hurt * .14f
                        val tipY = -.786f + lag * s * .137f + hurt * .14f
                        line(ink, midX, -.254f, tipX, tipY, .359f)
                        line(color, midX, -.254f, tipX, tipY, .239f)
                        line(pink, midX, -.354f, tipX, tipY, .105f)
                    }
                    BeaconFoe.ECHO -> {
                        val apex = -.33f - sail * .446f
                        poly(gold, .25f * s, -.318f, 1.04f * s, apex, .81f * s,
                            apex + .286f, .92f * s, apex + .39f, .43f * s, .291f, edge = .061f)
                        line(cream, .56f * s, -.108f, .86f * s, apex + .133f, .064f)
                    }
                    BeaconFoe.FROST -> {
                        val edgeX = (.618f + .098f * s * lag) * s
                        poly(frost, .24f * s, -.31f, edgeX, -.863f + .107f * sail, .68f * s, .042f, edge = .06f)
                        line(Color.White, .48f * s, -.35f, edgeX, -.65f + .107f * sail, .059f)
                    }
                    BeaconFoe.CHIEF -> {
                        val tip = -.256f - sail * .476f + .197f * hurt
                        val span = 1.023f - .124f * sail * sail
                        poly(color, .37f * s, -.24f, span * s, tip, .9f * s, tip + .389f,
                            .759f * s, tip + .298f, .679f * s, tip + .58f, .46f * s, .542f, edge = .06f)
                        line(violet, .56f * s, .149f, .847f * s, tip + .195f, .081f)
                        poly(ember, .19f * s, -.57f, .741f * s, -.89f + .11f * lag, .631f * s, -.20f, edge = .061f)
                    }
                    else -> Unit
                }
                if (!hover && kind != BeaconFoe.TWIN && kind != BeaconFoe.DROP) {
                    val reach = (if (run) .24f else .154f) * shift * s
                    val handX = .598f * s + forward.x * reach - .057f * hurt * hit.x
                    val handY = .25f - .153f * s * lag - .32f * casting - .14f * hurt
                    line(ink, .408f * s, .054f, handX, handY, .176f)
                    oval(color, handX, handY, .137f, .152f, .057f)
                }
            }
            when (kind) {
                BeaconFoe.RUNNER -> {
                    // Long head, climbing ears and a split scarf in the direction of travel.
                    val back = if (forward.x < 0f) 1f else -1f
                    val end = .43f + .142f * lag
                    poly(ember, .242f * back, .194f, 1.02f * back, end - .25f,
                        .904f * back, end, 1.016f * back, end + .077f, .24f * back, .463f, edge = .055f)
                    oval(color, 0f, -.064f, .538f, .633f, .068f)
                    arc(gold, 0f, .128f, .49f, .323f, 23f, 134f, .127f)
                }
                BeaconFoe.SHELL -> {
                    box(color, -.705f, -.419f, 1.41f, .946f, .272f, .073f)
                    box(ink, -.59f, -.227f, 1.18f, .463f, .134f)
                    for (s in -1..1 step 2) dot(metal, .48f * s, .357f, .068f)
                }
                BeaconFoe.FROST -> {
                    poly(color, 0f, -.941f, .627f, -.207f, .52f, .317f, 0f, .645f, -.52f, .317f,
                        -.627f, -.207f, edge = .064f)
                    poly(frost, -.455f, -.298f, 0f, -.845f, .099f, -.253f)
                    poly(frost, -.424f, .329f, .445f, .3f, 0f, .56f)
                }
                BeaconFoe.MENDER -> {
                    for (s in -1..1 step 2) {
                        val tip = -.825f - .11f * casting + s * .064f * lag
                        poly(moss, 0f, -.352f, .30f * s, tip + .045f, .642f * s, tip,
                            .49f * s, -.37f, edge = .063f)
                    }
                    oval(color, 0f, -.008f, .549f, .566f, .061f)
                    for (i in -1..1) oval(cream, i * .29f, .431f - i * i * .045f, .194f, .136f, .043f)
                }
                BeaconFoe.ECHO -> {
                    poly(color, -.605f, -.772f, 0f, -.493f, .605f, -.772f, .64f, .112f,
                        .417f, .326f, 0f, .55f, -.417f, .326f, -.64f, .112f, edge = .069f)
                    poly(gold, -.027f, -.546f, .178f, -.546f, -.022f, -.261f, .048f, -.43f, -.156f, -.43f)
                }
                BeaconFoe.DROP -> {
                    poly(color, -.504f, -.209f, .111f + .122f * lag, -.932f, .519f, -.194f, edge = .065f)
                    oval(color, 0f, .04f, .581f, .528f, .064f)
                    dot(cream, -.23f, -.298f, .066f)
                }
                BeaconFoe.CHIEF -> {
                    oval(color, 0f, -.061f, .691f, .684f, .077f)
                    for (s in -1..1 step 2) {
                        line(gold, s * .092f, -.224f, s * .535f, -.426f, .104f)
                        line(cream, s * .154f, .396f, s * .233f, .468f, .07f)
                    }
                }
                BeaconFoe.PUFF, BeaconFoe.TWIN -> oval(color, 0f, -.044f, .663f, .566f, .069f)
            }
            val gaze = Offset(.137f * forward.x, -.011f + .064f * forward.y)
            val wince = maxOf(hurt, falling)
            if (kind == BeaconFoe.TWIN) {
                for (i in -1..1 step 2) {
                    val y = -.061f + .123f * shift * i
                    val x = (.338f + falling * .28f) * i
                    oval(lerp(soot, cream, .28f * hurt), x, y, .414f, .465f, .061f)
                    eyes(x + .045f * forward.x, y, .67f, look = forward, wince = wince)
                }
            } else {
                if (kind == BeaconFoe.CHIEF) {
                    for (i in -1..1 step 2) dot(gold, gaze.x + .274f * i, gaze.y, .261f, .055f)
                    poly(amberColor, gaze.x, gaze.y + .358f, gaze.x + .146f, gaze.y + .125f,
                        gaze.x - .146f, gaze.y + .125f, edge = .043f)
                } else if (wince > .4f) {
                    oval(ink, gaze.x, gaze.y + .269f, .084f, .064f)
                } else if (kind != BeaconFoe.DROP) {
                    arc(ink, gaze.x, gaze.y + .172f, .108f, .086f, 12f, 156f, .047f)
                }
                eyes(gaze.x, gaze.y, if (kind == BeaconFoe.CHIEF) 1.11f else 1f, look = forward, wince = wince)
            }
            val cap = .04f * lag + .072f * hurt
            when (kind) {
                BeaconFoe.SHELL -> {
                    oval(metal, 0f, -.464f + cap, .68f, .399f, .058f)
                    box(shade, -.754f, -.417f + cap, 1.508f, .201f, .083f, .064f)
                    box(gold, -.113f, -.878f + cap, .226f, .646f, .068f, .044f)
                    line(cream, -.45f, -.584f + cap, -.31f, -.696f + cap, .067f)
                }
                BeaconFoe.CHIEF -> star(0f, -.554f + cap, .262f)
                BeaconFoe.MENDER -> {
                    val y = -.526f + cap - .106f * casting
                    dot(cream, 0f, y, .32f + .037f * casting, .058f)
                    line(moss, -.16f, y, .16f, y, .096f)
                    line(moss, 0f, y - .16f, 0f, y + .16f, .096f)
                }
                BeaconFoe.FROST -> star(0f, -.484f + cap, .242f, frost)
                BeaconFoe.PUFF -> {
                    val tip = .132f + .232f * lag - .133f * forward.x - hit.x * hurt * .269f
                    line(ink, 0f, -.546f, tip * .34f, -.719f + cap, .075f)
                    line(ink, tip * .34f, -.719f + cap, tip, -.838f + cap, .071f)
                    dot(pink, tip, -.843f + cap, .131f, .048f)
                }
                else -> Unit
            }
        }
    }
}

private val amberColor = Color(0xFFFF993F)
