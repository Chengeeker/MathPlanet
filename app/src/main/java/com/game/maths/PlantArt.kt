package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.game.maths.DefensePlant.*

internal fun DrawScope.drawPlantGlyph(
    type: DefensePlant, center: Offset, r: Float, biteProgress: Float = 0f,
    actionProgress: Float = 0f, phase: Int = 0, ready: Boolean = true,
    mature: Boolean = true, scared: Boolean = false, covered: Boolean = false, stretch: Float = 0f
) {
    if (r <= 0f) return
    withTransform({
        translate(center.x, center.y)
        scale(r, r, Offset.Zero)
    }) {
        PlantArt(this, type, (phase % 75) * .0837758f, actionProgress.coerceIn(0f, 1f),
            biteProgress, ready, mature, scared, covered, stretch).draw()
    }
}

internal class PlantArt(
    scope: DrawScope, val type: DefensePlant, val phase: Float, val action: Float,
    val bite: Float, val ready: Boolean, val mature: Boolean,
    val scared: Boolean, val covered: Boolean, val stretch: Float
) : GardenArt(scope) {
    val leaf = Color(0xFF4DC475)
    val deep = Color(0xFF237359)
    val lime = Color(0xFFABE75F)

    fun eyes(x: Float, y: Float, scale: Float = 1f, look: Float = 1f) {
        for (side in -1..1 step 2) {
            val cx = x + side*.13f*scale
            oval(cream, cx, y, .102f*scale, .144f*scale, .034f*scale)
            val pupil = cx + look * .034f * scale
            oval(ink, pupil, y+.009f*scale, .058f*scale, .092f*scale)
            dot(Color.White, pupil-.012f*scale, y-.036f*scale, .021f*scale)
        }
    }

    fun smile(x: Float, y: Float, w: Float = .15f) {
        arc(ink, x, y, w, w * .67f, 12f, 156f, w*.32f)
    }

    fun sprout(x: Float = 0f, y: Float = .78f, scale: Float = 1f) {
        for (side in -1..1 step 2) {
            scope.rotate(-side*18f, Offset(x,y)) {
                val cx = x + side * .36f * scale
                oval(leaf, cx, y, .38f*scale, .18f*scale, .057f*scale)
                line(deep, x, y+.036f*scale, cx + side*.15f*scale, y, .044f*scale)
            }
        }
    }

    fun draw() = when (type) {
        PUFF, SUNSHROOM, FUME, GRAVE, HYPNO, SCAREDY, ICE, DOOM, SEASHROOM,
        GLOOM, MAGNET, GOLDMAGNET, COFFEE, IMITATER, CATTAIL -> capPlant()
        SUN, TWINSUN, MARIGOLD, WALL, TALLNUT, MINE, LILYPAD, TANGLE, JALAPENO,
        SPIKEWEED, SPIKEROCK, TORCHWOOD, PLANTERN, BLOVER, GARLIC, UMBRELLA,
        FLOWERPOT -> gardenPlant()
        PEA, SNOW, DOUBLE, GATLING, SPLITPEA, THREEPEATER -> peaPlant()
        CABBAGE, KERNEL, MELON, WINTERMELON, COB -> lobPlant()
        CHERRY, SQUASH, CHOMPER, CACTUS, STARFRUIT, PUMPKIN -> fruitPlant()
    }
}
