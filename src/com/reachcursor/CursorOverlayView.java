package com.reachcursor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

public final class CursorOverlayView extends View {

    public static final int BADGE_NONE = 0;
    public static final int BADGE_HOLD = 1;
    public static final int BADGE_RELEASE = 2;

    private static final long TAP_FLASH_DURATION_MS = 220L;

    private final float density;
    private final Paint arrowFillPaint;
    private final Paint arrowStrokePaint;
    private final Paint ripplePaint;
    private final Paint holdHaloPaint;
    private final Paint badgeBgPaint;
    private final Paint badgeTextPaint;
    private final Paint dwellArcPaint;

    private final Path arrowPath = new Path();
    private final RectF badgeRect = new RectF();
    private final RectF dwellRect = new RectF();

    private boolean cursorVisible = false;
    private float cursorX;
    private float cursorY;
    private int badgeMode = BADGE_NONE;
    private long tapFlashStartMs = -1L;
    private float dwellProgress = 0f;

    public CursorOverlayView(Context context) {
        super(context);
        this.density = context.getResources().getDisplayMetrics().density;

        arrowFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        arrowFillPaint.setStyle(Paint.Style.FILL);
        arrowFillPaint.setColor(0xFFFFFFFF);

        arrowStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        arrowStrokePaint.setStyle(Paint.Style.STROKE);
        arrowStrokePaint.setStrokeWidth(2.2f * density);
        arrowStrokePaint.setStrokeJoin(Paint.Join.ROUND);
        arrowStrokePaint.setColor(0xFF0F141B);

        ripplePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        ripplePaint.setStyle(Paint.Style.STROKE);
        ripplePaint.setStrokeWidth(3f * density);
        ripplePaint.setColor(0xFF00BFA5);

        holdHaloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        holdHaloPaint.setStyle(Paint.Style.STROKE);
        holdHaloPaint.setStrokeWidth(3.5f * density);
        holdHaloPaint.setColor(0xEEFFB300);

        badgeBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        badgeBgPaint.setStyle(Paint.Style.FILL);
        badgeBgPaint.setColor(0xEEFFB300);

        badgeTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        badgeTextPaint.setColor(0xFF10151C);
        badgeTextPaint.setTextSize(11f * density);
        badgeTextPaint.setFakeBoldText(true);
        badgeTextPaint.setTextAlign(Paint.Align.CENTER);

        dwellArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dwellArcPaint.setStyle(Paint.Style.STROKE);
        dwellArcPaint.setStrokeWidth(3f * density);
        dwellArcPaint.setStrokeCap(Paint.Cap.ROUND);
        dwellArcPaint.setColor(0xFF00BFA5);
    }

    public void setCursorVisible(boolean visible) {
        if (this.cursorVisible != visible) {
            this.cursorVisible = visible;
            if (!visible) {
                badgeMode = BADGE_NONE;
                dwellProgress = 0f;
                tapFlashStartMs = -1L;
            }
            invalidate();
        }
    }

    public void setCursorPosition(float x, float y) {
        this.cursorX = x;
        this.cursorY = y;
        if (cursorVisible) {
            invalidate();
        }
    }

    public void setBadgeMode(int mode) {
        if (this.badgeMode != mode) {
            this.badgeMode = mode;
            invalidate();
        }
    }

    public void setDwellProgress(float progress) {
        float clamped = CursorMath.clamp(progress, 0f, 1f);
        if (Math.abs(this.dwellProgress - clamped) > 0.005f) {
            this.dwellProgress = clamped;
            invalidate();
        }
    }

    public void triggerTapFlash() {
        this.tapFlashStartMs = SystemClock.uptimeMillis();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!cursorVisible) {
            return;
        }

        // 1. Tap ripple flash
        if (tapFlashStartMs > 0L) {
            long elapsed = SystemClock.uptimeMillis() - tapFlashStartMs;
            if (elapsed < TAP_FLASH_DURATION_MS) {
                float t = elapsed / (float) TAP_FLASH_DURATION_MS;
                float r = (8f + 24f * t) * density;
                ripplePaint.setAlpha((int) (255 * (1f - t)));
                canvas.drawCircle(cursorX, cursorY, r, ripplePaint);
                postInvalidateOnAnimation();
            } else {
                tapFlashStartMs = -1L;
            }
        }

        // 2. Top-edge dwell progress arc
        if (dwellProgress > 0f) {
            float r = 18f * density;
            dwellRect.set(cursorX - r, cursorY - r, cursorX + r, cursorY + r);
            canvas.drawArc(dwellRect, -90f, 360f * dwellProgress, false, dwellArcPaint);
        }

        // 3. Amber HOLD / RELEASE halo & pill badge
        if (badgeMode != BADGE_NONE) {
            canvas.drawCircle(cursorX, cursorY, 16f * density, holdHaloPaint);
            String label = (badgeMode == BADGE_HOLD) ? "HOLD" : "RELEASE";
            float padH = 8f * density;
            float textW = badgeTextPaint.measureText(label);
            float pillW = textW + 2f * padH;
            float pillH = 20f * density;
            float left = CursorMath.clamp(cursorX - pillW / 2f, 4f * density, getWidth() - pillW - 4f * density);
            float top = cursorY - 38f * density;
            if (top < 4f * density) {
                top = cursorY + 26f * density;
            }
            badgeRect.set(left, top, left + pillW, top + pillH);
            canvas.drawRoundRect(badgeRect, pillH / 2f, pillH / 2f, badgeBgPaint);
            Paint.FontMetrics fm = badgeTextPaint.getFontMetrics();
            float textY = badgeRect.centerY() - (fm.ascent + fm.descent) / 2f;
            canvas.drawText(label, badgeRect.centerX(), textY, badgeTextPaint);
        }

        // 4. 56dp pointer arrow with sharp tip exactly at (cursorX, cursorY)
        float s = 24f * density;
        arrowPath.reset();
        arrowPath.moveTo(cursorX, cursorY);
        arrowPath.lineTo(cursorX + 0.72f * s, cursorY + 0.56f * s);
        arrowPath.lineTo(cursorX + 0.36f * s, cursorY + 0.62f * s);
        arrowPath.lineTo(cursorX + 0.50f * s, cursorY + 0.96f * s);
        arrowPath.lineTo(cursorX + 0.34f * s, cursorY + 1.03f * s);
        arrowPath.lineTo(cursorX + 0.20f * s, cursorY + 0.68f * s);
        arrowPath.lineTo(cursorX, cursorY + 0.88f * s);
        arrowPath.close();

        arrowFillPaint.setColor(badgeMode != BADGE_NONE ? 0xFFFFE082 : 0xFFFFFFFF);
        canvas.drawPath(arrowPath, arrowFillPaint);
        canvas.drawPath(arrowPath, arrowStrokePaint);
    }
}
