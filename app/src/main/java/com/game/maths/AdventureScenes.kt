package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp

/** Static vignettes. The scenery bleeds to the edges, while the action always
 * fits inside a centred 150 × 100 frame with the original sprite proportions. */
@Composable
internal fun AdventureScene(kind: OrbitKind?, modifier: Modifier = Modifier) {
    Canvas(modifier.defaultMinSize(106.dp, 74.dp)) {
        val k = minOf(size.width / 150f, size.height / 100f)
        if (k <= 0f) return@Canvas
        clipRect {
            when (kind) {
                null -> drawRect(Brush.verticalGradient(listOf(Color(0xFF79D9FA), Color(0xFFFFF5C4)),
                    endY = size.height * .4f))
                OrbitKind.CHESS -> drawRect(Color(0xFF70432C))
                OrbitKind.PET -> petLandscape(3)
                OrbitKind.TRIBE -> tribeWater(0, home = false)
                OrbitKind.SIEGE -> drawRect(Brush.horizontalGradient(listOf(Color(0xFF397BC1), Color(0xFF703F70), Color(0xFFD4545E))))
                OrbitKind.ESTATE -> drawRect(Color(0xFF832F40))
                OrbitKind.BEACON -> drawRect(Brush.verticalGradient(listOf(Color(0xFF3F396B), Color(0xFF217473))))
            }
            val x = center.x - 75f * k
            val y = center.y - 50f * k
            withTransform({
                translate(x, y)
                scale(k, k, Offset.Zero)
            }) {
                val scene = AdventurePainter(this)
                when (kind) {
                    null -> scene.garden()
                    OrbitKind.CHESS -> scene.chess()
                    OrbitKind.PET -> scene.pets()
                    OrbitKind.TRIBE -> scene.island()
                    OrbitKind.SIEGE -> scene.siege()
                    OrbitKind.ESTATE -> scene.estate()
                    OrbitKind.BEACON -> scene.beacon()
                }
            }
        }
    }
}

private class AdventurePainter(scope: DrawScope) : GardenArt(scope) {
    private val shadow = ink.copy(alpha = .23f)
    private val foam = Color(0xFFB8FFFF)
    private val river = Color(0xFF4BB9CF)
    private val plank = Color(0xFFE6AA68)
    private val bark = Color(0xFF99613D)

    private fun impact(x: Float, y: Float, r: Float) {
        scope.beaconSprite(Offset(x, y), r) {
            star(0f, 0f, 1f)
            dot(cream, 0f, 0f, .38f)
        }
    }

    fun garden() {
        dot(Color(0xFFFFF69A), 76f, 16f, 11f)
        for (x in listOf(34f, 109f)) {
            oval(Color.White, x, 15f, 16f, 4f)
            dot(Color.White, x - 2f, 12f, 7f)
        }
        for (i in -2..12) {
            val x = i * 15f
            dot(Color(0xFF5FB88B), x, 33f, if (i % 2 == 0) 11f else 14f)
            dot(Color(0xFF90D967), x + 5f, 35f, 10f)
        }
        box(Color(0xFF84C553), -40f, 32f, 230f, 110f)
        for (i in -1..5) for (j in 0..2) {
            if ((i + j) % 2 == 0) box(Color(0xFFABDF68), i * 30f, 32f + j * 34f, 30f, 34f)
        }
        line(Color(0xFF54994C), -30f, 32f, 180f, 32f, 2f)
        oval(shadow, 21f, 52f, 14f, 4f)
        oval(shadow, 48f, 87f, 21f, 5f)
        oval(shadow, 122f, 89f, 18f, 5f)
        scope.drawPlantGlyph(DefensePlant.SUN, Offset(21f, 36f), 18f)
        scope.drawPlantGlyph(DefensePlant.PEA, Offset(48f, 66f), 26f, actionProgress = .6f)
        scope.drawZombieArt(ZombieKind.SHELL, Offset(122f, 59f), 26f, time = 150L)
        for (x in listOf(83f, 98f)) {
            line(cream, x - 8f, 61f, x, 61f, 2.6f)
            dot(Color(0xFF71E23D), x, 61f, 5f, 1.7f)
            dot(Color.White, x - 1.6f, 59.5f, 1.4f)
        }
    }

