package com.game.maths

import com.game.maths.DefensePlant.*

internal fun DefensePlant.graftName() = when (this) {
    DOUBLE -> "双发僵尸"
    WALL -> "坚果僵尸"
    JALAPENO -> "辣椒僵尸"
    else -> "豌豆僵尸"
}

/** One clock per walker. A burst can be interrupted before the next pea leaves. */
internal class GraftAttack(val type: DefensePlant, initialDelay: Long = 0L) {
    companion object {
        const val PERIOD = 1_500L
        const val DOUBLE_GAP = 180L
        private const val FUSE = 1_100L
    }

    private var cooldown = PERIOD + initialDelay
    private var halfMs = 0L
    private var second = false
    private var kick = 0L
    private var fuse = 0L

    fun save(out: BattleWriter) {
        out.writeLong(cooldown)
        out.writeLong(halfMs)
        out.writeBoolean(second)
        out.writeLong(kick)
        out.writeLong(fuse)
    }

    fun restore(input: BattleReader) {
        cooldown = input.readLong()
        halfMs = input.readLong()
        second = input.readBoolean()
        kick = input.readLong()
        fuse = input.readLong()
    }

    val charge: Float get() = when (type) {
        JALAPENO -> fuse.toFloat() / FUSE
        WALL -> 0f
        else -> (1f - cooldown / (if (second) 140f else 340f)).coerceIn(0f, 1f)
    }
    val recoil get() = kick / 150f

    fun advance(actor: DefenseZombieUnit, game: DefenseEngine, dt: Long, biting: Boolean) {
        kick = (kick - dt).coerceAtLeast(0L)
        val elapsed = if (actor.slowedMs > 0L) {
            val scaled = dt + halfMs
            halfMs = scaled % 2
            scaled / 2
        } else dt
        if (type == WALL) return
        if (type == JALAPENO) {
            if (actor.x <= 5.5f || fuse > 0) fuse += elapsed
            if (fuse < FUSE) return
            game.plants.removeAll { it.row == actor.row && it.stackLayer > 0 }
            game.explosions += DefenseExplosion(actor.row, 0f, 700L, 700L, .55f,
                DefenseEffectKind.FLAME_ROW, actor.row, 9f)
            actor.health = 0
            actor.armor = 0
            return
        }
        if (biting) {
            second = false
            cooldown = PERIOD
            return
        }
        cooldown -= elapsed
        if (cooldown > 0) return
        kick = 150
        game.graftPeas.add(GraftPea(actor.row, actor.x))
        cooldown += when {
            second -> { second = false; PERIOD - DOUBLE_GAP }
            type == DOUBLE -> { second = true; DOUBLE_GAP }
            else -> PERIOD
        }
    }
}

/** Straight, left-moving fire. Resolve the first interception, not the cell occupied at launch. */
internal class GraftPea(val row: Int, val origin: Float, initialX: Float? = null) {
    val launchX = origin - .34f
    var x = initialX ?: launchX
        private set

    fun step(game: DefenseEngine, dt: Long): Boolean {
        val last = x
        x -= .004f * dt
        var victim: DefensePlantUnit? = null
        for (plant in game.plants) {
            if (plant.row != row || plant.stackLayer == 0 || plant.health <= 0 ||
                plant.type.kind == PlantKind.SPIKE || plant.type == MINE || plant.type == TANGLE) continue
            val edge = plant.col + if (plant.type == COB) 1.7f else .7f
            if (edge < x || plant.col + .28f > last) continue
            val previous = victim
            if (previous == null || plant.col > previous.col ||
                plant.col == previous.col && plant.stackLayer > previous.stackLayer) victim = plant
        }
        val hit = victim ?: return x < -.12f
        hit.health -= 20
        hit.hurtMs = 175L
        if (hit.health <= 0) game.plants.remove(hit)
        return true
    }
}
