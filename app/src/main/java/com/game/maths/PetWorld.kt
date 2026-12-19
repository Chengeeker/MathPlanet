package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object PetWorld : OrbitWorld {
    override val stages = PetTrail.story.map {
        OrbitStage(it.name, it.route.goal, it.region)
    } + OrbitStage("星光漫游", "随机路线和对手，隐巢里有一位稀有伙伴", "特别远征", true)

    override val instructions = listOf(
        "点地图选地点，再点挑战。答对一题得 3 能量，最多存 12。轻击和反击用 2，绝招用 4。出招后才轮到对手，答题时不用着急。",
        "剑印让每招多打 2 点，盾印让每次少受 2 点。经过星门去找首领，两枚印记能打开隐巢。走过 3、4、5 个地点分别得 1、2、3 星。",
        "点图鉴换星宠。水克火，火克木，木克岩，岩克雷，雷克风，风克水。克制时多打 3 点、少受 1 点，招式上会预告效果。",
        "全队共用体力，每战回满。对手重击时反击打 6 挡 10，平时打 2 挡 2。绝招隔一招才能再用。对手从第 7 回合起会越来越强。",
        "对手剩一半体力时可用 3 能量邀请它直接结伴。击败后也能邀请，首领必须先击败。新伙伴从幼年开始，出招获胜累积 3 点、8 点成长时进化。",
        "伙伴、成长和领队会一直保留。能量和两枚印记只在本次远征有效。"
    )

    override fun start(stage: Int, seed: Long, profile: String) = PetGame(stage, seed, profile)
    override fun load(stage: Int, input: BattleReader) = PetGame.load(stage, input)

    @Composable
    override fun Board(game: OrbitGame, controls: OrbitControls) {
        val g = game as PetGame
        val session = PetSession(g, controls)
        BoxWithConstraints(Modifier.fillMaxSize().padding(5.dp)) {
            val stacked = maxWidth < 480.dp && maxHeight > 340.dp
            if (stacked) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    PetSceneContent(session, Modifier.fillMaxWidth().weight(1f))
                    PetPanel(session, Modifier.fillMaxWidth().weight(1f))
                }
            } else {
                // Increase the physical size of portraits, command targets and labels together.
                // Only expand on a tall board, never on a short, ultrawide phone.
                val zoom = minOf(maxWidth / 890.dp, maxHeight / 465.dp).coerceIn(1f, 1.45f)
                val panel = (maxWidth / zoom * .38f).coerceIn(minOf(224.dp, maxWidth * .6f), 380.dp)
                val density = LocalDensity.current
                val roomy = maxWidth >= 800.dp && maxHeight >= 410.dp
                CompositionLocalProvider(LocalDensity provides Density(density.density * zoom, density.fontScale)) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PetSceneContent(session, Modifier.weight(1f).fillMaxHeight())
                        PetPanel(session, Modifier.width(panel).fillMaxHeight(), roomy)
                    }
                }
            }
        }
    }
}

internal class PetSession(val game: PetGame, val controls: OrbitControls) {
    private val scene = game.scene
    private val stop = game.selected
    private val turn = game.turns
    private val leader = game.active.id

    fun change(block: PetGame.() -> Unit) {
        controls.change { game.block() }
    }

    fun spend(action: PetAction) {
        // No stale skill may open a math prompt over the reward or be applied
        // to a new opponent after a switch.
        if (game.scene != scene || game.selected != stop || game.turns != turn || game.active.id != leader) return
        if (action == PetAction.INVITE) {
            if (!game.canInvite || game.confirming) return
        } else if (!game.available(action)) return
        if (game.energy < action.cost) {
            controls.audio.tap()
            controls.ask()
        } else change {
            if (scene == PetScene.REWARD && action == PetAction.INVITE) invite()
            else move(action)
        }
    }
}

private val scrollTint = Color(0xFFFFF3D5)
private val pathInk = Color(0xFF17223F)
private val bookBlue = Color(0xFF34486B)
private val mint = Color(0xFF8BF0DB)

/** Keep fixed battle cells readable without squeezing the sprites. The scrolling
 * rules, collection and reward details retain the player's system text size. */
@Composable
internal fun PetBattleScale(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.35f)),
        content = content)
}

@Composable
private fun PetSceneContent(s: PetSession, modifier: Modifier) {
    val g = s.game
    Box(modifier.clip(RoundedCornerShape(17.dp)).background(pathInk)) {
        when {
            g.book != null -> PetBook(s)
            g.scene == PetScene.TRAIL -> PetMap(s)
            else -> PetBattleScale { PetArena(s) }
        }
    }
}