    fun chess() {
        box(Color(0xFF452A24), 70f, -20f, 10f, 140f)
        line(plank, 75f, -3f, 75f, 103f, 1.3f)
        for (row in 0..2) {
            val y = 3f + row * 32f
            for (col in 0..3) {
                val x = 3f + col * 32f + if (col >= 2) 18f else 0f
                val tile = if ((row + col) % 2 == 0) Color(0xFFCA8041) else Color(0xFFFFD68D)
                box(tile, x, y, 30f, 30f, 3f)
                for (i in 0..2) line(bark.copy(.17f), x + 3f, y + 6f + 8f * i, x + 27f, y + 8f + 8f * i, 1f)
                line(cream.copy(.63f), x + 5f, y + 2f, x + 25f, y + 2f, 1.4f)
                val edge = if (col < 2) x + 1f else x + 29f
                line(if (col < 2) Color(0xFF2974AC) else Color(0xFFD85550),
                    edge, y + 8f, edge, y + 22f, 2.3f)
            }
            box(gold, 68f, y + 10f, 14f, 10f, 1f, 1f)
            for (x in listOf(71f, 79f)) dot(bark, x, y + 15f, 1.5f)
        }
        fun piece(beast: ChessBeast, x: Float, y: Float, d: Float, action: Float = 0f) {
            oval(shadow, x, y + d * .36f, d * .37f, d * .1f)
            oval(if (x < 75f) Color(0xFF488DB9) else Color(0xFFD45B51), x, y + d * .34f, d * .41f, d * .09f)
            scope.drawChessBeast(beast, Offset(x, y), d, foe = x > 75f, action = action)
        }
        piece(ChessBeast.DEER, 18f, 18f, 32f)
        piece(ChessBeast.FOX, 18f, 81f, 33f)
        piece(ChessBeast.BAT, 132f, 18f, 32f)
        piece(ChessBeast.SEAL, 132f, 81f, 33f)
        piece(ChessBeast.BEAR, 53f, 49f, 39f, 1f)
        piece(ChessBeast.CRAB, 97f, 49f, 39f, .8f)
        line(cream, 68f, 34f, 71f, 39f, 2.5f)
        line(cream, 82f, 34f, 79f, 39f, 2.5f)
        impact(75f, 48f, 11f)
    }

    fun pets() {
        fun health(x: Float, remaining: Float, color: Color) {
            box(ink, x, 9f, 54f, 9f, 4.5f)
            box(color, x + 2f, 11f, 50f * remaining, 5f, 2.5f)
            line(Color.White.copy(.65f), x + 5f, 12.5f, x + 50f * remaining - 1f, 12.5f, 1f)
        }
        health(11f, .88f, Color(0xFF74F4CA))
        health(85f, .43f, Color(0xFFFF8D76))
        for (x in listOf(36f, 112f)) {
            oval(Color(0xFF225959), x, 85f, 33f, 10f)
            oval(Color(0xFFAAE88D), x, 82f, 33f, 9f)
        }
        // A water dragon faces the flame pup. Their elements and forms match the field guide.
        scope.drawPet(PetRoster.all[11], 2, Offset(36f, 57f), 68f, swing = .48f)
        scope.drawPet(PetRoster.all[1], 1, Offset(112f, 58f), 68f, facingLeft = true)
        line(foam, 58f, 53f, 78f, 53f, 5f)
        line(Color.White, 63f, 59f, 75f, 59f, 2f)
        dot(Color(0xFF49C7FF), 80f, 53f, 9f, 1.7f)
        dot(Color.White, 77f, 50f, 3f)
        scope.petSpark(Offset(88f, 43f), 5.5f, cream)
        scope.petSpark(Offset(69f, 66f), 4f, Color.White)
    }

