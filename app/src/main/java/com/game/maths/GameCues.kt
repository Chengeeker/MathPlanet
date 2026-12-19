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
    CLASH(OrbitKind.CHESS, R.raw.cue_clash, CueRole.RHYTHM),

    CHIRP(OrbitKind.PET, R.raw.cue_chirp, CueRole.REWARD),
    SWIPE(OrbitKind.PET, R.raw.cue_swipe),
    PARRY(OrbitKind.PET, R.raw.cue_parry),
    PET_MAGIC(OrbitKind.PET, R.raw.cue_pet_magic),
    PET_HIT(OrbitKind.PET, R.raw.cue_pet_hit, CueRole.RHYTHM),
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
    WALL(OrbitKind.SIEGE, R.raw.cue_wall, CueRole.ACCENT),
    STEEL(OrbitKind.SIEGE, R.raw.cue_steel, CueRole.RHYTHM),

    DEAL(OrbitKind.ESTATE, R.raw.cue_deal, CueRole.REWARD),
    CARD(OrbitKind.ESTATE, R.raw.cue_card),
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
    LAMP(OrbitKind.BEACON, R.raw.cue_lamp, CueRole.ACCENT),
    CLEAR(OrbitKind.BEACON, R.raw.cue_clear, CueRole.ACCENT);

    companion object {
        private val rewards = entries.filter { it.role == CueRole.REWARD }.associateBy { it.kind }
        fun reward(kind: OrbitKind) = rewards.getValue(kind)
    }
}

/** Several simulation steps may run in one frame. Play its clearest event only once. */
internal class GameCues {
    private var pending: GameCue? = null

    fun emit(cue: GameCue) {
        if (cue.role.ordinal >= (pending?.role?.ordinal ?: -1)) pending = cue
    }

    fun take() = pending.also { pending = null }
}

/** Automatic impacts leave room for deliberate choices, feedback and spoken questions. */
internal class GameCueGate {
    private var nextBeat = 0L
    private var nextTap = 0L

    fun accept(cue: GameCue, now: Long, enabled: Boolean, foreground: Boolean, speaking: Boolean): Boolean {
        if (!enabled || !foreground || speaking) return false
        val cycle = cue.role == CueRole.RHYTHM
        if (cycle && now < nextBeat || !cycle && cue.role != CueRole.REWARD && now < nextTap) return false
        nextBeat = now + when {
            cue == GameCue.STEP -> 120L
            cycle -> 170L
            cue.role == CueRole.ACTION -> 190L
            else -> 310L
        }
        if (!cycle) nextTap = now + 68L
        return true
    }
}
