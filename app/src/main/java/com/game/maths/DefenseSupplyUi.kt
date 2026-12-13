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
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.min

private val ink = Color(0xFF253453)
private val gold = Color(0xFFFFC65A)
private val mint = Color(0xFF8BD9B4)
private val frost = Color(0xFF80E5FF)
private val ember = Color(0xFFFF8546)

internal fun SpecialBattle.hint(game: DefenseEngine): String {
    val prefix = "答对 ${game.answeredCorrectly}"
    mech?.let {
        val counter = if (it.kind == OrbKind.FIRE) "寒冰菇 · 任意行" else "辣椒 · 同一行"
        return when {
            it.health <= 0 -> "机甲已击败，清理剩余敌人"
            it.stompRow != null -> "第 ${(it.stompRow ?: 0) + 1} 行右侧即将踩踏"
            it.active -> "第 ${it.row + 1} 行${it.kind.label}！$counter"
            it.vulnerable -> "已化解 · 集火剩余 ${(it.exposedMs + 999) / 1000} 秒"
            cards.any { card -> card.plant == it.kind.counter } -> "准备${it.kind.counter.title} · 等机甲蓄力"
            else -> "$prefix 题 · 部署投手，低头时集火"
        }
    }
    drop?.let { return "第 ${it.row + 1} 行 · ${if (it.thief) "蹦极来袭" else "即将空降"}" }
    return when {
        actionOnly -> "${rule.title}  $hits / $goal · " + if (rule == DefenseRule.TAP) "点敌人敲击" else "点一行发球"
        rule == DefenseRule.VASE -> "剩余 ${vases.size} 个星瓶 · $prefix / $goal"
        else -> "$prefix / $goal · " + (game.flagWarning() ?: "守护 ${game.elapsedMs / 1000} 秒")
    }
}

@Composable
internal fun SupplyIcon(plant: DefensePlant, rule: DefenseRule, modifier: Modifier) {
    if (rule != DefenseRule.TAP) {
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

@Composable
internal fun SupplyRail(rule: DefenseRule, cards: List<SupplyCard>, picked: SupplyCard?, time: Long,
                        enabled: Boolean, onTap: (SupplyCard) -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(cards.firstOrNull()) { scroll.scrollTo(0) }
    Column(Modifier.width(142.dp).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(ink).padding(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("答题传送带", color = gold, fontWeight = FontWeight.Black, fontSize = 13.sp)
        Canvas(Modifier.fillMaxWidth().height(6.dp)) {
            val span = size.width / 12
            repeat(12) {
                drawCircle(mint, size.height * .36f, Offset((it + time % 1000 / 1000f) * span, size.height / 2))
            }
        }
        if (cards.isEmpty()) Text("正在送卡…", fontSize = 13.sp, color = Color.White)
        Column(Modifier.weight(1f).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            cards.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    pair.forEach { card -> key(card) {
                        val arrived = remember { Animatable(if (time - card.arrivedAt < 500) 0f else 1f) }
                        LaunchedEffect(card) { arrived.animateTo(1f, tween(240)) }
                        val selected = card === picked
                        val name = rule.label(card.plant)
                        val state = when {
                            !card.ready -> "答题"
                            card.plant == DefensePlant.GRAVE -> "余 ${card.uses} 次"
                            selected -> "已选"
                            else -> "可用"
                        }
                        val tint = when { selected -> gold; card.ready -> mint; else -> Color(0xFFF8F2E2) }
                        Column(Modifier.weight(1f).graphicsLayer {
                            translationY = (arrived.value - 1f) * size.height * .6f
                        }.clip(RoundedCornerShape(10.dp)).background(tint)
                            .border(2.dp, if (selected) Color.White else tint, RoundedCornerShape(10.dp))
                            .clickable(enabled = enabled, role = Role.Button) { onTap(card) }
                            .clearAndSetSemantics { contentDescription = "$name，$state" }
                            .heightIn(min = 62.dp).padding(vertical = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            SupplyIcon(card.plant, rule, Modifier.size(32.dp))
                            Text(name, fontSize = 10.sp, color = ink, fontWeight = FontWeight.Bold)
                            Text(state, fontSize = 11.sp, color = ink, fontWeight = FontWeight.Black)
                        }
                    } }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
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
            else drawZombieGlyph(if (vase.row == 2) ZombieKind.YETI else ZombieKind.DRIFTER, c, r * .19f)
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
    for (nut in battle.nuts) {
        val c = Offset(nut.x * w, (nut.lane + .52f) * h)
        rotate(nut.x * 160f, c) {
            drawCircle(if (nut.explosive) ember else gold, r * .4f, c)
            drawPlantGlyph(if (nut.explosive) DefensePlant.CHERRY else DefensePlant.WALL, c, r * .32f)
        }
    }
    val boss = battle.mech ?: return
    if (!boss.active) return
    val x = boss.ballX ?: 7.35f
    val c = Offset(x * w, (boss.row + .5f) * h + field.roofSurfaceOffset(x, h))
    val radius = r * (if (boss.ballX != null) .49f else .2f + .29f * (1f - boss.warningMs / 5000f))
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
