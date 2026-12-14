package com.game.maths

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefenseEngineTest {
    private fun engine(field: DefenseBattlefield = DefenseBattlefield.LAWN_POOL) =
        DefenseEngine(Random(7), field).also { it.start() }

    private fun DefenseEngine.advance(ms: Long, difficulty: DefenseDifficulty = DefenseDifficulty.RELAXED) {
        repeat((ms / 100).toInt()) { step(100, difficulty) }
    }

    @Test fun rosterContainsAllClassicPlantsAndZombiesPlusOneOriginal() {
        assertEquals(49, DefensePlant.entries.size)
        assertEquals(27, ZombieKind.entries.size)
        assertEquals(1, ZombieKind.entries.count { it == ZombieKind.DASHER })
    }

    @Test fun campaignCatalogMatchesAllFiftyLevelMilestones() {
        val firstEnemyLevels = mapOf(
            2 to setOf(ZombieKind.SIGNAL), 3 to setOf(ZombieKind.SHELL),
            6 to setOf(ZombieKind.VAULT), 7 to setOf(ZombieKind.DASHER), 8 to setOf(ZombieKind.HEAVY),
            11 to setOf(ZombieKind.NEWSPAPER), 13 to setOf(ZombieKind.SCREEN),
            16 to setOf(ZombieKind.FOOTBALL), 18 to setOf(ZombieKind.DANCER, ZombieKind.BACKUP),
            21 to setOf(ZombieKind.DUCK), 23 to setOf(ZombieKind.SNORKEL),
            26 to setOf(ZombieKind.ZAMBONI, ZombieKind.BOBSLED), 28 to setOf(ZombieKind.DOLPHIN),
            31 to setOf(ZombieKind.JACK), 33 to setOf(ZombieKind.BALLOON), 35 to setOf(ZombieKind.YETI),
            36 to setOf(ZombieKind.DIGGER), 38 to setOf(ZombieKind.POGO),
            41 to setOf(ZombieKind.BUNGEE), 43 to setOf(ZombieKind.LADDER),
            46 to setOf(ZombieKind.CATAPULT), 48 to setOf(ZombieKind.GIANT),
            50 to setOf(ZombieKind.BOSS)
        )
        val plantUnlocks = mapOf(
            1 to DefensePlant.PEA, 2 to DefensePlant.SUN, 3 to DefensePlant.CHERRY,
            4 to DefensePlant.WALL, 6 to DefensePlant.MINE, 7 to DefensePlant.SNOW,
            8 to DefensePlant.CHOMPER, 9 to DefensePlant.DOUBLE, 11 to DefensePlant.PUFF,
            12 to DefensePlant.SUNSHROOM, 13 to DefensePlant.FUME, 14 to DefensePlant.GRAVE,
            16 to DefensePlant.HYPNO, 17 to DefensePlant.SCAREDY, 18 to DefensePlant.ICE,
            19 to DefensePlant.DOOM, 21 to DefensePlant.LILYPAD, 22 to DefensePlant.SQUASH,
            23 to DefensePlant.THREEPEATER, 24 to DefensePlant.TANGLE, 26 to DefensePlant.JALAPENO,
            27 to DefensePlant.SPIKEWEED, 28 to DefensePlant.TORCHWOOD, 29 to DefensePlant.TALLNUT,
            31 to DefensePlant.SEASHROOM, 32 to DefensePlant.PLANTERN, 33 to DefensePlant.CACTUS,
            34 to DefensePlant.BLOVER, 36 to DefensePlant.SPLITPEA, 37 to DefensePlant.STARFRUIT,
            38 to DefensePlant.PUMPKIN, 39 to DefensePlant.MAGNET, 41 to DefensePlant.CABBAGE,
            42 to DefensePlant.FLOWERPOT, 43 to DefensePlant.KERNEL, 44 to DefensePlant.COFFEE,
            46 to DefensePlant.GARLIC, 47 to DefensePlant.UMBRELLA, 48 to DefensePlant.MARIGOLD,
            49 to DefensePlant.MELON
        )
        val stars = listOf(
            listOf(1, 1, 2, 2, 2, 2, 2, 3, 3, 2),
            listOf(2, 2, 3, 3, 2, 3, 3, 3, 4, 3),
            listOf(2, 2, 3, 3, 2, 4, 3, 4, 4, 3),
            listOf(3, 3, 4, 4, 3, 4, 4, 4, 5, 4),
            listOf(3, 3, 4, 4, 3, 4, 4, 5, 5, 5)
        )

        assertEquals(50, DefenseCampaign.levels.size)
        DefenseCampaign.levels.forEach { level ->
            val expectedBattlefield = when (level.id) {
                in 1..10 -> DefenseBattlefield.DAY_LAWN
                in 11..20 -> DefenseBattlefield.NIGHT_LAWN
                in 21..30 -> DefenseBattlefield.DAY_POOL
                35 -> DefenseBattlefield.NIGHT_GARDEN
                in 31..40 -> DefenseBattlefield.FOG_POOL
                in 41..49 -> DefenseBattlefield.ROOFTOP
                else -> DefenseBattlefield.NIGHT_ROOF
            }
            val expectedRows = when (level.id) {
                1 -> setOf(2)
                2, 3 -> setOf(1, 2, 3)
                else -> (0 until expectedBattlefield.rowCount).toSet()
            }
            val expectedPlants = plantUnlocks.filterKeys { it <= level.id }.values.toSet() +
                if (level.id == 41) setOf(DefensePlant.FLOWERPOT) else emptySet()
            val expectedZombies = setOf(ZombieKind.DRIFTER) +
                firstEnemyLevels.filterKeys { it <= level.id }.values.flatten()
            val expectedEvents = if (level.id == 35) emptySet() else firstEnemyLevels[level.id].orEmpty()
                .filterNot {
                    it in setOf(ZombieKind.SIGNAL, ZombieKind.BACKUP, ZombieKind.BOSS, ZombieKind.DASHER)
                }.toSet()
            val local = (level.id - 1) % 10 + 1
            val expectedBudgetOffset = when (local) {
                1, 5 -> -1
                in 7..10 -> 1
                else -> 0
            }

            assertEquals("${level.label} battlefield", expectedBattlefield, level.battlefield)
            assertEquals("${level.label} open rows", expectedRows, level.activeRows)
            assertEquals("${level.label} plant unlocks", expectedPlants, level.allowedPlants)
            assertEquals("${level.label} enemy pool", expectedZombies, level.allowedZombies)
            assertEquals("${level.label} first encounter", expectedEvents, level.spawnEvents.map { it.zombie }.toSet())
            assertEquals("${level.label} budget offset", expectedBudgetOffset, level.budgetOffset)
            assertEquals("${level.label} pressure estimate", stars[(level.id - 1) / 10][local - 1], level.difficulty)
            assertTrue("${level.label} invalid lane", level.activeRows.all { it in 0 until level.battlefield.rowCount })
            assertTrue("${level.label} invalid event window", level.spawnEvents.all {
                it.count > 0 && it.notBeforeSec <= it.deadlineSec && it.telegraphSec >= 0
            })
        }
        assertEquals(150, DefenseCampaign.level(1)?.startingSun)
        assertEquals(setOf(DefensePlant.PEA), DefenseCampaign.level(1)?.allowedPlants)
        assertTrue(DefensePlant.FLOWERPOT in DefenseCampaign.defaultDeck(DefenseCampaign.level(41)!!))
    }

    @Test fun mowerStartsAtLaneEntryAndCrushesZombiesAsItPasses() {
        for (field in DefenseBattlefield.entries) {
            val game = engine(field)
            assertEquals((0 until field.rowCount).toSet(), game.mowerRows)
            game.plants.removeAll { it.row == 2 && it.col == 0 }
            val trigger = DefenseZombieUnit(10_001, if (field.hasPool) ZombieKind.DUCK else ZombieKind.BALLOON, 2, .33f)
            val ahead = DefenseZombieUnit(10_002, if (field.hasPool) ZombieKind.SNORKEL else ZombieKind.DRIFTER, 2, 8.95f)
            val otherLane = DefenseZombieUnit(10_003, ZombieKind.DRIFTER, 1, 2f)
            game.zombies += listOf(trigger, ahead, otherLane)

            game.step(100, DefenseDifficulty.RELAXED)
            assertFalse(2 in game.mowerRows)
            val cleaner = game.explosions.single { it.kind == DefenseEffectKind.MOWER }
            assertEquals(2, cleaner.row)
            assertEquals(MOWER_START_X, cleaner.mowerX, .001f)
            assertTrue(trigger.mowerCrushedMs > 0)
            assertTrue(ahead.totalHealth > 0)

            game.advance(3_000)
            assertFalse(game.zombies.any { it.id == trigger.id || it.id == ahead.id })
            assertTrue(game.zombies.any { it.id == otherLane.id })
            assertEquals(5, game.lives)

            game.zombies += DefenseZombieUnit(10_004, trigger.type, 2, -.49f)
            game.step(100, DefenseDifficulty.RELAXED)
            assertEquals(4, game.lives)
            assertFalse(game.explosions.any { it.kind == DefenseEffectKind.MOWER })
            game.reset()
            assertEquals((0 until field.rowCount).toSet(), game.mowerRows)
        }
        val firstLevel = DefenseCampaign.level(1)!!
        val firstBattle = DefenseEngine(Random(1), firstLevel.battlefield, firstLevel).also { it.start() }
        assertEquals(firstLevel.activeRows, firstBattle.mowerRows)
    }

    @Test fun mowerImmediatelyCatchesAVaultAcrossTheFirstTile() {
        val game = engine(DefenseBattlefield.DAY_LAWN)
        game.plants += DefensePlantUnit(DefensePlant.SUN, 2, 0)
        val vaulter = DefenseZombieUnit(10_001, ZombieKind.VAULT, 2, .7f)
        game.zombies += vaulter
        game.zombies += DefenseZombieUnit(10_002, ZombieKind.DRIFTER, 1, 2f, health = 0)

        game.step(100, DefenseDifficulty.RELAXED)
        assertTrue(vaulter.jumped)
        assertTrue(vaulter.mowerCrushedMs > 0)
        assertTrue(vaulter in game.zombies)
        assertEquals(5, game.lives)
    }

    @Test fun everyCampaignSpawnStaysOnAPlantableLane() {
        val waterOnly = setOf(ZombieKind.DUCK, ZombieKind.SNORKEL, ZombieKind.DOLPHIN)
        val swimmers = waterOnly + FLOAT_VARIANT_ZOMBIES + ZombieKind.BALLOON
        DefenseDifficulty.entries.forEach { difficulty ->
            DefenseCampaign.levels.forEach { level ->
                val game = DefenseEngine(Random(level.id), level.battlefield, level).also { it.start() }
                val firstSpawnAt = mutableMapOf<ZombieKind, Long>()
                repeat(1_500) {
                    game.step(100, difficulty)
                    game.zombies.forEach { firstSpawnAt.putIfAbsent(it.type, game.elapsedMs) }
                    // The spawn catalog is tested independently of whether an idle
                    // player would survive repeated flag waves in Nightmare mode.
                    game.zombies.filter { it.x <= 3f }.forEach {
                        it.health = 0
                        it.armor = 0
                    }
                    assertTrue("${level.label} $difficulty spawned an enemy on a locked lane",
                        game.zombies.all { it.row in level.activeRows })
                    assertTrue("${level.label} $difficulty spawned an enemy on incompatible terrain",
                        game.zombies.all {
                            if (it.row in level.waterRows) it.type in swimmers else it.type !in waterOnly
                        })
                    assertTrue("${level.label} $difficulty dropped sun on a locked lane",
                        game.stars.all { it.row in level.activeRows })
                }
                level.spawnEvents.forEach { event ->
                    val spawnedAt = firstSpawnAt[event.zombie]
                    assertNotNull("${level.label} $difficulty missed ${event.zombie}", spawnedAt)
                    assertTrue("${level.label} $difficulty introduced ${event.zombie} too early",
                        spawnedAt!! >= event.notBeforeSec * 1_000L)
                    assertTrue("${level.label} $difficulty introduced ${event.zombie} after its deadline",
                        spawnedAt <= event.deadlineSec * 1_000L)
                }
            }
        }
    }

    @Test fun finalCampaignHasStationaryMechOutsideWalkerList() {
        val level = DefenseCampaign.level(50)!!
        val game = DefenseEngine(Random(50), level.battlefield, level).also { it.start() }
        val boss = game.special!!.mech!!
        assertFalse(boss.hit(9999))
        repeat(1600) {
            game.step(100, DefenseDifficulty.HARD)
            assertFalse(game.zombies.any { it.type == ZombieKind.BOSS })
            assertTrue(boss.row in level.activeRows)
            game.zombies.clear()
        }
        assertEquals(160_000L, game.elapsedMs)
        assertFalse(game.finished)
        assertEquals(boss.maxHealth, boss.health)
    }

    @Test fun roofRequiresAndStacksPlantsOnFlowerpots() {
        val game = engine(DefenseBattlefield.ROOFTOP)
        assertEquals(15, game.plants.count { it.type == DefensePlant.FLOWERPOT && it.col in 0..2 })
        game.select(DefensePlant.PEA)
        assertTrue(game.tapCell(0, 3).contains("花盆"))
        game.select(DefensePlant.FLOWERPOT)
        game.tapCell(0, 3)
        game.select(DefensePlant.PEA)
        game.tapCell(0, 3)
        assertEquals(listOf(DefensePlant.FLOWERPOT, DefensePlant.PEA),
            game.plants.filter { it.row == 0 && it.col == 3 }.map { it.type })
    }

    @Test fun placementUsesTileRulesForBasesSupportAndGroundPlants() {
        val field = DefenseBattlefield.DAY_POOL
        val level = DefenseCampaign.level(24)!!.copy(startingSun = 1_000)
        val game = DefenseEngine(Random(7), field, level).also { it.start() }
        fun plant(type: DefensePlant, row: Int, col: Int): String {
            game.select(type)
            return game.tapCell(row, col)
        }

        assertTrue(plant(DefensePlant.FLOWERPOT, 2, 0).contains("陆地"))
        assertTrue(game.tapCell(0, 0).startsWith("已种下"))
        assertTrue(plant(DefensePlant.SPIKEWEED, 0, 0).contains("没有底座"))
        assertTrue(game.tapCell(0, 1).startsWith("已种下"))
        assertTrue(plant(DefensePlant.PEA, 0, 0).startsWith("已种下"))
        assertTrue(plant(DefensePlant.PUMPKIN, 0, 2).startsWith("已种下"))
        assertTrue(plant(DefensePlant.PLANTERN, 0, 3).startsWith("已种下"))
        assertTrue(plant(DefensePlant.UMBRELLA, 0, 4).startsWith("已种下"))
        assertTrue(plant(DefensePlant.LILYPAD, 2, 0).startsWith("已种下"))
        assertTrue(plant(DefensePlant.MINE, 2, 0).contains("水路"))
        assertTrue(plant(DefensePlant.SEASHROOM, 2, 0).contains("空水格"))
        assertTrue(plant(DefensePlant.CATTAIL, 2, 0).startsWith("已种下"))
        assertEquals(listOf(DefensePlant.CATTAIL), game.plants.filter { it.row == 2 }.map { it.type })
    }

    @Test fun upgradePlantsRequireAndReplaceTheirBasePlant() {
        val level = DefenseCampaign.level(4)!!.copy(startingSun = 1_000)
        val game = DefenseEngine(Random(4), level.battlefield, level).also { it.start() }
        game.select(DefensePlant.GLOOM)
        assertTrue(game.tapCell(0, 0).contains("大喷菇"))
        val awakeFume = DefensePlantUnit(DefensePlant.FUME, 0, 0, awake = true)
        val cover = DefensePlantUnit(DefensePlant.PUMPKIN, 0, 0)
        game.plants += listOf(awakeFume, cover)
        assertTrue(game.tapCell(0, 0).startsWith("已种下"))
        assertTrue(game.plants.single { it.type == DefensePlant.GLOOM }.awake)
        assertFalse(awakeFume in game.plants)
        assertTrue(cover in game.plants)
        game.select(DefensePlant.IMITATER)
        assertTrue(game.chooseImitaterTarget(DefensePlant.GATLING).contains("不能复制"))
    }

    @Test fun chiliClearsIceFromItsLaneEvenWithoutEnemies() {
        val game = engine(DefenseBattlefield.DAY_LAWN)
        game.iceTrails[2 to 4] = 10_000L
        game.iceTrails[3 to 4] = 10_000L
        game.select(DefensePlant.JALAPENO)
        assertTrue(game.tapCell(2, 4).contains("冰道"))
        assertTrue(game.tapCell(2, 3).startsWith("已种下"))
        game.advance(700)
        assertFalse((2 to 4) in game.iceTrails)
        assertTrue((3 to 4) in game.iceTrails)
    }

    @Test fun zombieEatsPumpkinThenPlantThenFlowerpotOrLilyPad() {
        for ((field, baseType) in listOf(
            DefenseBattlefield.ROOFTOP to DefensePlant.FLOWERPOT,
            DefenseBattlefield.DAY_POOL to DefensePlant.LILYPAD
        )) {
            val game = engine(field)
            game.plants.clear()
            val base = DefensePlantUnit(baseType, 2, 2, health = 20)
            val plant = DefensePlantUnit(DefensePlant.SUN, 2, 2, health = 20)
            val pumpkin = DefensePlantUnit(DefensePlant.PUMPKIN, 2, 2, health = 20)
            // The order in the list must not determine which layer protects the others.
            game.plants += listOf(base, pumpkin, plant)
            val zombie = if (field.hasPool) ZombieKind.DUCK else ZombieKind.DRIFTER
            game.zombies += DefenseZombieUnit(10_000, zombie, 2, 2.8f)

            game.advance(200)
            assertEquals(listOf(base, plant), game.plants)
            game.advance(200)
            assertEquals(listOf(base), game.plants)
            game.advance(200)
            assertTrue(game.plants.isEmpty())

            game.plants += listOf(base.copy(health = baseType.health),
                pumpkin.copy(health = DefensePlant.PUMPKIN.health), plant.copy(health = DefensePlant.SUN.health))
            game.select(DefensePlant.PUMPKIN)
            assertTrue(game.tapCell(2, 2).contains("已经套了"))
            for (type in listOf(DefensePlant.PUMPKIN, DefensePlant.SUN, baseType)) {
                game.toggleShovel()
                assertEquals("已铲除：${type.title}", game.tapCell(2, 2))
            }
        }
    }

    @Test fun roofCampaignStartsWithPotsAndAQuietBuildUp() {
        for (id in 41..50) {
            val level = DefenseCampaign.level(id)!!
            val deck = DefenseCampaign.defaultDeck(level)
            assertTrue(DefensePlant.CABBAGE in deck && DefensePlant.FLOWERPOT in deck)
            assertTrue(level.roofZombiePool!!.none { it in setOf(ZombieKind.DUCK, ZombieKind.DOLPHIN) })
            val game = DefenseEngine(Random(id), level.battlefield, level).also { it.start() }
            val columns = when (id) {
                41 -> 5
                42 -> 4
                else -> 3
            }
            val expected = level.activeRows.flatMap { row -> (0 until columns).map { col -> row to col } }.toSet()
            assertTrue(game.plants.all { it.type == DefensePlant.FLOWERPOT })
            assertEquals(expected, game.plants.map { it.row to it.col }.toSet())
            assertEquals(level.activeRows, game.mowerRows)
            game.reset()
            game.start()
            assertEquals(expected, game.plants.map { it.row to it.col }.toSet())
            if (id == 45 || id == 50) {
                assertTrue(game.special!!.cards.isNotEmpty())
                assertTrue(game.stars.isEmpty())
                continue
            }
            game.advance(36_000)
            assertTrue(game.zombies.isEmpty())
            game.advance(4_000)
            assertEquals(listOf(ZombieKind.DRIFTER), game.zombies.map { it.type })
        }
    }

    @Test fun nightMushroomsWakeAndCoffeeOnlyTargetsMushrooms() {
        val day = engine()
        day.select(DefensePlant.PUFF)
        day.tapCell(0, 0)
        assertFalse(day.plants.single().awake)
        day.select(DefensePlant.COFFEE)
        assertTrue(day.tapCell(0, 0).startsWith("已唤醒"))
        assertTrue(day.plants.single().awake)

        val night = engine(DefenseBattlefield.NIGHT_GARDEN)
        night.select(DefensePlant.PUFF)
        night.tapCell(0, 0)
        assertTrue(night.plants.single().awake)
        night.select(DefensePlant.SUN)
        night.tapCell(0, 1)
        night.select(DefensePlant.COFFEE)
        assertTrue(night.tapCell(0, 1).contains("沉睡的蘑菇"))
        assertEquals(DefensePlant.SUN, night.plants.last().type)
    }

    @Test fun imitaterCopiesSelectedPlantWithVisibleTransformState() {
        val game = engine()
        game.select(DefensePlant.IMITATER)
        game.chooseImitaterTarget(DefensePlant.PEA)
        game.tapCell(0, 0)
        val mimic = game.plants.single()
        assertEquals(DefensePlant.PEA, mimic.disguiseType)
        assertEquals(800L, mimic.transformingMs)
        game.advance(800)
        assertEquals(DefensePlant.PEA, mimic.type)
        assertEquals(0L, mimic.transformingMs)
    }

    @Test fun starfruitFiresBackwardAndFourDiagonalOrVerticalShots() {
        val game = engine()
        val plant = DefensePlantUnit(DefensePlant.STARFRUIT, 2, 2)
        game.plants += plant
        game.zombies += DefenseZombieUnit(1, ZombieKind.DRIFTER, 2, 6f)
        game.advance(1_500)
        val shots = game.shots.filter { it.sourceType == DefensePlant.STARFRUIT }
        assertEquals(5, shots.size)
        assertEquals(setOf(-1f to 0f, 1f to -.5f, 1f to .5f, 0f to -1f, 0f to 1f),
            shots.map { it.direction to it.laneDirection }.toSet())
    }

    @Test fun screenDoorTakesDamageFromPeas() {
        val game = engine()
        game.plants += DefensePlantUnit(DefensePlant.PEA, 0, 0)
        val zombie = DefenseZombieUnit(1, ZombieKind.SCREEN, 0, 3f)
        game.zombies += zombie
        game.advance(4_000)
        assertTrue(zombie.armor < ZombieKind.SCREEN.armor)
        assertFalse(zombie.equipmentRemoved)
    }

    @Test fun magnetRemovesBucketAndRecordsFallingGearAnimation() {
        val game = engine(DefenseBattlefield.NIGHT_GARDEN)
        game.plants += DefensePlantUnit(DefensePlant.MAGNET, 0, 0, elapsedMs = 3_000).apply { awake = true }
        val zombie = DefenseZombieUnit(1, ZombieKind.HEAVY, 0, 2f)
        game.zombies += zombie
        game.step(100, DefenseDifficulty.RELAXED)
        assertTrue(zombie.equipmentRemoved)
        assertEquals(0, zombie.armor)
        assertTrue(zombie.gearLostMs > 0L)
        assertTrue(game.explosions.any { it.kind == DefenseEffectKind.MAGNET })
    }

    @Test fun damagedRoadConeFallsOffWithAVisibleStateWindow() {
        val game = engine()
        val zombie = DefenseZombieUnit(1, ZombieKind.SHELL, 0, 1.25f)
        game.zombies += zombie
        game.shots += DefenseShot(0, .8f, 400, false, sourceType = DefensePlant.PEA,
            targetKind = PlantKind.SHOT)
        game.step(100, DefenseDifficulty.RELAXED)
        assertTrue(zombie.equipmentRemoved)
        assertTrue(zombie.gearLostMs > 0L)
    }

    @Test fun magnetMakesDiggerSurfaceAndPogoStopJumping() {
        val game = engine(DefenseBattlefield.NIGHT_GARDEN)
        game.plants += DefensePlantUnit(DefensePlant.MAGNET, 0, 0, elapsedMs = 3_000).apply { awake = true }
        val digger = DefenseZombieUnit(1, ZombieKind.DIGGER, 0, 2f, underground = true)
        game.zombies += digger
        game.step(100, DefenseDifficulty.RELAXED)
        assertFalse(digger.underground)
        assertFalse(digger.returning)
        assertEquals(2f, digger.x, .001f)
        assertTrue(digger.emergingMs > 0L)

        val second = engine(DefenseBattlefield.NIGHT_GARDEN)
        second.plants += DefensePlantUnit(DefensePlant.MAGNET, 0, 0, elapsedMs = 3_000).apply { awake = true }
        val pogo = DefenseZombieUnit(1, ZombieKind.POGO, 0, 2f, jumpingMs = 500)
        second.zombies += pogo
        second.step(100, DefenseDifficulty.RELAXED)
        assertTrue(pogo.equipmentRemoved)
        assertTrue(pogo.jumped)
    }

    @Test fun bungeeCapturesAcrossRowsAndCarriesPlantOnRetreat() {
        val game = engine()
        game.plants += DefensePlantUnit(DefensePlant.PEA, 3, 2)
        val zombie = DefenseZombieUnit(1, ZombieKind.BUNGEE, 0, 3f)
        game.zombies += zombie
        game.advance(2_000)
        assertFalse(game.plants.any { it.type == DefensePlant.PEA })
        assertEquals(DefensePlant.PEA, zombie.capturedPlantType)
        assertTrue(zombie.attackTriggered)
        game.advance(1_100)
        assertTrue(zombie.retreating)
        assertTrue(zombie.x > 2.65f)
    }

    @Test fun umbrellaBlocksBungeeAndShowsShieldEffect() {
        val game = engine()
        val umbrella = DefensePlantUnit(DefensePlant.UMBRELLA, 1, 2)
        game.plants += umbrella
        val target = DefensePlantUnit(DefensePlant.PEA, 2, 3)
        game.plants += target
        val zombie = DefenseZombieUnit(1, ZombieKind.BUNGEE, 0, 3.2f, targetRow = 2, targetCol = 3)
        game.zombies += zombie
        game.step(100, DefenseDifficulty.RELAXED)
        assertTrue(game.plants.contains(target))
        assertTrue(zombie.retreating)
        assertTrue(zombie.health > 0)
        assertTrue(game.explosions.any { it.kind == DefenseEffectKind.SHIELD })
        assertTrue("Blocking opens the umbrella canopy", umbrella.attackMs > 0)
    }

    @Test fun bungeeWithNoTargetLeavesWithoutCostingALife() {
        val game = engine()
        val zombie = DefenseZombieUnit(1, ZombieKind.BUNGEE, 0, 3f)
        game.zombies += zombie
        game.advance(3_000)
        assertTrue(zombie.retreating)
        assertTrue(zombie.health > 0)
        assertEquals(5, game.lives)
    }

    @Test fun ladderIsPlacedAndLetsNextZombiePass() {
        val game = engine()
        val plant = DefensePlantUnit(DefensePlant.WALL, 0, 2)
        val pea = DefensePlantUnit(DefensePlant.PEA, 1, 2)
        game.plants += listOf(plant, pea)
        val ladder = DefenseZombieUnit(1, ZombieKind.LADDER, 0, 3f)
        val otherLadder = DefenseZombieUnit(3, ZombieKind.LADDER, 1, 3f)
        game.zombies += listOf(ladder, otherLadder)
        game.step(100, DefenseDifficulty.RELAXED)
        assertTrue(plant.laddered)
        assertTrue(ladder.equipmentRemoved)
        val following = DefenseZombieUnit(2, ZombieKind.DRIFTER, 0, 3f)
        game.zombies += following
        game.step(100, DefenseDifficulty.RELAXED)
        assertEquals(1.4f, following.x, .001f)
        assertEquals(DefensePlant.WALL.health, plant.health)
        assertFalse(pea.laddered)
        assertFalse(otherLadder.equipmentRemoved)
        assertTrue(pea.health < DefensePlant.PEA.health)
    }

    @Test fun yetiRetreatsAndGiantThrowsImp() {
        val game = engine()
        val yeti = DefenseZombieUnit(1, ZombieKind.YETI, 0, 5f, specialMs = 9_900)
        val giant = DefenseZombieUnit(2, ZombieKind.GIANT, 1, 5f).apply { health = 1_400 }
        game.zombies += yeti
        game.zombies += giant
        game.step(100, DefenseDifficulty.RELAXED)
        assertTrue(yeti.retreating)
        assertTrue(yeti.x > 5f)
        game.advance(GIANT_WINDUP_MS)
        assertTrue(game.zombies.any { it.type == ZombieKind.IMP })
    }

    @Test fun graveBusterClearsGraveAndBloverClearsAirborneWithWindAnimation() {
        val night = engine(DefenseBattlefield.NIGHT_GARDEN)
        night.select(DefensePlant.GRAVE)
        night.tapCell(0, 2)
        night.advance(1_300)
        assertFalse((0 to 2) in night.gravestones)
        assertFalse(night.plants.any { it.type == DefensePlant.GRAVE })

        val game = engine()
        game.plants += DefensePlantUnit(DefensePlant.BLOVER, 0, 0)
        game.zombies += DefenseZombieUnit(1, ZombieKind.BALLOON, 0, 5f)
        game.step(100, DefenseDifficulty.RELAXED)
        assertFalse(game.zombies.any { it.type == ZombieKind.BALLOON })
        assertTrue(game.explosions.any { it.kind == DefenseEffectKind.WIND })
    }

    @Test fun adventureFogIsPresentAtStartAndAdvancesByFogLevel() {
        fun level(id: Int) = DefenseCampaign.level(id)!!.let {
            DefenseEngine(Random(id), it.battlefield, it).also { game -> game.start() }
        }
        val first = level(31)
        assertFalse(first.isFogged(0, 5))
        assertTrue(first.isFogged(0, 6))
        val second = level(32)
        assertFalse(second.isFogged(0, 4))
        assertTrue(second.isFogged(0, 5))
        val later = level(37)
        assertFalse(later.isFogged(0, 3))
        assertTrue(later.isFogged(0, 4))
        val final = level(39)
        assertTrue(final.isFogged(0, 4))
        val storm = level(40)
        assertFalse(storm.isFogged(0, 8))
    }

    @Test fun planternRevealsNearbyTilesInsideTheFogBand() {
        val game = engine(DefenseBattlefield.NIGHT_GARDEN)
        game.plants += DefensePlantUnit(DefensePlant.PLANTERN, 2, 4)
        assertFalse(game.isFogged(0, 2))
        assertFalse(game.isFogged(0, 7))
        assertTrue(game.isFogged(0, 8))
    }

    @Test fun chapterFourVaseLevelHasNoFogAndStillAllowsPlantern() {
        val level = DefenseCampaign.level(35)!!
        val game = DefenseEngine(Random(35), level.battlefield, level).also { it.start() }
        val lamp = game.special!!.cards.single()
        assertEquals(DefensePlant.PLANTERN, lamp.plant)
        game.tapSupply(lamp, GameSettings())
        assertTrue(game.answer(game.question!!.problem.answer.toDouble(), DefenseDifficulty.RELAXED))
        game.tapSupply(lamp, GameSettings())
        assertTrue(game.tapCell(0, 0).startsWith("已种下"))
        assertFalse(game.isFogged(0, 8))
    }

    @Test fun marigoldCoinIsAutoCollectedByAwakeGoldMagnet() {
        val game = engine()
        game.select(DefensePlant.MAGNET)
        game.tapCell(0, 0)
        game.select(DefensePlant.GOLDMAGNET)
        game.tapCell(0, 0)
        assertTrue(game.plants.single().awake)
        game.select(DefensePlant.MARIGOLD)
        game.tapCell(0, 1)
        game.advance(30_000)
        assertEquals(0, game.stars.count { it.coin })
        assertTrue(game.starFlights.isNotEmpty())
        assertEquals(1, game.collectedStars)
    }

    @Test fun roofBossLaunchesVisibleProjectileAtPlants() {
        val game = engine(DefenseBattlefield.ROOFTOP)
        val pea = DefensePlantUnit(DefensePlant.PEA, 2, 2)
        game.plants += pea
        val boss = DefenseZombieUnit(1, ZombieKind.BOSS, 2, 7f, specialMs = 2_500)
        game.zombies += boss
        game.step(100, DefenseDifficulty.RELAXED)
        assertNotNull(game.zombieShots.singleOrNull())
        game.advance(700)
        assertTrue(pea.health < DefensePlant.PEA.health)
    }
    @Test fun armedMineDetonatesBeforeAnEnemyCanChewIt() {
        val game = engine(DefenseBattlefield.DAY_LAWN)
        val mine = DefensePlantUnit(DefensePlant.MINE, 2, 3,
            elapsedMs = MINE_ARMING_MS, armed = false)
        val enemy = DefenseZombieUnit(1, ZombieKind.DRIFTER, 2, 4.04f)
        game.plants += mine
        game.zombies += enemy
        game.step(100, DefenseDifficulty.RELAXED)
        assertFalse(game.plants.contains(mine))
        assertTrue(enemy.totalHealth <= 0)
        assertTrue(game.explosions.any { it.kind == DefenseEffectKind.BLAST })
    }

    @Test fun unarmedMineCanStillBeChewed() {
        val game = engine(DefenseBattlefield.DAY_LAWN)
        val mine = DefensePlantUnit(DefensePlant.MINE, 2, 3)
        game.plants += mine
        game.zombies += DefenseZombieUnit(1, ZombieKind.DRIFTER, 2, 4.04f)
        game.advance(500)
        assertTrue(mine.health < DefensePlant.MINE.health)
        assertTrue(game.plants.contains(mine))
    }

    @Test fun specialZombiesUnlockAndFlagWaveActuallyHasAGroup() {
        assertFalse(ZombieKind.DASHER in DefenseCampaign.level(6)!!.allowedZombies)
        assertTrue(ZombieKind.DASHER in DefenseCampaign.level(7)!!.allowedZombies)
        assertTrue(ZombieKind.YETI in DefenseCampaign.level(35)!!.allowedZombies)
        val freeGame = engine(DefenseBattlefield.DAY_LAWN)
        freeGame.advance(45_000)
        assertFalse("A big wave must not arrive during the initial setup period",
            freeGame.zombies.any { it.type == ZombieKind.SIGNAL })
        freeGame.advance(66_900)
        assertFalse(freeGame.zombies.any { it.type == ZombieKind.DASHER })
        // Isolate the new wave from ordinary zombies that entered earlier.
        freeGame.zombies.clear()
        freeGame.advance(100)
        assertEquals(1, freeGame.zombies.count { it.type == ZombieKind.SIGNAL })
        assertEquals("The first frame of a flag wave should have only its leader",
            1, freeGame.zombies.size)
        freeGame.advance(2_000)
        assertTrue(freeGame.zombies.any { it.type == ZombieKind.DASHER })

        val level = DefenseCampaign.level(7)!!
        val campaign = DefenseEngine(Random(7), level.battlefield, level).also { it.start() }
        var leaderSeen = false
        var dasherSeen = false
        repeat(1_500) {
            campaign.step(100, DefenseDifficulty.RELAXED)
            leaderSeen = leaderSeen || campaign.zombies.any { it.type == ZombieKind.SIGNAL }
            if (campaign.zombies.any { it.type == ZombieKind.DASHER }) {
                assertTrue(leaderSeen)
                dasherSeen = true
            }
            campaign.zombies.clear()
        }
        assertTrue(dasherSeen)
    }

    @Test fun beginnerCampaignHasFewWavesAndNoFlagZombies() {
        val first = DefenseCampaign.level(1)!!
        assertTrue(first.flagWaveTimesSec.isEmpty())
        assertEquals(3, first.normalSpawnLimit)
        assertEquals(1, first.maxNormalGroupSize)
        val game = DefenseEngine(Random(1), first.battlefield, first).also { it.start() }
        val encountered = mutableSetOf<Long>()
        repeat(1_500) {
            game.step(100, DefenseDifficulty.RELAXED)
            game.zombies.forEach { encountered += it.id }
        }
        assertTrue("1-1 should still introduce some zombies", encountered.isNotEmpty())
        assertTrue("1-1 must remain a small tutorial", encountered.size <= 3)
        assertTrue(game.zombies.none { it.type == ZombieKind.SIGNAL })
        assertNull(game.flagWarning())
    }

    @Test fun campaignFlagWavesScaleWithProgressInsteadOfRepeatingEvery45Seconds() {
        assertEquals(listOf(116), DefenseCampaign.level(2)!!.flagWaveTimesSec)
        assertEquals(listOf(96, 135), DefenseCampaign.level(9)!!.flagWaveTimesSec)
        assertTrue(DefenseCampaign.level(50)!!.flagWaveTimesSec.isEmpty())
        DefenseCampaign.levels.forEach { level ->
            assertTrue("Too many flag waves in level " + level.label,
                level.flagWaveTimesSec.size <= 2)
            assertTrue(level.flagWaveTimesSec.all { it in 90..140 })
            assertTrue(level.normalSpawnLimit in 3..6)
        }
    }
}
