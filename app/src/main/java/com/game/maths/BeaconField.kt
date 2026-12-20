package com.game.maths

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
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
    // All distances in combat are measured in cells. A circle in board space
    // projects to an ellipse when the field stretches to fit a wide display.
    fun ring(center: Offset, radius: Float, edge: Color, stroke: Float, fill: Color? = null) {
        if (radius <= 0f) return
        val half = Offset(w, h) * radius
        val start = center - half
        val area = Size(half.x * 2f, half.y * 2f)
        if (fill != null) canvas.drawOval(fill, start, area)
        canvas.drawOval(edge, start, area, style = Stroke(stroke))
    }
    fun position(p: BeaconPathPose) = Offset(p.x * w, p.y * h)
    fun angle(t: BeaconTower, b: BeaconCombat, sub: Float): Float {
        val a = t.barrel.bearing(b, t, sub)
        return atan2(sin(a) * h, cos(a) * w)
    }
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
        val exit = grid.cell(road.cells[1]) - point
        beaconSprite(point, .484f * u) { gate(exit / exit.getDistance()) }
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
                val a = point + (from - point) * BEACON_BEND
                val z = point + (to - point) * BEACON_BEND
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

/** A plus needs a tower that can reach the road. Blue pluses preview range
 * before the player earns enough crystals. */
private fun DrawScope.paintSites(sites: List<Int>, lit: Set<Int>, choosing: Boolean, funded: Boolean) {
    val grid = BeaconGrid(this)
    for (index in sites) {
        val c = grid.cell(index)
        val preview = index in lit && !funded
        val active = index in lit && funded
        if (active) beaconGlow(c, grid.u * .475f, firefly.copy(.66f))
        beaconSprite(c, grid.u * .333f) {
            val rim = when {
                active -> gold
                preview -> Color(0xFF8BB9D1)
                choosing -> Color(0xFF706C84)
                else -> Color(0xFFBDA585)
            }
            val plate = if (active) Color(0xFFFFE37B) else Color(0xFF394259)
            val mark = when {
                active -> beaconShadow
                preview -> Color(0xFFCBEAFF)
                choosing -> Color(0xFF8D849E)
                else -> Color(0xFFFFF4C9)
            }
            oval(beaconShadow.copy(.43f), 0f, .60f, 1.06f, .38f)
            poly(Color(0xFF453443), -.93f, -.37f, -.51f, -.77f, .51f, -.77f,
                .93f, -.37f, .93f, .41f, .49f, .841f, -.49f, .841f, -.93f, .41f, edge = .098f)
            poly(rim, -.93f, -.38f, -.54f, -.824f, .54f, -.824f, .93f, -.38f,
                .93f, .24f, .48f, .672f, -.48f, .672f, -.93f, .24f, edge = .068f)
            line(if (active) cream else Color(0xFFEDD8AA), -.47f, -.748f, .47f, -.748f, .058f)
            oval(plate, 0f, -.076f, .741f, .627f, .072f)
            for (i in -1..1 step 2) dot(ink, i * .798f, -.082f, .065f)
            if (!choosing || active || preview) {
                line(mark, 0f, -.433f, 0f, .283f, .172f)
                line(mark, -.375f, -.075f, .375f, -.075f, .172f)
            }
        }
    }
}

private fun DrawScope.drawMeter(c: Offset, unit: Float, fraction: Float, tint: Color, recent: Float = fraction) {
    val start = c - Offset(.323f, .041f) * unit
    drawRoundRect(SpaceInk, start, Size(.646f * unit, .097f * unit), CornerRadius(unit * .04f))
    if (recent > fraction) drawRoundRect(Color(0xFFFFEBB0), start + Offset(.021f, .020f) * unit,
        Size(.604f * unit * recent.coerceIn(0f, 1f), .057f * unit), CornerRadius(unit * .025f))
    drawRoundRect(tint, start + Offset(.021f, .020f) * unit,
        Size(.604f * unit * fraction.coerceIn(0f, 1f), .057f * unit), CornerRadius(unit * .025f))
}

