package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

internal val TribeSand = Color(0xFFFFF2CF)
internal val TribeMint = Color(0xFF95F2CF)
internal val TribeNight = Color(0xFF17223F)
internal val TribeHarbor = Color(0xFF32496C)
internal val TribePoppy = Color(0xFFFF9A89)

@Composable
internal fun TribeEmblem(modifier: Modifier) {
    Canvas(modifier) {
        val d = size.minDimension
        drawOval(Color(0xFF438CCC), center + Offset(-d * .49f, d * .16f), Size(d * .98f, d * .32f))
        drawOval(Color(0xFF85F0E6), center + Offset(-d * .49f, d * .125f), Size(d * .98f, d * .31f))
        drawOval(Color(0xFFF4C675), center + Offset(-d * .45f, d * .125f), Size(d * .9f, d * .275f))
        drawOval(Color(0xFF83C963), center + Offset(-d * .42f, d * .105f), Size(d * .84f, d * .225f))
        tribeBuilding(TribeSite(TribeBuilding.HALL, 3), center - Offset(0f, d * .062f), d)
    }
}

private val seaByArea = listOf(
    Color(0xFF287EB6) to Color(0xFF4ACCB9),
    Color(0xFF1C7795) to Color(0xFF79D9B4),
    Color(0xFF645C9F) to Color(0xFFFFAC74),
    Color(0xFF4467A5) to Color(0xFFA5E8F1),
    Color(0xFF343C78) to Color(0xFF917FC9)
)

internal fun DrawScope.tribeWater(area: Int, home: Boolean) {
    val (deep, pale) = seaByArea[area]
    val w = size.width
    val h = size.height
    val d = size.minDimension
    drawRect(Brush.verticalGradient(listOf(deep, pale)))
    repeat(54) { i ->
        val x = (i * 53 % 103) * .01f * w
        val y = (i * 37 % 101) * .01f * h
        val width = (.025f + (i % 4) * .018f) * d
        drawLine(Color.White.copy(.32f), Offset(x, y), Offset(x + width, y),
            d * .008f, StrokeCap.Round)
    }
    if (!home || d <= 0f) return
    val k = d / 1000f
    withTransform({ scale(k, k, Offset.Zero) }) { TribeShore(this).island(w / k, h / k, area) }
}

/** The full lot is selectable. Its marker stays small on a tablet, leaving
 * a continuous stretch of meadow for paths, buildings and coastal details. */
internal fun DrawScope.tribeVacancy(index: Int, selected: Boolean) {
    val d = size.minDimension
    if (d <= 0f) return
    withTransform({ translate(center.x, center.y); scale(d / 100f, d / 100f, Offset.Zero) }) {
        TribeShore(this).meadow(index)
    }
    val r = minOf(d * .2f, 12.dp.toPx())
    drawCircle(Color(0x45307144), r * 1.04f, center + Offset(0f, r * .14f))
    drawCircle(if (selected) StarGold else Color(0xE8FFF9D6), r)
    val leaf = if (selected) SpaceInk else Color(0xFF428060)
    val arm = r * .48f
    drawLine(leaf, center - Offset(arm, 0f), center + Offset(arm, 0f), r * .20f, StrokeCap.Round)
    drawLine(leaf, center - Offset(0f, arm), center + Offset(0f, arm), r * .20f, StrokeCap.Round)
}

private class TribeShore(scope: DrawScope) : GardenArt(scope) {
    private val turf = Color(0xFF509955)
    private val grass = Color(0xFF78C668)
    private val meadowLight = Color(0xFFDBF097)
    private val sand = Color(0xFFFFE0A0)

