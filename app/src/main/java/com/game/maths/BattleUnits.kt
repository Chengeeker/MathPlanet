package com.game.maths

// Keep each pair in the same order. This is the on-disk order, independent of enum ordinals.
internal fun BattleWriter.plant(value: DefensePlantUnit) = with(value) {
    enum(type)
    writeInt(row)
    writeInt(col)
    writeInt(health)
    writeLong(elapsedMs)
    writeBoolean(armed)
    writeLong(attackMs)
    writeBoolean(frightened)
    writeBoolean(awake)
    writeLong(ageMs)
    writeBoolean(laddered)
    writeBoolean(activated)
    writeLong(targetZombieId)
    enumOrNull(disguiseType)
    writeLong(transformingMs)
    writeLong(hurtMs)
    writeBoolean(facingLeft)
    writeInt(fumesLeft)
    writeLong(nextFumeMs)
    writeLong(stretchMs)
    writeLong(magnetCooldownMs)
}

internal fun BattleReader.plant() = DefensePlantUnit(
    type = enum<DefensePlant>(),
    row = readInt(),
    col = readInt(),
    health = readInt(),
    elapsedMs = readLong(),
    armed = readBoolean(),
    attackMs = readLong(),
    frightened = readBoolean(),
    awake = readBoolean(),
    ageMs = readLong(),
    laddered = readBoolean(),
    activated = readBoolean(),
    targetZombieId = readLong(),
    disguiseType = enumOrNull<DefensePlant>(),
    transformingMs = readLong(),
    hurtMs = readLong(),
    facingLeft = readBoolean(),
    fumesLeft = readInt(),
    nextFumeMs = readLong(),
    stretchMs = readLong(),
    magnetCooldownMs = readLong()
)

internal fun BattleWriter.zombie(value: DefenseZombieUnit) = with(value) {
    writeLong(id)
    enum(type)
    writeInt(row)
    writeFloat(x)
    writeInt(health)
    writeInt(spawnArmor)
    writeLong(biteElapsedMs)
    writeLong(slowedMs)
    writeBoolean(jumped)
    writeLong(specialMs)
    writeBoolean(angry)
    writeBoolean(underground)
    writeBoolean(returning)
    writeBoolean(summoned)
    writeBoolean(friendly)
    writeInt(spawnBudgetCost)
    writeBoolean(equipmentRemoved)
    writeLong(swallowedMs)
    writeInt(swallowedByCol)
    writeLong(stunnedMs)
    writeLong(actionMs)
    writeLong(jumpingMs)
    writeBoolean(retreating)
    writeBoolean(diveUnderwater)
    writeInt(targetRow)
    writeInt(targetCol)
    writeBoolean(attackTriggered)
    writeLong(gearLostMs)
    enumOrNull(capturedPlantType)
    writeLong(mowerCrushedMs)
    optional(graft) { enum(it.type); it.save(this) }
    writeInt(sledSeat)
    writeLong(emergingMs)
    writeBoolean(turnAfterDig)
    writeLong(diggerPauseMs)
    writeLong(fallingMs)
    writeLong(throwMs)
    writeLong(dancerId)
    writeInt(danceSlot)
    writeInt(ballsLeft)
    writeLong(boxOpensMs)
    writeLong(boxFuseMs)
    writeInt(armor)
    writeInt(spawnHealth)
    writeLong(animationMs)
    writeFloat(jumpStartX)
    writeLong(jumpDurationMs)
    writeBoolean(biting)
}

internal fun BattleReader.zombie() = DefenseZombieUnit(
    id = readLong(),
    type = enum<ZombieKind>(),
    row = readInt(),
    x = readFloat(),
    health = readInt(),
    // The sled needs its original armor to split the riders' health correctly.
    armor = readInt(),
    biteElapsedMs = readLong(),
    slowedMs = readLong(),
    jumped = readBoolean(),
    specialMs = readLong(),
    angry = readBoolean(),
    underground = readBoolean(),
    returning = readBoolean(),
    summoned = readBoolean(),
    friendly = readBoolean(),
    spawnBudgetCost = readInt(),
    equipmentRemoved = readBoolean(),
    swallowedMs = readLong(),
    swallowedByCol = readInt(),
    stunnedMs = readLong(),
    actionMs = readLong(),
    jumpingMs = readLong(),
    retreating = readBoolean(),
    diveUnderwater = readBoolean(),
    targetRow = readInt(),
    targetCol = readInt(),
    attackTriggered = readBoolean(),
    gearLostMs = readLong(),
    capturedPlantType = enumOrNull<DefensePlant>(),
    mowerCrushedMs = readLong(),
    graft = optional { GraftAttack(enum<DefensePlant>()).also { it.restore(this) } },
    sledSeat = readInt(),
    emergingMs = readLong(),
    turnAfterDig = readBoolean(),
    diggerPauseMs = readLong(),
    fallingMs = readLong(),
    throwMs = readLong(),
    dancerId = readLong(),
    danceSlot = readInt(),
    ballsLeft = readInt(),
    boxOpensMs = readLong(),
    boxFuseMs = readLong()
).apply {
    armor = readInt()
    spawnHealth = readInt()
    animationMs = readLong()
    jumpStartX = readFloat()
    jumpDurationMs = readLong()
    biting = readBoolean()
}

