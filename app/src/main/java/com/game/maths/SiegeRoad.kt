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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.game.maths.SiegeCard.*
import kotlin.math.PI
import kotlin.math.abs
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

private data class RoadPalette(
    val grass: Color, val brush: Color, val river: Color, val stone: Color, val bridge: Color
)

private fun SiegeField.palette(): RoadPalette = when (this) {
    SiegeField.LAWN -> RoadPalette(Color(0xFF9BD977), Color(0xFF3B8855),
        Color(0xFF4DA9D3), Color(0xFFF0D19D), Color(0xFFBD7C42))
    SiegeField.BREEZE -> RoadPalette(Color(0xFF9DDAAF), Color(0xFF349C80),
        Color(0xFF62C9DE), Color(0xFFFFDB92), Color(0xFFAB774C))
    SiegeField.SLOW -> RoadPalette(Color(0xFF8ED8D8), Color(0xFF36798C),
        Color(0xFF3B93C0), Color(0xFFEAF2E5), Color(0xFF6295B7))
    SiegeField.RUSH -> RoadPalette(Color(0xFFE0BC7C), Color(0xFFB25F40),
        Color(0xFF3FAABC), Color(0xFFF5DEA9), Color(0xFF995F4C))
    SiegeField.ARMOUR -> RoadPalette(Color(0xFFB1D4C5), Color(0xFF589370),
        Color(0xFF497BAF), Color(0xFFE4E5D7), Color(0xFF7280AB))
    SiegeField.BOUNTY -> RoadPalette(Color(0xFF9F92C9), Color(0xFF58558B),
        Color(0xFF5358A2), Color(0xFFE6CEF4), Color(0xFFAD786F))
}