    fun island(w: Float, h: Float, area: Int) {
        fun rim(inset: Float, color: Color) {
            box(color, inset, inset, w - 2 * inset, h - 2 * inset, 225f - inset)
        }
        rim(11f, Color(0x805DE7DD))
        rim(24f, Color(0xD1C6FFF4))
        rim(32f, Color(0xFFECB575))
        rim(39f, sand)
        rim(72f, Color(0xFFC8A55D))
        rim(78f, turf)
        val top = when (area) {
            2 -> Color(0xFFD2E783)
            3 -> Color(0xFFB6E4BF)
            4 -> Color(0xFF9ADBAA)
            else -> Color(0xFFBDE882)
        }
        scope.drawRoundRect(Brush.verticalGradient(listOf(top, Color(0xFF83CE70)), 0f, h),
            Offset(78f, 75f), Size(w - 156f, h - 162f), CornerRadius(147f))
        for (side in 0..1) {
            val beach = if (side == 0) 55f else h - 55f
            val foam = if (side == 0) 27f else h - 27f
            for (i in 0..9) {
                val x = 225f + (w - 450f) * (i + .48f * side) / 10
                if (i % 3 == 0) line(cream, x - 18f, foam, x + 24f, foam, 5f)
                if (i == 2 + side * 5) starfish(x, beach)
                else {
                    val y = beach + i * 13 % 15 - 7f
                    oval(Color(0xFFDBAC6A), x, y, 7f, 3f)
                    oval(cream, x + 12f, y - 3f, 4f, 2.8f)
                }
            }
        }
        // A path between the two middle columns joins the three shores.
        val cross = .52f * w
        for (pass in 0..1) {
            val road = if (pass == 0) Color(0xFFAEBC6B) else Color(0xFFFFDC91)
            val weight = if (pass == 0) 32f else 24f
            line(road, cross, h * .14f, cross, h * .86f, weight)
            for (i in 1..2) line(road, 93f, i * h / 3, w - 93f, i * h / 3, weight)
        }
        for (i in 1..2) repeat(16) { n ->
            val x = 115f + (w - 230f) * (n + .3f) / 16
            val y = i * h / 3 + (n * 7 % 11 - 5)
            oval(cream.copy(.75f), x, y, 9f, 4f)
        }
        for (n in 1..8) oval(cream.copy(.75f), cross + n * 7 % 9 - 4, h * (.12f + n * .08f), 4f, 8f)
        pier(w - 119f, h / 6f)
        pier(w - 119f, h * .5f)
        palm(121f, 125f, -1f)
        palm(129f, h - 119f, 1f)
        palm(w - 95f, h - 150f, -1f)
    }

    private fun pier(x: Float, y: Float) {
        val timber = Color(0xFF955939)
        box(ink.copy(.22f), x, y - 34f, 108f, 84f, 8f)
        box(timber, x, y - 42f, 108f, 84f, 7f)
        for (n in 0..4) {
            val left = x + n * 21f + 3f
            box(if (n % 2 == 0) Color(0xFFE8A35F) else Color(0xFFF1BA76), left, y - 39f, 18f, 77f, 4f)
            line(cream.copy(.53f), left + 3f, y - 33f, left + 3f, y - 11f, 3f)
        }
        for (dx in listOf(12f, 96f)) for (dy in listOf(-34f, 34f)) {
            dot(timber, x + dx, y + dy, 11f)
            dot(cream, x + dx, y + dy - 2f, 6f)
        }
    }

    private fun palm(x: Float, y: Float, lean: Float) {
        val base = x + 22f * lean
        oval(ink.copy(.15f), base, y + 69f, 40f, 10f)
        line(Color(0xFF915438), base, y + 65f, x, y, 19f)
        line(Color(0xFFE8A764), base - 3f, y + 61f, x - 2f, y, 9f)
        for (side in listOf(-1f, 1f)) {
            val leaf = Color(0xFF268466)
            poly(leaf, x, y, x + side * 29f, y - 10f, x + side * 50f, y + 8f,
                x + side * 55f, y + 36f, x + side * 28f, y + 20f, x + side * 16f, y + 22f, edge = 3f)
            poly(grass, x, y, x + side * 10f, y - 29f, x + side * 37f, y - 40f,
                x + side * 68f, y - 19f, x + side * 37f, y - 16f, x + side * 24f, y - 5f, edge = 3f)
            line(meadowLight, x + side * 10f, y - 15f, x + side * 32f, y - 27f, 4f)
            dot(Color(0xFFC57937), x + side * 9f, y + 5f, 10f, 2f)
        }
    }

