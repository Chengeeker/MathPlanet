package com.game.maths

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private data class BeaconPalette(val top: Color, val middle: Color, val bottom: Color, val road: Color, val rim: Color)

private fun palette(zone: BeaconRegion): BeaconPalette = when (zone) {
    BeaconRegion.MEADOW -> BeaconPalette(Color(0xFF393967), Color(0xFF357E6D), Color(0xFF153F4F),
        Color(0xFFE8AF6C), Color(0xFF8D533E))
    BeaconRegion.SHORE -> BeaconPalette(Color(0xFF66D1CF), Color(0xFF298FB8), Color(0xFF225794),
        Color(0xFFFFDA94), Color(0xFFA9603F))
    BeaconRegion.CANYON -> BeaconPalette(Color(0xFFBC6853), Color(0xFFDC9359), Color(0xFF7F394A),
        Color(0xFFF6C08D), Color(0xFF71374A))
    BeaconRegion.AURORA -> BeaconPalette(Color(0xFF242051), Color(0xFF6867B2), Color(0xFF303761),
        Color(0xFFADEAF0), Color(0xFF325481))
}

private class BeaconGrid(val canvas: DrawScope) {
    val w = canvas.size.width / BEACON_W
    val h = canvas.size.height / BEACON_H
    val u = minOf(w, h)
    fun point(p: BeaconPoint) = Offset(p.x * w, p.y * h)
    fun cell(index: Int) = point(beaconPoints[index])
}

private val beaconShadow = Color(0xFF201B3C)
private val firefly = Color(0xFFFFE471)

private fun DrawScope.beaconGlow(c: Offset, r: Float, color: Color) {
    drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), c, r), r, c)
}

/** The scenery sits in a retained layer. Place light and roots at the corners
 * of cells, keeping their centres free for towers, enemies and touch feedback. */
