package com.reachcursor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/**
 * Custom Material 3 Expressive slider with thick 12 dp active/inactive tracks,
 * vertical 4x24 dp pill thumb handle, and end stop indicator dot.
 */
public final class M3SliderView extends View {

    public interface OnValueChangeListener {
        void onValueChanged(int value, boolean fromUser);
    }

    private final float density;
    private final MaterialYouTheme theme;
    private final int min;
    private final int max;
    private int value;
    private boolean dragging = false;
    private OnValueChangeListener listener;

    private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inactivePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stopDotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public M3SliderView(Context context, MaterialYouTheme theme, int min, int max, int initialValue) {
        super(context);
        this.density = context.getResources().getDisplayMetrics().density;
        this.theme = theme;
        this.min = min;
        this.max = Math.max(min + 1, max);
        this.value = CursorMath.clampInt(initialValue, this.min, this.max);

        activePaint.setColor(theme.primary);
        inactivePaint.setColor(theme.surfaceContainerHighest);
        handlePaint.setColor(theme.primary);
        stopDotPaint.setColor(MaterialYouTheme.withAlpha(theme.primary, 165));
    }

    public void setOnValueChangeListener(OnValueChangeListener listener) {
        this.listener = listener;
    }

    public void setValue(int newValue) {
        int clamped = CursorMath.clampInt(newValue, min, max);
        if (clamped != value) {
            value = clamped;
            invalidate();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(w, Math.round(44f * density));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float cy = h / 2f;
        float trackH = 12f * density;
        float trackR = trackH / 2f;
        float handleW = (dragging ? 5.5f : 4f) * density;
        float handleH = (dragging ? 26f : 24f) * density;
        float gap = 5f * density;
        float padH = 4f * density;

        float usableW = Math.max(1f, w - 2f * padH);
        float frac = (value - min) / (float) (max - min);
        float handleX = padH + frac * usableW;

        // Active track (left of handle)
        float actRight = handleX - handleW / 2f - gap;
        if (actRight > padH + 2f * density) {
            rect.set(padH, cy - trackR, actRight, cy + trackR);
            canvas.drawRoundRect(rect, trackR, trackR, activePaint);
        }

        // Inactive track (right of handle)
        float inactLeft = handleX + handleW / 2f + gap;
        float inactRight = w - padH;
        if (inactRight > inactLeft + 2f * density) {
            rect.set(inactLeft, cy - trackR, inactRight, cy + trackR);
            canvas.drawRoundRect(rect, trackR, trackR, inactivePaint);
            // End stop indicator dot
            canvas.drawCircle(inactRight - 6f * density, cy, 2f * density, stopDotPaint);
        }

        // Vertical pill handle
        rect.set(handleX - handleW / 2f, cy - handleH / 2f, handleX + handleW / 2f, cy + handleH / 2f);
        canvas.drawRoundRect(rect, handleW / 2f, handleW / 2f, handlePaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            if (!dragging) {
                dragging = true;
                invalidate();
            }
            if (getParent() != null) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            updateFromTouchX(event.getX());
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (dragging) {
                dragging = false;
                invalidate();
            }
            return true;
        }
        return super.onTouchEvent(event);
    }

    private void updateFromTouchX(float x) {
        float padH = 4f * density;
        float usableW = Math.max(1f, getWidth() - 2f * padH);
        float frac = CursorMath.clamp((x - padH) / usableW, 0f, 1f);
        int next = min + Math.round(frac * (max - min));
        if (next != value) {
            value = next;
            invalidate();
            if (listener != null) {
                listener.onValueChanged(value, true);
            }
        }
    }
}
