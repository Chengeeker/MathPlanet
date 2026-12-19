package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val beaconCream = Color(0xFFF7F0D9)
private val beaconBlue = Color(0xFF34486B)
private val beaconMint = Color(0xFF8BF0DB)
private val beaconPale = Color(0xFFD3E1F7)
private val beaconWarning = Color(0xFFFFBDAC)
private val LocalBeaconWide = staticCompositionLocalOf { false }

internal object BeaconWorld : OrbitWorld {
    override val stages = BeaconStages.all.map { it.info }
    override val instructions = listOf(
        "守护金色星灯。墨团从石拱门沿箭头前进，每漏掉一只扣一颗心。拦住夜枭王，它一旦抵达就会熄灯。",
        "每波先答对一题得 4 晶石。选塔，再点路边的亮格建造。点原卡取消，点道路或障碍都不花钱。准备好再开波。",
        "每波答对一次、有塔就能开波。还可再答一题补给，第 7 关起首波最多答三题。晶石能留到下波。答题和看图鉴时都会暂停。每击退 4 只还会得到 1 晶石。",
        "取消选塔后点障碍，射程内的塔会优先清障，再点可停。星藤、岩石、宝匣分别掉 1、2、4 晶石，原位可建塔。开波时自动取消清障。",
        "点敌人可以集火，超出射程的塔仍保护自己的区域。点塔可以升级、切换目标或拆除。未开火的塔可全额拆回，开火后返还四分之三，舍去零头。",
        "两座门交替放出敌人时，先守住较短的路。让棱镜穿甲，旁边放焰果或雷云清理成群的敌人。点图鉴可看下一波阵容。"
    )

    override fun start(stage: Int, seed: Long, profile: String) = BeaconGame(stage, seed, profile)
    override fun load(stage: Int, input: BattleReader) = BeaconGame.load(stage, input)

    @Composable
    override fun Board(game: OrbitGame, controls: OrbitControls) {
        val g = game as BeaconGame
        if (g.guide) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalBeaconWide provides (maxWidth >= 860.dp && maxHeight >= 460.dp)) {
                    BeaconGuide(g, controls)
                }
            }
            return
        }
        BoxWithConstraints(Modifier.fillMaxSize().padding(4.dp)) {
            if (maxWidth >= 510.dp || maxWidth > maxHeight * 1.56f) {
                val wide = maxWidth >= 860.dp && maxHeight >= 460.dp
                val base = (maxWidth * .305f).coerceIn(184.dp, if (wide) 388.dp else 320.dp)
                val extra = 48.dp * (LocalDensity.current.fontScale - 1f).coerceIn(0f, 1f)
                val rail = base + minOf(extra, (maxWidth - base - 6.dp - 52.dp * BEACON_W).coerceAtLeast(0.dp))
                CompositionLocalProvider(LocalBeaconWide provides wide) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BeaconField(g, controls, Modifier.weight(1f).fillMaxHeight())
                        BeaconPanel(g, controls, Modifier.width(rail).fillMaxHeight())
                    }
                }
            } else {
                val boardHeight = minOf(maxWidth * .69f, maxHeight * .53f)
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BeaconField(g, controls, Modifier.fillMaxWidth().height(boardHeight))
                    BeaconPanel(g, controls, Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
    }
}

/** Keep controls on one line without reducing the size of instructions or the full-screen guide. */
@Composable
private fun BeaconLabels(limit: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    if (density.fontScale <= limit) content()
    else {
        val bounded = remember(density.density, limit) { Density(density.density, limit) }
        CompositionLocalProvider(LocalDensity provides bounded, content = content)
    }
}

@Composable
private fun BeaconButton(
    label: String, modifier: Modifier, primary: Boolean = true, enabled: Boolean = true, onClick: () -> Unit
) {
    BeaconLabels(1.15f) {
        GardenButton(label, modifier.heightIn(min = if (LocalBeaconWide.current) 56.dp else 48.dp),
            primary = primary, enabled = enabled, onClick = onClick)
    }
}

@Composable
private fun BeaconText(message: String, tint: Color = Color.White, large: Boolean = false, modifier: Modifier = Modifier) {
    val wide = LocalBeaconWide.current
    val font = if (large) (if (wide) 21 else 15) else if (wide) 17 else 13
    val weight = when {
        wide && large -> FontWeight.Black
        wide || large || tint == beaconWarning || tint == StarGold -> FontWeight.Bold
        tint == beaconPale -> FontWeight.Normal
        else -> FontWeight.Medium
    }
    Text(message, modifier, color = tint, fontSize = font.sp, lineHeight = (if (wide) font + 7 else if (large) 20 else 17).sp,
        fontWeight = weight)
}