@Composable
private fun PetPanel(s: PetSession, modifier: Modifier, roomy: Boolean = false) {
    val g = s.game
    val shape = RoundedCornerShape(17.dp)
    key(g.scene, g.selected, g.book, g.confirming) {
        Column(modifier.clip(shape).background(scrollTint).border(2.dp, StarGold, shape)) {
            Column(Modifier.fillMaxWidth()
                .orbitScroll(rememberScrollState(), light = true, innerPadding = true)
                .padding(horizontal = 9.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                when {
                    g.confirming -> {
                        val flee = g.scene == PetScene.DUEL
                        PetLabel(if (flee) "撤回地图吗？" else "这次先不结伴吗？", true)
                        PetLabel(if (flee) "本场下次从头开始，花掉的能量不退还。已拿的印记都还在。"
                            else "本次远征将无法再邀请它，下次重玩这一关可以再遇见。")
                        GardenButton(if (flee) "继续挑战" else "再想想", Modifier.fillMaxWidth()) {
                            s.change { cancel() }
                        }
                        GardenButton(if (flee) "撤回地图" else "先不结伴", Modifier.fillMaxWidth(), primary = false) {
                            s.change { confirmLeave() }
                        }
                    }
                    g.book != null -> PetPage(s, checkNotNull(g.book))
                    g.scene == PetScene.TRAIL -> PetTrailInfo(s)
                    g.scene == PetScene.REWARD -> PetRewardInfo(s)
                    else -> PetDuelActions(s)
                }
            }
            if (roomy) {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    if (maxWidth >= 264.dp && maxHeight >= 116.dp) {
                        val tall = maxHeight >= 165.dp
                        PetBattleScale { PetMatchup(s, tall) }
                    }
                }
            }
        }
    }
}

/** This illustration only uses space left over by the controls and their scroll area. */
@Composable
private fun PetMatchup(s: PetSession, tall: Boolean) {
    val g = s.game
    val book = g.book
    val preview = book?.let { PetRoster.all[it] } ?: g.active
    val form = g.journal.form(preview.id)
    val hidden = g.hidden(g.selected)
    val target = g.target
    val joined = g.scene == PetScene.REWARD && g.captured
    val targetForm = if (joined) 0 else g.battleForm
    val relation = preview.type.against(target.type)
    val unknown = !g.journal.knows(preview.id)
    val heading = when {
        hidden -> "迷雾中的首领"
        joined -> "新伙伴报到"
        g.scene == PetScene.REWARD -> "挑战成功"
        g.done(g.selected) -> "已通过${g.selected.title}"
        relation > 0 -> "${preview.type.title}系克${target.type.title}系"
        relation < 0 -> "${preview.type.title}系怕${target.type.title}系"
        else -> "双方势均力敌"
    }
    val tip = when {
        hidden -> "先过星门，才能看清首领。"
        joined -> "${target.baby}的绝招是${target.gift.title}。"
        unknown -> "这位伙伴还没结伴，邀请后才能上场。"
        g.scene == PetScene.REWARD -> "本次远征已走过 ${g.visited}/5 处。"
        g.done(g.selected) -> "点地图上还没有打勾的地点。"
        g.scene == PetScene.DUEL && !g.confirming && !g.running && book == null -> when (g.suggestion) {
            PetAction.INVITE -> "现在就能邀请，不用再打了。"
            PetAction.PARRY -> "这回合反击能挡 ${g.parryBlock} 点。"
            PetAction.GIFT -> "${preview.gift.title} · ${preview.gift.detail}"
            PetAction.POKE -> "轻击花 2 能量，看看还能剩多少。"
            null -> "全队共用体力，撤回地图可以重来。"
        }
        relation > 0 -> "每招多打 3 点，少受 1 点伤害。"
        relation < 0 -> "对手怕${target.type.weakAgainst.title}系，遇到重击记得反击。"
        else -> "平时用轻击，看到重击再反击。"
    }
    Column(Modifier.fillMaxSize().padding(start = 9.dp, end = 9.dp, bottom = 9.dp)
        .clip(RoundedCornerShape(13.dp)).background(pathInk),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            petLandscape(g.trail.biome)
            val d = minOf(size.width * .37f, size.height * .92f)
            val left = Offset(size.width * .24f, size.height * .51f)
            val right = Offset(size.width * .76f, left.y)
            for (point in listOf(left, right)) {
                drawCircle(scrollTint.copy(.67f), d * .48f, point)
                drawOval(pathInk.copy(.22f), point + Offset(-d * .32f, d * .33f), Size(d * .64f, d * .10f))
            }
            drawPet(preview, form, left, d)
            if (hidden) {
                drawCircle(bookBlue, d * .44f, right)
                petSpark(right, d * .21f, scrollTint)
            } else drawPet(target, targetForm, right, d, facingLeft = true)
            petSpark(center, d * .105f, StarGold)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically) {
            val left = preview.name(form) + "·" + preview.type.title
            val right = if (hidden) "未显现" else target.name(targetForm) + "·" + target.type.title
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                OrbitFit(left, color = mint, max = 13, min = 10)
            }
            Box(Modifier.weight(1.2f), contentAlignment = Alignment.Center) {
                OrbitFit(heading, color = StarGold, max = 13, min = 10)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                OrbitFit(right, color = scrollTint, max = 13, min = 10)
            }
        }
        if (tall) OrbitFit(tip, Modifier.padding(bottom = 8.dp), scrollTint, max = 13)
    }
}