private class BeaconAssembly(var layout: Map<Int, Int>, var lives: Int) {
    val breach = Animatable(1f)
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
    val fx = remember(g) { BeaconAssembly(layout, b.lives) }
    // A breach can end the wave with no shots left. Do not keep combat running for its aftershock.
    LaunchedEffect(fx, b.lives, controls.paused, g.sale, g.guide) {
        if (controls.paused || g.sale || g.guide) return@LaunchedEffect
        if (b.lives < fx.lives) {
            fx.lives = b.lives
            fx.breach.snapTo(0f)
        }
        val left = 1f - fx.breach.value
        if (left > 0f) fx.breach.animateTo(1f, tween((285 * left).toInt().coerceAtLeast(1)))
    }
    LaunchedEffect(fx, layout, controls.paused, g.sale, g.guide) {
        if (controls.paused || g.sale || g.guide) return@LaunchedEffect
        val before = fx.layout
        fx.layout = layout
        val changed = (before.keys + layout.keys).firstOrNull { before[it] != layout[it] }
        if (changed != null) {
            fx.cell = changed
            fx.progress.snapTo(0f)
        }
        val left = 1f - fx.progress.value
        if (left > 0f) fx.progress.animateTo(1f, tween((410 * left).toInt().coerceAtLeast(1)))
    }
    return fx
}

private fun DrawScope.paintPieces(g: BeaconGame, assembly: BeaconAssembly, controls: OrbitControls) {
    val b = g.battle
    val grid = BeaconGrid(this)
    val u = grid.u
    val card = g.card
    val end = grid.cell(g.map.end)
    val sub = controls.frameFraction() * b.frameSteps
    val now = b.clock + sub + controls.finishTicks()
    val shake = 1f - assembly.breach.value
    val danger = b.enemies.any { it.remaining < 1.18f } || shake > 0f || b.lives == 0
    val flap = if (b.live) sin(now * .30f) + (if (danger) .26f * sin(now * .94f) else 0f) else 0f
    drawCircle(if (danger) Color(0x66FF533E) else firefly.copy(.27f), (.47f + .041f * flap) * u, end)
    if (shake > 0f) drawCircle(Color(0xFFFFB060).copy(shake), u * (.80f - .46f * shake), end,
        style = Stroke(.043f * u * shake))
    val lantern = end + Offset(sin(shake * 14f) * .064f, -.068f * sin(shake * 3.14f)) * (shake * u)
    withTransform({ rotate(sin(shake * 12f) * 15f * shake, lantern) }) {
        beaconSprite(lantern, .482f * u) { lamp(flap - shake, danger, if (b.lives == 0) 1f else shake) }
    }
    val selectedTower = g.tower
    val radius = selectedTower?.reach ?: card?.reach
    val selected = selectedTower?.cell ?: g.visiblePreview
    if (radius != null && selected != null) {
        grid.ring(grid.cell(selected), radius, Color(0xFFEEFFFB), .031f * u, Color(0x3988FFFF))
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
                val age = now - t.barrel.shot
                val recoil = beaconRecoil(age)
                val tension = if (t.cooldown in 1..4) beaconEase((4f - t.cooldown + sub) / 4f) else 0f
                val angle = grid.angle(t, b, sub)
                val built = if (i == assembly.cell) assembly.progress.value else 1f
                // Exactly a quarter turn of extra spin. The four blades never reverse on release.
                val spin = (now % 78f) * .08055366f + beaconEase(age / 4f) * 1.5707963f
                beaconSprite(c, .443f * u) { tower(t.kind, t.level, angle, recoil, spin, built, tension) }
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
        val blink = .43f + .04f * sin(now * .377f)
        drawCircle(StarGold, blink * u, gate, style = Stroke(.03f * u))
    }
    // Draw paths under their targets, then the bodies and the small sparks at the contact rim.
    for (shot in b.beams) {
        val elapsed = BEACON_SHOT_LIFE - shot.ticks + sub + controls.finishTicks()
        if (elapsed < BEACON_SHOT_LIFE) paintShot(shot, grid, b, elapsed)
    }
    for ((actor, killed) in b.exits) {
        val elapsed = now - killed
        if (elapsed < BEACON_SHOT_LIFE) paintFoe(actor, grid, b, sub, now, elapsed)
    }
    for (enemy in b.enemies) paintFoe(enemy, grid, b, sub, now)
}

