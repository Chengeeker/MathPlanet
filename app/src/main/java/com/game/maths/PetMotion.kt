package com.game.maths

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** One turn is still 14 simulation steps. Interpolation is confined to drawing.
 * Contacts are integer steps shared with sound, damage preview and resume. */
internal const val PET_LAUNCH = 2.65f
internal const val PET_CONTACT = 5
internal const val PET_RESPONSE = 9.65f
internal const val PET_RETURN_HIT = 12

internal fun petEase(time: Float, start: Float, end: Float): Float {
    val t = ((time - start) / (end - start)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

internal fun petBeat(time: Float, start: Float, peak: Float, end: Float) =
    petEase(time, start, peak) - petEase(time, peak, end)

/** Positions below are local to the character, looking to the right.
 * Keep the hind foot planted and let the leading foot take the weight.
 * A pet's own skeleton chooses the launching joint and the stance. */
internal data class PetPose(
    val load: Float = 0f,
    val reach: Float = 0f,
    val rebound: Float = 0f,
    val recoil: Float = 0f,
    val hurt: Boolean = false,
    val brace: Float = 0f,
    val cheer: Float = 0f,
    val lift: Float = 0f,
    val blink: Boolean = false,
    val growth: Float = 1f,
    val breath: Float = 0f,
    val look: Float = 0f,
    val flick: Float = 0f
) {
    val shift get() = -4.5f * load + reach * 6f - 7.5f * recoil - 2f * brace - rebound * 2.8f
    val dip get() = load * 5f + brace * 3f + recoil * 2.5f - 2f * reach - 2f * cheer - breath
    val wrist get() = Offset(
        shift + 23f + 15f * reach - load * 2f + 7f * brace + 7f * cheer,
        21f + dip * .8f - 11f * reach - 7f * brace - 26f * cheer - 4f * recoil
    )
    val foot get() = Offset(13f + reach * 9f - load * 4f + brace * 4f, 34f - load * 6f - recoil * 4f)
}

/** Species-specific anatomy in local art coordinates. The same rig is used in
 * the guide, on the trail and in combat. Head-mounted effects are transformed
 * about the neck using exactly the same turn as their beak, horn or snout. */
internal class PetRig(val species: PetSpecies, val form: Int, val pose: PetPose) {
    val first = when (form) {
        0 -> 0f
        1 -> pose.growth
        else -> 1f
    }
    val last = if (form == 2) pose.growth else 0f
    val age = first + last
    val scale = .009f + .0005f * first
    val lift = pose.lift + when (species.shape) {
        PetFigure.HARE -> 11f * pose.reach
        PetFigure.FINCH -> 7f * pose.reach + 2.5f * pose.rebound
        PetFigure.MOTH -> 5f * pose.reach - 3f * pose.load
        PetFigure.CAT -> 3f * pose.reach
        else -> 0f
    }
    val head = when (species.shape) {
        PetFigure.DEER -> Offset(13f, -7f - 2.1f * age)
        PetFigure.PUP -> Offset(11f, -3f - age)
        PetFigure.SEAL -> Offset(8f, 1f - age)
        PetFigure.FINCH -> Offset(9f, -9f - 1.5f * age)
        PetFigure.TURTLE -> Offset(24f, 12f - .7f * age)
        PetFigure.MOTH -> Offset(2f, -9f - age)
        PetFigure.CRAB -> Offset(0f, 6f - age)
        PetFigure.BEAR -> Offset(2f, -8f - 2f * age)
        PetFigure.HARE -> Offset(7f, 0f - age)
        PetFigure.OWL -> Offset(1f, -10f - age)
        PetFigure.CAT -> Offset(12f, 4f - age)
        PetFigure.DRAGON -> Offset(15f, -11f - 2f * age)
    } + Offset(pose.shift * 1.11f, pose.dip * 1.24f)
    val angle = when (species.shape) {
        PetFigure.DEER, PetFigure.TURTLE -> 19f
        PetFigure.FINCH, PetFigure.DRAGON, PetFigure.MOTH -> -14f
        PetFigure.CRAB -> 4f
        else -> 9f
    } * pose.reach - pose.cheer * 6f + pose.brace * 4f - pose.load * 8f -
        pose.recoil * 16f + pose.rebound * 4f + pose.look
    val foreleg = when (species.shape) {
        PetFigure.PUP -> Offset(15f + 28f * pose.reach + pose.brace * 14f, 35f - 20f * pose.reach -
            14f * pose.brace - pose.load * 5f - pose.cheer * 24f)
        PetFigure.CRAB -> Offset(34f + 8f * pose.reach - 6f * pose.load, 6f - 7f * pose.load - 7f * pose.cheer)
        PetFigure.CAT -> Offset(26f + 19f * pose.reach - 6f * pose.load,
            35f - 19f * pose.reach - 13f * pose.brace - 17f * pose.cheer)
        PetFigure.HARE -> Offset(17f + 23f * pose.reach, 35f - 14f * pose.reach)
        PetFigure.OWL -> pose.wrist + Offset(1f, 4f)
        PetFigure.SEAL -> pose.wrist + Offset(2f, 7f)
        else -> pose.wrist
    }
    val horn get() = Offset(8f + 2f * age, -24f - 3.5f * age)
    val beak get() = Offset(26f + 2f * age, 3f)
    val feeler get() = Offset(14f + 2.5f * age + pose.reach * 6f, -21f - 2.1f * age)

    private fun atHead(local: Offset): Offset {
        val r = angle * PI.toFloat() / 180f
        return head + Offset(local.x * cos(r) - local.y * sin(r), local.x * sin(r) + local.y * cos(r))
    }

    val emitter get() = when (species.shape) {
        PetFigure.DEER -> atHead(horn)
        PetFigure.FINCH -> atHead(beak)
        PetFigure.MOTH -> atHead(feeler)
        PetFigure.TURTLE -> atHead(Offset(16f, 5f))
        PetFigure.DRAGON -> atHead(Offset(22f, 5f))
        else -> foreleg
    }

    fun origin(point: Offset, diameter: Float, left: Boolean): Offset {
        val tip = emitter
        return point + Offset(if (left) -tip.x else tip.x, tip.y - lift) * (diameter * scale)
    }
}

/** A guarded or sleeping opponent and a defeated opponent must have distinct
 * responses. In particular, zero damage alone does not imply a block. */
internal fun PetForecast.replies(action: PetAction, hp: Int) =
    action != PetAction.INVITE && !stun && hit < hp

internal data class PetTurn(
    val action: PetAction, val gift: PetGift?, val intent: PetIntent,
    val forecast: PetForecast, val targetHp: Int
) {
    val inviting = action == PetAction.INVITE
    val guarded = action == PetAction.PARRY || gift == PetGift.AEGIS
    val counters = forecast.replies(action, targetHp)
    val blocked = counters && forecast.taken == 0

    fun pose(time: Float, enemy: Boolean) = petTurnPose(time, enemy, counters, blocked,
        guarded, inviting, forecast.stun, enemy && intent == PetIntent.CRASH)

    /** Change only the presentation at contact. The engine still resolves
     * the queued turn once, including on a restart between the two hits. */
    fun playerHealth(hp: Int, frame: Int) = (hp +
        (if (frame >= PET_CONTACT) forecast.heal else 0) -
        (if (frame >= PET_RETURN_HIT) forecast.taken else 0)).coerceAtLeast(0)

    fun targetHealth(frame: Int) = targetHp - (if (frame >= PET_CONTACT) forecast.hit else 0) +
        (if (frame >= PET_RETURN_HIT) forecast.enemyHeal else 0)
}

internal fun petTurnPose(
    frame: Float, enemy: Boolean, replies: Boolean, blocked: Boolean, guarding: Boolean,
    invite: Boolean = false, asleep: Boolean = false, heavy: Boolean = false
): PetPose {
    val t = frame - if (enemy) 7f else 0f
    val hit = frame - if (enemy) PET_CONTACT else PET_RETURN_HIT
    val hitDuration = if (enemy) 3f else 2f
    val attacked = !invite && (enemy || replies)
    val contact = if (attacked) petBeat(hit, 0f, .62f, hitDuration * .78f) -
        .2f * petBeat(hit, hitDuration * .7f, hitDuration * .84f, hitDuration) else 0f
    val moves = !enemy || replies
    val load = if (moves) petBeat(t, 0f, 1.36f, PET_LAUNCH) else 0f
    val reach = if (moves) petBeat(t, 1.33f, PET_LAUNCH, 6.7f) else 0f
    val sleepy = enemy && asleep && hit >= 0f
    return PetPose(
        load = if (sleepy) .62f * petBeat(hit, .2f, 2.4f, 9f) else load * if (heavy) 1.2f else 1f,
        reach = reach,
        rebound = if (moves) petBeat(t, PET_LAUNCH, 4.5f, 6.7f) else 0f,
        recoil = contact * if (!enemy && blocked) .5f else 1f,
        hurt = attacked && (enemy || !blocked) && hit >= 0f && hit < hitDuration * .63f,
        brace = if (guarding && !enemy) petEase(frame, 4.1f, 7.7f) - petEase(frame, 12.6f, 14f) else 0f,
        cheer = if (invite && enemy) petBeat(frame, 5.7f, 10f, 14f) else 0f,
        blink = sleepy || !enemy && blocked && hit >= 0f && hit < .9f
    )
}

internal const val PET_REST_SECONDS = 4.65f

/** Two quiet breaths and a glance after a turn. Feet remain planted. Stagger
 * the two animals even if a player challenges a pet of the same species.
 * When the child stops to think the scene settles, with no perpetual redraw. */
internal fun petRestPose(pet: PetSpecies, elapsed: Float, opponent: Boolean): PetPose {
    val t = elapsed - (if (opponent) .62f else 0f) - (pet.id % 5) * .045f
    if (t <= 0f || t >= 3.84f) return PetPose()
    val quick = when (pet.shape) {
        PetFigure.FINCH, PetFigure.OWL, PetFigure.HARE, PetFigure.CAT, PetFigure.MOTH -> true
        else -> false
    }
    val air = if (quick) 1.18f else .85f
    val raise = petBeat(t, 0f, .65f / air, 1.48f / air)
    val settle = petBeat(t, 1.85f, 2.65f, 3.84f)
    val glance = petBeat(t, .51f, .72f, 1.54f) - .42f * petBeat(t, 1.11f, 1.63f, 2.5f)
    val flick = petBeat(t, 1.53f, 1.82f, 2.31f) - .74f * petBeat(t, 1.89f, 2.27f, 2.76f)
    return PetPose(
        blink = t in 0.31f..0.445f || t in 3.08f..3.20f,
        breath = (.98f * raise + .72f * settle) * air,
        look = (if (quick) 5f else -3.8f) * glance,
        flick = if (quick) flick else -.85f * flick
    )
}

/** First contact and last contact are exact, including on a restored frame. */
internal fun petFlight(from: Offset, to: Offset, progress: Float, height: Float): Offset {
    val t = progress.coerceIn(0f, 1f)
    return from + (to - from) * t - Offset(0f, 4f * t * (1f - t) * height)
}

/** Grow the new crest and antlers from their roots. Jump, then bend the knees
 * on landing. The observing pet merely nods and blinks at a different beat. */
internal fun petRewardPose(t: Float, featured: Boolean, evolved: Boolean): PetPose {
    if (!featured) return PetPose(load = .46f * petBeat(t, .36f, .57f, .89f), blink = t in 0.53f..0.62f)
    val leap = petBeat(t, .23f, .52f, .76f)
    return PetPose(
        load = petBeat(t, 0f, .19f, .36f) + .57f * petBeat(t, .65f, .78f, .96f),
        lift = leap * if (evolved) 7f else 5.5f,
        cheer = petBeat(t, .13f, .42f, .96f),
        blink = t in 0.08f..0.2f,
        growth = if (evolved) petEase(t, .24f, .63f) + .15f * petBeat(t, .51f, .64f, .78f) else 1f
    )
}