@Composable
internal fun PetLabel(value: String, title: Boolean = false, modifier: Modifier = Modifier) {
    Text(value, modifier.fillMaxWidth(), fontSize = when {
        !title -> 13.sp
        LocalCompactGameLabels.current -> 15.sp
        else -> 16.sp
    },
        lineHeight = if (title) 21.sp else 18.sp, color = SpaceInk,
        fontWeight = if (title) FontWeight.Black else FontWeight.Medium,
        textAlign = TextAlign.Center)
}

private val petStops = listOf(.15f to .255f, .15f to .755f, .54f to .255f, .54f to .755f, .855f to .50f)

@Composable
private fun PetMap(s: PetSession) {
    val g = s.game
    val biome = g.trail.biome
    val rare = g.trail.route == PetRoute.RARE
    val cleared = PetStop.entries.filter(g::done)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val labelMaxWidth = with(LocalDensity.current) { 46.sp.toDp() + 13.dp }
        val labelHeight = with(LocalDensity.current) { 16.sp.toDp() + 4.dp }
        val small = maxWidth < 235.dp || maxHeight < 162.dp ||
            maxHeight * .48f < 48.dp + labelHeight || maxWidth * .28f < labelMaxWidth
        Canvas(Modifier.fillMaxSize()) {
            petLandscape(biome)
            if (!small) {
                val junction = Offset(.342f * size.width, size.height * .50f)
                fun line(a: Offset, b: Offset, visited: Boolean) {
                    drawLine(SpaceInk.copy(.85f), a, b, 9.dp.toPx(), StrokeCap.Round)
                    drawLine(if (visited) StarGold else scrollTint, a, b, 5.dp.toPx(), StrokeCap.Round)
                }
                val nodes = petStops.map { Offset(it.first * size.width, it.second * size.height) }
                for (i in 0..3) line(nodes[i], junction, PetStop.entries[i] in cleared)
                line(nodes[2], nodes[4], PetStop.GATE in cleared)
                if (rare) line(nodes[3], nodes[4], PetStop.DEN in cleared)
                petSpark(junction, 11.dp.toPx(), StarGold)
            }
        }
        if (small) {
            LazyVerticalGrid(GridCells.Adaptive(85.dp), modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items(PetStop.entries, key = { it.ordinal }) { stop ->
                    PetMarker(s, stop, Modifier.fillMaxWidth(), 48)
                }
            }
        } else {
            val tokenSize = minOf(maxWidth * .225f, maxHeight * .48f - labelHeight, 146.dp).value.toInt().coerceAtLeast(48)
            for (stop in PetStop.entries) {
                val (x, y) = petStops[stop.ordinal]
                PetMarker(s, stop, Modifier.align(Alignment.Center)
                    .offset(maxWidth * (x - .5f), maxHeight * (y - .5f)), tokenSize)
            }
        }
    }
}