    private fun starfish(x: Float, y: Float) {
        repeat(5) {
            val a = it * 1.257f - 1.58f
            line(Color(0xFFEA8265), x, y, x + cos(a) * 13f, y + sin(a) * 13f, 8f)
        }
        dot(cream, x, y, 4f)
    }

    fun meadow(index: Int) {
        val variant = (index * 3 + index / 4) % 5
        val sign = if (index % 3 == 1 || index == 2) -1f else 1f
        oval(meadowLight.copy(.36f), 0f, 0f, 38f, 17f)
        oval(meadowLight.copy(.30f), -10f * sign, 10f, 22f, 12f)
        val x = sign * 31f
        val y = if (index < 4) 17f else -16f
        sprout(-x, -y * .73f, .83f)
        sprout(x * .74f, y, 1f)
        when (variant) {
            0, 3 -> {
                flower(x, y - 4f, cream)
                flower(x + sign * 5f, y + 3f, if (variant == 3) TribePoppy else gold)
            }
            1 -> {
                oval(turf.copy(.65f), x, y, 8f, 3f)
                oval(Color(0xFF839791), x, y - 2f, 6f, 4f)
                oval(Color(0xFFCBD6BF), x - 2f, y - 3.5f, 3.8f, 2f)
                oval(Color(0xFFA7B7AF), x + sign * 6f, y, 2.6f, 2f)
            }
            2 -> {
                oval(turf, x, y, 9f, 5f)
                dot(grass, x, y - 3.5f, 6f)
                dot(grass, x - sign * 5f, y - 1f, 4f)
                oval(meadowLight, x - 1f, y - 7f, 3f, 1.6f)
                dot(TribePoppy, x + 4f, y - 3.5f, 1.6f)
            }
            else -> sprout(x + 4f, -y * .78f, .75f)
        }
        oval(cream.copy(.45f), -x * .79f, y * .5f, 3.8f, 1.3f)
    }

    private fun sprout(x: Float, y: Float, k: Float) {
        for (i in -1..1) {
            val top = y - (if (i == 0) 6f else 3f) * k
            line(turf.copy(.76f), x + i * k, y, x + i * 4f * k, top, 2.4f * k)
        }
    }

    private fun flower(x: Float, y: Float, petals: Color) {
        for (i in 0..3) dot(petals, x + (i % 2 * 2 - 1) * 1.45f, y + (i / 2 * 2 - 1) * 1.45f, 2f)
        dot(Color(0xFFE99639), x, y, 1.65f)
    }
}

internal fun DrawScope.tribeBuilding(
    site: TribeSite, point: Offset, diameter: Float, animation: Float = 0f
) {
    val scale = diameter * .0098f
    if (scale <= 0f) return
    withTransform({ translate(point.x, point.y); scale(scale, scale, Offset.Zero) }) {
        TribePainter(this).building(site, animation)
    }
}

internal fun DrawScope.tribeWarrior(
    unit: TribeUnit, point: Offset, diameter: Float, swing: Float = 0f
) {
    val scale = diameter * .0098f
    if (scale <= 0f) return
    withTransform({ translate(point.x, point.y); scale(scale, scale, Offset.Zero) }) {
        TribePainter(this).soldier(unit, swing)
    }
}

internal fun DrawScope.tribeMonster(
    foe: TribeFoe, point: Offset, diameter: Float, chief: Boolean,
    hurt: Boolean = false, swing: Float = 0f
) {
    val scale = diameter * .0097f
    if (scale <= 0f) return
    withTransform({
        translate(point.x, point.y)
        scale(scale, scale, Offset.Zero)
        if (hurt) rotate(14f, Offset.Zero)
    }) { TribePainter(this).foe(foe, chief, hurt, swing) }
}

private class TribePainter(scope: DrawScope) : GardenArt(scope) {
    val timber = Color(0xFFB76C3E)
    val pine = Color(0xFFEBA65D)
    val stone = Color(0xFF919DC0)
    val light = Color(0xFFDDE6F3)
    val red = Color(0xFFEC564E)
    val darkRed = Color(0xFFA72E45)
    val navy = Color(0xFF3A5C9D)
    val blue = Color(0xFF55BAED)
    val cyan = Color(0xFF43D3D0)
    val green = Color(0xFF63C86F)
    val darkGreen = Color(0xFF257A63)
    val brass = Color(0xFFC48126)
    val steel = Color(0xFF515D80)
    val purple = Color(0xFFBA7CE8)

