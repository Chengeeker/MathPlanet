package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Read the simulation only once per composition. Free flight is reconstructed
 * from the wrist at release, never from the returning arm or from the face. */
internal fun DrawScope.petExchange(
    player: PetSpecies, form: Int, target: PetSpecies, targetForm: Int,
    left: Offset, right: Offset, d: Float, turn: PetTurn, t: Float
) {
    val hero = turn.pose(t, false)
    val wild = turn.pose(t, true)
    drawPet(player, form, left, d, pose = hero)
    drawPet(target, targetForm, right, d, facingLeft = true, pose = wild)

    if (turn.inviting) {
        val wrist = PetRig(player, form, turn.pose(minOf(t, PET_LAUNCH), false)).origin(left, d, false)
        petCall(wrist, right, d, t)
        return
    }

    val guarded = left + Offset(.477f * d, .11f * d)
    if (hero.brace > .01f) {
        val recoil = hero.recoil * .05f * d
        petGuard(guarded - Offset(recoil, 0f), d * hero.brace, turn.blocked && t >= PET_RETURN_HIT)
    }
    if (t < PET_CONTACT + 3f) {
        val wrist = PetRig(player, form, turn.pose(minOf(t, PET_LAUNCH), false)).origin(left, d, false)
        val contact = target.contact(right, d, true)
        petStrike(wrist, contact, player.type, turn.gift, d, 0f, PET_LAUNCH,
            PET_CONTACT.toFloat(), t, false)
    }
    if (turn.counters && t > 7f) {
        val wrist = PetRig(target, targetForm, turn.pose(minOf(t, PET_RESPONSE), true)).origin(right, d, true)
        val contact = if (turn.guarded) guarded + Offset(.10f * d, 0f)
        else player.contact(left, d, false)
        petStrike(wrist, contact, target.type, null, d, 7f, PET_RESPONSE,
            PET_RETURN_HIT.toFloat(), t, turn.intent == PetIntent.CRASH, turn.blocked)
    }
    if (turn.forecast.heal > 0) petRestore(left, d, (t - PET_CONTACT) / 6f)
    if (turn.forecast.enemyHeal > 0) petRestore(right, d, (t - PET_RETURN_HIT) / 2f)
    if (turn.forecast.stun || turn.gift == PetGift.RALLY) {
        val phase = (t - PET_CONTACT) / 9f
        if (phase <= 0f) return
        val r = d * .037f * petBeat(phase, 0f, .28f, 1f)
        for (i in 0..2) {
            val origin = if (turn.forecast.stun) right else left
            val a = phase * 3.6f + i * 2.094f
            val p = origin + Offset(.39f * cos(a), -.34f + .066f * sin(a)) * d
            if (turn.forecast.stun) {
                drawCircle(TrailBerry, r, p)
                drawLine(TrailBerry, p + Offset(.7f * r, 0f), p + Offset(.7f * r, -2.8f * r),
                    r * .54f, StrokeCap.Round)
            } else petSpark(p, r * 1.35f, StarGold)
        }
    }
}

private fun PetSpecies.contact(p: Offset, d: Float, left: Boolean): Offset {
    val edge = when (shape) {
        PetFigure.TURTLE -> Offset(.375f, .185f)
        PetFigure.CAT, PetFigure.SEAL -> Offset(.29f, .15f)
        PetFigure.CRAB -> Offset(.35f, .08f)
        PetFigure.DEER, PetFigure.PUP -> Offset(.307f, .047f)
        PetFigure.DRAGON, PetFigure.FINCH -> Offset(.326f, -.042f)
        else -> Offset(.258f, .11f)
    }
    return p + Offset(if (left) -edge.x else edge.x, edge.y) * d
}