    fun island() {
        oval(foam, 51f, 59f, 51f, 36f)
        oval(Color(0xFFEEAE63), 51f, 59f, 48f, 33f)
        oval(Color(0xFFFFE298), 51f, 56f, 48f, 32f)
        oval(Color(0xFF70BD60), 50f, 54f, 44f, 29f)
        oval(Color(0xFFB3E77D), 50f, 51f, 43f, 27f)
        line(Color(0xFFFFE298), 34f, 53f, 95f, 65f, 7f)
        for (i in 0..3) box(plank, 86f + i * 5f, 59f, 5f, 12f, 1f, 1f)
        scope.tribeBuilding(TribeSite(TribeBuilding.HALL, 3), Offset(34f, 33f), 56f)
        scope.tribeBuilding(TribeSite(TribeBuilding.TOWER, 2), Offset(75f, 36f), 47f)
        scope.tribeBuilding(TribeSite(TribeBuilding.PORT, 1), Offset(26f, 74f), 39f)
        scope.tribeWarrior(TribeUnit.SHIELD, Offset(66f, 67f), 37f, swing = .4f)
        oval(foam, 125f, 75f, 19f, 5f)
        scope.tribeMonster(TribeFoe.CLAW, Offset(124f, 59f), 43f, chief = false, swing = .5f)
        line(ink, 95f, 32f, 110f, 41f, 4f)
        line(gold, 95f, 32f, 110f, 41f, 2f)
        poly(cream, 108f, 35f, 116f, 44f, 104f, 43f, edge = 1.6f)
    }

    fun siege() {
        box(river, 59f, -20f, 32f, 140f)
        for (y in listOf(22f, 57f)) {
            box(Color(0xFFDAD2BD), 15f, y - 13f, 120f, 26f, 6f, 1.4f)
            box(Color(0xFF9DA9C1), 57f, y - 13f, 36f, 26f, 1f, 1.4f)
            for (i in 1..3) line(ink.copy(.42f), 57f + i * 9f, y - 12f, 57f + i * 9f, y + 12f, 1f)
            for (j in listOf(-12f, 10f)) box(cream, 56f, y + j, 38f, 3f, 1f, .9f)
        }
        oval(shadow, 20f, 59f, 17f, 5f)
        oval(shadow, 130f, 59f, 17f, 5f)
        scope.drawSiegeTower(Offset(20f, 39f), 45f, false, 0, 0f)
        scope.drawSiegeTower(Offset(130f, 39f), 45f, true, 1, .6f)
        line(cream, 55f, 23f, 70f, 23f, 3f)
        line(cream, 61f, 17f, 74f, 17f, 2f)
        scope.drawSiegeCard(SiegeCard.HOUND, Offset(88f, 20f), 33f, stride = 1f, action = .7f)
        impact(107f, 28f, 8f)
        scope.drawSiegeCard(SiegeCard.GUARD, Offset(58f, 56f), 31f, action = .5f)
        scope.drawSiegeCard(SiegeCard.BOW, Offset(92f, 55f), 31f, foe = true, action = .8f)
        // The raised card repeats the unit already charging along the upper bridge.
        fun card(type: SiegeCard, x: Float, y: Float, angle: Float) {
            val at = Offset(x, y)
            scope.rotate(angle, at) {
                box(if (angle == 0f) gold else cream, x - 13f, y - 12f, 26f, 24f, 4f, 2f)
                drawSiegeCard(type, at, 23f)
                dot(Color(0xFFB84FE0), x - 10f, y - 9f, 4f, 1.3f)
            }
        }
        card(SiegeCard.BOW, 49f, 84f, -9f)
        card(SiegeCard.METEOR, 101f, 84f, 9f)
        card(SiegeCard.HOUND, 75f, 82f, 0f)
    }

