package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** A board cell has a stable id in the model irrespective of display size.
 * The foe's front is at the left edge of its half. */
internal fun chessIndex(row: Int, column: Int): Int =
    row * 2 + if (column < 2) column else 9 - column

private data class ArenaPalette(val turf: Color, val edge: Color, val river: Color, val accent: Color)

private fun chessTerrain(field: ChessGround) = when (field) {
    ChessGround.EMBERS -> ArenaPalette(Color(0xFFFFBB76), Color(0xFFC06342), Color(0xFFFF6A36), Color(0xFFFFDB63))
    ChessGround.VINES -> ArenaPalette(Color(0xFFAAD974), Color(0xFF438465), Color(0xFF338C9D), Color(0xFF98F1C9))
    ChessGround.BROOK -> ArenaPalette(Color(0xFF8ADFC4), Color(0xFF347782), Color(0xFF2588C0), Color(0xFFA6FDF9))
    ChessGround.RIDGE -> ArenaPalette(Color(0xFFBEB9E8), Color(0xFF675C95), Color(0xFF699ED5), Color(0xFFDEF9FF))
    ChessGround.ECLIPSE -> ArenaPalette(Color(0xFF68659B), Color(0xFF34365D), Color(0xFF424792), Color(0xFFE6CBFF))
    ChessGround.BELL -> ArenaPalette(Color(0xFFF7D08A), Color(0xFFAC7048), Color(0xFF277C91), Color(0xFFFFE66B))
    else -> ArenaPalette(Color(0xFFBDE89B), Color(0xFF519271), Color(0xFF48B6C7), Color(0xFFDCFFE9))
}

internal class ChessGrid(val size: Size) {
    val w = size.width / 4
    val h = size.height / 3
    val unit = minOf(w, h)
    val water = minOf(w * .15f, h * .24f)
    fun x(slot: Int) = when {
        slot < 6 && chessFront(slot) -> w * 1.5f - water / 2
        slot < 6 -> w * .5f
        chessFront(slot) -> w * 2.5f + water / 2
        else -> w * 3.5f
    }
    fun at(slot: Int) = Offset(x(slot), h * (chessRow(slot) + .5f))
    fun corner(slot: Int) = at(slot) - Offset(width(slot), h) / 2f
    fun width(slot: Int) = w - if (chessFront(slot)) water else 0f

    // Drawing and interactive cells share the same banks. Neither team owns the bridges.
    fun bounds(slot: Int): IntRect {
        val start = corner(slot)
        return IntRect(start.x.roundToInt(), start.y.roundToInt(),
            (start.x + width(slot)).roundToInt(), (start.y + h).roundToInt())
    }
}

private fun DrawScope.chessBank(field: ChessGround) {
    val grid = ChessGrid(size)
    val p = chessTerrain(field)
    val u = grid.unit
    val gap = u * .035f
    val radius = CornerRadius(u * .12f)
    val river = grid.water
    val white = Color.White.copy(.44f)
    drawRect(p.edge)
    drawRect(Brush.verticalGradient(listOf(p.river, p.river.copy(alpha = .68f), p.river)),
        Offset(center.x - river, 0f), Size(2 * river, size.height))
    for (j in 0..11) {
        val left = grid.corner(j) + Offset(gap, gap)
        val tile = Size(grid.width(j) - gap * 2, grid.h - gap * 2.5f)
        val base = p.turf
        val terrain = when {
            field == ChessGround.EMBERS && chessRow(j) == 1 -> p.accent
            field == ChessGround.RIDGE && !chessFront(j) -> p.accent
            field == ChessGround.BROOK && chessRow(j) != 1 -> p.accent.copy(alpha = .72f)
            else -> base
        }
        drawRoundRect(terrain, left, tile, radius)
        if ((chessRow(j) + j) % 2 == 0) {
            drawRoundRect(p.edge.copy(.13f), left, tile, radius)
        }
        val side = if (j < 6) Color(0xFF246AAB) else Color(0xFFC6514A)
        drawRoundRect(white, left + Offset(gap, gap), Size(tile.width - 2 * gap, tile.height - 2 * gap),
            radius, style = Stroke(gap * .65f))
        // Little flowers, inlaid team-colour flags and board corners.
        val flag = left + Offset(if (j < 6) 0f else tile.width - gap * 1.2f, tile.height * .28f)
        drawRoundRect(side, flag, Size(gap * 1.2f, tile.height * .44f), CornerRadius(gap))
        val flower = left + Offset(tile.width * .14f, tile.height * .76f)
        drawLine(p.edge, flower, flower - Offset(gap, gap * 1.7f), gap, StrokeCap.Round)
        drawLine(p.edge, flower, flower + Offset(gap * 1.2f, -gap), gap, StrokeCap.Round)
        drawCircle(if (j % 3 == 0) StarGold else white, gap, flower - Offset(0f, gap * 2.1f))
        drawCircle(white, gap * .7f, left + Offset(tile.width * .82f, tile.height * .19f))
        val grass = p.edge.copy(.34f)
        val sprig = left + Offset(tile.width * (.73f + j % 3 * .04f), tile.height * .80f)
        drawLine(grass, sprig, sprig - Offset(.023f, .042f) * u, .017f * u, StrokeCap.Round)
        drawLine(grass, sprig, sprig + Offset(.035f, -.061f) * u, .017f * u, StrokeCap.Round)
        if (j % 2 == 0) drawOval(white.copy(.30f), left + Offset(tile.width * .17f, tile.height * .16f),
            Size(.092f * u, .035f * u))
    }
    for (j in 0..19) {
        val start = Offset(center.x + ((j * 13 % 7) - 3) * river * .2f, size.height * ((j + .5f) / 20f))
        drawLine(p.accent, start, start + Offset(river * .36f, 0f), gap * .58f, StrokeCap.Round)
    }
    for (i in 0..2) {
        val mid = Offset(center.x, grid.h * (i + .5f))
        val plank = Size(river * 2f, gap * 2.1f)
        for (j in -1..1) {
            val pos = mid + Offset(-plank.width / 2, j * gap * 2.15f - gap)
            drawRoundRect(Color(0xFF845731), pos, plank, CornerRadius(gap * .5f))
            drawRoundRect(if (j == 0) Color(0xFFFFDA9D) else Color(0xFFF0B471),
                pos + Offset(gap * .3f, gap * .2f), Size(plank.width - gap * .6f, gap * 1.45f),
                CornerRadius(gap * .45f))
        }
    }
}

