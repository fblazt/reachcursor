package com.reachcursor;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

public final class HoldGestureController {

    private static final String TAG = "ReachCursor";
    private static final long TAP_DURATION_MS = 50L;
    private static final long INITIAL_HOLD_SEGMENT_MS = 40L;
    private static final long STATIONARY_SEGMENT_MS = 40L;
    private static final long DRAG_SEGMENT_MS = 24L;
    private static final long FINAL_RELEASE_SEGMENT_MS = 20L;
    private static final long MAX_HOLD_DURATION_MS = 25_000L;
    private static final long OUTSIDE_GRACE_MS = 80L;

    public interface RealTimeHoldCallback {
        void onFallbackToFixedHold();
        void onHoldEnded(boolean cancelled);
    }

    private final AccessibilityService service;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private boolean isDispatchingGesture = false;
    private long ignoreOutsideUntilUptimeMs = 0L;

    private boolean holdActive = false;
    private boolean pendingRelease = false;
    private boolean dragUnlocked = false;
    private int segmentIndex = 0;
    private float anchorX;
    private float anchorY;
    private float lastSentX;
    private float lastSentY;
    private float targetX;
    private float targetY;
    private float deadzonePx;
    private long holdStartUptimeMs;
    private GestureDescription.StrokeDescription activeStroke;
    private RealTimeHoldCallback activeHoldCallback;

    private final Runnable safetyCapRunnable = new Runnable() {
        @Override
        public void run() {
            if (holdActive) {
                Log.w(TAG, "RealTimeHold reached 25s safety cap; releasing");
                releaseRealTimeHold();
            }
        }
    };

    public HoldGestureController(AccessibilityService service) {
        this.service = service;
    }

    public boolean isHoldActive() {
        return holdActive;
    }

    public boolean isDragUnlocked() {
        return dragUnlocked;
    }

    public boolean shouldIgnoreOutsideTouch() {
        return isDispatchingGesture
                || holdActive
                || SystemClock.uptimeMillis() < ignoreOutsideUntilUptimeMs;
    }

    public void dispatchTap(float x, float y, Runnable onBeforeDispatch, Runnable onAfterDispatch) {
        dispatchSingleStroke(x, y, TAP_DURATION_MS, "Tap", onBeforeDispatch, onAfterDispatch);
    }

    public void dispatchFixedLongPress(
            float x,
            float y,
            long durationMs,
            Runnable onBeforeDispatch,
            Runnable onAfterDispatch) {
        dispatchSingleStroke(x, y, durationMs, "FixedLongPress", onBeforeDispatch, onAfterDispatch);
    }

    private void dispatchSingleStroke(
            float x,
            float y,
            long durationMs,
            String label,
            Runnable onBeforeDispatch,
            Runnable onAfterDispatch) {
        isDispatchingGesture = true;
        ignoreOutsideUntilUptimeMs = SystemClock.uptimeMillis() + durationMs + OUTSIDE_GRACE_MS;
        if (onBeforeDispatch != null) {
            onBeforeDispatch.run();
        }
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription.StrokeDescription stroke =
                new GestureDescription.StrokeDescription(path, 0L, durationMs, false);
        GestureDescription gesture = new GestureDescription.Builder().addStroke(stroke).build();

        Log.i(TAG, label + " dispatched at (" + Math.round(x) + "," + Math.round(y) + ") dur=" + durationMs + "ms");
        boolean accepted = service.dispatchGesture(
                gesture,
                new AccessibilityService.GestureResultCallback() {
                    @Override
                    public void onCompleted(GestureDescription gestureDescription) {
                        finishSingleStroke(label + " completed", onAfterDispatch);
                    }

                    @Override
                    public void onCancelled(GestureDescription gestureDescription) {
                        finishSingleStroke(label + " cancelled", onAfterDispatch);
                    }
                },
                mainHandler);
        if (!accepted) {
            finishSingleStroke(label + " rejected", onAfterDispatch);
        }
    }

    private void finishSingleStroke(String logMsg, Runnable onAfterDispatch) {
        Log.i(TAG, logMsg);
        isDispatchingGesture = false;
        ignoreOutsideUntilUptimeMs = SystemClock.uptimeMillis() + OUTSIDE_GRACE_MS;
        if (onAfterDispatch != null) {
            onAfterDispatch.run();
        }
    }

    public void startRealTimeHold(
            float startX, float startY, float deadzonePx, RealTimeHoldCallback callback) {
        cancelActiveHold();

        this.holdActive = true;
        this.pendingRelease = false;
        this.dragUnlocked = false;
        this.segmentIndex = 1;
        this.anchorX = startX;
        this.anchorY = startY;
        this.lastSentX = startX;
        this.lastSentY = startY;
        this.targetX = startX;
        this.targetY = startY;
        this.deadzonePx = deadzonePx;
        this.holdStartUptimeMs = SystemClock.uptimeMillis();
        this.activeHoldCallback = callback;
        this.isDispatchingGesture = true;

        Path p = new Path();
        p.moveTo(startX, startY);
        activeStroke = new GestureDescription.StrokeDescription(p, 0L, INITIAL_HOLD_SEGMENT_MS, true);
        GestureDescription gesture = new GestureDescription.Builder().addStroke(activeStroke).build();

        mainHandler.removeCallbacks(safetyCapRunnable);
        mainHandler.postDelayed(safetyCapRunnable, MAX_HOLD_DURATION_MS);

        Log.i(TAG, "RealTimeHold started at (" + Math.round(startX) + "," + Math.round(startY) + ")");
        boolean accepted = service.dispatchGesture(gesture, createSegmentCallback(), mainHandler);
        if (!accepted) {
            Log.w(TAG, "RealTimeHold initial dispatch rejected; falling back to fixed long press");
            handleSegmentCancelled();
        }
    }

