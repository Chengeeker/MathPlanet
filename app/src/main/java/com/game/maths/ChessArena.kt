package com.game.maths

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** A board cell has a stable id in the model irrespective of display size.
 * The foe's front is at the left edge of its half. */
internal fun chessIndex(row: Int, column: Int): Int =
    row * 2 + if (column < 2) column else 9 - column

private val walnut = Color(0xFF522E20)
private val ivory = Color(0xFFFFE9B9)
private val brass = Color(0xFFFFCF70)

// Highlight the squares that receive the current ground bonus, even when occupied.
private fun ChessGround.inlay(slot: Int): Color? = when (this) {
    ChessGround.EMBERS -> if (chessRow(slot) == 1) Color(0xFFFF7037) else null
    ChessGround.VINES -> if (chessFront(slot)) Color(0xFF70D27F) else null
    ChessGround.BROOK -> if (chessRow(slot) != 1) Color(0xFF59D9EA) else null
    ChessGround.RIDGE -> if (!chessFront(slot)) Color(0xFFBBA7FF) else null
    ChessGround.ECLIPSE -> Color(0xFF9375BE)
    ChessGround.BELL -> Color(0xFFFFD336)
    else -> null
}

internal class ChessGrid(val size: Size) {
    val w = size.width / 4
    val h = size.height / 3
    val unit = minOf(w, h)
    val spine = minOf(w * .15f, h * .24f)
    fun x(slot: Int) = when {
        slot < 6 && chessFront(slot) -> w * 1.5f - spine / 2
        slot < 6 -> w * .5f
        chessFront(slot) -> w * 2.5f + spine / 2
        else -> w * 3.5f
    }
    fun at(slot: Int) = Offset(x(slot), h * (chessRow(slot) + .5f))
    fun corner(slot: Int) = at(slot) - Offset(width(slot), h) / 2f
    fun width(slot: Int) = w - if (chessFront(slot)) spine else 0f

    // The recessed brass spine stays outside both armies’ touch targets.
    fun bounds(slot: Int): IntRect {
        val start = corner(slot)
        return IntRect(start.x.roundToInt(), start.y.roundToInt(),
            (start.x + width(slot)).roundToInt(), (start.y + h).roundToInt())
    }
}

// The grain, inlays and hinges are stationary. Rasterize them once per size/field
// so the GPU never needs to tessellate dozens of tiny stroked curves during play.
private fun chessWoodLayer(field: ChessGround) = Modifier.drawWithCache {
    val target = IntSize(size.width.roundToInt(), size.height.roundToInt())
    if (target.width <= 0 || target.height <= 0) return@drawWithCache onDrawBehind {}
    val scale = minOf(1f, 2048f / maxOf(target.width, target.height))
    val w = (target.width * scale).roundToInt().coerceAtLeast(1)
    val h = (target.height * scale).roundToInt().coerceAtLeast(1)
    val board = ImageBitmap(w, h)
    CanvasDrawScope().draw(this, layoutDirection, androidx.compose.ui.graphics.Canvas(board),
        Size(w.toFloat(), h.toFloat())) { chessBoardWood(field) }
    onDrawBehind { drawImage(board, dstSize = target) }
}

