package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.game.maths.SiegeCard.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val fieldWidth = .78f

private class RoadLayout(val size: Size) {
    val w = size.width
    val h = size.height
    val margin = w * (1f - fieldWidth) / 2f
    val tile = w * fieldWidth / 6f
    val diameter = minOf(tile * .63f, h * .315f)
    val road = minOf(h * .34f, tile * .95f)
    val tower = minOf(margin * 1.55f, h * .78f)
    fun x(value: Int) = margin + tile * value / 200f
    fun roadY(lane: Int) = h * (if (lane == 0) .26f else .74f)
    fun gate(foe: Boolean) = Offset(if (foe) w - margin * .61f else margin * .61f, h * .49f)
    fun point(value: Int, lane: Int) = Offset(x(value), roadY(lane))
    fun actor(f: SiegeFighter) = point(f.x, f.lane) + Offset(0f, diameter *
        ((f.id % 3 - 1) * .115f + if (f.card.flying) -.14f else .055f))
}

private data class RoadPalette(val stone: Color, val water: Color, val trim: Color)

private fun SiegeField.palette() = when (this) {
    SiegeField.LAWN -> RoadPalette(Color(0xFFD6D9D8), Color(0xFF2CAAC8), Color(0xFFFFD17C))
    SiegeField.BREEZE -> RoadPalette(Color(0xFFE0E2C9), Color(0xFF37BCC2), Color(0xFFB4F6DA))
    SiegeField.SLOW -> RoadPalette(Color(0xFFD5E5ED), Color(0xFF3F9CD7), Color(0xFFACF5FF))
    SiegeField.RUSH -> RoadPalette(Color(0xFFEDD2AC), Color(0xFF439ABA), Color(0xFFFFAE56))
    SiegeField.ARMOUR -> RoadPalette(Color(0xFFBDD0E0), Color(0xFF387AAA), Color(0xFF80FFFF))
    SiegeField.BOUNTY -> RoadPalette(Color(0xFFDED4E9), Color(0xFF7967BC), Color(0xFFFFCE7B))
}

private val basalt = Color(0xFF273450)
private val limestone = Color(0xFF94A3B9)
private val parapet = Color(0xFF596D8D)

private fun DrawScope.gateBanner(g: RoadLayout, foe: Boolean, sky: Color, cloth: Color) {
    val x = if (foe) g.w - g.margin * .37f else g.margin * .37f
    val half = minOf(g.margin * .27f, g.h * .097f)
    val y = g.h * .036f
    val bottom = g.h * .274f
    val path = Path().apply {
        moveTo(x - half, y)
        lineTo(x + half, y)
        lineTo(x + half, bottom - .65f * half)
        lineTo(x, bottom)
        lineTo(x - half, bottom - .65f * half)
        close()
    }
    drawPath(path, cloth)
    drawPath(path, basalt, style = Stroke(half * .13f))
    drawLine(StarGold, Offset(x - 1.2f * half, y), Offset(x + 1.2f * half, y), .16f * half, StrokeCap.Round)
    val pin = Offset(x, y + half * .88f)
    for (s in listOf(-1f, 1f)) {
        val side = Offset(half * s * .42f, 0f)
        val top = Offset(0f, half * .50f)
        drawLine(sky, pin - top, pin + side, .18f * half, StrokeCap.Round)
        drawLine(sky, pin + side, pin + top, .18f * half, StrokeCap.Round)
        val stripeX = x + s * half * .75f
        drawLine(sky.copy(.49f), Offset(stripeX, y + .23f * half),
            Offset(stripeX, bottom - .85f * half), .10f * half)
    }
}

