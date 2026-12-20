package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val skyText = TrailPaper
private val skyPanel = Color(0xF2194C50)
private val teamColor = Color(0xFF77F4C0)
private val foeColor = Color(0xFFFF8E9B)

@Composable
internal fun PetArena(s: PetSession, narrow: Boolean) {
    val g = s.game
    val enlarged = LocalDensity.current.fontScale >= 1.25f
    val target = g.target
    val otherForm = g.battleForm
    val action = g.queued
    val frame = g.frame
    val biome = g.trail.biome
    val won = g.scene == PetScene.REWARD
    val result = g.result
    val joining = g.captured
    val waiting = s.controls.paused || g.confirming
    // An earlier party member can evolve when a different pet finishes the fight.
    // Keep only the visual before/after comparison, never persist a replay flag.
    val before = remember(g, g.selected) { IntArray(PetRoster.all.size, g.journal::form) }
    val leader = g.active
    val promoted = if (won) {
        val id = leader.id
        if (g.journal.form(id) > before[id]) id
        else before.indices.firstOrNull { before[it] >= 0 && g.journal.form(it) > before[it] }
    } else null
    val player = if (promoted == null) leader else PetRoster.all[promoted]
    val form = g.journal.form(player.id)
    val evolving = promoted != null
    val choosing = !won && action == null && result == OrbitResult.PLAYING
    val entry = if (g.turns == 0) 1f else 0f
    val gesture = when {
        won -> petCue(player.id, waiting)
        choosing -> petCue(player.id, waiting, entry + PET_REST_SECONDS)
        else -> null
    }
    val arrival = if (joining) petCue(target.id, waiting) else null
    val forecast = action?.let(g::forecast)
    val turn = if (action != null && forecast != null)
        PetTurn(action, player.gift.takeIf { action == PetAction.GIFT }, g.intent, forecast, g.targetHp)
    else null
    val relationship = when {
        g.strength > 0 -> "我方克制"
        g.strength < 0 -> "对方克制"
        else -> "势均力敌"
    }
    Canvas(Modifier.fillMaxSize()) { petLandscape(biome) }
    Column(Modifier.fillMaxSize().padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!won) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PetHealth("我方", g.journal.name(player.id), player.type.title,
                    turn?.playerHealth(g.hp, frame) ?: g.hp, PetGame.HEALTH, teamColor, Modifier.weight(1f))
                PetHealth("对手", g.targetName, target.type.title,
                    turn?.targetHealth(frame) ?: g.targetHp, g.maxTargetHp, foeColor, Modifier.weight(1f))
            }
        } else {
            Text(when {
                joining -> "收服成功 · ${target.baby}"
                evolving -> "进化成功 · ${player.name(form)}"
                else -> "${g.targetName}认可了你！"
            }, color = TrailPaper, fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.CenterHorizontally)
                    .background(TrailBerry, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 5.dp))
        }
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val w = size.width
            val h = size.height
            val d = minOf(w * .404f, h * .87f)
            if (d <= 0f) return@Canvas
            val left = Offset(w * .244f, h * .535f)
            val right = Offset(w * .756f, h * .493f)
            petPlatform(left, d, biome)
            petPlatform(right, d, biome)
            if (turn != null) {
                val time = frame + s.controls.frameFraction()
                petExchange(player, form, target, otherForm, left, right, d, turn, time)
            } else {
                val t = gesture?.floatValue ?: 1f
                val greeting = arrival?.floatValue ?: 1f
                val resting = choosing && t >= entry
                val hero = when (result) {
                    OrbitResult.LOST -> {
                        val end = s.controls.finishTicks()
                        PetPose(load = petEase(end, 0f, 4f), blink = true,
                            recoil = .46f * petBeat(end, 0f, 1.5f, 5f))
                    }
                    OrbitResult.WON -> petRewardPose(s.controls.finishTicks() / 6f, true, false)
                    else -> if (won) {
                        petRewardPose(t, evolving || !joining, evolving)
                    } else if (resting) {
                        petRestPose(player, t - entry, false)
                    } else {
                        PetPose(load = .32f * petBeat(t, 0f, .16f, .4f),
                            reach = .52f * petBeat(t, .16f, .36f, .89f), blink = t in 0.16f..0.24f)
                    }
                }
                val opponent = when {
                    joining -> petRewardPose(greeting, true, false)
                    won -> petRewardPose(t, false, false)
                    resting -> petRestPose(target, t - entry, true)
                    result != OrbitResult.PLAYING -> PetPose()
                    else -> PetPose(load = .4f * petBeat(t, .42f, .71f, .96f), blink = t in 0.67f..0.75f)
                }
                if (evolving) petBloom(left, d, t, StarGold)
                if (joining) petBloom(right, d, greeting, TrailCoral)
                drawPet(player, form, left, d, pose = hero)
                drawPet(target, if (joining) 0 else otherForm, right,
                    if (joining) d * .93f else d, facingLeft = true, pose = opponent)
                if (joining) petFriendship(center, right, d, greeting)
                else if (won) petSpark(center, d * (.081f + .038f * hero.cheer), teamColor)
            }
        }
        val line = when {
            result == OrbitResult.LOST -> "全队体力用完了"
            won -> "本关已收服 ${g.joined} 只"
            action != null -> when (action) {
                PetAction.INVITE -> "正在收服宠物"
                PetAction.PARRY -> "架起护盾"
                PetAction.GIFT -> player.gift.title
                PetAction.POKE -> "轻击"
            }
            narrow -> "${g.weatherText ?: relationship}\n对手${g.intentText}".replace(" ", "")
            else -> "${g.weatherText ?: relationship} · 对手${g.intentText}"
        }
        // minLines measures placeholder glyphs. Two real lines in the Chinese
        // fallback font can be taller, making the stage jump on a short move.
        // Reserve both text rows in sp and let longer battle logs expand.
        val hintHeight = with(LocalDensity.current) {
            if (won) 0.dp else (20.sp.toDp() + 18.sp.toDp()) * (if (narrow) 2 else 1)
        }
        Column(Modifier.fillMaxWidth().background(skyPanel, RoundedCornerShape(13.dp, 6.dp, 13.dp, 6.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp).heightIn(min = hintHeight),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (enlarged) line.replace(" ", "") else line, color = if (choosing && g.intent == PetIntent.CRASH)
                Color(0xFFFFB5B6) else teamColor, fontSize = 14.sp, lineHeight = 18.sp,
                style = OrbitHintStyle,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            if (!won) {
                // Keep both lines throughout the turn so the sprites do not
                // jump or change size when the previous result is replaced.
                val detail = when {
                    action == PetAction.INVITE -> "消耗 ${action.cost} 能量"
                    forecast != null -> "本次打出 ${forecast.hit}，受到 ${forecast.taken}"
                    g.feedback.isNotEmpty() -> g.feedback
                    else -> "反击遇重击挡10，平时挡2"
                }
                Text(if (enlarged) detail.replace(" ", "") else detail, color = skyText, fontSize = 12.sp, lineHeight = 16.sp,
                    style = OrbitHintStyle,
                    textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
    }
}

// A 395 dp split pane leaves each pet only ~52 dp of text. Reserve the
// second line by width, not by current HP, so a hit never moves the arena.
internal fun petHealthLines(
    side: String, name: String, element: String, now: Int, maximum: Int, roomEm: Float
): Pair<String, String?> {
    if (roomEm < 9.5f) return name to "$element $now/$maximum"
    val compact = "$name·$element"
    val title = when {
        roomEm >= 15f -> "$side  $name · $element"
        roomEm >= compact.length + 6.8f -> "$side $compact"
        else -> compact
    }
    return "$title  $now/$maximum" to null
}

@Composable
private fun PetHealth(
    side: String, name: String, element: String, now: Int, maximum: Int, tint: Color, modifier: Modifier
) {
    val shape = RoundedCornerShape(13.dp, 5.dp, 13.dp, 5.dp)
    Column(modifier.clip(shape).background(skyPanel).drawBehind {
        drawLine(tint, Offset(2.dp.toPx(), 0f), Offset(2.dp.toPx(), size.height), 4.dp.toPx())
    }.padding(horizontal = 8.dp, vertical = 5.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Keep HP and element intact on the narrowest split screen.
            val em = with(LocalDensity.current) { 10.sp.toDp() }
            val (first, second) = petHealthLines(side, name, element, now, maximum, maxWidth / em)
            if (second != null) {
                Column(Modifier.fillMaxWidth().clearAndSetSemantics {
                    contentDescription = "$side $name · $element  $now/$maximum"
                }, horizontalAlignment = Alignment.CenterHorizontally) {
                    OrbitFit(first, color = Color.White, max = 12, min = 10)
                    OrbitFit(second, color = tint, max = 12, min = 10)
                }
            } else {
                OrbitFit(first, color = Color.White, max = 14, min = 10)
            }
        }
        Spacer(Modifier.height(3.dp))
        Canvas(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF35656A))) {
            val width = size.width * (now.toFloat() / maximum).coerceIn(0f, 1f)
            drawRect(tint, size = Size(width, size.height))
            drawRect(Color.White.copy(.32f), size = Size(width, size.height * .37f))
            for (i in 1..4) {
                val x = size.width * i / 5f
                drawLine(TrailInk.copy(.55f), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
            }
        }
    }
}

@Composable
internal fun PetDuelActions(s: PetSession) {
    val g = s.game
    val invite = g.canInvite
    val know = g.journal.knows(g.target.id)
    val primary = g.suggestion
    PetBattleScale {
        val tip = when {
            g.running -> "宠物正在出招…"
            primary == null -> "出招会输，换宠或撤回"
            g.energy < primary.cost -> "点上方答题攒能量"
            invite -> "可以收服宠物了"
            g.rally -> "同心舞 · 下招多打 8"
            primary == PetAction.PARRY && g.intent == PetIntent.CRASH -> "重击来了！反击挡 10"
            primary == PetAction.GIFT -> "试试${g.active.gift.title}"
            else -> "看预告选招式"
        }
        // Changing turns must not move any of the four commands under a finger.
        Box(Modifier.fillMaxWidth().heightIn(min = with(LocalDensity.current) { 18.sp.toDp() }),
            contentAlignment = Alignment.Center) {
            OrbitFit(tip, color = TrailInk, max = 13, weight = FontWeight.Medium)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val density = LocalDensity.current
            val gap = 5.dp
            val label = (maxWidth - gap) / 2 - 4.dp
            val room = label / with(density) { 10.sp.toDp() }
            val giftRows = petHintRows(room, PetAction.GIFT, g.trail.biome)
            val basicRows = petHintRows(room, PetAction.POKE, g.trail.biome)
            val bookHeight = with(density) { 19.sp.toDp() + 17.sp.toDp() * giftRows + 8.dp }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    PetSkill(s, PetAction.POKE, "轻击", primary, basicRows, Modifier.weight(1f))
                    PetSkill(s, PetAction.PARRY, "反击", primary, basicRows, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically) {
                    PetSkill(s, PetAction.GIFT, g.active.gift.title, primary, giftRows, Modifier.weight(1f))
                    PetCommand("图鉴", Modifier.weight(1f).heightIn(min = bookHeight), primary = primary == null,
                        enabled = !g.running, subtitle = "换宠") { s.change { inspect(active.id) } }
                }
            }
        }
        // A low-HP target opens the same invitation slot. It must never replace
        // an existing control under the player's finger during the opponent's turn.
        if (!know && g.selected != PetStop.PEAK) {
            val label = when {
                g.running -> "出招中"
                !invite -> "体力降到 ${g.maxTargetHp / 2} 可收服"
                g.energy < PetAction.INVITE.cost -> "答题攒能量"
                else -> "收服宠物 −${PetAction.INVITE.cost}"
            }
            PetCommand(label, Modifier.fillMaxWidth(), enabled = invite, fit = true) { s.spend(PetAction.INVITE) }
        }
    }
    PetLabel(if (g.cooling && !g.running) "用一次轻击或反击，绝招就能再用"
        else "${g.active.gift.title} · ${g.active.gift.detail}")
    PetCommand("撤回地图", Modifier.fillMaxWidth(), primary = false, enabled = !g.running) {
        s.change { leave() }
    }
    if (!know) PetLabel(if (g.selected == PetStop.PEAK) "击败首领后，花 3 能量收服它。"
        else "收服花 3 能量，获胜后也能收服。")
    PetLabel("反击遇重击打 6 挡 10，平时打 2 挡 2。换宠不花能量。")
}

