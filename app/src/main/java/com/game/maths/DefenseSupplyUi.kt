package com.game.maths

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.min

private val ink = Color(0xFF253453)
private val gold = Color(0xFFFFC65A)
private val mint = Color(0xFF8BD9B4)
private val frost = Color(0xFF80E5FF)
private val ember = Color(0xFFFF8546)

internal fun SpecialBattle.hint(game: DefenseEngine, status: String): String {
    val prefix = "答对 ${game.answeredCorrectly}"
    mech?.let {
        val counter = if (it.kind == OrbKind.FIRE) "寒冰菇 · 任意行" else "辣椒 · 同一行"
        return when {
            it.health <= 0 -> if (game.zombies.isEmpty()) "机甲已击败！" else
                "机甲已击败，清理剩余 ${game.zombies.size} 个敌人"
            it.stompRow != null -> "第 ${(it.stompRow ?: 0) + 1} 行右侧即将踩踏"
            it.active -> "第 ${it.row + 1} 行${it.kind.label}！$counter"
            it.vulnerable -> "冰火球已化解 · 空闲投手正在集火"
            cards.any { card -> card.plant == it.kind.counter && !card.unlocked } -> "可提前解锁${it.kind.counter.title}"
            cards.any { card -> card.plant == it.kind.counter } -> "${it.kind.counter.title}已就绪 · 等机甲蓄力"
            else -> "$prefix 题 · 部署投手，低头时集火"
        }
    }
    drop?.let { return "第 ${it.row + 1} 行 · ${if (it.thief) "蹦极来袭" else "即将空降"}" }
    val left = goal - game.answeredCorrectly
    val progress = if (left <= 0) "$prefix 题 ✓" else "$prefix / $goal"
    return when {
        actionOnly -> "${rule.title}  $hits / $goal · " +
            status.ifEmpty { if (rule == DefenseRule.TAP) "点敌人敲击" else "点一行发球" }
        rule == DefenseRule.VASE -> vaseHint(game)
        secondsLeft(game) > 0L -> {
            val step = game.flagWarning() ?: when {
                left > 0 && cards.size >= 8 && cards.all { it.unlocked } -> "先用一张卡腾位置"
                left > 0 && cards.isEmpty() -> "等待新卡"
                else -> progress
            }
            "还需守 ${secondsLeft(game)} 秒 · $step"
        }
        game.zombies.isNotEmpty() -> "守够时间了，清理剩余 ${game.zombies.size} 个敌人"
        left > 0 -> answerHint(left)
        else -> "守住了！"
    }
}

@Composable
internal fun SupplyIcon(plant: DefensePlant, rule: DefenseRule, modifier: Modifier) {
    if (rule == DefenseRule.BOWLING) {
        Canvas(modifier) { drawBowlingNut(plant.bowlingKind, center, size.minDimension * .45f) }
    } else if (rule != DefenseRule.TAP) {
        PlantPortrait(plant, modifier)
    } else Canvas(modifier) {
        val r = size.minDimension * .42f
        rotate(34f) {
            drawLine(ink, center.copy(y = center.y - .3f * r), center.copy(y = center.y + .9f * r), r * .32f, StrokeCap.Round)
            drawRoundRect(gold, center - Offset(.9f * r, .74f * r), Size(1.8f * r, .8f * r), CornerRadius(.2f * r))
            drawCircle(Color.White, r * .14f, center - Offset(.55f * r, .48f * r))
        }
    }
}

