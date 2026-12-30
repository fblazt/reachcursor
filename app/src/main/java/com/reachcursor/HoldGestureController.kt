package com.reachcursor

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import kotlin.math.abs
import kotlin.math.roundToInt

class HoldGestureController(private val service: AccessibilityService) {

    interface RealTimeHoldCallback {
        fun onFallbackToFixedHold()
        fun onHoldEnded(cancelled: Boolean)
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    private var isDispatchingGesture = false
    private var ignoreOutsideUntilUptimeMs = 0L

    var isHoldActive = false
        private set
    var isDragUnlocked = false
        private set

    private var pendingRelease = false
    private var segmentIndex = 0
    private var anchorX = 0f
    private var anchorY = 0f
    private var lastSentX = 0f
    private var lastSentY = 0f
    private var targetX = 0f
    private var targetY = 0f
    private var deadzonePx = 0f
    private var holdStartUptimeMs = 0L
    private var activeStroke: GestureDescription.StrokeDescription? = null
    private var activeHoldCallback: RealTimeHoldCallback? = null

    private val safetyCapRunnable = Runnable {
        if (isHoldActive) {
            Log.w(TAG, "RealTimeHold reached 25s safety cap; releasing")
            releaseRealTimeHold()
        }
    }

    fun shouldIgnoreOutsideTouch(): Boolean =
        isDispatchingGesture || isHoldActive || SystemClock.uptimeMillis() < ignoreOutsideUntilUptimeMs

    fun dispatchTap(
        x: Float,
        y: Float,
        onBeforeDispatch: (() -> Unit)?,
        onAfterDispatch: (() -> Unit)?,
    ) {
        dispatchSingleStroke(x, y, TAP_DURATION_MS, "Tap", onBeforeDispatch, onAfterDispatch)
    }

    fun dispatchFixedLongPress(
        x: Float,
        y: Float,
        durationMs: Long,
        onBeforeDispatch: (() -> Unit)?,
        onAfterDispatch: (() -> Unit)?,
    ) {
        dispatchSingleStroke(x, y, durationMs, "FixedLongPress", onBeforeDispatch, onAfterDispatch)
    }

