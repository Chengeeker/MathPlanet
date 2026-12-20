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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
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
    val landings: Set<Int>, val purchasing: Boolean, val available: Boolean, val lastRound: Boolean
) {
    val beat = if (fighting) preview.rounds[ticks / ChessFight.TICKS] else null
    val tick = ticks % ChessFight.TICKS
    val hp = when {
        beat == null -> preview.health
        tick < ChessFight.IMPACT -> beat.before
        else -> beat.after
    }
}

/** Capture the previous committed layout, never a stale animation frame. On reload both
 * layouts are the same. The piece identities let a swap keep its original star rank. */
private class ChessLanding(val old: List<ChessPiece?>, next: List<ChessPiece?>) {
    val slots = next.indices.filter { next[it] != null && next[it] != old[it] }
    val merged = slots.singleOrNull()?.takeIf { i ->
        val piece = checkNotNull(next[i])
        piece.beast == old[i]?.beast && piece.stars > (old[i]?.stars ?: 0)
    } ?: -1
    val absorbed = if (merged < 0) emptyList() else old.indices.filter { old[it] != null && next[it] == null }
    val moved = IntArray(next.size) { i ->
        if (i in slots) old.indexOfFirst { it === next[i] } else -1
    }
    val duration = when {
        slots.isEmpty() -> 0
        merged >= 0 -> 720
        else -> 380
    }
}

internal class ChessPrevious<T>(var value: T)

/** Finite, view-only animation. Preserve the exact paused frame and resume only the
 * remaining duration. Replacing the key cancels the old motion on the same frame. */
