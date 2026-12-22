package com.reachcursor;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

/**
 * Transparent 76 dp touch-catcher window for the tracker pad.
 * Visuals are rendered in CursorOverlayView (zero WindowManager IPC during drags);
 * this window is relocated only on summon and finger lift so taps/holds always land cleanly.
 */
public final class TrackerView extends View {

    public interface Listener {
        void onInteractionStart();
        void onInteractionCancelled();
        void onCursorMove(float dx, float dy, float rawX, float rawY);
        void onCursorMoveEnd();
        void onShortTap();
        void onHoldTriggered();
        void onHoldMove(float dx, float dy, float rawX, float rawY);
        void onHoldReleased(boolean aborted);
        void onOutsideTouch();
    }

    private static final int STATE_IDLE = 0;
    private static final int STATE_HOLDING_PENDING = 1;
    private static final int STATE_MOVING_CURSOR = 2;
    private static final int STATE_HOLD_ACTIVE = 3;

    private final Listener listener;
    private final float moveThresholdPx;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private int holdDelayMs = Prefs.DEFAULT_HOLD_DELAY_MS;
    private int state = STATE_IDLE;
    private int activePointerId = MotionEvent.INVALID_POINTER_ID;
    private float downRawX;
    private float downRawY;
    private float lastRawX;
    private float lastRawY;

    private final Runnable holdRunnable = new Runnable() {
        @Override
        public void run() {
            if (state == STATE_HOLDING_PENDING) {
                state = STATE_HOLD_ACTIVE;
                listener.onHoldTriggered();
            }
        }
    };

    public TrackerView(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        float density = context.getResources().getDisplayMetrics().density;
        this.moveThresholdPx = 10f * density;
        setWillNotDraw(true);
    }

    public void setHoldDelayMs(int holdDelayMs) {
        this.holdDelayMs = holdDelayMs;
    }

    public void resetState() {
        handler.removeCallbacks(holdRunnable);
        state = STATE_IDLE;
        activePointerId = MotionEvent.INVALID_POINTER_ID;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_OUTSIDE) {
            listener.onOutsideTouch();
            return false;
        }

        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                handler.removeCallbacks(holdRunnable);
                activePointerId = event.getPointerId(0);
                downRawX = event.getRawX(0);
                downRawY = event.getRawY(0);
                lastRawX = downRawX;
                lastRawY = downRawY;
                state = STATE_HOLDING_PENDING;
                listener.onInteractionStart();
                handler.postDelayed(holdRunnable, holdDelayMs);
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
                float dx = rawX - lastRawX;
                float dy = rawY - lastRawY;
                lastRawX = rawX;
                lastRawY = rawY;

                if (state == STATE_HOLDING_PENDING) {
                    float dist = CursorMath.distance(downRawX, downRawY, rawX, rawY);
                    if (dist > moveThresholdPx) {
                        handler.removeCallbacks(holdRunnable);
                        state = STATE_MOVING_CURSOR;
                        listener.onCursorMove(dx, dy, rawX, rawY);
                    }
                } else if (state == STATE_MOVING_CURSOR) {
                    listener.onCursorMove(dx, dy, rawX, rawY);
                } else if (state == STATE_HOLD_ACTIVE) {
                    listener.onHoldMove(dx, dy, rawX, rawY);
                }
                return true;
            }
            case MotionEvent.ACTION_POINTER_UP: {
                int idx = event.getActionIndex();
                if (event.getPointerId(idx) == activePointerId) {
                    finishTouch(false);
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                finishTouch(false);
                return true;
            }
            case MotionEvent.ACTION_CANCEL: {
                finishTouch(true);
                return true;
            }
            default:
                return super.onTouchEvent(event);
        }
    }

    private void finishTouch(boolean cancelled) {
        handler.removeCallbacks(holdRunnable);
        int prevState = state;
        state = STATE_IDLE;
        activePointerId = MotionEvent.INVALID_POINTER_ID;

        if (prevState == STATE_HOLDING_PENDING && !cancelled) {
            listener.onShortTap();
        } else if (prevState == STATE_HOLDING_PENDING) {
            listener.onInteractionCancelled();
        } else if (prevState == STATE_HOLD_ACTIVE) {
            listener.onHoldReleased(cancelled);
        } else if (prevState == STATE_MOVING_CURSOR) {
            listener.onCursorMoveEnd();
        }
    }
}
