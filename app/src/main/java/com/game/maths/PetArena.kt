package com.game.maths

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val skyText = Color(0xFFFDF1D5)
private val skyPanel = Color(0xF2253453)
private val teamColor = Color(0xFF77F4C0)
private val foeColor = Color(0xFFFFA080)

@Composable
internal fun PetArena(s: PetSession) {
    val g = s.game
    val enlarged = LocalDensity.current.fontScale >= 1.25f
    val player = g.active
    val form = g.journal.form(player.id)
    val target = g.target
    val otherForm = g.battleForm
    val action = g.queued
    val frame = g.frame
    val biome = g.trail.biome
    val won = g.scene == PetScene.REWARD
    val joining = g.captured
    val forecast = action?.let(g::forecast)
    val counter = action != null && action != PetAction.INVITE && forecast != null &&
        !forecast.stun && forecast.hit < g.targetHp
    val takesHit = (forecast?.taken ?: 0) > 0
    val relationship = when {
        g.strength > 0 -> "我方克制"
        g.strength < 0 -> "对方克制"
        else -> "势均力敌"
    }
    Canvas(Modifier.fillMaxSize()) { petLandscape(biome) }
    Column(Modifier.fillMaxSize().padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!won) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PetHealth("${g.journal.name(player.id)} · ${player.type.title}", g.hp, PetGame.HEALTH,
                    teamColor, Modifier.weight(1f))
                PetHealth("${g.targetName} · ${target.type.title}", g.targetHp, g.maxTargetHp,
                    foeColor, Modifier.weight(1f))
            }
        } else {
            Text(if (joining) "新伙伴 · ${target.baby}" else "${g.targetName}认可了你！",
                color = StarGold, fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.CenterHorizontally)
                    .background(skyPanel, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 5.dp))
        }
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val w = size.width
            val h = size.height
            val d = minOf(w * .43f, h * .96f)
            val time = frame.toFloat() / PetGame.FRAMES
            val a = (time * 2f).coerceIn(0f, 1f)
            val b = (time * 2f - 1f).coerceIn(0f, 1f)
            val cast = sin(a * PI).toFloat()
            val reply = if (counter) sin(b * PI).toFloat() else 0f
            val left = Offset(w * .245f, h * .53f)
            val right = Offset(w * .755f, h * .49f)
            for (center in listOf(left, right)) {
                drawOval(SpaceInk.copy(.35f), center + Offset(-.51f * d, .324f * d), Size(d * 1.02f, d * .17f))
                drawOval(skyText.copy(.83f), center + Offset(-.5f * d, .30f * d), Size(d, d * .162f))
            }
            drawPet(player, form, left + Offset(cast * .10f * d, -cast * .05f * d), d,
                hurt = counter && b > .67f && takesHit, swing = cast)
            val friend = won || action == PetAction.INVITE
            drawPet(target, if (joining) 0 else otherForm, right + Offset(-reply * .10f * d, -reply * .05f * d),
                if (won && joining) d * .93f else d, facingLeft = true,
                hurt = !friend && a >= .68f && b < .23f, swing = reply)
            if (friend) {
                val glow = if (won) 1f else time
                repeat(7) { i ->
                    val angle = i * .89f + glow
                    val p = right + Offset(cos(angle) * .48f * d, sin(angle) * .43f * d)
                    petSpark(p, d * .06f * glow, StarGold)
                }
                petSpark(center, d * (.11f + .04f * glow), teamColor)
            } else if (action != null) {
                if (time <= .50f) petProjectile(left, right, player.type, a, d, action == PetAction.GIFT)
                if (time > .50f && counter) {
                    petProjectile(right, left, target.type, b, d, false)
                    if (action == PetAction.PARRY || action == PetAction.GIFT && player.gift == PetGift.AEGIS) {
                        drawArc(teamColor, -47f, 95f, false, left - Offset(.5f * d, .5f * d), Size(d, d),
                            style = Stroke(.043f * d, cap = StrokeCap.Round))
                    }
                }
            } else petSpark(center, d * .088f, StarGold)
        }
        val line = when {
            won -> "本关已结伴 ${g.joined} 位"
            action != null -> when (action) {
                PetAction.INVITE -> "正在邀请伙伴"
                PetAction.PARRY -> "架起护盾"
                PetAction.GIFT -> player.gift.title
                PetAction.POKE -> "轻击"
            }
            else -> "${g.weatherText ?: relationship} · 对手${g.intentText}"
        }
        Column(Modifier.fillMaxWidth().background(skyPanel, RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (enlarged) line.replace(" ", "") else line, color = StarGold, fontSize = 14.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            if (!won) {
                // Keep both lines throughout the turn so the sprites do not
                // jump or change size when the previous result is replaced.
                val detail = when {
                    action == PetAction.INVITE -> "消耗 ${action.cost} 能量"
                    forecast != null -> "本次打出 ${forecast.hit}，受到 ${forecast.taken}"
                    g.feedback.isNotEmpty() -> g.feedback
                    else -> "反击能挡 10 点，换宠不费能量"
                }
                Text(if (enlarged) detail.replace(" ", "") else detail, color = skyText, fontSize = 12.sp, lineHeight = 16.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
    }
}

private fun DrawScope.petProjectile(
    from: Offset, to: Offset, type: PetType, progress: Float, diameter: Float, strong: Boolean
) {
    val radius = diameter * if (strong) .12f else .071f
    fun pos(t: Float) = from + (to - from) * (.18f + .65f * t) -
        Offset(0f, sin(t * PI).toFloat() * diameter * .165f)
    for (i in 3 downTo 1) {
        val tail = pos((progress - .09f * i).coerceAtLeast(0f))
        drawCircle(type.paint.glow.copy(.65f), radius * (1f - .18f * i), tail)
    }
    val point = pos(progress)
    drawCircle(type.paint.shade, radius, point)
    drawCircle(type.paint.fur, radius * .85f, point)
    petSpark(point, radius * .77f, type.paint.glow)
    if (progress > .72f) {
        repeat(7) { i ->
            val offset = Offset(cos(i * .89f), sin(i * .89f))
            drawLine(type.paint.glow, point + offset * radius, point + offset * radius * 1.68f,
                radius * .26f, StrokeCap.Round)
        }
    }
}

@Composable
private fun PetHealth(name: String, now: Int, maximum: Int, tint: Color, modifier: Modifier) {
    val heading = if (LocalDensity.current.fontScale >= 1.25f) name.replace(" · ", "·") + "\n" else "$name  "
    Column(modifier.background(skyPanel, RoundedCornerShape(12.dp)).padding(horizontal = 8.dp, vertical = 5.dp)) {
        Text("$heading$now/$maximum", color = Color.White, fontSize = 14.sp,
            fontWeight = FontWeight.Bold, lineHeight = 18.sp)
        Spacer(Modifier.height(3.dp))
        Box(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF495873))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(now.toFloat() / maximum).background(tint))
        }
    }
}