private fun DrawScope.chessBoardWood(field: ChessGround) {
    val grid = ChessGrid(size)
    val u = grid.unit
    val joint = .023f * u
    val r = CornerRadius(u * .072f)
    drawRect(Brush.verticalGradient(listOf(Color(0xFFAD6B38), walnut, Color(0xFF86452B))))
    val grain = Path()
    for (row in 0..2) for (col in 0..3) {
        val slot = chessIndex(row, col)
        val pale = (row + col) % 2 == 0
        val left = grid.corner(slot) + Offset(joint, joint)
        val tile = Size(grid.width(slot) - joint * 2, grid.h - joint * 3)
        val light = if (pale) Color(0xFFFFE9B6) else Color(0xFFE5A25C)
        val honey = if (pale) Color(0xFFF3CC8B) else Color(0xFFC67C41)
        // A dark lip, bevel and a few short flowing grain marks, cut from alternating woods.
        drawRoundRect(walnut, left + Offset(0f, joint * 1.48f), tile, r)
        drawRoundRect(Brush.verticalGradient(listOf(light, honey), left.y, left.y + tile.height), left, tile, r)
        val shine = Offset(joint * .53f, joint * .53f)
        drawRoundRect(ivory.copy(if (pale) .78f else .50f), left + shine,
            Size(tile.width - joint * 1.06f, tile.height - joint * 1.06f), r, style = Stroke(joint * .84f))
        for (i in 0..3) {
            val x = left.x + tile.width * (.075f + (slot * 11 + i * 7) % 5 * .084f)
            val y = left.y + tile.height * (.14f + .235f * i)
            val w = tile.width * (.28f + (slot + i * 2) % 4 * .077f)
            val d = (if (i % 2 == 0) 1 else -1) * .055f * u
            grain.reset()
            grain.moveTo(x, y)
            grain.cubicTo(x + w * .38f, y + d, x + w * .55f, y - d, x + w, y)
            drawPath(grain, (if (i % 2 == 0) walnut else ivory).copy(if (i % 2 == 0) .08f else .24f),
                style = Stroke(.013f * u, cap = StrokeCap.Round))
        }
        field.inlay(slot)?.let { tint ->
            val inset = Offset(.034f, .034f) * u
            val box = Size(tile.width - inset.x * 2, tile.height - inset.y * 2)
            drawRoundRect(tint.copy(.18f), left + inset, box, r)
            drawRoundRect(walnut.copy(.67f), left + inset, box, r, style = Stroke(.041f * u))
            drawRoundRect(tint, left + inset, box, r, style = Stroke(.024f * u))
        }
    }
    // A folding game board: the brass pins are decoration, never another column.
    val b = grid.spine
    val x = center.x
    drawRect(Brush.horizontalGradient(listOf(walnut, Color(0xFF96532E), walnut,
        Color(0xFF824629), walnut), x - b, x + b), Offset(x - b, 0f), Size(2 * b, size.height))
    for (s in listOf(-1f, 1f)) {
        val top = Offset(x + s * b * .73f, 0f)
        drawLine(brass.copy(.85f), top, top + Offset(0f, size.height), b * .084f)
    }
    drawLine(Color(0xFF341D19), Offset(x, 0f), Offset(x, size.height), b * .16f)
    for (row in 0..2) {
        val pivot = Offset(x, grid.h * (row + .5f))
        for (i in -1..1) {
            val pos = pivot + Offset(-.36f, i * .67f - .30f) * b
            drawRoundRect(walnut, pos - Offset(.08f, .04f) * b, Size(.88f * b, .75f * b), CornerRadius(.15f * b))
            drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFFB16B2D), ivory, brass, Color(0xFFAD6421)),
                pos.x, pos.x + .72f * b), pos, Size(.72f * b, .61f * b), CornerRadius(.1f * b))
        }
    }
    for (row in 1..2) {
        val pin = Offset(x, grid.h * row)
        drawCircle(walnut, .57f * b, pin)
        drawCircle(brass, .44f * b, pin)
        drawCircle(ivory, .31f * b, pin - Offset(.03f, .07f) * b)
        drawLine(walnut, pin - Offset(.18f, .18f) * b, pin + Offset(.18f, .18f) * b, .105f * b, StrokeCap.Round)
    }
    drawRoundRect(walnut, cornerRadius = CornerRadius(.08f * u), style = Stroke(.052f * u))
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

/** Only successful placements animate. The first snapshot may be a restored game.
 * Updating another cell, opening a modal or starting combat cancels the short local effect. */
private class ChessLanding(var previous: List<ChessPiece?>) {
    val phase = Animatable(1f)
    var slots = emptySet<Int>()
    var merged = -1
    var absorbed = emptyList<Int>()

