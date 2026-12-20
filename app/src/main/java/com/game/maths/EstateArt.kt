package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import com.game.maths.EstateRegion.*
import com.game.maths.EstateTile.*
import kotlin.math.cos
import kotlin.math.sin

internal val EstateSuits = listOf(Color(0xFF79EFE2), Color(0xFFFFB578), Color(0xFFFFACCA), Color(0xFFC3AFF9))
private val red = Color(0xFFEB575E)
private val lake = Color(0xFF3E9DCD)
private val teal = Color(0xFF25AD96)
private val emerald = Color(0xFF278669)
private val amber = Color(0xFFF69E3F)
private val violet = Color(0xFF8768C6)
private val peach = Color(0xFFFFC1A2)

@Composable
internal fun EstateEmblem(modifier: Modifier) {
    Canvas(modifier) {
        estateSprite(center, size.minDimension * .47f) {
            oval(ink.copy(.24f), 0f, .83f, .85f, .14f)
            // Captain Gull, carrying the station's brass fare token.
            box(amber, -.84f, .08f, 1.62f, .75f, .18f, .075f)
            line(ink, -.62f, .47f, .62f, .47f, .055f)
            oval(lake, 0f, .50f, .57f, .42f, .07f)
            poly(cream, -.31f, .24f, 0f, .82f, .31f, .24f, edge = .04f)
            poly(red, -.02f, .30f, -.14f, .63f, 0f, .77f, .13f, .63f, edge = .04f)
            oval(cream, -.54f, .36f, .21f, .27f, .06f)
            head(0, -.06f)
            coin(.58f, .50f, .38f)
            oval(cream, .81f, .51f, .13f, .18f, .047f)
        }
    }
}

internal fun DrawScope.estateSprite(point: Offset, r: Float, body: EstateArt.() -> Unit) {
    if (r <= 0) return
    val art = EstateArt(this)
    withTransform({
        translate(point.x, point.y)
        scale(r, r, Offset.Zero)
    }) { art.body() }
}

internal class EstateArt(scope: DrawScope) : GardenArt(scope) {
    fun coin(x: Float, y: Float, r: Float) {
        dot(amber, x, y + r * .10f, r, r * .14f)
        dot(gold, x, y - r * .04f, .92f * r, r * .1f)
        arc(cream, x, y - .04f * r, .74f * r, .74f * r, 180f, 97f, .12f * r)
        poly(amber, x, y - .68f * r, x + .46f * r, y - .08f * r, x, y + .51f * r, x - .46f * r, y - .08f * r)
    }

