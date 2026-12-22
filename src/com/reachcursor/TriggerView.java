package com.reachcursor;

import android.content.Context;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.View;

import java.util.Collections;

/**
 * Transparent system-wide edge trigger strip. Visual edge guide pills are scoped
 * exclusively to the ReachCursor app UI (EdgeGuideView) so third-party apps stay uncluttered.
 */
public final class TriggerView extends View {

    public interface Listener {
        void onSummon(boolean fromLeftEdge, float rawX, float rawY);
        void onSummonDrag(float dx, float dy, float rawX, float rawY);
        void onSummonEnd();
    }

    private final boolean fromLeftEdge;
    private final Listener listener;
    private final float summonThresholdPx;
    private final float maxVerticalDriftPx;

    private int activePointerId = MotionEvent.INVALID_POINTER_ID;
    private float downRawX;
    private float downRawY;
    private float lastRawX;
    private float lastRawY;
    private boolean summoned;
    private boolean cancelled;

    public TriggerView(Context context, boolean fromLeftEdge, Listener listener) {
        super(context);
        this.fromLeftEdge = fromLeftEdge;
        this.listener = listener;
        float density = context.getResources().getDisplayMetrics().density;
        this.summonThresholdPx = 9f * density;
        this.maxVerticalDriftPx = 28f * density;
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        int w = getWidth();
        int h = getHeight();
        if (w > 0 && h > 0) {
            setSystemGestureExclusionRects(Collections.singletonList(new Rect(0, 0, w, h)));
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                activePointerId = event.getPointerId(0);
                downRawX = event.getRawX(0);
                downRawY = event.getRawY(0);
                lastRawX = downRawX;
                lastRawY = downRawY;
                summoned = false;
                cancelled = false;
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (activePointerId == MotionEvent.INVALID_POINTER_ID) {
                    return false;
                }
                int idx = event.findPointerIndex(activePointerId);
                if (idx < 0) {
                    return false;
                }
                float rawX = event.getRawX(idx);
                float rawY = event.getRawY(idx);
                if (!summoned && !cancelled) {
                    float inward = fromLeftEdge ? (rawX - downRawX) : (downRawX - rawX);
                    float verticalDrift = Math.abs(rawY - downRawY);
                    if (verticalDrift > maxVerticalDriftPx) {
                        cancelled = true;
                    } else if (inward > summonThresholdPx) {
                        summoned = true;
                        lastRawX = rawX;
                        lastRawY = rawY;
                        listener.onSummon(fromLeftEdge, rawX, rawY);
                    }
                } else if (summoned) {
                    float dx = rawX - lastRawX;
                    float dy = rawY - lastRawY;
                    lastRawX = rawX;
                    lastRawY = rawY;
                    listener.onSummonDrag(dx, dy, rawX, rawY);
                }
                return true;
            }
            case MotionEvent.ACTION_POINTER_UP: {
                int pointerIndex = event.getActionIndex();
                int pointerId = event.getPointerId(pointerIndex);
                if (pointerId == activePointerId) {
                    finishGesture();
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                finishGesture();
                return true;
            }
            default:
                return super.onTouchEvent(event);
        }
    }

    private void finishGesture() {
        boolean wasSummoned = summoned;
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        summoned = false;
        cancelled = false;
        if (wasSummoned) {
            listener.onSummonEnd();
        }
    }
}
