package com.reachcursor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * Custom Material 3 pill toggle switch (50x30 dp track, 24 dp checkmark thumb when checked,
 * outlined surfaceContainerHighest track + 16 dp outline thumb when unchecked).
 */
public final class M3SwitchView extends View {

    public interface OnCheckedChangeListener {
        void onCheckedChanged(boolean checked);
    }

    private final float density;
    private MaterialYouTheme theme;
    private boolean checked;
    private OnCheckedChangeListener listener;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint checkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF trackRect = new RectF();
    private final Path checkPath = new Path();

    public M3SwitchView(Context context, MaterialYouTheme theme, boolean initialChecked) {
        super(context);
        this.density = context.getResources().getDisplayMetrics().density;
        this.theme = theme;
        this.checked = initialChecked;

        trackPaint.setStyle(Paint.Style.FILL);
        trackBorderPaint.setStyle(Paint.Style.STROKE);
        trackBorderPaint.setStrokeWidth(2f * density);
        thumbPaint.setStyle(Paint.Style.FILL);

        checkPaint.setStyle(Paint.Style.STROKE);
        checkPaint.setStrokeWidth(2.4f * density);
        checkPaint.setStrokeCap(Paint.Cap.ROUND);
        checkPaint.setStrokeJoin(Paint.Join.ROUND);

        setClickable(true);
        setOnClickListener(v -> toggle());
    }

    public void setOnCheckedChangeListener(OnCheckedChangeListener listener) {
        this.listener = listener;
    }

    public boolean isChecked() {
        return checked;
    }

    public void setChecked(boolean checked) {
        if (this.checked != checked) {
            this.checked = checked;
            invalidate();
        }
    }

    public void toggle() {
        checked = !checked;
        invalidate();
        if (listener != null) {
            listener.onCheckedChanged(checked);
        }
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.Switch");
        info.setCheckable(true);
        info.setChecked(checked);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(Math.round(52f * density), Math.round(32f * density));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float r = h / 2f;

        if (checked) {
            trackPaint.setColor(theme.primary);
            trackRect.set(0f, 0f, w, h);
            canvas.drawRoundRect(trackRect, r, r, trackPaint);

            float thumbR = 12f * density;
            float cx = w - 4f * density - thumbR;
            float cy = h / 2f;
            thumbPaint.setColor(theme.onPrimary);
            canvas.drawCircle(cx, cy, thumbR, thumbPaint);

            checkPaint.setColor(theme.primary);
            checkPath.reset();
            checkPath.moveTo(cx - 4.5f * density, cy + 0.2f * density);
            checkPath.lineTo(cx - 1.2f * density, cy + 3.4f * density);
            checkPath.lineTo(cx + 4.8f * density, cy - 3.2f * density);
            canvas.drawPath(checkPath, checkPaint);
        } else {
            float inset = 1f * density;
            trackPaint.setColor(theme.surfaceContainerHighest);
            trackBorderPaint.setColor(theme.outline);
            trackRect.set(inset, inset, w - inset, h - inset);
            canvas.drawRoundRect(trackRect, r, r, trackPaint);
            canvas.drawRoundRect(trackRect, r, r, trackBorderPaint);

            float thumbR = 8f * density;
            float cx = 8f * density + thumbR;
            float cy = h / 2f;
            thumbPaint.setColor(theme.outline);
            canvas.drawCircle(cx, cy, thumbR, thumbPaint);
        }
    }
}