    suspend fun show(next: List<ChessPiece?>, visible: Boolean) {
        val old = previous
        previous = next
        phase.snapTo(1f)
        if (!visible || old == next) return
        slots = next.indices.filter { next[it] != null && next[it] != old[it] }.toSet()
        if (slots.isEmpty()) return
        // Swapping a 1-star piece with a 2-star of the same species must not mimic a promotion.
        val target = slots.singleOrNull()
        merged = target?.takeIf { i ->
            val piece = checkNotNull(next[i])
            piece.beast == old[i]?.beast && piece.stars > (old[i]?.stars ?: 0)
        } ?: -1
        absorbed = if (merged < 0) emptyList() else old.indices.filter { old[it] != null && next[it] == null }
        phase.snapTo(0f)
        phase.animateTo(1f, tween(if (merged >= 0) 760 else 420, easing = LinearEasing))
    }
}

private fun DrawScope.chessStar(p: Offset, radius: Float, glow: Float = 1f) {
    val star = Path()
    for (i in 0..9) {
        val r = if (i % 2 == 0) radius else .51f * radius
        val angle = (i * 36f - 90f) * PI / 180f
        val x = p.x + cos(angle).toFloat() * r
        val y = p.y + sin(angle).toFloat() * r
        if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
    }
    star.close()
    drawPath(star, walnut.copy(glow), style = Stroke(radius * .39f))
    drawPath(star, StarGold.copy(glow))
    drawCircle(ivory.copy(glow), radius * .21f, p - Offset(.10f, .15f) * radius)
}

