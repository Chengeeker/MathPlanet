package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

private val night = Color(0xFF17223F)
private val ink = Color(0xFF253453)
private val panel = Color(0xFF304569)
private val gold = Color(0xFFFFC65A)
private val aqua = Color(0xFF8BF0DB)

@Composable
internal fun GardenMap(mode: GardenMode, progress: GardenProgress, previous: String,
                       saves: List<String>,
                       audio: AudioDirector, onBack: () -> Unit, onOpen: (GardenLevel) -> Unit) {
    val levels = remember(mode) { GardenLevels.all.filter { it.mode == mode } }
    val cleared = progress.cleared
    fun open(level: GardenLevel) = GardenLevels.unlocked(level, cleared, BuildConfig.UNLOCK_DEFENSE_CAMPAIGN)
    val recent = saves.firstOrNull { key -> levels.any { it.key == key } }
    val start = levels.firstOrNull { it.key == previous && open(it) }
        ?: levels.firstOrNull { it.key == recent && open(it) }
        ?: levels.firstOrNull { it.key !in cleared && open(it) } ?: levels.first()
    var focus by rememberSaveable(mode) { mutableStateOf(start.key) }
    val preview = levels.firstOrNull { it.key == focus } ?: start
    val canPlay = open(preview)
    val condition = when (mode) {
        GardenMode.MINI -> "再完成一个新挑战即可解锁下一关"
        GardenMode.PUZZLE -> "先通过本路线的上一关"
        GardenMode.SURVIVAL -> if (preview.endless) "完成全部十个有限关卡" else "先完成相同场景的普通关"
    }
    // Keep four rows reachable on short landscape screens without shrinking touch targets.
    val compact = LocalConfiguration.current.screenHeightDp < 420
    val gap = if (compact) 4.dp else 6.dp
    val minWidth = with(LocalDensity.current) { maxOf(134.dp, 11.sp.toDp() * 10 + 24.dp) }
    // A smaller fitted font must not change the height of just one card.
    val titleHeight = with(LocalDensity.current) { 24.sp.toDp() }
    val titleSize = remember { TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 15.sp, stepSize = 0.5.sp) }
    Column(Modifier.fillMaxSize().background(night).padding(horizontal = 10.dp, vertical = if (compact) 5.dp else 10.dp),
        verticalArrangement = Arrangement.spacedBy(gap)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(mode.title, fontSize = 21.sp, color = gold, fontWeight = FontWeight.Black)
            Text("   已通过 ${levels.count { !it.endless && it.key in cleared }}/${levels.count { !it.endless }} 关" +
                if (BuildConfig.UNLOCK_DEFENSE_CAMPAIGN) " · 开发版" else "",
                color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Button(onClick = { audio.tap(); onBack() }, colors = ButtonDefaults.buttonColors(containerColor = panel)) {
                Text("返回模式", color = Color.White)
            }
        }
        val grid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
        LaunchedEffect(mode) { grid.scrollToItem(levels.indexOf(start)) }
        LazyVerticalGrid(GridCells.Adaptive(minWidth), state = grid,
            modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(levels, key = { it.key }) { level ->
                val chosen = preview == level
                val playable = open(level)
                val tint = if (chosen) ink else if (playable) Color.White else Color(0xFFCCD7EC)
                val marker = when {
                    !playable -> "未解锁"
                    level.key in saves -> "可继续"
                    level.endless -> {
                        val best = progress.best(level)
                        val unit = if (mode == GardenMode.PUZZLE) "盘" else "旗"
                        if (best == 0) "挑战第 1 $unit" else "最好 $best $unit"
                    }
                    level.key in cleared -> "✓ 已通关"
                    else -> "可挑战"
                }
                Column(Modifier.clip(RoundedCornerShape(12.dp))
                    .background(if (chosen) gold else if (playable) panel else ink)
                    .semantics { selected = chosen }.clickable(role = Role.Button) { audio.tap(); focus = level.key }
                    .heightIn(min = if (compact) 48.dp else 62.dp)
                    .padding(horizontal = 10.dp, vertical = if (compact) 3.dp else 7.dp),
                    verticalArrangement = Arrangement.Center) {
                    Text("${if (level.endless) "无尽" else level.label} · $marker", color = if (!chosen && playable) aqua else tint, fontSize = 11.sp,
                        lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText(level.title, modifier = Modifier.height(titleHeight).wrapContentHeight(),
                        style = TextStyle(color = tint, fontWeight = FontWeight.Bold),
                        autoSize = titleSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(ink).padding(horizontal = 10.dp, vertical = if (compact) 4.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                val heading = if (mode == GardenMode.SURVIVAL) "${preview.title}（${preview.route}）"
                    else "${preview.title} · ${preview.field.title}"
                Text(heading, color = gold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(if (canPlay) preview.objective else condition, color = Color.White, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Button(enabled = canPlay, onClick = { audio.tap(); onOpen(preview) },
                colors = ButtonDefaults.buttonColors(containerColor = gold, disabledContainerColor = panel)) {
                Text(when {
                    !canPlay -> "未解锁"
                    preview.key in saves -> "继续游戏"
                    else -> "准备挑战"
                }, color = if (canPlay) ink else Color.White,
                    fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
internal fun GardenToolIcon(tool: GardenTool, iconSize: Dp = 25.dp) {
    // Use the same artwork on the setup screen and tool cards, even on older emoji fonts.
    Canvas(Modifier.size(iconSize)) {
        val u = size.minDimension
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        fun line(a: Offset, b: Offset, color: Color = ink, width: Float = .08f) =
            drawLine(color, a, b, width * u, StrokeCap.Round)
        when (tool) {
            GardenTool.BUY -> drawGardenFish(center, .86f * u, 1f, aqua, 0f)
            GardenTool.FEED -> {
                val jar = Color(0xFF3B88A0)
                drawRoundRect(jar, p(.18f, .26f), Size(.64f * u, .64f * u),
                    androidx.compose.ui.geometry.CornerRadius(.14f * u))
                line(p(.23f, .18f), p(.77f, .18f), ink, .16f)
                line(p(.23f, .17f), p(.77f, .17f), gold)
                for (i in 0..2) drawCircle(gold, .08f * u, p(.35f + i * .15f, if (i == 1) .47f else .65f))
            }
            GardenTool.CUP -> {
                for (x in listOf(.26f, .74f)) drawCircle(ink, .15f * u, p(x, .36f), style = Stroke(.07f * u))
                line(p(.5f, .52f), p(.5f, .82f), Color(0xFFB2652F), .13f)
                line(p(.28f, .86f), p(.72f, .86f), ink, .13f)
                drawArc(gold, 0f, 180f, true, p(.19f, -.24f), Size(.62f * u, .9f * u))
                line(p(.2f, .2f), p(.8f, .2f), Color(0xFFFDF3BA))
                gardenStar(p(.5f, .39f), .15f * u, ink)
            }
            GardenTool.SPIN -> {
                line(p(.86f, .55f), p(.9f, .24f))
                drawCircle(Color(0xFFE65C48), .1f * u, p(.9f, .2f))
                drawRoundRect(ink, p(.02f, .29f), Size(.84f * u, .52f * u),
                    androidx.compose.ui.geometry.CornerRadius(.09f * u))
                for (i in 0..2) gardenStar(p(.2f + i * .24f, .55f), .13f * u, gold)
            }
            GardenTool.TRADE, GardenTool.ROTATE -> {
                drawCircle(Color(0xFF36598C), .46f * u, center)
                if (tool == GardenTool.ROTATE) {
                    drawArc(aqua, 10f, 305f, false, p(.23f, .23f), Size(.54f * u, .54f * u),
                        style = Stroke(.08f * u, cap = StrokeCap.Round))
                    line(p(.71f, .32f), p(.69f, .16f), aqua)
                    line(p(.71f, .32f), p(.55f, .34f), aqua)
                } else for (sign in listOf(-1, 1)) {
                    val y = .5f - sign * .14f
                    val tip = p(.5f + sign * .26f, y)
                    line(p(.5f - sign * .26f, y), tip, aqua)
                    for (dy in listOf(-.1f, .1f)) line(tip, p(.5f + sign * .15f, y + dy), aqua)
                }
            }
        }
    }
}

private fun DrawScope.drawGardenFish(c: Offset, r: Float, facing: Float, tint: Color, wag: Float) {
    fun p(x: Float, y: Float) = c + Offset(x * facing * r, y * r)
    for (sign in -1..1 step 2) {
        val tip = p(-.47f, sign * .13f + wag * .04f)
        drawLine(ink, p(-.24f, 0f), tip, r * .19f, StrokeCap.Round)
        drawLine(tint, p(-.24f, 0f), tip, r * .11f, StrokeCap.Round)
    }
    drawOval(ink, c - Offset(.41f * r, .24f * r), Size(.82f * r, .48f * r))
    drawOval(tint, c - Offset(.37f * r, .2f * r), Size(.74f * r, .4f * r))
    drawOval(Color(0x89FFFFFF), c - Offset(.28f * r, -.03f * r), Size(.56f * r, .15f * r))
    drawLine(ink.copy(.6f), p(-.03f, 0f), p(-.17f, .07f + wag * .025f), .07f * r, StrokeCap.Round)
    drawCircle(Color.White, .111f * r, p(.18f, -.05f))
    drawCircle(ink, .072f * r, p(.2f, -.05f))
    drawCircle(Color.White, .022f * r, p(.22f, -.073f))
}

private fun DrawScope.gardenStar(c: Offset, r: Float, tint: Color) {
    val p = Path()
    repeat(10) { i ->
        val a = i * PI / 5 - PI / 2
        val length = if (i % 2 == 0) r else r * .46f
        val x = c.x + cos(a).toFloat() * length
        val y = c.y + sin(a).toFloat() * length
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawPath(p, tint)
    drawPath(p, ink, style = Stroke(r * .1f))
}

internal fun DrawScope.drawGardenBoard(run: GardenRun, game: DefenseEngine, w: Float, h: Float) {
    val r = min(w, h)
    val now = game.elapsedMs
    val arcade = run.arcade
    if (run.reverse) {
        for (row in 0..4) {
            val c = Offset(.4f * w, (row + .5f) * h)
            val start = Offset(6 * w, row * h)
            if (row in run.puzzle!!.captured) {
                drawRect(ink.copy(.38f), start, Size(3 * w, h))
                drawCircle(ink, .28f * r, c)
                val bend = c + Offset(-.04f * r, .11f * r)
                drawLine(aqua, c - Offset(.15f * r, 0f), bend, .07f * r, StrokeCap.Round)
                drawLine(aqua, bend, c + Offset(.15f * r, -.11f * r), .07f * r, StrokeCap.Round)
            } else {
                drawRect(Color(0x6044C5FF), start, Size(3 * w, h))
                drawLine(aqua, start, start + Offset(0f, h), r * .05f)
                if (game.special?.picked?.attacker != null) {
                    for (col in 6..8) {
                        val point = Offset((col + .5f) * w, (row + .5f) * h)
                        drawCircle(gold.copy(alpha = .16f), r * .25f, point)
                        drawCircle(gold, r * .25f, point, style = Stroke(.035f * r))
                    }
                }
                gardenStar(c, r * .31f, gold)
            }
        }
    }
    if (arcade == null) return
    when (arcade.task) {
        GardenTask.STARS -> for ((row, col) in arcade.starCells) {
            val c = Offset((col + .5f) * w, (row + .5f) * h)
            if (!arcade.missingStar(game, row, col)) {
                drawCircle(aqua, r * .44f, c, style = Stroke(.05f * r))
            } else {
                gardenStar(c, r * .46f, gold)
                drawRect(gold, Offset(col * w + 2, row * h + 2), Size(w - 4, h - 4), style = Stroke(2.dp.toPx()))
            }
        }
        GardenTask.PORTAL -> arcade.portals(now).forEachIndexed { i, (a, b) ->
            val tint = if (i == 0) aqua else Color(0xFFF7B3FF)
            val start = Offset(w * 3.5f, h * (a + .5f))
            val end = Offset(w * 6.5f, h * (b + .5f))
            drawLine(tint.copy(alpha = .4f), start, end, .05f * r)
            for (c in listOf(start, end)) {
                drawCircle(ink, r * .4f, c)
                drawCircle(tint, r * .4f, c, style = Stroke(r * .07f))
                drawArc(tint, (now % 2000) * .18f, 230f, false, c - Offset(.27f * r, .27f * r),
                    Size(.54f * r, .54f * r), style = Stroke(.06f * r))
            }
        }
        GardenTask.SWAP, GardenTask.TWIST -> {
            drawRect(Color(0x33243E78), size = Size(w * 6, size.height))
            drawLine(aqua, Offset(w * 6, 0f), Offset(w * 6, size.height), r * .04f)
            arcade.match!!.first?.let { pos ->
                drawRect(gold, Offset((pos % 6) * w, pos / 6 * h), Size(w, h), style = Stroke(r * .08f))
            }
        }
        GardenTask.AQUARIUM -> {
            drawRect(Color(0xFF28698D))
            repeat(18) { i ->
                val x = (i * .573f % 1f) * size.width
                val y = size.height * (1f - (now + 1379L * i) % 7500 / 7500f)
                drawCircle(Color(0x556DE4FF), r * (.05f + (i % 3) * .03f), Offset(x, y), style = Stroke(.02f * r))
            }
            for (f in arcade.fish) {
                val c = Offset(f.x(now) * w, (f.row + .56f) * h)
                val hungry = now - f.fed > GardenFish.HUNGRY_MS
                val warning = Color(0xFFFF7E77)
                drawGardenFish(c, r, f.facing(now), if (hungry) warning else aqua, sin(now * .008f + f.phase))
                val bar = c + Offset(-.32f * r, .33f * r)
                val fullness = 1f - (now - f.fed) / GardenFish.LEAVE_MS.toFloat()
                drawLine(ink, bar, bar + Offset(.64f * r, 0f), r * .065f, StrokeCap.Round)
                drawLine(if (hungry) warning else gold, bar, bar + Offset(.64f * r * fullness, 0f),
                    r * .045f, StrokeCap.Round)
                val bubble = Offset(c.x, f.bubbleLane * h)
                val br = GardenFish.BUBBLE_RADIUS * r
                if (f.bubble) {
                    drawCircle(gold, br, bubble)
                    gardenStar(bubble, .7f * br, Color(0xFFFFF9CA))
                    drawCircle(Color.White, .15f * br, bubble - Offset(.52f * br, .47f * br))
                } else if (f.nextBubble != Long.MAX_VALUE) {
                    val progress = (now - f.fed) / GardenFish.FEED_MS.toFloat()
                    drawCircle(ink, br, bubble)
                    drawArc(gold, -90f, 360f * progress, false, bubble - Offset(br, br),
                        Size(2 * br, 2 * br), style = Stroke(.034f * r, cap = StrokeCap.Round))
                }
            }
        }
        else -> Unit
    }
}

internal fun DrawScope.drawGardenOverlay(run: GardenRun, game: DefenseEngine, w: Float, h: Float) {
    val arcade = run.arcade ?: return
    val r = min(w, h)
    for (seed in arcade.seeds) {
        val c = Offset((seed.col + .5f) * w, seed.lane(game.elapsedMs) * h)
        drawCircle(gold, r * SeedDrop.RADIUS, c)
        drawCircle(ink, r * SeedDrop.RADIUS, c, style = Stroke(.045f * r))
        drawPlantGlyph(seed.type, c, r * .33f)
    }
    if (arcade.task != GardenTask.REELS || game.elapsedMs >= arcade.reelsUntil) return
    arcade.reels.forEachIndexed { i, type ->
        val c = Offset((i + 3.5f) * w, .32f * h)
        drawCircle(ink, .3f * r, c)
        if (type == arcade.reelPrize) drawCircle(gold, .29f * r, c, style = Stroke(.04f * r))
        drawPlantGlyph(type, c, r * .23f)
    }
}