private fun DrawScope.petGuard(point: Offset, d: Float, bright: Boolean) {
    val x = point.x
    val y = point.y
    val shield = Path().apply {
        moveTo(x, y - .21f * d)
        lineTo(x + .103f * d, y - .14f * d)
        quadraticTo(x + .103f * d, y + .12f * d, x, y + .206f * d)
        quadraticTo(x - .103f * d, y + .12f * d, x - .103f * d, y - .14f * d)
        close()
    }
    drawPath(shield, if (bright) Color(0xFF2FC8A9) else TrailLeaf.copy(.94f))
    drawPath(shield, TrailPaper, style = Stroke(d * .022f))
    petPaw(point, .067f * d, if (bright) TrailPaper else Color(0xFF83FFD7))
}

private fun DrawScope.petRestore(at: Offset, d: Float, phase: Float) {
    if (phase <= 0f || phase >= 1f) return
    val r = .043f * d * petBeat(phase, 0f, .36f, 1f)
    for (i in -1..1 step 2) {
        val p = at + Offset(i * (.36f + .07f * phase), .17f - .48f * phase + .04f * i) * d
        drawCircle(TrailLeaf, r * 1.48f, p)
        drawLine(TrailPaper, p - Offset(r, 0f), p + Offset(r, 0f), .58f * r)
        drawLine(TrailPaper, p - Offset(0f, r), p + Offset(0f, r), .58f * r)
    }
}

private fun DrawScope.petStrike(
    origin: Offset, impact: Offset, type: PetType, gift: PetGift?, d: Float,
    beginning: Float, launch: Float, contact: Float, t: Float, heavy: Boolean, blocked: Boolean = false
) {
    if (t <= beginning) return
    val side = if (impact.x < origin.x) -1f else 1f
    val strong = gift != null || heavy
    val r = d * if (strong) .103f else .074f
    val paint = type.paint
    if (t >= contact) {
        val p = ((t - contact) / (if (side < 0f) 2f else 3f)).coerceIn(0f, 1f)
        val color = if (blocked) Color(0xFF7BEBD9) else paint.glow
        val fade = 1f - p
        val radius = r * (.33f + p * 1.83f)
        drawCircle(color.copy(.75f * fade), radius, impact, style = Stroke(r * .27f * fade))
        if (blocked) petPaw(impact, r * fade, TrailPaper)
        else drawCircle(paint.glow.copy(.76f * fade), r * fade * .82f, impact)
        // The shards reflect back out of the contact surface, away from eyes.
        for (i in -2..2) {
            val delta = Offset(-side * cos(i * .74f), sin(i * .74f))
            val tip = impact + delta * (radius + r * (.81f + .21f * (i % 2)))
            val root = impact + delta * radius
            val width = r * fade * .33f
            when {
                blocked -> drawLine(color.copy(fade), root, tip, width, StrokeCap.Round)
                gift == PetGift.BREAK || type == PetType.CLIFF -> rotate(37f + p * 99f, tip) {
                    drawRect(paint.shade.copy(fade), tip - Offset(width, width), Size(2f * width, 2f * width))
                    drawCircle(color.copy(fade), width * .59f, tip)
                }
                type == PetType.GROVE -> rotate(i * 37f + p * 135f, tip) {
                    drawOval(paint.shade.copy(fade), tip - Offset(width * .78f, width * 1.34f),
                        Size(width * 1.56f, width * 2.68f))
                    drawLine(color.copy(fade), tip, tip - Offset(0f, width), width * .39f)
                }
                type == PetType.TIDE -> {
                    drawCircle(paint.fur.copy(fade), width * 1.12f, tip)
                    drawCircle(TrailPaper.copy(fade), width * .87f, tip, style = Stroke(width * .33f))
                }
                type == PetType.BREEZE -> drawArc(paint.shade.copy(fade), i * 44f + 139f, 143f,
                    false, tip - Offset(width, width), Size(2f * width, 2f * width),
                    style = Stroke(width * .57f, cap = StrokeCap.Round))
                type == PetType.STORM -> {
                    val bolt = (root + tip) * .5f + Offset(-delta.y, delta.x) * width
                    drawLine(color.copy(fade), root, bolt, width * .68f)
                    drawLine(color.copy(fade), bolt, tip, width * .68f)
                }
                else -> {
                    drawLine(paint.shade.copy(fade), root, tip, width * 1.64f, StrokeCap.Round)
                    drawLine(color.copy(fade), root, tip, width * .77f, StrokeCap.Round)
                }
            }
        }
        return
    }
    val power = petEase(t, beginning, launch)
    if (power < .018f) return
    val p = ((t - launch) / (contact - launch)).coerceIn(0f, 1f)
    val height = minOf(d * if (strong) .17f else .105f, (origin.y - r).coerceAtLeast(0f))
    val head = petFlight(origin, impact, p, height)
    if (p > 0f) {
        for (i in 4 downTo 1) {
            val tail = petFlight(origin, impact, p - .081f * i, height)
            drawCircle(paint.glow.copy(.61f), r * (1f - .18f * i), tail)
        }
    }
    val k = r * (.15f + .85f * power) * .01f
    withTransform({
        translate(head.x, head.y)
        scale(side * k, k, Offset.Zero)
    }) { PetBolt(this, paint).draw(type, gift, p) }
}

