package com.game.maths

import org.junit.Assert.*
import org.junit.Test

class OrbitInteractionTest {
    @Test fun onlyAWonOrLostRoundMakesAResultSound() {
        val sounds = mutableListOf<Boolean>()
        for (result in listOf(OrbitResult.PLAYING, OrbitResult.DRAW)) result.announce { sounds += it }
        assertTrue(sounds.isEmpty())
        OrbitResult.WON.announce { sounds += it }
        OrbitResult.LOST.announce { sounds += it }
        assertEquals(listOf(true, false), sounds)
    }

    @Test fun numericDraftGuidanceNeverRejectsValidDecimalsOrSigns() {
        for (value in listOf("", "0", "11", "2.", "−3", "2÷0.5", "1÷.2+0", "9÷−3", "12.5×2.3")) {
            assertNull(value, orbitDraftHint(value))
        }
        for (value in listOf("1÷0", "2÷−0.00", "1÷.0+2", "4÷0×3")) {
            assertEquals(value, "除数不能是 0", orbitDraftHint(value))
        }
        assertEquals("一个数只能有一个小数点", orbitDraftHint("2..3"))
        assertEquals("一个数只能有一个小数点", orbitDraftHint(".2+.1.2"))
        assertEquals("请补全算式", orbitDraftHint("2×"))
        assertEquals("已到上限，请删减后再算", orbitDraftHint("1".repeat(31) + "+"))
    }

    @Test fun launchMenusOnlyLimitEnlargedTextOnNarrowDevices() {
        assertEquals(.9f, adventureMenuScale(320, .9f), .001f)
        assertEquals(1f, adventureMenuScale(360, 1f), .001f)
        assertEquals(1.15f, adventureMenuScale(320, 2f), .001f)
        assertEquals(1.25f, adventureMenuScale(360, 2f), .001f)
        assertEquals(1.2f, adventureMenuScale(430, 1.2f), .001f)
        assertEquals(2f, adventureMenuScale(600, 2f), .001f)
    }

    @Test fun labelsRespectShortLandscapeWithoutResizingTabletText() {
        assertEquals(.9f, orbitLabelScale(640, 360, .9f), .001f)
        assertEquals(1f, orbitLabelScale(640, 360, 1f), .001f)
        assertEquals(1.18f, orbitLabelScale(640, 360, 2f), .001f)
        assertEquals(1.10f, orbitLabelScale(720, 310, 2f), .001f)
        assertEquals(1.25f, orbitLabelScale(915, 420, 1.5f), .001f)
        assertEquals(1.50f, orbitLabelScale(1280, 800, 1.5f), .001f)
    }

    @Test fun consecutiveTapsCannotCrossFromAnAnswerIntoCombat() {
        val guard = OrbitTapGuard()
        assertFalse(guard.block("answer", 1000, 433f, 132f))
        guard.released(1050)
        assertTrue(guard.block("battle", 1260, 433f, 132f))
        assertTrue(guard.block("battle", 1420, 437f, 125f))
        assertFalse(guard.block("battle", 2010, 433f, 132f))
        assertFalse(guard.block("battle", 2100, 433f, 132f))
    }

    @Test fun pressingAnotherControlAndRepeatedDigitsNeedNoDelay() {
        val guard = OrbitTapGuard()
        assertFalse(guard.block("board", 5, 40f, 70f))
        assertFalse(guard.block("keypad", 105, 140f, 170f))
        repeat(3) { assertFalse(guard.block("keypad", 140L + 30L * it, 140f, 170f)) }
        guard.released(700)
        assertTrue(guard.block("board", 840, 140f, 169f))
        assertFalse(guard.block("board", 910, 140f, 216f))
    }

    @Test fun crossingFromPauseToRestartOrSellingMustNotSpendTwice() {
        for ((from, to) in listOf("pause" to "restart", "sale" to "confirm", "depart" to "buy")) {
            val guard = OrbitTapGuard()
            assertFalse(guard.block(from, 40, 204f, 258f))
            assertTrue(guard.block(to, 447, 206f, 260f))
            assertFalse(guard.block(to, 470, 430f, 260f))
        }
    }

    @Test fun aPreviewAndItsPurchaseAreSeparateTouchTargetsWithinTheSamePanel() {
        val island = TribeGame(1, 12L, "")
        repeat(2) { island.earn() }
        island.pick(0)
        val guard = OrbitTapGuard()
        assertFalse(guard.block(island.touchPage(), 1000, 575f, 152f))
        island.preview(TribeBuilding.PORT)
        assertTrue(guard.block(island.touchPage(), 1200, 575f, 152f))
        assertNull(island.island.site(0))
        assertFalse(guard.block(island.touchPage(), 1750, 575f, 152f))
        island.construct(TribeBuilding.PORT)
        assertEquals(TribeBuilding.PORT, island.island.site(0)?.type)
        assertTrue(guard.block(island.touchPage(), 1960, 575f, 152f))
    }

