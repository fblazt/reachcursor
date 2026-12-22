package com.reachcursor;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

public final class ReachCursorService extends AccessibilityService {

    private static final String TAG = "ReachCursor";
    private static final float TRIGGER_WIDTH_DP = 22f;
    private static final float TRACKER_SIZE_DP = 76f;
    private static final float DEADZONE_DP = 6f;
    private static final float TOP_DWELL_THRESHOLD_DP = 3f;
    private static final float TOP_DWELL_REARM_DP = 16f;
    private static final long TOP_DWELL_COOLDOWN_MS = 1500L;

    public static volatile boolean sRunning = false;

    private WindowManager windowManager;
    private DisplayManager displayManager;
    private Vibrator vibrator;
    private Prefs prefs;
    private HoldGestureController holdController;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private TriggerView leftTrigger;
    private TriggerView rightTrigger;
    private WindowManager.LayoutParams leftTriggerParams;
    private WindowManager.LayoutParams rightTriggerParams;

    private TrackerView trackerView;
    private WindowManager.LayoutParams trackerParams;
    private CursorOverlayView cursorOverlay;
    private MaterialYouTheme activeTheme;

    private int screenW = 1080;
    private int screenH = 2400;
    private float density = 3f;

    private boolean cursorActive = false;
    private boolean fingerDown = false;
    private boolean waitingForFixedRelease = false;
    private float cursorX;
    private float cursorY;
    private int trackerWinX;
    private int trackerWinY;

    // Top-edge dwell state
    private boolean dwellArmed = true;
    private boolean dwellTiming = false;
    private long dwellStartMs = 0L;
    private long dwellCooldownUntilMs = 0L;

    private final Runnable autoHideRunnable = new Runnable() {
        @Override
        public void run() {
            if (cursorActive
                    && !fingerDown
                    && !holdController.isHoldActive()
                    && !waitingForFixedRelease) {
                dismissCursor("timeout");
            }
        }
    };