/** Distinct elemental silhouettes for light attacks. The six gifts replace
 * that silhouette with their own emblem, retaining the caster's colors. */
internal fun DrawScope.petSkillIcon(pet: PetSpecies, at: Offset, radius: Float) {
    if (radius <= 0f) return
    drawCircle(TrailInk, radius * 1.18f, at)
    drawCircle(TrailPaper, radius * 1.04f, at)
    withTransform({
        translate(at.x, at.y)
        scale(radius / 111f, radius / 111f, Offset.Zero)
    }) { PetBolt(this, pet.type.paint).draw(pet.type, pet.gift, .36f) }
}

private class PetBolt(scope: DrawScope, private val paint: PetPaint) : GardenArt(scope) {
    fun draw(type: PetType, gift: PetGift?, phase: Float) {
        val shade = paint.shade
        val glow = paint.glow
        val fur = paint.fur
        dot(glow.copy(.42f), 0f, 0f, 108f)
        when (gift) {
            PetGift.BURST -> {
                poly(shade, -124f, -50f, 32f, -41f, 64f, 10f, -144f, 58f, -89f, 0f, edge = 11f)
                scope.rotate(125f * phase, Offset.Zero) { scope.petSpark(Offset.Zero, 93f, gold) }
            }
            PetGift.MEND -> {
                repeat(5) { i ->
                    val a = i * 1.2566f + phase * 3f
                    dot(cream, 54f * cos(a), 54f * sin(a), 39f, 10f)
                }
                dot(gold, 0f, 0f, 42f, 11f)
            }
            PetGift.AEGIS -> {
                poly(shade, 0f, -85f, 77f, -53f, 70f, 22f, 0f, 91f, -70f, 22f, -77f, -53f, edge = 13f)
                scope.petPaw(Offset.Zero, 50f, glow)
            }
            PetGift.BREAK -> scope.rotate(-12f + 97f * phase, Offset.Zero) {
                line(ink, -20f, -30f, -20f, 86f, 36f)
                line(gold, -20f, -30f, -20f, 86f, 18f)
                box(fur, -100f, -68f, 169f, 83f, 19f, 14f)
                box(cream, 19f, -51f, 25f, 45f, 6f)
            }
            PetGift.DAZE -> {
                line(ink, -23f, 29f, -23f, -78f, 24f)
                poly(fur, -25f, -79f, 75f, -41f, 68f, 5f, -25f, -32f, edge = 12f)
                oval(glow, -44f, 44f, 48f, 39f, 13f)
            }
            PetGift.RALLY -> {
                dot(shade, 0f, 0f, 90f, 12f)
                scope.petPaw(Offset.Zero, 68f, glow)
            }
            null -> when (type) {
                PetType.TIDE -> {
                    poly(fur, -126f, 0f, 0f, -67f, 38f, -61f, 78f, 0f, 38f, 61f, 0f, 67f, edge = 13f)
                    dot(glow, 3f, 0f, 47f)
                    dot(Color.White, 33f, -21f, 17f)
                }
                PetType.CINDER -> {
                    poly(shade, -112f, -68f, -52f, -48f, -70f, -95f, 58f, -42f,
                        85f, 2f, 46f, 61f, -116f, 75f, -52f, 16f, edge = 12f)
                    poly(glow, -48f, 0f, 28f, -35f, 61f, 5f, 28f, 46f)
                }
                PetType.GROVE -> scope.rotate(159f * phase, Offset.Zero) {
                    poly(fur, -100f, 7f, -47f, -58f, 25f, -52f, 100f, -21f, 28f, 52f, -42f, 45f, edge = 14f)
                    line(shade, -92f, 9f, 63f, -15f, 14f)
                }
                PetType.CLIFF -> scope.rotate(109f * phase, Offset.Zero) {
                    poly(shade, -83f, -44f, 9f, -83f, 75f, -28f, 61f, 47f, -43f, 78f, -81f, 21f, edge = 14f)
                    poly(glow, -65f, -37f, 3f, -69f, 28f, -31f, -16f, 8f)
                }
                PetType.STORM -> poly(glow, -121f, 44f, 5f, -78f, -1f, -18f,
                    109f, -39f, -22f, 77f, -6f, 21f, edge = 14f)
                PetType.BREEZE -> {
                    arc(shade, -26f, 0f, 91f, 72f, -134f, 271f, 30f)
                    arc(cream, -13f, 0f, 51f, 40f, -111f, 233f, 23f)
                }
            }
        }
    }
}

