package com.reachcursor

import android.content.Context
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

/**
 * Transparent system-wide edge trigger strip. Visual edge guide pills are scoped
 * exclusively to the ReachCursor app UI so third-party apps stay uncluttered.
 */
class TriggerView(
    context: Context,
    private val fromLeftEdge: Boolean,
    private val listener: Listener,
) : View(context) {

    interface Listener {
        fun onSummon(fromLeftEdge: Boolean, rawX: Float, rawY: Float)
        fun onSummonDrag(dx: Float, dy: Float, rawX: Float, rawY: Float)
        fun onSummonEnd()
    }

    private val density = context.resources.displayMetrics.density
    private val summonThresholdPx = 9f * density
    private val maxVerticalDriftPx = 28f * density

    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var downRawX = 0f
    private var downRawY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var summoned = false
    private var cancelled = false

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (width > 0 && height > 0) {
            systemGestureExclusionRects = listOf(Rect(0, 0, width, height))
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePointerId = event.getPointerId(0)
                downRawX = event.getRawX(0)
                downRawY = event.getRawY(0)
                lastRawX = downRawX
                lastRawY = downRawY
                summoned = false
                cancelled = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (activePointerId == MotionEvent.INVALID_POINTER_ID) return false
                val idx = event.findPointerIndex(activePointerId)
                if (idx < 0) return false
                val rawX = event.getRawX(idx)
                val rawY = event.getRawY(idx)
                if (!summoned && !cancelled) {
                    val inward = if (fromLeftEdge) rawX - downRawX else downRawX - rawX
                    val verticalDrift = abs(rawY - downRawY)
                    if (verticalDrift > maxVerticalDriftPx) {
                        cancelled = true
                    } else if (inward > summonThresholdPx) {
                        summoned = true
                        lastRawX = rawX
                        lastRawY = rawY
                        listener.onSummon(fromLeftEdge, rawX, rawY)
                    }
                } else if (summoned) {
                    val dx = rawX - lastRawX
                    val dy = rawY - lastRawY
                    lastRawX = rawX
                    lastRawY = rawY
                    listener.onSummonDrag(dx, dy, rawX, rawY)
                }
                return true
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) == activePointerId) {
                    finishGesture()
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                finishGesture()
                return true
            }
            else -> return super.onTouchEvent(event)
        }
    }

    private fun finishGesture() {
        val wasSummoned = summoned
        activePointerId = MotionEvent.INVALID_POINTER_ID
        summoned = false
        cancelled = false
        if (wasSummoned) {
            listener.onSummonEnd()
        }
    }
}
