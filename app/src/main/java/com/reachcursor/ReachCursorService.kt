package com.reachcursor

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class ReachCursorService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var displayManager: DisplayManager? = null
    private var vibrator: Vibrator? = null
    private var prefs: Prefs? = null
    private var holdController: HoldGestureController? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private var leftTrigger: TriggerView? = null
    private var rightTrigger: TriggerView? = null
    private var leftTriggerParams: WindowManager.LayoutParams? = null
    private var rightTriggerParams: WindowManager.LayoutParams? = null

    private var trackerView: TrackerView? = null
    private var trackerParams: WindowManager.LayoutParams? = null
    private var cursorOverlay: CursorOverlayView? = null
    private var activeTheme: OverlayTheme? = null

    private var screenW = 1080
    private var screenH = 2400
    private var density = 3f

    private var cursorActive = false
    private var fingerDown = false
    private var waitingForFixedRelease = false
    private var cursorX = 0f
    private var cursorY = 0f
    private var trackerWinX = 0
    private var trackerWinY = 0

    // Top-edge dwell state
    private var dwellArmed = true
    private var dwellTiming = false
    private var dwellStartMs = 0L
    private var dwellCooldownUntilMs = 0L

    private val autoHideRunnable = Runnable {
        if (cursorActive && !fingerDown && holdController?.isHoldActive != true && !waitingForFixedRelease) {
            dismissCursor("timeout")
        }
    }

    private val dwellTickRunnable = object : Runnable {
        override fun run() {
            val currentPrefs = prefs ?: return
            if (!cursorActive || !dwellTiming || holdController?.isHoldActive == true || waitingForFixedRelease) {
                stopTopDwell()
                return
            }
            val elapsed = SystemClock.uptimeMillis() - dwellStartMs
            val dwellDurationMs = currentPrefs.topDwellDurationMs.toLong()
            val progress = min(1f, elapsed / dwellDurationMs.toFloat())
            cursorOverlay?.setDwellProgress(progress)
            if (elapsed >= dwellDurationMs) {
                val zone = CursorMath.resolveTopEdgeZone(cursorX, screenW)
                val action = if (zone == CursorMath.TOP_EDGE_NOTIFICATIONS) {
                    GLOBAL_ACTION_NOTIFICATIONS
                } else {
                    GLOBAL_ACTION_QUICK_SETTINGS
                }
                Log.i(
                    TAG,
                    "TopEdgeDwell triggered zone=${if (zone == 0) "NOTIFICATIONS" else "QUICK_SETTINGS"} " +
                        "dwellMs=$dwellDurationMs elapsedMs=$elapsed",
                )
                performGlobalAction(action)
                playHaptic(VibrationEffect.EFFECT_TICK)
                dwellArmed = false
                dwellCooldownUntilMs = SystemClock.uptimeMillis() + TOP_DWELL_COOLDOWN_MS
                stopTopDwell()
                scheduleAutoHideAfterLift()
            } else {
                mainHandler.postDelayed(this, 30L)
            }
        }
    }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        mainHandler.post(::applyPrefs)
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            mainHandler.post(::handleDisplayMetricsChanged)
        }
    }

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                dismissCursor("screen_off")
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        isRunning = true
        windowManager = getSystemService(WindowManager::class.java)
        displayManager = getSystemService(DisplayManager::class.java)
        vibrator = getSystemService(VibratorManager::class.java)?.defaultVibrator

        prefs = Prefs(this)
        holdController = HoldGestureController(this)

        refreshScreenMetrics()
        attachOverlays()
        applyPrefs()

        prefs?.registerListener(prefListener)
        displayManager?.registerDisplayListener(displayListener, mainHandler)
        registerReceiver(
            screenOffReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            Context.RECEIVER_NOT_EXPORTED,
        )

        Log.i(TAG, "Service connected screen=${screenW}x$screenH density=$density")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // canRetrieveWindowContent=false; no event inspection needed.
    }

    override fun onInterrupt() {
        dismissCursor("interrupt")
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshOverlayTheme()
        handleDisplayMetricsChanged()
    }

    override fun onDestroy() {
        isRunning = false
        dismissCursor("destroy")
        mainHandler.removeCallbacksAndMessages(null)
        prefs?.unregisterListener(prefListener)
        displayManager?.unregisterDisplayListener(displayListener)
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (_: IllegalArgumentException) {
        }
        safeRemoveView(leftTrigger)
        safeRemoveView(rightTrigger)
        safeRemoveView(trackerView)
        safeRemoveView(cursorOverlay)
        Log.i(TAG, "Service destroyed")
        super.onDestroy()
    }

    private fun refreshScreenMetrics() {
        density = resources.displayMetrics.density
        val bounds = windowManager?.currentWindowMetrics?.bounds ?: return
        if (bounds.width() > 0 && bounds.height() > 0) {
            screenW = bounds.width()
            screenH = bounds.height()
        }
    }

    private fun handleDisplayMetricsChanged() {
        val prevW = screenW
        val prevH = screenH
        refreshScreenMetrics()
        if (prevW != screenW || prevH != screenH) {
            Log.i(TAG, "WindowMetrics updated ${prevW}x$prevH -> ${screenW}x$screenH")
            dismissCursor("rotation")
            updateTriggerLayout()
        }
    }

    private fun attachOverlays() {
        val wm = windowManager ?: return
        val currentPrefs = prefs ?: return

        val triggerListener = object : TriggerView.Listener {
            override fun onSummon(fromLeftEdge: Boolean, rawX: Float, rawY: Float) {
                summonCursor(fromLeftEdge, rawX, rawY)
            }

            override fun onSummonDrag(dx: Float, dy: Float, rawX: Float, rawY: Float) {
                if (cursorActive) {
                    moveCursorBy(dx, dy)
                    moveTrackerVisualTo(rawX, rawY)
                }
            }

            override fun onSummonEnd() {
                fingerDown = false
                if (cursorActive) {
                    syncTrackerWindowToVisual()
                    setTriggersTouchable(false)
                    scheduleAutoHideAfterLift()
                    trackerParams?.let { lp ->
                        Log.i(
                            TAG,
                            "SummonEnd tracker=(${lp.x + lp.width / 2},${lp.y + lp.height / 2}) " +
                                "cursor=(${cursorX.roundToInt()},${cursorY.roundToInt()})",
                        )
                    }
                }
            }
        }

        val triggerW = dp(TRIGGER_WIDTH_DP)
        val bounds = CursorMath.computeTriggerBounds(
            screenH,
            dp(currentPrefs.triggerHeightDp.toFloat()),
            dp(currentPrefs.bottomOffsetDp.toFloat()),
        )

        leftTrigger = TriggerView(this, fromLeftEdge = true, triggerListener).also { view ->
            leftTriggerParams = OverlayParams.forTrigger(0, bounds[0], triggerW, bounds[1]).also { lp ->
                wm.addView(view, lp)
            }
        }

        rightTrigger = TriggerView(this, fromLeftEdge = false, triggerListener).also { view ->
            rightTriggerParams = OverlayParams.forTrigger(screenW - triggerW, bounds[0], triggerW, bounds[1]).also { lp ->
                wm.addView(view, lp)
            }
        }

        cursorOverlay = CursorOverlayView(this).also { view ->
            wm.addView(view, OverlayParams.forCursorOverlay())
        }

        trackerView = TrackerView(
            this,
            object : TrackerView.Listener {
                override fun onInteractionStart() {
                    fingerDown = true
                    cancelAutoHideTimer()
                }

                override fun onInteractionCancelled() {
                    fingerDown = false
                    syncTrackerWindowToVisual()
                    scheduleAutoHideAfterLift()
                }

                override fun onCursorMove(dx: Float, dy: Float, rawX: Float, rawY: Float) {
                    moveCursorBy(dx, dy)
                    moveTrackerVisualTo(rawX, rawY)
                }

                override fun onCursorMoveEnd() {
                    fingerDown = false
                    syncTrackerWindowToVisual()
                    scheduleAutoHideAfterLift()
                    trackerParams?.let { lp ->
                        Log.i(
                            TAG,
                            "TrackerMoveEnd tracker=(${lp.x + lp.width / 2},${lp.y + lp.height / 2}) " +
                                "cursor=(${cursorX.roundToInt()},${cursorY.roundToInt()})",
                        )
                    }
                }

                override fun onShortTap() = handleShortTap()
                override fun onHoldTriggered() = handleHoldTriggered()
                override fun onHoldMove(dx: Float, dy: Float, rawX: Float, rawY: Float) =
                    handleHoldMove(dx, dy, rawX, rawY)
                override fun onHoldReleased(aborted: Boolean) = handleHoldReleased(aborted)

                override fun onOutsideTouch() {
                    if (holdController?.shouldIgnoreOutsideTouch() == true || waitingForFixedRelease) {
                        return
                    }
                    dismissCursor("outside")
                }
            },
        ).also { view ->
            val trackerSize = dp(TRACKER_SIZE_DP)
            trackerParams = OverlayParams.forTracker(0, 0, trackerSize).also { lp ->
                view.visibility = View.GONE
                wm.addView(view, lp)
            }
        }
        refreshOverlayTheme()
    }

    private fun refreshOverlayTheme() {
        val next = OverlayTheme.from(this)
        if (activeTheme?.samePalette(next) == true) return
        activeTheme = next
        cursorOverlay?.applyTheme(next)
        Log.i(TAG, "Overlay theme updated ${next.debugSummary()}")
    }

    private fun applyPrefs() {
        val currentPrefs = prefs ?: return
        leftTrigger?.visibility = if (currentPrefs.isLeftEdgeEnabled) View.VISIBLE else View.GONE
        rightTrigger?.visibility = if (currentPrefs.isRightEdgeEnabled) View.VISIBLE else View.GONE
        trackerView?.setHoldDelayMs(currentPrefs.holdDelayMs)
        updateTriggerLayout()
    }

    private fun updateTriggerLayout() {
        val currentPrefs = prefs ?: return
        val left = leftTrigger ?: return
        val right = rightTrigger ?: return
        val leftLp = leftTriggerParams ?: return
        val rightLp = rightTriggerParams ?: return

        val triggerW = dp(TRIGGER_WIDTH_DP)
        val bounds = CursorMath.computeTriggerBounds(
            screenH,
            dp(currentPrefs.triggerHeightDp.toFloat()),
            dp(currentPrefs.bottomOffsetDp.toFloat()),
        )

        leftLp.x = 0
        leftLp.y = bounds[0]
        leftLp.width = triggerW
        leftLp.height = bounds[1]
        safeUpdateLayout(left, leftLp)

        rightLp.x = max(0, screenW - triggerW)
        rightLp.y = bounds[0]
        rightLp.width = triggerW
        rightLp.height = bounds[1]
        safeUpdateLayout(right, rightLp)
    }

    private fun summonCursor(fromLeftEdge: Boolean, thumbRawX: Float, thumbRawY: Float) {
        refreshOverlayTheme()
        cursorActive = true
        fingerDown = true
        waitingForFixedRelease = false
        dwellArmed = true
        cancelAutoHideTimer()
        stopTopDwell()

        val initialCursor = CursorMath.computeInitialCursor(fromLeftEdge, thumbRawX, thumbRawY, screenW, screenH)
        cursorX = initialCursor[0]
        cursorY = initialCursor[1]

        val trackerSize = dp(TRACKER_SIZE_DP)
        val trackerPos = CursorMath.computeTrackerWindowPos(thumbRawX, thumbRawY, trackerSize, screenW, screenH)
        trackerWinX = trackerPos[0]
        trackerWinY = trackerPos[1]
        val tLp = trackerParams
        val tView = trackerView
        if (tLp != null && tView != null) {
            tLp.x = trackerWinX
            tLp.y = trackerWinY
            tLp.width = trackerSize
            tLp.height = trackerSize
            tLp.flags = tLp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            tView.resetState()
            tView.visibility = View.VISIBLE
            safeUpdateLayout(tView, tLp)
        }

        cursorOverlay?.apply {
            setTrackerGeometry(trackerWinX + trackerSize / 2f, trackerWinY + trackerSize / 2f, trackerSize.toFloat())
            setTrackerVisualMode(CursorOverlayView.TrackerVisualMode.NORMAL)
            setCursorPosition(cursorX, cursorY)
            setBadgeMode(CursorOverlayView.BadgeMode.NONE)
            setCursorVisible(true)
        }

        playHaptic(VibrationEffect.EFFECT_TICK)
        Log.i(
            TAG,
            "Summon ${if (fromLeftEdge) "left" else "right"} " +
                "tracker=(${trackerPos[0] + trackerSize / 2},${trackerPos[1] + trackerSize / 2}) " +
                "cursor=(${cursorX.roundToInt()},${cursorY.roundToInt()})",
        )
    }

    private fun moveTrackerVisualTo(rawX: Float, rawY: Float) {
        val overlay = cursorOverlay ?: return
        if (!cursorActive) return
        val lpWidth = trackerParams?.width ?: 0
        val trackerSize = if (lpWidth > 0) lpWidth else dp(TRACKER_SIZE_DP)
        val pos = CursorMath.computeTrackerWindowPos(rawX, rawY, trackerSize, screenW, screenH)
        if (pos[0] != trackerWinX || pos[1] != trackerWinY) {
            trackerWinX = pos[0]
            trackerWinY = pos[1]
            overlay.setTrackerPosition(trackerWinX + trackerSize / 2f, trackerWinY + trackerSize / 2f)
        }
    }

    private fun syncTrackerWindowToVisual() {
        val view = trackerView ?: return
        val lp = trackerParams ?: return
        if (!cursorActive) return
        if (trackerWinX != lp.x || trackerWinY != lp.y) {
            lp.x = trackerWinX
            lp.y = trackerWinY
            safeUpdateLayout(view, lp)
        }
    }

    private fun moveCursorBy(dx: Float, dy: Float) {
        val currentPrefs = prefs ?: return
        val next = CursorMath.computeScaledCursor(
            cursorX,
            cursorY,
            dx,
            dy,
            currentPrefs.speedMultiplier,
            screenW,
            screenH,
        )
        cursorX = next[0]
        cursorY = next[1]
        cursorOverlay?.setCursorPosition(cursorX, cursorY)
        checkTopEdgeDwell()
    }

    private fun handleShortTap() {
        fingerDown = false
        stopTopDwell()
        val overlap = isCursorOverTracker()
        cursorOverlay?.triggerTapFlash()
        playHaptic(VibrationEffect.EFFECT_TICK)
        holdController?.dispatchTap(
            cursorX,
            cursorY,
            onBeforeDispatch = { if (overlap) setTrackerTouchable(false) },
            onAfterDispatch = {
                if (overlap && cursorActive) setTrackerTouchable(true)
                scheduleAutoHideAfterLift()
            },
        )
    }

    private fun handleHoldTriggered() {
        val currentPrefs = prefs ?: return
        stopTopDwell()
        cancelAutoHideTimer()
        playHaptic(VibrationEffect.EFFECT_HEAVY_CLICK)

        val mode = currentPrefs.holdMode
        if (mode == Prefs.HOLD_MODE_FIXED || (mode == Prefs.HOLD_MODE_AUTO && Build.VERSION.SDK_INT < 36)) {
            Log.i(TAG, "Hold using FixedLongPress fallback (mode=$mode api=${Build.VERSION.SDK_INT})")
            enterFallbackFixedWait()
            return
        }

        waitingForFixedRelease = false
        cursorOverlay?.setTrackerVisualMode(CursorOverlayView.TrackerVisualMode.HOLD_REALTIME)
        cursorOverlay?.setBadgeMode(CursorOverlayView.BadgeMode.HOLD)

        holdController?.startRealTimeHold(
            cursorX,
            cursorY,
            DEADZONE_DP * density,
            object : HoldGestureController.RealTimeHoldCallback {
                override fun onFallbackToFixedHold() {
                    if (cursorActive) enterFallbackFixedWait()
                }

                override fun onHoldEnded(cancelled: Boolean) {
                    cursorOverlay?.setTrackerVisualMode(CursorOverlayView.TrackerVisualMode.NORMAL)
                    cursorOverlay?.setBadgeMode(CursorOverlayView.BadgeMode.NONE)
                    scheduleAutoHideAfterLift()
                }
            },
        )
    }

    private fun enterFallbackFixedWait() {
        waitingForFixedRelease = true
        cursorOverlay?.setTrackerVisualMode(CursorOverlayView.TrackerVisualMode.HOLD_FALLBACK)
        cursorOverlay?.setBadgeMode(CursorOverlayView.BadgeMode.RELEASE)
    }

    private fun handleHoldMove(dx: Float, dy: Float, rawX: Float, rawY: Float) {
        if (waitingForFixedRelease) return
        val currentPrefs = prefs ?: return
        val next = CursorMath.computeScaledCursor(
            cursorX,
            cursorY,
            dx,
            dy,
            currentPrefs.speedMultiplier,
            screenW,
            screenH,
        )
        cursorX = next[0]
        cursorY = next[1]
        cursorOverlay?.setCursorPosition(cursorX, cursorY)
        holdController?.updateHoldTarget(cursorX, cursorY)
        if (holdController?.isDragUnlocked == true) {
            moveTrackerVisualTo(rawX, rawY)
        }
    }

    private fun handleHoldReleased(aborted: Boolean) {
        fingerDown = false
        syncTrackerWindowToVisual()
        if (waitingForFixedRelease) {
            waitingForFixedRelease = false
            cursorOverlay?.setTrackerVisualMode(CursorOverlayView.TrackerVisualMode.NORMAL)
            cursorOverlay?.setBadgeMode(CursorOverlayView.BadgeMode.NONE)
            val currentPrefs = prefs
            if (!aborted && cursorActive && currentPrefs != null) {
                val overlap = isCursorOverTracker()
                holdController?.dispatchFixedLongPress(
                    cursorX,
                    cursorY,
                    currentPrefs.fixedLongPressMs.toLong(),
                    onBeforeDispatch = { if (overlap) setTrackerTouchable(false) },
                    onAfterDispatch = {
                        if (overlap && cursorActive) setTrackerTouchable(true)
                        scheduleAutoHideAfterLift()
                    },
                )
            } else {
                scheduleAutoHideAfterLift()
            }
            return
        }

        if (holdController?.isHoldActive == true) {
            holdController?.releaseRealTimeHold()
        } else {
            cursorOverlay?.setTrackerVisualMode(CursorOverlayView.TrackerVisualMode.NORMAL)
            cursorOverlay?.setBadgeMode(CursorOverlayView.BadgeMode.NONE)
            scheduleAutoHideAfterLift()
        }
    }

    private fun checkTopEdgeDwell() {
        val currentPrefs = prefs ?: return
        if (!currentPrefs.isTopEdgeDwellEnabled || holdController?.isHoldActive == true || waitingForFixedRelease) {
            stopTopDwell()
            return
        }
        val thresholdPx = TOP_DWELL_THRESHOLD_DP * density
        val rearmPx = TOP_DWELL_REARM_DP * density

        if (!dwellArmed) {
            if (cursorY > rearmPx) dwellArmed = true
            return
        }

        if (cursorY <= thresholdPx) {
            if (!dwellTiming && SystemClock.uptimeMillis() >= dwellCooldownUntilMs) {
                dwellTiming = true
                dwellStartMs = SystemClock.uptimeMillis()
                mainHandler.removeCallbacks(dwellTickRunnable)
                mainHandler.post(dwellTickRunnable)
            }
        } else if (dwellTiming) {
            stopTopDwell()
        }
    }

    private fun stopTopDwell() {
        dwellTiming = false
        mainHandler.removeCallbacks(dwellTickRunnable)
        cursorOverlay?.setDwellProgress(0f)
    }

    private fun dismissCursor(reason: String) {
        if (!cursorActive && holdController?.isHoldActive != true) return
        Log.i(TAG, "Dismissed reason=$reason")
        cursorActive = false
        fingerDown = false
        waitingForFixedRelease = false
        cancelAutoHideTimer()
        stopTopDwell()
        if (holdController?.isHoldActive == true) {
            holdController?.cancelActiveHold()
        }
        trackerView?.let {
            it.resetState()
            it.visibility = View.GONE
        }
        cursorOverlay?.setCursorVisible(false)
        setTriggersTouchable(true)
    }

    private fun cancelAutoHideTimer() {
        mainHandler.removeCallbacks(autoHideRunnable)
    }

    private fun scheduleAutoHideAfterLift() {
        val currentPrefs = prefs ?: return
        mainHandler.removeCallbacks(autoHideRunnable)
        if (cursorActive && !fingerDown && holdController?.isHoldActive != true && !waitingForFixedRelease) {
            mainHandler.postDelayed(autoHideRunnable, currentPrefs.autoHideMs.toLong())
        }
    }

    private fun isCursorOverTracker(): Boolean {
        val lp = trackerParams ?: return false
        val view = trackerView ?: return false
        if (view.visibility != View.VISIBLE) return false
        return CursorMath.isPointInRect(
            cursorX,
            cursorY,
            lp.x.toFloat(),
            lp.y.toFloat(),
            (lp.x + lp.width).toFloat(),
            (lp.y + lp.height).toFloat(),
        )
    }

    private fun setTriggersTouchable(touchable: Boolean) {
        setFlagTouchable(leftTrigger, leftTriggerParams, touchable)
        setFlagTouchable(rightTrigger, rightTriggerParams, touchable)
    }

    private fun setTrackerTouchable(touchable: Boolean) {
        setFlagTouchable(trackerView, trackerParams, touchable)
    }

    private fun setFlagTouchable(view: View?, lp: WindowManager.LayoutParams?, touchable: Boolean) {
        if (view == null || lp == null) return
        val newFlags = if (touchable) {
            lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        } else {
            lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        if (newFlags != lp.flags) {
            lp.flags = newFlags
            safeUpdateLayout(view, lp)
        }
    }

    private fun safeUpdateLayout(view: View?, lp: WindowManager.LayoutParams) {
        val wm = windowManager ?: return
        if (view == null || !view.isAttachedToWindow) return
        try {
            wm.updateViewLayout(view, lp)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "updateViewLayout ignored: ${e.message}")
        }
    }

    private fun safeRemoveView(view: View?) {
        val wm = windowManager ?: return
        if (view == null || !view.isAttachedToWindow) return
        try {
            wm.removeViewImmediate(view)
        } catch (_: IllegalArgumentException) {
        }
    }

    private fun playHaptic(effectId: Int) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        try {
            vib.vibrate(VibrationEffect.createPredefined(effectId))
        } catch (_: RuntimeException) {
        }
    }

    private fun dp(dp: Float): Int = (dp * density).roundToInt()

    companion object {
        private const val TAG = "ReachCursor"
        private const val TRIGGER_WIDTH_DP = 22f
        private const val TRACKER_SIZE_DP = 76f
        private const val DEADZONE_DP = 6f
        private const val TOP_DWELL_THRESHOLD_DP = 3f
        private const val TOP_DWELL_REARM_DP = 16f
        private const val TOP_DWELL_COOLDOWN_MS = 1500L

        @Volatile
        var isRunning = false
    }
}