internal fun BattleWriter.shot(value: DefenseShot) = with(value) {
    writeInt(row)
    writeFloat(x)
    writeInt(damage)
    writeBoolean(slows)
    writeFloat(splash)
    writeBoolean(pierces)
    writeFloat(speed)
    writeFloat(direction)
    enum(targetKind)
    writeInt(splashRows)
    writeFloat(launchX)
    writeFloat(landingX)
    writeLong(flightDurationMs)
    writeLong(flightElapsedMs)
    writeFloat(arcHeightCells)
    writeFloat(arcOffsetCells)
    enum(sourceType)
    writeInt(sourceCol)
    writeBoolean(homing)
    writeLong(targetId)
    writeFloat(lane)
    writeFloat(targetX)
    writeFloat(targetLane)
    writeBoolean(vectorShot)
    writeFloat(laneDirection)
    writeBoolean(stuns)
    writeBoolean(butter)
    optional(roofBlockAtX) { writeFloat(it) }
    writeBoolean(impactAtEnd)
    writeInt(impactRow)
    writeFloat(impactX)
    writeBoolean(burning)
    writeBoolean(spent)
    items(hitIds) { writeLong(it) }
    writeBoolean(aimsAtMech)
    writeInt(sourceRow)
    writeInt(burstIndex)
    writeLong(delayMs)
    writeBoolean(highSpike)
}

internal fun BattleReader.shot() = DefenseShot(
    row = readInt(),
    x = readFloat(),
    damage = readInt(),
    slows = readBoolean(),
    splash = readFloat(),
    pierces = readBoolean(),
    speed = readFloat(),
    direction = readFloat(),
    targetKind = enum<PlantKind>(),
    splashRows = readInt(),
    launchX = readFloat(),
    landingX = readFloat(),
    flightDurationMs = readLong(),
    flightElapsedMs = readLong(),
    arcHeightCells = readFloat(),
    arcOffsetCells = readFloat(),
    sourceType = enum<DefensePlant>(),
    sourceCol = readInt(),
    homing = readBoolean(),
    targetId = readLong(),
    lane = readFloat(),
    targetX = readFloat(),
    targetLane = readFloat(),
    vectorShot = readBoolean(),
    laneDirection = readFloat(),
    stuns = readBoolean(),
    butter = readBoolean(),
    roofBlockAtX = optional { readFloat() },
    impactAtEnd = readBoolean(),
    impactRow = readInt(),
    impactX = readFloat(),
    burning = readBoolean(),
    spent = readBoolean(),
    hitIds = items { readLong() }.toMutableSet(),
    aimsAtMech = readBoolean(),
    sourceRow = readInt(),
    burstIndex = readInt(),
    delayMs = readLong(),
    highSpike = readBoolean()
)

internal fun BattleWriter.star(value: FallingStar) = with(value) {
    writeLong(id)
    writeInt(row)
    writeInt(col)
    writeFloat(progress)
    writeLong(ageMs)
    writeInt(this.value)
    writeBoolean(coin)
    writeBoolean(largeSun)
}

internal fun BattleReader.star() = FallingStar(
    id = readLong(),
    row = readInt(),
    col = readInt(),
    progress = readFloat(),
    ageMs = readLong(),
    value = readInt(),
    coin = readBoolean(),
    largeSun = readBoolean()
)

internal fun BattleWriter.zombieShot(value: DefenseZombieShot) = with(value) {
    writeInt(row)
    writeInt(col)
    writeInt(targetRow)
    writeInt(targetCol)
    writeLong(remainingMs)
    writeLong(durationMs)
    writeInt(damage)
    writeFloat(launchX)
    enum(source)
}

internal fun BattleReader.zombieShot() = DefenseZombieShot(
    row = readInt(),
    col = readInt(),
    targetRow = readInt(),
    targetCol = readInt(),
    remainingMs = readLong(),
    durationMs = readLong(),
    damage = readInt(),
    launchX = readFloat(),
    source = enum<ZombieKind>()
)

internal fun BattleWriter.graftPea(value: GraftPea) {
    writeInt(value.row)
    writeFloat(value.origin)
    writeFloat(value.x)
}

internal fun BattleReader.graftPea() = GraftPea(readInt(), readFloat(), readFloat())
