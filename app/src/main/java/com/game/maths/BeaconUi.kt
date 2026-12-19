package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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

internal object BeaconWorld : OrbitWorld {
    override val stages = BeaconStages.all.map { it.info }
    override val instructions = listOf(
        "守护金色星灯。墨团从石拱门沿箭头前进，每漏掉一只扣一颗心。拦住夜枭王，它一旦抵达就会熄灯。",
        "每波先答对一题得 4 晶石。选塔，再点路边的亮格建造。点原卡取消，点道路或障碍都不花钱。准备好再开波。",
        "每波有两次答题补给。第 7 关起，第一波可答三题。答题和看图鉴时都会暂停。每击退 4 只还会得到 1 晶石。",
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
            BeaconGuide(g, controls)
            return
        }
        BoxWithConstraints(Modifier.fillMaxSize().padding(4.dp)) {
            if (maxWidth >= 510.dp || maxWidth > maxHeight * 1.56f) {
                val base = (maxWidth * .305f).coerceIn(184.dp, 320.dp)
                val extra = 48.dp * (LocalDensity.current.fontScale - 1f).coerceIn(0f, 1f)
                val rail = base + minOf(extra, (maxWidth - base - 6.dp - 52.dp * BEACON_W).coerceAtLeast(0.dp))
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BeaconField(g, controls, Modifier.weight(1f).fillMaxHeight())
                    BeaconPanel(g, controls, Modifier.width(rail).fillMaxHeight())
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
        GardenButton(label, modifier, primary = primary, enabled = enabled, onClick = onClick)
    }
}

@Composable
private fun BeaconText(message: String, tint: Color = Color.White, large: Boolean = false, modifier: Modifier = Modifier) {
    Text(message, modifier, color = tint, fontSize = if (large) 16.sp else 13.sp,
        lineHeight = if (large) 20.sp else 17.sp, fontWeight = if (large) FontWeight.Black else FontWeight.Bold)
}

@Composable
private fun BeaconPanel(g: BeaconGame, controls: OrbitControls, modifier: Modifier) {
    val battle = g.battle
    val tower = g.tower
    Column(modifier.clip(RoundedCornerShape(15.dp)).background(SpaceInk).padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        val credits = "晶石 ${battle.crystals}"
        if (tower != null) {
            key(tower.cell, g.sale) {
                BeaconTowerMenu(g, controls, tower, credits, Modifier.weight(1f).fillMaxWidth())
            }
        } else {
            key(battle.wave) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    BeaconLabels(1.25f) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BeaconText(credits, StarGold, true, Modifier.weight(1f))
                            BeaconText(if (battle.live) "余 ${battle.remaining} 只" else "可答 ${g.maxAnswers - g.answers} 题", beaconMint)
                        }
                    }
                    BeaconText(g.hint)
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
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                BeaconButton("图鉴", Modifier.weight(.79f), primary = false) { controls.change { g.guide(true) } }
                if (battle.live) {
                    BeaconButton(if (g.doubleSpeed) "恢复 1 倍" else "加速 2 倍", Modifier.weight(1.21f)) {
                        controls.change { if (battle.live) g.speed() }
                    }
                } else {
                    val label = when {
                        g.answers == 0 -> "先答题"
                        battle.towers.isEmpty() -> "先建塔"
                        g.doubleSpeed -> "开波 ×2"
                        else -> "开第${battle.wave}波"
                    }
                    BeaconButton(label, Modifier.weight(1.21f), enabled = g.ready) { controls.change { g.launch() } }
                }
            }
        }
    }
}

@Composable
private fun BeaconCard(kind: BeaconKind, chosen: Boolean, affordable: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val shape = RoundedCornerShape(11.dp)
    val color = if (chosen) StarGold else if (affordable) beaconCream else beaconBlue
    val tint = if (chosen || affordable) SpaceInk else Color.White
    Column(modifier.clip(shape).background(color).border(if (chosen) 2.dp else 1.dp,
        if (chosen) Color(0xFFED8E36) else if (affordable) Color.White else Color(0xFF6C8CAF), shape)
        .semantics {
            selected = chosen
            contentDescription = "${kind.title}塔，${kind.price} 晶石，${kind.feature}" +
                if (!affordable) "，晶石不足" else ""
        }
        .clickable(role = Role.Button, onClick = onTap).heightIn(min = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Canvas(Modifier.size(29.dp)) { beaconSprite(center, size.minDimension * .49f) { tower(kind, 1) } }
        BeaconLabels(1.15f) {
            Text("${if (chosen) "✓" else ""}${kind.title} ${kind.price}", color = tint, fontSize = 12.sp,
                lineHeight = 16.sp, fontWeight = FontWeight.Black, modifier = Modifier.clearAndSetSemantics { })
        }
    }
}

@Composable
private fun BeaconTowerMenu(
    g: BeaconGame, controls: OrbitControls, t: BeaconTower, credits: String, modifier: Modifier
) {
    val level = t.level
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        BeaconLabels(1.25f) { BeaconText("${t.kind.title} ${level} 星 · $credits", StarGold, true) }
        if (g.sale) {
            BeaconText("拆除这座塔吗？战场已暂停。", beaconPale)
            BeaconText("花费 ${t.investment} · 退回 ${t.refund} 晶石", beaconMint)
            BeaconButton("保留", Modifier.fillMaxWidth()) { controls.change { if (g.sale) g.cancel() } }
            BeaconButton("确认拆除", Modifier.fillMaxWidth(), primary = false) {
                controls.change { g.sell(t.cell) }
            }
        } else {
            BeaconText("每击 ${t.power} · ${t.kind.feature}")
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                BeaconButton("收起", Modifier.weight(.85f), primary = false) {
                    controls.change { if (g.towerCell == t.cell && !g.sale) g.cancel() }
                }
                BeaconButton("拆 +${t.refund}", Modifier.weight(1.15f), primary = false, enabled = canSell) {
                    controls.change { g.offerSale(t.cell) }
                }
            }
            if (!canSell) BeaconText("拆后晶石不足 4，先保留最后一座塔。", beaconWarning)
        }
    }
}

@Composable
private fun BeaconPreview(wave: List<BeaconFoe>) {
    val counts = remember(wave) { wave.groupingBy { it }.eachCount().entries.toList() }
    Column(Modifier.fillMaxWidth().padding(top = 5.dp).background(OrbitNight, RoundedCornerShape(12.dp))
        .padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        BeaconText("本波来敌 · ${wave.size} 只", beaconMint)
        if (counts.size < 3) {
            counts.forEach { (enemy, count) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BeaconFace(enemy, Modifier.size(40.dp))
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
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(content), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        BeaconText("${kind.title} · ${kind.price} 晶石 · 每击 ${kind.power} · 射程 ${kind.reach} 格$unlocked", StarGold)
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
