package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.sin

private data class BeaconPalette(val top: Color, val bottom: Color, val road: Color, val rim: Color)

private fun palette(zone: BeaconRegion): BeaconPalette = when (zone) {
    BeaconRegion.MEADOW -> BeaconPalette(Color(0xFF92D773), Color(0xFF4BA879), Color(0xFFF7CC88), Color(0xFFB1815B))
    BeaconRegion.SHORE -> BeaconPalette(Color(0xFF70E0E0), Color(0xFF448EC2), Color(0xFFFFE0A1), Color(0xFFB77353))
    BeaconRegion.CANYON -> BeaconPalette(Color(0xFFF0BE70), Color(0xFFB56554), Color(0xFFF7DCB4), Color(0xFF874F4D))
    BeaconRegion.AURORA -> BeaconPalette(Color(0xFF7E88D8), Color(0xFF3E518D), Color(0xFFA9EDFC), Color(0xFF41567C))
}

private class BeaconGrid(val canvas: DrawScope) {
    val w = canvas.size.width / BEACON_W
    val h = canvas.size.height / BEACON_H
    val u = minOf(w, h)
    fun point(p: BeaconPoint) = Offset(p.x * w, p.y * h)
    fun cell(index: Int) = point(beaconPoints[index])
}

private fun DrawScope.paintGround(map: BeaconStage) {
    val grid = BeaconGrid(this)
    val style = palette(map.region)
    val u = grid.u
    drawRect(Brush.verticalGradient(listOf(style.top, style.bottom)))
    for (cell in 0 until BEACON_SIZE) {
        val c = grid.cell(cell)
        if ((cell / BEACON_W + cell % BEACON_W) % 2 == 0) {
            drawRect(Color.White.copy(.055f), c - Offset(.5f * grid.w, .5f * grid.h), Size(grid.w, grid.h))
        }
        val corner = c + Offset((if (cell % 2 == 0) -.37f else .33f) * grid.w, .331f * grid.h)
        when (map.region) {
            BeaconRegion.MEADOW -> {
                for (i in -1..1) drawLine(Color(0xFF33845F), corner, corner + Offset(i * .062f * u, -.095f * u),
                    u * .034f, StrokeCap.Round)
                if (cell % 3 == 0) drawCircle(Color(0xFFFFE490), .041f * u, corner - Offset(0f, u * .107f))
            }
            BeaconRegion.SHORE -> repeat(2) { i ->
                val start = corner - Offset((i * .064f + .036f) * u, i * .068f * u)
                drawLine(Color.White.copy(.52f), start, start + Offset(.17f * u, 0f), .024f * u, StrokeCap.Round)
            }
            BeaconRegion.CANYON -> {
                drawRoundRect(style.rim.copy(.42f), corner, Size(u * .126f, u * .074f), CornerRadius(u * .03f))
                drawRoundRect(style.rim.copy(.42f), corner - Offset(.102f, .088f) * u,
                    Size(u * .152f, u * .072f), CornerRadius(u * .03f))
            }
            BeaconRegion.AURORA -> for (delta in listOf(Offset(.067f, 0f), Offset(0f, .076f))) {
                drawLine(Color.White.copy(.77f), corner - delta * u, corner + delta * u, .021f * u, StrokeCap.Round)
            }
        }
    }
    // Draw the complete route outline first, leaving merged lanes free of internal seams.
    for (layer in 0..2) {
        for (road in map.roads) {
            for (index in 1..road.cells.lastIndex) {
                val start = grid.cell(road.cells[index - 1])
                val end = grid.cell(road.cells[index])
                if (layer < 2) {
                    drawLine(if (layer == 0) style.rim else style.road, start, end,
                        (if (layer == 0) .81f else .691f) * u, StrokeCap.Round)
                } else {
                    val mid = (start + end) * .5f
                    val arrow = (end - start) * .080f
                    val wing = Offset(-arrow.y, arrow.x) * .94f
                    for (i in -1..1 step 2) drawLine(style.rim.copy(.78f), mid + arrow * .62f,
                        mid - arrow * .54f + wing * i.toFloat(), u * .052f, StrokeCap.Round)
                }
            }
        }
    }
    for (road in map.roads) beaconSprite(grid.cell(road.cells.first()), .491f * u) { gate() }
    val lampPosition = grid.cell(map.end)
    drawCircle(StarGold.copy(.42f), .496f * u, lampPosition)
    beaconSprite(lampPosition, .492f * u) { lamp() }
}