    fun estate() {
        box(Color(0xFF92DBBE), 26f, 29f, 98f, 42f, 7f)
        for ((i, cell) in estateRing.withIndex()) {
            val x = 15f + cell.x * 20f
            val y = 17f + cell.y * 22f
            val tint = when (i) {
                1, 2 -> gold
                0, 3, 7, 9, 12, 15 -> Color(0xFFFCEFD3)
                else -> Color(0xFFFFF1D7)
            }
            box(tint, x - 9f, y - 10f, 18f, 20f, 3.5f)
            if (i > 3) box(if (i % 2 == 0) Color(0xFFF47E68) else Color(0xFF389F97), x - 9f, y - 10f, 18f, 4f, 1.5f)
            when (i) {
                1, 2 -> {
                    line(bark, x - 2f, y - 5f, x + 3f, y, 3f)
                    line(bark, x - 2f, y + 5f, x + 3f, y, 3f)
                }
                3 -> scope.estateSprite(Offset(x, y), 10f) { icon(EstateTile.BAKERY) }
                7 -> scope.estateSprite(Offset(x, y), 10f) { icon(EstateTile.TOYS) }
                12 -> scope.estateSprite(Offset(x, y), 10f) { icon(EstateTile.BOOKS) }
                15 -> scope.estateSprite(Offset(x, y), 10f) { icon(EstateTile.FLORIST) }
            }
        }
        scope.estateSprite(Offset(16f, 18f), 15f) { pawn(0, true) }
        scope.estateSprite(Offset(134f, 82f), 15f) { pawn(1, false) }
        scope.estateSprite(Offset(55f, 51f), 22f) { icon(EstateTile.FLORIST) }
        scope.estateSprite(Offset(95f, 49f), 1f) {
            coin(7f, 7f, 9f)
            coin(-7f, 2f, 12f)
        }
        scope.petSpark(Offset(105f, 38f), 6f, cream)
    }

    fun beacon() {
        for ((x, y) in listOf(12f to 49f, 41f to 83f, 65f to 14f, 101f to 89f, 114f to 48f, 139f to 60f)) {
            dot(gold.copy(.17f), x, y, 5f)
            dot(cream, x, y, 1.5f)
        }
        for (i in 0..3) dot(gold.copy(.11f), 131f, 26f, 34f - i * 6f)
        val path = Path().apply {
            moveTo(14f, 28f)
            lineTo(51f, 28f)
            quadraticTo(54f, 28f, 54f, 32f)
            lineTo(54f, 66f)
            quadraticTo(54f, 73f, 61f, 73f)
            lineTo(94f, 73f)
            quadraticTo(101f, 73f, 101f, 66f)
            lineTo(101f, 35f)
            quadraticTo(101f, 28f, 108f, 28f)
            lineTo(132f, 28f)
        }
        fun road(color: Color, width: Float) {
            scope.drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        road(Color(0xFFB77F4E), 20f)
        road(Color(0xFFFFDB94), 16f)
        for (x in listOf(71f, 83f)) {
            line(plank, x, 69f, x + 4f, 73f, 2.6f)
            line(plank, x, 77f, x + 4f, 73f, 2.6f)
        }
        scope.beaconSprite(Offset(15f, 26f), 15f) { gate(Offset(1f, 0f)) }
        scope.beaconSprite(Offset(131f, 26f), 17f) { lamp() }
        scope.beaconSprite(Offset(128f, 71f), 14f) { obstacle(BeaconBlock.CHEST) }
        scope.beaconSprite(Offset(45f, 26f), 14f) {
            monster(BeaconFoe.PUFF, BeaconStride(BeaconFoe.PUFF, .157f, 0), Offset(1f, 0f))
        }
        scope.beaconSprite(Offset(55f, 68f), 15f) {
            monster(BeaconFoe.RUNNER, BeaconStride(BeaconFoe.RUNNER, .031f, 0), Offset(.82f, .18f))
        }
        scope.beaconSprite(Offset(76f, 33f), 19f) { tower(BeaconKind.ICE, 1) }
        scope.beaconSprite(Offset(22f, 68f), 19f) { tower(BeaconKind.ARROW, 2, angle = -.04f) }
        line(foam, 64f, 43f, 60f, 50f, 3.5f)
        dot(Color(0xFF79E3FF), 60f, 50f, 4f, 1.3f)
        impact(42f, 66f, 6f)
    }
}