@Composable
internal fun chessProgress(key: Any, duration: Int, paused: Boolean): Animatable<Float, androidx.compose.animation.core.AnimationVector1D> {
    val progress = remember(key) { Animatable(if (duration > 0) 0f else 1f) }
    LaunchedEffect(progress, paused) {
        if (!paused && progress.value < 1f) {
            val left = (duration * (1f - progress.value)).roundToInt().coerceAtLeast(1)
            progress.animateTo(1f, tween(left, easing = LinearEasing))
        }
    }
    return progress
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

private fun DrawScope.chessPromotion(grid: ChessGrid, entry: ChessLanding, phase: Float) {
    if (phase >= .42f || entry.merged < 0) return
    val f = chessEase(phase, .03f, .42f)
    val u = grid.unit
    val goal = grid.at(entry.merged)
    for (from in entry.absorbed) {
        val piece = checkNotNull(entry.old[from])
        val start = grid.at(from)
        val jump = .19f * u * sin(PI * f).toFloat()
        val spark = start + (goal - start) * f - Offset(0f, jump)
        val keep = 1f - chessEase(phase, .04f, .31f)
        if (keep > 0f) {
            drawChessStand(start, u * keep, Color(0xFF21867B), piece.stars)
            drawChessBeast(piece.beast, spark - Offset(0f, .035f * u), u * piece.diameter * keep,
                motion = ChessPose(load = 1f - keep, action = f))
        }
        if (phase > .07f) {
            drawLine(ivory.copy(.82f), spark, spark - (goal - start) * minOf(.13f, f), .048f * u, StrokeCap.Round)
            chessStar(spark, (.075f + .059f * (1f - keep)) * u)
        }
    }
}

private fun DrawScope.chessBurst(at: Offset, u: Float, side: Float, elapsed: Float, tint: Color) {
    val f = (elapsed * .24f).coerceIn(0f, 1f)
    if (f >= 1f) return
    val alpha = 1f - f * f
    // Short strokes break outwards from the point of contact. Eyes remain readable.
    for (ray in -2..2) {
        val angle = ray * .74f
        val v = Offset(side * cos(angle), sin(angle)) * u
        val a = at + v * (.027f + .19f * f)
        val b = at + v * (.14f + .14f * f)
        drawLine(walnut.copy(.74f * alpha), a, b, .05f * u * alpha, StrokeCap.Round)
        drawLine(tint.copy(alpha), a, b, .031f * u * alpha, StrokeCap.Round)
    }
    chessStar(at, u * (.089f - .046f * f), alpha)
}

private fun DrawScope.chessCross(at: Offset, r: Float, alpha: Float = 1f) {
    for (axis in 0..1) {
        val v = if (axis == 0) Offset(r, 0f) else Offset(0f, r)
        drawLine(Color(0xFF285442).copy(alpha), at - v, at + v, .93f * r, StrokeCap.Round)
        drawLine(Color(0xFFA0FF94).copy(alpha), at - v, at + v, .54f * r, StrokeCap.Round)
    }
}

private fun DrawScope.chessFlight(
    grid: ChessGrid, exchange: ChessExchange, pieces: List<ChessPiece?>, tick: Float
) {
    if (tick < ChessExchange.RELEASE || tick >= ChessFight.IMPACT) return
    val u = grid.unit
    val hits = exchange.beat.strikes
    for ((number, hit) in hits.withIndex()) {
        if (hit.reflected || hit.from == hit.to || exchange.touches(hit.from, hit.to)) continue
        val source = checkNotNull(pieces[hit.from])
        val beast = source.beast
        val second = beast == ChessBeast.SQUIRREL && (0 until number).any {
            hits[it].from == hit.from && hits[it].to == hit.to
        }
        val release = ChessExchange.RELEASE + if (second) .84f else 0f
        if (tick < release) continue
        val f = ((tick - release) / (ChessFight.IMPACT - release)).coerceIn(0f, 1f)
        val from = exchange.launch(grid, hit, release)
        val to = if (hit.healing) grid.at(hit.to) - Offset(0f, .27f * u) else exchange.impact(grid, hit.to)
        val tint = if (hit.healing) Color(0xFFA0FF94) else beast.clan.tint
        // Outgoing and returning shots pass on different sides. In a double throw
        // the second nut travels low and fast, the first one high and wide.
        val lift = when {
            second -> if (hit.from < 6) -.094f else .103f
            beast == ChessBeast.SQUIRREL -> if (hit.from < 6) .397f else .306f
            hit.healing -> .28f
            hit.from < 6 -> .25f
            else -> -.15f
        }
        fun path(t: Float): Offset {
            val point = from + (to - from) * t - Offset(0f, lift * u * sin(t * 3.141593f))
            return Offset(point.x, point.y.coerceIn(.09f * u, size.height - .09f * u))
        }
        val head = path(f)
        val tail = path((f - .11f).coerceAtLeast(0f))
        drawLine(walnut.copy(.51f), head, tail, u * .076f, StrokeCap.Round)
        drawLine(tint, head, tail, u * .05f, StrokeCap.Round)
        if (hit.healing) {
            chessCross(head, u * .074f)
            continue
        }
        val side = if (hit.from < 6) 1f else -1f
        when (beast) {
            ChessBeast.SQUIRREL -> chessNut(head, source.diameter * .09f * u, 330f * f * side)
            ChessBeast.CAT -> chessStar(head, .092f * u)
            else -> chessMissile(beast, head, u, side, f)
        }
    }
}

private fun DrawScope.chessField(
    scene: ChessScene, entry: ChessLanding, phase: Float, exchange: ChessExchange?, tick: Float,
    finish: Float
) {
    val grid = ChessGrid(size)
    val u = grid.unit
    val beat = scene.beat
    val elapsed = tick - ChessFight.IMPACT
    val ink = SpaceInk
    chessPromotion(grid, entry, phase)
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
        val side = if (ally) 1f else -1f
        val dying = exchange?.dying?.get(i) == true
        if (hp <= 0 && !dying) continue
        val vanish = if (dying) chessEase(tick, ChessFight.FALL.toFloat(), ChessFight.TICKS - .7f) else 0f
        val newPiece = phase < 1f && i in entry.slots
        val merging = newPiece && i == entry.merged
        val prior = if (merging && phase < .42f) entry.old[i] else null
        val shown = prior ?: piece
        var pedestal = anchor
        var span = 1f - vanish
        var rise = 0f
        val pose: ChessPose
        val at: Offset
        if (exchange != null) {
            val salute = if (finish > 0f && hp > 0) sin(3.141593f * finish / 6f).coerceAtLeast(0f) else 0f
            pose = if (salute > 0f) ChessPose(action = salute, wing = salute) else exchange.pose(i, tick)
            val body = exchange.center(grid, i, tick, pose)
            val foot = anchor + Offset(0f, .285f * u)
            at = body + (foot - body) * vanish
            pedestal += Offset(0f, .285f * u * vanish)
        } else if (newPiece) {
            val from = entry.moved[i]
            val shift = chessEase(phase, 0f, .62f)
            val lift = if (from < 0) 0f else sin(shift * 3.141593f)
            if (from >= 0) {
                val source = grid.at(from)
                // Opposite side-steps let each piece keep its identity during a swap.
                val delta = anchor - source
                val axis = Offset(delta.y, -delta.x) / maxOf(u, delta.getDistance())
                pedestal = source + delta * shift + axis * (.18f * u * lift)
            }
            val spring = if (merging) .42f else if (from >= 0) .62f else 0f
            val end = if (merging) .72f else if (from >= 0) .78f else .40f
            rise = chessEase(phase, spring, end) * (1f - chessEase(phase, end, 1f))
            val crouch = if (merging) chessEase(phase, .12f, .40f) * (1f - rise)
            else if (from >= 0) chessEase(phase, .5f, .61f) * (1f - chessEase(phase, .61f, .89f))
            else 1f - chessEase(phase, .05f, .4f)
            val load = if (merging) crouch * (1f - chessEase(phase, .43f, .7f)) else crouch
            span = if (merging) 1f + rise * .05f else if (from >= 0) 1f - .2f * lift else 1f - load * .14f
            val y = pedestal.y - u * (.035f + .10f * lift + .082f * rise - .036f * load)
            at = Offset(pedestal.x, maxOf(y, .5f * shown.diameter * span * u))
            pose = ChessPose(load, maxOf(lift, rise), wing = rise)
        } else {
            at = anchor - Offset(0f, .035f * u)
            pose = ChessPose()
        }
        if (span > .01f) {
            drawChessStand(pedestal, u * span, if (ally) Color(0xFF21867B) else Color(0xFFB64537), shown.stars)
            drawChessBeast(shown.beast, at, u * shown.diameter * span, !ally, motion = pose)
        }
        if (newPiece) {
            val spring = if (merging) .42f else if (entry.moved[i] >= 0) .62f else 0f
            val f = chessEase(phase, spring, 1f)
            if (merging && phase >= spring) {
                for (ray in 0..6) {
                    val angle = (ray * 45 - 225) * PI / 180
                    val offset = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                    chessStar(anchor + offset * ((.29f + f * .20f) * u), (.082f - f * .037f) * u, 1f - f)
                }
            } else if (!merging && phase >= spring) {
                val r = (.18f + f * .28f) * u
                drawOval(ivory.copy(1f - f), anchor + Offset(-r, .29f * u - .3f * r),
                    Size(2f * r, .60f * r), style = Stroke(.038f * u))
            }
        }
        if (beat != null && exchange != null) {
            if (vanish < 1f) {
                val left = anchor + Offset(-.34f, .32f) * u
                val corner = CornerRadius(.04f * u)
                val start = left + Offset(.018f, .017f) * u
                val health = scene.preview.health[i].toFloat()
                val chip = if (elapsed >= 0f) (beat.before[i] - hp).coerceAtLeast(0) *
                    (1f - chessEase(elapsed, .7f, 5.1f)) else 0f
                drawRoundRect(ink.copy(1f - vanish), left, Size(.68f * u, .073f * u), corner)
                if (chip > 0f) drawRoundRect(StarGold.copy(1f - vanish), start,
                    Size(.644f * u * (hp + chip) / health, .039f * u), corner)
                val color = if (ally) Color(0xFF65FEDD) else Color(0xFFFF9384)
                if (hp > 0) drawRoundRect(color, start, Size(.644f * u * hp / health, .039f * u), corner)
                if (beat.chilled[i] && elapsed >= 0f && !dying) {
                    drawCircle(Color(0xFFCBFBFF), u * .078f, anchor + Offset(-.32f * side, -.24f) * u,
                        style = Stroke(.037f * u))
                }
            }
            if (elapsed >= 0f && elapsed < 6f && exchange.healed[i]) {
                chessCross(anchor + Offset(-.31f * side, .07f - .056f * elapsed) * u, .081f * u,
                    1f - chessEase(elapsed, 3f, 6f))
            }
            if (dying && tick >= ChessFight.FALL) {
                val duration = ChessFight.TICKS - ChessFight.FALL + if (scene.lastRound) 6 else 0
                val spread = ((tick - ChessFight.FALL) / duration).coerceIn(0f, 1f)
                for (ray in -1..1) {
                    val p = anchor + Offset(ray * (.13f + spread * .22f), .03f - spread * .35f + .07f * ray * ray) * u
                    chessStar(p, u * (.069f - spread * .028f), 1f - spread)
                }
            }
        } else if (!piece.beast.royal) {
            for (n in 0 until shown.stars) {
                val stud = pedestal + Offset((n - (shown.stars - 1) * .5f) * .172f, .34f) * u * span
                chessStar(stud, u * (.072f + rise * .026f) * span)
            }
        }
    }
    if (exchange != null) {
        chessFlight(grid, exchange, scene.preview.pieces, tick)
        if (elapsed >= 0f && elapsed < 4.2f) {
            for (i in scene.preview.pieces.indices) {
                if (exchange.beat.before[i] == 0 || !exchange.struck(i)) continue
                val at = exchange.impact(grid, i)
                if (exchange.reflected[i]) {
                    val pulse = chessEase(elapsed, 0f, 4.2f)
                    drawCircle(Color(0xFF85FBF8).copy(1f - pulse), u * (.08f + .20f * pulse), at,
                        style = Stroke(.035f * u))
                }
                chessBurst(at, u, if (i < 6) 1f else -1f, elapsed, ivory)
            }
        }
    }
}