private fun DrawScope.petSeal(p: Offset, r: Float) {
    if (r <= 0f) return
    drawCircle(TrailBerry, r, p)
    drawCircle(TrailPaper, r * .86f, p)
    petPaw(p, r * .66f, TrailBerry)
}

private fun DrawScope.petCall(wrist: Offset, right: Offset, d: Float, t: Float) {
    val at = right - Offset(.425f * d, 0f)
    val arc = petEase(t, 6f, 13.85f)
    val progress = ((t - PET_LAUNCH) / (6f - PET_LAUNCH)).coerceIn(0f, 1f)
    if (t <= 6f) {
        val p = petFlight(wrist, at, progress, .21f * d)
        for (i in 1..4) {
            val tail = petFlight(wrist, at, progress - .08f * i, .21f * d)
            drawCircle(TrailPaper.copy(.65f), .012f * d * i * progress, tail)
        }
        petSeal(p, .096f * d * petEase(t, .1f, PET_LAUNCH))
    } else {
        val a = arc * 2f * PI.toFloat()
        val tip = right - Offset(.425f * cos(a), .425f * sin(a)) * d
        val r = .425f * d
        drawArc(TrailPaper, 180f, 360f * arc, false, right - Offset(r, r),
            Size(2f * r, 2f * r), style = Stroke(.028f * d, cap = StrokeCap.Round))
        petSeal(tip, .096f * d)
    }
}

internal fun DrawScope.petFriendship(center: Offset, right: Offset, d: Float, t: Float) {
    val from = right - Offset(.425f * d, 0f)
    val p = petFlight(from, center, petEase(t, 0f, .58f), .13f * d)
    petSeal(p, d * (.096f + .025f * petBeat(t, .33f, .63f, 1f)))
}

internal fun DrawScope.petBloom(origin: Offset, d: Float, t: Float, hue: Color) {
    val glow = petBeat(t, 0f, .49f, 1f)
    if (glow < .015f) return
    val r = (.21f + .29f * petEase(t, .14f, .65f)) * d
    for (i in 0..7) {
        val a = i * .785398f + t * 1.28f
        val direction = Offset(cos(a), .875f * sin(a))
        val p = origin + direction * r
        drawLine(TrailPaper.copy(glow * .85f), origin + direction * (.14f * d), p,
            .038f * d * glow, StrokeCap.Round)
        petSpark(p, d * .061f * glow, hue)
    }
}
