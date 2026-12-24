package app.aaps.ui.widget.glance

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import app.aaps.core.interfaces.overview.graph.BgDataPoint
import app.aaps.core.interfaces.overview.graph.BgRange
import app.aaps.core.interfaces.overview.graph.BgType
import app.aaps.ui.compose.overview.graphs.IN_RANGE_AREA_ALPHA
import app.aaps.ui.compose.overview.graphs.IN_RANGE_EDGE_ALPHA
import app.aaps.ui.compose.overview.graphs.IN_RANGE_EDGE_SHARE

/**
 * Inputs for [BgGraphBitmapRenderer]. All BG values are in user units
 * (mg/dL or mmol/L), matching [BgDataPoint.value]. The low and the high mark are the limits of the
 * green in-range area, the same as in the overview graph.
 */
data class BgGraphInput(
    val bucketed: List<BgDataPoint>,
    val fromTimeMs: Long,
    val toTimeMs: Long,
    val yMinUserUnits: Double,
    val yMaxUserUnits: Double,
    val lowMarkUserUnits: Double,
    val highMarkUserUnits: Double
)

data class BgGraphColors(
    val low: Int,
    val inRange: Int,
    val high: Int
) {

    companion object {

        /**
         * The colors a widget draws BG in. They are the same values as the `widget_low`,
         * `widget_inrange` and `widget_high` resources, which have no `values-night` variant, so
         * reading them through resources could only ever return these constants.
         *
         * They are deliberately not the [app.aaps.core.ui.compose.AapsTheme] BG colors: a widget sits
         * on the launcher over unknown wallpaper, not inside the app, so it keeps one high-contrast
         * set instead of following the app's light and dark themes.
         */
        val WIDGET = BgGraphColors(
            low = 0xFFFF0000.toInt(),
            inRange = 0xFF00FF00.toInt(),
            high = 0xFFFFFF00.toInt()
        )
    }
}

/**
 * Minimal Canvas BG-graph renderer producing a transparent bitmap.
 * Draws the green in-range area and the bucketed BG dots colored by [BgRange]. A value that fills
 * a gap between readings ([BgDataPoint.filledGap]) is a ring of the same size and color, as in the
 * overview graph.
 *
 * A dot has the same size as in the overview graph, but it is made smaller when the widget is
 * too narrow for it, so that two dots next to each other do not overlap.
 */
class BgGraphBitmapRenderer {

    /** [density] is the screen density (pixels for each dp), used to give the dots a size in dp. */
    fun render(widthPx: Int, heightPx: Int, density: Float, input: BgGraphInput, colors: BgGraphColors): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx.coerceAtLeast(1), heightPx.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val left = PADDING_PX
        val right = widthPx - PADDING_PX
        val top = PADDING_PX
        val bottom = heightPx - PADDING_PX
        if (right <= left || bottom <= top) return bitmap
        if (input.bucketed.isEmpty()) return bitmap

        val xSpan = (input.toTimeMs - input.fromTimeMs).coerceAtLeast(1L).toFloat()
        val ySpan = (input.yMaxUserUnits - input.yMinUserUnits).coerceAtLeast(0.001).toFloat()
        fun canvasY(value: Double): Float = bottom - ((value - input.yMinUserUnits).toFloat() / ySpan) * (bottom - top)

        drawInRangeArea(
            canvas = canvas,
            left = left.toFloat(),
            right = right.toFloat(),
            areaTop = canvasY(input.highMarkUserUnits),
            areaBottom = canvasY(input.lowMarkUserUnits),
            graphTop = top.toFloat(),
            graphBottom = bottom.toFloat(),
            color = colors.inRange
        )

        // The x distance between two 5-minute points. The dot must be smaller than that, or the dots overlap.
        val pointSpacingPx = BUCKET_MS / xSpan * (right - left)
        val radiusPx = minOf(BG_RADIUS_DP * density, pointSpacingPx * MAX_RADIUS_TO_SPACING)
            .coerceAtLeast(MIN_RADIUS_DP * density)
        // Not wider than the radius, or a small ring would become a filled dot
        val ringWidthPx = minOf(RING_WIDTH_DP * density, radiusPx)

        val dot = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.FILL
        }
        val ring = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeWidth = ringWidthPx
        }

        for (p in input.bucketed) {
            if (p.type != BgType.BUCKETED) continue
            if (p.timestamp !in input.fromTimeMs..input.toTimeMs) continue
            val x = left + (p.timestamp - input.fromTimeMs).toFloat() / xSpan * (right - left)
            val y = canvasY(p.value)
            val color = colorForRange(p.range, colors)
            // The stroke is centred on the radius: draw it half its width inside, so the ring is as big as a dot
            if (p.filledGap) canvas.drawCircle(x, y, radiusPx - ringWidthPx / 2, ring.apply { this.color = color })
            else canvas.drawCircle(x, y, radiusPx, dot.apply { this.color = color })
        }

        return bitmap
    }

    /**
     * The green area between the low and the high mark, under the dots. Its gradient is the same as
     * `InRangeArea` in the overview graph: stronger in the middle, a little weaker at the two edges.
     * The gradient goes over the full area, and only the part inside the graph is drawn.
     */
    private fun drawInRangeArea(
        canvas: Canvas,
        left: Float,
        right: Float,
        areaTop: Float,
        areaBottom: Float,
        graphTop: Float,
        graphBottom: Float,
        color: Int
    ) {
        if (areaBottom <= areaTop) return
        val visibleTop = areaTop.coerceIn(graphTop, graphBottom)
        val visibleBottom = areaBottom.coerceIn(graphTop, graphBottom)
        if (visibleBottom <= visibleTop) return
        val edgeColor = withAlpha(color, IN_RANGE_EDGE_ALPHA)
        val areaColor = withAlpha(color, IN_RANGE_AREA_ALPHA)
        val paint = Paint().apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f, areaTop, 0f, areaBottom,
                intArrayOf(edgeColor, areaColor, areaColor, edgeColor),
                floatArrayOf(0f, IN_RANGE_EDGE_SHARE, 1f - IN_RANGE_EDGE_SHARE, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(left, visibleTop, right, visibleBottom, paint)
    }

    private fun withAlpha(color: Int, alpha: Float): Int =
        Color.argb((alpha * 255).toInt(), Color.red(color), Color.green(color), Color.blue(color))

    private fun colorForRange(range: BgRange, colors: BgGraphColors): Int = when (range) {
        BgRange.LOW      -> colors.low
        BgRange.IN_RANGE -> colors.inRange
        BgRange.HIGH     -> colors.high
    }

    companion object {

        private const val PADDING_PX = 4

        /** Radius of a dot, 5 dp across, the same as the dots in the overview graph. */
        private const val BG_RADIUS_DP = 2.5f

        /** Smallest radius, so that a very narrow widget still shows the dots. */
        private const val MIN_RADIUS_DP = 1.0f

        /** Largest radius as a part of the distance between two points; below 0.5 the dots do not touch. */
        private const val MAX_RADIUS_TO_SPACING = 0.45f

        /** Line width of the ring for a value that fills a gap, the same as in the overview graph. */
        private const val RING_WIDTH_DP = 1.5f

        /** Distance in time between two bucketed points. */
        private const val BUCKET_MS = 5 * 60 * 1000f
    }
}