    private fun pennant(x: Float, y: Float, color: Color) {
        line(ink, x, y, x, y - 19f, 3.5f)
        poly(color, x, y - 19f, x + 19f, y - 15f, x + 12f, y - 11f, x + 19f,
            y - 7f, x, y - 8f, edge = 2.1f)
        dot(gold, x, y - 20f, 2.8f, 1.5f)
    }

    private fun hut(color: Color, roof: Color) {
        box(color, -29f, -5f, 58f, 39f, 5f, 3f)
        box(ink.copy(.16f), 13f, 0f, 14f, 32f, 2f)
        for (x in listOf(-19f, 19f)) {
            box(ink, x - 5f, 9f, 10f, 12f, 4f)
            box(gold, x - 3f, 11f, 6f, 8f, 2f)
        }
        box(ink, -9f, 11f, 18f, 25f, 7f)
        box(timber, -6f, 14f, 12f, 19f, 4f)
        dot(gold, 3f, 24f, 1.8f)
        poly(roof, -37f, 3f, -4f, -26f, 4f, -26f, 37f, 3f, 32f, 7f, -32f, 7f, edge = 3f)
        poly(ink.copy(.18f), 0f, -24f, 34f, 3f, 29f, 5f, 0f, 5f)
        line(cream.copy(.5f), -26f, -1f, -4f, -20f, 3f)
    }

    private fun turret(x: Float, roof: Color) {
        box(light, x - 11f, -8f, 22f, 40f, 3f, 3f)
        box(stone, x + 3f, -6f, 6f, 36f)
        box(ink, x - 4f, 1f, 7f, 13f, 3f)
        poly(roof, x - 16f, -7f, x, -30f, x + 16f, -7f, edge = 3f)
        line(cream.copy(.75f), x - 9f, -11f, x - 1f, -24f, 2.5f)
    }