    fun head(player: Int, y: Float = .20f, pose: EstatePace = EstatePace()) {
        val pelt = when (player) {
            0 -> cream
            1 -> Color(0xFFD99257)
            2 -> Color(0xFFFF9455)
            else -> Color(0xFFB8B4E4)
        }
        val turn = pose.facing.x
        val away = (-pose.facing.y).coerceAtLeast(0f)
        val down = pose.facing.y.coerceAtLeast(0f)
        val bounce = .08f * pose.squash - .052f * pose.airborne
        for (i in -1..1 step 2) {
            val s = i.toFloat()
            val tilt = s * pose.stride * .08f + bounce
            if (player == 1) {
                dot(pelt, .47f * s, y - .44f + tilt, .26f, .075f)
                dot(peach, .47f * s, y - .44f + tilt, .14f)
            }
            if (player >= 2) {
                val ear = (if (player == 2) .60f else .51f) * s - .14f * turn * pose.airborne
                val tip = y - (if (player == 2) .95f else .78f) + tilt
                poly(pelt, .17f * s, y - .47f, ear, tip, .69f * s, y - .10f, edge = .071f)
                poly(peach, .33f * s, y - .46f, .72f * ear + .13f * s, tip + .17f, .62f * s, y - .17f)
            }
        }
        when (player) {
            2 -> poly(pelt, -.65f, y - .31f, -.32f, y - .56f, .24f, y - .56f,
                .65f, y - .27f, .79f, y + .025f, .65f, y + .19f, .05f, y + .46f,
                -.62f, y + .21f, -.81f, y + .02f, edge = .075f)
            3 -> {
                oval(pelt, 0f, y - .08f, .66f, .523f - .054f * pose.squash, .073f)
                for (j in -1..1) {
                    val x = j * .172f + .093f * turn
                    line(violet, x * 1.17f, y - .49f, x, y - (if (j == 0) .272f else .343f), .084f)
                }
            }
            else -> oval(pelt, 0f, y - .06f, (if (player == 1) .73f else .68f) + .04f * pose.squash,
                .54f - .04f * pose.squash, .073f)
        }
        val face = 1f - estateEase(away, .28f, .79f)
        val eyeY = y - .06f + .108f * down - .10f * away
        val muzzleX = .32f * turn
        if (player == 0) {
            val cap = y + bounce + .062f * down
            oval(cream, -.05f, cap - .54f, .66f, .29f, .065f)
            box(ink, -.52f, cap - .52f, 1.08f, .19f, .065f)
            if (face > .04f) {
                oval(lake, .04f + .14f * turn, cap - .34f, .53f, .09f * face, .055f)
                dot(gold, .22f * turn, cap - .56f, .139f * face, .045f)
                line(cream, -.05f + .22f * turn, cap - .59f, .22f * turn, cap - .53f, .05f)
            } else box(gold, -.14f, cap - .48f, .28f, .12f, .05f)
        } else if (face > .04f) {
            when (player) {
                2 -> poly(cream, -.73f, y + .032f, -.38f, y + .079f, muzzleX, y + .21f,
                    .35f, y + .071f, .71f, y + .031f, .53f, y + .22f, .05f, y + .405f, -.54f, y + .19f)
                3 -> for (i in -1..1 step 2) {
                    val a = i.toFloat()
                    oval(cream, muzzleX + .128f * a, eyeY + .229f, .177f * face, .144f * face)
                    line(ink, .44f * a, eyeY + .17f, .789f * a, eyeY + .10f, .048f)
                    line(ink, .45f * a, eyeY + .22f, .752f * a, eyeY + .294f, .048f)
                }
                else -> oval(cream, muzzleX, eyeY + .22f, .39f * face, .23f * face)
            }
        }
        if (face <= .04f) return
        for (i in -1..1 step 2) {
            val s = i.toFloat()
            val x = s * (.26f - .057f * kotlin.math.abs(turn)) + .257f * turn
            val depth = face * (1f - .31f * (turn * s).coerceAtLeast(0f))
            if (pose.squash > .68f || pose.wave > .69f) {
                arc(ink, x, eyeY, .096f, .066f, 195f, 150f, .051f)
            } else {
                oval(ink, x, eyeY, .075f * depth, .116f * depth)
                dot(Color.White, x - .02f + .018f * turn, eyeY - .043f, .03f * depth)
            }
            oval(Color(0xFFFF9081), x + .176f * s, eyeY + .157f, .10f * depth, .061f * depth)
        }
        if (player == 0) {
            oval(amber, muzzleX, eyeY + .208f, .215f * face, (.119f + pose.wave * .073f) * face, .047f)
            arc(ink, muzzleX, eyeY + .177f, .182f * face, .038f, 0f, 180f, .032f)
        } else {
            when (player) {
                1 -> oval(ink, muzzleX, eyeY + .125f, .145f * face, .09f * face)
                else -> poly(if (player == 3) red else ink,
                    muzzleX - .118f, eyeY + .14f, muzzleX + .118f, eyeY + .14f,
                    muzzleX, eyeY + .276f, edge = .027f)
            }
            if (player != 2) arc(ink, muzzleX, eyeY + .185f, .112f * face, .112f * face, 16f, 145f, .04f)
        }
    }