private data class ChessScene(
    val preview: ChessFight, val fighting: Boolean, val ticks: Int, val origin: Int,
    val landings: Set<Int>, val purchasing: Boolean, val available: Boolean
) {
    val beat = if (fighting) preview.rounds[ticks / ChessFight.TICKS] else null
    val tick = ticks % ChessFight.TICKS
    val hp = when {
        beat == null -> preview.health
        tick < ChessFight.IMPACT -> beat.before
        else -> beat.after
    }
}

private fun DrawScope.chessField(scene: ChessScene) {
    val grid = ChessGrid(size)
    val u = grid.unit
    val t = scene.tick.toFloat() / ChessFight.IMPACT
    val beat = scene.beat
    val lunge = if (beat != null && t < 1) sin(t * PI).toFloat() else 0f
    val impact = if (beat != null && t >= 1) (1 - (t - 1) * 1.25f).coerceAtLeast(0f) else 0f
    val ink = SpaceInk
    for (i in scene.preview.pieces.indices) {
        val piece = scene.preview.pieces[i]
        val ally = i < 6
        val anchor = grid.at(i)
        val selected = i == scene.origin
        val land = i in scene.landings
        if (selected || land) {
            val padding = .051f * u
            val left = grid.corner(i) + Offset(padding, padding)
            val area = Size(grid.width(i) - 2f * padding, grid.h - 2f * padding)
            val corner = CornerRadius(.1f * u)
            drawRoundRect(StarGold.copy(.32f), left, area, corner)
            drawRoundRect(ink, left, area, corner, style = Stroke(.064f * u))
            drawRoundRect(if (selected) Color.White else StarGold, left, area, corner, style = Stroke(.038f * u))
        }
        if (piece == null) {
            if (ally && scene.available && (!scene.purchasing || land)) {
                val c = if (land) SpaceInk else SpaceInk.copy(.39f)
                if (land) drawCircle(StarGold, .22f * u, anchor)
                val arm = if (land) .115f * u else .086f * u
                for (delta in listOf(Offset(arm, 0f), Offset(0f, arm))) {
                    drawLine(c, anchor - delta, anchor + delta, arm * .45f, StrokeCap.Round)
                }
            }
            continue
        }
        val hp = scene.hp[i]
        val hit = beat != null && beat.after[i] < beat.before[i]
        if (hp <= 0) {
            if (hit && impact > 0f) {
                drawCircle(Color.White.copy(impact), u * (.12f + .22f * (1 - impact)),
                    anchor, style = Stroke(u * .07f * impact))
            }
            continue
        }
        val side = if (ally) 1f else -1f
        val recoil = if (hit) impact else 0f
        val drift = Offset(side * (.11f * lunge - .06f * recoil), -.09f * lunge + .045f * recoil) * u
        val center = anchor + drift - Offset(0f, .035f * u)
        drawOval(ink.copy(.21f), anchor + Offset(-.34f, .235f) * u, Size(u * .68f, u * .145f))
        val d = if (piece.beast.royal) .96f else if (piece.stars > 1) .89f else .80f
        drawChessBeast(piece.beast, center, u * d, !ally, lunge)
        if (scene.fighting) {
            val bar = Size(.68f * u, .073f * u)
            val start = anchor + Offset(-.34f, .32f) * u
            val corner = CornerRadius(.04f * u)
            drawRoundRect(ink, start, bar, corner)
            val ratio = hp.toFloat() / scene.preview.health[i]
            val color = if (ally) Color(0xFF65FEDD) else Color(0xFFFF9384)
            drawRoundRect(color, start + Offset(.018f, .017f) * u,
                Size(.644f * u * ratio, .039f * u), corner)
            if (beat != null && beat.chilled[i] && t >= 1) {
                drawCircle(Color(0xFFCBFBFF), u * .09f, anchor + Offset(-.33f, -.24f) * u,
                    style = Stroke(.05f * u))
            }
            if (recoil > 0f) {
                val ray = anchor + Offset(.10f * side, -.08f) * u
                drawCircle(Color.White.copy(recoil * .72f), (.07f + .09f * recoil) * u, ray)
                drawCircle(StarGold.copy(recoil), (.12f + .24f * (1 - recoil)) * u, ray,
                    style = Stroke(.045f * u))
            }
        } else if (!piece.beast.royal) {
            for (n in 0 until piece.stars) {
                val stud = anchor + Offset((n - (piece.stars - 1) * .5f) * .16f, .34f) * u
                drawCircle(ink, u * .078f, stud)
                drawCircle(StarGold, u * .055f, stud)
                drawCircle(Color.White, u * .02f, stud - Offset(.01f, .014f) * u)
            }
        }
    }
    if (beat != null && scene.tick in 3 until ChessFight.IMPACT) {
        val f = (scene.tick - 2f) / (ChessFight.IMPACT - 2)
        for (hit in beat.strikes) {
            val a = grid.at(hit.from)
            val b = grid.at(hit.to)
            val tone = if (hit.healing) Color(0xFFA5FF92)
            else checkNotNull(scene.preview.pieces[hit.from]).beast.clan.tint
            if (hit.from == hit.to) {
                drawCircle(tone.copy(.8f), (.15f + f * .22f) * u, a, style = Stroke(.04f * u))
            } else {
                val jump = Offset(0f, -.28f * u * sin(f * PI).toFloat())
                val head = a + (b - a) * f + jump
                drawLine(ink.copy(.39f), head, head - (b - a) * .10f, u * .084f, StrokeCap.Round)
                drawLine(tone, head, head - (b - a) * .10f, u * .05f, StrokeCap.Round)
                drawCircle(ink, .071f * u, head)
                drawCircle(tone, .056f * u, head)
                drawCircle(Color.White, .031f * u, head)
            }
        }
    }
}

