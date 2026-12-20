package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val beaconCream = Color(0xFFFFF1C6)
private val beaconMetal = Color(0xFFAF8055)
private val beaconInk = Color(0xFF251C3C)
private val beaconFrame = Color(0xFF302551)
private val beaconMint = Color(0xFF82F5D0)
private val beaconPale = Color(0xFFE7DDF8)
private val beaconWarning = Color(0xFFFFBBAA)
private val LocalBeaconWide = staticCompositionLocalOf { false }

/** Dimensions in dp, after the HUD and the board's outer padding. The field
 * already scrolls at its 48 dp cell minimum. Keep both control rows usable
 * and give tower cards their own column when there is no room between them. */
internal data class BeaconBottomPanel(val fieldHeight: Float, val split: Boolean)

internal fun beaconBottomPanel(width: Float, height: Float): BeaconBottomPanel? {
    if (width >= 510f || width > height * 1.56f) return null
    val field = minOf(width * .69f, height * .53f, (height - 118f).coerceAtLeast(48f))
    return BeaconBottomPanel(field, height - field - 6f < 202f)
}

internal object BeaconWorld : OrbitWorld {
    override val stages = BeaconStages.all.map { it.info }
    override val instructions = listOf(
        "敌人沿箭头走向灯笼。漏一只扣一颗心，守到最后还有心就赢。夜枭王碰到灯笼就会输，必须拦住它。",
        "答对一题得 4 晶石。选炮塔，再点路边的亮格建塔。再点同一张卡就取消，点道路或障碍不花晶石。",
        "每波先答对一题，有炮塔就能开始。每波最多答对两题，第 7 关起第一波可答三题。晶石能留到下一波。答题或看图鉴会暂停。每击退 4 只再得 1 晶石。",
        "取消选塔后点障碍，能打到的塔会先清理它，再点可停。星藤、岩石、宝匣分别掉 1、2、4 晶石。清理后有加号的格子才能建塔。下一波开始时停止清理。",
        "点一个敌人，能打到它的炮塔会一起打，其他塔照常防守。点塔可升级、切换目标或拆除。未开火就拆，晶石全退。开火后退四分之三，舍去零头。",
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
            val bottom = beaconBottomPanel(maxWidth.value, maxHeight.value)
            if (bottom == null) {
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
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BeaconField(g, controls, Modifier.fillMaxWidth().height(bottom.fieldHeight.dp))
                    BeaconPanel(g, controls, Modifier.fillMaxWidth().weight(1f), split = bottom.split)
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

/** Brass rim and rivets of the workbench. Keep the existing panel insets and
 * independent scroll areas so advancing or confirming never moves a hit target. */
private fun Modifier.workbench(): Modifier {
    val shape = CutCornerShape(13.dp)
    return clip(shape).background(Brush.verticalGradient(listOf(Color(0xFF503660), beaconFrame, Color(0xFF422B49))))
        .border(2.dp, beaconMetal, shape)
        .drawBehind {
            val r = 1.5.dp.toPx()
            repeat(2) { i ->
                val x = if (i == 0) r * 2.3f else size.width - r * 2.3f
                repeat(3) { j ->
                    val y = when (j) {
                        0 -> r * 13f
                        1 -> center.y
                        else -> size.height - r * 13f
                    }
                    drawCircle(beaconInk, r * 1.6f, Offset(x, y))
                    drawCircle(StarGold, r, Offset(x, y - r * .32f))
                }
            }
        }
}

@Composable
private fun BeaconButton(
    label: String, modifier: Modifier, primary: Boolean = true, enabled: Boolean = true, onClick: () -> Unit
) {
    val wide = LocalBeaconWide.current
    val shape = CutCornerShape(9.dp)
    val bg = when {
        !enabled -> listOf(Color(0xFF685D79), Color(0xFF514865))
        primary -> listOf(Color(0xFFFFEA8C), StarGold, Color(0xFFEF9143))
        else -> listOf(Color(0xFF764F81), Color(0xFF563762))
    }
    val edge = if (!enabled) Color(0xFF9186A1) else if (primary) beaconCream else Color(0xFFE7B674)
    Box(modifier.heightIn(min = if (wide) 56.dp else 48.dp).widthIn(min = if (wide) 65.dp else 56.dp)
        .clip(shape).background(Brush.verticalGradient(bg)).border(1.5.dp, edge, shape)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(4.dp).border(1.dp, edge.copy(.34f), CutCornerShape(6.dp)).padding(horizontal = 3.dp),
        contentAlignment = Alignment.Center) {
        BeaconLabels(1.15f) {
            OrbitFit(label, color = if (primary && enabled) beaconInk else Color.White, max = if (wide) 17 else 14,
                min = 10, weight = FontWeight.Black)
        }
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
        fontWeight = weight, style = OrbitHintStyle)
}

@Composable
private fun BeaconPanel(g: BeaconGame, controls: OrbitControls, modifier: Modifier, split: Boolean = false) {
    val battle = g.battle
    val tower = g.tower
    val wide = LocalBeaconWide.current
    Column(modifier.workbench()
        .padding(horizontal = if (wide) 14.dp else 6.dp, vertical = if (wide) 12.dp else 4.dp),
        verticalArrangement = Arrangement.spacedBy(if (wide) 9.dp else 3.dp)) {
        // The last shot is still visible before the result dialog. A stopped
        // battlefield here is not another preparation phase.
        if (g.result != OrbitResult.PLAYING) {
            Spacer(Modifier.weight(1f))
            BeaconText(g.hint, if (g.result == OrbitResult.WON) StarGold else beaconWarning, large = true)
            BeaconText("击退 ${battle.kills} 只 · 剩 ${battle.lives} 颗心", beaconPale)
            Spacer(Modifier.weight(1f))
            return@Column
        }
        val credits = "晶石 ${battle.crystals}"
        if (split) {
            // Keep launch and speed fixed on the right, even while inspecting a
            // tower. The 48 dp card targets on the left scroll independently.
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BeaconChoices(g, controls, Modifier.weight(1.15f).fillMaxHeight(), credits = null)
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                    BeaconBalance(g, controls, credits, compact = true)
                    BeaconWaveControl(g, controls)
                }
            }
        } else {
            if (tower == null) BeaconBalance(g, controls, credits, compact = false)
            BeaconChoices(g, controls, Modifier.weight(1f).fillMaxWidth(), credits)
            BeaconWaveControl(g, controls)
        }
    }
}

@Composable
private fun BeaconBalance(g: BeaconGame, controls: OrbitControls, credits: String, compact: Boolean) {
    val wide = LocalBeaconWide.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(if (wide) 43.dp else 25.dp)) {
            drawCircle(Brush.radialGradient(listOf(beaconMint.copy(.85f), Color.Transparent)))
            beaconSprite(center, size.minDimension * .424f) { crystal(0f, 0f, 1f) }
        }
        BeaconLabels(1.25f) {
            if (compact) OrbitFit(credits, Modifier.weight(1f), StarGold, max = 15, min = 11)
            else BeaconText(credits, StarGold, true, Modifier.weight(1f))
        }
        BeaconButton("图鉴", Modifier.wrapContentWidth(), primary = false, enabled = !g.sale) {
            controls.change { g.guide(true) }
        }
    }
}