    /** Ground contact is separate from the jacket and boots so the shadow never floats. */
    fun plinth(active: Boolean, lift: Float) {
        val squash = 1f - .29f * lift
        oval(ink.copy(.28f - .08f * lift), 0f, .83f, .80f * squash, .15f * squash)
        val edge = 1f - estateEase(lift, 0f, .63f)
        if (edge > .01f) {
            oval(if (active) amber else ink, 0f, .72f, .70f * edge, .225f * edge, .075f * edge)
            oval(if (active) gold else cream, 0f, .61f, .69f * edge, .193f * edge, .064f * edge)
        }
    }

    fun pawn(player: Int, active: Boolean, pace: EstatePace = EstatePace(), onBase: Boolean = true) {
        val suit = EstateSuits[player]
        val turn = pace.facing.x
        val away = (-pace.facing.y).coerceIn(0f, 1f)
        val spring = pace.airborne
        val squeeze = pace.squash
        val swing = pace.stride
        if (onBase) plinth(active, spring)
        // Keep a recognisable outline even when several pawns share a square:
        // a rolled sleeping mat, a white-tipped brush or a curling tail.
        when (player) {
            1 -> {
                val top = -.068f + squeeze * .13f - spring * .08f
                box(emerald, -.741f, top, .56f, .62f, .147f, .065f)
                box(Color(0xFF92522D), -.842f, top - .064f, .487f, .26f, .108f, .066f)
                line(gold, -.679f, top - .046f, -.679f, top + .166f, .072f)
            }
            2 -> scope.withTransform({ rotate(13f * swing - 9f * squeeze, Offset(-.30f, .50f)) }) {
                poly(amber, -.21f,.57f, -.55f,.65f, -.86f,.44f, -.942f,-.002f,
                    -.54f,.13f, -.31f,.29f, edge = .068f)
                poly(cream, -.896f,.064f, -.64f,.193f, -.769f,.294f, -.703f,.421f, -.831f,.364f)
            }
            3 -> scope.withTransform({ rotate(-17f * swing, Offset(.49f, .41f)) }) {
                arc(ink, .61f, .31f, .21f, .26f, 136f, -229f, .211f)
                arc(violet, .61f, .31f, .21f, .26f, 136f, -229f, .114f)
            }
        }
        for (i in -1..1 step 2) {
            val s = i.toFloat()
            val lift = (s * swing).coerceAtLeast(0f)
            val hip = .21f * s
            val knee = hip + .27f * turn * lift
            val footX = s * (.26f + .13f * squeeze) + turn * (s * swing * .27f - .088f * spring)
            val footY = .64f - .17f * lift + .076f * pace.facing.y * s * swing
            line(ink, hip, .44f, knee, .55f - .16f * lift, .162f)
            line(ink, knee, .55f - .16f * lift, footX, footY, .148f)
            oval(ink, footX + .03f * turn, footY, .177f, .113f)
            if (spring > .02f) oval(if (player == 0) amber else suit, footX, footY, .112f, .054f)
        }
        val shoulder = .15f + .129f * squeeze
        val twist = .073f * swing
        box(suit, -.42f + twist, shoulder, .84f, .46f - squeeze * .105f, .18f, .085f)
        val neck = .11f * turn + twist
        when {
            player == 1 && away > .46f -> {
                box(emerald, -.38f + twist, .249f, .76f, .371f, .074f, .068f)
                line(gold, -.30f + twist, .452f, .30f + twist, .452f, .084f)
            }
            player == 1 -> for (i in -1..1 step 2) {
                line(emerald, .282f * i, shoulder, .22f * i, .53f, .096f)
            }
            player == 2 -> {
                val end = .57f + .11f * swing
                poly(red, neck - .29f, .259f, neck + .275f, .255f, .45f, end, .21f, .49f,
                    -.05f, .573f, edge = .048f)
            }
            player == 3 -> {
                line(ink, -.34f, .24f, .239f, .493f, .075f)
                box(amber, -.024f + twist, .374f, .416f, .251f, .071f, .052f)
                dot(cream, .183f + twist, .47f, .052f, .022f)
            }
            else -> {
                poly(lake, neck - .39f, shoulder + .08f, neck + .39f, shoulder + .08f,
                    neck, shoulder + .42f, edge = .04f)
                poly(red, neck, .234f, neck + .092f, .46f, neck, .62f,
                    neck - .092f - .11f * turn * spring, .44f, edge = .029f)
            }
        }
        for (i in -1..1 step 2) {
            val s = i.toFloat()
            val wave = if (s > 0f) pace.wave else 0f
            val elbow = (.48f + .15f * spring + .20f * wave) * s - .17f * turn * swing * s
            val y = .35f + .24f * swing * s - .43f * wave + .07f * squeeze
            line(ink, twist + s * .35f, shoulder + .13f, elbow, y, .217f)
            line(suit, twist + s * .35f, shoulder + .13f, elbow, y, .111f)
            oval(cream, elbow, y, .14f, .157f, .055f)
        }
        val nod = .157f * squeeze - .026f * pace.wave
        scope.withTransform({
            translate(.07f * turn, nod)
            rotate(7f * turn * spring + 4f * swing - 7f * pace.wave, Offset(0f, .28f))
        }) {
            head(player, -.114f, pace)
            if (active) {
                scope.withTransform({
                    translate(-.08f * turn * spring, .088f * squeeze - .065f * spring)
                    rotate(-9f * swing, Offset(0f, -.68f))
                }) {
                    poly(gold, -.30f, -.68f, -.34f, -.95f, -.15f, -.84f, 0f, -1.04f,
                        .15f, -.84f, .34f, -.95f, .3f, -.68f, edge = .056f)
                    dot(red, 0f, -.808f, .065f)
                }
            }
        }
    }

