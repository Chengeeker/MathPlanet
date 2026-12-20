package com.game.maths

/** Short effects only. Neither a sound nor its playback position belongs to the save game. */
internal enum class CueRole(val gain: Float) {
    RHYTHM(.30f), ACTION(.46f), ACCENT(.50f), REWARD(.54f)
}

internal enum class GameCue(val kind: OrbitKind, val clip: Int, val role: CueRole = CueRole.ACTION) {
    COIN(OrbitKind.CHESS, R.raw.cue_coin, CueRole.REWARD),
    PLACE(OrbitKind.CHESS, R.raw.cue_place),
    PROMOTE(OrbitKind.CHESS, R.raw.cue_promote, CueRole.ACCENT),
    REFRESH(OrbitKind.CHESS, R.raw.cue_refresh),
    SWING(OrbitKind.CHESS, R.raw.cue_swing, CueRole.RHYTHM),
    CLASH(OrbitKind.CHESS, R.raw.cue_clash, CueRole.RHYTHM),
    KNOCKOUT(OrbitKind.CHESS, R.raw.cue_knockout, CueRole.ACCENT),

    CHIRP(OrbitKind.PET, R.raw.cue_chirp, CueRole.REWARD),
    SWIPE(OrbitKind.PET, R.raw.cue_swipe),
    PARRY(OrbitKind.PET, R.raw.cue_parry),
    PET_MAGIC(OrbitKind.PET, R.raw.cue_pet_magic),
    PET_GUARD(OrbitKind.PET, R.raw.cue_pet_guard, CueRole.RHYTHM),
    PET_HIT(OrbitKind.PET, R.raw.cue_pet_hit, CueRole.RHYTHM),
    PET_WATER(OrbitKind.PET, R.raw.cue_pet_water, CueRole.RHYTHM),
    PET_FIRE(OrbitKind.PET, R.raw.cue_pet_fire, CueRole.RHYTHM),
    PET_ROCK(OrbitKind.PET, R.raw.cue_pet_rock, CueRole.RHYTHM),
    PET_SPARK(OrbitKind.PET, R.raw.cue_pet_spark, CueRole.RHYTHM),
    PET_WIND(OrbitKind.PET, R.raw.cue_pet_wind, CueRole.RHYTHM),
    FRIEND(OrbitKind.PET, R.raw.cue_friend, CueRole.ACCENT),
    EVOLVE(OrbitKind.PET, R.raw.cue_evolve, CueRole.ACCENT),

    HARVEST(OrbitKind.TRIBE, R.raw.cue_harvest, CueRole.REWARD),
    BUILD(OrbitKind.TRIBE, R.raw.cue_build),
    MARCH(OrbitKind.TRIBE, R.raw.cue_march),
    SAIL(OrbitKind.TRIBE, R.raw.cue_sail),
    VOLLEY(OrbitKind.TRIBE, R.raw.cue_volley, CueRole.RHYTHM),
    SPLASH(OrbitKind.TRIBE, R.raw.cue_splash, CueRole.RHYTHM),

    DROP(OrbitKind.SIEGE, R.raw.cue_drop, CueRole.REWARD),
    DEPLOY(OrbitKind.SIEGE, R.raw.cue_deploy),
    SPELL(OrbitKind.SIEGE, R.raw.cue_spell),
    BOW(OrbitKind.SIEGE, R.raw.cue_bow, CueRole.RHYTHM),
    CANNON(OrbitKind.SIEGE, R.raw.cue_cannon, CueRole.RHYTHM),
    ROUT(OrbitKind.SIEGE, R.raw.cue_rout, CueRole.ACCENT),
    WALL(OrbitKind.SIEGE, R.raw.cue_wall, CueRole.ACCENT),
    STEEL(OrbitKind.SIEGE, R.raw.cue_steel, CueRole.RHYTHM),

    DEAL(OrbitKind.ESTATE, R.raw.cue_deal, CueRole.REWARD),
    CARD(OrbitKind.ESTATE, R.raw.cue_card),
    DEPART(OrbitKind.ESTATE, R.raw.cue_depart),
    LAND(OrbitKind.ESTATE, R.raw.cue_land, CueRole.RHYTHM),
    STEP(OrbitKind.ESTATE, R.raw.cue_step, CueRole.RHYTHM),
    TILL(OrbitKind.ESTATE, R.raw.cue_till, CueRole.ACCENT),
    RENT(OrbitKind.ESTATE, R.raw.cue_rent, CueRole.ACCENT),
    STORE(OrbitKind.ESTATE, R.raw.cue_store),

    CRYSTAL(OrbitKind.BEACON, R.raw.cue_crystal, CueRole.REWARD),
    TOWER(OrbitKind.BEACON, R.raw.cue_tower),
    UPGRADE(OrbitKind.BEACON, R.raw.cue_upgrade),
    WAVE(OrbitKind.BEACON, R.raw.cue_wave),
    BOLT(OrbitKind.BEACON, R.raw.cue_bolt, CueRole.RHYTHM),
    ICE(OrbitKind.BEACON, R.raw.cue_ice, CueRole.RHYTHM),
    BURST(OrbitKind.BEACON, R.raw.cue_burst, CueRole.RHYTHM),
    GUST(OrbitKind.BEACON, R.raw.cue_gust, CueRole.RHYTHM),
    PRISM(OrbitKind.BEACON, R.raw.cue_prism, CueRole.RHYTHM),
    ARC(OrbitKind.BEACON, R.raw.cue_arc, CueRole.RHYTHM),
    LAMP(OrbitKind.BEACON, R.raw.cue_lamp, CueRole.ACCENT),
    CLEAR(OrbitKind.BEACON, R.raw.cue_clear, CueRole.ACCENT);