private fun DrawScope.paintGround(map: BeaconStage) {
    val grid = BeaconGrid(this)
    val style = palette(map.region)
    val u = grid.u
    drawRect(Brush.verticalGradient(listOf(style.top, style.middle, style.bottom)))
    for (cell in 0 until BEACON_SIZE) {
        val c = grid.cell(cell)
        val x = ((cell * 43 + 11) % 17) / 17f
        val y = ((cell * 29 + 19) % 23) / 23f
        val corner = c + Offset((if (cell % 2 == 0) -.404f else .362f) * grid.w,
            (.32f + .09f * y) * grid.h)
        when (map.region) {
            BeaconRegion.MEADOW -> {
                beaconGlow(c, u * (.76f + x * .26f), Color(0x6643A770))
                beaconSprite(corner, u * (.12f + .079f * x)) {
                    oval(beaconShadow.copy(.28f), 0f, .09f, .97f, .29f)
                    for (i in -1..1) {
                        val rise = if (i == 0) 1f else .65f
                        poly(Color(0xFF135655), 0f, .11f, i * .96f - .167f, -rise,
                            i * .76f + .308f, -rise * .7f, .27f, .091f)
                        line(Color(0xFF53B780), 0f, .08f, i * .71f, -rise * .7f, .112f)
                    }
                    if (cell % 3 == 0) {
                        for (i in 0..4) dot(if (cell % 2 == 0) Color(0xFFFF9887) else Color(0xFFE2A5F8),
                            .31f * cos(i * 1.257f), -.626f + .31f * sin(i * 1.257f), .212f)
                        dot(cream, 0f, -.626f, .193f)
                    }
                }
                val light = corner + Offset((.40f - x) * .31f, -.238f - y * .12f) * u
                beaconGlow(light, .24f * u, firefly.copy(.46f))
                drawCircle(firefly, (.016f + .018f * x) * u, light)
                drawCircle(Color.White, .012f * u, light)
            }
            BeaconRegion.SHORE -> {
                beaconGlow(c, u * .91f, Color(0x4455FFE8))
                beaconSprite(corner, u * .18f) {
                    repeat(3) { i ->
                        val yy = i * .39f
                        arc(Color.White.copy(.55f), -.47f, yy, .60f, .31f, 8f, 159f, .116f)
                        arc(Color.White.copy(.55f), .59f, yy, .56f, .31f, 12f, 162f, .116f)
                    }
                    if (cell % 4 == 0) star(-.38f, -.24f, .55f, Color(0xFFFFAF73))
                }
            }
            BeaconRegion.CANYON -> {
                beaconSprite(corner, u * (.18f + .058f * y)) {
                    oval(beaconShadow.copy(.32f), 0f, .46f, 1.28f, .24f)
                    for (i in -1..1) {
                        val dx = i * .54f
                        val yy = if (i == 0) -.81f else -.27f + x * .28f
                        box(Color(0xFF9D5049), dx - .31f, yy, .62f, .46f - yy, .10f)
                        box(Color(0xFFFCAA68), dx - .312f, yy, .624f, .21f, .093f)
                        line(Color(0xFFD47754), dx - .16f, yy + .235f, dx - .16f, .34f, .111f)
                    }
                }
            }
            BeaconRegion.AURORA -> {
                beaconGlow(corner, u * .83f, Color(0x485BEBCD))
                beaconSprite(corner, u * .112f) {
                    for (i in 0..2) {
                        val a = i * 1.047f + x
                        line(Color.White.copy(.7f), cos(a), sin(a), -cos(a), -sin(a), .16f)
                    }
                }
            }
        }
    }
    if (map.region == BeaconRegion.MEADOW) {
        // Silhouettes along the outer edge, no grid or selectable-looking props.
        for (edge in 0..1) for (i in 0..32) {
            val x = size.width * i / 32f
            val y = size.height * edge
            val r = (((i * 13 + edge * 11) % 17) * .009f + .124f) * u
            drawCircle(Color(0xFF183C4E), r, Offset(x, y))
            drawCircle(Color(0xFF205F57), r * .73f, Offset(x - .057f * u, y))
            drawCircle(Color(0xFF39946C), r * .31f, Offset(x, y + (1 - 2 * edge) * .617f * r))
            if (i % 5 == edge) {
                val p = Offset(x + .06f * u, y + (1 - 2 * edge) * .18f * u)
                beaconGlow(p, u * .28f, firefly.copy(.52f))
                drawCircle(firefly, .031f * u, p)
            }
        }
    }
    paintRoute(map, grid, style)
    for (road in map.roads) {
        val point = grid.cell(road.cells.first())
        beaconGlow(point, .77f * u, Color(0x992C1945))
        beaconSprite(point, .484f * u) { gate() }
    }
    val lamp = grid.cell(map.end)
    beaconGlow(lamp, u * 1.02f, Color(0xBBFFB142))
    beaconGlow(lamp, u * .70f, Color(0xCCFFE665))
}