    @Test fun theSameTowerChangesItsTouchPageAfterAnUpgradeAndBeforeSelling() {
        val game = BeaconGame(1, 12L)
        repeat(2) { game.earn() }
        game.choose(BeaconKind.ARROW)
        game.tap(10)
        game.tap(10)
        val first = game.touchPage()
        game.upgrade(10, 1)
        val second = game.touchPage()
        assertNotEquals(first, second)
        game.offerSale(10)
        assertNotEquals(second, game.touchPage())
        assertTrue(game.cancel())
        assertEquals(second, game.touchPage())
    }

    @Test fun compactShopCannotSelectOrBuyThroughTheButtonThatRevealedIt() {
        val game = ChessGame(1, 12)
        game.earn()
        val guard = OrbitTapGuard()
        assertFalse(guard.block(game.shopTouchPage(false), 1000, 322f, 287f))
        assertTrue(guard.block(game.shopTouchPage(true), 1200, 322f, 287f))
        assertFalse(guard.block(game.shopTouchPage(true), 1230, 129f, 154f))
        game.select(0)
        assertTrue(guard.block(game.shopTouchPage(false), 1480, 129f, 154f))
        assertTrue(guard.block(game.shopTouchPage(false), 1620, 129f, 154f))
        assertEquals(3, game.coins)
        assertEquals(0, game.deployed)
        // A deliberate tap at a different landing square must respond at once.
        assertFalse(guard.block(game.shopTouchPage(false), 1650, 46f, 154f))
        game.tap(2)
        assertEquals(1, game.coins)
        assertEquals(1, game.deployed)
        assertTrue(guard.block(game.shopTouchPage(false), 1750, 46f, 154f))
    }

    @Test fun compactEquipmentConfirmationDoesNotAlsoActivateTheNextShop() {
        val game = ChessGame(1, 12)
        game.earn()
        game.select(0)
        game.tap(3)
        game.deploy()
        var ticks = 0
        while (game.running && ticks++ < 500) game.advance()
        assertTrue(game.choosing)
        val guard = OrbitTapGuard()
        assertFalse(guard.block(game.shopTouchPage(true), 1000, 178f, 293f))
        game.equip(game.prizes.first())
        assertTrue(guard.block(game.shopTouchPage(false), 1150, 178f, 293f))
        assertTrue(guard.block(game.shopTouchPage(true), 1300, 178f, 293f))
        assertFalse(guard.block(game.shopTouchPage(true), 1900, 178f, 293f))
    }

    @Test fun shortChessWindowShowsCardsBesideTheBoardWhileKeepingEveryFrontCellTouchable() {
        for (width in listOf(388, 395, 411, 479, 480, 568)) {
            assertFalse(chessStackedShop(width, 268))
            val arena = width - 152 - 8
            val grid = ChessGrid(androidx.compose.ui.geometry.Size(arena.toFloat(), 144f))
            for (slot in 0..11) {
                assertTrue("width=$width slot=$slot", grid.width(slot) >= 48f)
                assertTrue(grid.bounds(slot).height >= 48)
            }
        }
        assertTrue(chessStackedShop(360, 268))
        assertTrue(chessStackedShop(387, 268))
        assertTrue(chessStackedShop(395, 560))
        assertFalse(chessStackedShop(840, 560))
    }

    @Test fun aShortSplitWindowFitsWholeLevelsAlongsideTheScrollableGoal() {
        // 790 x 640 px at 2x, minus 10 dp padding on both sides and 5 dp at each edge.
        assertEquals(162, orbitSidePanelMinWidth(375, 310))
        for (width in listOf(300, 314, 346, 375, 406)) {
            val panel = orbitSidePanelMinWidth(width, 310)
            assertTrue(panel in 146..162)
            val gridWidth = width - panel - 10
            val gridHeight = 310 - 2 * (48 + 5)
            val plan = orbitGridPlan(24, gridWidth, gridHeight, 1.18f, expanded = false, bonus = false)
            assertTrue(gridWidth >= 144)
            assertTrue(plan.heightDp >= 48)
            assertTrue(3 * plan.heightDp + 2 * plan.gapDp <= gridHeight)
        }
        assertEquals(0, orbitSidePanelMinWidth(375, 640))
        assertEquals(0, orbitSidePanelMinWidth(280, 310))
    }

    @Test fun gridUsesLargeScreensAndPreservesPhoneTargets() {
        for (count in listOf(16, 18, 20, 24)) {
            val grid = orbitGridPlan(count, 808, 644, 1f, expanded = true, bonus = false)
            val rows = (count + grid.columns - 1) / grid.columns
            val height = rows * grid.heightDp + (rows - 1) * grid.gapDp
            assertTrue(height in 630..644)
            assertTrue(grid.showRegion)
        }
        assertFalse(orbitRoomy(940, 320))
        assertTrue(orbitRoomy(1024, 700))
        for (width in listOf(185, 312, 397, 480, 600, 810, 1120)) {
            for (scale in listOf(1f, 1.25f, 1.5f, 2f)) {
                val short = orbitGridPlan(18, width, 195, scale, expanded = false, bonus = false)
                assertTrue(short.heightDp >= 48)
                assertTrue((width - (short.columns - 1) * short.gapDp) / short.columns >= 120)
                assertFalse(short.showRegion)
            }
        }
        val single = orbitGridPlan(1, 808, 644, 1f, expanded = true, bonus = true)
        assertEquals(1, single.columns)
        assertTrue(single.heightDp in 180..340)
    }
}