@Composable
internal fun ChessArena(
    game: ChessGame, controls: OrbitControls, modifier: Modifier, covered: Boolean, inspect: (ChessPiece) -> Unit
) {
    // A new immutable scene drives draw invalidation even though the engine is mutable.
    val preview = game.visibleFight ?: remember(game, game.party, game.wave, game.charms, game.ground) {
        ChessFight(game.party + game.enemy, game.ground, game.charms)
    }
    val hot = when {
        game.stock >= 0 -> game.party.indices.filter { game.canPlace(it) }.toSet()
        game.origin >= 0 -> game.party.indices.filter { it != game.origin }.toSet()
        else -> emptySet()
    }
    val closing = game.result != OrbitResult.PLAYING
    val lastRound = game.visibleFight != null && game.visibleTicks / ChessFight.TICKS == preview.rounds.lastIndex &&
        (if (preview.won) game.wave == game.route.waves.size else game.rescued)
    val scene = ChessScene(preview, game.visibleFight != null, game.visibleTicks, game.origin, hot, game.stock >= 0,
        game.planning && (game.deployed < game.capacity || game.origin >= 0), lastRound)
    val ground = game.ground
    val party = game.party
    val previous = remember(game) { ChessPrevious(party) }
    val landing = remember(game, party, game.planning) {
        ChessLanding(if (game.planning) previous.value else party, party)
    }
    SideEffect { previous.value = party }
    val phase = chessProgress(landing, landing.duration, controls.paused || covered)
    val exchange = remember(scene.beat) { scene.beat?.let { ChessExchange(preview, it) } }
    val fast = game.fast
    val wood = remember(ground) { chessWoodLayer(ground) }
    Box(modifier.clip(RoundedCornerShape(13.dp)).then(wood)) {
        Canvas(Modifier.matchParentSize()) {
            val finish = if (closing) controls.finishTicks() else 0f
            val tick = when {
                exchange == null -> 0f
                closing -> ChessFight.TICKS + finish
                else -> chessFrame(scene.ticks, fast, controls.frameFraction())
            }
            chessField(scene, landing, phase.value, exchange, tick, finish)
        }
        val wave = game.wave
        val stock = game.stock
        val shelves = game.shelves
        val coins = game.coins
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
                            game.shelves !== shelves || game.coins != coins ||
                            game.origin != scene.origin || game.party !== party) return@clickable
                        if (slot < 6) controls.change { game.tap(slot) }
                        else if (unit != null) inspect(unit)
                    }
                // Cancel a held placement if its price or destination changes.
                key(wave, stock, scene.origin, party, shelves, coins) {
                    Box(Modifier.semantics {
                        contentDescription = title
                        selected = scene.origin == slot
                    }.then(touch))
                }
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