    private fun shopDoor(x: Float, swing: Float) {
        box(ink, x - .216f, .06f, .432f, .61f, .057f)
        if (swing > 0f) box(gold, x - .145f, .13f, .29f, .46f, .02f)
        scope.withTransform({ scale(1f - .76f * swing, 1f, Offset(x - .145f, .13f)) }) {
            box(teal, x - .145f, .13f, .29f, .46f, .02f)
            box(cream, x - .095f, .18f, .19f, .18f, .032f)
            dot(gold, x + .078f, .448f, .041f)
        }
    }

    private fun bakery(open: Float, swing: Float) {
        // Chimney, glazed oven, loaf and a roll-out pastry awning.
        box(red, .404f, -.707f, .24f, .48f, .047f, .062f)
        box(amber, .345f, -.808f, .36f, .157f, .057f, .056f)
        box(Color(0xFFFFEEBF), -.68f, -.34f, 1.36f, 1.0f, .084f, .065f)
        shopDoor(-.371f, swing)
        box(Color(0xFF994C32), -.022f, .049f, .596f, .502f, .151f, .049f)
        oval(ink, .274f, .321f, .225f, .165f)
        oval(gold, .274f, .363f, .165f, .077f + .069f * swing)
        val edge = -.40f + .304f * open
        val pitch = .287f + .039f * open
        poly(amber, -.67f, -.52f, .67f, -.52f, 2.57f * pitch, edge, -2.57f * pitch, edge, edge = .061f)
        for (i in -2..2) {
            val c = if (i % 2 == 0) amber else cream
            val x = i * pitch
            if (c == cream) poly(c, i * .28f - .12f, -.482f, i * .28f + .12f, -.482f,
                x + .15f, edge, x - .15f, edge)
            oval(c, x, edge - .02f, pitch * .51f, .076f + open * .043f, .043f)
        }
        scope.withTransform({ rotate(-8f - 8f * swing, Offset(-.119f, -.621f)) }) {
            oval(gold, -.119f, -.621f, .55f, .258f, .062f)
            for (i in -1..1) line(Color(0xFFBC6229), i * .225f - .178f, -.738f, i * .225f - .06f, -.54f, .064f)
        }
        box(amber, -.80f, .61f, 1.6f, .161f, .059f, .054f)
    }

