package com.reachcursor

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure Kotlin geometry & clamping helpers for ReachCursor.
 * Intentionally has zero android.* imports so host JVM unit tests run without android.jar stubs.
 */
object CursorMath {

    const val TOP_EDGE_NOTIFICATIONS = 0
    const val TOP_EDGE_QUICK_SETTINGS = 1

    fun clamp(value: Float, minVal: Float, maxVal: Float): Float {
        if (maxVal < minVal) return minVal
        return when {
            value < minVal -> minVal
            value > maxVal -> maxVal
            else -> value
        }
    }

    fun clampInt(value: Int, minVal: Int, maxVal: Int): Int {
        if (maxVal < minVal) return minVal
        return when {
            value < minVal -> minVal
            value > maxVal -> maxVal
            else -> value
        }
    }

    fun distance(x1: Float, y1: Float, x2: Float, y2: Float): Float =
        hypot((x2 - x1).toDouble(), (y2 - y1).toDouble()).toFloat()

    /**
     * Scales thumb deltas by speedMultiplier and clamps cursor coordinates to
     * [0, screenW - 1] x [0, screenH - 1].
     */
    fun computeScaledCursor(
        curX: Float,
        curY: Float,
        dx: Float,
        dy: Float,
        speedMultiplier: Float,
        screenW: Int,
        screenH: Int,
    ): FloatArray {
        val maxX = max(0, screenW - 1).toFloat()
        val maxY = max(0, screenH - 1).toFloat()
        val nextX = clamp(curX + dx * speedMultiplier, 0f, maxX)
        val nextY = clamp(curY + dy * speedMultiplier, 0f, maxY)
        return floatArrayOf(nextX, nextY)
    }

    /**
     * Initial cursor placement when summoned from an edge:
     * aligns horizontally near the triggering edge (at thumbX, capped within 8% of screenW)
     * and offsets upward by 36% of screen height from thumbY so both the near top corner
     * and the far side are directly reachable in one motion without backtracking.
     */
    fun computeInitialCursor(
        fromLeftEdge: Boolean,
        thumbX: Float,
        thumbY: Float,
        screenW: Int,
        screenH: Int,
    ): FloatArray {
        val maxX = max(0, screenW - 1).toFloat()
        val maxY = max(0, screenH - 1).toFloat()
        val edgeCap = 0.08f * screenW
        val x = if (fromLeftEdge) {
            clamp(min(thumbX, edgeCap), 0f, maxX)
        } else {
            clamp(max(thumbX, maxX - edgeCap), 0f, maxX)
        }
        val y = clamp(thumbY - 0.36f * screenH, 0f, maxY)
        return floatArrayOf(x, y)
    }

    /**
     * Clamps tracker center so the circular tracker stays completely within display bounds.
     */
    fun computeTrackerCenter(
        rawX: Float,
        rawY: Float,
        trackerRadiusPx: Float,
        screenW: Int,
        screenH: Int,
    ): FloatArray {
        val r = max(0f, trackerRadiusPx)
        val minX = min(r, screenW / 2f)
        val maxX = max(minX, screenW - r)
        val minY = min(r, screenH / 2f)
        val maxY = max(minY, screenH - r)
        return floatArrayOf(clamp(rawX, minX, maxX), clamp(rawY, minY, maxY))
    }

    /**
     * Computes {x, y} top-left window coordinates for a square tracker centered on (rawX, rawY),
     * clamped so the tracker remains fully within display bounds.
     */
    fun computeTrackerWindowPos(
        rawX: Float,
        rawY: Float,
        trackerSizePx: Int,
        screenW: Int,
        screenH: Int,
    ): IntArray {
        val half = trackerSizePx / 2f
        val center = computeTrackerCenter(rawX, rawY, half, screenW, screenH)
        return intArrayOf((center[0] - half).roundToInt(), (center[1] - half).roundToInt())
    }

    /**
     * Computes {topY, height} for an edge trigger strip so it never clips off-screen
     * even in short landscape orientations.
     */
    fun computeTriggerBounds(
        screenH: Int,
        triggerHeightPx: Int,
        bottomOffsetPx: Int,
    ): IntArray {
        val safeScreenH = max(1, screenH)
        val height = clampInt(triggerHeightPx, 1, safeScreenH)
        val maxBottomOffset = max(0, safeScreenH - height)
        val clampedBottomOffset = clampInt(bottomOffsetPx, 0, maxBottomOffset)
        val topY = safeScreenH - clampedBottomOffset - height
        return intArrayOf(topY, height)
    }

    fun isInsideDeadzone(
        originX: Float,
        originY: Float,
        curX: Float,
        curY: Float,
        deadzonePx: Float,
    ): Boolean = distance(originX, originY, curX, curY) <= max(0f, deadzonePx)

    fun isPointInRect(
        x: Float,
        y: Float,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ): Boolean = x in left..right && y in top..bottom

    /**
     * Clamps the top-edge dwell progress ring center inside the display with marginPx
     * so the circular arc never clips off the top/side screen bezels when cursorY <= 3dp.
     */
    fun computeDwellRingCenter(
        cursorX: Float,
        cursorY: Float,
        radiusPx: Float,
        marginPx: Float,
        screenW: Int,
        screenH: Int,
    ): FloatArray {
        val pad = max(0f, radiusPx) + max(0f, marginPx)
        val minX = min(pad, screenW / 2f)
        val maxX = max(minX, screenW - pad)
        val minY = min(pad, screenH / 2f)
        val maxY = max(minY, screenH - pad)
        return floatArrayOf(clamp(cursorX, minX, maxX), clamp(cursorY, minY, maxY))
    }

    fun resolveTopEdgeZone(cursorX: Float, screenW: Int): Int =
        if (cursorX < screenW / 2f) TOP_EDGE_NOTIFICATIONS else TOP_EDGE_QUICK_SETTINGS
}