    private fun dispatchSingleStroke(
        x: Float,
        y: Float,
        durationMs: Long,
        label: String,
        onBeforeDispatch: (() -> Unit)?,
        onAfterDispatch: (() -> Unit)?,
    ) {
        isDispatchingGesture = true
        ignoreOutsideUntilUptimeMs = SystemClock.uptimeMillis() + durationMs + OUTSIDE_GRACE_MS
        onBeforeDispatch?.invoke()

        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs, false)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        Log.i(TAG, "$label dispatched at (${x.roundToInt()},${y.roundToInt()}) dur=${durationMs}ms")
        val accepted = service.dispatchGesture(
            gesture,
            object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    finishSingleStroke("$label completed", onAfterDispatch)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    finishSingleStroke("$label cancelled", onAfterDispatch)
                }
            },
            mainHandler,
        )
        if (!accepted) {
            finishSingleStroke("$label rejected", onAfterDispatch)
        }
    }

    private fun finishSingleStroke(logMsg: String, onAfterDispatch: (() -> Unit)?) {
        Log.i(TAG, logMsg)
        isDispatchingGesture = false
        ignoreOutsideUntilUptimeMs = SystemClock.uptimeMillis() + OUTSIDE_GRACE_MS
        onAfterDispatch?.invoke()
    }

    fun startRealTimeHold(
        startX: Float,
        startY: Float,
        deadzonePx: Float,
        callback: RealTimeHoldCallback,
    ) {
        cancelActiveHold()

        isHoldActive = true
        pendingRelease = false
        isDragUnlocked = false
        segmentIndex = 1
        anchorX = startX
        anchorY = startY
        lastSentX = startX
        lastSentY = startY
        targetX = startX
        targetY = startY
        this.deadzonePx = deadzonePx
        holdStartUptimeMs = SystemClock.uptimeMillis()
        activeHoldCallback = callback
        isDispatchingGesture = true

        val path = Path().apply { moveTo(startX, startY) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, INITIAL_HOLD_SEGMENT_MS, true)
        activeStroke = stroke
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        mainHandler.removeCallbacks(safetyCapRunnable)
        mainHandler.postDelayed(safetyCapRunnable, MAX_HOLD_DURATION_MS)

        Log.i(TAG, "RealTimeHold started at (${startX.roundToInt()},${startY.roundToInt()})")
        if (!service.dispatchGesture(gesture, createSegmentCallback(), mainHandler)) {
            Log.w(TAG, "RealTimeHold initial dispatch rejected; falling back to fixed long press")
            handleSegmentCancelled()
        }
    }

    fun updateHoldTarget(x: Float, y: Float) {
        targetX = x
        targetY = y
        if (!isDragUnlocked && !CursorMath.isInsideDeadzone(anchorX, anchorY, x, y, deadzonePx)) {
            isDragUnlocked = true
        }
    }

    fun releaseRealTimeHold() {
        if (isHoldActive) {
            pendingRelease = true
        }
    }

    fun cancelActiveHold() {
        if (!isHoldActive) return
        pendingRelease = true
        mainHandler.removeCallbacks(safetyCapRunnable)
    }

    private fun createSegmentCallback() = object : AccessibilityService.GestureResultCallback() {
        override fun onCompleted(gestureDescription: GestureDescription?) {
            handleSegmentCompleted()
        }

        override fun onCancelled(gestureDescription: GestureDescription?) {
            handleSegmentCancelled()
        }
    }

    private fun handleSegmentCompleted() {
        val currentStroke = activeStroke
        if (!isHoldActive || currentStroke == null) return

        if (!isDragUnlocked && !CursorMath.isInsideDeadzone(anchorX, anchorY, targetX, targetY, deadzonePx)) {
            isDragUnlocked = true
        }

        val nextX = if (isDragUnlocked) targetX else lastSentX
        val nextY = if (isDragUnlocked) targetY else lastSentY
        val moved = abs(nextX - lastSentX) > 0.5f || abs(nextY - lastSentY) > 0.5f

        val path = Path().apply {
            moveTo(lastSentX, lastSentY)
            if (moved) lineTo(nextX, nextY)
        }

        val shouldFinish = pendingRelease ||
            (SystemClock.uptimeMillis() - holdStartUptimeMs) >= MAX_HOLD_DURATION_MS

        if (shouldFinish) {
            val endStroke = currentStroke.continueStroke(path, 0L, FINAL_RELEASE_SEGMENT_MS, false)
            val endGesture = GestureDescription.Builder().addStroke(endStroke).build()
            lastSentX = nextX
            lastSentY = nextY
            activeStroke = null
            mainHandler.removeCallbacks(safetyCapRunnable)

            Log.i(TAG, "RealTimeHold finishing stroke at (${nextX.roundToInt()},${nextY.roundToInt()}) segments=$segmentIndex")
            val accepted = service.dispatchGesture(
                endGesture,
                object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        completeHoldLifecycle(cancelled = false)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        completeHoldLifecycle(cancelled = true)
                    }
                },
                mainHandler,
            )
            if (!accepted) {
                completeHoldLifecycle(cancelled = true)
            }
            return
        }

        val duration = if (isDragUnlocked && moved) DRAG_SEGMENT_MS else STATIONARY_SEGMENT_MS
        val continued = currentStroke.continueStroke(path, 0L, duration, true)
        activeStroke = continued
        lastSentX = nextX
        lastSentY = nextY
        segmentIndex++

        val nextGesture = GestureDescription.Builder().addStroke(continued).build()
        if (!service.dispatchGesture(nextGesture, createSegmentCallback(), mainHandler)) {
            handleSegmentCancelled()
        }
    }

    private fun handleSegmentCancelled() {
        mainHandler.removeCallbacks(safetyCapRunnable)
        val fallback = segmentIndex == 1 && !pendingRelease
        val cb = activeHoldCallback

        resetHoldState()

        if (fallback) {
            Log.i(TAG, "RealTimeHold cancelled on 1st segment -> auto-fallback to FixedLongPress")
            cb?.onFallbackToFixedHold()
        } else {
            Log.i(TAG, "RealTimeHold cancelled on segment $segmentIndex -> reset to Idle")
            cb?.onHoldEnded(cancelled = true)
        }
    }

    private fun completeHoldLifecycle(cancelled: Boolean) {
        val cb = activeHoldCallback
        resetHoldState()
        Log.i(TAG, "RealTimeHold ended cancelled=$cancelled")
        cb?.onHoldEnded(cancelled)
    }

    private fun resetHoldState() {
        isHoldActive = false
        pendingRelease = false
        isDragUnlocked = false
        activeStroke = null
        activeHoldCallback = null
        isDispatchingGesture = false
        ignoreOutsideUntilUptimeMs = SystemClock.uptimeMillis() + OUTSIDE_GRACE_MS
    }

    private companion object {
        const val TAG = "ReachCursor"
        const val TAP_DURATION_MS = 50L
        const val INITIAL_HOLD_SEGMENT_MS = 40L
        const val STATIONARY_SEGMENT_MS = 40L
        const val DRAG_SEGMENT_MS = 24L
        const val FINAL_RELEASE_SEGMENT_MS = 20L
        const val MAX_HOLD_DURATION_MS = 25_000L
        const val OUTSIDE_GRACE_MS = 80L
    }
}
