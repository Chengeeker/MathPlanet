package com.game.maths

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** All arguments describe the available grid after the header, tabs and detail pane. */
internal data class OrbitGridPlan(
    val columns: Int, val heightDp: Int, val gapDp: Int, val showRegion: Boolean
)

internal fun orbitGridPlan(
    count: Int, width: Int, height: Int, scale: Float, expanded: Boolean, bonus: Boolean
): OrbitGridPlan {
    require(count > 0)
    val gap = if (expanded) 12 else if (height < 290) 5 else 8
    val minWidth = if (expanded) 166 else 122
    val preferredWidth = (minWidth * scale.coerceIn(1f, 1.7f)).toInt()
    val fit = ((width + gap) / (preferredWidth + gap)).coerceIn(1, count)
    // A wider tablet can otherwise put all 18 levels into three tiny rows.
    // Give the roster and its supporting pane similar visual weight.
    val columns = when {
        bonus && expanded && height >= 330 -> 1
        expanded -> fit.coerceAtMost(if (count <= 20) 4 else 5)
        else -> fit
    }
    val rows = (count + columns - 1) / columns
    val minHeight = when {
        expanded && bonus -> 132
        expanded -> 94
        height < 290 -> 54
        else -> 66
    }
    val maxHeight = when {
        expanded && bonus -> if (count == 1) 306 else 248
        expanded -> 164
        bonus -> 126
        else -> 89
    }
    val natural = (height - gap * (rows - 1)) / rows
    val cell = natural.coerceIn(minHeight, maxHeight)
    return OrbitGridPlan(columns, cell, gap, expanded && cell >= 90 * scale)
}

// Dimensions exclude map padding. Stacking the detail panel in a short split
// window can leave less than one full level tile between the tabs and the goal.
// Reserve one 144 dp column plus the 10 dp gutter before sizing the side panel.
internal fun orbitSidePanelMinWidth(width: Int, height: Int): Int = when {
    width >= 490 -> 162
    height < 410 && width >= 300 -> minOf(162, width - 144 - 10)
    else -> 0
}

internal fun orbitRoomy(width: Int, height: Int) = width >= 840 && height >= 510

// Keep the physical board, its touch targets and all pixel hit tests unchanged.
// Allow extra room for text on taller windows. The reading views use the user's
// original font scale, independently of the space available for game labels.
internal fun orbitLabelScale(width: Int, height: Int, preference: Float): Float {
    val ceiling = when {
        orbitRoomy(width, height) -> return preference
        height < 320 || width < 480 -> 1.10f
        height < 390 -> 1.18f
        height < 480 -> 1.25f
        else -> 1.4f
    }
    return minOf(ceiling, preference)
}

private val LocalOrbitOriginalDensity = staticCompositionLocalOf<Density?> { null }

@Composable
internal fun OrbitBoardText(width: Int, height: Int, content: @Composable () -> Unit) {
    val original = LocalDensity.current
    val font = orbitLabelScale(width, height, original.fontScale)
    val labels = if (font == original.fontScale) original else Density(original.density, font)
    CompositionLocalProvider(LocalOrbitOriginalDensity provides original, LocalDensity provides labels,
        LocalCompactGameLabels provides !orbitRoomy(width, height),
        content = content)
}

@Composable
internal fun OrbitReadingText(content: @Composable () -> Unit) {
    val original = LocalOrbitOriginalDensity.current ?: LocalDensity.current
    CompositionLocalProvider(LocalDensity provides original, LocalCompactGameLabels provides false, content = content)
}