    private fun florist(open: Float, swing: Float) {
        // Glasshouse with a blooming roof, flanked by two terracotta flowerpots.
        poly(Color(0xFFB3EFDA), -.69f,.663f, -.69f,-.063f, 0f,-.662f,
            .69f,-.063f, .69f,.663f, edge = .061f)
        poly(emerald, -.849f,-.026f, 0f,-.774f, .849f,-.026f, .74f,.071f,
            0f,-.521f, -.74f,.071f, edge = .06f)
        shopDoor(0f, swing)
        for (i in -1..1 step 2) {
            val x = i * .538f
            poly(emerald, 0f, -.33f, x, -.691f, x * .84f, -.398f, 0f, -.224f, edge = .045f)
            val y = .22f - .13f * swing
            dot(emerald, x, y, .234f, .046f)
            dot(if (i == 1) red else gold, x - .035f, y - .066f, .124f, .042f)
            poly(amber, x - .20f,.359f, x + .20f,.359f, x + .145f,.670f, x - .145f,.670f, edge = .052f)
        }
        val size = .725f + .275f * open
        for (i in 0..4) {
            val angle = 1.257f * i - 1.571f + .42f * swing
            dot(red, size * .248f * cos(angle), -.525f + size * .248f * sin(angle), .158f * size, .049f)
        }
        dot(gold, 0f, -.524f, .153f, .052f)
        box(emerald, -.76f, .62f, 1.52f, .16f, .061f, .054f)
    }

    private fun bookstore(open: Float, swing: Float) {
        // Tall books, a ribbon bookmark and two pages hinged at the roof ridge.
        box(lake, -.701f, -.34f, 1.40f, 1.015f, .076f, .069f)
        box(cream, -.57f, -.244f, 1.14f, .84f, .024f, .049f)
        shopDoor(-.303f, swing)
        for (j in 0..2) {
            val h = if (j == 1) .47f else .343f
            box(when (j) { 0 -> red; 1 -> gold; else -> teal },
                -.016f + .169f * j, .55f - h, .16f, h, .024f, .038f)
        }
        val edge = -.792f + .135f * (1f - open)
        for (i in -1..1 step 2) {
            val s = i.toFloat()
            poly(lake, 0f, -.55f, .81f * s, edge + .092f, .81f * s, -.123f,
                0f, .094f, edge = .063f)
            poly(cream, 0f, -.557f, .695f * s, edge, .695f * s, -.226f,
                0f, -.009f, edge = .06f)
            line(Color(0xFFBB935E), .159f * s, -.307f, .52f * s, -.418f, .048f)
        }
        if (swing > .02f) poly(cream, 0f, -.557f, .619f - 1.05f * swing, edge - .12f * swing,
            .619f - 1.05f * swing, -.223f, 0f, -.01f, edge = .046f)
        poly(red, .323f,-.642f, .53f,-.719f, .53f,-.328f, .43f,-.402f, .323f,-.313f, edge = .034f)
        box(lake, -.78f, .601f, 1.56f, .155f, .041f, .061f)
    }

    private fun toyCastle(open: Float, swing: Float) {
        box(peach, -.652f, -.21f, 1.304f, .88f, .044f, .059f)
        for (i in -1..1 step 2) {
            val x = i * .584f
            box(violet, x - .19f, -.281f, .38f, .958f, .07f, .055f)
            box(cream, x - .064f, -.014f, .128f, .298f, .061f, .041f)
            poly(red, x - .281f,-.251f, x,-.806f, x + .281f,-.251f, edge = .062f)
            dot(gold, x, -.804f, .074f, .03f)
        }
        shopDoor(0f, swing)
        val y = -.407f - .138f * swing + .07f * (1f - open)
        for (i in -1..1 step 2) dot(amber, .251f * i, y - .195f, .139f, .054f)
        oval(amber, 0f, y, .338f, .303f, .061f)
        for (i in -1..1 step 2) dot(ink, .145f * i, y - .04f, .043f)
        oval(cream, 0f, y + .119f, .166f, .117f)
        oval(ink, 0f, y + .072f, .072f, .049f)
        box(violet, -.402f, -.151f, .804f, .157f, .059f, .052f)
        box(violet, -.84f, .612f, 1.68f, .163f, .041f, .056f)
    }