/** Each keep owns half the arena. The walls sit behind the two roads and their hit targets. */
private fun DrawScope.drawKeep(g: RoadLayout, foe: Boolean) {
    val team = if (foe) Color(0xFFE75755) else Color(0xFF2779D0)
    val flag = if (foe) Color(0xFFAA2F46) else Color(0xFF284EAC)
    val bright = if (foe) Color(0xFFFFB78C) else Color(0xFFA2E6FF)
    val x = if (foe) center.x else 0f
    val u = g.diameter
    drawRect(Brush.verticalGradient(listOf(flag, team, flag)), Offset(x, 0f), Size(center.x, g.h))
    for (row in 0..5) {
        val y = row * g.h / 6f
        drawLine(basalt.copy(.27f), Offset(x, y), Offset(x + center.x, y), .024f * u)
        for (i in 0..5) {
            val left = x + (i + .5f * (row % 2)) * center.x / 6f
            drawLine(basalt.copy(.24f), Offset(left, y), Offset(left, y + g.h / 6f), .028f * u)
        }
    }
    val step = center.x / 11f
    val cap = minOf(g.h * .057f, step * .45f)
    for (y in listOf(0f, g.h - cap)) {
        drawRect(basalt, Offset(x, y), Size(center.x, cap))
        for (j in 0..10) {
            val left = x + step * j
            val top = if (y == 0f) y else y + .16f * cap
            drawRoundRect(parapet, Offset(left, top), Size(.96f * step, .84f * cap), CornerRadius(.07f * cap))
            drawRect(limestone, Offset(left, top), Size(.96f * step, .25f * cap))
            if (j % 2 == 0) {
                val stepY = if (y == 0f) y + .68f * cap else y - .37f * cap
                drawRect(basalt, Offset(left + .17f * step, stepY), Size(.6f * step, .66f * cap))
                drawRect(team, Offset(left + .22f * step, stepY), Size(.50f * step, .44f * cap))
            }
        }
    }
    gateBanner(g, foe, bright, flag)
    for (lane in 0..1) {
        val gate = g.gate(foe)
        val end = Offset(if (foe) g.w - g.margin else g.margin, g.roadY(lane))
        drawLine(basalt, gate, end, g.road * .56f, StrokeCap.Round)
        drawLine(limestone, gate, end, g.road * .49f, StrokeCap.Round)
        drawLine(flag, gate, end, g.road * .35f, StrokeCap.Round)
        drawLine(team, gate, end, g.road * .24f, StrokeCap.Round)
    }
}

private fun DrawScope.drawMoat(g: RoadLayout, palette: RoadPalette, left: Float, right: Float) {
    val width = right - left
    val u = g.diameter
    for (bank in listOf(left, right)) {
        val side = if (bank == left) -1f else 1f
        val x = bank + side * .074f * u
        drawLine(basalt, Offset(x, 0f), Offset(x, g.h), .21f * u)
        for (row in 0..8) {
            val y = row * g.h / 9f
            drawRect(limestone, Offset(x - .066f * u, y), Size(.132f * u, g.h / 9.7f))
        }
    }
    drawRect(Brush.horizontalGradient(listOf(Color(0xFF154673), palette.water, Color(0xFF184A7B)), left, right),
        Offset(left, 0f), Size(width, g.h))
    for (j in 0..33) {
        val start = Offset(left + (.07f + (j * 17 % 37) * .020f) * width, (j + .5f) * g.h / 34f)
        drawLine(Color.White.copy(.56f), start, start + Offset(width * .103f, 0f), .022f * u, StrokeCap.Round)
    }
}

/** A raised two-arch stone span. Its endpoints are the engine's actual bonus limits. */
private fun DrawScope.drawStoneBridge(
    g: RoadLayout, y: Float, left: Float, right: Float, field: SiegeField, lane: Int, palette: RoadPalette
) {
    val u = g.diameter
    val span = right - left
    val shallow = field == SiegeField.SLOW && lane == 1
    val shadow = y + g.road + .033f * u
    val ledge = .145f * u
    drawRect(basalt, Offset(left, shadow), Size(span, ledge))
    for (i in 0..1) {
        val mid = left + (.25f + .5f * i) * span
        drawOval(palette.water, Offset(mid - span * .183f, shadow + ledge * .32f),
            Size(span * .366f, ledge * 1.38f))
    }
    val floor = if (shallow) Color(0xFF8FDADF) else Color(0xFFEEC58A)
    drawRect(Brush.horizontalGradient(listOf(parapet, floor, floor, parapet), left, right),
        Offset(left, y), Size(span, g.road))
    for (j in 0..6) {
        val x = left + j * span / 7f
        drawRoundRect(floor, Offset(x + .015f * u, y + .013f * u),
            Size(span / 7f - .03f * u, g.road - .026f * u), CornerRadius(.052f * u))
        drawLine(basalt.copy(.23f), Offset(x, y), Offset(x, y + g.road), .018f * u)
        drawLine(Color.White.copy(.48f), Offset(x + .022f * u, y), Offset(x + .022f * u, y + g.road), .019f * u)
        if (shallow) {
            val mark = Offset(x + span / 18f, y + g.road * (.28f + (j % 3) * .20f))
            drawLine(Color.White, mark, mark + Offset(span / 12f, 0f), u * .032f, StrokeCap.Round)
        }
    }
    for (rail in listOf(y, y + g.road)) {
        drawLine(basalt, Offset(left, rail), Offset(right, rail), .142f * u)
        drawLine(palette.trim, Offset(left, rail), Offset(right, rail), .070f * u)
        for (j in 0..6) {
            val p = Offset(left + span * j / 6f, rail)
            val key = j % 3 == 0
            val r = (if (key) .114f else .075f) * u
            drawRoundRect(basalt, p - Offset(r, r), Size(2 * r, 2 * r), CornerRadius(.3f * r))
            drawRoundRect(if (key) palette.trim else limestone,
                p - Offset(.76f, .84f) * r, Size(1.52f * r, 1.4f * r), CornerRadius(.2f * r))
            if (key) drawCircle(if (field == SiegeField.ARMOUR) Color(0xFF246FB2) else basalt,
                r * .36f, p)
        }
    }
}