// A three-value forecast (hit, recovery, return hit) can need two lines.
// Reserve space throughout the fight, including cooldown and the enemy turn.
// The tide can add recovery to either basic move as well as the special.
internal fun petHintRows(roomEm: Float, action: PetAction, biome: Int): Int =
    if (roomEm < 6.75f && (action == PetAction.GIFT || biome == 1)) 2 else 1

internal fun PetGame.skillHint(action: PetAction, enlarged: Boolean, rows: Int = 1): String {
    if (running) return "出招中"
    if (action == PetAction.GIFT && cooling) return "休息 1 回合"
    val f = forecast(action)
    return when {
        f.taken >= hp + f.heal -> "这招会输"
        energy < action.cost -> "答题·打${f.hit}"
        f.hit >= targetHp -> if (enlarged) "打${f.hit}制胜" else "打 ${f.hit} · 制胜"
        // Recovery is capped at missing HP, then the opponent's reply lands.
        f.heal > 0 -> "打${f.hit}" + (if (rows > 1) "\n" else "") + "回${f.heal}受${f.taken}"
        enlarged -> "打${f.hit}受${f.taken}"
        else -> "打${f.hit}  受${f.taken}"
    }
}

@Composable
private fun PetSkill(
    s: PetSession, action: PetAction, name: String, primary: PetAction?, rows: Int, modifier: Modifier
) {
    val g = s.game
    val enlarged = LocalDensity.current.fontScale >= 1.25f
    val hint = g.skillHint(action, enlarged || rows > 1, rows)
    // The cost and name share a line so invitations stay in reach on short screens.
    val best = action == primary
    val enabled = g.available(action)
    val edge = when (action) {
        PetAction.POKE -> Color(0xFFCB6348)
        PetAction.PARRY -> Color(0xFF168983)
        else -> g.active.type.paint.shade
    }
    val resting = action == PetAction.GIFT && g.cooling && !g.running
    val bg = if (resting) Color(0xFFE0E5F2) else if (!enabled) Color(0xFFDFE7DE) else if (best) TrailBerry else TrailMist
    val text = if (!enabled) Color(0xFF476568) else if (best) Color.White else TrailInk
    val shape = RoundedCornerShape(13.dp, 5.dp, 13.dp, 5.dp)
    Column(modifier.heightIn(min = 51.dp).clip(shape).background(bg)
        .border(1.25.dp, if (best) Color(0xFF98234D) else if (enabled) edge else bg, shape)
        .drawBehind {
            val ink = if (best) Color.White else if (enabled) edge else TrailInk
            val r = minOf(size.height, size.width) * .22f
            val at = Offset(size.width * .84f, size.height * .40f)
            val tint = ink.copy(.13f)
            when (action) {
                PetAction.POKE -> petPaw(at, r, tint)
                PetAction.PARRY -> {
                    drawArc(tint, 0f, 180f, false, at - Offset(r * .79f, r), Size(1.58f * r, 2f * r),
                        style = Stroke(r * .36f))
                    drawLine(tint, at - Offset(r * .79f, 0f), at + Offset(0f, -.84f * r), .36f * r)
                    drawLine(tint, at + Offset(r * .79f, 0f), at + Offset(0f, -.84f * r), .36f * r)
                }
                else -> if (resting) {
                    drawCircle(Color(0xFF6577A4).copy(.20f), r, at)
                    drawCircle(bg, .83f * r, at + Offset(.4f * r, -.32f * r))
                } else if (size.width > 154.dp.toPx() * fontScale) {
                    petSkillIcon(g.active, Offset(size.width - r * 1.36f, center.y), r * .92f)
                } else for (i in 0..3) rotate(45f * i, at) {
                    drawLine(tint, at - Offset(0f, r), at + Offset(0f, r), r * .29f)
                }
            }
        }
        .clickable(enabled = enabled, role = Role.Button) { s.spend(action) }
        .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        OrbitFit("$name −${action.cost}",
            Modifier.heightIn(min = with(LocalDensity.current) { 19.sp.toDp() }).wrapContentHeight(),
            color = text, max = if (enlarged) 13 else 15, min = 10, weight = FontWeight.Black)
        Column(Modifier.height(with(LocalDensity.current) { 17.sp.toDp() * rows }),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            for (line in remember(hint) { hint.lines() }) {
                OrbitFit(line, color = text, max = 12, min = 10, weight = FontWeight.Normal)
            }
        }
    }
}