private fun DrawScope.chessField(scene: ChessScene, entry: ChessLanding) {
    val grid = ChessGrid(size)
    val u = grid.unit
    val t = scene.tick.toFloat() / ChessFight.IMPACT
    val beat = scene.beat
    val lunge = if (beat != null && t < 1) sin(t * t * PI).toFloat() else 0f
    val gather = if (beat != null && t < .4f) sin(t * 2.5 * PI).toFloat() else 0f
    val impact = if (beat != null && t >= 1) (1 - (t - 1) * 1.25f).coerceAtLeast(0f) else 0f
    val ink = SpaceInk
    val phase = if (scene.fighting) 1f else entry.phase.value
    if (phase < .50f && entry.merged >= 0) {
        val f = phase * 2f
        val goal = grid.at(entry.merged)
        for (from in entry.absorbed) {
            val start = grid.at(from)
            val jump = .25f * u * sin(PI * f).toFloat()
            val spark = start + (goal - start) * f - Offset(0f, jump)
            drawLine(ivory.copy(.8f), spark, spark - (goal - start) * minOf(.13f, f), .048f * u, StrokeCap.Round)
            chessStar(spark, .124f * u)
        }
    }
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
                val c = if (land) SpaceInk else walnut.copy(.60f)
                if (land) {
                    drawCircle(walnut, .229f * u, anchor)
                    drawCircle(StarGold, .205f * u, anchor)
                } else {
                    val socket = .185f * u
                    drawCircle(ivory.copy(.52f), socket, anchor + Offset(0f, .015f * u))
                    drawCircle(walnut.copy(.16f), socket, anchor)
                    drawCircle(walnut.copy(.22f), socket, anchor, style = Stroke(.012f * u))
                }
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
        val newPiece = phase < 1f && i in entry.slots
        val rise = if (newPiece) sin(phase * PI).toFloat() else 0f
        val drift = Offset(side * (.11f * lunge - .045f * gather - .06f * recoil),
            -.09f * lunge + .035f * gather + .045f * recoil - .09f * rise) * u
        val center = anchor + drift - Offset(0f, .035f * u)
        drawChessStand(anchor, u, if (ally) Color(0xFF21867B) else Color(0xFFB64537))
        val d = if (piece.beast.royal) .91f else if (piece.stars > 1) .85f else .78f
        drawChessBeast(piece.beast, center, u * d, !ally, maxOf(lunge, rise), recoil)
        if (newPiece && phase >= .50f) {
            val f = (phase - .5f) * 2f
            if (i == entry.merged) {
                for (ray in 0..6) {
                    val angle = (ray * 45 - 225) * PI / 180
                    val offset = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                    chessStar(anchor + offset * ((.29f + f * .22f) * u), (.082f - f * .037f) * u, 1f - f)
                }
            } else {
                val r = (.17f + f * .26f) * u
                drawOval(ivory.copy(1f - f), anchor + Offset(-r, .29f * u - .3f * r),
                    Size(2f * r, .60f * r), style = Stroke(.038f * u))
            }
        }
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
                val stud = anchor + Offset((n - (piece.stars - 1) * .5f) * .172f, .34f) * u
                chessStar(stud, u * (.072f + rise * .026f))
            }
        }
    }
    if (beat != null && scene.tick in 3 until ChessFight.IMPACT) {
        val f = (scene.tick - 2f) / (ChessFight.IMPACT - 2)
        for ((number, hit) in beat.strikes.withIndex()) {
            val a = grid.at(hit.from)
            val b = grid.at(hit.to)
            val beast = checkNotNull(scene.preview.pieces[hit.from]).beast
            val tone = if (hit.healing) Color(0xFFA5FF92) else beast.clan.tint
            if (hit.from == hit.to) {
                drawCircle(tone.copy(.8f), (.15f + f * .22f) * u, a, style = Stroke(.04f * u))
            } else {
                // The squirrel's second acorn follows a shallower arc, so both shots can be seen.
                val second = beast == ChessBeast.SQUIRREL && (0 until number).any {
                    beat.strikes[it].from == hit.from && beat.strikes[it].to == hit.to
                }
                val lift = if (second) .07f else .28f
                val jump = Offset(0f, -lift * u * sin(f * PI).toFloat())
                val head = a + (b - a) * f + jump
                val tail = head - (b - a) * .1f
                drawLine(ink.copy(.43f), head, tail, u * .084f, StrokeCap.Round)
                drawLine(tone, head, tail, u * .05f, StrokeCap.Round)
                when {
                    hit.healing -> {
                        for (v in listOf(Offset(.073f, 0f), Offset(0f, .073f))) {
                            drawLine(walnut, head - v * u, head + v * u, u * .072f, StrokeCap.Round)
                            drawLine(tone, head - v * u, head + v * u, u * .041f, StrokeCap.Round)
                        }
                    }
                    beast == ChessBeast.SQUIRREL -> {
                        drawCircle(walnut, .080f * u, head)
                        drawCircle(Color(0xFFEF993E), .058f * u, head)
                        val cap = head - Offset(0f, .041f * u)
                        drawLine(walnut, cap - Offset(.063f * u, 0f), cap + Offset(.063f * u, 0f),
                            .055f * u, StrokeCap.Round)
                        drawCircle(ivory, .017f * u, head + Offset(-.02f, .017f) * u)
                    }
                    beast == ChessBeast.CAT || beast == ChessBeast.FOX -> chessStar(head, .089f * u)
                    else -> {
                        drawCircle(ink, .071f * u, head)
                        drawCircle(tone, .056f * u, head)
                        drawCircle(Color.White, .031f * u, head)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChessArena(
    game: ChessGame, controls: OrbitControls, modifier: Modifier, covered: Boolean, inspect: (ChessPiece) -> Unit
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
    val party = game.party
    val landing = remember(game) { ChessLanding(party) }
    val visible = game.planning && !controls.paused && !covered
    LaunchedEffect(landing, party, visible) { landing.show(party, visible) }
    val wood = remember(ground) { chessWoodLayer(ground) }
    Box(modifier.clip(RoundedCornerShape(13.dp)).then(wood)) {
        Canvas(Modifier.matchParentSize()) { chessField(scene, landing) }
        val wave = game.wave
        val stock = game.stock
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