@Composable
internal fun ChessArena(
    game: ChessGame, controls: OrbitControls, modifier: Modifier, inspect: (ChessPiece) -> Unit
) {
    // A new immutable scene drives draw invalidation even though the engine is mutable.
    val preview = game.fight ?: remember(game, game.party, game.wave, game.charms, game.ground) {
        ChessFight(game.party + game.enemy, game.ground, game.charms)
    }
    val hot = when {
        game.stock >= 0 -> game.party.indices.filter { game.canPlace(it) }.toSet()
        game.origin >= 0 -> game.party.indices.filter { it != game.origin }.toSet()
        else -> emptySet()
    }
    val scene = ChessScene(preview, game.running, game.ticks, game.origin, hot, game.stock >= 0,
        game.planning && (game.deployed < game.capacity || game.origin >= 0))
    val ground = game.ground
    Box(modifier.clip(RoundedCornerShape(13.dp))) {
        Canvas(Modifier.matchParentSize()) { chessBank(ground) }
        Canvas(Modifier.matchParentSize()) { chessField(scene) }
        val wave = game.wave
        val stock = game.stock
        val party = game.party
        Layout(modifier = Modifier.matchParentSize(), content = {
            repeat(12) { index ->
                val row = index / 4
                val col = index % 4
                val slot = chessIndex(row, col)
                val unit = scene.preview.pieces[slot]
                val title = buildString {
                    append(if (slot < 6) "我方" else "对手")
                    append("第 ${row + 1} 行")
                    append(if (chessFront(slot)) "前排" else "后排")
                    append(unit?.name ?: "空位")
                    if (slot in scene.landings) append("，可放置")
                    if (scene.fighting && unit != null) append("，生命 ${scene.hp[slot]}")
                }
                val touch = if (!game.planning || controls.paused || slot >= 6 && unit == null) Modifier
                    else Modifier.clickable(role = Role.Button,
                        onClickLabel = if (slot < 6) "操作棋位" else "查看能力") {
                        if (!game.planning || game.wave != wave || game.stock != stock ||
                            game.origin != scene.origin || game.party !== party) return@clickable
                        if (slot < 6) controls.change { game.tap(slot) }
                        else if (unit != null) inspect(unit)
                    }
                Box(Modifier.semantics {
                    contentDescription = title
                    selected = scene.origin == slot
                }.then(touch))
            }
        }) { measurables, constraints ->
            val grid = ChessGrid(Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()))
            val cells = measurables.mapIndexed { index, tile ->
                val rect = grid.bounds(chessIndex(index / 4, index % 4))
                rect to tile.measure(Constraints.fixed(rect.width, rect.height))
            }
            layout(constraints.maxWidth, constraints.maxHeight) {
                cells.forEach { (rect, tile) -> tile.place(rect.left, rect.top) }
            }
        }
    }
}