    fun building(site: TribeSite, animation: Float) {
        val level = site.level
        val k = .84f + level * .05f
        oval(ink.copy(.25f), 0f, 33f, 43f, 10f)
        scope.withTransform({ scale(k, k, Offset(0f, 33f)) }) {
            when (site.type) {
                TribeBuilding.HALL -> {
                    turret(-30f, red)
                    turret(30f, red)
                    pennant(0f, -26f, gold)
                    hut(light, red)
                    poly(gold, -8f, -7f, 0f, -17f, 8f, -7f, 0f, 3f, edge = 2f)
                    dot(cream, 0f, -8f, 2.7f)
                }
                TribeBuilding.MILL -> {
                    for (x in listOf(-27f, 26f)) {
                        line(timber, x, 7f, x, -15f, 7f)
                        poly(darkGreen, x - 18f, -4f, x, -42f, x + 18f, -4f, edge = 2.5f)
                        poly(green, x - 13f, -19f, x, -44f, x + 13f, -19f, edge = 2.3f)
                    }
                    hut(pine, darkGreen)
                    for (i in 0..2) {
                        val x = -25f + i * 12f
                        line(ink, x, 31f, x + 10f, 22f, 12f)
                        line(timber, x, 31f, x + 10f, 22f, 8f)
                        dot(pine, x, 31f, 6f, 1.8f)
                    }
                    line(ink, 19f, 25f, 28f, 5f, 4f)
                    poly(light, 24f, 5f, 36f, 3f, 39f, 14f, 25f, 11f, edge = 2f)
                }
                TribeBuilding.MINE -> {
                    poly(stone, -43f, 31f, -33f, -10f, -21f, -15f, -15f, -37f, 6f, -38f,
                        19f, -20f, 32f, -11f, 44f, 31f, edge = 3f)
                    poly(light, -29f, -5f, -15f, -15f, -10f, -32f, 4f, -34f, 6f, -16f, 19f, -7f)
                    box(ink, -17f, 1f, 34f, 34f, 7f)
                    for (x in listOf(-20f, 20f)) box(pine, x - 4f, -1f, 8f, 36f, 2f, 2.2f)
                    box(timber, -28f, -7f, 56f, 10f, 2f, 2.6f)
                    for (x in listOf(-26f, 27f)) {
                        poly(cyan, x - 9f, 25f, x - 4f, 10f, x + 5f, 13f, x + 8f, 29f, x, 36f, edge = 2f)
                    }
                }
                TribeBuilding.CAMP -> {
                    pennant(-2f, -24f, cyan)
                    hut(pine, navy)
                    poly(blue, -15f, -8f, 0f, -12f, 15f, -8f, 12f, 8f,
                        0f, 17f, -12f, 8f, edge = 2.6f)
                    line(gold, 0f, -7f, 0f, 10f, 4f)
                    line(gold, -8f, -1f, 8f, -1f, 4f)
                }
                TribeBuilding.PORT -> {
                    oval(cyan, 0f, 28f, 45f, 11f, 2.4f)
                    line(ink, -3f, -41f, -3f, 28f, 5f)
                    poly(cream, -7f, -35f, -7f, 12f, -40f, 7f, edge = 2.8f)
                    poly(red, 0f, -32f, 4f, 9f, 38f, 8f, edge = 2.8f)
                    line(cream, 5f, -16f, 20f, 2f, 4f)
                    poly(timber, -43f, 11f, 43f, 11f, 25f, 32f, -28f, 32f, edge = 3f)
                    for (x in -18..18 step 18) dot(gold, x.toFloat(), 21f, 4f, 2f)
                }
                TribeBuilding.WALL -> {
                    for (i in -2..2) {
                        val x = i * 16f
                        val h = -30f + i * i
                        poly(if (i % 2 == 0) pine else timber, x - 8f, 34f, x - 8f, h + 12f,
                            x, h, x + 8f, h + 12f, x + 8f, 34f, edge = 2.2f)
                    }
                    for (y in listOf(-7f, 15f)) {
                        box(timber, -43f, y, 86f, 10f, 2f, 2.3f)
                        for (x in listOf(-31f, 0f, 31f)) dot(light, x, y + 5f, 2f, 1.4f)
                    }
                }
                TribeBuilding.TOWER -> {
                    for (s in -1..1 step 2) {
                        line(ink, s * 25f, 33f, s * 14f, -5f, 10f)
                        line(timber, s * 25f, 33f, s * 14f, -5f, 5f)
                        line(ink, s * 20f, 28f, -s * 16f, -3f, 6f)
                        line(pine, s * 20f, 28f, -s * 16f, -3f, 3f)
                    }
                    box(pine, -29f, -23f, 58f, 24f, 4f, 3f)
                    poly(green, -34f, -22f, 0f, -42f, 34f, -22f, edge = 2.7f)
                    box(ink, -16f, -16f, 32f, 10f, 4f)
                    line(gold, 1f, -11f, 35f, -11f, 3.2f)
                    poly(light, 30f, -18f, 45f, -11f, 30f, -4f, edge = 2f)
                }
                TribeBuilding.LAMP -> {
                    poly(cream, -23f, 34f, -13f, -14f, 13f, -14f, 23f, 34f, edge = 3f)
                    poly(red, -19f, 20f, -16f, 6f, 14f, -3f, 17f, 11f)
                    box(gold, -15f, -31f, 30f, 19f, 3f, 3f)
                    poly(red, -22f, -31f, 0f, -45f, 22f, -31f, edge = 2.5f)
                    box(steel, -24f, -14f, 48f, 7f, 3f, 2f)
                    for (s in -1..1 step 2) {
                        line(gold, s * 21f, -23f, s * 36f, -24f, 4f)
                        line(gold, s * 21f, -18f, s * 32f, -13f, 3f)
                    }
                    dot(cream, 0f, -22f, 6f)
                }
                TribeBuilding.FORGE -> {
                    box(steel, 10f, -35f, 15f, 51f, 2f, 2.8f)
                    box(stone, 5f, -38f, 25f, 10f, 3f, 2.6f)
                    hut(stone, darkRed)
                    box(ink, -15f, 11f, 30f, 24f, 8f)
                    poly(red, -9f, 31f, -10f, 20f, -4f, 24f, 0f, 10f - animation * 4f,
                        4f, 23f, 10f, 16f, 9f, 30f)
                    dot(gold, 0f, 27f, 5f)
                }
            }
            if (level > 1 && site.type != TribeBuilding.HALL) pennant(-24f, -18f, if (level == 3) gold else cyan)
        }
        for (i in 0 until level) {
            val x = (i - (level - 1) * .5f) * 12f
            poly(gold, x, 30f, x + 6f, 36f, x, 42f, x - 6f, 36f, edge = 1.8f)
        }
    }