@Composable
internal fun PetDuelActions(s: PetSession) {
    val g = s.game
    val enlarged = LocalDensity.current.fontScale >= 1.25f
    val invite = g.canInvite
    val know = g.journal.knows(g.target.id)
    val primary = when {
        invite -> PetAction.INVITE
        g.intent == PetIntent.CRASH && g.forecast(PetAction.POKE).hit < g.targetHp -> PetAction.PARRY
        else -> PetAction.POKE
    }
    PetLabel(when {
        g.running -> "星宠正在出招…"
        g.energy < 2 -> if (enlarged) "先答题攒能量" else "先答题攒能量，再选招式"
        g.rally -> if (enlarged) "下招多打 8" else "同心舞生效 · 下招多打 8"
        invite -> if (enlarged) "可以邀请结伴了" else "可以邀请它加入队伍了"
        else -> if (enlarged) "看预告选招式" else "看预告选招式 · 消耗能量"
    })
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        PetSkill(s, PetAction.POKE, "轻击", primary, Modifier.weight(1f))
        PetSkill(s, PetAction.PARRY, "反击", primary, Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically) {
        PetSkill(s, PetAction.GIFT, g.active.gift.title, primary, Modifier.weight(1f))
        GardenButton("图鉴", Modifier.weight(1f), primary = false, enabled = !g.running, subtitle = "换星宠") {
            s.change { inspect(active.id) }
        }
    }
    // A low-HP target opens the same invitation slot. It must never replace
    // an existing control under the player's finger during the opponent's turn.
    if (!know && g.selected != PetStop.PEAK) {
        val label = when {
            g.running -> "出招中"
            !invite -> "体力降到 ${g.maxTargetHp / 2} 可邀请"
            g.energy < PetAction.INVITE.cost -> "答题攒能量"
            else -> "邀请结伴 −${PetAction.INVITE.cost}"
        }
        GardenButton(label, Modifier.fillMaxWidth(), enabled = invite) { s.spend(PetAction.INVITE) }
    }
    PetLabel("${g.active.gift.title} · ${g.active.gift.detail}")
    if (!know) PetLabel(if (g.selected == PetStop.PEAK) "击败首领后，花 3 能量邀请它。"
        else "邀请花 3 能量，获胜后也能邀请。")
    GardenButton("撤回地图", Modifier.fillMaxWidth(), primary = false, enabled = !g.running) {
        s.change { leave() }
    }
}

@Composable
private fun PetSkill(
    s: PetSession, action: PetAction, name: String, primary: PetAction, modifier: Modifier
) {
    val g = s.game
    val f = g.forecast(action)
    val enlarged = LocalDensity.current.fontScale >= 1.25f
    val hint = when {
        g.running -> "出招中"
        action == PetAction.GIFT && g.cooling -> if (enlarged) "冷却 1 轮" else "冷却 1 回合"
        g.energy < action.cost -> "点此答题"
        f.hit >= g.targetHp -> if (enlarged) "打${f.hit}制胜" else "打 ${f.hit} · 制胜"
        enlarged -> "打${f.hit}受${f.taken}"
        else -> "打${f.hit}  受${f.taken}"
    }
    if (!enlarged) {
        GardenButton("$name −${action.cost}", modifier, primary == action,
            enabled = g.available(action), subtitle = hint) { s.spend(action) }
        return
    }
    // Keep a stable two-by-two command grid even when a two-digit forecast
    // replaces the shorter prompt. Reserve one line for the cost.
    val best = action == primary
    val enabled = g.available(action)
    Button(onClick = { s.spend(action) }, modifier = modifier, enabled = enabled,
        shape = RoundedCornerShape(15.dp),
        border = if (!enabled) null else BorderStroke(1.5.dp, if (best) Color(0xFFBB7E27) else SpaceInk),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (best) StarGold else Color(0xFF34486B),
            contentColor = if (best) SpaceInk else Color.White,
            disabledContainerColor = Color(0xFF52627C), disabledContentColor = Color.White),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(name, color = if (enabled && !best) StarGold else Color.Unspecified, fontWeight = FontWeight.Black,
                fontSize = 14.sp, lineHeight = 18.sp)
            Text("能量 −${action.cost}\n$hint", textAlign = TextAlign.Center,
                fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.sp)
        }
    }
}
