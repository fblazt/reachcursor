package com.reachcursor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

public final class TrackerView extends View {

    public static final int VISUAL_NORMAL = 0;
    public static final int VISUAL_HOLD_REALTIME = 1;
    public static final int VISUAL_HOLD_FALLBACK = 2;

    public interface Listener {
        void onInteractionStart();
        void onCursorMove(float dx, float dy);
        void onCursorMoveEnd();
        void onShortTap();
        void onHoldTriggered();
        void onHoldMove(float dx, float dy);
        void onHoldReleased(boolean aborted);
        void onOutsideTouch();
    }

    private static final int STATE_IDLE = 0;
    private static final int STATE_HOLDING_PENDING = 1;
    private static final int STATE_MOVING_CURSOR = 2;
    private static final int STATE_HOLD_ACTIVE = 3;

    private final Listener listener;
    private final float density;
    private final float moveThresholdPx;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Paint fillPaint;
    private final Paint strokePaint;
    private final Paint centerDotPaint;

    private int holdDelayMs = Prefs.DEFAULT_HOLD_DELAY_MS;
    private int visualMode = VISUAL_NORMAL;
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
        this.density = context.getResources().getDisplayMetrics().density;
        this.moveThresholdPx = 10f * density;

        this.fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        this.fillPaint.setStyle(Paint.Style.FILL);
        this.fillPaint.setColor(0x66121822);

        this.strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        this.strokePaint.setStyle(Paint.Style.STROKE);
        this.strokePaint.setStrokeWidth(2.5f * density);
        this.strokePaint.setColor(0xCC00BFA5);

        this.centerDotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        this.centerDotPaint.setStyle(Paint.Style.FILL);
        this.centerDotPaint.setColor(0x9900BFA5);
    }

    public void setHoldDelayMs(int holdDelayMs) {
        this.holdDelayMs = holdDelayMs;
    }

    public void setVisualMode(int mode) {
        if (this.visualMode != mode) {
            this.visualMode = mode;
            if (mode == VISUAL_NORMAL) {
                strokePaint.setColor(0xCC00BFA5);
                centerDotPaint.setColor(0x9900BFA5);
            } else {
                strokePaint.setColor(0xEEFFB300);
                centerDotPaint.setColor(0xCCFFB300);
            }
            invalidate();
        }
    }

    public void resetState() {
        handler.removeCallbacks(holdRunnable);
        state = STATE_IDLE;
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        setVisualMode(VISUAL_NORMAL);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = Math.min(cx, cy) - 2f * density;
        if (radius <= 0f) {
            return;
        }
        canvas.drawCircle(cx, cy, radius, fillPaint);
        canvas.drawCircle(cx, cy, radius, strokePaint);
        canvas.drawCircle(cx, cy, 4f * density, centerDotPaint);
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
                        listener.onCursorMove(dx, dy);
                    }
                } else if (state == STATE_MOVING_CURSOR) {
                    listener.onCursorMove(dx, dy);
                } else if (state == STATE_HOLD_ACTIVE) {
                    listener.onHoldMove(dx, dy);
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
        } else if (prevState == STATE_HOLD_ACTIVE) {
            listener.onHoldReleased(cancelled);
        } else if (prevState == STATE_MOVING_CURSOR) {
            listener.onCursorMoveEnd();
        }
    }
}
