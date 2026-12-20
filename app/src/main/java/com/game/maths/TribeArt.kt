package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal val TribeSand = Color(0xFFFFEDBE)
internal val TribeMint = Color(0xFF97F4D9)
internal val TribeNight = Color(0xFF073B4C)
internal val TribeHarbor = Color(0xFF116078)
internal val TribePoppy = Color(0xFFFFA386)
internal val TribeTeak = Color(0xFF7C4429)
internal val TribePine = Color(0xFFFFDB91)
internal val TribeDeck = Color(0xFFAE6033)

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
    Color(0xFF1475A8) to Color(0xFF1CC9C3),
    Color(0xFF056E8A) to Color(0xFF54D7B6),
    Color(0xFF645C9F) to Color(0xFFFFAC74),
    Color(0xFF4467A5) to Color(0xFFA5E8F1),
    Color(0xFF343C78) to Color(0xFF917FC9)
)

internal fun DrawScope.tribeWater(area: Int, home: Boolean) {
    val (deep, pale) = seaByArea[area]
    val w = size.width
    val h = size.height
    val d = size.minDimension
    if (d <= 0f) return
    drawRect(Brush.linearGradient(listOf(deep, pale), Offset.Zero, Offset(w * .43f, h)))
    repeat(if (home) 12 else 8) { i ->
        val x = (i * 47 % 103) * .01f * w
        val y = (i * 83 % 101) * .01f * h
        val rx = (.082f + i % 4 * .037f) * d
        drawOval(TribeMint.copy(.12f), Offset(x - rx, y - rx * .33f), Size(rx * 2f, rx * .66f))
    }
    for ((x, y) in listOf(.066f to .068f, .036f to .78f, .31f to .976f, .96f to .938f,
        .94f to .053f, .984f to .56f)) {
        val p = Offset(w * x, h * y)
        val r = d * .038f
        drawOval(TribeNight.copy(.23f), p - Offset(r * 1.36f, r * .57f), Size(r * 3f, r * 1.35f))
        for (i in -1..1) {
            val at = p + Offset(r * i * .79f, r * i * .16f)
            val radius = r * if (i == 0) .71f else .49f
            drawCircle(TribeNight.copy(.34f), radius, at)
            drawOval(Color(0x6679BDAD), at - Offset(radius * .89f, radius * .89f), Size(1.48f * radius, 1.08f * radius))
        }
        drawArc(TribeMint.copy(.62f), 29f, 122f, false,
            p - Offset(r * 1.77f, r), Size(3.54f * r, 2.17f * r), style = Stroke(.11f * r))
    }
    repeat(37) { i ->
        val x = (i * 53 % 103) * .01f * w
        val y = (i * 37 % 101) * .01f * h
        val width = (.025f + (i % 4) * .018f) * d
        drawArc(Color.White.copy(.48f), 35f, 110f, false, Offset(x, y), Size(width, d * .020f),
            style = Stroke(d * .005f, cap = StrokeCap.Round))
        if (i % 3 == 0) drawCircle(Color.White.copy(.58f), d * .0038f, Offset(x + width, y))
    }
    if (!home) return
    val k = d / 1000f
    withTransform({ scale(k, k, Offset.Zero) }) { TribeShore(this).island(w / k, h / k, area) }
}

/** Foam retreats after a tap. Kept separate from the terrain and reefs so
 * the static island isn't rebuilt while a wooden pier catches the surf. */
internal fun DrawScope.tribeSurf(phase: Float) {
    if (phase >= 1f || size.minDimension <= 0f) return
    val d = size.minDimension
    val strength = sin(PI * phase).toFloat().coerceIn(0f, 1f)
    for (i in 0..13) {
        val p = Offset(size.width * ((i * 17 + 12) % 100) * .01f,
            (if (i % 2 == 0) .012f * d else size.height - .072f * d) + phase * d * .041f)
        val width = d * (.04f + (i % 3) * .028f)
        drawArc(Color.White.copy(strength * .73f), 26f, 137f, false, p,
            Size(width, .023f * d), style = Stroke(d * .0055f, cap = StrokeCap.Round))
        drawCircle(TribeMint.copy(strength), d * .004f, p + Offset(width, .01f * d))
    }
}

/** Keep the full plot selectable. Survey pegs mark the sand underneath a
 * small build sign. The same base turns into a paved ledge once built. */