@Composable
private fun BeaconChoices(g: BeaconGame, controls: OrbitControls, modifier: Modifier, credits: String?) {
    val tower = g.tower
    if (tower != null) {
        key(tower.cell, g.sale) { BeaconTowerMenu(g, controls, tower, credits, modifier) }
        return
    }
    val battle = g.battle
    val wide = LocalBeaconWide.current
    key(battle.wave, battle.live) {
        Column(modifier.orbitScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(if (wide) 10.dp else 4.dp)) {
            BeaconLabels(1.35f) { BeaconText(g.hint) }
            val columns = if (g.map.towers.size in listOf(2, 4)) 2 else 3
            for (row in g.map.towers.chunked(columns)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (kind in row) {
                        BeaconCard(kind, g.map.towerTip(kind), g.card == kind, battle.crystals >= kind.price, Modifier.weight(1f)) {
                            controls.change { g.choose(kind) }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            val selected = g.card
            when {
                selected != null -> BeaconText("${selected.title} · ${g.map.towerTip(selected)}", beaconPale)
                battle.live -> BeaconText("本波还可答 ${g.maxAnswers - g.answers} 题", beaconPale)
                g.reinforce && g.answers == 0 -> BeaconLabels(1.35f) {
                    BeaconText("答对后点塔升级或建塔", StarGold)
                }
                BeaconFoe.CHIEF in battle.script -> BeaconText("棱镜打夜枭王，旁边放群攻塔。", StarGold)
                BeaconFoe.SHELL in battle.script && BeaconKind.RAY !in g.map.towers ->
                    BeaconText("铁盔挡箭，用焰果群攻。", StarGold)
                else -> Unit
            }
            if (battle.markedCell != null || battle.markedId != null) {
                BeaconButton(if (battle.markedCell != null) "停止清理" else "取消集火",
                    Modifier.fillMaxWidth(), primary = false) { controls.change { g.clearFocus() } }
            }
            if (!battle.live) BeaconPreview(g.map, battle.script)
            if (wide) {
                val next = g.map.waves.getOrNull(battle.wave)
                if (next != null) BeaconPreview(g.map, next, "下一波")
                BeaconText("击退 ${battle.kills} 只 · 清除障碍 ${battle.cleared}/${g.map.blocks.size}", beaconMint)
                BeaconText(if (battle.towers.isEmpty()) "先选炮塔，再点亮格。白圈表示射程。"
                    else "点塔可升级、换目标或拆除。点障碍可清理，获得晶石。", beaconPale)
            }
        }
    }
}

@Composable
private fun BeaconWaveControl(g: BeaconGame, controls: OrbitControls) {
    val battle = g.battle
    // Keep the wave controls at the same height while inspecting and upgrading towers.
    // A pending sale is a separate confirmation that freezes the battlefield.
    if (!g.sale) {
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
                    g.doubleSpeed -> "第${battle.wave}波 ×2"
                    else -> "第${battle.wave}波开始"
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

@Composable
private fun BeaconCard(
    kind: BeaconKind, tip: String, chosen: Boolean, affordable: Boolean, modifier: Modifier, onTap: () -> Unit
) {
    val shape = CutCornerShape(8.dp)
    val wide = LocalBeaconWide.current
    val edge = if (chosen) beaconCream else if (affordable) kind.tint else Color(0xFF9B88B7)
    val face = when {
        chosen && affordable -> listOf(beaconCream, StarGold)
        affordable -> listOf(Color(0xFF635384), beaconFrame)
        else -> listOf(Color(0xFF50476C), beaconInk)
    }
    Column(modifier.clip(shape).background(Brush.verticalGradient(face)).border(if (chosen) 2.dp else 1.dp, edge, shape)
        .semantics {
            selected = chosen
            contentDescription = "${kind.title}塔，${kind.price} 晶石，$tip" +
                if (!affordable) "，晶石不足" else ""
        }
        .clickable(role = Role.Button, onClick = onTap).height(if (wide) 79.dp else 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val accent = if (affordable) kind.tint else Color(0xFF8B82A0)
            val u = size.minDimension
            drawCircle(Brush.radialGradient(listOf(accent.copy(.52f), accent.copy(0f)), center, u * .65f),
                radius = u * .65f)
            if (wide) for (side in -1..1 step 2) {
                val x = center.x + side * size.width * .38f
                val y = center.y
                drawCircle(beaconInk, u * .084f, Offset(x, y))
                drawCircle(if (chosen) StarGold else accent.copy(.75f), u * .059f, Offset(x, y))
            }
            beaconSprite(center, u * .492f) { tower(kind, 1) }
        }
        // One price band per tower. The shard stays visible even when the
        // balance is too low, since the card still allows a range preview.
        Row(Modifier.fillMaxWidth().height(if (wide) 26.dp else 19.dp).background(beaconInk.copy(.84f))
            .padding(horizontal = 1.dp).clearAndSetSemantics { },
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            BeaconLabels(1.15f) {
                OrbitFit(if (chosen) "✓${kind.title}" else kind.title, Modifier.weight(1f, fill = false),
                    if (chosen) StarGold else Color.White, if (wide) 16 else 12, min = 9)
                Canvas(Modifier.size(if (wide) 18.dp else 10.dp)) {
                    beaconSprite(center, size.minDimension * .46f) { crystal(0f, 0f, 1f) }
                }
                OrbitFit("${kind.price}", color = if (affordable) beaconMint else beaconCream,
                    max = if (wide) 16 else 12, min = 10, weight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun BeaconTowerMenu(
    g: BeaconGame, controls: OrbitControls, t: BeaconTower, credits: String?, modifier: Modifier
) {
    val level = t.level
    val wide = LocalBeaconWide.current
    Column(modifier.orbitScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(if (wide) 12.dp else 5.dp)) {
        val title = "${t.kind.title} ${level} 星"
        BeaconLabels(1.25f) { BeaconText(if (credits == null) title else "$title · $credits", StarGold, true) }
        if (wide) Canvas(Modifier.fillMaxWidth().height(108.dp)) {
            drawCircle(Brush.radialGradient(listOf(t.kind.tint.copy(.49f), Color.Transparent)))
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
                BeaconButton("拆除+${t.refund}", Modifier.weight(1f), primary = false, enabled = canSell) {
                    controls.change { g.offerSale(t.cell) }
                }
            }
            if (!canSell) BeaconText("拆后晶石不足 4，先保留最后一座塔。", beaconWarning)
            BeaconText(g.map.towerTip(t.kind), beaconPale)
            if (level < 3) {
                val next = remember(t.kind, level) { BeaconTower(t.cell, t.kind).apply { this.level = t.level + 1 }.power }
                BeaconText("升级后每击 $next，射程多 0.2 格，间隔少 0.05 秒。", beaconMint)
            }
        }
    }
}

@Composable
private fun BeaconPreview(map: BeaconStage, wave: List<BeaconFoe>, title: String = "本波来敌") {
    val counts = remember(wave) { wave.groupingBy { it }.eachCount().entries.toList() }
    Column(Modifier.fillMaxWidth().padding(top = 5.dp).clip(CutCornerShape(10.dp)).background(beaconInk)
        .border(1.dp, Color(0xFF896587), CutCornerShape(10.dp)).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        BeaconText(if (counts.size == 1 && !LocalBeaconWide.current) title else "$title · ${wave.size} 只", beaconMint)
        if (counts.size < 3) {
            counts.forEach { (enemy, count) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BeaconFace(enemy, Modifier.size(if (LocalBeaconWide.current) 58.dp else 40.dp))
                    Column(Modifier.weight(1f)) {
                        BeaconText("${enemy.title} × $count", StarGold)
                        BeaconText(map.enemyTip(enemy), beaconPale)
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
    Canvas(modifier.background(Color(0xFF534065), CircleShape).border(1.dp, beaconMetal, CircleShape)) {
        beaconSprite(center, size.minDimension * .446f) { monster(enemy) }
    }
}

@Composable
private fun BeaconGuide(g: BeaconGame, controls: OrbitControls) {
    val b = g.battle
    val content = rememberScrollState()
    Column(Modifier.fillMaxSize().padding(4.dp).workbench().padding(horizontal = 10.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BeaconText("塔防图鉴 · 战场已暂停", StarGold, true, Modifier.weight(1f).semantics { heading() })
            BeaconButton("返回战场", Modifier.wrapContentWidth(), primary = false) { controls.change { g.guide(false) } }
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
            BeaconText("炮塔 · ${g.map.towers.size} 种可用", StarGold, true)
            BeaconText("首次升级花 4 晶石，再升级花 6 晶石。点目标可在离灯笼最近、生命最高、速度最快之间切换。")
            for (kind in BeaconKind.entries) {
                Row(Modifier.fillMaxWidth().background(beaconInk, CutCornerShape(9.dp)).padding(5.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Canvas(Modifier.size(52.dp)) { beaconSprite(center, size.minDimension * .49f) { tower(kind, 1) } }
                    Column(Modifier.weight(1f)) {
                        val unlocked = if (kind in g.map.towers) "" else " · 本关未开放"
                        BeaconText("${kind.title} · ${kind.price} 晶石 · 每击 ${kind.power} · 间隔 ${kind.interval / 20f} 秒 · 射程 ${kind.reach} 格$unlocked", StarGold)
                        BeaconText(g.map.towerTip(kind))
                    }
                }
            }
            BeaconText("来敌 · 已发现 ${b.discovered.size}/${BeaconFoe.entries.size}", StarGold, true)
            for (kind in BeaconFoe.entries.sortedByDescending { it in script }) {
                Row(Modifier.fillMaxWidth().background(beaconInk, CutCornerShape(9.dp)).padding(5.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    BeaconFace(kind, Modifier.size(52.dp))
                    Column(Modifier.weight(1f)) {
                        val seen = if (kind in b.discovered) "已发现" else "未遇见"
                        BeaconText("${kind.title} · $seen" + if (kind in script) " · 即将入场" else "", beaconMint)
                        BeaconText(g.map.enemyTip(kind))
                    }
                }
            }
        }
    }
}