// The track moves toward the head of the queue. Read the game clock in the draw phase only.
private fun DrawScope.drawSupplyBelt(time: Long) {
    val edge = 4.dp.toPx()
    val pitch = 24.dp.toPx()
    val phase = (time % 1000L) / 1000f
    val width = size.width
    drawRect(Color(0xFF142036))
    var y = -phase * pitch
    while (y < size.height) {
        drawRoundRect(Color(0xFF344961), Offset(edge, y), Size(width - edge * 2, pitch - 2.dp.toPx()),
            CornerRadius(3.dp.toPx()))
        drawLine(Color(0xFF536B82), Offset(edge * 2, y + 1.dp.toPx()),
            Offset(width - edge * 2, y + 1.dp.toPx()), 1.dp.toPx())
        val tip = Offset(width / 2, y + pitch * .32f)
        for (side in -1..1 step 2) {
            drawLine(Color(0xFF69869A), tip, tip + Offset(side * pitch * .36f, pitch * .2f),
                2.dp.toPx(), StrokeCap.Round)
            val x = if (side < 0) edge / 2 else width - edge / 2
            repeat(2) { link ->
                val start = y + link * pitch / 2
                drawLine(if (link == 0) gold else Color(0xFF849BB4), Offset(x, start + edge * .4f),
                    Offset(x, start + edge * 2.3f), edge * .64f, StrokeCap.Round)
            }
        }
        y += pitch
    }
}

