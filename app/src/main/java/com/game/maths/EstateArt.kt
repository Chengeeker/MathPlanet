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

    fun head(player: Int, y: Float = .20f) {
        val pelt = when (player) {
            0 -> cream
            1 -> Color(0xFFD99257)
            2 -> Color(0xFFFF9455)
            else -> Color(0xFFB8B4E4)
        }
        for (s in listOf(-1f, 1f)) {
            if (player == 1) {
                dot(pelt, .47f * s, y - .44f, .26f, .075f)
                dot(peach, .47f * s, y - .44f, .14f)
            }
            if (player >= 2) {
                poly(pelt, .17f * s, y - .47f, .60f * s, y - .88f, .69f * s, y - .10f, edge = .071f)
                poly(peach, .33f * s, y - .46f, .56f * s, y - .69f, .62f * s, y - .17f)
            }
        }
        oval(pelt, 0f, y - .06f, .68f, .54f, .073f)
        if (player == 0) {
            oval(cream, -.05f, y - .54f, .66f, .29f, .065f)
            box(ink, -.52f, y - .52f, 1.08f, .19f, .065f)
            oval(lake, .04f, y - .34f, .53f, .09f, .055f)
            dot(gold, 0f, y - .56f, .139f, .045f)
            line(cream, -.05f, y - .59f, 0f, y - .53f, .05f)
        } else {
            oval(cream, 0f, y + .16f, .39f, .23f)
        }
        for (s in listOf(-1f, 1f)) {
            oval(ink, s * .26f, y - .06f, .075f, .116f)
            dot(Color.White, s * .26f - .02f, y - .104f, .03f)
            oval(Color(0xFFFF9081), .46f * s, y + .097f, .10f, .061f)
        }
        if (player == 0) {
            oval(amber, 0f, y + .148f, .215f, .119f, .047f)
            arc(ink, 0f, y + .117f, .182f, .038f, 0f, 180f, .032f)
        } else {
            oval(ink, 0f, y + .072f, .112f, .065f)
            arc(ink, 0f, y + .125f, .112f, .112f, 16f, 145f, .04f)
        }
    }

    fun pawn(player: Int, active: Boolean) {
        dot(if (active) gold else Color.White, 0f, 0f, .93f, .085f)
        dot(EstateSuits[player], 0f, 0f, .81f)
        head(player)
        if (active) poly(gold, -.33f, -.85f, .33f, -.85f, 0f, -.53f, edge = .067f)
    }

    fun icon(tile: EstateTile) {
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
                val paint = when (tile) {
                    BAKERY -> amber
                    FLORIST -> red
                    TOYS -> violet
                    else -> lake
                }
                box(cream, -.68f, -.34f, 1.36f, 1.0f, .084f, .065f)
                box(ink, -.58f, .06f, .43f, .61f, .05f)
                box(lake, -.50f, .14f, .27f, .423f, .02f)
                box(Color(0xFFB0EEF8), -.02f, .10f, .56f, .36f, .04f, .055f)
                line(ink, .24f, .11f, .24f, .45f, .04f)
                poly(paint, -.67f, -.52f, .67f, -.52f, .839f, -.096f, -.839f, -.096f, edge = .061f)
                for (i in -2..2) {
                    val c = if (i % 2 == 0) paint else cream
                    val x = i * .326f
                    if (c == cream) poly(c, x * .86f - .12f, -.482f, x * .86f + .12f, -.482f,
                        x + .15f, -.11f, x - .15f, -.11f)
                    oval(c, x, -.116f, .165f, .119f, .043f)
                }
                when (tile) {
                    BAKERY -> {
                        oval(gold, 0f, -.66f, .50f, .254f, .062f)
                        for (i in -1..1) line(amber, i * .222f - .037f, -.77f, i * .222f + .043f, -.61f, .06f)
                    }
                    FLORIST -> {
                        for (i in 0..4) dot(red, .209f * cos(1.257f * i), -.624f + .209f * sin(1.257f * i), .137f, .042f)
                        dot(gold, 0f, -.624f, .137f, .048f)
                    }
                    BOOKS -> {
                        poly(cream, -.41f, -.90f, 0f, -.77f, .41f, -.90f, .41f, -.52f, 0f, -.39f, -.41f, -.52f, edge = .061f)
                        line(ink, 0f, -.74f, 0f, -.42f, .054f)
                    }
                    else -> {
                        for (s in listOf(-1f, 1f)) dot(amber, s * .265f, -.804f, .147f, .048f)
                        oval(amber, 0f, -.647f, .30f, .245f, .052f)
                        for (s in listOf(-1f, 1f)) dot(ink, s * .128f, -.677f, .042f)
                        oval(cream, 0f, -.548f, .119f, .071f)
                    }
                }
                box(paint, -.80f, .61f, 1.6f, .161f, .059f, .054f)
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

internal fun DrawScope.estateLandscape(region: EstateRegion) {
    val w = size.width
    val h = size.height
    val (sky, ground) = when (region) {
        COAST -> Color(0xFF87DFF3) to lake
        GROVE -> Color(0xFFB9ECBE) to emerald
        ALPINE -> Color(0xFFC4F2FF) to Color(0xFF72A0CC)
        SKY -> Color(0xFF9D9EE7) to Color(0xFF524887)
    }
    drawRect(Brush.verticalGradient(listOf(sky, ground)))
    drawCircle(Color(0xFFFFE886), h * .188f, Offset(w * .83f, h * .25f))
    for (j in 0..2) {
        val dx = w * (.08f + .36f * j)
        val dy = h * (.20f - .09f * (j % 2))
        for (i in -1..1) drawCircle(Color.White.copy(.8f), h * (if (i == 0) .108f else .076f),
            Offset(dx + i * h * .082f, dy))
    }
    when (region) {
        COAST -> {
            drawRect(ground, Offset(0f, h * .55f), Size(w, h * .45f))
            for (i in 0..13) {
                val x = i * .084f * w
                val y = (.67f + .10f * (i % 3)) * h
                drawLine(Color(0xFF8DE5FF), Offset(x, y), Offset(x + .053f * w, y), h * .031f, StrokeCap.Round)
            }
            estateSprite(Offset(.85f * w, .61f * h), h * .33f) {
                line(ink, 0f, -.93f, 0f, .41f, .066f)
                poly(cream, -.04f, -.85f, -.04f, .21f, -.67f, .21f, edge = .047f)
                poly(red, .04f, -.67f, .56f, .18f, .04f, .18f, edge = .043f)
                poly(amber, -.91f, .30f, .90f, .30f, .57f, .62f, -.57f, .62f, edge = .069f)
            }
        }
        GROVE, ALPINE -> {
            for (i in 0..6) {
                estateSprite(Offset(i * w / 6, h * (.62f + i % 2 * .138f)), h * .53f) {
                    if (region == GROVE) {
                        box(ink, -.09f, .16f, .18f, .84f)
                        poly(emerald, -.60f, .51f, 0f, -.89f, .60f, .51f)
                        poly(teal, -.53f, .02f, 0f, -.95f, .53f, .02f)
                    } else {
                        poly(ground, -1.2f, 1f, 0f, -.85f, 1.2f, 1f)
                        poly(cream, -.45f, -.15f, 0f, -.85f, .45f, -.15f, .10f, -.33f, -.094f, -.128f, -.23f, -.28f)
                    }
                }
            }
        }
        SKY -> for (i in 0..12) {
            val top = h * (.41f + .12f * (i % 4))
            val left = w * i / 13
            val width = w / 13
            drawRect(ground, Offset(left, top), Size(width, h - top))
            repeat(2) { drawRect(StarGold, Offset(left + width * (.16f + .44f * it), top + .065f * h), Size(width * .23f, h * .06f)) }
        }
    }
}
