package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import kotlin.math.PI
import kotlin.math.sin

// Width inside the board padding, expressed in the same scaled dp as its Row.
internal fun petPanelWidth(width: Float): Float {
    val preferred = (width * .38f).coerceIn(minOf(224f, width * .6f), 380f)
    // Keep both two-column stops and exact HP visible. Even at 320 dp the
    // remaining panel fits two touch targets after padding and the 5 dp gap.
    return minOf(preferred, (width - 155f - 6f).coerceAtLeast(148f))
}

internal object PetWorld : OrbitWorld {
    override val stages = PetTrail.story.map {
        OrbitStage(it.name, it.route.goal, it.region)
    } + OrbitStage("星光漫游", "随机路线和对手，秘境里有一位稀有伙伴", "特别远征", true)

    override val instructions = listOf(
        "先选剑馆或盾馆，点挑战。答对一题最多得 3 能量，上限 12。轻击和反击用 2，绝招用 4。出招后才轮到对手，答题不用急。",
        "剑馆徽章让每招多打 2 点，盾馆徽章让每次少受 2 点。集齐两枚徽章开启秘境。按路线过关口，打败首领就赢。走过 3、4、5 处分别得 1、2、3 星。",
        "点图鉴换宠，留意属性。水克火，火克木，木克岩，岩克雷，雷克风，风克水。克制时多打 3 点、少受 1 点，招式上会预告效果。",
        "全队共用体力，每战回满。对手重击时反击打 6 挡 10，平时打 2 挡 2。绝招隔一招才能再用。对手从第 7 回合起会越来越强。",
        "对手体力剩一半或更少时，花 3 能量就能收服。打赢也能收服，首领要先打败才能收服。新伙伴从幼年开始，出招获胜成长 +1，满 3、8 点进化。",
        "伙伴、成长和领队会一直保留。能量和两枚徽章只在本次远征有效。"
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
                val panel = petPanelWidth(maxWidth.value / zoom).dp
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
    private val page = game.book
    private val confirmation = game.confirming
    private val captured = game.captured
    private val energy = game.energy
    private val running = game.running

    // Two gesture callbacks can arrive before the next composition. In particular
    // an old "return" tap must not dismiss the new leave confirmation.
    private fun current() = game.scene == scene && game.selected == stop && game.turns == turn &&
        game.active.id == leader && game.book == page && game.confirming == confirmation &&
        game.captured == captured && game.energy == energy && game.running == running &&
        game.result == OrbitResult.PLAYING

    fun change(block: PetGame.() -> Unit) {
        if (current()) controls.change { game.block() }
    }

    fun spend(action: PetAction) {
        // No stale skill may open a math prompt over the reward or be applied
        // to a new opponent after a switch.
        if (!current()) return
        if (action == PetAction.INVITE) {
            if (!game.canInvite || game.confirming || game.book != null) return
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

/** A short gesture on entering a location, selecting a partner, or collecting a pet.
 * Read the phase in Canvas only. Frame work stops after the gesture and while paused. */
@Composable
internal fun petCue(event: Any, paused: Boolean, durationSeconds: Float = 1f): FloatState {
    val phase = remember(event, durationSeconds) { mutableFloatStateOf(0f) }
    LaunchedEffect(phase, paused) {
        if (paused || phase.floatValue >= durationSeconds) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (phase.floatValue < durationSeconds) {
            val now = withFrameNanos { it }
            // Keep the initial gesture smooth. The small, slow movements while
            // considering a move only need about 24 fresh poses a second.
            if (phase.floatValue > 1f && now - last < 40_000_000L) continue
            phase.floatValue = (phase.floatValue + (now - last).coerceIn(0L, 80_000_000L) / 1_000_000_000f)
                .coerceAtMost(durationSeconds)
            last = now
        }
    }
    return phase
}

@Composable
internal fun PetCommand(
    label: String, modifier: Modifier = Modifier, primary: Boolean = true, enabled: Boolean = true,
    subtitle: String? = null, fit: Boolean = false, onClick: () -> Unit
) {
    val shape = RoundedCornerShape(15.dp, 8.dp, 15.dp, 8.dp)
    val face = when {
        !enabled -> Color(0xFFDFE7DE)
        primary -> TrailBerry
        else -> TrailLeaf
    }
    val text = if (!enabled) Color(0xFF476568) else Color.White
    val compact = LocalCompactGameLabels.current
    Column(modifier.heightIn(min = 48.dp).clip(shape).background(face)
        .drawBehind {
            val dp = 1.dp.toPx()
            val edge = if (primary) Color(0xFF98234D) else Color(0xFF085656)
            if (enabled) {
                drawLine(edge, Offset(0f, size.height - dp), Offset(size.width, size.height - dp), 5 * dp)
                drawLine(Color.White.copy(.33f), Offset(6 * dp, 2 * dp), Offset(size.width - 6 * dp, 2 * dp), 1.5f * dp)
                if (size.width > 130 * dp && label.length <= 7 && fontScale < 1.4f) {
                    petPaw(Offset(15 * dp, center.y), 7 * dp, Color.White.copy(.27f))
                    petPaw(Offset(size.width - 15 * dp, center.y), 7 * dp, Color.White.copy(.27f))
                }
            }
        }
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(horizontal = 10.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        val font = if (compact && !primary) 14 else 15
        if (fit) OrbitFit(label, color = text, max = font, weight = FontWeight.Black)
        else Text(label, textAlign = TextAlign.Center, color = text, fontWeight = FontWeight.Black,
            fontSize = font.sp, lineHeight = 20.sp)
        if (subtitle != null) Text(subtitle, color = text, textAlign = TextAlign.Center,
            fontSize = 12.sp, lineHeight = 17.sp)
    }
}

private fun Modifier.petNotebook() = drawBehind {
    val dp = 1.dp.toPx()
    val h = size.height
    val w = size.width
    val rule = TrailLeaf.copy(.065f)
    for (i in 1..(h / (19 * dp)).toInt()) {
        val y = i * 19 * dp
        drawLine(rule, Offset(8 * dp, y), Offset(w, y), .8f * dp)
    }
    drawLine(TrailBerry.copy(.30f), Offset(7 * dp, 0f), Offset(7 * dp, h), dp)
    repeat((h / (27 * dp)).toInt()) { i ->
        val y = (16 + i * 27) * dp
        drawCircle(TrailInk, 2.4f * dp, Offset(4.2f * dp, y))
        drawLine(Color(0xFFB0D1BC), Offset(0f, y), Offset(4.4f * dp, y), 2.3f * dp, StrokeCap.Round)
    }
    if (fontScale <= 1.35f && w > 197 * dp) {
        val tab = Path().apply {
            moveTo(w - 27 * dp, 0f)
            lineTo(w - 27 * dp, 14 * dp)
            lineTo(w - 21 * dp, 10 * dp)
            lineTo(w - 15 * dp, 14 * dp)
            lineTo(w - 15 * dp, 0f)
            close()
        }
        drawPath(tab, TrailBerry)
    }
}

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
    BoxWithConstraints(modifier.clip(RoundedCornerShape(17.dp)).background(TrailInk)) {
        when {
            g.book != null -> PetBook(s)
            g.scene == PetScene.TRAIL -> PetMap(s)
            else -> PetBattleScale {
                // Leave space for both side paddings and a full line of attack intent.
                val twoLines = maxWidth < with(LocalDensity.current) { 14.sp.toDp() * 16 + 24.dp }
                PetArena(s, narrow = twoLines)
            }
        }
    }
}

@Composable
private fun PetPanel(s: PetSession, modifier: Modifier, roomy: Boolean = false) {
    val g = s.game
    val shape = RoundedCornerShape(7.dp, 18.dp, 18.dp, 7.dp)
    key(g.scene, g.selected, g.book, g.confirming, g.captured, g.result) {
        Column(modifier.clip(shape).background(TrailPaper).petNotebook().border(1.dp, TrailMist, shape)) {
            Column(Modifier.fillMaxWidth()
                .orbitScroll(rememberScrollState(), light = true, innerPadding = true)
                .padding(horizontal = 9.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                when {
                    g.result != OrbitResult.PLAYING -> {
                        PetLabel(if (g.result == OrbitResult.WON) "通关 · ${g.score} 星" else "第 ${g.turns} 回合结束", true)
                        PetLabel(g.summary)
                    }
                    g.confirming -> {
                        val flee = g.scene == PetScene.DUEL
                        PetLabel(if (flee) "撤回地图吗？" else "这次先不收服吗？", true)
                        PetLabel(if (flee) "本场下次从头开始，花掉的能量不退还。已拿的徽章都还在。"
                            else "本次远征将无法再收服它，下次重玩这一关可以再遇见。")
                        PetCommand(if (flee) "继续挑战" else "再想想", Modifier.fillMaxWidth()) {
                            s.change { cancel() }
                        }
                        PetCommand(if (flee) "撤回地图" else "先不收服", Modifier.fillMaxWidth(), primary = false) {
                            s.change { confirmLeave() }
                        }
                    }
                    g.book != null -> PetPage(s, checkNotNull(g.book))
                    g.scene == PetScene.TRAIL -> PetTrailInfo(s)
                    g.scene == PetScene.REWARD -> PetRewardInfo(s, roomy)
                    else -> PetDuelActions(s)
                }
            }
            if (roomy) {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    if (maxWidth >= 264.dp && maxHeight >= 116.dp) {
                        val tall = maxHeight >= 165.dp
                        PetBattleScale { PetFieldNote(s, tall) }
                    }
                }
            }
        }
    }
}

/** A single field-guide portrait in spare space. Never repeat the two arena
 * platforms here, or reveal the hidden peak resident before the gate. */
@Composable
private fun PetFieldNote(s: PetSession, tall: Boolean) {
    val g = s.game
    val book = g.book
    val hidden = g.hidden(g.selected)
    val reward = g.scene == PetScene.REWARD
    val fresh = reward && g.captured
    val recruit = reward && (fresh || g.canInvite)
    val pet = when {
        book != null -> PetRoster.all[book]
        recruit -> g.target
        else -> g.active
    }
    val form = if (recruit) 0 else g.journal.form(pet.id)
    val label = when {
        book != null -> "招式笔记"
        fresh -> "新伙伴"
        recruit -> "收服后"
        else -> "领队"
    }
    val skill = when (pet.gift) {
        PetGift.MEND -> "体力快用完时，出击还能回血"
        PetGift.BURST -> "多打 4 点，适合一招制胜"
        PetGift.AEGIS -> "挡 8 点伤害，重击来时用"
        PetGift.BREAK -> "专破护甲，破甲多打 7 点"
        PetGift.DAZE -> "对手睡一回合，不能还手"
        PetGift.RALLY -> "下一招多打 8 点，换宠也有效"
    }
    val tip = when {
        g.result != OrbitResult.PLAYING -> "图鉴和成长都会保留"
        book != null -> "在${PetTrail.regions[pet.habitat]}${if (pet.rare) "的秘境" else ""}可以遇见它"
        fresh -> "下次点图鉴，选它换上场"
        recruit -> "收服后从幼年开始成长"
        reward -> "出招获胜，满 3、8 点成长进化"
        hidden -> "通过关口才能看清首领"
        g.scene == PetScene.DUEL && g.cooling -> "用一次轻击或反击，绝招就能再用"
        g.strength < 0 -> g.alternative?.let { "我方被克制，图鉴换${g.journal.name(it.id)}" }
            ?: "我方被克制，留意受到的伤害"
        g.strength > 0 -> "我方克制，每招多打 3 点，少受 1 点"
        else -> "轻击省能量，遇重击用反击"
    }
    Column(Modifier.fillMaxSize().padding(start = 9.dp, end = 9.dp, bottom = 8.dp)
        .clip(RoundedCornerShape(13.dp)).background(TrailMist)
        .border(1.dp, TrailLeaf.copy(.4f), RoundedCornerShape(13.dp)),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.weight(.86f).fillMaxHeight()) {
                val d = size.minDimension * .96f
                drawCircle(TrailPaper, d * .5f)
                drawCircle(pet.type.paint.fur.copy(.22f), d * .458f)
                drawPet(pet, form, center, d)
                petSkillIcon(pet, center + Offset(.34f * d, .34f * d), .119f * d)
            }
            Column(Modifier.weight(1.25f).padding(start = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                OrbitFit("$label · ${pet.name(form)}", color = TrailBerry, max = 15)
                OrbitFit("${pet.type.title}系 · 克${pet.type.strongAgainst.title}系，怕${pet.type.weakAgainst.title}系",
                    color = TrailInk, max = 14)
                if (tall) OrbitFit(if (fresh) "来自${PetTrail.regions[pet.habitat]}" else "绝招 · ${pet.gift.title}",
                    color = TrailLeaf, max = 15)
            }
        }
        Column(Modifier.fillMaxWidth().background(TrailInk).padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            OrbitFit(if (tall) skill else "${pet.gift.title} · $skill", color = StarGold, max = 14)
            if (tall) OrbitFit(tip, color = TrailPaper, max = 13)
        }
    }
}

@Composable
internal fun PetLabel(value: String, title: Boolean = false, modifier: Modifier = Modifier) {
    Text(value, modifier.fillMaxWidth(), fontSize = when {
        !title -> 13.sp
        LocalCompactGameLabels.current -> 15.sp
        else -> 16.sp
    },
        lineHeight = if (title) 21.sp else 18.sp, color = if (title) TrailBerry else TrailInk,
        fontWeight = if (title) FontWeight.Black else FontWeight.Medium,
        textAlign = TextAlign.Center, style = OrbitHintStyle)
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
        Canvas(Modifier.fillMaxSize()) { petTrailMap(biome, petStops, cleared, rare, small) }
        if (small) {
            // At 320–395 dp the map has 155 dp: two 71.5 dp targets after the
            // side insets and gap. Leave the larger adaptive layouts intact.
            val slot = (maxWidth - 12.dp) / 2
            val paired = slot < 85.dp && slot >= maxOf(70.dp, labelMaxWidth)
            val diameter = if (paired) ((maxHeight - 16.dp) / 3 - labelHeight)
                .value.toInt().coerceIn(48, 56) else 48
            LazyVerticalGrid(if (paired) GridCells.Fixed(2) else GridCells.Adaptive(85.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items(PetStop.entries, key = { it.ordinal },
                    span = { GridItemSpan(if (paired && it == PetStop.PEAK) 2 else 1) }) { stop ->
                    PetMarker(s, stop, Modifier.fillMaxWidth(), diameter, paired)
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
private fun PetMarker(s: PetSession, stop: PetStop, modifier: Modifier, diameter: Int, paired: Boolean = false) {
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
    val markRare = paired && pet.rare && !hidden
    val label = listOf(stop.title, if (hidden) "未显现" else if (markRare) "稀有${pet.name(rank)}" else pet.name(rank),
        when { passed -> "已通过"; locked -> "未解锁"; else -> "可挑战" }).joinToString("，")
    Column(modifier.clip(RoundedCornerShape(18.dp))
        .semantics(mergeDescendants = true) { contentDescription = label; selected = chosen }
        .clickable(role = Role.Button) { s.change { focus(stop) } },
        horizontalAlignment = Alignment.CenterHorizontally) {
        val phase = if (chosen) petCue(stop, s.controls.paused) else null
        val tag = when {
            chosen -> TrailBerry
            passed -> TrailLeaf
            locked -> Color(0xFF485766)
            else -> TrailInk
        }
        Box(Modifier.size(diameter.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val d = size.minDimension
                val point = center + Offset(0f, d * .012f)
                val time = phase?.floatValue ?: 1f
                val wave = sin(PI * time).toFloat().coerceAtLeast(0f)
                if (chosen) {
                    drawCircle(TrailPaper.copy(.65f), .442f * d, center)
                    drawCircle(TrailPaper, .432f * d, center, style = Stroke(.066f * d))
                    drawCircle(TrailBerry, .433f * d, center, style = Stroke(.035f * d))
                    petSpark(Offset(.17f * d, .19f * d), d * (.07f + .024f * wave), StarGold)
                }
                petPlatform(point, d * .95f, g.trail.biome, chosen, locked)
                if (hidden) {
                    drawCircle(TrailInk.copy(.85f), d * .34f, center)
                    drawCircle(TrailInk.copy(.60f), d * .175f, center - Offset(d * .25f, 0f))
                    drawCircle(TrailInk.copy(.60f), d * .17f, center + Offset(d * .25f, d * .03f))
                } else {
                    drawPet(pet, rank, point, d * .94f, swing = wave * .67f, blink = time in 0.23f..0.32f)
                }
                if (passed) {
                    val badge = Offset(d * .83f, d * .22f)
                    drawCircle(TrailPaper, d * .118f, badge)
                    drawCircle(TrailLeaf, d * .10f, badge)
                    petPaw(badge, d * .075f, TrailPaper)
                }
            }
            if (hidden) Text("?", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
        }
        Row(Modifier.clearAndSetSemantics { }
            .background(tag, RoundedCornerShape(8.dp))
            .padding(horizontal = if (locked) 5.dp else 6.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (locked) {
                // The lock is part of the label. The whole stop still opens
                // the requirements, including when selected in the fog.
                Canvas(Modifier.size(12.dp)) {
                    val d = size.minDimension
                    val metal = if (chosen) TrailPaper else StarGold
                    drawArc(Color.White, 180f, 180f, false,
                        Offset(.27f * d, .10f * d), Size(.46f * d, .62f * d),
                        style = Stroke(.12f * d, cap = StrokeCap.Round))
                    drawRoundRect(metal, Offset(.12f * d, .39f * d), Size(.76f * d, .54f * d),
                        CornerRadius(.12f * d))
                    val key = tag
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
            Text(marker + stop.title, color = Color.White, fontWeight = FontWeight.Bold,
                fontSize = 12.sp, lineHeight = 16.sp)
            if (markRare) {
                Spacer(Modifier.width(1.dp))
                Canvas(Modifier.size(10.dp)) { petSpark(center, size.minDimension * .47f, StarGold) }
            }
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
        val known = if (g.journal.knows(g.target.id)) "已收服" else if (g.target.rare) "稀有" else "未收服"
        PetLabel(if (large) "${g.target.type.title}·$known·怕${g.target.type.weakAgainst.title}"
            else "${g.target.type.title}系 · $known · 怕${g.target.type.weakAgainst.title}系")
    }
    PetLabel(reason ?: if (large) selected.perk.removePrefix("拿到徽章后") else selected.perk)
    val summit = selected == PetStop.PEAK && reason == null
    PetCommand(when {
        cleared -> "已通过"
        reason != null -> "未解锁"
        summit -> "挑战首领 · ${g.visited - 1} 星"
        else -> "挑战${selected.title}"
    }, Modifier.fillMaxWidth(), enabled = reason == null && !cleared,
        subtitle = if (summit && g.visited < 4) "打赢就结束，想拿三星先走全图" else null) {
        s.change { enter(selected) }
    }
    PetCommand("图鉴与换宠", Modifier.fillMaxWidth(), primary = false,
        subtitle = if (large) "${g.journal.name(g.active.id)}·${g.active.type.title}系"
            else "领队  ${g.journal.name(g.active.id)} · ${g.active.type.title}系") {
        s.change { inspect(active.id) }
    }
    PetLabel(if (g.energy == 0) "答题攒能量，点地图选路" else "点地图看看其他路线。")
    Column(Modifier.fillMaxWidth().background(TrailMist, RoundedCornerShape(12.dp)).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        PetLabel("已走 ${g.visited}/5 处 · 走完得三星")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(5) { index ->
                Canvas(Modifier.weight(1f).height(9.dp)) {
                    val color = if (index < g.visited) TrailLeaf else Color(0xFF8CB9AC)
                    drawLine(color.copy(.65f), Offset(0f, center.y), Offset(size.width, center.y),
                        size.height * .23f, StrokeCap.Round)
                    drawCircle(TrailMist, size.height * .54f, center)
                    petPaw(center, size.height * .53f, color)
                }
            }
        }
        PetLabel(g.trail.route.goal)
    }
    if (!hidden && !cleared && reason == null && g.strength <= 0) {
        g.alternative?.let { ally ->
            val effect = if (ally.type == g.target.type.weakAgainst) "能克制对手" else "避开克制"
            PetLabel("图鉴里换上${g.journal.name(ally.id)}，$effect。")
        }
    }
    if (g.trail.biome > 0) PetLabel(g.trail.weather)
}

@Composable
private fun PetRewardInfo(s: PetSession, roomy: Boolean) {
    val g = s.game
    val won = g.selected == PetStop.PEAK
    PetLabel(if (g.captured) "${g.target.type.title}系新伙伴 · ${g.target.gift.title}" else "${g.selected.title}挑战成功", true)
    PetLabel(g.feedback)
    if (g.canInvite) {
        val cost = PetAction.INVITE.cost
        PetCommand(if (g.energy >= cost) "收服宠物 −$cost" else "答题攒能量",
            Modifier.fillMaxWidth(), subtitle = if (g.energy >= cost) "带走${g.target.baby}" else "收服还差 ${cost - g.energy} 能量") {
            s.spend(PetAction.INVITE)
        }
    } else PetLabel("图鉴已收集 ${g.journal.count}/${PetRoster.all.size}")
    PetCommand(if (g.canInvite) "跳过收服" else if (won) "完成远征" else "回到地图",
        Modifier.fillMaxWidth(), primary = !g.canInvite) { s.change { leave() } }
    if (!won) PetLabel(g.selected.perk)
    if (!roomy && g.captured) PetLabel("${g.target.gift.detail}。在图鉴里换它上场。")
}

@Composable
private fun PetBook(s: PetSession) {
    val g = s.game
    val selectedId = checkNotNull(g.book)
    val species = PetRoster.all.sortedBy { !g.journal.knows(it.id) }
    val grid = rememberLazyGridState(initialFirstVisibleItemIndex = species.indexOfFirst { it.id == selectedId })
    val cardWidth = with(LocalDensity.current) { maxOf(106.dp, 12.sp.toDp() * 6f + 8.dp) }
    LazyVerticalGrid(GridCells.Adaptive(cardWidth), modifier = Modifier.fillMaxSize()
        .background(Color(0xFFABCFC0)),
        state = grid, horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp), contentPadding = PaddingValues(6.dp)) {
        items(species, key = { it.id }) { pet ->
            val id = pet.id
            val known = g.journal.knows(id)
            val current = id == selectedId
            val label = when {
                g.active.id == id -> "领队"
                known -> "已收服"
                pet.rare -> "秘境"
                else -> "未收服"
            }
            val text = if (current) TrailBerry else TrailInk
            val form = g.journal.form(id)
            val shape = RoundedCornerShape(6.dp, 16.dp, 6.dp, 6.dp)
            val phase = if (current) petCue(id, s.controls.paused) else null
            Column(Modifier.clip(shape)
                .background(if (known || current) TrailPaper else Color(0xFFE6F0E8))
                .drawBehind {
                    val bar = if (current) TrailBerry else pet.type.paint.shade
                    drawRoundRect(bar, Offset(0f, 0f), Size(size.width * .48f, 4.dp.toPx()),
                        CornerRadius(2.dp.toPx()))
                    petPaw(Offset(size.width - 12.dp.toPx(), 13.dp.toPx()), 6.dp.toPx(),
                        if (known) bar else TrailInk.copy(.28f))
                }
                .border(if (current) 2.5.dp else 1.dp, if (current) TrailBerry else TrailLeaf.copy(.29f), shape)
                .semantics { selected = current }.clickable(role = Role.Button) { s.change { inspect(id) } }
                .padding(horizontal = 3.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(67.dp)) {
                    val time = phase?.floatValue ?: 1f
                    val wave = sin(PI * time).toFloat().coerceAtLeast(0f)
                    drawCircle(pet.type.paint.fur.copy(if (known) .23f else .10f), size.minDimension * .44f)
                    drawPet(pet, form, center, size.minDimension, swing = wave * .68f, blink = time in 0.32f..0.41f)
                }
                Text((if (current) "› " else "") + pet.name(form), color = text,
                    fontWeight = FontWeight.Black, fontSize = 14.sp, lineHeight = 18.sp)
                Text("${pet.type.title}系 · $label", color = if (current) TrailBerry else TrailLeaf,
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
    } else "在${PetTrail.regions[pet.habitat]}${if (pet.rare) "的秘境" else ""}能遇见它"
    PetLabel(status)
    PetLabel("${pet.gift.title} · ${pet.gift.detail}")
    if (known && g.active.id != id) PetCommand("换它上场", Modifier.fillMaxWidth()) {
        s.change { choose(id) }
    }
    PetCommand(if (g.scene == PetScene.DUEL) "返回对战" else "返回地图",
        Modifier.fillMaxWidth(), primary = !known || g.active.id == id) { s.change { cancel() } }
    PetLabel("属性克制 · 克${pet.type.strongAgainst.title}系，怕${pet.type.weakAgainst.title}系")
    if (g.scene == PetScene.DUEL) PetLabel("换宠不消耗回合，全队共用体力和绝招冷却。")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        repeat(3) { i ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.fillMaxWidth().height(58.dp)) {
                    petPlatform(center, size.minDimension, pet.habitat, known && i == form)
                    drawPet(pet, i, center, size.minDimension)
                }
                Text(pet.name(i), color = if (known && i == form) TrailBerry else TrailInk, fontSize = 12.sp, lineHeight = 16.sp,
                    textAlign = TextAlign.Center, fontWeight = if (known && i == form) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}