    fun icon(tile: EstateTile, opening: Float = 1f) {
        oval(ink.copy(.17f), 0f, .75f, .88f, .135f)
        when (tile) {
            START -> {
                box(teal, -.63f, -.45f, 1.26f, 1.06f, .16f, .067f)
                box(cream, -.52f, -.37f, 1.04f, .46f, .06f, .046f)
                line(ink, 0f, -.34f, 0f, .06f, .06f)
                box(red, -.76f, -.68f, 1.52f, .29f, .14f, .06f)
                box(ink, -.74f, .44f, 1.48f, .23f, .09f)
                dot(gold, 0f, -.68f, .236f, .056f)
                for (side in listOf(-1f, 1f)) {
                    dot(gold, side * .42f, .29f, .098f, .045f)
                    line(ink, side * .32f, .54f, side * .61f, .84f, .124f)
                }
            }
            BAKERY, FLORIST, BOOKS, TOYS -> {
                val time = opening.coerceIn(0f, 1f)
                val open = 1f - estateEase(time, 0f, .19f) + estateEase(time, .19f, .64f)
                val swing = estateEase(time, .13f, .40f) * (1f - estateEase(time, .59f, .95f))
                when (tile) {
                    BAKERY -> bakery(open, swing)
                    FLORIST -> florist(open, swing)
                    BOOKS -> bookstore(open, swing)
                    else -> toyCastle(open, swing)
                }
                if (time < 1f) for (s in -1..1 step 2) {
                    val x = s * (.43f + .38f * time)
                    val y = -.24f - .52f * time
                    val arm = .16f * sin(time * 3.14159f)
                    line(gold, x - arm, y, x + arm, y, .06f)
                    line(gold, x, y - arm, x, y + arm, .06f)
                }
            }
            MARKET -> {
                arc(ink, 0f, 0f, .51f, .85f, 180f, 180f, .086f)
                for (i in -1..1) {
                    val x = i * .466f
                    val y = if (i == 0) -.27f else -.05f
                    dot(if (i == 0) red else teal, x, y, .31f, .058f)
                    line(ink, x, y - .25f, x + .081f, y - .405f, .065f)
                    dot(cream, x - .12f, y - .12f, .06f)
                }
                poly(amber, -.79f, .061f, .79f, .061f, .61f, .72f, -.61f, .72f, edge = .07f)
                box(gold, -.86f, -.071f, 1.72f, .22f, .08f, .061f)
                line(cream, -.47f, .314f, .47f, .314f, .055f)
            }
            COUPON -> {
                box(amber, -.73f, -.59f, 1.58f, 1.11f, .125f, .072f)
                box(gold, -.84f, -.43f, 1.58f, 1.11f, .125f, .072f)
                line(ink, -.25f, .45f, .184f, -.23f, .123f)
                for (s in listOf(-1f, 1f)) dot(red, s * .357f, .115f + s * .19f, .135f, .05f)
            }
            PASS -> {
                poly(lake, -.77f, -.60f, 0f, -.88f, .77f, -.60f, .59f, .29f, 0f, .81f, -.59f, .29f, edge = .073f)
                poly(teal, 0f, -.72f, .63f, -.50f, .49f, .22f, 0f, .65f)
                line(cream, -.37f, -.09f, -.096f, .21f, .145f)
                line(cream, -.096f, .21f, .39f, -.34f, .145f)
            }
            PARADE -> {
                for (i in -1..1) {
                    val x = i * .431f
                    val y = if (i == 0) -.52f else -.22f
                    line(ink, x, y + .24f, 0f, .63f, .05f)
                    oval(when (i) { -1 -> violet; 1 -> teal; else -> red }, x, y, .316f, .399f, .061f)
                    dot(cream, x - .114f, y - .147f, .068f)
                }
                box(gold, -.41f, .41f, .82f, .32f, .11f, .08f)
            }
            FUND -> {
                coin(0f, -.459f, .43f)
                box(lake, -.74f, -.247f, 1.48f, .99f, .157f, .075f)
                box(teal, -.55f, -.07f, 1.10f, .64f, .097f, .063f)
                dot(cream, 0f, .25f, .235f, .062f)
                line(ink, 0f, .25f, .108f, .118f, .073f)
            }
        }
    }
}

