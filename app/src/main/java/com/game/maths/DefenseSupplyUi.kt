package com.game.maths

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
            it.health <= 0 -> "机甲已击败，清理剩余敌人"
            it.stompRow != null -> "第 ${(it.stompRow ?: 0) + 1} 行右侧即将踩踏"
            it.active -> "第 ${it.row + 1} 行${it.kind.label}！$counter"
            it.vulnerable -> "已化解 · 集火剩余 ${(it.exposedMs + 999) / 1000} 秒"
            cards.any { card -> card.plant == it.kind.counter && !card.unlocked } -> "可提前解锁${it.kind.counter.title}"
            cards.any { card -> card.plant == it.kind.counter } -> "${it.kind.counter.title}已就绪 · 等机甲蓄力"
            else -> "$prefix 题 · 部署投手，低头时集火"
        }
    }
    drop?.let { return "第 ${it.row + 1} 行 · ${if (it.thief) "蹦极来袭" else "即将空降"}" }
    val progress = if (game.answeredCorrectly >= goal) "$prefix 题 ✓" else "$prefix / $goal"
    return when {
        actionOnly -> "${rule.title}  $hits / $goal · " +
            status.ifEmpty { if (rule == DefenseRule.TAP) "点敌人敲击" else "点一行发球" }
        rule == DefenseRule.VASE -> {
            val task = practiceRow?.let { "准备守第 ${it + 1} 行" } ?: "剩 ${vases.size} 个罐子"
            val defeats = if (hits >= VASE_DEFEATS) "$hits ✓" else "$hits/$VASE_DEFEATS"
            "$task · 植物击倒 $defeats · $progress"
        }
        game.answeredCorrectly < goal && cards.size >= 8 && cards.all { it.unlocked } ->
            "$prefix / $goal · 先用一张卡，腾出位置接新卡"
        game.elapsedMs >= 150_000 && game.answeredCorrectly < goal ->
            "$prefix / $goal · 还需答对 ${goal - game.answeredCorrectly} 题"
        else -> "$progress · " + (game.flagWarning() ?: "守护 ${game.elapsedMs / 1000} 秒")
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
internal fun SupplyRail(rule: DefenseRule, cards: List<SupplyCard>, picked: SupplyCard?, battleTime: () -> Long,
                        enabled: Boolean, onTap: (SupplyCard) -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(cards.firstOrNull()) { scroll.scrollTo(0) }
    val railWidth = 88.dp + 50.dp * (LocalDensity.current.fontScale - 1f).coerceIn(0f, 1f)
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
        Text("传送带 · ${cards.size} 张$arrow", color = gold, fontWeight = FontWeight.Black,
            fontSize = 10.sp, lineHeight = 12.sp)
        Column(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(8.dp))
            .drawBehind { drawSupplyBelt(battleTime()) }.padding(horizontal = 4.dp).verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(gap), horizontalAlignment = Alignment.CenterHorizontally) {
            if (cards.isEmpty()) Text("正在送卡…", fontSize = 11.sp, color = Color.White,
                modifier = Modifier.padding(top = 10.dp).background(ink, RoundedCornerShape(6.dp)).padding(4.dp))
            cards.forEachIndexed { index, card -> key(card) {
                // Move the existing cards with the belt. Priority cards feed in at the top.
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
                val isPicked = card === picked
                val state = when {
                    !card.unlocked -> "未解锁"
                    isPicked -> "已选中"
                    else -> "已解锁"
                }
                val label = card.label(rule)
                val tint = when { isPicked -> gold; card.unlocked -> mint; else -> Color(0xFFD1D9E5) }
                val shape = RoundedCornerShape(9.dp)
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).graphicsLayer {
                    translationY = (slot.value - index) * (size.height + gapPx)
                }.clip(shape).background(tint)
                    .border(2.dp, if (isPicked) Color.White else tint, shape)
                    .clickable(enabled = enabled, role = Role.Button,
                        onClickLabel = if (!card.unlocked) "答题解锁" else if (isPicked) "取消选择" else "选卡"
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
                        Text(label, fontSize = if (label.length > 4) 9.sp else 10.sp, lineHeight = 13.sp,
                            color = ink, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (!card.unlocked) Canvas(Modifier.size(9.dp)) {
                                val u = size.minDimension / 10
                                drawArc(ink, 180f, 180f, false, Offset(2.5f * u, u), Size(5 * u, 6 * u), style = Stroke(1.4f * u))
                                drawRoundRect(ink, Offset(u, 4 * u), Size(8 * u, 6 * u), CornerRadius(u))
                            }
                            Text(state, fontSize = 10.sp, lineHeight = 14.sp, color = ink, fontWeight = FontWeight.Black)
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
            else drawZombieGlyph(vase.enemy, c, r * .19f)
        } else {
            drawCircle(ink, .13f * r, c, style = Stroke(.05f * r))
            drawCircle(Color.White, .05f * r, c)
        }
    }
    val boss = battle.mech ?: return
    if (boss.health == 0) return
    val color = if (boss.kind == OrbKind.FIRE) ember else frost
    if (boss.active) {
        for (i in 0..6) {
            val y = (boss.row + (5 - i).coerceAtLeast(0) * .048f) * h
            drawRect(color.copy(alpha = .34f), Offset(i * w, y), Size(w, h))
            val c = Offset((i + .5f) * w, y + h * .5f)
            for (sign in listOf(-1f, 1f)) drawLine(Color.White, c + Offset(.1f * r, sign * .16f * r),
                c - Offset(.1f * r, 0f), r * .055f, StrokeCap.Round)
        }
    }
    boss.stompRow?.let { drawRect(ember.copy(alpha = .56f), Offset(4 * w, it * h), Size(3 * w, h)) }
    val armor = if (boss.hitMs > 0) Color.White else if (boss.staggerMs > 0) frost else Color(0xFF657E99)
    drawRoundRect(ink.copy(alpha = .82f), Offset(w * 7, .12f * h), Size(w * 2, h * 4.8f), CornerRadius(r * .35f))
    val lower = if (!boss.vulnerable) 0f else min(1f, min((12_000 - boss.exposedMs + boss.staggerMs).coerceAtLeast(0L) / 550f, boss.exposedMs / 550f))
    val head = Offset(w * (8.11f - .25f * lower), (1.48f + 1.02f * lower) * h)
    for (side in listOf(-1, 1)) {
        val knee = Offset((8 + .59f * side) * w, h * 3.5f)
        val foot = Offset((8 + .5f * side) * w, h * 4.46f)
        drawLine(armor, head, knee, r * .38f, StrokeCap.Round)
        drawLine(armor, knee, foot, r * .48f, StrokeCap.Round)
        drawCircle(ink, r * .23f, knee)
        drawCircle(gold, r * .13f, knee)
        drawRoundRect(armor, foot - Offset(.36f * w, .21f * h), Size(.72f * w, .42f * h), CornerRadius(r * .12f))
    }
    val radius = min(w * .8f, h * 1.38f)
    drawCircle(if (boss.vulnerable) gold else armor, radius * .98f, head, style = Stroke(r * .09f))
    drawRoofMech(head, radius, boss.warningMs)
    if (boss.hitMs > 0) drawCircle(Color.White.copy(alpha = .5f), radius * .8f, head)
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
    val radius = r * (if (boss.ballX != null) .49f else .2f + .29f * (1f - boss.warningMs.toFloat() / RoofMech.CHARGE_MS))
    val fire = boss.kind == OrbKind.FIRE
    val glow = if (fire) ember else frost
    drawCircle(glow.copy(alpha = .32f), radius * 1.26f, c)
    drawCircle(glow, radius, c)
    drawCircle(if (fire) Color(0xFFFFDD70) else Color(0xFF417FCD), radius * .78f, c)
    if (fire) {
        drawCircle(Color.White, radius * .44f, c)
        drawArc(Color.White, 190f, 85f, false, c - Offset(radius * .63f, radius * .63f),
            Size(radius * 1.26f, radius * 1.26f), style = Stroke(radius * .11f))
    } else repeat(3) { i ->
        rotate(60f * i, c) {
            drawLine(Color.White, c - Offset(radius * .64f, 0f), c + Offset(radius * .64f, 0f), radius * .13f, StrokeCap.Round)
        }
    }
}
