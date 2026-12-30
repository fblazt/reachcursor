package com.reachcursor

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View

/**
 * Transparent 76 dp touch-catcher window for the tracker pad.
 * Visuals are rendered in CursorOverlayView (zero WindowManager IPC during drags);
 * this window is relocated only on summon and finger lift so taps/holds always land cleanly.
 */
class TrackerView(
    context: Context,
    private val listener: Listener,
) : View(context) {

    interface Listener {
        fun onInteractionStart()
        fun onInteractionCancelled()
        fun onCursorMove(dx: Float, dy: Float, rawX: Float, rawY: Float)
        fun onCursorMoveEnd()
        fun onShortTap()
        fun onHoldTriggered()
        fun onHoldMove(dx: Float, dy: Float, rawX: Float, rawY: Float)
        fun onHoldReleased(aborted: Boolean)
        fun onOutsideTouch()
    }

    private enum class TouchState {
        IDLE,
        HOLDING_PENDING,
        MOVING_CURSOR,
        HOLD_ACTIVE,
    }

    private val moveThresholdPx = 10f * context.resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())

    private var holdDelayMs = Prefs.DEFAULT_HOLD_DELAY_MS
    private var state = TouchState.IDLE
    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var downRawX = 0f
    private var downRawY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f

    private val holdRunnable = Runnable {
        if (state == TouchState.HOLDING_PENDING) {
            state = TouchState.HOLD_ACTIVE
            listener.onHoldTriggered()
        }
    }

    init {
        setWillNotDraw(true)
    }

    fun setHoldDelayMs(holdDelayMs: Int) {
        this.holdDelayMs = holdDelayMs
    }

    fun resetState() {
        handler.removeCallbacks(holdRunnable)
        state = TouchState.IDLE
        activePointerId = MotionEvent.INVALID_POINTER_ID
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_OUTSIDE) {
            listener.onOutsideTouch()
            return false
        }

        when (action) {
            MotionEvent.ACTION_DOWN -> {
                handler.removeCallbacks(holdRunnable)
                activePointerId = event.getPointerId(0)
                downRawX = event.getRawX(0)
                downRawY = event.getRawY(0)
                lastRawX = downRawX
                lastRawY = downRawY
                state = TouchState.HOLDING_PENDING
                listener.onInteractionStart()
                handler.postDelayed(holdRunnable, holdDelayMs.toLong())
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (activePointerId == MotionEvent.INVALID_POINTER_ID) return false
                val idx = event.findPointerIndex(activePointerId)
                if (idx < 0) return false
                val rawX = event.getRawX(idx)
                val rawY = event.getRawY(idx)
                val dx = rawX - lastRawX
                val dy = rawY - lastRawY
                lastRawX = rawX
                lastRawY = rawY

                when (state) {
                    TouchState.HOLDING_PENDING -> {
                        if (CursorMath.distance(downRawX, downRawY, rawX, rawY) > moveThresholdPx) {
                            handler.removeCallbacks(holdRunnable)
                            state = TouchState.MOVING_CURSOR
                            listener.onCursorMove(dx, dy, rawX, rawY)
                        }
                    }
                    TouchState.MOVING_CURSOR -> listener.onCursorMove(dx, dy, rawX, rawY)
                    TouchState.HOLD_ACTIVE -> listener.onHoldMove(dx, dy, rawX, rawY)
                    TouchState.IDLE -> Unit
                }
                return true
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) == activePointerId) {
                    finishTouch(cancelled = false)
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                finishTouch(cancelled = false)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                finishTouch(cancelled = true)
                return true
            }
            else -> return super.onTouchEvent(event)
        }
    }

    private fun finishTouch(cancelled: Boolean) {
        handler.removeCallbacks(holdRunnable)
        val prevState = state
        state = TouchState.IDLE
        activePointerId = MotionEvent.INVALID_POINTER_ID

        when {
            prevState == TouchState.HOLDING_PENDING && !cancelled -> listener.onShortTap()
            prevState == TouchState.HOLDING_PENDING -> listener.onInteractionCancelled()
            prevState == TouchState.HOLD_ACTIVE -> listener.onHoldReleased(cancelled)
            prevState == TouchState.MOVING_CURSOR -> listener.onCursorMoveEnd()
        }
    }
}