/** The ledger covers the middle of the square. Keep the skyline and shopfronts
 * above and below it, with a clock tower as the landmark on every board. */
internal fun DrawScope.estateLandscape(region: EstateRegion) {
    val w = size.width
    val h = size.height
    val (sky, hills) = when (region) {
        COAST -> Color(0xFF87DEDF) to Color(0xFF62B7A1)
        GROVE -> Color(0xFFBBEBBC) to emerald
        ALPINE -> Color(0xFFC4F2FF) to Color(0xFF72A0CC)
        SKY -> Color(0xFF655999) to Color(0xFF524887)
    }
    val paper = Color(0xFFFFF0BF)
    val wine = Color(0xFF693345)
    drawRect(Brush.verticalGradient(listOf(sky, if (region == SKY) violet else paper), endY = h * .51f))
    drawCircle(if (region == SKY) paper else Color(0xFFFFDC6F), h * .112f, Offset(w * .79f, h * .15f))
    for (i in 0..7) {
        val x = (i + .4f) * w / 8
        val y = h * (.135f + .048f * ((i * 7) % 3))
        val r = maxOf(h * .19f, w / 11)
        if (region == SKY) drawCircle(StarGold, .009f * h, Offset(x, y * .42f))
        else if (i % 3 == 0) {
            drawCircle(Color.White.copy(.76f), h * .041f, Offset(x, y - h * .05f))
            drawLine(Color.White.copy(.8f), Offset(x - r * .27f, y - h * .034f),
                Offset(x + r * .35f, y - h * .034f), h * .04f, StrokeCap.Round)
        }
        estateSprite(Offset(x, y + r), r) {
            when (region) {
                GROVE -> {
                    poly(hills, -.73f, .5f, 0f, -.91f, .73f, .5f)
                    poly(teal, -.43f, -.24f, 0f, -1.05f, .43f, -.24f)
                }
                ALPINE -> {
                    poly(hills, -1.15f, .5f, 0f, -1.22f, 1.15f, .5f)
                    poly(cream, -.43f, -.58f, 0f, -1.22f, .43f, -.58f, .12f, -.73f, -.1f, -.61f, -.23f, -.78f)
                }
                SKY -> {
                    box(hills, -.56f, -1f, 1.22f, 1.64f, .06f)
                    repeat(3) { box(gold, -.39f + it * .31f, -.87f, .14f, .26f) }
                }
                COAST -> oval(hills.copy(.7f), 0f, .04f, 1.15f, .98f)
            }
        }
    }

    // Perspective paving and the front row of the market.
    val colors = listOf(red, teal, amber, lake, violet)
    drawRect(if (region == ALPINE) Color(0xFFCEE1EF) else Color(0xFFFFDBA1), Offset(0f, .74f * h), Size(w, .26f * h))
    repeat(3) { row ->
        for (i in -1..10) {
            val x = (i + (row % 2) * .5f) * w * .10f
            val p = Offset(x, (.835f + row * .069f) * h)
            drawRect(Color.White.copy(.40f), p, Size(w * .094f, h * .052f))
        }
    }
    val count = ((w / h * 4.2f).toInt().coerceIn(4, 12) / 2) * 2
    val unit = w / count
    val roof = minOf(unit, h * .30f)
    for (i in 0 until count) {
        val x = unit * (i + .5f)
        val y = (.265f + .048f * (i % 3)) * h
        val color = colors[(i + region.ordinal) % colors.size]
        val wall = if (i % 2 == 0) paper else Color(0xFFFFD6A1)
        drawRect(wine, Offset(x - unit * .5f, y), Size(unit, h * .862f - y))
        drawRect(wall, Offset(x - unit * .485f, y), Size(unit * .97f, h * .85f - y))
        estateSprite(Offset(x, y), roof) {
            box(cream, .21f, -.27f, .13f, .24f, .02f, .024f)
            poly(color, -.52f, .08f, -.38f, -.14f, .38f, -.14f, .52f, .08f, edge = .032f)
            line(cream.copy(.73f), -.34f, -.09f, .34f, -.09f, .027f)
            for (j in -1..1) {
                box(wine, .265f * j - .08f, .14f, .16f, .22f, .04f)
                box(if (region == SKY) gold else lake, .265f * j - .056f, .166f, .112f, .162f, .03f)
            }
        }
        estateSprite(Offset(x, h * .74f), roof) {
            box(wine, -.41f, -.17f, .82f, .57f, .038f)
            for (j in -1..1) {
                box(if (j == 0) teal else Color(0xFFA9E9E3), j * .255f - .105f, -.02f, .21f, .36f, .02f)
                line(cream, j * .255f - .053f, .176f, j * .255f + .04f, .079f, .029f)
            }
            box(wine, -.48f, -.29f, .96f, .305f, .045f)
            for (j in -2..2) {
                val c = if (j % 2 == 0) color else cream
                val dx = j * .18f
                box(c, dx - .091f, -.256f, .182f, .258f)
                oval(c, dx, .01f, .091f, .085f, .015f)
            }
            box(color, -.455f, .36f, .91f, .055f, .02f, .017f)
        }
    }
    val tower = minOf(h * .195f, w * .08f)
    estateSprite(Offset(w * .5f, h * .217f), tower) {
        box(wine, -.57f, -.26f, 1.14f, 2f)
        box(paper, -.505f, -.22f, 1.01f, 1.91f)
        poly(teal, -.69f, -.22f, 0f, -.90f, .69f, -.22f, edge = .054f)
        line(cream, -.48f, -.30f, -.02f, -.76f, .046f)
        dot(gold, 0f, -.914f, .099f, .034f)
        dot(wine, 0f, .236f, .37f)
        dot(cream, 0f, .236f, .309f)
        line(wine, 0f, .236f, 0f, .05f, .057f)
        line(wine, 0f, .236f, .145f, .30f, .057f)
        dot(amber, 0f, .236f, .048f)
        box(red, -.56f, .674f, 1.12f, .087f, .03f, .029f)
    }
    for (side in -1..1 step 2) {
        // Bunting strung between the town clock and the edge of the square.
        fun flagPoint(i: Int): Offset {
            val t = i / 10f
            return Offset(w * .5f + side * (w * .50f * t + tower * .46f * (1f - t)),
                h * (.126f - .108f * t + .071f * sin(t * 3.14159f)))
        }
        for (i in 0..9) {
            val a = flagPoint(i)
            val b = flagPoint(i + 1)
            drawLine(wine, a, b, h * .005f)
            estateSprite((a + b) * .5f, minOf(h * .045f, w * .018f)) {
                poly(colors[i % 5], -1f, 0f, 1f, 0f, 0f, 1.39f, edge = .095f)
            }
        }
        for (j in 0..1) {
            val r = minOf(h * .112f, w * .072f)
            estateSprite(Offset(w * (.5f + side * (.19f + .234f * j)), h * .855f), r) {
                oval(wine.copy(.22f), .08f, .77f, .82f, .16f)
                box(wine, -.14f, -.13f, .28f, .86f, .04f)
                dot(emerald, 0f, -.32f, .694f, .056f)
                dot(teal, -.17f, -.59f, .49f)
                dot(cream, -.34f, -.66f, .087f)
                box(red, -.394f, .395f, .788f, .39f, .093f, .054f)
                box(amber, -.46f, .34f, .92f, .149f, .045f, .041f)
            }
        }
    }
}