    fun soldier(unit: TribeUnit, swing: Float) {
        val c = when (unit) {
            TribeUnit.SHIELD -> blue
            TribeUnit.ARCHER -> green
            TribeUnit.RAM -> red
            TribeUnit.RIDER -> purple
        }
        oval(ink.copy(.26f), 0f, 37f, 31f, 7f)
        if (unit == TribeUnit.RIDER) {
            for (s in -1..1 step 2) {
                scope.rotate(s * swing * 18f, Offset(s * 12f, 13f)) {
                    poly(cream, s * 10f, 9f, s * 44f, -16f, s * 42f, -3f, s * 31f, 6f,
                        s * 43f, 4f, s * 27f, 24f, s * 7f, 25f, edge = 2.6f)
                }
            }
        }
        for (s in -1..1 step 2) oval(timber, s * 11f, 33f - s * swing * 3f, 11f, 7f, 3f)
        box(c, -21f, 2f, 41f, 31f, 11f, 3f)
        box(steel, -19f, 20f, 37f, 7f, 2f, 2f)
        box(gold, -5f, 19f, 11f, 9f, 2f, 1.5f)
        for (s in -1..1 step 2) {
            dot(pine, s * 20f, -23f, 8f, 2.6f)
            dot(cream, s * 20f, -23f, 4f)
        }
        oval(pine, -1f, -9f, 25f, 21f, 3f)
        oval(cream, 4f, 0f, 17f, 10f)
        for (s in -1..1 step 2) {
            oval(ink, s * 10f + 3f, -7f, 3.5f, 5.3f)
            dot(Color.White, s * 10f + 4f, -8f, 1.3f)
        }
        oval(ink, 5f, -1f, 4f, 2.8f)
        arc(ink, 5f, 2f, 5f, 3f, 10f, 160f, 1.9f)
        oval(c, -1f, -24f, 25f, 13f, 3f)
        box(if (unit == TribeUnit.RAM) steel else c, -29f, -22f, 56f, 7f, 3.5f, 2f)
        when (unit) {
            TribeUnit.SHIELD -> {
                box(gold, -5f, -38f, 9f, 22f, 4f, 2.6f)
                poly(navy, 8f, 7f, 27f, 2f, 45f, 6f, 42f, 27f, 26f, 40f, 10f, 27f, edge = 3f)
                line(gold, 26f, 10f, 26f, 31f, 5f)
                line(gold, 16f, 18f, 36f, 18f, 4f)
            }
            TribeUnit.ARCHER -> {
                poly(gold, -14f, -28f, -31f, -35f, -27f, -43f, -19f, -40f, edge = 2f)
                arc(timber, 15f, 10f, 22f, 24f, -72f, 144f, 6f)
                line(ink, 22f, -12f, 22f, 33f, 1.5f)
                line(ink, 10f, 11f, 43f, 11f, 3f)
                poly(light, 38f, 5f, 48f, 11f, 38f, 17f, edge = 1.9f)
            }
            TribeUnit.RAM -> {
                for (x in -2..2) dot(gold, x * 9f, -18f, 1.5f)
                scope.rotate(10f + swing * 20f, Offset(21f, 19f)) {
                    line(timber, 23f, -7f, 23f, 32f, 7f)
                    box(stone, 10f, -17f, 30f, 21f, 4f, 3f)
                    box(light, 29f, -13f, 7f, 12f, 2f)
                }
            }
            TribeUnit.RIDER -> {
                for (s in -1..1 step 2) dot(cyan, s * 9f, -23f, 7f, 2.4f)
                poly(gold, 10f, 13f, 15f, 7f, 24f, 11f, 16f, 17f, edge = 2f)
            }
        }
        dot(pine, -19f, 16f, 7f, 2.3f)
        dot(pine, 16f, 16f, 6f, 2.3f)
    }