internal fun DrawScope.tribeVacancy(index: Int, selected: Boolean) {
    val d = size.minDimension
    if (d <= 0f) return
    withTransform({ translate(center.x, center.y); scale(d / 100f, d / 100f, Offset.Zero) }) {
        TribeShore(this).meadow(index)
    }
    val r = minOf(d * .2f, 12.dp.toPx())
    drawCircle(TribeTeak.copy(.5f), r * 1.06f, center + Offset(0f, r * .13f))
    drawCircle(if (selected) StarGold else Color(0xFFFCFAD9), r)
    val leaf = if (selected) TribeTeak else Color(0xFF247259)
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
        // The coves and headlands leave room for the twelve original hit
        // areas. Insets are physical distances, even on long, narrow screens.
        fun shore(inset: Float, down: Float = 0f): Path {
            fun x(n: Float) = inset + n * (w - 2f * inset)
            fun y(n: Float) = inset + n * (h - 2f * inset) + down
            return Path().apply {
                moveTo(x(.025f), y(.475f))
                cubicTo(x(.018f), y(.37f), x(.096f), y(.31f), x(.060f), y(.21f))
                cubicTo(x(.056f), y(.115f), x(.158f), y(.024f), x(.249f), y(.046f))
                cubicTo(x(.323f), y(.081f), x(.41f), y(-.011f), x(.507f), y(.031f))
                cubicTo(x(.628f), y(.067f), x(.643f), y(.016f), x(.718f), y(.041f))
                cubicTo(x(.832f), y(.002f), x(.944f), y(.074f), x(.949f), y(.159f))
                cubicTo(x(.976f), y(.29f), x(.900f), y(.286f), x(.949f), y(.390f))
                cubicTo(x(1.015f), y(.54f), x(.903f), y(.555f), x(.972f), y(.73f))
                cubicTo(x(1f), y(.847f), x(.89f), y(.969f), x(.798f), y(.931f))
                cubicTo(x(.706f), y(.92f), x(.674f), y(1f), x(.575f), y(.963f))
                cubicTo(x(.461f), y(.92f), x(.376f), y(.991f), x(.276f), y(.945f))
                cubicTo(x(.116f), y(.98f), x(.049f), y(.913f), x(.063f), y(.76f))
                cubicTo(x(.107f), y(.654f), x(.012f), y(.575f), x(.025f), y(.475f))
                close()
            }
        }
        scope.drawPath(shore(-22f), Color(0x6942EBE0))
        scope.drawPath(shore(-2f), Color(0xAD90F1DE))
        scope.drawPath(shore(14f), Color(0xFFE1FFF2))
        scope.drawPath(shore(22f, 8f), Color(0xFFF09A57))
        scope.drawPath(shore(24f), Color(0xFFF7C276))
        scope.drawPath(shore(34f), sand)
        scope.drawPath(shore(64f, 9f), Color(0xFFC99551))
        scope.drawPath(shore(66f, 6f), turf)
        val top = when (area) {
            2 -> Color(0xFFD2E783)
            3 -> Color(0xFFB6E4BF)
            4 -> Color(0xFF9ADBAA)
            else -> Color(0xFFBAE67B)
        }
        scope.drawPath(shore(70f), Brush.verticalGradient(listOf(top, Color(0xFF74C36B)), 0f, h))
        repeat(32) { i ->
            val x = (.18f + (i * 43 % 65) * .01f) * w
            val y = (.15f + (i * 11 % 70) * .01f) * h
            oval(meadowLight.copy(.24f), x, y, 39f + i % 3 * 12f, 11f + i % 5 * 2f)
            sprout(x, y, 2.8f)
        }
        // Winding footpaths separate the three coasts without turning the
        // island into a rectangular grid. The bend ends at a timber jetty.
        val road = Path().apply {
            moveTo(.146f * w, .32f * h)
            cubicTo(.248f * w, .385f * h, .44f * w, .28f * h, .58f * w, .333f * h)
            cubicTo(.68f * w, .377f * h, .856f * w, .285f * h, .902f * w, .475f * h)
            moveTo(.12f * w, .69f * h)
            cubicTo(.252f * w, .61f * h, .57f * w, .732f * h, .833f * w, .635f * h)
            moveTo(.493f * w, .21f * h)
            cubicTo(.561f * w, .32f * h, .452f * w, .606f * h, .535f * w, .78f * h)
        }
        scope.drawPath(road, Color(0x7094AA54), style = Stroke(32f, cap = StrokeCap.Round))
        scope.drawPath(road, Color(0xFFFFD784), style = Stroke(24f, cap = StrokeCap.Round))
        for (i in 1..2) repeat(12) { n ->
            val x = w * (.17f + n * .056f)
            val y = (i / 3f + sin(n + i * .24f) * .012f) * h
            oval(cream.copy(.64f), x, y, 8f, 4f)
        }
        pier(w - 125f, h * .50f)
        pier(w - 142f, h * .202f)
        palm(w * .094f, h * .149f, -1f)
        palm(w * .765f, h * .092f, -1f)
        palm(w * .103f, h * .788f, 1f)
        palm(w * .917f, h * .78f, -1f)
        palm(w * .295f, h * .54f, -1f)
        starfish(w * .355f, h * .084f)
        starfish(w * .627f, h * .925f)
        for ((x, y) in listOf(.092f to .552f, .334f to .893f, .570f to .094f, .86f to .321f)) {
            oval(Color(0xFF947F5F), x * w, y * h, 23f, 12f)
            oval(Color(0xFFC2BB9E), x * w - 4f, y * h - 5f, 17f, 11f)
            oval(cream, x * w - 8f, y * h - 10f, 9f, 4f)
            oval(Color(0xFFC2BB9E), x * w + 26f, y * h + 7f, 11f, 6f)
        }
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
        for (dy in listOf(-34f, 34f)) {
            val rope = Path().apply {
                moveTo(x + 12f, y + dy)
                quadraticTo(x + 54f, y + dy + 22f, x + 96f, y + dy)
            }
            scope.drawPath(rope, timber, style = Stroke(9f))
            scope.drawPath(rope, cream, style = Stroke(4f))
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
        for (n in 1..3) line(TribeTeak, x + lean * 5f * n - 6f, y + 14f * n + 4f,
            x + lean * 5f * n + 6f, y + 14f * n, 3f)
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
        // Survey stakes and a sandy, bevelled foundation in shallow perspective.
        oval(turf.copy(.27f), 0f, 4f, 42f, 20f)
        poly(Color(0xFFBC894E), -29f, -16f, 28f, -16f, 39f, 12f, 30f, 20f,
            -29f, 20f, -38f, 12f)
        poly(sand, -27f, -17f, 26f, -17f, 37f, 9f, 28f, 17f, -28f, 17f, -36f, 9f)
        poly(Color(0xFFF2C875), -24f, -13f, 24f, -13f, 31f, 10f, 23f, 14f,
            -23f, 14f, -31f, 10f)
        for (side in -1..1 step 2) {
            val post = 25f * side
            line(TribeDeck, post, -8f, post, -20f, 4.5f)
            oval(cream, post, -20f, 2f, 1.4f)
            line(TribeTeak, post, -15f, side * 33f, 9f, 1.3f)
            line(cream, post - .6f, -15f, side * 33f - .6f, 8f, .9f)
            dot(TribeTeak, side * 33f, 9f, 2.3f)
            dot(cream, side * 33f, 8f, 1.6f)
        }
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

/** The foundation and dust move independently of the wall, roof and tools.
 * Existing lots draw immediately. A new structure is never hidden during the cue. */
internal fun DrawScope.tribeSiteBase(p: Offset, d: Float) {
    if (d <= 0f) return
    val y = p.y + .306f * d
    val x = p.x
    fun layer(offset: Float, rx: Float, ry: Float, fill: Color) {
        drawOval(fill, Offset(x - rx * d, y + (offset - ry) * d), Size(2f * rx * d, 2f * ry * d))
    }
    layer(.027f, .493f, .16f, Color(0x8826594E))
    layer(.003f, .48f, .149f, Color(0xFFB28149))
    layer(-.027f, .469f, .15f, TribePine)
    layer(-.032f, .403f, .13f, Color(0xFFF2B770))
}

internal fun DrawScope.tribeConstruction(p: Offset, d: Float, progress: Float) {
    val y = p.y + .306f * d
    val x = p.x
    if (progress < 1f) {
        val fraction = progress * 3f % 1f
        val hit = tribePulse(fraction, 0f, .44f, 1f)
        val dust = tribeEase(fraction, .44f, 1f)
        val blow = tribePulse(fraction, .44f, .58f, 1f)
        for (i in 0..7) {
            val delta = Offset((i % 2 * 2 - 1) * (.275f + dust * .18f), -(i / 2f + 1f) * blow * .072f)
            drawCircle(TribeSand.copy(.85f * blow), (.03f + i % 3 * .018f) * d, Offset(x, y) + delta * d)
        }
        val handle = Offset(x + .25f * d, y - .33f * d)
        rotate(16f - hit * 92f, handle) {
            val head = handle - Offset(0f, d * .238f)
            drawLine(TribeTeak, handle, head, .048f * d, StrokeCap.Round)
            drawLine(TribeNight, head - Offset(.098f * d, 0f), head + Offset(.098f * d, 0f),
                .115f * d, StrokeCap.Round)
            drawLine(Color(0xFFAAC6D1), head - Offset(.09f * d, .013f * d), head + Offset(.09f * d, .013f * d),
                .065f * d, StrokeCap.Round)
        }
    }
}

internal fun DrawScope.tribeWake(p: Offset, d: Float, spray: Float) {
    if (d <= 0f) return
    drawOval(TribeNight.copy(.37f), p - Offset(d * .48f, d * .091f), Size(.96f * d, .21f * d))
    drawArc(TribeMint, 25f, 130f, false, p - Offset(d * .51f, d * .113f),
        Size(d * 1.02f, d * .254f), style = Stroke(d * .033f, cap = StrokeCap.Round))
    for (side in -1..1 step 2) repeat(3) { i ->
        val r = d * (.014f + (i % 2) * .01f)
        val at = p + Offset(side * d * (.30f + .05f * i), d * (.058f - .036f * i - spray * (.10f + .03f * i)))
        drawCircle(Color.White.copy(.89f), r, at)
    }
}

/** A separate hull and oar keep the soldiers seated while they aim. */
internal fun DrawScope.tribeSkiff(p: Offset, d: Float, stroke: Float, wake: Boolean = true) {
    if (d <= 0f) return
    val seat = p + Offset(0f, .289f * d)
    if (wake) tribeWake(seat + Offset(0f, .075f * d), d, stroke)
    val hull = Path().apply {
        moveTo(seat.x - d * .45f, seat.y - d * .065f)
        quadraticTo(seat.x, seat.y + d * .002f, seat.x + d * .47f, seat.y - d * .065f)
        lineTo(seat.x + d * .285f, seat.y + d * .112f)
        lineTo(seat.x - d * .31f, seat.y + d * .112f)
        close()
    }
    drawPath(hull, TribeDeck)
    drawPath(hull, TribeNight, style = Stroke(.025f * d))
    drawLine(TribePine, seat - Offset(d * .38f, .026f * d), seat + Offset(d * .38f, -.026f * d), .035f * d)
    for (i in 0..2) {
        drawCircle(TribePine, .013f * d, seat + Offset((.09f + i * .092f) * d, .045f * d))
    }
    val swivel = p + tribeOarPin * d
    val grip = p + tribeOarGrip(stroke) * d
    val blade = swivel + (swivel - grip) * .97f
    drawLine(TribeNight, grip, blade, d * .058f, StrokeCap.Round)
    drawLine(TribePine, grip, blade, d * .032f, StrokeCap.Round)
    drawLine(TribeSand, blade, (blade + swivel) * .5f, d * .065f, StrokeCap.Round)
    drawCircle(TribeNight, .032f * d, swivel)
    drawCircle(TribePine, .017f * d, swivel)
}

internal fun DrawScope.tribeBuilding(
    site: TribeSite, point: Offset, diameter: Float, animation: Float = 0f,
    pose: TribePose? = null
) {
    val scale = diameter * .0098f
    if (scale <= 0f) return
    withTransform({ translate(point.x, point.y); scale(scale, scale, Offset.Zero) }) {
        TribePainter(this, animation).building(site, animation, pose)
    }
}

internal fun DrawScope.tribeWarrior(
    unit: TribeUnit, point: Offset, diameter: Float, swing: Float = 0f,
    pose: TribePose = TribePose(thrust = .47f * swing, load = if (unit == TribeUnit.ARCHER) swing else 0f)
) {
    val scale = diameter * TRIBE_WARRIOR_SCALE
    if (scale <= 0f) return
    withTransform({ translate(point.x, point.y); scale(scale, scale, Offset.Zero) }) {
        TribePainter(this).soldier(unit, pose)
    }
}

internal fun DrawScope.tribeMonster(
    foe: TribeFoe, point: Offset, diameter: Float, chief: Boolean,
    swing: Float = 0f, pose: TribePose = TribePose(thrust = swing), hurt: Boolean = false
) {
    val scale = diameter * TRIBE_FOE_SCALE
    if (scale <= 0f) return
    withTransform({
        translate(point.x, point.y)
        scale(scale, scale, Offset.Zero)
    }) { TribePainter(this).foe(foe, chief, hurt, pose) }
}

/** The hand-held and free arrow share the tip, shaft and fletching. */
internal fun DrawScope.tribeArrow(tip: Offset, length: Float) {
    val tail = tip - Offset(length, 0f)
    val neck = tip - Offset(length * .25f, 0f)
    drawLine(TribeNight, tail, tip, length * .124f, StrokeCap.Round)
    drawLine(TribePine, tail, tip, length * .071f, StrokeCap.Round)
    for (s in -1..1 step 2) {
        drawLine(TribeMint, tail, tail + Offset(.14f * length, .094f * length * s),
            length * .063f, StrokeCap.Round)
        val end = neck + Offset(0f, s * length * .13f)
        drawLine(TribeNight, tip, end, length * .15f, StrokeCap.Round)
        drawLine(Color.White, tip, end, length * .089f, StrokeCap.Round)
    }
}

private class TribePainter(scope: DrawScope, private val motion: Float = 0f) : GardenArt(scope) {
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
        val flutter = motion * 6f
        poly(color, x, y - 19f, x + 19f, y - 15f - flutter, x + 12f, y - 11f + flutter * .27f,
            x + 19f, y - 7f - flutter, x, y - 8f, edge = 2.1f)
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
        val lift = motion * 5f
        poly(roof, -37f, 3f - lift, -4f, -26f - lift, 4f, -26f - lift,
            37f, 3f - lift, 32f, 7f - lift, -32f, 7f - lift, edge = 3f)
        poly(ink.copy(.18f), 0f, -24f - lift, 34f, 3f - lift, 29f, 5f - lift, 0f, 5f - lift)
        line(cream.copy(.5f), -26f, -1f - lift, -4f, -20f - lift, 3f)
    }

    private fun turret(x: Float, roof: Color) {
        box(light, x - 11f, -8f, 22f, 40f, 3f, 3f)
        box(stone, x + 3f, -6f, 6f, 36f)
        box(ink, x - 4f, 1f, 7f, 13f, 3f)
        poly(roof, x - 16f, -7f, x, -30f, x + 16f, -7f, edge = 3f)
        line(cream.copy(.75f), x - 9f, -11f, x - 1f, -24f, 2.5f)
    }

    fun building(site: TribeSite, animation: Float, pose: TribePose?) {
        val level = site.level
        val k = .84f + level * .05f
        oval(ink.copy(.25f), 0f, 33f, 43f, 10f)
        scope.withTransform({
            scale(k, k, Offset(0f, 33f))
            if (pose != null) rotate(-pose.flinch * 7f, Offset(0f, 33f))
        }) {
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
                    scope.rotate(-motion * 50f, Offset(19f, 25f)) {
                        line(ink, 19f, 25f, 28f, 5f, 4f)
                        poly(light, 24f, 5f, 36f, 3f, 39f, 14f, 25f, 11f, edge = 2f)
                    }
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
                    poly(red, 0f, -32f, 4f, 9f, 38f, 8f - motion * 4f, 24f + motion * 7f, -10f, edge = 2.8f)
                    line(cream, 5f, -16f, 20f + motion * 5f, 2f, 4f)
                    poly(timber, -43f, 11f, 43f, 11f, 25f, 32f, -28f, 32f, edge = 3f)
                    for (x in -18..18 step 18) dot(gold, x.toFloat(), 21f, 4f, 2f)
                }
                TribeBuilding.WALL -> {
                    for (i in -2..2) {
                        val x = i * 16f
                        val h = -30f + i * i + motion * (if (i % 2 == 0) 10f else -6f)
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
                    // Aim the mounted bow and draw its string back before release.
                    scope.rotate(pose?.towerAngle ?: (-motion * 23f), Offset(2f, -11f)) {
                        val nock = if (pose == null) motion * 9f else pose.load * 12f - pose.spring * 6f
                        line(ink, 21f, -24f, 5f - nock, -11f, 1.7f)
                        line(ink, 21f, 2f, 5f - nock, -11f, 1.7f)
                        arc(timber, 14f, -11f, 13f, 15f, -60f, 120f, 4f)
                        if (pose?.fired != true) scope.tribeArrow(Offset(45f - nock, -11f), 40f)
                    }
                }
                TribeBuilding.LAMP -> {
                    poly(cream, -23f, 34f, -13f, -14f, 13f, -14f, 23f, 34f, edge = 3f)
                    poly(red, -19f, 20f, -16f, 6f, 14f, -3f, 17f, 11f)
                    box(gold, -15f, -31f, 30f, 19f, 3f, 3f)
                    poly(red, -22f, -31f, 0f, -45f, 22f, -31f, edge = 2.5f)
                    box(steel, -24f, -14f, 48f, 7f, 3f, 2f)
                    for (s in -1..1 step 2) {
                        line(gold, s * 21f, -23f, s * (36f + motion * 8f), -24f - motion * 10f, 4f)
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

    private fun limb(a: Offset, b: Offset, c: Offset, color: Color, width: Float) {
        line(ink, a.x, a.y, b.x, b.y, width + 4f)
        line(ink, b.x, b.y, c.x, c.y, width + 4f)
        line(color, a.x, a.y, b.x, b.y, width)
        line(color, b.x, b.y, c.x, c.y, width)
    }

    private fun arm(root: Offset, hand: Offset, c: Color) {
        limb(root, (root + hand) * .5f + Offset(-2f, 5f), hand, c, 7.5f)
        dot(pine, hand.x, hand.y, 6.1f, 2.2f)
    }

    fun soldier(unit: TribeUnit, pose: TribePose) {
        val c = when (unit) {
            TribeUnit.SHIELD -> blue
            TribeUnit.ARCHER -> green
            TribeUnit.RAM -> red
            TribeUnit.RIDER -> purple
        }
        val x = pose.lean
        val y = pose.bend
        val effort = maxOf(pose.load, pose.thrust)
        if (!pose.afloat) oval(ink.copy(.26f), 0f, 37f, 31f, 7f)
        for (s in -1..1 step 2) {
            if (unit == TribeUnit.RIDER) {
                val angle = 43f * pose.thrust - 26f * pose.load - 18f * pose.cheer - 17f * pose.spring
                scope.withTransform({
                    translate(x, y)
                    rotate(s * angle, Offset(s * 12f, 13f))
                }) {
                    poly(cream, s * 10f, 9f, s * 44f, -16f, s * 42f, -3f, s * 31f, 6f,
                        s * 43f, 4f, s * 27f, 24f, s * 7f, 25f, edge = 2.6f)
                    line(stone, s * 15f, 13f, s * 34f, -4f, 2.4f)
                }
            }
            val foot = Offset(s * 12f, 33f)
            val knee = Offset(s * (15f + 3f * pose.load), 24f - 3f * pose.thrust)
            limb(Offset(x, 18f + y), knee, foot, steel, 8f)
            oval(timber, foot.x, foot.y, 10f, 7f, 3f)
        }
        box(c, x - 21f, y + 2f, 41f, 30f - y, 11f, 3f)
        box(steel, x * .6f - 19f, 20f + y * .45f, 37f, 7f, 2f, 2f)
        box(gold, x * .6f - 5f, 19f + y * .45f, 11f, 9f, 2f, 1.5f)
        val grip = if (unit == TribeUnit.ARCHER) pose.bowGrip else pose.wrist
        arm(Offset(13f + x, 13f + y), grip, c)
        scope.withTransform({
            translate(x, y)
            rotate(pose.thrust * 8f - pose.load * 10f - pose.cheer * 8f - pose.flinch * 12f, Offset(0f, 7f))
        }) { soldierHead(unit, c, effort, pose) }

        val backHand = when {
            unit == TribeUnit.ARCHER -> if (pose.fired) Offset(-16f - pose.spring * 8f, 13f - 4f * pose.spring)
                else pose.nock
            pose.afloat -> (tribeOarGrip(pose.row) - Offset(0f, TRIBE_SOLDIER_Y)) *
                (1f / (TRIBE_SOLDIER_SIZE * TRIBE_WARRIOR_SCALE))
            else -> Offset(x - 20f, 16f - 8f * pose.thrust)
        }
        arm(Offset(x - 15f, y + 13f), backHand, c)
        when (unit) {
            TribeUnit.SHIELD -> scope.withTransform({
                translate(grip.x, grip.y)
                rotate(-pose.load * 19f + pose.spring * 11f, Offset.Zero)
            }) {
                poly(navy, -15f, -10f, 2f, -16f, 19f, -10f, 17f, 9f,
                    2f, 22f, -12f, 9f, edge = 3f)
                line(gold, 2f, -8f, 2f, 12f, 5f)
                line(gold, -7f, 0f, 12f, 0f, 4f)
                if (effort > 0f) arc(cream.copy(effort), 5f, 0f, 15f, 18f, -57f, 98f, 3f)
            }
            TribeUnit.ARCHER -> {
                val string = pose.nock
                val tip = 11f + 3f * pose.load
                val half = 23f - 2.5f * pose.load
                for (s in -1..1 step 2) {
                    val end = grip + Offset(-tip, s * half)
                    line(ink, end.x, end.y, string.x, string.y, 2f)
                    line(timber, end.x, end.y, grip.x, grip.y + s * 10f, 4.8f)
                    dot(gold, end.x, end.y, 2.2f, 1.2f)
                }
                line(timber, grip.x, grip.y - 10f, grip.x, grip.y + 10f, 4.8f)
                if (!pose.fired) scope.tribeArrow(pose.unitTip(unit), 39f)
            }
            TribeUnit.RAM -> scope.withTransform({
                translate(grip.x, grip.y)
                rotate(pose.hammerAngle, Offset.Zero)
            }) {
                line(ink, 0f, -25f, 0f, 7f, 8f)
                line(timber, 0f, -25f, 0f, 7f, 5f)
                box(stone, -14f, -35f, 28f, 20f, 4f, 3f)
                box(light, 4f, -31f, 6f, 12f, 2f)
                dot(pine, 0f, 0f, 5.6f, 2f)
            }
            TribeUnit.RIDER -> poly(gold, grip.x - 6f, grip.y, grip.x, grip.y - 6f,
                grip.x + 8f, grip.y, grip.x, grip.y + 7f, edge = 2f)
        }
    }

    private fun soldierHead(unit: TribeUnit, c: Color, effort: Float, pose: TribePose) {
        for (s in -1..1 step 2) {
            dot(pine, s * 20f, -23f, 8f, 2.6f)
            dot(cream, s * 20f, -23f, 4f)
        }
        oval(pine, -1f, -9f, 25f, 21f, 3f)
        oval(cream, 4f, 0f, 17f, 10f)
        for (s in -1..1 step 2) {
            val x = s * 10f + 3f
            if (pose.cheer > .48f || pose.flinch > .5f || pose.thrust > .86f && unit == TribeUnit.RAM) {
                arc(ink, x, -7f, 3.4f, 2.6f, 191f, 156f, 2.1f)
            } else {
                oval(ink, x, -7f, 3.5f, 5.3f)
                dot(Color.White, x + 1f, -8f, 1.3f)
                if (effort > .1f) line(ink, x - s * 3f, -12f, x + s * 4f, -12f - 4f * effort, 2.3f)
            }
        }
        oval(ink, 5f, -1f, 4f, 2.8f)
        if (pose.thrust > .53f || pose.cheer > .5f) oval(ink, 5f, 5f, 4f, 3f)
        else arc(ink, 5f, 2f, 5f, 3f, 10f, 160f, 1.9f)
        oval(c, -1f, -24f, 25f, 13f, 3f)
        box(if (unit == TribeUnit.RAM) steel else c, -29f, -22f, 56f, 7f, 3.5f, 2f)
        when (unit) {
            TribeUnit.SHIELD -> box(gold, -5f, -38f, 9f, 22f, 4f, 2.6f)
            TribeUnit.ARCHER -> scope.rotate(-19f * pose.spring, Offset(-14f, -28f)) {
                poly(gold, -14f, -28f, -31f, -35f, -27f, -43f, -19f, -40f, edge = 2f)
            }
            TribeUnit.RAM -> for (x in -2..2) dot(gold, x * 9f, -18f, 1.5f)
            TribeUnit.RIDER -> for (s in -1..1 step 2) dot(cyan, s * 9f, -23f, 7f, 2.4f)
        }
    }

    fun foe(foe: TribeFoe, chief: Boolean, hurt: Boolean, pose: TribePose) {
        val color = when (foe) {
            TribeFoe.CLAW -> red
            TribeFoe.KITE -> blue
            TribeFoe.SHELL -> green
            TribeFoe.INK -> purple
        }
        val shift = pose.foeHead.x
        val dive = pose.dive
        oval(ink.copy(.25f), 0f, 33f, 34f, 7f)
        if (foe == TribeFoe.SHELL) {
            for (s in -1..1 step 2) oval(darkGreen, s * (14f + 4f * pose.load), 26f, 11f, 9f, 3f)
            scope.rotate(13f * pose.flinch - 7f * pose.thrust, Offset(8f, 27f)) {
                oval(steel, 10f, 5f, 32f, 25f, 3f)
                for (i in 0..2) {
                    val x = i * 11f
                    poly(stone, x, 12f, x + 2f, -14f, x + 9f, -20f, x + 13f, 6f, edge = 2f)
                }
            }
        }
        for (s in -1..1 step 2) {
            when (foe) {
                TribeFoe.CLAW -> {
                    for (i in 0..2) {
                        val foot = Offset(s * (38f - 8f * i), 22f + 6f * i - pose.row * (if (i % 2 == 0) 8f else -3f))
                        val knee = foot * .81f + Offset(shift * .55f, -8f - pose.flinch * 5f)
                        limb(Offset(shift + s * 11f, 11f), knee, foot, red, 3.6f)
                    }
                    val claw = if (s < 0) pose.claw else Offset(34f + shift * .5f, -6f - 9f * pose.row)
                    limb(Offset(s * 11f + shift, 8f), Offset(s * 24f + shift, 12f), claw, red, 8f)
                    scope.withTransform({
                        translate(claw.x, claw.y)
                        rotate(s * (pose.load * 17f + pose.flinch * 37f - pose.thrust * 21f), Offset.Zero)
                    }) {
                        val jaw = 6f + 4f * pose.load - 5f * pose.thrust + 3f * pose.row
                        poly(red, -13f, 2f, -jaw, -21f, 0f, -6f, jaw, -21f,
                            13f, 2f, 5f, 12f, -7f, 12f, edge = 3f)
                        dot(cream, s * 5f, 2f, 3f)
                    }
                }
                TribeFoe.KITE -> scope.rotate(s * (pose.thrust * 26f + pose.row * 27f -
                    pose.load * 17f + pose.flinch * 28f), Offset(s * 15f, 7f)) {
                    poly(light, s * 10f, 8f, s * 43f, -31f, s * 47f, -15f, s * 37f, -1f,
                        s * 45f, -4f, s * 32f, 14f, s * 14f, 19f, edge = 3f)
                    line(blue, s * 18f, 7f, s * 36f, -12f, 3f)
                }
                TribeFoe.SHELL -> Unit
                TribeFoe.INK -> {
                    for (i in 0..2) {
                        val wave = sin((i + pose.row + pose.flinch) * 2.2f)
                        val tip = if (i == 2 && s < 0) pose.foeTip(foe)
                        else Offset(s * (8f + 13f * i), 27f + 7f * wave - 7f * pose.flinch)
                        val bend = Offset(tip.x * .65f + s * 5f, tip.y - 9f + 4f * wave)
                        limb(Offset(shift + s * 10f, 4f), bend, tip, purple, 9f)
                        dot(cream, tip.x, tip.y, 3f)
                    }
                }
            }
        }
        scope.withTransform({
            val shell = if (foe == TribeFoe.SHELL) -17f - 7f * pose.thrust else 0f
            translate(shift + shell, pose.foeHead.y - if (foe == TribeFoe.INK) 7f else 0f)
            rotate(15f * pose.flinch - 7f * pose.load + dive * 16f, Offset.Zero)
        }) {
            oval(color, 0f, 2f, 26f, 22f, 3f)
            oval(cream, -3f, 12f, 15f, 9f)
            for (s in -1..1 step 2) {
                val x = s * 10f - 4f
                if (hurt || dive > .1f) {
                    line(ink, x - 4f, -5f, x + 4f, 3f, 2.8f)
                    line(ink, x - 4f, 3f, x + 4f, -5f, 2.8f)
                } else {
                    oval(light, x, -1f, 7f, 8f, 2f)
                    oval(ink, x - 1f, 0f, 3f, 5f)
                    dot(Color.White, x, -2f, 1.3f)
                    line(ink, x + s * 7f, -11f, x - s * 5f, -5f, 3.1f)
                }
            }
            if (foe == TribeFoe.KITE) poly(gold, -22f, 9f, -5f, 6f, 3f, 10f,
                -8f, 17f + 4f * pose.thrust, edge = 2f)
            else if (pose.thrust > .22f) oval(ink, -10f, 12f, 7f, 4f, 2f)
            else arc(ink, -5f, 16f, 6f, 4f, 192f, 160f, 2.4f)
            if (chief) scope.rotate(-25f * pose.flinch, Offset(0f, -15f)) {
                poly(gold, -15f, -14f, -18f, -32f, -7f, -26f, 0f, -38f, 8f, -26f,
                    17f, -32f, 14f, -14f, edge = 2.4f)
                dot(red, 0f, -22f, 4.2f, 1.7f)
            }
        }
    }
}