/** The visible road uses precisely the same six columns as the semantics/tap layer. */
private fun DrawScope.drawRoad(field: SiegeField) {
    val g = RoadLayout(size)
    val p = field.palette()
    val u = g.diameter
    val left = g.x(SiegeBattle.BRIDGE.first)
    val right = g.x(SiegeBattle.BRIDGE.last)
    drawKeep(g, false)
    drawKeep(g, true)
    drawMoat(g, p, left, right)
    for (lane in 0..1) {
        val y = g.roadY(lane) - g.road / 2f
        val start = Offset(g.margin, y)
        val curve = CornerRadius(.14f * u)
        drawRoundRect(basalt, start - Offset(.04f, .062f) * u,
            Size(6f * g.tile + .08f * u, g.road + .165f * u), curve)
        drawRoundRect(parapet, start, Size(g.tile * 6, g.road), curve)
        for (column in 0..5) {
            val x = g.margin + g.tile * column
            val team = if (column < 3) Color(0xFF2768BB) else Color(0xFFD3474A)
            val gap = u * .013f
            for (i in 0..2) {
                val top = y + g.road * i / 3f
                val count = if (i == 1) 3 else 2
                val width = g.tile / count
                val h = g.road / 3f
                for (j in 0 until count) {
                    val block = Offset(x + j * width + gap, top + gap)
                    val dimensions = Size(width - gap * 2, h - gap * 2)
                    val radius = CornerRadius(.046f * u)
                    drawRoundRect(p.stone, block, dimensions, radius)
                    drawRoundRect(team.copy(.045f + (i + column + j) % 3 * .042f), block, dimensions, radius)
                    drawLine(Color.White.copy(.52f), block + Offset(.044f, .026f) * u,
                        block + Offset(dimensions.width - .05f * u, .026f * u), .023f * u, StrokeCap.Round)
                }
            }
            for (rail in listOf(y, y + g.road)) {
                val a = Offset(x + .065f * u, rail)
                val b = Offset(x + g.tile - .065f * u, rail)
                drawLine(basalt, a, b, .106f * u, StrokeCap.Round)
                drawLine(if (column < 3) SiegeAzure else SiegeCoral, a, b, .054f * u, StrokeCap.Round)
            }
        }
        drawStoneBridge(g, y, left, right, field, lane, p)
        // The centre seam continues the waterline, including across both spans.
        for (j in 0..3) {
            val a = Offset(center.x, y + g.road * (.174f + .20f * j))
            drawLine(basalt.copy(.56f), a, a + Offset(0f, .076f * g.road), .026f * u, StrokeCap.Round)
        }
        if ((field == SiegeField.BREEZE && lane == 0) || (field == SiegeField.RUSH && lane == 1)) {
            for (j in 0..3) {
                val sign = if (j < 2) 1f else -1f
                val base = Offset(center.x - sign * (1.45f + j % 2) * g.tile, g.roadY(lane))
                for (v in listOf(-1f, 1f)) {
                    val end = base + Offset(-sign * .15f, .17f * v) * u
                    drawLine(basalt.copy(.59f), base, end, u * .094f, StrokeCap.Round)
                    drawLine(p.trim, base, end, u * .051f, StrokeCap.Round)
                }
            }
        }
    }
}