private fun DrawScope.paintRoute(map: BeaconStage, grid: BeaconGrid, style: BeaconPalette) {
    val u = grid.u
    val path = Path()
    val segments = linkedSetOf<Pair<Int, Int>>()
    for (road in map.roads) {
        val cells = road.cells
        val start = grid.cell(cells.first())
        path.moveTo(start.x, start.y)
        for (j in 1..cells.lastIndex) {
            val point = grid.cell(cells[j])
            val from = grid.cell(cells[j - 1])
            segments.add(cells[j - 1] to cells[j])
            if (j == cells.lastIndex) {
                path.lineTo(point.x, point.y)
            } else {
                val to = grid.cell(cells[j + 1])
                // Round corners inside a fraction of a tile, leaving enemies on
                // their actual, square-centred route even on tall tablets.
                val a = point + (from - point) * (.28f * u / (from - point).getDistance())
                val z = point + (to - point) * (.28f * u / (to - point).getDistance())
                path.lineTo(a.x, a.y)
                path.quadraticTo(point.x, point.y, z.x, z.y)
            }
        }
    }
    fun bed(color: Color, width: Float) {
        drawPath(path, color, style = Stroke(u * width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    bed(beaconShadow.copy(.49f), .94f)
    bed(style.rim, .875f)
    bed(style.road, .789f)
    bed(style.rim.copy(.55f), .712f)
    bed(style.road, .642f)
    bed(Color.White.copy(.113f), .539f)
    // Pairs of chipped edge stones and an inlaid, high-contrast direction marker.
    for ((first, second) in segments) {
        val start = grid.cell(first)
        val end = grid.cell(second)
        val mid = (start + end) * .5f
        val dir = (end - start) * (u / (end - start).getDistance())
        val cross = Offset(-dir.y, dir.x)
        for (i in 0..3) {
            val side = if (i % 2 == 0) -1f else 1f
            val t = (i + 1f) * .191f + (first % 3) * .011f
            val p = start + (end - start) * t + cross * (.246f * side)
            val r = .043f + .016f * ((second + i) % 3)
            drawLine(style.rim.copy(.52f), p - dir * r, p + dir * r, u * .083f, StrokeCap.Round)
            val q = p - Offset(0f, .016f * u)
            drawLine(style.road, q - dir * r, q + dir * r, u * .066f, StrokeCap.Round)
            drawLine(Color.White.copy(.38f), q - dir * r, q + dir * r, u * .041f, StrokeCap.Round)
        }
        for (s in -1..1 step 2) {
            val a = mid - dir * .045f + cross * (.095f * s)
            val tip = mid + dir * .058f
            val light = Offset(0f, .022f * u)
            drawLine(Color.White.copy(.56f), a + light, tip + light, .073f * u, StrokeCap.Round)
            drawLine(style.rim, a, tip, .059f * u, StrokeCap.Round)
        }
    }
}

/** An empty build site always retains the plus symbol, including range preview
 * and an unaffordable selection. Only a paid tower can replace it. */
private fun DrawScope.paintSites(sites: List<Int>, lit: Set<Int>, choosing: Boolean) {
    val grid = BeaconGrid(this)
    for (index in sites) {
        val c = grid.cell(index)
        val active = index in lit
        if (active) beaconGlow(c, grid.u * .475f, firefly.copy(.66f))
        beaconSprite(c, grid.u * .333f) {
            val rim = if (active) gold else if (choosing) Color(0xFF706C84) else Color(0xFFBDA585)
            val plate = if (active) Color(0xFFFFE37B) else Color(0xFF394259)
            val mark = if (active) beaconShadow else if (choosing) Color(0xFF8D849E) else Color(0xFFFFF4C9)
            oval(beaconShadow.copy(.43f), 0f, .60f, 1.06f, .38f)
            poly(Color(0xFF453443), -.93f, -.37f, -.51f, -.77f, .51f, -.77f,
                .93f, -.37f, .93f, .41f, .49f, .841f, -.49f, .841f, -.93f, .41f, edge = .098f)
            poly(rim, -.93f, -.38f, -.54f, -.824f, .54f, -.824f, .93f, -.38f,
                .93f, .24f, .48f, .672f, -.48f, .672f, -.93f, .24f, edge = .068f)
            line(if (active) cream else Color(0xFFEDD8AA), -.47f, -.748f, .47f, -.748f, .058f)
            oval(plate, 0f, -.076f, .741f, .627f, .072f)
            for (i in -1..1 step 2) dot(ink, i * .798f, -.082f, .065f)
            line(mark, 0f, -.433f, 0f, .283f, .172f)
            line(mark, -.375f, -.075f, .375f, -.075f, .172f)
        }
    }
}

private fun DrawScope.drawMeter(c: Offset, unit: Float, fraction: Float, tint: Color) {
    val start = c - Offset(.323f, .041f) * unit
    drawRoundRect(SpaceInk, start, Size(.646f * unit, .097f * unit), CornerRadius(unit * .04f))
    drawRoundRect(tint, start + Offset(.021f, .020f) * unit,
        Size(.604f * unit * fraction.coerceIn(0f, 1f), .057f * unit), CornerRadius(unit * .025f))
}

private class BeaconAssembly(var layout: Map<Int, Int>) {
    val progress = Animatable(1f)
    var cell by mutableStateOf(-1)
}

@Composable
private fun rememberAssembly(g: BeaconGame, controls: OrbitControls): BeaconAssembly {
    val b = g.battle
    val layout = buildMap {
        for (cell in b.blocks.keys) put(cell, -1)
        for ((cell, tower) in b.towers) put(cell, tower.level)
    }
    val fx = remember(g) { BeaconAssembly(layout) }
    LaunchedEffect(fx, layout, controls.paused, g.sale) {
        if (controls.paused || g.sale) return@LaunchedEffect
        val before = fx.layout
        fx.layout = layout
        fx.cell = (before.keys + layout.keys).firstOrNull { before[it] != layout[it] } ?: -1
        if (fx.cell < 0) {
            if (fx.progress.value < 1f) fx.progress.snapTo(1f)
        } else {
            fx.progress.snapTo(0f)
            fx.progress.animateTo(1f, tween(410))
        }
    }
    return fx
}

private fun DrawScope.paintPieces(g: BeaconGame, assembly: BeaconAssembly) {
    val b = g.battle
    val grid = BeaconGrid(this)
    val u = grid.u
    val card = g.card
    val end = grid.cell(g.map.end)
    val danger = b.enemies.any { it.remaining < 1.18f }
    val flap = if (b.live) sin(b.clock * (if (danger) .74f else .30f)) else 0f
    drawCircle(if (danger) Color(0x66FF533E) else firefly.copy(.27f), (.47f + .041f * flap) * u, end)
    beaconSprite(end, .482f * u) { lamp(flap, danger) }
    val selectedTower = g.tower
    val radius = selectedTower?.reach ?: card?.reach
    val selected = selectedTower?.cell ?: g.preview
    if (radius != null && selected != null) {
        val delta = Offset(grid.w * radius, grid.h * radius)
        val start = grid.cell(selected) - delta
        val area = Size(delta.x * 2f, delta.y * 2f)
        drawOval(Color(0x3988FFFF), start, area)
        drawOval(Color(0xFFEEFFFB), start, area, style = Stroke(.031f * u))
    }
    for (i in 0 until BEACON_SIZE) {
        if (i in g.map.path) continue
        val c = grid.cell(i)
        val ore = b.blocks[i]
        val t = b.towers[i]
        if (i == selected || i == b.markedCell) {
            drawCircle(SpaceInk, u * .454f, c, style = Stroke(u * .09f))
            drawCircle(StarGold, u * .454f, c, style = Stroke(u * .058f))
        }
        when {
            ore != null -> {
                beaconSprite(c, .41f * u) { obstacle(ore.kind, 1f - ore.hp.toFloat() / ore.kind.hp) }
                if (ore.hp != ore.kind.hp || b.markedCell == i) {
                    drawMeter(c - Offset(0f, u * .353f), u, ore.hp.toFloat() / ore.kind.hp, StarGold)
                }
            }
            t != null -> {
                val recoil = ((t.cooldown - t.interval + 4) / 4f).coerceIn(0f, 1f)
                // The game computes heading in cells, while the artwork uses
                // screen pixels. Track the same target between shots, then lock
                // the barrel to the actual impact direction during recoil.
                val target = if (recoil > 0f) null else {
                    b.markedCell?.let { beaconPoints[it] }?.takeIf(t::covers) ?: b.target(t)?.point
                }
                val dir = if (target != null) grid.point(target) - c else
                    Offset(cos(t.heading) * grid.w, sin(t.heading) * grid.h)
                val angle = atan2(dir.y, dir.x)
                val built = if (i == assembly.cell) assembly.progress.value else 1f
                beaconSprite(c, .443f * u) {
                    tower(t.kind, t.level, angle, recoil, (b.clock % 78) * .08055f, built)
                }
            }
        }
        if (i == assembly.cell && assembly.progress.value < 1f) {
            val time = assembly.progress.value
            val arc = sin(time * 3.14159f)
            for (k in -1..1) {
                val at = c + Offset(k * .275f * (1f + time), -(.49f - .13f * k * k) * arc) * u
                beaconSprite(at, .119f * u * arc) {
                    if (t == null) crystal(0f, 0f, 1f) else star(0f, 0f, 1f)
                }
            }
        }
    }
    if (b.live && b.spawned < b.script.size) {
        val gate = grid.cell(g.map.roads[b.nextLane].cells.first())
        val blink = .43f + .04f * sin(b.clock * .377f)
        drawCircle(StarGold, blink * u, gate, style = Stroke(.03f * u))
    }
    for (enemy in b.enemies) {
        val c = grid.point(enemy.point)
        val r = u * when (enemy.kind) {
            BeaconFoe.CHIEF -> .455f
            BeaconFoe.DROP -> .235f
            else -> .344f
        }
        if (enemy.id == b.markedId) {
            drawCircle(SpaceInk, r * 1.013f, c, style = Stroke(.087f * u))
            drawCircle(StarGold, r * 1.013f, c, style = Stroke(.054f * u))
        }
        if (enemy.slow > 0) drawCircle(Color(0xBBACF6FF), r * 1.06f, c)
        val pace = when {
            enemy.slow > 0 -> .34f
            enemy.rushing -> .96f
            enemy.kind == BeaconFoe.RUNNER -> .77f
            enemy.kind == BeaconFoe.CHIEF -> .34f
            else -> .52f
        }
        beaconSprite(c, r) {
            monster(enemy.kind, sin(enemy.age * pace + enemy.id), enemy.flash > 1, enemy.rushing)
            if (enemy.healed > 0) {
                val y = -.26f - .074f * (8 - enemy.healed)
                line(Color(0xFF94FF86), .45f, y, .85f, y, .112f)
                line(Color(0xFF94FF86), .65f, y - .2f, .65f, y + .2f, .112f)
            }
        }
        val y = maxOf(.087f * u, c.y - r * .99f)
        drawMeter(Offset(c.x, y), minOf(u, r * 3f), enemy.hp.toFloat() / enemy.maxHp,
            if (enemy.healed > 0) Color(0xFFAAFF96) else if (enemy.kind == BeaconFoe.CHIEF) StarGold else Color(0xFFFF8666))
    }
    for (beam in b.beams) {
        val a = grid.point(beam.from)
        val z = grid.point(beam.to)
        val progress = (6 - beam.ticks) / 5f
        val c = beam.kind.tint
        val alpha = (1.15f - progress).coerceIn(0f, 1f)
        if (beam.kind == BeaconKind.FORK) {
            val mid = (a + z) * .5f + Offset(.13f, -.174f + .061f * sin(beam.ticks * 2.64f)) * u
            drawLine(c.copy(alpha), a, mid, u * .084f, StrokeCap.Round)
            drawLine(c.copy(alpha), mid, z, u * .084f, StrokeCap.Round)
            drawLine(Color.White.copy(alpha), a, mid, u * .03f)
            drawLine(Color.White.copy(alpha), mid, z, u * .03f)
        } else if (beam.kind == BeaconKind.RAY) {
            drawLine(c.copy(alpha * .38f), a, z, u * .196f, StrokeCap.Round)
            drawLine(c.copy(alpha), a, z, u * .105f, StrokeCap.Round)
            drawLine(Color.White.copy(alpha), a, z, u * .059f)
        } else {
            // Hits resolve on this tick. Show contact now, then retract the
            // trail instead of letting a projectile arrive at an empty tile.
            val trail = a + (z - a) * (progress - .2f)
            drawLine(c.copy(alpha = 1.15f - progress), trail, z, u * .081f, StrokeCap.Round)
            drawCircle(SpaceInk, u * .094f, z)
            drawCircle(c, u * .069f, z)
        }
        when (beam.kind) {
            BeaconKind.BOMB -> {
                drawCircle(c.copy(alpha = (1f - progress) * .43f), u * progress, z)
                drawCircle(c.copy(alpha), u * progress, z, style = Stroke(.031f * u))
                for (i in 0..5) {
                    val dir = Offset(cos(1.047f * i), sin(1.047f * i))
                    drawLine(firefly.copy(alpha), z + dir * (.73f * u * progress), z + dir * (u * progress),
                        .043f * u, StrokeCap.Round)
                }
            }
            BeaconKind.WIND -> beaconSprite(z, u * .372f) {
                for (i in 0..2) arc(c.copy(alpha), 0f, 0f, 1f, .87f, progress * 221f + i * 120f, 87f, .117f)
            }
            BeaconKind.ICE -> beaconSprite(z, u * .31f * progress) {
                for (i in 0..2) {
                    val x = cos(1.047f * i)
                    val y = sin(1.047f * i)
                    line(Color.White.copy(alpha), x, y, -x, -y, .17f)
                }
            }
            else -> drawCircle(Color.White.copy(alpha), u * progress * .201f, z, style = Stroke(.037f * u))
        }
    }
}

@Composable
internal fun BeaconField(g: BeaconGame, controls: OrbitControls, modifier: Modifier) {
    BoxWithConstraints(modifier.clip(RoundedCornerShape(15.dp)).background(beaconShadow)) {
        val width = maxOf(maxWidth, 48.dp * BEACON_W)
        val height = maxOf(maxHeight, 48.dp * BEACON_H)
        val map = g.map
        val frame = rememberUpdatedState(controls)
        val assembly = rememberAssembly(g, controls)
        val sites = remember(g, g.battle.blocks.keys.toSet(), g.battle.towers.keys.toSet()) {
            (0 until BEACON_SIZE).filter { it !in map.path && it !in g.battle.blocks && it !in g.battle.towers }
        }
        val card = g.card
        val lit: Set<Int> = remember(sites, card) {
            if (card == null) emptySet() else sites.filterTo(mutableSetOf()) { g.canPlace(card, it) }
        }
        Box(Modifier.horizontalScroll(rememberScrollState(), enabled = width > maxWidth)
            .verticalScroll(rememberScrollState(), enabled = height > maxHeight).size(width, height)) {
            Canvas(Modifier.fillMaxSize().graphicsLayer()) { paintGround(map) }
            Canvas(Modifier.fillMaxSize().graphicsLayer()) { paintSites(sites, lit, card != null) }
            Canvas(Modifier.fillMaxSize()) {
                // A mutable board is updated in the ViewModel. Subscribe to its frame in the draw phase.
                @Suppress("UNUSED_VARIABLE") val current = frame.value
                paintPieces(g, assembly)
            }
            for (i in 0 until BEACON_SIZE) {
                val tower = g.battle.towers[i]
                val ore = g.battle.blocks[i]
                val enemy = if (i in map.path) g.enemyOn(i) else null
                val desc = when {
                    tower != null -> "${tower.kind.title}塔，${tower.level} 星"
                    ore != null -> "${ore.kind.title}，清除得 ${ore.kind.loot} 晶石"
                    enemy != null -> "${enemy.kind.title}，点按集火"
                    i == map.end -> "灯笼"
                    i in map.path -> if (map.roads.any { it.cells.first() == i }) "入口" else "道路"
                    g.card?.let { g.canPlace(it, i) } == true -> "可建${g.card?.title}"
                    else -> "空位"
                }
                val active = i == g.towerCell || i == g.preview || i == g.battle.markedCell ||
                    enemy != null && enemy.id == g.battle.markedId
                val interact = i !in map.path || enemy != null || g.card != null
                val tile = Modifier.offset(width / BEACON_W * (i % BEACON_W), height / BEACON_H * (i / BEACON_W))
                    .size(width / BEACON_W, height / BEACON_H).semantics {
                        contentDescription = "${i / BEACON_W + 1} 行 ${i % BEACON_W + 1} 列，$desc"
                        this.selected = active
                    }
                Box(if (interact) tile.clickable(role = Role.Button, enabled = !g.sale) {
                    controls.change { g.tap(i) }
                } else tile)
            }
        }
    }
}