private fun DrawScope.drawMeter(c: Offset, unit: Float, fraction: Float, tint: Color) {
    val start = c - Offset(.323f, .041f) * unit
    drawRoundRect(SpaceInk, start, Size(.646f * unit, .097f * unit), CornerRadius(unit * .04f))
    drawRoundRect(tint, start + Offset(.021f, .020f) * unit,
        Size(.604f * unit * fraction.coerceIn(0f, 1f), .057f * unit), CornerRadius(unit * .025f))
}

private fun DrawScope.paintPieces(g: BeaconGame) {
    val b = g.battle
    val grid = BeaconGrid(this)
    val u = grid.u
    val card = g.card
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
                beaconSprite(c, .409f * u) { obstacle(ore.kind) }
                if (ore.hp != ore.kind.hp || b.markedCell == i) {
                    drawMeter(c - Offset(0f, u * .353f), u, ore.hp.toFloat() / ore.kind.hp, StarGold)
                }
            }
            t != null -> {
                val recoil = ((t.cooldown - t.interval + 4) / 4f).coerceIn(0f, 1f)
                beaconSprite(c, .443f * u) {
                    tower(t.kind, t.level, t.heading, recoil, (b.clock % 78) * .08055f)
                }
            }
            else -> {
                val valid = card != null && g.canPlace(card, i)
                val pad = if (valid) StarGold else SpaceInk.copy(.27f)
                drawCircle(pad, .282f * u, c)
                drawCircle(if (valid) SpaceInk else Color.White.copy(.58f), .28f * u, c,
                    style = Stroke(.033f * u))
                val color = if (valid) SpaceInk else Color.White.copy(.77f)
                for (axis in listOf(Offset(.109f, 0f), Offset(0f, .109f))) drawLine(color,
                    c - axis * u, c + axis * u, u * .05f, StrokeCap.Round)
                // A selected empty pad is only a range preview. Keep the plus
                // visible until the tower has actually been paid for.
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
        beaconSprite(c, r) {
            monster(enemy.kind, sin(enemy.age * .52f), enemy.flash > 1, enemy.rushing)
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
        if (beam.kind == BeaconKind.FORK) {
            val mid = (a + z) * .5f + Offset(.13f, -.174f) * u
            drawLine(c, a, mid, u * .084f, StrokeCap.Round)
            drawLine(c, mid, z, u * .084f, StrokeCap.Round)
            drawLine(Color.White, a, mid, u * .03f)
            drawLine(Color.White, mid, z, u * .03f)
        } else if (beam.kind == BeaconKind.RAY) {
            drawLine(c, a, z, u * .11f, StrokeCap.Round)
            drawLine(Color.White, a, z, u * .059f)
        } else {
            // Hits resolve on this tick. Show contact now, then retract the
            // trail instead of letting a projectile arrive at an empty tile.
            val trail = a + (z - a) * (progress - .2f)
            drawLine(c.copy(alpha = 1.15f - progress), trail, z, u * .081f, StrokeCap.Round)
            drawCircle(SpaceInk, u * .094f, z)
            drawCircle(c, u * .069f, z)
        }
        if (beam.kind == BeaconKind.BOMB) {
            drawCircle(c.copy(alpha = (1f - progress) * .43f), u * progress, z)
            drawCircle(c, u * progress, z, style = Stroke(.031f * u))
        } else drawCircle(Color.White.copy(.77f), u * progress * .201f, z, style = Stroke(.037f * u))
    }
}

@Composable
internal fun BeaconField(g: BeaconGame, controls: OrbitControls, modifier: Modifier) {
    BoxWithConstraints(modifier.clip(RoundedCornerShape(15.dp)).background(SpaceInk)) {
        val width = maxOf(maxWidth, 48.dp * BEACON_W)
        val height = maxOf(maxHeight, 48.dp * BEACON_H)
        val map = g.map
        val frame = rememberUpdatedState(controls)
        Box(Modifier.horizontalScroll(rememberScrollState(), enabled = width > maxWidth)
            .verticalScroll(rememberScrollState(), enabled = height > maxHeight).size(width, height)) {
            Canvas(Modifier.fillMaxSize().graphicsLayer()) { paintGround(map) }
            Canvas(Modifier.fillMaxSize()) {
                // A mutable board is updated in the ViewModel. Subscribe to its frame in the draw phase.
                @Suppress("UNUSED_VARIABLE") val current = frame.value
                paintPieces(g)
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