private fun DrawScope.paintFoe(
    enemy: BeaconUnit, grid: BeaconGrid, battle: BeaconCombat, sub: Float, now: Float,
    deathAge: Float = -1f
) {
    val u = grid.u
    val alive = deathAge < 0f
    val split = if (enemy.kind == BeaconFoe.DROP) beaconEase((enemy.age + sub - .6f) / 3.1f) else 1f
    val dying = if (alive) 0f else beaconEase((deathAge - 1.37f) / 3.52f)
    val phase = if (alive) sub / battle.frameSteps else (deathAge / battle.frameSteps).coerceIn(0f, 1f)
    val d = enemy.drawDistance(phase, if (alive) sub else deathAge)
    val p = enemy.road.pose(d)
    val center = grid.position(p)
    val r = u * enemy.kind.radius
    val wound = enemy.contact
    val age = if (wound == null) 9f else now - wound.tick
    val force = beaconFlinch(age)
    val incoming = if (wound == null) Offset.Zero else center - grid.point(wound.from)
    val dir = if (incoming.getDistanceSquared() < .0001f) Offset(1f, 0f) else incoming / incoming.getDistance()
    val at = center + Offset(.109f * dir.x, -.124f * sin(3.14159f * dying)) * (dying * u)
    val scale = r * split * (1f - dying * dying)
    if (alive && enemy.id == battle.markedId) {
        drawCircle(SpaceInk, r * 1.043f, center, style = Stroke(.087f * u))
        drawCircle(StarGold, r * 1.043f, center, style = Stroke(.054f * u))
    }
    if (enemy.slow > 0 && scale > 0f) {
        drawCircle(Color(0x88ACF6FF), scale * .991f, at)
        for (i in -1..1) {
            val pt = at + Offset(i * .639f, .723f - i * i * .105f) * scale
            drawLine(Color(0xFFDDFFFF), pt, pt + Offset(i * .115f, -.282f) * scale, scale * .108f, StrokeCap.Round)
        }
    }
    val sinceHeal = (enemy.age % 40) + sub
    val cast = if (enemy.kind == BeaconFoe.MENDER && enemy.age >= 40) 1f - beaconEase(sinceHeal / 7f) else 0f
    if (cast > 0f) grid.ring(at, BEACON_HEAL_RADIUS * (1f - .8f * cast),
        Color(0xFF66F8A6).copy(.57f * cast), .039f * u)
    beaconSprite(at, scale) {
        val gait = enemy.stride(phase)
        monster(enemy.kind, gait, Offset(p.dx, p.dy), dir, force, enemy.rushing, dying, cast) { foot ->
            enemy.road.ankle(p, d, gait.stride * foot.lead, grid.w / r, grid.h / r)
        }
        if (enemy.healed > 0) {
            val y = -.16f - .091f * (8 - enemy.healed + sub)
            val tint = Color(0xFFADFF94).copy(((enemy.healed - sub) * .38f).coerceIn(0f, 1f))
            line(tint, .55f, y, .95f, y, .125f)
            line(tint, .75f, y - .2f, .75f, y + .2f, .125f)
        }
    }
    if (age >= BEACON_CONTACT && age < 3.8f) {
        val t = (age - BEACON_CONTACT) / (3.8f - BEACON_CONTACT)
        val tangent = Offset(-dir.y, dir.x)
        val point = center - dir * (r * .725f)
        for (i in -1..1) {
            val v = (tangent * i.toFloat() - dir * (if (i == 0) 1f else .264f)) * r
            drawLine(if (i == 0) Color.White else firefly, point + v * (.08f + .57f * t),
                point + v * (.482f + .23f * t), r * .133f * (1f - t), StrokeCap.Round)
        }
    }
    if (!alive) {
        val burst = ((deathAge - 1.36f) / 3.64f).coerceIn(0f, 1f)
        val size = sin(burst * 3.14159f)
        if (size > .01f) for (i in 0..4) {
            val angle = 1.25664f * i + enemy.id
            val part = center + Offset(cos(angle) * (.51f + .87f * burst),
                sin(angle) * (.45f + burst) - 1.01f * size + .37f * burst * burst) * r
            if (i % 2 == 0) beaconSprite(part, r * .174f * size) { star(0f, 0f, 1f) }
            else drawCircle(Color(0xFFFFF7E6).copy(.78f * size), .154f * r * size, part)
        }
        return
    }
    if (split < .73f) return
    val y = maxOf(.083f * u, center.y - r * 1.18f)
    val hp = enemy.hp.toFloat() / enemy.maxHp
    val chip = if (age < 4f && wound != null) {
        hp + (wound.health.toFloat() / enemy.maxHp - hp) * (1f - beaconEase((age - BEACON_CONTACT) / 3.1f))
    } else hp
    val fill = when {
        enemy.healed > 0 -> Color(0xFFAAFF96)
        enemy.kind == BeaconFoe.CHIEF -> StarGold
        else -> Color(0xFFFF8666)
    }
    drawMeter(Offset(center.x, y), minOf(u, r * 3f), hp, fill, chip)
}

