package com.game.maths

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.game.maths.ZombieKind.*
import kotlin.math.sin

/** Local coordinates point right and down. The whole character turns as a unit. */
internal class ZombieArt(
    val scope: DrawScope,
    val type: ZombieKind,
    private val unit: DefenseZombieUnit?,
    val phase: Float,
    val lift: Float,
    val portrait: Boolean,
    val submerged: Boolean,
    val swimming: Boolean,
    val specialMs: Long,
    val actionMs: Long
) {
    val armor = unit?.armor ?: type.armor
    val removed = unit?.equipmentRemoved == true
    val angry = unit?.angry == true
    val jumped = unit?.jumped == true
    val jumpingMs = unit?.jumpingMs ?: 0L
    val gearLostMs = unit?.gearLostMs ?: 0L
    val summoned = unit?.summoned == true
    val friendly = unit?.friendly == true
    val biting = unit?.biting == true
    val worldX = unit?.x ?: -specialMs * .001f
    val healthFraction = unit?.healthFraction ?: 1f

    val ink = Color(0xFF20304A)
    val skin = if (friendly) Color(0xFF82E9C6) else Color(0xFFABD789)
    val shade = if (friendly) Color(0xFF3DAB96) else Color(0xFF689C70)
    val cream = Color(0xFFFFF5D8)
    val gold = Color(0xFFFFC754)

    fun oval(c: Color, x: Float, y: Float, rx: Float, ry: Float, edge: Float = 0f) {
        val top = Offset(x - rx, y - ry)
        val size = Size(rx * 2, ry * 2)
        scope.drawOval(c, top, size)
        if (edge > 0f) scope.drawOval(ink, top, size, style = Stroke(edge))
    }

    fun dot(c: Color, x: Float, y: Float, r: Float, edge: Float = 0f) {
        scope.drawCircle(c, r, Offset(x, y))
        if (edge > 0f) scope.drawCircle(ink, r, Offset(x, y), style = Stroke(edge))
    }

    fun box(c: Color, x: Float, y: Float, w: Float, h: Float, corner: Float = 0f, edge: Float = 0f) {
        val p = Offset(x, y)
        val s = Size(w, h)
        val rad = CornerRadius(corner)
        scope.drawRoundRect(c, p, s, rad)
        if (edge > 0f) scope.drawRoundRect(ink, p, s, rad, style = Stroke(edge))
    }

    fun line(c: Color, x1: Float, y1: Float, x2: Float, y2: Float, width: Float) {
        scope.drawLine(c, Offset(x1, y1), Offset(x2, y2), width, StrokeCap.Round)
    }

    fun arc(c: Color, x: Float, y: Float, rx: Float, ry: Float, start: Float, sweep: Float, width: Float) {
        scope.drawArc(c, start, sweep, false, Offset(x - rx, y - ry), Size(rx * 2, ry * 2),
            style = Stroke(width, cap = StrokeCap.Round))
    }

    private var outline: Path? = null
    fun poly(c: Color, vararg xy: Float, edge: Float = 0f) {
        val path = outline ?: Path().also { outline = it }
        path.reset()
        path.moveTo(xy[0], xy[1])
        var i = 2
        while (i < xy.size) {
            path.lineTo(xy[i], xy[i + 1])
            i += 2
        }
        path.close()
        scope.drawPath(path, c)
        if (edge > 0f) scope.drawPath(path, ink, style = Stroke(edge, join = StrokeJoin.Round))
    }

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
            BALLOON, BUNGEE -> suspended()
            DRIFTER, SIGNAL, SHELL, HEAVY, SCREEN, NEWSPAPER, JACK, YETI, DIGGER, LADDER -> walker()
        }
    }
}

internal fun DrawScope.drawZombieArt(type: ZombieKind, at: Offset, radius: Float,
    unit: DefenseZombieUnit? = null, time: Long = 0, lift: Float = 0f, swimming: Boolean = false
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
        ZombieArt(this, type, unit, phase, lift, unit == null, submerged, swimming, special, action).draw()
    }
}