    // The end of an exchange is more important than a later launch in a
    // catch-up frame. A breached defence must not be replaced by a smaller kill.
    val decisive get() = this == WALL || this == LAMP || this == KNOCKOUT || this == EVOLVE
    val priority: Int get() = when (role) {
        CueRole.RHYTHM -> when (this) {
            SWING, VOLLEY, CANNON, BOW, STEP -> 0
            else -> 1
        }
        CueRole.ACTION -> 2
        CueRole.ACCENT -> if (decisive) 4 else 3
        CueRole.REWARD -> 5
    }

    /** Only related actions may resolve through a launch's quiet window.
     * One display frame can advance four ticks, or eight on a fast board. */
    fun follows(previous: GameCue?): Boolean = when (previous) {
        SWING -> this == CLASH || this == KNOCKOUT
        VOLLEY -> this == SPLASH
        BOW, CANNON -> this == STEEL || this == ROUT || this == WALL
        DEPART, STEP -> this == LAND
        TILL -> this == LAND || this == STORE || this == RENT
        WAVE -> kind == OrbitKind.BEACON && (role == CueRole.RHYTHM || this == CLEAR || this == LAMP)
        SWIPE, PARRY, PET_MAGIC -> kind == OrbitKind.PET && role == CueRole.RHYTHM
        else -> false
    }

    companion object {
        private val rewards = entries.filter { it.role == CueRole.REWARD }.associateBy { it.kind }
        fun reward(kind: OrbitKind) = rewards.getValue(kind)

        fun petHit(type: PetType) = when (type) {
            PetType.GROVE -> PET_HIT
            PetType.TIDE -> PET_WATER
            PetType.CINDER -> PET_FIRE
            PetType.CLIFF -> PET_ROCK
            PetType.STORM -> PET_SPARK
            PetType.BREEZE -> PET_WIND
        }
    }
}

/** Several simulation steps may run in one frame. Play its clearest event only once. */
internal class GameCues {
    private var pending: GameCue? = null

    fun emit(cue: GameCue) {
        // A computer can pass the station and arrive at a shop in four ticks.
        if (cue.priority >= (pending?.priority ?: -1) || cue.follows(pending)) pending = cue
    }

    fun take() = pending.also { pending = null }
}

/** Automatic impacts leave room for deliberate choices, feedback and spoken questions. */
internal class GameCueGate {
    // Slight changes of material pitch on repeated contacts only. Leave melodies in tune.
    private val beats = IntArray(GameCue.entries.size)
    fun rate(cue: GameCue): Float {
        if (cue.role != CueRole.RHYTHM) return 1f
        val i = cue.ordinal
        val rate = when (beats[i]) {
            1 -> .964f
            2 -> 1.027f
            3 -> .983f
            4 -> 1.041f
            else -> 1f
        }
        beats[i] = (beats[i] + 1) % 5
        return rate
    }

    private var nextBeat = 0L
    private var nextTap = 0L
    private var previous: GameCue? = null
    private val repeatAt = LongArray(GameCue.entries.size)

    fun silence() {
        previous = null
        nextBeat = 0L
        nextTap = 0L
        repeatAt.fill(0L)
    }

    fun accept(
        cue: GameCue, now: Long, enabled: Boolean, foreground: Boolean, speaking: Boolean,
        start: () -> Boolean = { true }
    ): Boolean {
        if (!enabled || !foreground || speaking || now < repeatAt[cue.ordinal]) return false
        val cycle = cue.role == CueRole.RHYTHM
        if (!cue.follows(previous)) {
            if (cycle && now < nextBeat) return false
            if (!cycle && cue.role != CueRole.REWARD && now < nextTap && !cue.decisive) return false
        }
        // A rejected SoundPool request must not reserve a future impact slot.
        if (!start()) return false
        previous = cue
        nextBeat = now + when {
            cue == GameCue.SWING -> 105L
            cue == GameCue.DEPART || cue == GameCue.STEP -> 120L
            cue == GameCue.KNOCKOUT || cue == GameCue.ROUT -> 155L
            cycle -> 170L
            cue.role == CueRole.ACTION -> 190L
            else -> 310L
        }
        if (!cycle) nextTap = now + 68L
        // Do not let a companion cue turn into a loophole for rapid repeats.
        if (cycle) repeatAt[cue.ordinal] = nextBeat
        else if (cue.decisive || cue == GameCue.ROUT || cue == GameCue.CLEAR) repeatAt[cue.ordinal] = now + 155L
        return true
    }
}

/** The pool caps concurrent playback, not the age of the active streams.
 * A short second sound may have ended while the first is still playing.
 * Keep a handle per sample, stopping any previous copy before forgetting it. */
internal class GameCueStreams(private val stop: (Int) -> Unit, private val soften: (Int) -> Unit) {
    private val ids = IntArray(GameCue.entries.size)
    private var previous: GameCue? = null

    fun started(cue: GameCue, stream: Int): Boolean {
        if (stream == 0) return false
        for (other in GameCue.entries) {
            val id = ids[other.ordinal]
            if (id == 0) continue
            when {
                id == stream -> ids[other.ordinal] = 0
                other == cue -> stop(id)
                other == previous && cue.follows(other) -> soften(id)
            }
        }
        ids[cue.ordinal] = stream
        previous = cue
        return true
    }

    fun silence() {
        for (id in ids) if (id != 0) stop(id)
        ids.fill(0)
        previous = null
    }
}
