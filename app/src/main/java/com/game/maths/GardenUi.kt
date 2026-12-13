package com.game.maths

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
                       audio: AudioDirector, onBack: () -> Unit, onOpen: (GardenLevel) -> Unit) {
    val levels = remember(mode) { GardenLevels.all.filter { it.mode == mode } }
    val cleared = progress.cleared
    fun open(level: GardenLevel) = GardenLevels.unlocked(level, cleared, BuildConfig.UNLOCK_DEFENSE_CAMPAIGN)
    val start = levels.firstOrNull { it.key == previous && open(it) }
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
            Text("   已通过 ${levels.count { it.key in cleared }}/${levels.count { !it.endless }}" +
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
                    level.endless -> "最佳 ${progress.best(level)}"
                    level.key in cleared -> "✓ 已通关"
                    else -> "可挑战"
                }
                Column(Modifier.clip(RoundedCornerShape(12.dp))
                    .background(if (chosen) gold else if (playable) panel else ink)
                    .semantics { selected = chosen }.clickable(role = Role.Button) { audio.tap(); focus = level.key }
                    .heightIn(min = if (compact) 48.dp else 62.dp)
                    .padding(horizontal = 10.dp, vertical = if (compact) 3.dp else 7.dp),
                    verticalArrangement = Arrangement.Center) {
                    Text("${level.label} · $marker", color = if (!chosen && playable) aqua else tint, fontSize = 11.sp,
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
                Text(if (canPlay) "准备挑战" else "未解锁", color = if (canPlay) ink else Color.White,
                    fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
internal fun GardenToolIcon(tool: GardenTool) {
    Text(when (tool) {
        GardenTool.SPIN -> "🎰"
        GardenTool.TRADE -> "⇄"
        GardenTool.ROTATE -> "↻"
        GardenTool.FEED -> "🫧"
        GardenTool.BUY -> "🐟"
        GardenTool.CUP -> "🏆"
    }, fontSize = 18.sp, color = ink, fontWeight = FontWeight.Black)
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
        drawRect(Color(0x6044C5FF), Offset(6 * w, 0f), Size(3 * w, size.height))
        drawLine(aqua, Offset(6 * w, 0f), Offset(6 * w, size.height), r * .05f)
        for (row in 0..4) gardenStar(Offset(.4f * w, (row + .5f) * h), r * .31f,
            if (row in run.puzzle!!.captured) Color(0x88486073) else gold)
    }
    if (arcade == null) return
    when (arcade.task) {
        GardenTask.STARS -> for ((row, col) in arcade.starCells) {
            gardenStar(Offset((col + .5f) * w, (row + .5f) * h), r * .46f, gold)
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
                val c = Offset(f.x(now) * w, (f.row + .5f) * h)
                val facing = if ((now - f.born + f.phase * 1800L) % 28_000L < 14_000L) -1f else 1f
                val tint = if (now - f.fed > 24_000) Color(0xFFFF7E77) else aqua
                for (sign in listOf(-1, 1)) drawLine(tint, c,
                    c + Offset(-.52f * r * facing, sign * .22f * r), r * .18f, StrokeCap.Round)
                drawOval(tint, c - Offset(r * .39f, r * .26f), Size(r * .78f, r * .52f))
                drawCircle(ink, .07f * r, c + Offset(.2f * facing * r, -.05f * r))
                drawLine(gold, c + Offset(-.32f * r, .36f * r),
                    c + Offset((.32f - .64f * (now - f.fed) / 36_000f) * r, .36f * r), r * .045f)
                if (f.bubble) gardenStar(c + Offset(0f, -.23f * r), r * .32f, gold)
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
        drawCircle(gold, r * .46f, c)
        drawCircle(ink, r * .46f, c, style = Stroke(.045f * r))
        drawPlantGlyph(seed.type, c, r * .33f)
    }
    if (arcade.task == GardenTask.REELS) arcade.reels.forEachIndexed { i, type ->
        val c = Offset((i + 3.5f) * w, .32f * h)
        drawCircle(ink, .3f * r, c)
        drawPlantGlyph(type, c, r * .23f)
    }
}
