package com.reachcursor;

public final class CursorMathTest {

    private static int passed = 0;

    public static void main(String[] args) {
        testClamp();
        testDistance();
        testScaledCursor();
        testInitialCursor();
        testTrackerCenter();
        testTrackerWindowPos();
        testTriggerBounds();
        testDeadzone();
        testPointInRect();
        testTopEdgeZone();
        System.out.println("CursorMathTest: ALL " + passed + " ASSERTIONS PASSED");
    }

    private static void testClamp() {
        assertFloatEquals(5f, CursorMath.clamp(5f, 0f, 10f), "clamp inside");
        assertFloatEquals(0f, CursorMath.clamp(-3f, 0f, 10f), "clamp min");
        assertFloatEquals(10f, CursorMath.clamp(25f, 0f, 10f), "clamp max");
        assertIntEquals(20, CursorMath.clampInt(10, 20, 160), "clampInt min");
        assertIntEquals(160, CursorMath.clampInt(200, 20, 160), "clampInt max");
    }

    private static void testDistance() {
        assertFloatEquals(5f, CursorMath.distance(0f, 0f, 3f, 4f), "3-4-5 triangle");
        assertFloatEquals(0f, CursorMath.distance(10f, 20f, 10f, 20f), "zero distance");
    }

    private static void testScaledCursor() {
        float[] moved = CursorMath.computeScaledCursor(500f, 800f, 10f, -20f, 1.9f, 1080, 2400);
        assertFloatEquals(519f, moved[0], "scaled x");
        assertFloatEquals(762f, moved[1], "scaled y");

        float[] topLeft = CursorMath.computeScaledCursor(5f, 5f, -50f, -50f, 2.0f, 1080, 2400);
        assertFloatEquals(0f, topLeft[0], "clamp left");
        assertFloatEquals(0f, topLeft[1], "clamp top");

        float[] bottomRight = CursorMath.computeScaledCursor(1070f, 2390f, 50f, 50f, 2.0f, 1080, 2400);
        assertFloatEquals(1079f, bottomRight[0], "clamp right W-1");
        assertFloatEquals(2399f, bottomRight[1], "clamp bottom H-1");
    }

    private static void testInitialCursor() {
        float[] left = CursorMath.computeInitialCursor(true, 40f, 1800f, 1000, 2000);
        assertFloatEquals(40f, left[0], "left edge aligned to thumbX");
        assertFloatEquals(1080f, left[1], "left edge offset -36% H");
        float[] leftToCorner1x = CursorMath.computeScaledCursor(left[0], left[1], -40f, 0f, 1.0f, 1000, 2000);
        assertFloatEquals(0f, leftToCorner1x[0], "left edge reaches x=0 at 1.0x");
        float[] leftToCorner19x = CursorMath.computeScaledCursor(left[0], left[1], -40f, 0f, 1.9f, 1000, 2000);
        assertFloatEquals(0f, leftToCorner19x[0], "left edge reaches x=0 at 1.9x");

        float[] leftFastFlick = CursorMath.computeInitialCursor(true, 180f, 1800f, 1000, 2000);
        assertFloatEquals(80f, leftFastFlick[0], "left fast flick capped at 8% W");

        float[] right = CursorMath.computeInitialCursor(false, 960f, 1800f, 1000, 2000);
        assertFloatEquals(960f, right[0], "right edge aligned to thumbX");
        assertFloatEquals(1080f, right[1], "right edge offset -36% H");
        float[] rightToCorner1x = CursorMath.computeScaledCursor(right[0], right[1], 39f, 0f, 1.0f, 1000, 2000);
        assertFloatEquals(999f, rightToCorner1x[0], "right edge reaches maxX at 1.0x");

        float[] rightFastFlick = CursorMath.computeInitialCursor(false, 800f, 1800f, 1000, 2000);
        assertFloatEquals(919f, rightFastFlick[0], "right fast flick capped at maxX - 8% W");

        float[] clampedTop = CursorMath.computeInitialCursor(true, 40f, 200f, 1000, 2000);
        assertFloatEquals(0f, clampedTop[1], "initial cursor top clamp");
    }