@Composable
private fun BeaconPanel(g: BeaconGame, controls: OrbitControls, modifier: Modifier) {
    val battle = g.battle
    val tower = g.tower
    val wide = LocalBeaconWide.current
    Column(modifier.clip(RoundedCornerShape(15.dp)).background(SpaceInk)
        .padding(horizontal = if (wide) 14.dp else 6.dp, vertical = if (wide) 12.dp else 4.dp),
        verticalArrangement = Arrangement.spacedBy(if (wide) 9.dp else 3.dp)) {
        val credits = "晶石 ${battle.crystals}"
        if (tower != null) {
            key(tower.cell, g.sale) {
                BeaconTowerMenu(g, controls, tower, credits, Modifier.weight(1f).fillMaxWidth())
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BeaconLabels(1.25f) {
                    BeaconText(credits, StarGold, true, Modifier.weight(1f))
                }
                BeaconButton("图鉴", Modifier.wrapContentWidth(), primary = false) { controls.change { g.guide(true) } }
            }
            key(battle.wave, battle.live) {
                Column(Modifier.weight(1f).fillMaxWidth().orbitScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(if (wide) 10.dp else 4.dp)) {
                    BeaconLabels(1.35f) { BeaconText(g.hint) }
                    val columns = if (g.map.towers.size in listOf(2, 4)) 2 else 3
                    for (row in g.map.towers.chunked(columns)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (kind in row) {
                                BeaconCard(kind, g.card == kind, battle.crystals >= kind.price, Modifier.weight(1f)) {
                                    controls.change { g.choose(kind) }
                                }
                            }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    val selected = g.card
                    when {
                        selected != null -> BeaconText("${selected.title} · ${selected.feature}", beaconPale)
                        battle.live -> BeaconText("本波还可答 ${g.maxAnswers - g.answers} 题", beaconPale)
                        g.reinforce && g.answers == 0 -> BeaconText("答对后点塔升级，或再建一座。", StarGold)
                        BeaconFoe.CHIEF in battle.script -> BeaconText("棱镜打夜枭王，旁边放群攻塔。", StarGold)
                        BeaconFoe.SHELL in battle.script && BeaconKind.RAY !in g.map.towers ->
                            BeaconText("铁盔挡箭，用焰果群攻。", StarGold)
                        else -> Unit
                    }
                    if (battle.markedCell != null || battle.markedId != null) {
                        BeaconButton(if (battle.markedCell != null) "停止清障" else "取消集火",
                            Modifier.fillMaxWidth(), primary = false) { controls.change { g.clearFocus() } }
                    }
                    if (!battle.live) BeaconPreview(battle.script)
                    if (wide) {
                        val next = g.map.waves.getOrNull(battle.wave)
                        if (next != null) BeaconPreview(next, "下一波")
                        BeaconText("击退 ${battle.kills} 只 · 清障 ${battle.cleared}/${g.map.blocks.size}", beaconMint)
                        BeaconText(if (battle.towers.isEmpty()) "先选塔，再点亮格。白圈表示射程。"
                            else "点塔可升级、换目标或拆除。点障碍可清理，获得晶石。", beaconPale)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                // The right-hand launch target becomes a non-interactive
                // enemy count. A second tap cannot accelerate the wave.
                if (battle.live) {
                    val speed = if (g.doubleSpeed) "恢复 1 倍" else "加速 2 倍"
                    BeaconButton(if (g.doubleSpeed) "原速" else "加速",
                        Modifier.weight(.83f).semantics { contentDescription = speed }, primary = false) {
                        controls.change { if (battle.live) g.speed() }
                    }
                    val rate = if (g.doubleSpeed) "2× " else ""
                    BeaconLabels(1.15f) { BeaconText("${rate}余 ${battle.remaining} 只", beaconMint, modifier = Modifier.weight(1.17f)) }
                } else {
                    val label = when {
                        g.answers == 0 -> "待答题"
                        battle.towers.isEmpty() -> "待建塔"
                        g.doubleSpeed -> "开波 ×2"
                        else -> "开第${battle.wave}波"
                    }
                    val available = g.maxAnswers - g.answers
                    BeaconLabels(1.15f) {
                        BeaconText(if (available == 0) "已领完" else "可答 $available 题", beaconMint,
                            modifier = Modifier.weight(.83f))
                    }
                    BeaconButton(label, Modifier.weight(1.17f), enabled = g.ready) { controls.change { g.launch() } }
                }
            }
        }
    }
}

@Composable
private fun BeaconCard(kind: BeaconKind, chosen: Boolean, affordable: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val shape = RoundedCornerShape(11.dp)
    val wide = LocalBeaconWide.current
    val color = if (chosen) StarGold else if (affordable) beaconCream else beaconBlue
    val tint = if (chosen || affordable) SpaceInk else Color.White
    Column(modifier.clip(shape).background(color).border(if (chosen) 2.dp else 1.dp,
        if (chosen) Color(0xFFED8E36) else if (affordable) Color.White else Color(0xFF6C8CAF), shape)
        .semantics {
            selected = chosen
            contentDescription = "${kind.title}塔，${kind.price} 晶石，${kind.feature}" +
                if (!affordable) "，晶石不足" else ""
        }
        .clickable(role = Role.Button, onClick = onTap).heightIn(min = if (wide) 79.dp else 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Canvas(Modifier.size(if (wide) 48.dp else 29.dp)) { beaconSprite(center, size.minDimension * .49f) { tower(kind, 1) } }
        BeaconLabels(1.15f) {
            Text("${if (chosen) "✓" else ""}${kind.title} ${kind.price}", color = tint, fontSize = if (wide) 16.sp else 12.sp,
                lineHeight = if (wide) 22.sp else 16.sp, fontWeight = if (wide) FontWeight.Black else FontWeight.Bold,
                modifier = Modifier.clearAndSetSemantics { })
        }
    }
}

@Composable
private fun BeaconTowerMenu(
    g: BeaconGame, controls: OrbitControls, t: BeaconTower, credits: String, modifier: Modifier
) {
    val level = t.level
    val wide = LocalBeaconWide.current
    Column(modifier.orbitScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(if (wide) 12.dp else 5.dp)) {
        BeaconLabels(1.25f) { BeaconText("${t.kind.title} ${level} 星 · $credits", StarGold, true) }
        if (wide) Canvas(Modifier.fillMaxWidth().height(108.dp)) {
            beaconSprite(center, size.minDimension * .47f) { tower(t.kind, level) }
        }
        if (g.sale) {
            BeaconText("拆除这座塔吗？战场已暂停。", beaconPale)
            BeaconText("花费 ${t.investment} · 退回 ${t.refund} 晶石", beaconMint)
            if (t.refund < t.investment) BeaconText("会损失 ${t.investment - t.refund} 晶石", beaconWarning)
            // Keep confirmation on the opposite side even if the old page
            // was scrolled or a label wraps at a larger text setting.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BeaconButton(if (wide) "确认拆除" else "拆除",
                    Modifier.weight(1f).semantics { contentDescription = "确认拆除" }, primary = false) {
                    controls.change { g.sell(t.cell) }
                }
                BeaconButton("保留", Modifier.weight(1f)) { controls.change { if (g.sale) g.cancel() } }
            }
        } else {
            BeaconText("每击 ${t.power} · 间隔 ${t.interval / 20f} 秒")
            if (level < 3) {
                val short = t.upgrade - g.battle.crystals
                BeaconButton(if (short > 0) "升级还差 $short 晶石" else "升级 · ${t.upgrade} 晶石",
                    Modifier.fillMaxWidth(), enabled = short <= 0) {
                    controls.change { g.upgrade(t.cell, level) }
                }
            } else BeaconText("已满星", beaconMint)
            BeaconButton("目标 · ${t.aim.label}", Modifier.fillMaxWidth(), primary = false) {
                controls.change { g.changeAim(t.cell) }
            }
            val canSell = g.canSell(t)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BeaconButton("收起", Modifier.weight(1f), primary = false) {
                    controls.change { if (g.towerCell == t.cell && !g.sale) g.cancel() }
                }
                BeaconButton("拆+${t.refund}", Modifier.weight(1f), primary = false, enabled = canSell) {
                    controls.change { g.offerSale(t.cell) }
                }
            }
            if (!canSell) BeaconText("拆后晶石不足 4，先保留最后一座塔。", beaconWarning)
            BeaconText(t.kind.feature, beaconPale)
            if (level < 3) {
                val next = remember(t.kind, level) { BeaconTower(t.cell, t.kind).apply { this.level = t.level + 1 }.power }
                BeaconText("升级后每击 $next，射程多 0.2 格，间隔少 0.05 秒。", beaconMint)
            }
        }
    }
}

@Composable
private fun BeaconPreview(wave: List<BeaconFoe>, title: String = "本波来敌") {
    val counts = remember(wave) { wave.groupingBy { it }.eachCount().entries.toList() }
    Column(Modifier.fillMaxWidth().padding(top = 5.dp).background(OrbitNight, RoundedCornerShape(12.dp))
        .padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        BeaconText(if (counts.size == 1 && !LocalBeaconWide.current) title else "$title · ${wave.size} 只", beaconMint)
        if (counts.size < 3) {
            counts.forEach { (enemy, count) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BeaconFace(enemy, Modifier.size(if (LocalBeaconWide.current) 58.dp else 40.dp))
                    Column(Modifier.weight(1f)) {
                        BeaconText("${enemy.title} × $count", StarGold)
                        BeaconText(enemy.tip, beaconPale)
                    }
                }
            }
        } else {
            val columns = if (LocalDensity.current.fontScale > 1.2f) 1 else 2
            for (line in counts.chunked(columns)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    line.forEach { (enemy, count) ->
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            BeaconFace(enemy, Modifier.size(26.dp))
                            OrbitFit("${enemy.title} × $count", Modifier.weight(1f), beaconPale, 13)
                        }
                    }
                    if (line.size < columns) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BeaconFace(enemy: BeaconFoe, modifier: Modifier) {
    Canvas(modifier) { beaconSprite(center, size.minDimension * .46f) { monster(enemy, 0f, false, false) } }
}

@Composable
private fun BeaconGuide(g: BeaconGame, controls: OrbitControls) {
    val b = g.battle
    val content = rememberScrollState()
    Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BeaconText("星灯图鉴 · 战场已暂停", StarGold, true, Modifier.weight(1f).semantics { heading() })
            GardenButton("返回战场", primary = false) { controls.change { g.guide(false) } }
        }
        Column(Modifier.fillMaxWidth().weight(1f).orbitScroll(content), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val script = b.script.drop(b.spawned)
            BeaconText("第 ${b.wave} 波 · " + if (script.isEmpty()) "全部来敌已入场" else
                script.groupingBy { it }.eachCount().entries.joinToString("　") { "${it.key.title} × ${it.value}" }, beaconMint)
            g.map.waves.getOrNull(b.wave)?.let { next ->
                BeaconText("下一波 · " + next.groupingBy { it }.eachCount().entries.joinToString("　") {
                    "${it.key.title} × ${it.value}"
                }, beaconPale)
            }
            BeaconText("灯塔 · ${g.map.towers.size} 种可用", StarGold, true)
            BeaconText("首次升级花 4 晶石，再升级花 6 晶石。点目标可在离星灯最近、生命最高、速度最快之间切换。")
            for (kind in BeaconKind.entries) {
                Row(Modifier.fillMaxWidth().background(SpaceInk, RoundedCornerShape(10.dp)).padding(5.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Canvas(Modifier.size(52.dp)) { beaconSprite(center, size.minDimension * .49f) { tower(kind, 1) } }
                    Column(Modifier.weight(1f)) {
                        val unlocked = if (kind in g.map.towers) "" else " · 本关未开放"
                        BeaconText("${kind.title} · ${kind.price} 晶石 · 每击 ${kind.power} · 间隔 ${kind.interval / 20f} 秒 · 射程 ${kind.reach} 格$unlocked", StarGold)
                        BeaconText(kind.feature)
                    }
                }
            }
            BeaconText("来敌 · 已发现 ${b.discovered.size}/${BeaconFoe.entries.size}", StarGold, true)
            for (kind in BeaconFoe.entries.sortedByDescending { it in script }) {
                Row(Modifier.fillMaxWidth().background(SpaceInk, RoundedCornerShape(10.dp)).padding(5.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    BeaconFace(kind, Modifier.size(52.dp))
                    Column(Modifier.weight(1f)) {
                        val seen = if (kind in b.discovered) "已发现" else "未遇见"
                        BeaconText("${kind.title} · $seen" + if (kind in script) " · 即将入场" else "", beaconMint)
                        BeaconText(kind.tip)
                    }
                }
            }
        }
    }
}