private fun DrawScope.paintShot(shot: BeaconBeam, grid: BeaconGrid, b: BeaconCombat, age: Float) {
    val u = grid.u
    val kind = shot.kind
    val tint = kind.tint
    val cell = shot.from.x.toInt() + shot.from.y.toInt() * BEACON_W
    val tower = b.towers[cell]?.takeIf { it.point == shot.from && it.kind == kind }
    val cannon = tower != null && (kind == BeaconKind.ARROW || kind == BeaconKind.BOMB)
    val hub = grid.point(shot.from) - Offset(0f, if (cannon) .103f * .443f else if (tower != null) .062f else 0f) * u
    val target = shot.victim
    val center = if (target == null) grid.point(shot.to) else {
        val pose = target.road.pose(target.drawDistance(age / b.frameSteps, age))
        val mix = 1f - beaconEase((age - BEACON_CONTACT) / 1.5f)
        grid.point(shot.to) * (1f - mix) + grid.position(pose) * mix
    }
    val span = center - hub
    val length = span.getDistance()
    if (length < .01f * u) return
    val dir = span / length
    val cross = Offset(-dir.y, dir.x)
    val start = if (tower != null && cannon) {
        val direction = grid.angle(tower, b, age)
        hub + Offset(cos(direction), sin(direction)) * (beaconBarrelLength(beaconRecoil(age), 0f) * .443f * u)
    } else hub + dir * (if (shot.chain) .18f else .14f) * u
    val edge = ((target?.kind?.radius ?: .32f) * .716f * u).coerceAtMost(length * .31f)
    val end = center - dir * edge
    val time = (age - BEACON_CONTACT) / (BEACON_SHOT_LIFE - BEACON_CONTACT)
    val t = time.coerceIn(0f, 1f)
    val flight = ((age + .092f) / (BEACON_CONTACT + .092f)).coerceIn(0f, 1f)
    val head = start + (end - start) * flight
    val alpha = 1f - beaconEase(t / .70f)
    if (alpha > .001f) when (kind) {
        BeaconKind.FORK -> {
            var first = start
            for (i in 1..5) {
                val s = i * .20f
                val jitter = if (i == 5) 0f else sin(i * 4.195f + age * 2.64f) * .108f * u * flight
                val next = start + (head - start) * s + cross * jitter
                drawLine(tint.copy(alpha), first, next, u * .092f, StrokeCap.Round)
                drawLine(Color.White.copy(alpha), first, next, u * .037f, StrokeCap.Round)
                first = next
            }
        }
        BeaconKind.RAY -> {
            drawLine(tint.copy(alpha * .38f), start, head, u * .206f, StrokeCap.Round)
            drawLine(tint.copy(alpha), start, head, u * .112f, StrokeCap.Round)
            drawLine(Color.White.copy(alpha), start, head, u * .049f)
        }
        BeaconKind.ARROW -> {
            val tail = start + (head - start) * beaconEase((age - .14f) / 1.79f)
            drawLine(SpaceInk.copy(.80f * alpha), tail, head, u * .075f, StrokeCap.Round)
            drawLine(tint.copy(alpha), tail, head, u * .038f, StrokeCap.Round)
            for (i in -1..1 step 2) {
                val fin = head - dir * (.104f * u) + cross * (.059f * i * u)
                drawLine(tint.copy(alpha), head, fin, u * .043f, StrokeCap.Round)
            }
        }
        BeaconKind.BOMB -> {
            val arc = head - Offset(0f, .206f * u * sin(flight * 3.14159f))
            drawCircle(SpaceInk.copy(alpha), .126f * u, arc)
            drawCircle(tint.copy(alpha), .091f * u, arc)
            drawCircle(firefly.copy(alpha), .044f * u, arc - dir * (.041f * u))
        }
        BeaconKind.WIND -> for (i in -1..1) {
            val a = start + (head - start) * t + cross * (u * i * .086f)
            val z = head + cross * (.122f * u * i) - dir * (.12f * u * i * i)
            drawLine(tint.copy(alpha), a, z, .046f * u, StrokeCap.Round)
        }
        BeaconKind.ICE -> {
            val tail = start + (head - start) * beaconEase(age / 2.56f)
            drawLine(tint.copy(alpha), tail, head, .09f * u, StrokeCap.Round)
            drawLine(Color.White.copy(alpha), tail, head, .036f * u, StrokeCap.Round)
            beaconSprite(head, .129f * u * alpha) { star(0f, 0f, 1f, Color.White) }
        }
    }
    if (time < 0f) return
    val fade = 1f - t
    when (kind) {
        BeaconKind.BOMB -> {
            val origin = grid.point(shot.to)
            val cellAtImpact = shot.to.x.toInt() + BEACON_W * shot.to.y.toInt()
            // Salvage only hits the marked object. Do not display a full splash
            // over nearby enemies. Path membership also works for restored beams.
            val radius = if (cellAtImpact in b.map.path) BEACON_BLAST_RADIUS else .38f
            val expansion = radius * (1f - fade * fade)
            grid.ring(origin, expansion, tint.copy(fade), .043f * u, tint.copy(fade * .29f))
            for (i in 0..7) {
                val d = Offset(cos(.7854f * i) * grid.w, sin(.7854f * i) * grid.h) * expansion
                drawLine(firefly.copy(fade), origin + d * .69f, origin + d,
                    .064f * u, StrokeCap.Round)
            }
        }
        BeaconKind.WIND -> beaconSprite(center, u * (.37f + t * .17f)) {
            for (i in 0..2) arc(tint.copy(fade), 0f, 0f, 1f, .84f, t * 231f + i * 120f, 86f, .117f)
        }
        BeaconKind.ICE -> for (i in 0..5) {
            val shard = Offset(cos(1.0472f * i), sin(1.0472f * i)) * u
            drawLine(Color.White.copy(fade), center + shard * (.15f + .21f * t),
                center + shard * (.16f + .38f * t), .047f * u, StrokeCap.Round)
        }
        else -> drawCircle(Color.White.copy(fade), u * t * .188f, end, style = Stroke(.031f * u))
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
            (0 until BEACON_SIZE).filter { g.towerChoices(it).isNotEmpty() }
        }
        val card = g.card
        val funded = card != null && g.battle.crystals >= card.price
        val lit: Set<Int> = remember(sites, card) {
            if (card == null) emptySet() else sites.filterTo(mutableSetOf()) { g.canPlace(card, it) }
        }
        Box(Modifier.horizontalScroll(rememberScrollState(), enabled = width > maxWidth)
            .verticalScroll(rememberScrollState(), enabled = height > maxHeight).size(width, height)) {
            Canvas(Modifier.fillMaxSize().graphicsLayer()) { paintGround(map) }
            Canvas(Modifier.fillMaxSize().graphicsLayer()) { paintSites(sites, lit, card != null, funded) }
            Canvas(Modifier.fillMaxSize()) {
                // A mutable board is updated in the ViewModel. Subscribe to its frame in the draw phase.
                paintPieces(g, assembly, frame.value)
            }
            val focusing = g.battle.live && card == null && !g.sale && !g.guide && !controls.paused
            fun focus(id: Int): Boolean {
                val current = frame.value
                if (current.paused || !g.canFocus(id)) return false
                current.change { g.focus(id) }
                return true
            }
            val preview = g.visiblePreview
            for (i in 0 until BEACON_SIZE) {
                val tower = g.battle.towers[i]
                val ore = g.battle.blocks[i]
                val enemy = if (i in map.path) g.battle.figureAt(i, 0f) else null
                val desc = when {
                    tower != null -> "${tower.kind.title}塔，${tower.level} 星"
                    ore != null -> "${ore.kind.title}，清除得 ${ore.kind.loot} 晶石"
                    enemy != null && focusing -> "${enemy.kind.title}，点按集火"
                    i in map.path && card != null -> "道路，不能建塔"
                    i == map.end -> "灯笼"
                    i in map.path -> if (map.roads.any { it.cells.first() == i }) "入口" else "道路"
                    i in lit -> if (funded) "可建${card?.title}" else "晶石不足，可预览${card?.title}射程"
                    g.towerChoices(i).size < map.towers.size -> g.siteAdvice(i)
                    else -> "空位"
                }
                val active = i == g.towerCell || i == preview || i == g.battle.markedCell ||
                    enemy != null && enemy.id == g.battle.markedId
                val interact = i !in map.path || enemy != null || g.card != null
                val tile = Modifier.offset(width / BEACON_W * (i % BEACON_W), height / BEACON_H * (i / BEACON_W))
                    .size(width / BEACON_W, height / BEACON_H).semantics {
                        contentDescription = "${i / BEACON_W + 1} 行 ${i % BEACON_W + 1} 列，$desc"
                        this.selected = active
                    }
                when {
                    focusing && i in map.path -> Box(tile.pointerInput(g, i) {
                        // Hold the ID at touch-down, including a wind-blown enemy still crossing
                        // a cell boundary. A scroll, a dialog or the actor's death cancels the tap.
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val id = g.battle.figureAt(i, frame.value.frameFraction(), down.position.x / w,
                                down.position.y / h, w, h)?.id ?: return@awaitEachGesture
                            down.consume()
                            val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                            if ((up.position - down.position).getDistance() > viewConfiguration.touchSlop)
                                return@awaitEachGesture
                            up.consume()
                            focus(id)
                        }
                    }.semantics {
                        if (enemy != null) {
                            role = Role.Button
                            onClick { focus(enemy.id) }
                        }
                    })
                    interact -> key(i, card, funded, ore, tower, g.battle.live) {
                        val allowBuild = funded && i in lit
                        Box(tile.clickable(role = Role.Button, enabled = !g.sale) {
                            controls.change { g.tap(i, card, allowBuild) }
                        })
                    }
                    else -> Box(tile)
                }
            }
        }
    }
}