    public void updateHoldTarget(float x, float y) {
        this.targetX = x;
        this.targetY = y;
        if (!dragUnlocked
                && !CursorMath.isInsideDeadzone(anchorX, anchorY, x, y, deadzonePx)) {
            dragUnlocked = true;
        }
    }

    public void releaseRealTimeHold() {
        if (holdActive) {
            pendingRelease = true;
        }
    }

    public void cancelActiveHold() {
        if (!holdActive) {
            return;
        }
        pendingRelease = true;
        mainHandler.removeCallbacks(safetyCapRunnable);
    }

    private AccessibilityService.GestureResultCallback createSegmentCallback() {
        return new AccessibilityService.GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription gestureDescription) {
                handleSegmentCompleted();
            }

            @Override
            public void onCancelled(GestureDescription gestureDescription) {
                handleSegmentCancelled();
            }
        };
    }

    private void handleSegmentCompleted() {
        if (!holdActive || activeStroke == null) {
            return;
        }

        if (!dragUnlocked
                && !CursorMath.isInsideDeadzone(anchorX, anchorY, targetX, targetY, deadzonePx)) {
            dragUnlocked = true;
        }

        float nextX = dragUnlocked ? targetX : lastSentX;
        float nextY = dragUnlocked ? targetY : lastSentY;
        boolean moved = (Math.abs(nextX - lastSentX) > 0.5f || Math.abs(nextY - lastSentY) > 0.5f);

        Path path = new Path();
        path.moveTo(lastSentX, lastSentY);
        if (moved) {
            path.lineTo(nextX, nextY);
        }

        boolean shouldFinish = pendingRelease
                || (SystemClock.uptimeMillis() - holdStartUptimeMs) >= MAX_HOLD_DURATION_MS;

        if (shouldFinish) {
            GestureDescription.StrokeDescription endStroke =
                    activeStroke.continueStroke(path, 0L, FINAL_RELEASE_SEGMENT_MS, false);
            GestureDescription endGesture =
                    new GestureDescription.Builder().addStroke(endStroke).build();
            lastSentX = nextX;
            lastSentY = nextY;
            activeStroke = null;
            mainHandler.removeCallbacks(safetyCapRunnable);

            Log.i(TAG, "RealTimeHold finishing stroke at (" + Math.round(nextX) + "," + Math.round(nextY) + ") segments=" + segmentIndex);
            boolean accepted = service.dispatchGesture(
                    endGesture,
                    new AccessibilityService.GestureResultCallback() {
                        @Override
                        public void onCompleted(GestureDescription gestureDescription) {
                            completeHoldLifecycle(false);
                        }

                        @Override
                        public void onCancelled(GestureDescription gestureDescription) {
                            completeHoldLifecycle(true);
                        }
                    },
                    mainHandler);
            if (!accepted) {
                completeHoldLifecycle(true);
            }
            return;
        }

        long duration = (dragUnlocked && moved) ? DRAG_SEGMENT_MS : STATIONARY_SEGMENT_MS;
        activeStroke = activeStroke.continueStroke(path, 0L, duration, true);
        lastSentX = nextX;
        lastSentY = nextY;
        segmentIndex++;

        GestureDescription nextGesture =
                new GestureDescription.Builder().addStroke(activeStroke).build();
        boolean accepted = service.dispatchGesture(nextGesture, createSegmentCallback(), mainHandler);
        if (!accepted) {
            handleSegmentCancelled();
        }
    }

    private void handleSegmentCancelled() {
        mainHandler.removeCallbacks(safetyCapRunnable);
        boolean fallback = (segmentIndex == 1 && !pendingRelease);
        RealTimeHoldCallback cb = activeHoldCallback;

        holdActive = false;
        pendingRelease = false;
        dragUnlocked = false;
        activeStroke = null;
        activeHoldCallback = null;
        isDispatchingGesture = false;
        ignoreOutsideUntilUptimeMs = SystemClock.uptimeMillis() + OUTSIDE_GRACE_MS;

        if (fallback) {
            Log.i(TAG, "RealTimeHold cancelled on 1st segment -> auto-fallback to FixedLongPress");
            if (cb != null) {
                cb.onFallbackToFixedHold();
            }
        } else {
            Log.i(TAG, "RealTimeHold cancelled on segment " + segmentIndex + " -> reset to Idle");
            if (cb != null) {
                cb.onHoldEnded(true);
            }
        }
    }

    private void completeHoldLifecycle(boolean cancelled) {
        RealTimeHoldCallback cb = activeHoldCallback;
        holdActive = false;
        pendingRelease = false;
        dragUnlocked = false;
        activeStroke = null;
        activeHoldCallback = null;
        isDispatchingGesture = false;
        ignoreOutsideUntilUptimeMs = SystemClock.uptimeMillis() + OUTSIDE_GRACE_MS;
        Log.i(TAG, "RealTimeHold ended cancelled=" + cancelled);
        if (cb != null) {
            cb.onHoldEnded(cancelled);
        }
    }
}
