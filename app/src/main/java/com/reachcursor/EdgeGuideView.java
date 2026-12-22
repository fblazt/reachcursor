package com.reachcursor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * In-app-only edge zone preview overlay rendered inside MainActivity.
 * Shows subtle translucent Material You edge pills matching the exact live trigger bounds
 * without cluttering third-party apps.
 */
public final class EdgeGuideView extends View {

    private final float density;
    private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private boolean visibleGuides = true;
    private boolean leftEnabled = true;
    private boolean rightEnabled = true;
    private int bottomOffsetDp = Prefs.DEFAULT_BOTTOM_OFFSET_DP;
    private int triggerHeightDp = Prefs.DEFAULT_TRIGGER_HEIGHT_DP;
    private boolean emphasized = false;

    public EdgeGuideView(Context context, MaterialYouTheme theme) {
        super(context);
        this.density = context.getResources().getDisplayMetrics().density;
        pillPaint.setStyle(Paint.Style.FILL);
        applyTheme(theme);
    }

    public void applyTheme(MaterialYouTheme theme) {
        int alpha = emphasized ? 220 : 120;
        pillPaint.setColor(MaterialYouTheme.withAlpha(theme.primary, alpha));
        invalidate();
    }

    public void updateFromPrefs(Prefs prefs, boolean emphasized, MaterialYouTheme theme) {
        this.visibleGuides = prefs.isEdgeHintEnabled();
        this.leftEnabled = prefs.isLeftEdgeEnabled();
        this.rightEnabled = prefs.isRightEdgeEnabled();
        this.bottomOffsetDp = prefs.getBottomOffsetDp();
        this.triggerHeightDp = prefs.getTriggerHeightDp();
        this.emphasized = emphasized;
        applyTheme(theme);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!visibleGuides || getHeight() <= 0 || getWidth() <= 0) {
            return;
        }
        int triggerH = Math.round(triggerHeightDp * density);
        int bottomOffsetPx = Math.round(bottomOffsetDp * density);
        int[] bounds = CursorMath.computeTriggerBounds(getHeight(), triggerH, bottomOffsetPx);

        float marginV = Math.min(4f * density, bounds[1] * 0.1f);
        float top = bounds[0] + marginV;
        float bottom = bounds[0] + bounds[1] - marginV;
        float pillW = (emphasized ? 5f : 4f) * density;
        float r = pillW / 2f;

        if (leftEnabled) {
            rect.set(0f, top, pillW, bottom);
            canvas.drawRoundRect(rect, r, r, pillPaint);
        }
        if (rightEnabled) {
            rect.set(getWidth() - pillW, top, getWidth(), bottom);
            canvas.drawRoundRect(rect, r, r, pillPaint);
        }
    }
}