/** The visible road uses precisely the same six columns as the semantics/tap layer. */
private fun DrawScope.drawRoad(field: SiegeField) {
    val g = RoadLayout(size)
    val palette = field.palette()
    val shade = SpaceInk.copy(.27f)
    val u = g.diameter
    val white = Color.White.copy(.64f)
    drawRect(Brush.verticalGradient(listOf(palette.grass, palette.brush, palette.grass)))
    val riverWidth = g.tile * 1.65f
    drawRect(palette.river, Offset(center.x - riverWidth / 2, 0f), Size(riverWidth, size.height))
    for (j in 0..25) {
        val f = j / 25f
        val side = if (j % 2 == 0) -1 else 1
        val x = center.x + side * riverWidth * .5f
        drawCircle(palette.brush, u * (.12f + (j % 5) * .025f), Offset(x, f * g.h))
        drawCircle(palette.grass, u * .11f, Offset(x, f * g.h - u * .08f))
        val ripple = Offset(center.x + side * riverWidth * ((j * 11) % 9) * .035f, g.h * f)
        drawLine(white, ripple, ripple + Offset(u * .18f, 0f), .02f * u, StrokeCap.Round)
    }
    for (j in 0..39) {
        val px = ((j * 83 + 7) % 79) / 79f
        if (px in 0.38f..0.62f) continue
        val py = when (j % 3) { 0 -> .02f; 1 -> .495f; else -> .98f }
        val spot = Offset(px * g.w, py * g.h)
        drawCircle(palette.brush, u * .16f, spot)
        drawCircle(palette.grass, u * .1f, spot - Offset(.04f, .06f) * u)
        drawCircle(if (j % 2 == 0) StarGold else Color.White, u * .04f, spot + Offset(.09f, -.01f) * u)
    }

    for (i in 0..1) {
        val terrain = Offset(g.margin, g.roadY(i) - g.road / 2)
        val roadSize = Size(g.w - 2 * g.margin, g.road)
        val curve = CornerRadius(g.road * .16f)
        drawRoundRect(palette.brush, terrain - Offset(.03f, .04f) * u,
            Size(roadSize.width + .06f * u, g.road + .12f * u), curve)
        drawRoundRect(palette.stone, terrain, roadSize, curve)
        for (j in 0..23) {
            val start = terrain + Offset(g.tile * j / 4f, if (j % 2 == 0) .025f * u else .69f * g.road)
            drawRoundRect(shade.copy(.08f), start, Size(g.tile * .225f, g.road * .24f), CornerRadius(.06f * u))
        }
        for (side in listOf(true, false)) {
            val x = if (side) g.w - g.margin else g.margin
            val tint = if (side) SiegeCoral else SiegeAzure
            drawLine(shade, Offset(x, g.roadY(i)), g.gate(side), g.road * .56f, StrokeCap.Round)
            drawLine(tint, Offset(x, g.roadY(i)), g.gate(side), g.road * .36f, StrokeCap.Round)
            for (j in 0..1) {
                val ax = if (side) x - (j + 1) * g.tile else x + (j + 1) * g.tile
                drawLine(tint, Offset(ax, terrain.y), Offset(ax, terrain.y + u * .12f), u * .05f, StrokeCap.Round)
                drawLine(tint, Offset(ax, terrain.y + g.road - u * .12f), Offset(ax, terrain.y + g.road),
                    u * .05f, StrokeCap.Round)
            }
        }
        val deck = if (i == 1 && field == SiegeField.SLOW) palette.river else palette.bridge
        drawRect(deck, Offset(center.x - riverWidth / 2, terrain.y), Size(riverWidth, g.road))
        for (j in 0..8) {
            val x = center.x + riverWidth * (j - 4) / 9f
            drawRoundRect(if (field == SiegeField.SLOW && i == 1) white.copy(.17f) else palette.stone.copy(.40f),
                Offset(x - riverWidth / 20, terrain.y + u * .02f),
                Size(riverWidth / 10, g.road - u * .04f), CornerRadius(u * .04f))
        }
        for (j in 0..1) {
            val y = terrain.y + g.road * j
            val x = center.x - riverWidth * .483f
            drawLine(SpaceInk.copy(.74f), Offset(x, y), Offset(g.w - x, y), .096f * u, StrokeCap.Round)
            drawLine(StarGold, Offset(x, y - .024f * u), Offset(g.w - x, y - .024f * u),
                .045f * u, StrokeCap.Round)
            for (n in 0..2) {
                val cap = Offset(x + n * (center.x - x), y)
                drawCircle(SpaceInk, u * .092f, cap)
                drawCircle(if (field == SiegeField.ARMOUR) OrbitAqua else StarGold, u * .064f, cap)
            }
        }
        if ((field == SiegeField.BREEZE && i == 0) || (field == SiegeField.RUSH && i == 1)) {
            for (j in 0..3) {
                val sign = if (j < 2) 1f else -1f
                val base = Offset(center.x - sign * (1.8f + j % 2) * g.tile, g.roadY(i))
                for (v in listOf(-1f, 1f)) drawLine(Color.White.copy(.54f), base,
                    base + Offset(-sign * .15f, .18f * v) * u, u * .07f, StrokeCap.Round)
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
        val pulse = frame.shots.firstOrNull { it.card == null && it.foe == foe }
            ?.let { 1f - (tick - it.born) / 5f } ?: 0f
        val center = g.gate(foe)
        drawOval(SpaceInk.copy(.35f), center + Offset(-.42f, .32f) * g.tower,
            Size(.86f * g.tower, .17f * g.tower))
        drawSiegeTower(center, g.tower, foe, damage, pulse)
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
        val stride = if (actor.ready <= tick && actor.stun <= tick)
            sin((tick + actor.id) * .58f) else 0f
        val cast = (1f - (tick - actor.strike) / 6f).coerceIn(0f, 1f)
        val shake = (1f - (tick - actor.hurt) / 5f).coerceIn(0f, 1f)
        val radius = figure.diameter
        val foot = figure.foot
        val body = foot + Offset((cast * .12f - shake * .08f) * actor.sign,
            -.05f * abs(stride) - if (actor.card.flying) .07f else 0f) * radius
        drawSiegeCard(actor.card, body, radius * minOf(1f, .70f + age * .06f), actor.foe, stride, cast)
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

    for (shot in frame.shots) {
        val start = if (shot.card == null) g.gate(shot.foe) else g.point(shot.from, shot.lane)
        val end = if (shot.target == 0) g.gate(!shot.foe) else {
            frame.fighters.firstOrNull { it.id == shot.target }?.let(g::actor) ?: g.point(shot.end, shot.lane)
        }
        val progress = (tick - shot.born + .5f) / (shot.due - shot.born)
        val arch = if (shot.card == MORTAR || shot.card == FLAGSHIP) .54f else .16f
        val point = start + (end - start) * progress -
            Offset(0f, sin(progress * PI).toFloat() * u * arch)
        val core = when (shot.card) {
            FROST -> Color(0xFFB8F7FF)
            MORTAR -> StarGold
            else -> if (shot.foe) SiegeCoral else SiegeAzure
        }
        drawLine(core, point, point - (end - start) * .22f, u * .072f, StrokeCap.Round)
        drawCircle(SpaceInk, u * .102f, point)
        drawCircle(core, u * .072f, point)
        drawCircle(white, u * .035f, point)
    }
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
        Canvas(Modifier.matchParentSize()) { drawRoad(field) }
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
