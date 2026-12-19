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

    /** Two little boots, a coloured jacket and a brass plinth make a board piece. */
    fun pawn(player: Int, active: Boolean, stride: Float = 0f, walking: Boolean = false) {
        val suit = EstateSuits[player]
        oval(ink.copy(.28f), 0f, .83f, .80f, .15f)
        if (!walking) {
            oval(if (active) amber else ink, 0f, .72f, .70f, .225f, .075f)
            oval(if (active) gold else cream, 0f, .61f, .69f, .193f, .064f)
        }
        for (i in -1..1 step 2) {
            val foot = stride * i
            oval(ink, i * .26f + foot * .12f, .635f - .25f * foot, .175f, .115f)
        }
        box(suit, -.42f, .15f, .84f, .46f, .18f, .085f)
        poly(if (active) gold else cream, -.2f, .32f, .2f, .32f, 0f, .52f)
        for (i in -1..1 step 2) {
            oval(cream, i * .48f, .35f + .21f * stride * i, .13f, .159f, .055f)
        }
        head(player, -.114f + .035f * stride)
        if (active) {
            poly(gold, -.30f, -.68f, -.34f, -.95f, -.15f, -.84f, 0f, -1.04f,
                .15f, -.84f, .34f, -.95f, .3f, -.68f, edge = .056f)
            dot(red, 0f, -.808f, .065f)
        }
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
                val paint = when (tile) {
                    BAKERY -> amber
                    FLORIST -> red
                    TOYS -> violet
                    else -> lake
                }
                val open = opening.coerceIn(0f, 1f)
                box(Color(0xFFFFEEBF), -.68f, -.34f, 1.36f, 1.0f, .084f, .065f)
                box(ink.copy(.18f), -.65f, -.08f, 1.30f, .20f)
                box(ink, -.58f, .06f, .43f, .61f, .05f)
                box(teal, -.51f, .13f, .29f, .46f, .02f)
                box(cream, -.46f, .18f, .19f, .18f, .032f)
                dot(gold, -.287f, .448f, .041f)
                box(Color(0xFFADF3EE), -.02f, .10f, .56f, .36f, .04f, .055f)
                line(Color.White, .37f, .29f, .47f, .17f, .044f)
                line(ink, .24f, .11f, .24f, .45f, .04f)
                box(paint, -.07f, .44f, .65f, .08f, .035f, .027f)
                // Unroll the striped awning. Its top rail stays fixed to the wall.
                val edge = -.40f + .304f * open
                val pitch = .287f + .039f * open
                poly(paint, -.67f, -.52f, .67f, -.52f, 2.57f * pitch, edge, -2.57f * pitch, edge, edge = .061f)
                for (i in -2..2) {
                    val c = if (i % 2 == 0) paint else cream
                    val x = i * pitch
                    if (c == cream) poly(c, i * .28f - .12f, -.482f, i * .28f + .12f, -.482f,
                        x + .15f, edge, x - .15f, edge)
                    oval(c, x, edge - .02f, pitch * .51f, .076f + open * .043f, .043f)
                }
                line(cream.copy(.7f), -.60f, -.465f, .60f, -.465f, .042f)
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
                if (tile == FLORIST) {
                    dot(emerald, .60f, .36f, .17f, .04f)
                    dot(red, .54f, .31f, .068f)
                    box(amber, .47f, .44f, .28f, .19f, .045f, .037f)
                }
                if (open < 1f) for (s in -1..1 step 2) {
                    val x = s * (.43f + .38f * open)
                    val y = -.24f - .52f * open
                    val arm = .14f * sin(open * 3.14159f)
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
