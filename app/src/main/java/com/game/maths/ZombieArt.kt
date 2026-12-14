package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import com.game.maths.ZombieKind.*
import kotlin.math.sin

/** Local coordinates point right and down. The whole character turns as a unit. */
internal class ZombieArt(
    scope: DrawScope,
    val type: ZombieKind,
    private val unit: DefenseZombieUnit?,
    val phase: Float,
    val lift: Float,
    val portrait: Boolean,
    val submerged: Boolean,
    val swimming: Boolean,
    val specialMs: Long,
    val actionMs: Long,
    val grip: ImpGrip?
) : GardenArt(scope) {
    val sledSeat = unit?.sledSeat ?: -1
    val armor = unit?.armor ?: type.armor
    val removed = unit?.equipmentRemoved == true
    val angry = unit?.angry == true
    val jumped = unit?.jumped == true
    val jumpingMs = unit?.jumpingMs ?: 0L
    val gearLostMs = unit?.gearLostMs ?: 0L
    val summoned = unit?.summoned == true
    val throwMs = unit?.throwMs ?: 0L
    val hasBasketball = unit == null || unit.ballsLeft > 0
    val boxOpen = unit != null && !unit.equipmentRemoved && unit.boxFuseMs > 0L
    val throwIntervalMs = unit?.nextThrowMs ?: CATAPULT_INTERVAL_MS
    val friendly = unit?.friendly == true
    val biting = unit?.biting == true
    val surfacing = unit != null && (unit.emergingMs > 0L || unit.diggerPauseMs > 0L)
    val worldX = unit?.x ?: -specialMs * .001f
    val healthFraction = unit?.healthFraction ?: 1f

    val skin = if (friendly) Color(0xFF82E9C6) else Color(0xFFABD789)
    val shade = if (friendly) Color(0xFF3DAB96) else Color(0xFF689C70)

    // The small cheek, off-centre eyes and one square tooth stay legible on the seed cards.
    fun face(x: Float, y: Float, r: Float, grin: Boolean = false) {
        dot(shade, x + .91f*r, y + .03f*r, .23f*r, .09f*r)
        oval(shade, x, y, r, .97f*r, .12f*r)
        oval(skin, x - .06f*r, y - .08f*r, .89f*r, .83f*r)
        for (side in 0..1) {
            val ex = x + (if (side == 0) -.54f else .19f) * r
            val ey = y - .1f*r
            val rr = (if (side == 0) .31f else .365f) * r
            dot(cream, ex, ey, rr, .078f*r)
            dot(ink, ex - rr * .37f, ey, rr * .45f)
            dot(Color.White, ex - rr * .50f, ey - rr * .19f, rr * .12f)
        }
        val jaw = when {
            biting -> .20f + .13f * sin(phase * 3f)
            grin -> .23f
            else -> .135f
        }
        oval(ink, x - .22f*r, y + .47f*r, .39f*r, jaw*r)
        box(cream, x - .47f*r, y + (.51f-jaw)*r, .19f*r, .18f*r, .04f*r)
        dot(shade, x + .60f*r, y + .30f*r, .09f*r)
        dot(shade, x + .72f*r, y + .12f*r, .06f*r)
    }

    fun draw() {
        when (type) {
            VAULT, FOOTBALL, DANCER, BACKUP, POGO, DASHER -> athlete()
            ZAMBONI, CATAPULT, BOBSLED, DUCK, SNORKEL, DOLPHIN -> rider()
            GIANT, IMP, BOSS -> heavy()
            DIGGER -> if (unit != null && (unit.underground || unit.emergingMs > 0L)) tunnel(unit) else walker()
            BALLOON -> if (unit == null || unit.airborne || unit.fallingMs > 0L)
                suspended(unit?.airborne != false) else walker()
            BUNGEE -> suspended()
            DRIFTER, SIGNAL, SHELL, HEAVY, SCREEN, NEWSPAPER, JACK, YETI, LADDER -> walker()
        }
    }
}

internal fun DrawScope.drawZombieArt(type: ZombieKind, at: Offset, radius: Float,
    unit: DefenseZombieUnit? = null, time: Long = 0, lift: Float = 0f, swimming: Boolean = false,
    grip: ImpGrip? = null
) {
    val clock = if (unit == null) time else when (type) {
        DANCER, BACKUP -> time
        else -> unit.animationMs
    }
    val phase = (clock % 750L) * (2f * Math.PI.toFloat() / 750f)
    val mirror = unit != null && (unit.returning || unit.friendly || unit.retreating)
    val submerged = if (unit == null) type == SNORKEL && time % 4000L >= 2100L else
        type == SNORKEL && unit.diveUnderwater
    val special = unit?.specialMs ?: if (type == CATAPULT) time % 2300 else time
    val action = unit?.actionMs ?: if (type == CATAPULT && time >= 2300) (500L - special).coerceAtLeast(0L) else 0L
    withTransform({
        translate(at.x, at.y)
        scale(if (mirror) -radius else radius, radius, Offset.Zero)
    }) {
        ZombieArt(this, type, unit, phase, lift, unit == null, submerged, swimming, special, action, grip).draw()
    }
}
