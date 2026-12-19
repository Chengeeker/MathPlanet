package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun TribeWave.isChief(row: Int): Boolean =
    chief && row == targets.indices.maxByOrNull { targets[it]?.hp ?: 0 }

@Composable
internal fun TribeDeployment(s: TribeSession) {
    val g = s.game
    val area = g.voyage.area
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val labelWidth = with(density) { maxOf(62.dp, 13.sp.toDp() * 3.5f) }
        val rowHeight = with(density) { 17.sp.toDp() + 16.sp.toDp() + 8.dp }
        val h = maxOf(maxHeight, 168.dp, 16.dp + rowHeight * 3f)
        val w = maxOf(maxWidth, if (density.fontScale >= 1.25f) labelWidth + 216.dp else 263.dp)
        Canvas(Modifier.fillMaxSize()) { tribeWater(area, false) }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())
            .size(w, h).padding(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (coast in TribeCoast.entries) {
                val row = coast.ordinal
                val foe = g.enemy(row)
                val current = g.lane == row
                val active = g.hp(row) > 0
                val power = g.strength(row)
                val ready = active && power >= g.hp(row) && g.team(row).isNotEmpty()
                val text = when {
                    foe == null -> "平静"
                    !active -> "已拿下"
                    else -> "$power / ${g.hp(row)}"
                }
                val description = "${coast.title}，" + if (active) {
                    "战力 $power，对手${foe?.title}体力 ${g.hp(row)}，已派 ${g.team(row).size} 队"
                } else text
                val shape = RoundedCornerShape(12.dp)
                val tint = if (current) StarGold else if (ready) TribeMint else Color.White
                Row(Modifier.fillMaxWidth().weight(1f).clip(shape)
                    .background(TribeNight.copy(if (active) .91f else .52f))
                    .border(if (current) 2.5.dp else 1.dp, tint, shape)
                    .semantics { contentDescription = description; selected = current }
                    .clickable(enabled = active && g.decision == null, role = Role.Button) {
                        s.change { mark(row) }
                    }.padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Column(Modifier.width(labelWidth), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text((if (ready) "✓ " else "") + coast.title, fontWeight = FontWeight.Black,
                            color = tint, fontSize = 13.sp, lineHeight = 17.sp)
                        Text(text, color = tint, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
                    }
                    if (active && foe != null) {
                        val roster = g.team(row).toList()
                        for (slot in 0 until TribeGame.SQUADS) {
                            val member = roster.getOrNull(slot)
                            val canWithdraw = current && member != null && g.decision == null
                            val button = if (!canWithdraw) Modifier else Modifier.semantics {
                                contentDescription = "撤回第 ${slot + 1} 队${member?.title}，退回 1 旗"
                            }.clickable(role = Role.Button) {
                                // A second pointer on the old slot must not withdraw the
                                // squad that moved into its place after the first tap.
                                s.change { if (team(row) == roster) withdraw(row, slot) }
                            }
                            Box(Modifier.fillMaxHeight().weight(1f).clip(RoundedCornerShape(8.dp)).then(button)) {
                                Canvas(Modifier.fillMaxSize().padding(2.dp)) {
                                    if (member == null) {
                                        drawCircle(Color.White.copy(.16f), radius = size.minDimension * .33f)
                                        drawCircle(Color.White.copy(.45f), radius = size.minDimension * .33f, style = Stroke(1.4.dp.toPx()))
                                    } else tribeWarrior(member, center, size.minDimension)
                                }
                                if (canWithdraw) Text("−", Modifier.align(Alignment.TopEnd)
                                    .padding(top = 4.dp).background(TribePoppy, RoundedCornerShape(9.dp)).padding(horizontal = 3.dp),
                                    fontWeight = FontWeight.Black, color = SpaceInk, fontSize = 13.sp, lineHeight = 15.sp)
                            }
                        }
                        val chief = g.wave.isChief(row)
                        Canvas(Modifier.fillMaxHeight().weight(1f)) {
                            drawCircle(TribePoppy.copy(.58f), size.minDimension * .43f)
                            tribeMonster(foe, center, size.minDimension, chief)
                        }
                    } else {
                        Text(if (foe == null) "本次不必派兵" else "这里已经安全了",
                            Modifier.weight(1f), textAlign = TextAlign.Center, color = Color.White,
                            fontSize = 13.sp, lineHeight = 17.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TribeMap(s: TribeSession) {
    val g = s.game
    val area = g.voyage.area
    Canvas(Modifier.fillMaxSize()) { tribeWater(area, false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        for ((i, wave) in g.voyage.waves.withIndex()) {
            val here = i == g.waveIndex && !g.cleared
            val passed = i < g.waveIndex || i == g.waveIndex && g.cleared
            val label = if (passed) "✓ 已通过" else if (here) "当前" else "下一程"
            Row(Modifier.fillMaxWidth().background(TribeNight.copy(.91f), RoundedCornerShape(11.dp))
                .padding(horizontal = 5.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1.18f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("第 ${i + 1} 站", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 17.sp)
                    Text(wave.name, color = StarGold, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
                    Text(label, color = TribeMint, fontSize = 12.sp, lineHeight = 16.sp)
                }
                for (coast in TribeCoast.entries) {
                    val row = coast.ordinal
                    val target = wave.targets[row]
                    val cleared = passed || here && g.hp(row) == 0
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        val title = when {
                            target == null -> "—"
                            cleared -> "✓"
                            here -> g.hp(row).toString()
                            else -> target.hp.toString()
                        }
                        if (target != null) Canvas(Modifier.size(36.dp).semantics { contentDescription = target.foe.title }) {
                            tribeMonster(target.foe, center, size.minDimension, wave.isChief(row))
                        }
                        Text("${coast.title} $title", fontSize = 12.sp, lineHeight = 16.sp, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TribeOrders(s: TribeSession) {
    val g = s.game
    when {
        g.decision == TribeDecision.RISK -> {
            TribeText("还有对手会反击", true)
            val gaps = g.atRisk.joinToString("、") { "${TribeCoast.entries[it].title}差 ${g.hp(it) - g.strength(it)}" }
            val damage = g.atRisk.size
            TribeText("$gaps。出发会损失 $damage 耐久，" +
                if (damage >= g.hearts) "本次远航会失败。" else "之后还需支援。")
            GardenButton("调整阵容", Modifier.fillMaxWidth()) { s.change { cancel() } }
            GardenButton("仍然出发", Modifier.fillMaxWidth(), primary = false) { s.change { confirmRisk() } }
        }
        g.page == TribePage.PLAN -> TribePlanOrders(s)
        g.page == TribePage.REPORT -> {
            TribeText(if (g.cleared) "第 ${g.waveIndex + 1} 站拿下了！" else "派出援军", true)
            TribeText(g.notice)
            if (!g.cleared) TribeText("当前耐久 ${g.hearts}/${TribeGame.HEARTS}")
            GardenButton(if (g.cleared) "下一站" else "继续布阵", Modifier.fillMaxWidth()) {
                s.change { continueVoyage() }
            }
            TribeText("已用 ${g.used} 旗，未用的令旗继续保留。")
        }
        g.page == TribePage.BATTLE -> {
            TribeText(g.phase, true)
            TribeText(when (g.firing) {
                -1 -> "小队就位"
                0 -> "建筑支援"
                g.response -> if (g.atRisk.isEmpty()) "这一站安全了" else "对手反击"
                else -> "第 ${g.firing} 队出击"
            })
            for (row in TribeCoast.entries.indices) {
                if (g.hp(row) == 0) continue
                val remaining = g.visibleHp(row)
                TribeText("${TribeCoast.entries[row].title} · " + if (remaining > 0) "还剩 $remaining 点体力" else "成功")
            }
        }
        else -> {
            TribeText(g.voyage.title, true)
            TribeText(g.phase)
            TribeText("耐久 ${g.hearts}/${TribeGame.HEARTS} · 已用 ${g.used} 旗")
            GardenButton(if (g.canSail) "去布阵" else "先建家园", Modifier.fillMaxWidth()) {
                s.change { show(if (canSail) TribePage.PLAN else TribePage.HOME) }
            }
            TribeText("满耐久且总共不超过 ${g.voyage.thrifty} 面旗，拿三星。")
            TribeText("数字是对手体力。每个有对手的海岸都要派兵。")
        }
    }
}

@Composable
private fun TribePlanOrders(s: TribeSession) {
    val g = s.game
    val row = g.lane
    val foe = requireNotNull(g.enemy(row))
    val coast = TribeCoast.entries[row]
    val roster = g.team(row).toList()
    val enrolled = roster.size
    val open = enrolled < TribeGame.SQUADS
    val gap = (g.hp(row) - g.strength(row)).coerceAtLeast(0)
    val large = LocalDensity.current.fontScale >= 1.25f
    TribeText(if (large) "${coast.title}·${foe.title} ${g.hp(row)}"
        else "${coast.title} · ${foe.title} ${g.hp(row)}", true)
    TribeText(when {
        !g.canSail -> "需要先在家园建一座建筑"
        g.notice.isNotEmpty() -> g.notice
        large && enrolled == 0 -> "${foe.counter.title}克制，" + if (g.flags == 0) "先答题" else "1旗/队"
        large && gap == 0 -> "战力${g.strength(row)}·已足够"
        large && !open -> "差$gap，请换兵"
        large -> "战力${g.strength(row)}·差$gap"
        enrolled == 0 -> "${foe.counter.title}克制 · " + if (g.flags == 0) "答题得旗再选兵" else "1 旗派 1 队"
        gap == 0 -> "战力 ${g.strength(row)} · 这一路够了"
        !open -> "还差 $gap，点小队撤回换兵"
        else -> "战力 ${g.strength(row)} · 还差 $gap"
    })
    if (g.canSail) {
        for (pair in TribeUnit.entries.chunked(2)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (unit in pair) {
                    val best = foe.counter == unit && open
                    val prefix = if (large) "战力+" else "战力 +"
                    val hint = if (open) prefix + g.power(row, enrolled, unit) else "已满"
                    TribeTile(Modifier.weight(1f), unit.title, hint, highlight = best, enabled = open,
                        icon = { tribeWarrior(unit, center, size.minDimension) }) {
                        if (g.page == TribePage.PLAN && g.lane == row && g.team(row) == roster) {
                            if (g.flags == 0) s.ask() else s.change { add(row, unit) }
                        }
                    }
                }
            }
        }
    }
    val next = g.nextRow
    val navigate = enrolled > 0 && gap == 0 && next != null
    val label = when {
        !g.canSail -> "先建家园"
        navigate -> "去${TribeCoast.entries[checkNotNull(next)].title}配兵"
        enrolled == 0 -> "先选兵种"
        g.uncovered != null -> "查看未派兵处"
        g.atRisk.isNotEmpty() -> "查看出发风险"
        else -> if (g.wave.defending) "开始守岛" else "出发攻岛"
    }
    GardenButton(label, Modifier.fillMaxWidth(), enabled = !g.canSail || enrolled > 0) {
        s.change {
            if (page != TribePage.PLAN || lane != row || team(row) != roster) return@change
            when {
                !canSail -> show(TribePage.HOME)
                navigate -> mark(checkNotNull(next))
                else -> launch()
            }
        }
    }
    TribeText("${g.phase} · 耐久 ${g.hearts}/${TribeGame.HEARTS}")
    TribeText("本路建筑援助 ${g.support(row)}/${TribeIsland.SUPPORT}，已计入战力。点已派队员可退旗。")
}

private data class TribeLine(
    val foe: TribeFoe,
    val boss: Boolean,
    val hp: Int,
    val remaining: Int,
    val team: List<TribeUnit>,
    val support: Int,
    val damage: Int,
    val risk: Boolean
)

@Composable
internal fun TribeSkirmish(s: TribeSession) {
    val g = s.game
    val area = g.voyage.area
    val firing = g.firing
    val travel = g.flight
    val reply = firing == g.response
    val home = g.wave.defending
    val lines = TribeCoast.entries.indices.map { row ->
        val enemy = g.enemy(row)
        val team = g.team(row)
        val power = g.attackPower(row)
        if (enemy == null || g.hp(row) == 0) null else TribeLine(enemy, g.wave.isChief(row),
            g.hp(row), g.visibleHp(row), team.toList(), g.support(row), power, row in g.atRisk)
    }
    Canvas(Modifier.fillMaxSize()) {
        tribeWater(area, false)
        val h = size.height / 3f
        val w = size.width
        for ((row, line) in lines.withIndex()) {
            val y = h * (row + .5f)
            drawLine(TribeNight.copy(.4f), Offset(0f, y), Offset(w, y), h * .96f)
            if (line != null) tribeVolley(w, y, h, line, home, firing, travel, reply)
        }
    }
}

private fun DrawScope.tribeVolley(
    w: Float, y: Float, h: Float, line: TribeLine, home: Boolean,
    firing: Int, t: Float, reply: Boolean
) {
    val size = minOf(h * .80f, w * .162f)
    val marching = if (firing < 0) 1f - t else 0f
    val ship = Offset(w * .08f, y)
    val enemy = Offset(w * .86f, y)
    val arc = sin(PI * t).toFloat()
    val team = line.team
    val struck = line.damage > 0 && t >= .76f
    val base = if (home) TribeBuilding.HALL else TribeBuilding.PORT
    tribeBuilding(TribeSite(base, if (line.support > 0) 2 else 1), ship, size * .91f)
    if (line.remaining > 0 || struck && !reply) {
        tribeMonster(line.foe, enemy, size * 1.13f, line.boss, hurt = struck && !reply,
            swing = if (reply && line.risk) arc else 0f)
    } else {
        drawCircle(TribeMint, size * .23f, enemy)
        val turn = enemy + Offset(-.03f * size, .09f * size)
        drawLine(SpaceInk, enemy - Offset(.12f * size, .02f * size), turn, size * .053f, StrokeCap.Round)
        drawLine(SpaceInk, turn, enemy + Offset(.12f * size, -.1f * size), size * .053f, StrokeCap.Round)
    }
    val health = Offset(enemy.x - .49f * size, y - h * .45f)
    drawRect(TribeNight, health, Size(.98f * size, h * .058f))
    if (line.remaining > 0) drawRect(TribePoppy, health, Size(.98f * size * line.remaining / line.hp, h * .058f))
    var origin = ship
    for (i in team.indices) {
        val active = !reply && firing == i + 1 && line.damage > 0
        val at = Offset(w * (.255f + i * .164f - marching * .085f + if (active) arc * .04f else 0f),
            y - if (active) arc * .08f * h else 0f)
        tribeWarrior(team[i], at, size * .95f, swing = if (active) arc else 0f)
        if (active) origin = at
    }
    if (line.damage == 0) return
    if (reply) origin = enemy
    val target = if (reply) ship else enemy
    val hue = if (reply) TribePoppy else StarGold
    if (t <= .76f) {
        val p = t / .76f
        val pos = origin + (target - origin) * p - Offset(0f, sin(PI * p).toFloat() * h * .25f)
        drawCircle(hue.copy(.45f), size * .16f, pos)
        drawCircle(TribeNight, size * .106f, pos)
        drawCircle(hue, size * .075f, pos)
    } else {
        val center = target - Offset(0f, size * .13f)
        val radius = size * (.23f + .85f * (t - .76f))
        drawCircle(hue, radius, center, style = Stroke(size * .04f))
        repeat(8) { i ->
            val delta = Offset(cos(i * .785f), sin(i * .785f)) * radius
            drawLine(hue, center + delta, center + delta * 1.34f, size * .043f, StrokeCap.Round)
        }
    }
}