@Composable
private fun PetMarker(s: PetSession, stop: PetStop, modifier: Modifier, diameter: Int) {
    val g = s.game
    val chosen = g.selected == stop
    val locked = g.lock(stop) != null
    val passed = g.done(stop)
    val pet = g.resident(stop)
    val rank = when {
        stop == PetStop.PEAK -> 2
        stop == PetStop.DEN || g.trail.biome >= 3 -> 1
        else -> 0
    }
    val hidden = g.hidden(stop)
    val label = listOf(stop.title, if (hidden) "未显现" else pet.name(rank),
        when { passed -> "已通过"; locked -> "未解锁"; else -> "可挑战" }).joinToString("，")
    Column(modifier.clip(RoundedCornerShape(18.dp))
        .semantics(mergeDescendants = true) { contentDescription = label; selected = chosen }
        .clickable(role = Role.Button) { s.change { focus(stop) } },
        horizontalAlignment = Alignment.CenterHorizontally) {
        val outline = if (chosen) StarGold else if (passed) mint else SpaceInk
        Box(Modifier.size(diameter.dp).background(if (locked) bookBlue else scrollTint, CircleShape)
            .border(if (chosen) 4.dp else 2.dp, outline, CircleShape), contentAlignment = Alignment.Center) {
            if (hidden) Text("?", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
            else Canvas(Modifier.fillMaxSize(.94f)) { drawPet(pet, rank, center, size.minDimension) }
        }
        Row(Modifier.clearAndSetSemantics { }
            .background(if (chosen) StarGold else SpaceInk, RoundedCornerShape(8.dp))
            .padding(horizontal = if (locked) 5.dp else 6.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (locked) {
                // The lock is part of the label. The whole stop still opens
                // the requirements, including when selected in the fog.
                Canvas(Modifier.size(12.dp)) {
                    val d = size.minDimension
                    val metal = if (chosen) SpaceInk else StarGold
                    drawArc(if (chosen) SpaceInk else Color.White, 180f, 180f, false,
                        Offset(.27f * d, .10f * d), Size(.46f * d, .62f * d),
                        style = Stroke(.12f * d, cap = StrokeCap.Round))
                    drawRoundRect(metal, Offset(.12f * d, .39f * d), Size(.76f * d, .54f * d),
                        CornerRadius(.12f * d))
                    val key = if (chosen) StarGold else SpaceInk
                    drawCircle(key, .09f * d, Offset(.50f * d, .60f * d))
                    drawLine(key, Offset(.50f * d, .62f * d), Offset(.50f * d, .75f * d), .09f * d, StrokeCap.Round)
                }
                Spacer(Modifier.width(2.dp))
            }
            val marker = when {
                passed -> "✓ "
                chosen && !locked -> "› "
                else -> ""
            }
            Text(marker + stop.title, color = if (chosen) SpaceInk else Color.White, fontWeight = FontWeight.Bold,
                fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun PetTrailInfo(s: PetSession) {
    val g = s.game
    val large = LocalDensity.current.fontScale >= 1.7f
    val selected = g.selected
    val reason = g.lock(selected)
    val cleared = g.done(selected)
    val hidden = g.hidden(selected)
    PetLabel(if (hidden) "迷雾中的首领"
        else if (large) "${selected.title}·${g.targetName}" else "${selected.title} · ${g.targetName}", true)
    if (!hidden) {
        val known = if (g.journal.knows(g.target.id)) "已结伴" else if (g.target.rare) "稀有" else "未结伴"
        PetLabel(if (large) "${g.target.type.title}·$known·怕${g.target.type.weakAgainst.title}"
            else "${g.target.type.title}系 · $known · 怕${g.target.type.weakAgainst.title}系")
    }
    PetLabel(reason ?: if (large) selected.perk.removePrefix("获得后") else selected.perk)
    val summit = selected == PetStop.PEAK && reason == null
    GardenButton(when {
        cleared -> "已通过"
        reason != null -> "未解锁"
        summit -> "挑战首领 · ${g.visited - 1} 星"
        else -> "挑战${selected.title}"
    }, Modifier.fillMaxWidth(), enabled = reason == null && !cleared,
        subtitle = if (summit && g.visited < 4) "打赢就结束，想拿三星先走全图" else null) {
        s.change { enter(selected) }
    }
    GardenButton("图鉴与换宠", Modifier.fillMaxWidth(), primary = false,
        subtitle = if (large) "${g.journal.name(g.active.id)}·${g.active.type.title}系"
            else "领队  ${g.journal.name(g.active.id)} · ${g.active.type.title}系") {
        s.change { inspect(active.id) }
    }
    PetLabel(if (g.energy == 0) "答题攒能量，点地图选路" else "点地图看看其他路线。")
    Column(Modifier.fillMaxWidth().background(Color(0xFFFFE3A5), RoundedCornerShape(12.dp)).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        PetLabel("已走 ${g.visited}/5 处 · 走完得三星")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(5) { index ->
                Spacer(Modifier.weight(1f).height(7.dp).background(
                    if (index < g.visited) Color(0xFF26775E) else Color(0xFFD4AB62), RoundedCornerShape(5.dp)))
            }
        }
        PetLabel(g.trail.route.goal)
    }
    if (!hidden && !cleared && reason == null && g.strength <= 0) {
        val ally = PetRoster.all.firstOrNull { it.type == g.target.type.weakAgainst && g.journal.knows(it.id) }
        if (ally != null) PetLabel("图鉴里换上${g.journal.name(ally.id)}，每招多打 3 点。")
    }
    if (g.trail.biome > 0) PetLabel(g.trail.weather)
}

@Composable
private fun PetRewardInfo(s: PetSession) {
    val g = s.game
    val won = g.selected == PetStop.PEAK
    PetLabel(if (g.captured) "${g.target.baby}加入队伍！" else "${g.selected.title}挑战成功", true)
    PetLabel(g.feedback)
    if (g.canInvite) {
        val cost = PetAction.INVITE.cost
        GardenButton(if (g.energy >= cost) "邀请结伴 −$cost" else "答题攒能量",
            Modifier.fillMaxWidth(), subtitle = if (g.energy >= cost) "带走${g.target.baby}" else "结伴还差 ${cost - g.energy} 能量") {
            s.spend(PetAction.INVITE)
        }
    } else PetLabel("图鉴已收集 ${g.journal.count}/${PetRoster.all.size}")
    GardenButton(if (g.canInvite) "跳过结伴" else if (won) "完成远征" else "回到地图",
        Modifier.fillMaxWidth(), primary = !g.canInvite) { s.change { leave() } }
    if (!won) PetLabel(g.selected.perk)
}

@Composable
private fun PetBook(s: PetSession) {
    val g = s.game
    val selectedId = checkNotNull(g.book)
    val species = PetRoster.all.sortedBy { !g.journal.knows(it.id) }
    val grid = rememberLazyGridState(initialFirstVisibleItemIndex = species.indexOfFirst { it.id == selectedId })
    val cardWidth = with(LocalDensity.current) { maxOf(106.dp, 12.sp.toDp() * 6f + 8.dp) }
    LazyVerticalGrid(GridCells.Adaptive(cardWidth), modifier = Modifier.fillMaxSize(),
        state = grid, horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp), contentPadding = PaddingValues(6.dp)) {
        items(species, key = { it.id }) { pet ->
            val id = pet.id
            val known = g.journal.knows(id)
            val current = id == selectedId
            val label = when {
                g.active.id == id -> "领队"
                known -> "已结伴"
                pet.rare -> "隐巢"
                else -> "未结伴"
            }
            val text = if (current) SpaceInk else Color.White
            val form = g.journal.form(id)
            Column(Modifier.clip(RoundedCornerShape(12.dp))
                .background(if (current) StarGold else if (known) bookBlue else SpaceInk)
                .semantics { selected = current }.clickable(role = Role.Button) { s.change { inspect(id) } }
                .padding(horizontal = 3.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(67.dp)) {
                    drawCircle(scrollTint.copy(if (known) .96f else .4f))
                    drawPet(pet, form, center, size.minDimension)
                }
                Text((if (current) "› " else "") + pet.name(form), color = text,
                    fontWeight = FontWeight.Black, fontSize = 14.sp, lineHeight = 18.sp)
                Text("${pet.type.title}系 · $label", color = if (current) SpaceInk else mint,
                    fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
    }
}

@Composable
private fun PetPage(s: PetSession, id: Int) {
    val g = s.game
    val pet = PetRoster.all[id]
    val known = g.journal.knows(id)
    val form = g.journal.form(id)
    PetLabel("${pet.name(form)} · ${pet.type.title}系", true)
    val status = if (known) {
        if (form == 2) "已完全进化" else "成长 ${g.journal.xp(id)}/${if (form == 0) 3 else 8} · 出招获胜 +1"
    } else "在${PetTrail.regions[pet.habitat]}${if (pet.rare) "的隐巢" else ""}能遇见它"
    PetLabel(status)
    PetLabel("${pet.gift.title} · ${pet.gift.detail}")
    if (known && g.active.id != id) GardenButton("换它上场", Modifier.fillMaxWidth()) {
        s.change { choose(id) }
    }
    GardenButton(if (g.scene == PetScene.DUEL) "返回对战" else "返回地图",
        Modifier.fillMaxWidth(), primary = !known || g.active.id == id) { s.change { cancel() } }
    PetLabel("克${pet.type.strongAgainst.title}系，怕${pet.type.weakAgainst.title}系")
    if (g.scene == PetScene.DUEL) PetLabel("换宠不消耗回合，全队共用体力和绝招冷却。")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        repeat(3) { i ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.fillMaxWidth().height(58.dp)) { drawPet(pet, i, center, size.minDimension) }
                Text(pet.name(i), color = SpaceInk, fontSize = 12.sp, lineHeight = 16.sp,
                    textAlign = TextAlign.Center, fontWeight = if (known && i == form) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}
