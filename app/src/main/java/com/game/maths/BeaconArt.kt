package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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

    private fun eyes(x: Float, y: Float, s: Float, happy: Boolean = false) {
        for (i in -1..1 step 2) {
            val a = x + i * .24f * s
            if (!happy) oval(cream, a, y, .158f * s, .192f * s)
            oval(ink, a, y + .01f * s, .083f * s, .126f * s)
            dot(Color.White, a - .022f * s, y - .036f * s, .034f * s)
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

    fun lamp(wing: Float = 0f, danger: Boolean = false) {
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
        if (danger) {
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

    fun gate() {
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
        eyes(0f, .22f, .87f)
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

    private fun cannonTip(angle: Float, c: Color, recoil: Float, big: Boolean = false) {
        val r = if (big) .292f else .20f
        val x = cos(angle)
        val y = sin(angle)
        val length = .73f - .235f * recoil
        val endX = x * length
        val endY = y * length - .103f
        line(ink, 0f, -.103f, endX, endY, r * 2.06f)
        line(c, 0f, -.103f, endX, endY, r * 1.55f)
        line(cream, -.06f * y, -.103f + .06f * x, endX - .06f * y, endY + .06f * x, .045f)
        dot(c, endX, endY, r, .061f)
        dot(ink, endX, endY, r * .49f)
        if (recoil > .30f) {
            val blast = .22f * recoil
            poly(cream, endX - y * blast, endY + x * blast,
                endX + x * blast * 1.9f, endY + y * blast * 1.9f,
                endX + y * blast, endY - x * blast, edge = .035f)
        }
    }

    fun tower(kind: BeaconKind, level: Int, angle: Float = -.4f, recoil: Float = 0f,
              spin: Float = 0f, assembly: Float = 1f) {
        val paint = kind.tint
        oval(ink.copy(.37f), 0f, .70f, .862f, .205f)
        box(shade, -.59f, .18f, 1.18f, .493f, .126f, .064f)
        for (i in -1..1 step 2) {
            val dx = i * (.552f + .18f * (1f - assembly))
            box(brass, dx - .109f, .102f, .218f, .474f, .069f, .048f)
            dot(gold, dx, .374f, .057f)
        }
        oval(paint, 0f, .237f, .606f, .269f, .066f)
        val y = -.159f + recoil * .087f + .19f * (1f - assembly)
        when (kind) {
            ARROW -> {
                dot(brass, 0f, y, .539f, .067f)
                cannonTip(angle, gold, recoil)
                dot(gold, 0f, y, .295f, .059f)
                star(0f, y, .20f, cream)
            }
            ICE -> {
                dot(cyan, 0f, y, .523f, .062f)
                val skirt = .63f + recoil * .128f
                box(frost, -skirt, .088f, 2f * skirt, .222f, .09f, .063f)
                dot(gold, 0f, y - .589f, .141f, .052f)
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
                cannonTip(angle, ember, recoil, true)
                dot(ember, 0f, y, .298f, .054f)
                arc(cream, -.06f, y - .045f, .15f, .15f, 196f, 72f, .073f)
            }
            RAY -> {
                poly(pink, 0f, y - .761f, .582f, y - .08f, 0f, y + .56f, -.582f, y - .08f, edge = .064f)
                poly(cream, -.447f, y - .09f, 0f, y - .63f, -.164f, y - .042f)
                poly(red, .042f, y + .43f, .445f, y - .066f, .21f, y - .09f)
                dot(Color.White, .116f, y - .132f, .098f + .152f * recoil)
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
                    val dir = spin + i * 1.5708f - recoil * .955f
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

    fun monster(kind: BeaconFoe, stride: Float, flash: Boolean, rush: Boolean) {
        val color = when {
            flash -> Color(0xFFFFE4C8)
            rush -> ember
            else -> when (kind) {
                BeaconFoe.PUFF -> soot
                BeaconFoe.RUNNER -> red
                BeaconFoe.SHELL -> indigo
                BeaconFoe.ECHO -> violet
                BeaconFoe.FROST -> cyan
                BeaconFoe.TWIN -> shade
                BeaconFoe.MENDER -> teal
                BeaconFoe.CHIEF -> shade
                BeaconFoe.DROP -> soot
            }
        }
        val bounce = -.103f * kotlin.math.abs(stride)
        oval(ink.copy(.23f), 0f, .697f, .731f, .168f)
        for (i in -1..1 step 2) {
            val foot = stride * i
            val bootX = i * .35f + foot * .114f
            val bootY = .586f + .153f * foot
            line(ink, i * .292f, .338f, bootX, bootY, .137f)
            oval(ink, bootX, bootY, .215f, .136f)
            oval(if (kind == BeaconFoe.SHELL) metal else color, bootX, bootY - .03f, .157f, .074f)
            when (kind) {
                BeaconFoe.RUNNER -> {
                    val earX = i * (.48f - .136f * stride)
                    val earY = -.65f + foot * .112f
                    line(ink, i * .34f, -.188f, earX, earY, .413f)
                    line(color, i * .34f, -.188f, earX, earY, .297f)
                    line(pink, i * .36f, -.275f, earX, earY, .108f)
                }
                BeaconFoe.ECHO -> poly(gold, .28f * i, -.284f, .941f * i, -.541f + foot * .282f,
                    .659f * i, .079f + foot * .16f, edge = .066f)
                BeaconFoe.FROST -> poly(frost, .24f * i, -.31f, (.62f + foot * .098f) * i,
                    -.841f + stride * .11f, .68f * i, .042f, edge = .06f)
                BeaconFoe.CHIEF -> {
                    val flap = .315f * stride
                    poly(color, .37f * i, -.24f, 1.03f * i, -.534f + flap, .91f * i, .188f + flap,
                        .49f * i, .606f, edge = .06f)
                    line(violet, .56f * i, .19f, .895f * i, -.20f + flap, .081f)
                    poly(ember, .19f * i, -.57f, .741f * i, -.936f + .11f * stride, .631f * i, -.20f, edge = .061f)
                }
                else -> Unit
            }
        }
        oval(color, 0f, .047f + bounce, .7f, .603f, .068f)
        if (kind == BeaconFoe.TWIN) {
            for (i in -1..1 step 2) {
                val y = -.023f + .12f * stride * i
                oval(soot, .352f * i, y, .428f, .498f, .06f)
                eyes(i * .352f, y, .695f)
            }
        } else {
            if (kind == BeaconFoe.CHIEF) {
                for (i in -1..1 step 2) dot(gold, .29f * i, -.046f + bounce, .27f, .056f)
                poly(amberColor, 0f, .33f + bounce, .146f, .098f + bounce, -.146f, .098f + bounce, edge = .043f)
            }
            eyes(0f, bounce + .069f, if (kind == BeaconFoe.CHIEF) 1.14f else 1f)
        }
        when (kind) {
            BeaconFoe.SHELL -> {
                oval(metal, 0f, -.405f + bounce, .662f, .391f, .058f)
                box(shade, -.754f, -.342f + bounce, 1.508f, .208f, .083f, .064f)
                box(gold, -.113f, -.841f + bounce, .226f, .646f, .068f, .044f)
            }
            BeaconFoe.CHIEF -> star(0f, -.543f + bounce, .283f)
            BeaconFoe.MENDER -> {
                dot(cream, 0f, -.516f + bounce, .32f, .058f)
                line(moss, -.16f, -.516f + bounce, .16f, -.516f + bounce, .096f)
                line(moss, 0f, -.676f + bounce, 0f, -.356f + bounce, .096f)
            }
            BeaconFoe.FROST -> star(0f, -.43f + bounce, .24f, frost)
            BeaconFoe.PUFF -> {
                val tip = .127f + .21f * stride
                line(ink, 0f, -.485f + bounce, tip, -.754f + bounce, .076f)
                dot(pink, tip, -.769f + bounce, .123f, .047f)
            }
            else -> Unit
        }
    }
}

private val amberColor = Color(0xFFFF993F)