private data class SiegeFrame(
    val tick: Int, val home: Int, val rival: Int, val integrity: Int, val active: SiegeCard?,
    val valid: Set<Int>, val fighters: List<SiegeFighter>, val shots: List<SiegeShot>,
    val sparks: List<SiegeSpark>, val preview: SiegeOrder?
)

private class RoadFigure(val actor: SiegeFighter, val foot: Offset, val diameter: Float)

private fun RoadLayout.figures(fighters: List<SiegeFighter>): List<RoadFigure> =
    fighters.map { actor ->
        val foot = this.actor(actor)
        // Make space gradually as sprites converge. Neither the centre of the
        // sprite nor the point a projectile tracks moves away from its lane.
        var nearest = diameter
        for (other in fighters) if (other !== actor && other.lane == actor.lane) {
            nearest = minOf(nearest, abs(x(other.x) - foot.x))
        }
        val crowd = ((.90f - nearest / diameter) * 2).coerceIn(0f, 1f)
        val scale = when {
            actor.card.boss -> 1.23f - .11f * crowd
            actor.card == PACK -> .72f - .10f * crowd
            else -> 1f - .18f * crowd
        }
        RoadFigure(actor, foot, diameter * scale)
    }.sortedWith(compareBy<RoadFigure> { it.actor.card.flying }.thenBy { it.foot.y })

private class RoadBar(val figure: RoadFigure, val track: Int, val half: Float, val x: Float)

private fun DrawScope.drawRoadBars(g: RoadLayout, figures: List<RoadFigure>) {
    val u = g.diameter
    val height = .09f * u
    val gap = .035f * u
    val outer = minOf(.73f * u, g.h * .219f)
    val inner = outer - height - gap
    val offsets = floatArrayOf(-inner, inner, -outer, outer)
    val high = intArrayOf(0, 2, 1, 3)
    val low = intArrayOf(1, 3, 0, 2)
    val tall = intArrayOf(2, 3, 0, 1)
    val corner = CornerRadius(height / 2)
    for (lane in 0..1) {
        val y = g.roadY(lane)
        val bars = mutableListOf<RoadBar>()
        val edge = FloatArray(4)
        for (figure in figures.filter { it.actor.lane == lane }.sortedBy { it.foot.x }) {
            val half = .35f * figure.diameter
            val foot = figure.foot
            val order = when {
                figure.actor.card.flying || figure.actor.card.boss -> tall
                figure.diameter < u && foot.y > y + .10f * u -> low
                else -> high
            }
            // Keep each gauge centred on its actor unless all four tracks
            // are occupied. Only surplus gauges shift, never the fighters.
            val track = order.firstOrNull { edge[it] <= foot.x - half } ?: order.minBy { edge[it] }
            val x = maxOf(foot.x, edge[track] + half)
            bars += RoadBar(figure, track, half, x)
            edge[track] = x + half + gap
        }
        // Bound a dense group at the right gate without merging health totals.
        edge.fill(g.w - g.margin * .65f)
        for (bar in bars.asReversed()) {
            val actor = bar.figure.actor
            val left = minOf(bar.x + bar.half, edge[bar.track]) - 2 * bar.half
            edge[bar.track] = left - gap
            val top = y + offsets[bar.track] - height / 2
            val pad = .017f * u
            val hp = actor.hp.coerceAtLeast(0).toFloat() / actor.card.hp
            drawRoundRect(SpaceInk, Offset(left, top), Size(bar.half * 2, height), corner)
            drawRoundRect(if (actor.foe) SiegeCoral else OrbitAqua, Offset(left + pad, top + pad),
                Size((bar.half - pad) * 2 * hp, height - 2 * pad), corner)
        }
    }
}

