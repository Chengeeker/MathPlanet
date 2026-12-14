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

/** Shared ink, fills and line caps in the local coordinate space of each sprite. */
internal abstract class GardenArt(val scope: DrawScope) {
    val ink = Color(0xFF20304A)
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
}