@Composable
internal fun SupplyRail(battle: SpecialBattle, cards: List<SupplyCard>, picked: SupplyCard?, prompt: SupplyCard?,
                        balance: Int?, battleTime: () -> Long,
                        enabled: Boolean, onTap: (SupplyCard) -> Unit) {
    val rule = battle.rule
    val fixed = battle.fixedDeck
    val conveyor = battle.conveyor
    val scroll = rememberScrollState()
    val reveal = remember { BringIntoViewRequester() }
    val head = if (fixed) null else cards.firstOrNull()
    LaunchedEffect(head) { if (head != null && prompt == null) scroll.scrollTo(0) }
    LaunchedEffect(head, prompt) {
        if (prompt != null) {
            // Wait for the belt's insertion animation before locating the actual card.
            if (conveyor) kotlinx.coroutines.delay(350)
            reveal.bringIntoView()
        }
    }
    val railWidth = (if (balance != null) 98.dp else 88.dp) + 50.dp * (LocalDensity.current.fontScale - 1f).coerceIn(0f, 1f)
    // Ignore rounding at fractional screen densities when all cards are already visible.
    val gap = 2.dp
    val gapPx = with(LocalDensity.current) { gap.roundToPx() }
    val arrow by remember(scroll, gapPx) {
        derivedStateOf {
            when {
                scroll.maxValue - scroll.value > gapPx -> " ↓"
                scroll.value > gapPx -> " ↑"
                else -> ""
            }
        }
    }
    Column(Modifier.width(railWidth).fillMaxHeight().clip(RoundedCornerShape(12.dp))
        .background(Color(0xFF27385C)).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(gap)) {
        val name = when {
            conveyor -> "传送带 · ${cards.size} 张"
            battle.level?.task == GardenTask.BREACH -> "僵尸 · 费用"
            balance != null -> "植物 · 费用"
            fixed -> if (battle.level?.task == GardenTask.REELS) "摇杆和奖品" else "工具"
            else -> "收集栏 · ${cards.size} 张"
        }
        Text("$name$arrow", color = gold, fontWeight = FontWeight.Black,
            fontSize = 10.sp, lineHeight = 12.sp)
        Column(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(8.dp))
            .then(if (conveyor) Modifier.drawBehind { drawSupplyBelt(battleTime()) } else Modifier)
            .padding(horizontal = 4.dp).verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(gap), horizontalAlignment = Alignment.CenterHorizontally) {
            if (cards.isEmpty()) Text(when {
                conveyor -> "正在送卡…"
                battle.level?.task == GardenTask.RAIN -> "点落下的种子"
                battle.vases.isNotEmpty() -> "砸罐收集植物"
                else -> "暂无卡片"
            }, fontSize = 11.sp, color = Color.White,
                modifier = Modifier.padding(top = 10.dp).background(ink, RoundedCornerShape(6.dp)).padding(4.dp))
            cards.forEachIndexed { index, card -> key(card) {
                // Move the existing cards with the belt. Priority cards feed in at the top.
                val motion = if (conveyor) {
                    val slot = remember {
                        Animatable(when {
                            card.arrivedAt == 0L -> index + 2f
                            index == 0 && cards.size > 1 -> -1f
                            else -> index + 1.35f
                        })
                    }
                    LaunchedEffect(index) {
                        val entering = card.arrivedAt == 0L && slot.value > index + 1f
                        slot.animateTo(index.toFloat(), tween(if (entering) 460 else 320))
                    }
                    Modifier.graphicsLayer { translationY = (slot.value - index) * (size.height + gapPx) }
                } else Modifier
                val isPicked = card === picked
                val target = card === prompt
                val shortage = if (balance == null) 0 else (card.price - balance).coerceAtLeast(0)
                val state = when {
                    isPicked -> "已选中"
                    shortage > 0 -> "还差 $shortage"
                    target && !card.unlocked -> "点我答题"
                    target -> "点我选卡"
                    fixed -> if (card.unlocked) "可选用" else "点选答题"
                    !card.unlocked -> "未解锁"
                    else -> "已解锁"
                }
                val label = card.label(rule)
                val title = if (balance == null) label else card.attacker?.title ?: card.plant.title
                val tint = when {
                    isPicked -> gold
                    target -> Color(0xFFFFF3D0)
                    shortage > 0 -> Color(0xFFADB8CC)
                    card.unlocked -> mint
                    fixed -> Color(0xFFE8F2E9)
                    else -> Color(0xFFD1D9E5)
                }
                val shape = RoundedCornerShape(9.dp)
                Row(Modifier.fillMaxWidth().heightIn(min = if (balance == null) 48.dp else 54.dp)
                    .then(if (target) Modifier.bringIntoViewRequester(reveal) else Modifier)
                    .then(motion).clip(shape).background(tint)
                    .border(if (target) 3.dp else 2.dp, if (isPicked) Color.White else if (target) gold else tint, shape)
                    .clickable(enabled = enabled, role = Role.Button,
                        onClickLabel = when {
                            isPicked -> "取消选择"
                            shortage > 0 -> "查看所需阳光"
                            fixed && !card.unlocked -> "答题选中"
                            !card.unlocked -> "答题解锁"
                            else -> "选卡"
                        }
                    ) { onTap(card) }
                    .clearAndSetSemantics { contentDescription = "$label，$state"; selected = isPicked }
                    .padding(horizontal = 2.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    when {
                        card.attacker != null -> ZombiePortrait(card.attacker, Modifier.size(27.dp))
                        card.tool != null -> GardenToolIcon(card.tool)
                        else -> SupplyIcon(card.plant, rule, Modifier.size(27.dp))
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(title, fontSize = if (title.length > 4) 9.sp else 10.sp, lineHeight = 13.sp,
                            color = ink, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        if (balance != null) Text("☀ ${card.price}", color = ink, fontSize = 11.sp,
                            fontWeight = FontWeight.Black, lineHeight = 14.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (!fixed && !card.unlocked && !target && shortage == 0) Canvas(Modifier.size(9.dp)) {
                                val u = size.minDimension / 10
                                drawArc(ink, 180f, 180f, false, Offset(2.5f * u, u), Size(5 * u, 6 * u), style = Stroke(1.4f * u))
                                drawRoundRect(ink, Offset(u, 4 * u), Size(8 * u, 6 * u), CornerRadius(u))
                            }
                            Text(state, fontSize = if (shortage > 0) 9.sp else 10.sp, lineHeight = 14.sp,
                                color = if (shortage > 0) Color(0xFF651F1B) else ink, fontWeight = FontWeight.Black)
                        }
                    }
                }
            } }
        }
    }
}

internal fun DrawScope.drawSpecialBoard(battle: SpecialBattle, game: DefenseEngine, w: Float, h: Float) {
    val r = min(w, h)
    for (vase in battle.vases) {
        val c = Offset((vase.col + .5f) * w, (vase.row + .52f) * h)
        val paint = if (vase.marked) mint else Color(0xFFD09163)
        drawOval(ink, c - Offset(.39f * r, .31f * r), Size(.78f * r, .73f * r))
        drawOval(paint, c - Offset(.34f * r, .27f * r), Size(.68f * r, .64f * r))
        drawRoundRect(paint, c - Offset(.23f * r, .4f * r), Size(.46f * r, .2f * r), CornerRadius(r * .06f))
        drawLine(ink, c - Offset(.21f * r, .34f * r), c + Offset(.21f * r, -.34f * r), .05f * r, StrokeCap.Round)
        if (game.plants.any { it.type == DefensePlant.PLANTERN && abs(it.row - vase.row) <= 2 && abs(it.col - vase.col) <= 2 }) {
            if (vase.card != null) drawPlantGlyph(vase.card, c, r * .21f)
            else drawZombieArt(vase.enemy, c, r * .23f / maxOf(vase.enemy.shape.top, vase.enemy.shape.width))
        } else {
            drawCircle(ink, .13f * r, c, style = Stroke(.05f * r))
            drawCircle(Color.White, .05f * r, c)
        }
    }
    val boss = battle.mech ?: return
    if (boss.health == 0) return
    val color = if (boss.kind == OrbKind.FIRE) ember else frost
    if (boss.active) {
        val end = boss.ballX ?: RoofMech.ORB_START_X
        for (i in 0..6) {
            if (i >= end) break
            val y = boss.row * h + game.battlefield.roofSurfaceOffset(i + .5f, h)
            val width = min(1f, end - i) * w
            drawRect(color.copy(alpha = .29f), Offset(i * w, y), Size(width, h))
            drawRect(color, Offset(i * w, y), Size(width, r * .034f))
            drawRect(color, Offset(i * w, y + h - r * .034f), Size(width, r * .034f))
            if (i + .6f > end) break
            val c = Offset((i + .5f) * w, y + h * .5f)
            for (sign in -1..1 step 2) drawLine(Color.White, c + Offset(.1f * r, sign * .16f * r),
                c - Offset(.1f * r, 0f), r * .055f, StrokeCap.Round)
        }
    }
    boss.stompRow?.let { row ->
        for (col in 4..6) {
            val start = Offset(col * w, row * h + game.battlefield.roofSurfaceOffset(col + .5f, h))
            drawRect(ember.copy(alpha = .56f), start, Size(w, h))
            val inset = .04f * r
            drawRect(gold, start + Offset(inset, inset), Size(w - 2 * inset, h - 2 * inset), style = Stroke(inset))
        }
    }
    drawFinaleMech(boss, game.elapsedMs, w, h)
}

internal fun DrawScope.drawSpecialEffects(battle: SpecialBattle, field: DefenseBattlefield, w: Float, h: Float) {
    val r = min(w, h)
    battle.drop?.let {
        val c = Offset((it.col + .5f) * w, (it.row + .5f + (5f - it.col - .5f).coerceAtLeast(0f) * .048f) * h)
        drawCircle(ember, r * .42f, c, style = Stroke(r * .07f))
        drawLine(Color.White, c - Offset(.46f * r, 0f), c + Offset(.46f * r, 0f), r * .04f)
        drawLine(Color.White, c - Offset(0f, .46f * r), c + Offset(0f, .46f * r), r * .04f)
    }
    for (nut in battle.nuts) drawRollingNut(nut, w, h)
    val boss = battle.mech ?: return
    if (!boss.active) return
    val x = boss.ballX ?: RoofMech.ORB_START_X
    val c = Offset(x * w, (boss.row + .5f) * h + field.roofSurfaceOffset(x, h))
    drawMechOrb(boss, c, r)
}