/** Follow the tangent of the shot, so arrows point down on the descending half of their arc. */
private fun DrawScope.drawVolley(g: RoadLayout, frame: SiegeFrame, shot: SiegeShot) {
    val u = g.diameter
    val direction = if (shot.foe) -1f else 1f
    val end = if (shot.target == 0) g.gate(!shot.foe) else {
        frame.fighters.firstOrNull { it.id == shot.target }?.let(g::actor) ?: g.point(shot.end, shot.lane)
    }
    val start = when (shot.card) {
        null -> g.gate(shot.foe) + Offset(.36f * direction, if (shot.lane == 0) -.12f else .04f) * g.tower
        BOW -> g.point(shot.from, shot.lane) + Offset(.25f * direction, .035f) * u
        MORTAR -> g.point(shot.from, shot.lane) + Offset(.22f * direction, -.10f) * u
        else -> g.point(shot.from, shot.lane)
    }
    val f = (frame.tick - shot.born + .5f) / (shot.due - shot.born)
    val arch = when (shot.card) {
        MORTAR, FLAGSHIP -> .54f
        BOW -> .30f
        else -> .12f
    }
    val delta = end - start
    val point = start + delta * f - Offset(0f, sin(f * PI).toFloat() * u * arch)
    val core = when (shot.card) {
        FROST -> Color(0xFFB8F7FF)
        MORTAR -> StarGold
        else -> if (shot.foe) SiegeCoral else SiegeAzure
    }
    val tangent = delta - Offset(0f, (PI * cos(PI * f)).toFloat() * u * arch)
    val v = tangent / tangent.getDistance().coerceAtLeast(.01f)
    val normal = Offset(-v.y, v.x)
    if (shot.card == BOW) {
        val tail = point - v * (.33f * u)
        drawLine(basalt, tail, point, u * .074f, StrokeCap.Round)
        drawLine(StarGold, tail, point, u * .032f, StrokeCap.Round)
        for (s in listOf(-1f, 1f)) {
            val feather = normal * (.077f * s * u)
            val tip = point + v * (.09f * u)
            val blade = point - v * (.037f * u) + feather
            drawLine(basalt, tip, blade, .069f * u, StrokeCap.Round)
            drawLine(Color.White, tip, blade, .030f * u, StrokeCap.Round)
            drawLine(core, tail + v * (.065f * u), tail + feather, .06f * u, StrokeCap.Round)
        }
    } else if (shot.card != null && !shot.card.antiair) {
        // A contact strike is a short sweep, not an arrow launched from the fighter's body.
        val a = point - normal * (.19f * u)
        val b = point + normal * (.19f * u)
        val blade = point + v * (.085f * u)
        for (edge in listOf(a, b)) {
            drawLine(basalt, edge, blade, u * .087f, StrokeCap.Round)
            drawLine(if (shot.card == BLADE) Color.White else core, edge, blade, u * .045f, StrokeCap.Round)
        }
    } else {
        val tail = point - v * (minOf(.34f * u, delta.getDistance() * .25f))
        drawLine(basalt.copy(.5f), tail, point, u * .119f, StrokeCap.Round)
        drawLine(core, tail, point, u * .072f, StrokeCap.Round)
        val r = if (shot.card == MORTAR || shot.card == FLAGSHIP) .139f else .102f
        drawCircle(basalt, u * r, point)
        drawCircle(core, u * (r - .03f), point)
        drawCircle(Color.White, .033f * u, point - Offset(.018f, .022f) * u)
        if (shot.card == FROST) for (i in 0..2) {
            val a = (i + f) * PI / 3f
            val ray = Offset(cos(a).toFloat(), sin(a).toFloat()) * (.146f * u)
            drawLine(Color.White, point - ray, point + ray, .027f * u, StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawSiegeLayer(frame: SiegeFrame) {
    val g = RoadLayout(size)
    val tick = frame.tick
    val u = g.diameter
    val white = Color.White
    if (frame.active != null) {
        for (lane in 0..1) for (col in 0..5) {
            val valid = lane * 6 + col in frame.valid
            val origin = Offset(g.margin + col * g.tile, g.h / 2 * lane)
            val start = origin + Offset(.035f, .04f) * u
            val tile = Size(g.tile - .07f * u, g.h / 2 - .08f * u)
            val r = CornerRadius(u * .12f)
            if (!valid) {
                drawRoundRect(SpaceInk.copy(.20f), start, tile, r)
                continue
            }
            drawRoundRect(StarGold.copy(.32f), start, tile, r)
            drawRoundRect(SpaceInk, start, tile, r, style = Stroke(.073f * u))
            drawRoundRect(StarGold, start, tile, r, style = Stroke(.037f * u))
            val spot = g.point(siegeSpot(col), lane)
            drawCircle(SpaceInk.copy(.63f), u * .22f, spot)
            if (frame.active.spell) {
                drawCircle(StarGold, u * .15f, spot, style = Stroke(u * .04f))
                drawCircle(StarGold, u * .045f, spot)
            } else {
                for (d in listOf(Offset(.12f, 0f), Offset(0f, .12f))) {
                    drawLine(StarGold, spot - d * u, spot + d * u, u * .05f, StrokeCap.Round)
                }
            }
        }
    }
    for (foe in listOf(false, true)) {
        val hp = if (foe) frame.rival else frame.home
        val damage = when {
            3 * hp < frame.integrity -> 2
            3 * hp < frame.integrity * 2 -> 1
            else -> 0
        }
        val bolt = frame.shots.firstOrNull { it.card == null && it.foe == foe }
        val pulse = bolt?.let { 1f - (tick - it.born) / 5f } ?: 0f
        val pitch = when (bolt?.lane) { 0 -> -20f; 1 -> 24f; else -> 0f }
        val gateX = if (foe) SiegeBattle.LENGTH else 0
        val struck = frame.sparks.lastOrNull { it.x == gateX && tick - it.at in 0..5 }
        val flash = struck?.let { 1f - (tick - it.at) / 6f } ?: 0f
        val flutter = sin(tick * .25f) * if (foe) -1f else 1f
        val center = g.gate(foe)
        drawOval(SpaceInk.copy(.35f), center + Offset(-.42f, .32f) * g.tower,
            Size(.86f * g.tower, .17f * g.tower))
        drawSiegeTower(center, g.tower, foe, damage, pulse, flutter, pitch, flash)
    }
    val preview = frame.preview
    if (preview != null && preview.at - tick <= 50) {
        val p = g.point(preview.x, preview.lane)
        drawCircle(SiegeCoral.copy(.52f), u * .40f, p)
        drawCircle(SpaceInk.copy(.62f), u * .27f, p)
        drawLine(white, p - Offset(0f, .15f) * u, p + Offset(0f, .04f) * u, u * .062f, StrokeCap.Round)
        drawCircle(white, u * .037f, p + Offset(0f, .14f) * u)
    }

    val figures = g.figures(frame.fighters)
    for (figure in figures) {
        val foot = figure.foot
        val radius = figure.diameter
        val actor = figure.actor
        drawOval(SpaceInk.copy(.28f), foot + Offset(-.33f, .30f) * radius, Size(.66f * radius, .14f * radius))
        if (actor.charged) drawLine(StarGold, foot - Offset(actor.sign * .3f, 0f) * radius,
            foot - Offset(actor.sign * .78f, 0f) * radius, radius * .06f, StrokeCap.Round)
    }
    for (figure in figures) {
        val actor = figure.actor
        val age = tick - actor.born
        // Drive wheel spin and footsteps by travelled distance, including slowed ground units.
        // The engine clears distance when attacking. A fighter waiting at its target plants both feet.
        val track = actor.x * actor.sign
        val stride = when {
            actor.stun > tick -> 0f
            actor.card.flying -> sin((tick + actor.id) * .61f)
            actor.distance > 0 -> sin(track * .105f + actor.id)
            else -> 0f
        }
        val windup = if (actor.distance == 0 && actor.stun <= tick && actor.ready - tick in 1..6)
            (7 - (actor.ready - tick)) / 6f else 0f
        val cast = (1f - (tick - actor.strike) / 6f).coerceIn(0f, 1f)
        val shake = (1f - (tick - actor.hurt) / 5f).coerceIn(0f, 1f)
        val radius = figure.diameter
        val foot = figure.foot
        val body = foot + Offset((cast * .12f - shake * .08f) * actor.sign,
            -.05f * abs(stride) - if (actor.card.flying) .07f else 0f) * radius
        drawSiegeCard(actor.card, body, radius * minOf(1f, .70f + age * .06f), actor.foe, stride, cast,
            roll = track * .092f, windup = windup, flinch = shake)
        if (actor.ward > tick || actor.chill > tick) {
            val tint = if (actor.ward > tick) Color(0xFFE5CBFF) else Color(0xFFADF9FF)
            drawCircle(tint.copy(.17f), radius * .51f, body)
            drawCircle(tint, radius * .51f, body, style = Stroke(.043f * radius))
        }
        if (actor.stun > tick) {
            for (x in -1..1) drawCircle(StarGold, radius * .052f,
                body + Offset(.16f * x, -.32f + x * .05f) * radius)
        }
    }

    for (shot in frame.shots) drawVolley(g, frame, shot)
    for (event in frame.sparks) {
        val f = ((tick - event.at) / 11f).coerceIn(0f, 1f)
        val spot = if (event.x == 0 || event.x == SiegeBattle.LENGTH) g.gate(event.x > 0)
            else g.point(event.x, event.lane)
        val col = when (event.effect) {
            SiegeEffect.HEAL -> Color(0xFF85FFC2)
            SiegeEffect.BLAST -> Color(0xFFFF793F)
            SiegeEffect.ICE, SiegeEffect.GUST -> Color(0xFFB4FFFF)
            SiegeEffect.WARD -> Color(0xFFDCC2FF)
            SiegeEffect.DUST, SiegeEffect.IMPACT -> StarGold
            else -> Color.White
        }.copy(1f - f)
        val spread = (if (event.effect == SiegeEffect.BLAST || event.effect == SiegeEffect.GUST) .82f else .38f)
        if (event.effect == SiegeEffect.HEAL) {
            val p = spot - Offset(0f, (.22f + f * .42f) * u)
            drawLine(col, p + Offset(-.15f, 0f) * u, p + Offset(.15f, 0f) * u, .08f * u)
            drawLine(col, p + Offset(0f, -.15f) * u, p + Offset(0f, .15f) * u, .08f * u)
        } else if (event.effect == SiegeEffect.GUST) {
            for (i in -1..1) {
                val p = spot + Offset((f - .45f) * 1.15f - abs(i) * .16f, i * .22f) * u
                drawLine(col, p - Offset(.39f, 0f) * u, p, .055f * u * (1f - f), StrokeCap.Round)
                drawArc(col, 90f, -270f, false, p - Offset(.085f, .17f) * u,
                    Size(.17f * u, .17f * u), style = Stroke(.048f * u * (1f - f), cap = StrokeCap.Round))
            }
        } else if (event.effect == SiegeEffect.BLAST || event.effect == SiegeEffect.DUST) {
            for (j in 0..7) {
                val angle = (j + f * .30f) * PI / 4f
                val radial = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                val p = spot + radial * ((.085f + f * spread) * u) + Offset(0f, .19f * f * f * u)
                drawCircle(if (j % 2 == 0) col else StarGold.copy(1f - f), u * (.14f - .105f * f), p)
            }
            drawCircle(Color.White.copy(.8f * (1f - f)), u * (.28f - .22f * f), spot)
        } else {
            val r = u * (.10f + f * spread)
            drawCircle(col, r, spot, style = Stroke(u * .06f * (1f - f)))
            drawCircle(col.copy(alpha = .34f * (1f - f)), r * .7f, spot)
        }
    }
    drawRoadBars(g, figures)
}

@Composable
internal fun SiegeRoad(game: SiegeGame, controls: OrbitControls, modifier: Modifier) {
    val battle = game.battle
    val order = game.next.takeIf { it.at < game.route.seconds * 20 }
    val card = game.active
    val landings = if (card == null) emptySet()
        else (0..11).filter { game.highlight(it / 6, it % 6) }.toSet()
    val frame = SiegeFrame(battle.ticks, battle.home, battle.rival, game.route.integrity, card, landings,
        battle.units.toList(), battle.shots.toList(), battle.sparks.toList(), order)
    val field = game.route.field
    Box(modifier.clip(RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize().graphicsLayer()) { drawRoad(field) }
        Canvas(Modifier.matchParentSize()) { drawSiegeLayer(frame) }
        Column(Modifier.fillMaxWidth(fieldWidth).fillMaxHeight()) {
            repeat(2) { lane ->
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    repeat(6) { column ->
                        val names = frame.fighters.filter {
                            it.lane == lane && it.x / 200 == column
                        }.joinToString("、") { (if (it.foe) "对方" else "我方") + it.card.title }
                        val place = buildString {
                            append(siegeRoad(lane))
                            append(if (column < 3) "我方" else "对方")
                            append(when (column) { 0, 5 -> "后方"; 1, 4 -> "中段"; else -> "前沿" })
                            if (names.isNotEmpty()) append("，$names")
                            if (lane * 6 + column in frame.valid) append("，可用${card?.title}")
                        }
                        // Cancel a held press if the selected spell changes or its tile ceases
                        // to be valid. Ordinary animation frames leave the gesture intact.
                        key(column, card, lane * 6 + column in frame.valid) {
                            Box(Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = place }
                                .clickable(enabled = !controls.paused, role = Role.Button,
                                    onClickLabel = if (card?.spell == true) "施法" else "出兵") {
                                    controls.change { game.play(lane, column, card) }
                                })
                        }
                    }
                }
            }
        }
    }
}
