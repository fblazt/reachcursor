package com.reachcursor;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class CursorMathTest {

    private static final float EPS = 0.01f;

    @Test
    public void testClamp() {
        assertEquals("clamp inside", 5f, CursorMath.clamp(5f, 0f, 10f), EPS);
        assertEquals("clamp min", 0f, CursorMath.clamp(-3f, 0f, 10f), EPS);
        assertEquals("clamp max", 10f, CursorMath.clamp(25f, 0f, 10f), EPS);
        assertEquals("clampInt min", 20, CursorMath.clampInt(10, 20, 160));
        assertEquals("clampInt max", 160, CursorMath.clampInt(200, 20, 160));
    }

    @Test
    public void testDistance() {
        assertEquals("3-4-5 triangle", 5f, CursorMath.distance(0f, 0f, 3f, 4f), EPS);
        assertEquals("zero distance", 0f, CursorMath.distance(10f, 20f, 10f, 20f), EPS);
    }

    @Test
    public void testScaledCursor() {
        float[] moved = CursorMath.computeScaledCursor(500f, 800f, 10f, -20f, 1.9f, 1080, 2400);
        assertEquals("scaled x", 519f, moved[0], EPS);
        assertEquals("scaled y", 762f, moved[1], EPS);

        float[] topLeft = CursorMath.computeScaledCursor(5f, 5f, -50f, -50f, 2.0f, 1080, 2400);
        assertEquals("clamp left", 0f, topLeft[0], EPS);
        assertEquals("clamp top", 0f, topLeft[1], EPS);

        float[] bottomRight = CursorMath.computeScaledCursor(1070f, 2390f, 50f, 50f, 2.0f, 1080, 2400);
        assertEquals("clamp right W-1", 1079f, bottomRight[0], EPS);
        assertEquals("clamp bottom H-1", 2399f, bottomRight[1], EPS);
    }

    @Test
    public void testInitialCursor() {
        float[] left = CursorMath.computeInitialCursor(true, 40f, 1800f, 1000, 2000);
        assertEquals("left edge aligned to thumbX", 40f, left[0], EPS);
        assertEquals("left edge offset -36% H", 1080f, left[1], EPS);
        float[] leftToCorner1x = CursorMath.computeScaledCursor(left[0], left[1], -40f, 0f, 1.0f, 1000, 2000);
        assertEquals("left edge reaches x=0 at 1.0x", 0f, leftToCorner1x[0], EPS);
        float[] leftToCorner19x = CursorMath.computeScaledCursor(left[0], left[1], -40f, 0f, 1.9f, 1000, 2000);
        assertEquals("left edge reaches x=0 at 1.9x", 0f, leftToCorner19x[0], EPS);

        float[] leftFastFlick = CursorMath.computeInitialCursor(true, 180f, 1800f, 1000, 2000);
        assertEquals("left fast flick capped at 8% W", 80f, leftFastFlick[0], EPS);

        float[] right = CursorMath.computeInitialCursor(false, 960f, 1800f, 1000, 2000);
        assertEquals("right edge aligned to thumbX", 960f, right[0], EPS);
        assertEquals("right edge offset -36% H", 1080f, right[1], EPS);
        float[] rightToCorner1x = CursorMath.computeScaledCursor(right[0], right[1], 39f, 0f, 1.0f, 1000, 2000);
        assertEquals("right edge reaches maxX at 1.0x", 999f, rightToCorner1x[0], EPS);

        float[] rightFastFlick = CursorMath.computeInitialCursor(false, 800f, 1800f, 1000, 2000);
        assertEquals("right fast flick capped at maxX - 8% W", 919f, rightFastFlick[0], EPS);

        float[] clampedTop = CursorMath.computeInitialCursor(true, 40f, 200f, 1000, 2000);
        assertEquals("initial cursor top clamp", 0f, clampedTop[1], EPS);
    }

    @Test
    public void testTrackerCenter() {
        float[] edge = CursorMath.computeTrackerCenter(10f, 2395f, 114f, 1080, 2400);
        assertEquals("tracker clamp left", 114f, edge[0], EPS);
        assertEquals("tracker clamp bottom", 2286f, edge[1], EPS);

        float[] center = CursorMath.computeTrackerCenter(500f, 1200f, 114f, 1080, 2400);
        assertEquals("tracker center x", 500f, center[0], EPS);
        assertEquals("tracker center y", 1200f, center[1], EPS);
    }

    @Test
    public void testTrackerWindowPos() {
        int[] leftBottom = CursorMath.computeTrackerWindowPos(10f, 2395f, 228, 1080, 2400);
        assertEquals("window pos clamp left", 0, leftBottom[0]);
        assertEquals("window pos clamp bottom", 2172, leftBottom[1]);

        int[] rightTop = CursorMath.computeTrackerWindowPos(1070f, 10f, 228, 1080, 2400);
        assertEquals("window pos clamp right", 852, rightTop[0]);
        assertEquals("window pos clamp top", 0, rightTop[1]);

        int[] mid = CursorMath.computeTrackerWindowPos(520f, 1750f, 228, 1080, 2400);
        assertEquals("window pos mid x", 406, mid[0]);
        assertEquals("window pos mid y", 1636, mid[1]);
    }

    @Test
    public void testTriggerBounds() {
        int[] portrait = CursorMath.computeTriggerBounds(2400, 570, 168);
        assertEquals("portrait topY", 1662, portrait[0]);
        assertEquals("portrait height", 570, portrait[1]);

        int[] landscapeShort = CursorMath.computeTriggerBounds(500, 570, 168);
        assertEquals("landscape clamped topY", 0, landscapeShort[0]);
        assertEquals("landscape clamped height", 500, landscapeShort[1]);

        int[] landscapeOffsetClamp = CursorMath.computeTriggerBounds(700, 570, 300);
        assertEquals("landscape offset clamped topY", 0, landscapeOffsetClamp[0]);
        assertEquals("landscape offset clamped height", 570, landscapeOffsetClamp[1]);

        int[] compactHeight = CursorMath.computeTriggerBounds(2400, 240, 168);
        assertEquals("compact 80dp trigger topY", 1992, compactHeight[0]);
        assertEquals("compact 80dp trigger height", 240, compactHeight[1]);

        int[] tallHeight = CursorMath.computeTriggerBounds(2400, 840, 168);
        assertEquals("tall 280dp trigger topY", 1392, tallHeight[0]);
        assertEquals("tall 280dp trigger height", 840, tallHeight[1]);
    }

    @Test
    public void testDeadzone() {
        assertTrue("inside deadzone", CursorMath.isInsideDeadzone(100f, 100f, 103f, 104f, 6f));
        assertTrue("boundary deadzone", CursorMath.isInsideDeadzone(100f, 100f, 106f, 100f, 6f));
        assertFalse("outside deadzone", CursorMath.isInsideDeadzone(100f, 100f, 107f, 100f, 6f));
    }

    @Test
    public void testPointInRect() {
        assertTrue("point inside rect", CursorMath.isPointInRect(50f, 50f, 10f, 10f, 100f, 100f));
        assertFalse("point outside rect", CursorMath.isPointInRect(5f, 50f, 10f, 10f, 100f, 100f));
    }

    @Test
    public void testDwellRingCenter() {
        float[] topClamped = CursorMath.computeDwellRingCenter(300f, 0f, 63f, 12f, 1080, 2400);
        assertEquals("dwell ring x untouched inside", 300f, topClamped[0], EPS);
        assertEquals("dwell ring y clamped below top bezel", 75f, topClamped[1], EPS);

        float[] topLeftCorner = CursorMath.computeDwellRingCenter(10f, 2f, 63f, 12f, 1080, 2400);
        assertEquals("dwell ring x clamped left", 75f, topLeftCorner[0], EPS);
        assertEquals("dwell ring y clamped top", 75f, topLeftCorner[1], EPS);

        float[] topRightCorner = CursorMath.computeDwellRingCenter(1070f, 5f, 63f, 12f, 1080, 2400);
        assertEquals("dwell ring x clamped right", 1005f, topRightCorner[0], EPS);
        assertEquals("dwell ring y clamped top right", 75f, topRightCorner[1], EPS);

        float[] interior = CursorMath.computeDwellRingCenter(540f, 600f, 63f, 12f, 1080, 2400);
        assertEquals("dwell ring interior x", 540f, interior[0], EPS);
        assertEquals("dwell ring interior y", 600f, interior[1], EPS);
    }

    @Test
    public void testTopEdgeZone() {
        assertEquals(
                "left top -> notifications",
                CursorMath.TOP_EDGE_NOTIFICATIONS,
                CursorMath.resolveTopEdgeZone(200f, 1080));
        assertEquals(
                "right top -> quick settings",
                CursorMath.TOP_EDGE_QUICK_SETTINGS,
                CursorMath.resolveTopEdgeZone(800f, 1080));
    }
}