    private static void testTrackerCenter() {
        float[] edge = CursorMath.computeTrackerCenter(10f, 2395f, 114f, 1080, 2400);
        assertFloatEquals(114f, edge[0], "tracker clamp left");
        assertFloatEquals(2286f, edge[1], "tracker clamp bottom");

        float[] center = CursorMath.computeTrackerCenter(500f, 1200f, 114f, 1080, 2400);
        assertFloatEquals(500f, center[0], "tracker center x");
        assertFloatEquals(1200f, center[1], "tracker center y");
    }

    private static void testTrackerWindowPos() {
        int[] leftBottom = CursorMath.computeTrackerWindowPos(10f, 2395f, 228, 1080, 2400);
        assertIntEquals(0, leftBottom[0], "window pos clamp left");
        assertIntEquals(2172, leftBottom[1], "window pos clamp bottom");

        int[] rightTop = CursorMath.computeTrackerWindowPos(1070f, 10f, 228, 1080, 2400);
        assertIntEquals(852, rightTop[0], "window pos clamp right");
        assertIntEquals(0, rightTop[1], "window pos clamp top");

        int[] mid = CursorMath.computeTrackerWindowPos(520f, 1750f, 228, 1080, 2400);
        assertIntEquals(406, mid[0], "window pos mid x");
        assertIntEquals(1636, mid[1], "window pos mid y");
    }

    private static void testTriggerBounds() {
        int[] portrait = CursorMath.computeTriggerBounds(2400, 570, 168);
        assertIntEquals(1662, portrait[0], "portrait topY");
        assertIntEquals(570, portrait[1], "portrait height");

        int[] landscapeShort = CursorMath.computeTriggerBounds(500, 570, 168);
        assertIntEquals(0, landscapeShort[0], "landscape clamped topY");
        assertIntEquals(500, landscapeShort[1], "landscape clamped height");

        int[] landscapeOffsetClamp = CursorMath.computeTriggerBounds(700, 570, 300);
        assertIntEquals(0, landscapeOffsetClamp[0], "landscape offset clamped topY");
        assertIntEquals(570, landscapeOffsetClamp[1], "landscape offset clamped height");

        int[] compactHeight = CursorMath.computeTriggerBounds(2400, 240, 168);
        assertIntEquals(1992, compactHeight[0], "compact 80dp trigger topY");
        assertIntEquals(240, compactHeight[1], "compact 80dp trigger height");

        int[] tallHeight = CursorMath.computeTriggerBounds(2400, 840, 168);
        assertIntEquals(1392, tallHeight[0], "tall 280dp trigger topY");
        assertIntEquals(840, tallHeight[1], "tall 280dp trigger height");
    }

    private static void testDeadzone() {
        assertTrue(CursorMath.isInsideDeadzone(100f, 100f, 103f, 104f, 6f), "inside deadzone");
        assertTrue(CursorMath.isInsideDeadzone(100f, 100f, 106f, 100f, 6f), "boundary deadzone");
        assertTrue(!CursorMath.isInsideDeadzone(100f, 100f, 107f, 100f, 6f), "outside deadzone");
    }

    private static void testPointInRect() {
        assertTrue(CursorMath.isPointInRect(50f, 50f, 10f, 10f, 100f, 100f), "point inside rect");
        assertTrue(!CursorMath.isPointInRect(5f, 50f, 10f, 10f, 100f, 100f), "point outside rect");
    }

    private static void testTopEdgeZone() {
        assertIntEquals(CursorMath.TOP_EDGE_NOTIFICATIONS, CursorMath.resolveTopEdgeZone(200f, 1080), "left top -> notifications");
        assertIntEquals(CursorMath.TOP_EDGE_QUICK_SETTINGS, CursorMath.resolveTopEdgeZone(800f, 1080), "right top -> quick settings");
    }

    private static void assertFloatEquals(float expected, float actual, String msg) {
        if (Math.abs(expected - actual) > 0.01f) {
            throw new AssertionError(msg + ": expected " + expected + " but got " + actual);
        }
        passed++;
    }

    private static void assertIntEquals(int expected, int actual, String msg) {
        if (expected != actual) {
            throw new AssertionError(msg + ": expected " + expected + " but got " + actual);
        }
        passed++;
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg + ": expected true");
        }
        passed++;
    }
}
