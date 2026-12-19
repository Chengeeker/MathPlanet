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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val skyText = TrailPaper
private val skyPanel = Color(0xF2194C50)
private val teamColor = Color(0xFF77F4C0)
private val foeColor = Color(0xFFFF8E9B)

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
    val entryForm = remember(g, player.id, g.selected) { form }
    val evolving = won && !joining && form > entryForm
    val gesture = petCue(Triple(player.id, won, joining), s.controls.paused || g.confirming || action != null)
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
            val d = minOf(w * .43f, h * .91f)
            if (d <= 0f) return@Canvas
            val time = frame.toFloat() / PetGame.FRAMES
            val a = (time * 2f).coerceIn(0f, 1f)
            val b = (time * 2f - 1f).coerceIn(0f, 1f)
            val idle = if (action == null) gesture.floatValue else 1f
            val wave = sin(PI * idle).toFloat().coerceAtLeast(0f)
            val cast = sin(a * PI).toFloat().coerceAtLeast(0f)
            val reply = if (counter) sin(b * PI).toFloat().coerceAtLeast(0f) else 0f
            val defending = action == PetAction.PARRY || action == PetAction.GIFT && player.gift == PetGift.AEGIS
            val brace = if (defending) minOf(1f, a * 2f, (1f - b) * 5f) else 0f
            val left = Offset(w * .245f, h * .533f)
            val right = Offset(w * .755f, h * .473f)
            petPlatform(left, d, biome)
            petPlatform(right, d, biome)
            if (evolving || joining) {
                val focus = if (joining) right else left
                for (i in 0..9) rotate(idle * 68f + 36f * i, focus) {
                    val beam = Path().apply {
                        moveTo(focus.x, focus.y)
                        lineTo(focus.x - d * .064f, focus.y - d * .56f)
                        lineTo(focus.x + d * .064f, focus.y - d * .56f)
                        close()
                    }
                    drawPath(beam, TrailPaper.copy(.47f * wave))
                }
            }
            val lunge = if (defending) 0f else cast
            val hit = counter && b > .67f && takesHit
            drawPet(player, if (evolving && idle < .43f) entryForm else form,
                left + Offset((lunge * .105f - if (hit) .038f else 0f) * d, -lunge * .062f * d), d,
                hurt = hit, swing = lunge + wave * .46f, brace = brace,
                blink = idle in 0.21f..0.31f, cheer = if (won) wave else 0f)
            val friend = won || action == PetAction.INVITE
            drawPet(target, if (joining) 0 else otherForm, right + Offset(-reply * .10f * d, -reply * .05f * d),
                if (won && joining) d * .93f else d, facingLeft = true,
                hurt = !friend && a >= .68f && b < .23f, swing = reply + wave * .36f,
                blink = idle in 0.57f..0.67f || forecast?.stun == true && b > 0f,
                cheer = if (friend) maxOf(cast, wave) else 0f)
            if (friend) {
                val glow = if (won) 1f + wave * .3f else time
                val focus = if (evolving) left else right
                repeat(7) { i ->
                    val angle = i * .89f + (if (won) idle else time) * 2.6f
                    val p = focus + Offset(cos(angle) * .48f * d, sin(angle) * .43f * d)
                    petSpark(p, d * .06f * glow, StarGold)
                }
                if (joining || action == PetAction.INVITE) {
                    val point = center + Offset(0f, -d * .10f * wave)
                    drawCircle(TrailPaper, d * .112f, point)
                    petPaw(point, d * (.08f + .024f * wave), TrailBerry)
                    if (!won) {
                        drawArc(TrailPaper, -90f, 360f * time, false, right - Offset(.44f * d, .44f * d),
                            Size(.88f * d, .88f * d), style = Stroke(.04f * d, cap = StrokeCap.Round))
                    }
                } else petSpark(center, d * (.11f + .04f * glow), teamColor)
            } else if (action != null) {
                if (time <= .50f) petProjectile(left, right, player.type, a, d, action == PetAction.GIFT)
                if (action == PetAction.GIFT) petGiftCue(left, right, d, time, player.gift)
                if (time > .50f && counter) {
                    petProjectile(right, left, target.type, b, d, false)
                }
                if (brace > 0f) petGuard(left + Offset(d * .355f, d * .055f), d * brace)
            } else petSpark(center, d * .088f, StarGold)
        }
        val line = when {
            won -> "本关已收服 ${g.joined} 只"
            action != null -> when (action) {
                PetAction.INVITE -> "正在收服宠物"
                PetAction.PARRY -> "架起护盾"
                PetAction.GIFT -> player.gift.title
                PetAction.POKE -> "轻击"
            }
            else -> "${g.weatherText ?: relationship} · 对手${g.intentText}"
        }
        Column(Modifier.fillMaxWidth().background(skyPanel, RoundedCornerShape(13.dp, 6.dp, 13.dp, 6.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (enlarged) line.replace(" ", "") else line, color = if (g.intent == PetIntent.CRASH && !won && action == null)
                Color(0xFFFFB5B6) else teamColor, fontSize = 14.sp, lineHeight = 18.sp,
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
                    textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
    }
}

private fun DrawScope.petGuard(point: Offset, d: Float) {
    val shield = Path().apply {
        val x = point.x
        val y = point.y
        moveTo(x, y - .21f * d)
        lineTo(x + .14f * d, y - .14f * d)
        quadraticTo(x + .14f * d, y + .12f * d, x, y + .206f * d)
        quadraticTo(x - .14f * d, y + .12f * d, x - .14f * d, y - .14f * d)
        close()
    }
    drawPath(shield, TrailLeaf.copy(.91f))
    drawPath(shield, TrailPaper, style = Stroke(d * .021f))
    petPaw(point, .08f * d, teamColor)
}

private fun DrawScope.petGiftCue(left: Offset, right: Offset, d: Float, t: Float, gift: PetGift) {
    val scale = sin(PI * t).toFloat().coerceAtLeast(0f)
    if (scale <= .03f) return
    val r = d * .045f * scale
    when (gift) {
        PetGift.MEND, PetGift.RALLY -> for (i in 0..3) {
            val at = left + Offset((i * .18f - .28f) * d, (.18f - .63f * t + i % 2 * .14f) * d)
            if (gift == PetGift.RALLY) petSpark(at, r * 1.2f, StarGold) else {
                drawCircle(TrailLeaf, r * 1.36f, at)
                drawLine(TrailPaper, at - Offset(r, 0f), at + Offset(r, 0f), r * .56f)
                drawLine(TrailPaper, at - Offset(0f, r), at + Offset(0f, r), r * .56f)
            }
        }
        PetGift.DAZE -> for (i in 0..2) {
            val p = right + Offset(d * (i * .18f - .23f), -d * (.2f + sin(t * 5f + i) * .12f))
            drawCircle(TrailBerry, r, p)
            drawLine(TrailBerry, p + Offset(.7f * r, 0f), p + Offset(.7f * r, -2.9f * r),
                r * .51f, StrokeCap.Round)
        }
        PetGift.BREAK, PetGift.BURST -> for (i in -1..1) {
            val p = right + Offset((i * .11f + .12f - t * .3f) * d, (t - .45f) * .53f * d)
            drawLine(if (gift == PetGift.BURST) StarGold else TrailPaper, p, p + Offset(r * 2f, -r * 4f),
                r * .62f, StrokeCap.Round)
            petSpark(p, r, if (gift == PetGift.BURST) TrailCoral else teamColor)
        }
        PetGift.AEGIS -> Unit // shared shield path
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
    val heading = if (LocalDensity.current.fontScale > 1.05f) name.replace(" · ", "·") else name
    val shape = RoundedCornerShape(13.dp, 5.dp, 13.dp, 5.dp)
    Column(modifier.clip(shape).background(skyPanel).drawBehind {
        drawLine(tint, Offset(2.dp.toPx(), 0f), Offset(2.dp.toPx(), size.height), 4.dp.toPx())
    }.padding(horizontal = 8.dp, vertical = 5.dp)) {
        OrbitFit("$heading  $now/$maximum", color = Color.White, max = 14, min = 10)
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
        PetLabel(when {
            g.running -> "宠物正在出招…"
            primary == null -> "出招会输，换宠或撤回"
            g.energy < primary.cost -> "点红色按钮答题攒能量"
            invite -> "可以收服宠物了"
            g.rally -> "同心舞 · 下招多打 8"
            primary == PetAction.PARRY && g.intent == PetIntent.CRASH -> "重击来了！反击挡 10"
            primary == PetAction.GIFT -> "试试${g.active.gift.title}"
            else -> "看预告选招式"
        })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            PetSkill(s, PetAction.POKE, "轻击", primary, Modifier.weight(1f))
            PetSkill(s, PetAction.PARRY, "反击", primary, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically) {
            PetSkill(s, PetAction.GIFT, g.active.gift.title, primary, Modifier.weight(1f))
            PetCommand("图鉴", Modifier.weight(1f), primary = primary == null, enabled = !g.running, subtitle = "换宠") {
                s.change { inspect(active.id) }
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
            PetCommand(label, Modifier.fillMaxWidth(), enabled = invite) { s.spend(PetAction.INVITE) }
        }
    }
    PetLabel("${g.active.gift.title} · ${g.active.gift.detail}")
    PetCommand("撤回地图", Modifier.fillMaxWidth(), primary = false, enabled = !g.running) {
        s.change { leave() }
    }
    if (!know) PetLabel(if (g.selected == PetStop.PEAK) "击败首领后，花 3 能量收服它。"
        else "收服花 3 能量，获胜后也能收服。")
    PetLabel("反击遇重击打 6 挡 10，平时打 2 挡 2。换宠不花能量。")
}

@Composable
private fun PetSkill(
    s: PetSession, action: PetAction, name: String, primary: PetAction?, modifier: Modifier
) {
    val g = s.game
    val f = g.forecast(action)
    val enlarged = LocalDensity.current.fontScale >= 1.25f
    val hint = when {
        g.running -> "出招中"
        action == PetAction.GIFT && g.cooling -> if (enlarged) "冷却 1 轮" else "冷却 1 回合"
        f.taken >= g.hp + f.heal -> "这招会输"
        g.energy < action.cost -> "答题·打${f.hit}"
        f.hit >= g.targetHp -> if (enlarged) "打${f.hit}制胜" else "打 ${f.hit} · 制胜"
        enlarged -> "打${f.hit}受${f.taken}"
        else -> "打${f.hit}  受${f.taken}"
    }
    // The cost and name share a line so invitations stay in reach on short screens.
    val best = action == primary
    val enabled = g.available(action)
    val edge = when (action) {
        PetAction.POKE -> Color(0xFFCB6348)
        PetAction.PARRY -> Color(0xFF168983)
        else -> g.active.type.paint.shade
    }
    val bg = if (!enabled) Color(0xFFDFE7DE) else if (best) TrailBerry else TrailMist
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
                else -> for (i in 0..3) rotate(45f * i, at) {
                    drawLine(tint, at - Offset(0f, r), at + Offset(0f, r), r * .29f)
                }
            }
        }
        .clickable(enabled = enabled, role = Role.Button) { s.spend(action) }
        .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("$name −${action.cost}", color = text,
            fontWeight = FontWeight.Black, fontSize = if (enlarged) 13.sp else 15.sp,
            lineHeight = 19.sp, letterSpacing = 0.sp)
        Text(hint, color = text, textAlign = TextAlign.Center, fontSize = 12.sp,
            lineHeight = 17.sp, letterSpacing = 0.sp)
    }
}
