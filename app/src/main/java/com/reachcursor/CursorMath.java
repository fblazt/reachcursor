package com.reachcursor;

/**
 * Pure Java geometry & clamping helpers for ReachCursor.
 * Intentionally has zero android.* imports so host JVM unit tests run without android.jar stubs.
 */
public final class CursorMath {

    public static final int TOP_EDGE_NOTIFICATIONS = 0;
    public static final int TOP_EDGE_QUICK_SETTINGS = 1;

    private CursorMath() {}

    public static float clamp(float value, float min, float max) {
        if (max < min) {
            return min;
        }
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }

    public static int clampInt(int value, int min, int max) {
        if (max < min) {
            return min;
        }
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }

    public static float distance(float x1, float y1, float x2, float y2) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        return (float) Math.hypot(dx, dy);
    }

    /**
     * Scales thumb deltas by speedMultiplier and clamps cursor coordinates to
     * [0, screenW - 1] x [0, screenH - 1].
     */
    public static float[] computeScaledCursor(
            float curX,
            float curY,
            float dx,
            float dy,
            float speedMultiplier,
            int screenW,
            int screenH) {
        float maxX = Math.max(0, screenW - 1);
        float maxY = Math.max(0, screenH - 1);
        float nextX = clamp(curX + dx * speedMultiplier, 0f, maxX);
        float nextY = clamp(curY + dy * speedMultiplier, 0f, maxY);
        return new float[] {nextX, nextY};
    }

    /**
     * Initial cursor placement when summoned from an edge:
     * aligns horizontally near the triggering edge (at thumbX, capped within 8% of screenW)
     * and offsets upward by 36% of screen height from thumbY so both the near top corner
     * and the far side are directly reachable in one motion without backtracking.
     */
    public static float[] computeInitialCursor(
            boolean fromLeftEdge, float thumbX, float thumbY, int screenW, int screenH) {
        float maxX = Math.max(0, screenW - 1);
        float maxY = Math.max(0, screenH - 1);
        float edgeCap = 0.08f * screenW;
        float x = fromLeftEdge
                ? clamp(Math.min(thumbX, edgeCap), 0f, maxX)
                : clamp(Math.max(thumbX, maxX - edgeCap), 0f, maxX);
        float y = clamp(thumbY - 0.36f * screenH, 0f, maxY);
        return new float[] {x, y};
    }

    /**
     * Clamps tracker center so the circular tracker stays completely within display bounds.
     */
    public static float[] computeTrackerCenter(
            float rawX, float rawY, float trackerRadiusPx, int screenW, int screenH) {
        float r = Math.max(0f, trackerRadiusPx);
        float minX = Math.min(r, screenW / 2f);
        float maxX = Math.max(minX, screenW - r);
        float minY = Math.min(r, screenH / 2f);
        float maxY = Math.max(minY, screenH - r);
        return new float[] {clamp(rawX, minX, maxX), clamp(rawY, minY, maxY)};
    }

    /**
     * Computes {x, y} top-left window coordinates for a square tracker centered on (rawX, rawY),
     * clamped so the tracker remains fully within display bounds.
     */
    public static int[] computeTrackerWindowPos(
            float rawX, float rawY, int trackerSizePx, int screenW, int screenH) {
        float half = trackerSizePx / 2f;
        float[] center = computeTrackerCenter(rawX, rawY, half, screenW, screenH);
        return new int[] {
                Math.round(center[0] - half),
                Math.round(center[1] - half)
        };
    }

    /**
     * Computes {topY, height} for an edge trigger strip so it never clips off-screen
     * even in short landscape orientations.
     */
    public static int[] computeTriggerBounds(int screenH, int triggerHeightPx, int bottomOffsetPx) {
        int safeScreenH = Math.max(1, screenH);
        int height = clampInt(triggerHeightPx, 1, safeScreenH);
        int maxBottomOffset = Math.max(0, safeScreenH - height);
        int clampedBottomOffset = clampInt(bottomOffsetPx, 0, maxBottomOffset);
        int topY = safeScreenH - clampedBottomOffset - height;
        return new int[] {topY, height};
    }

    public static boolean isInsideDeadzone(
            float originX, float originY, float curX, float curY, float deadzonePx) {
        return distance(originX, originY, curX, curY) <= Math.max(0f, deadzonePx);
    }

    public static boolean isPointInRect(
            float x, float y, float left, float top, float right, float bottom) {
        return x >= left && x <= right && y >= top && y <= bottom;
    }

    /**
     * Clamps the top-edge dwell progress ring center inside the display with marginPx
     * so the circular arc never clips off the top/side screen bezels when cursorY <= 3dp.
     */
    public static float[] computeDwellRingCenter(
            float cursorX, float cursorY, float radiusPx, float marginPx, int screenW, int screenH) {
        float pad = Math.max(0f, radiusPx) + Math.max(0f, marginPx);
        float minX = Math.min(pad, screenW / 2f);
        float maxX = Math.max(minX, screenW - pad);
        float minY = Math.min(pad, screenH / 2f);
        float maxY = Math.max(minY, screenH - pad);
        return new float[] {clamp(cursorX, minX, maxX), clamp(cursorY, minY, maxY)};
    }

    public static int resolveTopEdgeZone(float cursorX, int screenW) {
        return cursorX < (screenW / 2f) ? TOP_EDGE_NOTIFICATIONS : TOP_EDGE_QUICK_SETTINGS;
    }
}