    private final Runnable dwellTickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!cursorActive || !dwellTiming || holdController.isHoldActive() || waitingForFixedRelease) {
                stopTopDwell();
                return;
            }
            long elapsed = SystemClock.uptimeMillis() - dwellStartMs;
            long dwellDurationMs = prefs.getTopDwellDurationMs();
            float progress = Math.min(1f, elapsed / (float) dwellDurationMs);
            if (cursorOverlay != null) {
                cursorOverlay.setDwellProgress(progress);
            }
            if (elapsed >= dwellDurationMs) {
                int zone = CursorMath.resolveTopEdgeZone(cursorX, screenW);
                int action = (zone == CursorMath.TOP_EDGE_NOTIFICATIONS)
                        ? GLOBAL_ACTION_NOTIFICATIONS
                        : GLOBAL_ACTION_QUICK_SETTINGS;
                Log.i(TAG, "TopEdgeDwell triggered zone="
                        + (zone == 0 ? "NOTIFICATIONS" : "QUICK_SETTINGS")
                        + " dwellMs=" + dwellDurationMs
                        + " elapsedMs=" + elapsed);
                performGlobalAction(action);
                playHaptic(VibrationEffect.EFFECT_TICK);
                dwellArmed = false;
                dwellCooldownUntilMs = SystemClock.uptimeMillis() + TOP_DWELL_COOLDOWN_MS;
                stopTopDwell();
                scheduleAutoHideAfterLift();
            } else {
                mainHandler.postDelayed(this, 30L);
            }
        }
    };

    private final SharedPreferences.OnSharedPreferenceChangeListener prefListener =
            (sp, key) -> mainHandler.post(this::applyPrefs);

    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override
        public void onDisplayAdded(int displayId) {}

        @Override
        public void onDisplayRemoved(int displayId) {}

        @Override
        public void onDisplayChanged(int displayId) {
            mainHandler.post(ReachCursorService.this::handleDisplayMetricsChanged);
        }
    };

    private final BroadcastReceiver screenOffReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                dismissCursor("screen_off");
            }
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        sRunning = true;
        windowManager = getSystemService(WindowManager.class);
        displayManager = getSystemService(DisplayManager.class);
        VibratorManager vm = getSystemService(VibratorManager.class);
        vibrator = vm != null ? vm.getDefaultVibrator() : null;

        prefs = new Prefs(this);
        holdController = new HoldGestureController(this);

        refreshScreenMetrics();
        attachOverlays();
        applyPrefs();

        prefs.registerListener(prefListener);
        if (displayManager != null) {
            displayManager.registerDisplayListener(displayListener, mainHandler);
        }
        registerReceiver(
                screenOffReceiver,
                new IntentFilter(Intent.ACTION_SCREEN_OFF),
                Context.RECEIVER_NOT_EXPORTED);

        Log.i(TAG, "Service connected screen=" + screenW + "x" + screenH + " density=" + density);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // canRetrieveWindowContent=false; no event inspection needed.
    }

    @Override
    public void onInterrupt() {
        dismissCursor("interrupt");
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        refreshOverlayTheme();
        handleDisplayMetricsChanged();
    }

    @Override
    public void onDestroy() {
        sRunning = false;
        dismissCursor("destroy");
        mainHandler.removeCallbacksAndMessages(null);
        if (prefs != null) {
            prefs.unregisterListener(prefListener);
        }
        if (displayManager != null) {
            displayManager.unregisterDisplayListener(displayListener);
        }
        try {
            unregisterReceiver(screenOffReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        safeRemoveView(leftTrigger);
        safeRemoveView(rightTrigger);
        safeRemoveView(trackerView);
        safeRemoveView(cursorOverlay);
        Log.i(TAG, "Service destroyed");
        super.onDestroy();
    }

    private void refreshScreenMetrics() {
        density = getResources().getDisplayMetrics().density;
        if (windowManager != null) {
            Rect bounds = windowManager.getCurrentWindowMetrics().getBounds();
            if (bounds.width() > 0 && bounds.height() > 0) {
                screenW = bounds.width();
                screenH = bounds.height();
            }
        }
    }

    private void handleDisplayMetricsChanged() {
        int prevW = screenW;
        int prevH = screenH;
        refreshScreenMetrics();
        if (prevW != screenW || prevH != screenH) {
            Log.i(TAG, "WindowMetrics updated " + prevW + "x" + prevH + " -> " + screenW + "x" + screenH);
            dismissCursor("rotation");
            updateTriggerLayout();
        }
    }

    private void attachOverlays() {
        TriggerView.Listener triggerListener = new TriggerView.Listener() {
            @Override
            public void onSummon(boolean fromLeftEdge, float rawX, float rawY) {
                summonCursor(fromLeftEdge, rawX, rawY);
            }

            @Override
            public void onSummonDrag(float dx, float dy, float rawX, float rawY) {
                if (cursorActive) {
                    moveCursorBy(dx, dy);
                    moveTrackerVisualTo(rawX, rawY);
                }
            }

            @Override
            public void onSummonEnd() {
                fingerDown = false;
                if (cursorActive) {
                    syncTrackerWindowToVisual();
                    setTriggersTouchable(false);
                    scheduleAutoHideAfterLift();
                    Log.i(TAG, "SummonEnd tracker=("
                            + (trackerParams.x + trackerParams.width / 2) + ","
                            + (trackerParams.y + trackerParams.height / 2) + ")"
                            + " cursor=(" + Math.round(cursorX) + "," + Math.round(cursorY) + ")");
                }
            }
        };

        int triggerW = dp(TRIGGER_WIDTH_DP);
        int[] bounds = CursorMath.computeTriggerBounds(
                screenH, dp(prefs.getTriggerHeightDp()), dp(prefs.getBottomOffsetDp()));

        leftTrigger = new TriggerView(this, true, triggerListener);
        leftTriggerParams = OverlayParams.forTrigger(0, bounds[0], triggerW, bounds[1]);
        windowManager.addView(leftTrigger, leftTriggerParams);

        rightTrigger = new TriggerView(this, false, triggerListener);
        rightTriggerParams = OverlayParams.forTrigger(screenW - triggerW, bounds[0], triggerW, bounds[1]);
        windowManager.addView(rightTrigger, rightTriggerParams);

        cursorOverlay = new CursorOverlayView(this);
        windowManager.addView(cursorOverlay, OverlayParams.forCursorOverlay());

        trackerView = new TrackerView(this, new TrackerView.Listener() {
            @Override
            public void onInteractionStart() {
                fingerDown = true;
                cancelAutoHideTimer();
            }

            @Override
            public void onInteractionCancelled() {
                fingerDown = false;
                syncTrackerWindowToVisual();
                scheduleAutoHideAfterLift();
            }

            @Override
            public void onCursorMove(float dx, float dy, float rawX, float rawY) {
                moveCursorBy(dx, dy);
                moveTrackerVisualTo(rawX, rawY);
            }

            @Override
            public void onCursorMoveEnd() {
                fingerDown = false;
                syncTrackerWindowToVisual();
                scheduleAutoHideAfterLift();
                Log.i(TAG, "TrackerMoveEnd tracker=("
                        + (trackerParams.x + trackerParams.width / 2) + ","
                        + (trackerParams.y + trackerParams.height / 2) + ")"
                        + " cursor=(" + Math.round(cursorX) + "," + Math.round(cursorY) + ")");
            }

            @Override
            public void onShortTap() {
                handleShortTap();
            }

            @Override
            public void onHoldTriggered() {
                handleHoldTriggered();
            }

            @Override
            public void onHoldMove(float dx, float dy, float rawX, float rawY) {
                handleHoldMove(dx, dy, rawX, rawY);
            }

            @Override
            public void onHoldReleased(boolean aborted) {
                handleHoldReleased(aborted);
            }

            @Override
            public void onOutsideTouch() {
                if (holdController.shouldIgnoreOutsideTouch() || waitingForFixedRelease) {
                    return;
                }
                dismissCursor("outside");
            }
        });
        int trackerSize = dp(TRACKER_SIZE_DP);
        trackerParams = OverlayParams.forTracker(0, 0, trackerSize);
        trackerView.setVisibility(View.GONE);
        windowManager.addView(trackerView, trackerParams);
        refreshOverlayTheme();
    }

    private void refreshOverlayTheme() {
        MaterialYouTheme next = MaterialYouTheme.from(this);
        if (activeTheme != null && activeTheme.samePalette(next)) {
            return;
        }
        activeTheme = next;
        if (cursorOverlay != null) {
            cursorOverlay.applyTheme(next);
        }
        Log.i(TAG, "Overlay theme updated " + next.debugSummary());
    }

    private void applyPrefs() {
        if (prefs == null) {
            return;
        }
        if (leftTrigger != null) {
            leftTrigger.setVisibility(prefs.isLeftEdgeEnabled() ? View.VISIBLE : View.GONE);
        }
        if (rightTrigger != null) {
            rightTrigger.setVisibility(prefs.isRightEdgeEnabled() ? View.VISIBLE : View.GONE);
        }
        if (trackerView != null) {
            trackerView.setHoldDelayMs(prefs.getHoldDelayMs());
        }
        updateTriggerLayout();
    }

    private void updateTriggerLayout() {
        if (leftTrigger == null || rightTrigger == null) {
            return;
        }
        int triggerW = dp(TRIGGER_WIDTH_DP);
        int[] bounds = CursorMath.computeTriggerBounds(
                screenH, dp(prefs.getTriggerHeightDp()), dp(prefs.getBottomOffsetDp()));

        leftTriggerParams.x = 0;
        leftTriggerParams.y = bounds[0];
        leftTriggerParams.width = triggerW;
        leftTriggerParams.height = bounds[1];
        safeUpdateLayout(leftTrigger, leftTriggerParams);

        rightTriggerParams.x = Math.max(0, screenW - triggerW);
        rightTriggerParams.y = bounds[0];
        rightTriggerParams.width = triggerW;
        rightTriggerParams.height = bounds[1];
        safeUpdateLayout(rightTrigger, rightTriggerParams);
    }

    private void summonCursor(boolean fromLeftEdge, float thumbRawX, float thumbRawY) {
        refreshOverlayTheme();
        cursorActive = true;
        fingerDown = true;
        waitingForFixedRelease = false;
        dwellArmed = true;
        cancelAutoHideTimer();
        stopTopDwell();

        float[] initialCursor = CursorMath.computeInitialCursor(
                fromLeftEdge, thumbRawX, thumbRawY, screenW, screenH);
        cursorX = initialCursor[0];
        cursorY = initialCursor[1];

        int trackerSize = dp(TRACKER_SIZE_DP);
        int[] trackerPos = CursorMath.computeTrackerWindowPos(
                thumbRawX, thumbRawY, trackerSize, screenW, screenH);
        trackerWinX = trackerPos[0];
        trackerWinY = trackerPos[1];
        trackerParams.x = trackerWinX;
        trackerParams.y = trackerWinY;
        trackerParams.width = trackerSize;
        trackerParams.height = trackerSize;
        trackerParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        trackerView.resetState();
        trackerView.setVisibility(View.VISIBLE);
        safeUpdateLayout(trackerView, trackerParams);

        cursorOverlay.setTrackerGeometry(
                trackerWinX + trackerSize / 2f, trackerWinY + trackerSize / 2f, trackerSize);
        cursorOverlay.setTrackerVisualMode(CursorOverlayView.TRACKER_NORMAL);
        cursorOverlay.setCursorPosition(cursorX, cursorY);
        cursorOverlay.setBadgeMode(CursorOverlayView.BADGE_NONE);
        cursorOverlay.setCursorVisible(true);

        playHaptic(VibrationEffect.EFFECT_TICK);
        Log.i(TAG, "Summon " + (fromLeftEdge ? "left" : "right")
                + " tracker=(" + (trackerPos[0] + trackerSize / 2) + "," + (trackerPos[1] + trackerSize / 2) + ")"
                + " cursor=(" + Math.round(cursorX) + "," + Math.round(cursorY) + ")");
    }

    private void moveTrackerVisualTo(float rawX, float rawY) {
        if (cursorOverlay == null || !cursorActive) {
            return;
        }
        int trackerSize = (trackerParams != null && trackerParams.width > 0)
                ? trackerParams.width : dp(TRACKER_SIZE_DP);
        int[] pos = CursorMath.computeTrackerWindowPos(rawX, rawY, trackerSize, screenW, screenH);
        if (pos[0] != trackerWinX || pos[1] != trackerWinY) {
            trackerWinX = pos[0];
            trackerWinY = pos[1];
            cursorOverlay.setTrackerPosition(
                    trackerWinX + trackerSize / 2f, trackerWinY + trackerSize / 2f);
        }
    }

    private void syncTrackerWindowToVisual() {
        if (trackerView == null || trackerParams == null || !cursorActive) {
            return;
        }
        if (trackerWinX != trackerParams.x || trackerWinY != trackerParams.y) {
            trackerParams.x = trackerWinX;
            trackerParams.y = trackerWinY;
            safeUpdateLayout(trackerView, trackerParams);
        }
    }

    private void moveCursorBy(float dx, float dy) {
        float[] next = CursorMath.computeScaledCursor(
                cursorX, cursorY, dx, dy, prefs.getSpeedMultiplier(), screenW, screenH);
        cursorX = next[0];
        cursorY = next[1];
        cursorOverlay.setCursorPosition(cursorX, cursorY);
        checkTopEdgeDwell();
    }

    private void handleShortTap() {
        fingerDown = false;
        stopTopDwell();
        final boolean overlap = isCursorOverTracker();
        cursorOverlay.triggerTapFlash();
        playHaptic(VibrationEffect.EFFECT_TICK);
        holdController.dispatchTap(
                cursorX,
                cursorY,
                () -> {
                    if (overlap) {
                        setTrackerTouchable(false);
                    }
                },
                () -> {
                    if (overlap && cursorActive) {
                        setTrackerTouchable(true);
                    }
                    scheduleAutoHideAfterLift();
                });
    }

    private void handleHoldTriggered() {
        stopTopDwell();
        cancelAutoHideTimer();
        playHaptic(VibrationEffect.EFFECT_HEAVY_CLICK);

        int mode = prefs.getHoldMode();
        if (mode == Prefs.HOLD_MODE_FIXED
                || (mode == Prefs.HOLD_MODE_AUTO && Build.VERSION.SDK_INT < 36)) {
            Log.i(TAG, "Hold using FixedLongPress fallback (mode=" + mode + " api=" + Build.VERSION.SDK_INT + ")");
            enterFallbackFixedWait();
            return;
        }

        waitingForFixedRelease = false;
        cursorOverlay.setTrackerVisualMode(CursorOverlayView.TRACKER_HOLD_REALTIME);
        cursorOverlay.setBadgeMode(CursorOverlayView.BADGE_HOLD);

        holdController.startRealTimeHold(
                cursorX,
                cursorY,
                DEADZONE_DP * density,
                new HoldGestureController.RealTimeHoldCallback() {
                    @Override
                    public void onFallbackToFixedHold() {
                        if (cursorActive) {
                            enterFallbackFixedWait();
                        }
                    }

                    @Override
                    public void onHoldEnded(boolean cancelled) {
                        if (cursorOverlay != null) {
                            cursorOverlay.setTrackerVisualMode(CursorOverlayView.TRACKER_NORMAL);
                            cursorOverlay.setBadgeMode(CursorOverlayView.BADGE_NONE);
                        }
                        scheduleAutoHideAfterLift();
                    }
                });
    }

    private void enterFallbackFixedWait() {
        waitingForFixedRelease = true;
        cursorOverlay.setTrackerVisualMode(CursorOverlayView.TRACKER_HOLD_FALLBACK);
        cursorOverlay.setBadgeMode(CursorOverlayView.BADGE_RELEASE);
    }

    private void handleHoldMove(float dx, float dy, float rawX, float rawY) {
        if (waitingForFixedRelease) {
            return;
        }
        float[] next = CursorMath.computeScaledCursor(
                cursorX, cursorY, dx, dy, prefs.getSpeedMultiplier(), screenW, screenH);
        cursorX = next[0];
        cursorY = next[1];
        cursorOverlay.setCursorPosition(cursorX, cursorY);
        holdController.updateHoldTarget(cursorX, cursorY);
        if (holdController.isDragUnlocked()) {
            moveTrackerVisualTo(rawX, rawY);
        }
    }

    private void handleHoldReleased(boolean aborted) {
        fingerDown = false;
        syncTrackerWindowToVisual();
        if (waitingForFixedRelease) {
            waitingForFixedRelease = false;
            cursorOverlay.setTrackerVisualMode(CursorOverlayView.TRACKER_NORMAL);
            cursorOverlay.setBadgeMode(CursorOverlayView.BADGE_NONE);
            if (!aborted && cursorActive) {
                final boolean overlap = isCursorOverTracker();
                holdController.dispatchFixedLongPress(
                        cursorX,
                        cursorY,
                        prefs.getFixedLongPressMs(),
                        () -> {
                            if (overlap) {
                                setTrackerTouchable(false);
                            }
                        },
                        () -> {
                            if (overlap && cursorActive) {
                                setTrackerTouchable(true);
                            }
                            scheduleAutoHideAfterLift();
                        });
            } else {
                scheduleAutoHideAfterLift();
            }
            return;
        }

        if (holdController.isHoldActive()) {
            holdController.releaseRealTimeHold();
        } else {
            cursorOverlay.setTrackerVisualMode(CursorOverlayView.TRACKER_NORMAL);
            cursorOverlay.setBadgeMode(CursorOverlayView.BADGE_NONE);
            scheduleAutoHideAfterLift();
        }
    }

    private void checkTopEdgeDwell() {
        if (!prefs.isTopEdgeDwellEnabled() || holdController.isHoldActive() || waitingForFixedRelease) {
            stopTopDwell();
            return;
        }
        float thresholdPx = TOP_DWELL_THRESHOLD_DP * density;
        float rearmPx = TOP_DWELL_REARM_DP * density;

        if (!dwellArmed) {
            if (cursorY > rearmPx) {
                dwellArmed = true;
            }
            return;
        }

        if (cursorY <= thresholdPx) {
            if (!dwellTiming && SystemClock.uptimeMillis() >= dwellCooldownUntilMs) {
                dwellTiming = true;
                dwellStartMs = SystemClock.uptimeMillis();
                mainHandler.removeCallbacks(dwellTickRunnable);
                mainHandler.post(dwellTickRunnable);
            }
        } else if (dwellTiming) {
            stopTopDwell();
        }
    }

    private void stopTopDwell() {
        dwellTiming = false;
        mainHandler.removeCallbacks(dwellTickRunnable);
        if (cursorOverlay != null) {
            cursorOverlay.setDwellProgress(0f);
        }
    }

    private void dismissCursor(String reason) {
        if (!cursorActive && !holdController.isHoldActive()) {
            return;
        }
        Log.i(TAG, "Dismissed reason=" + reason);
        cursorActive = false;
        fingerDown = false;
        waitingForFixedRelease = false;
        cancelAutoHideTimer();
        stopTopDwell();
        if (holdController != null && holdController.isHoldActive()) {
            holdController.cancelActiveHold();
        }
        if (trackerView != null) {
            trackerView.resetState();
            trackerView.setVisibility(View.GONE);
        }
        if (cursorOverlay != null) {
            cursorOverlay.setCursorVisible(false);
        }
        setTriggersTouchable(true);
    }

    private void cancelAutoHideTimer() {
        mainHandler.removeCallbacks(autoHideRunnable);
    }

    private void scheduleAutoHideAfterLift() {
        mainHandler.removeCallbacks(autoHideRunnable);
        if (cursorActive
                && !fingerDown
                && !holdController.isHoldActive()
                && !waitingForFixedRelease) {
            mainHandler.postDelayed(autoHideRunnable, prefs.getAutoHideMs());
        }
    }

    private boolean isCursorOverTracker() {
        if (trackerParams == null || trackerView == null || trackerView.getVisibility() != View.VISIBLE) {
            return false;
        }
        return CursorMath.isPointInRect(
                cursorX,
                cursorY,
                trackerParams.x,
                trackerParams.y,
                trackerParams.x + trackerParams.width,
                trackerParams.y + trackerParams.height);
    }

    private void setTriggersTouchable(boolean touchable) {
        setFlagTouchable(leftTrigger, leftTriggerParams, touchable);
        setFlagTouchable(rightTrigger, rightTriggerParams, touchable);
    }

    private void setTrackerTouchable(boolean touchable) {
        setFlagTouchable(trackerView, trackerParams, touchable);
    }

    private void setFlagTouchable(View view, WindowManager.LayoutParams lp, boolean touchable) {
        if (view == null || lp == null) {
            return;
        }
        int newFlags = touchable
                ? (lp.flags & ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
                : (lp.flags | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        if (newFlags != lp.flags) {
            lp.flags = newFlags;
            safeUpdateLayout(view, lp);
        }
    }

    private void safeUpdateLayout(View view, WindowManager.LayoutParams lp) {
        if (windowManager == null || view == null || !view.isAttachedToWindow()) {
            return;
        }
        try {
            windowManager.updateViewLayout(view, lp);
        } catch (IllegalArgumentException e) {
            Log.w(TAG, "updateViewLayout ignored: " + e.getMessage());
        }
    }

    private void safeRemoveView(View view) {
        if (windowManager == null || view == null || !view.isAttachedToWindow()) {
            return;
        }
        try {
            windowManager.removeViewImmediate(view);
        } catch (IllegalArgumentException ignored) {
        }
    }

    private void playHaptic(int effectId) {
        if (vibrator == null || !vibrator.hasVibrator()) {
            return;
        }
        try {
            vibrator.vibrate(VibrationEffect.createPredefined(effectId));
        } catch (RuntimeException ignored) {
        }
    }

    private int dp(float dp) {
        return Math.round(dp * density);
    }
}