    fun foe(foe: TribeFoe, chief: Boolean, hurt: Boolean, swing: Float) {
        val color = when (foe) {
            TribeFoe.CLAW -> red
            TribeFoe.KITE -> blue
            TribeFoe.SHELL -> green
            TribeFoe.INK -> purple
        }
        oval(ink.copy(.25f), 0f, 33f, 34f, 7f)
        for (s in -1..1 step 2) {
            when (foe) {
                TribeFoe.CLAW -> {
                    for (i in 0..2) {
                        line(ink, s * 11f, 11f, s * (38f - 8f * i), 22f + 6f * i, 7f)
                        line(red, s * 11f, 11f, s * (38f - 8f * i), 22f + 6f * i, 3f)
                    }
                    scope.rotate(s * swing * 14f, Offset(s * 24f, 4f)) {
                        poly(red, s * 18f, 0f, s * 28f, -27f, s * 35f, -11f, s * 42f, -28f,
                            s * 46f, -7f, s * 39f, 8f, s * 21f, 12f, edge = 3f)
                        dot(cream, s * 38f, -5f, 3f)
                    }
                }
                TribeFoe.KITE -> scope.rotate(s * (swing * 19f), Offset(s * 15f, 7f)) {
                    poly(light, s * 10f, 8f, s * 43f, -31f, s * 47f, -15f, s * 37f, -1f,
                        s * 45f, -4f, s * 32f, 14f, s * 14f, 19f, edge = 3f)
                }
                TribeFoe.SHELL -> {
                    oval(darkGreen, s * 14f, 26f, 11f, 9f, 3f)
                    oval(steel, 10f, 5f, 32f, 25f, 3f)
                    for (i in 0..2) {
                        val x = i * 11f
                        poly(stone, x, 12f, x + 2f, -14f, x + 9f, -20f, x + 13f, 6f, edge = 2f)
                    }
                }
                TribeFoe.INK -> {
                    for (i in 0..2) {
                        val x = s * (8f + 13f * i)
                        val angle = sin((i + swing) * 2.2f)
                        line(ink, s * 12f, 4f, x, 27f + 7f * angle, 15f)
                        line(purple, s * 12f, 4f, x, 27f + 7f * angle, 10f)
                        dot(cream, x, 26f + 7f * angle, 3f)
                    }
                }
            }
        }
        scope.withTransform({ translate(if (foe == TribeFoe.SHELL) -17f else 0f, if (foe == TribeFoe.INK) -7f else 0f) }) {
            oval(color, 0f, 2f, 26f, 22f, 3f)
            oval(cream, -3f, 12f, 15f, 9f)
            for (s in -1..1 step 2) {
                val x = s * 10f - 4f
                if (hurt) {
                    line(ink, x - 4f, -5f, x + 4f, 3f, 2.8f)
                    line(ink, x - 4f, 3f, x + 4f, -5f, 2.8f)
                } else {
                    oval(light, x, -1f, 7f, 8f, 2f)
                    oval(ink, x - 1f, 0f, 3f, 5f)
                    dot(Color.White, x, -2f, 1.3f)
                    line(ink, x + s * 7f, -11f, x - s * 5f, -5f, 3.1f)
                }
            }
            if (foe == TribeFoe.KITE) poly(gold, -19f, 9f, -5f, 6f, 3f, 10f, -8f, 18f, edge = 2f)
            else arc(ink, -5f, 16f, 6f, 4f, 192f, 160f, 2.4f)
            if (chief) {
                poly(gold, -15f, -14f, -18f, -32f, -7f, -26f, 0f, -38f, 8f, -26f,
                    17f, -32f, 14f, -14f, edge = 2.4f)
                dot(red, 0f, -22f, 4.2f, 1.7f)
            }
        }
    }
}
