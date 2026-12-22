package com.reachcursor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/**
 * Full-screen non-touchable overlay rendering the whisper-soft translucent
 * Material You touch-dot pointer, tap ripple, warm amber HOLD/RELEASE state,
 * and top-edge dwell progress arc.
 */
public final class CursorOverlayView extends View {

    public static final int BADGE_NONE = 0;
    public static final int BADGE_HOLD = 1;
    public static final int BADGE_RELEASE = 2;

    private static final long TAP_FLASH_DURATION_MS = 220L;

    private final float density;
    private MaterialYouTheme theme;

    private final Paint orbFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint orbRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint coreDotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ripplePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint holdHaloFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint holdHaloStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgeBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgeTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dwellTrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dwellArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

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

        orbFillPaint.setStyle(Paint.Style.FILL);
        orbRingPaint.setStyle(Paint.Style.STROKE);
        orbRingPaint.setStrokeWidth(1.5f * density);

        coreDotPaint.setStyle(Paint.Style.FILL);

        ripplePaint.setStyle(Paint.Style.STROKE);
        ripplePaint.setStrokeWidth(1.5f * density);

        holdHaloFillPaint.setStyle(Paint.Style.FILL);
        holdHaloStrokePaint.setStyle(Paint.Style.STROKE);
        holdHaloStrokePaint.setStrokeWidth(1.5f * density);

        badgeBgPaint.setStyle(Paint.Style.FILL);

        badgeTextPaint.setTextSize(11f * density);
        badgeTextPaint.setFakeBoldText(true);
        badgeTextPaint.setTextAlign(Paint.Align.CENTER);

        dwellTrackPaint.setStyle(Paint.Style.STROKE);
        dwellTrackPaint.setStrokeWidth(2.5f * density);

        dwellArcPaint.setStyle(Paint.Style.STROKE);
        dwellArcPaint.setStrokeWidth(2.5f * density);
        dwellArcPaint.setStrokeCap(Paint.Cap.ROUND);

        applyTheme(MaterialYouTheme.from(context));
    }

    public void applyTheme(MaterialYouTheme newTheme) {
        this.theme = newTheme;
        badgeBgPaint.setColor(theme.tertiaryContainer);
        badgeTextPaint.setColor(theme.onTertiaryContainer);
        dwellTrackPaint.setColor(MaterialYouTheme.withAlpha(theme.surfaceContainerHighest, 155));
        dwellArcPaint.setColor(theme.primary);
        holdHaloFillPaint.setColor(MaterialYouTheme.withAlpha(theme.tertiary, 26));
        holdHaloStrokePaint.setColor(MaterialYouTheme.withAlpha(theme.tertiary, 115));
        invalidate();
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
        if (!cursorVisible || theme == null) {
            return;
        }

        boolean isHolding = (badgeMode != BADGE_NONE);
        int accent = isHolding ? theme.tertiary : theme.primary;

        // 1. Concentric tap ripple
        if (tapFlashStartMs > 0L) {
            long elapsed = SystemClock.uptimeMillis() - tapFlashStartMs;
            if (elapsed < TAP_FLASH_DURATION_MS) {
                float t = elapsed / (float) TAP_FLASH_DURATION_MS;
                float r = (13f + 16f * t) * density;
                ripplePaint.setColor(MaterialYouTheme.withAlpha(theme.primary, (int) (130 * (1f - t))));
                canvas.drawCircle(cursorX, cursorY, r, ripplePaint);
                postInvalidateOnAnimation();
            } else {
                tapFlashStartMs = -1L;
            }
        }

        // 2. Top-edge dwell progress ring
        if (dwellProgress > 0f) {
            float r = 21f * density;
            dwellRect.set(cursorX - r, cursorY - r, cursorX + r, cursorY + r);
            canvas.drawCircle(cursorX, cursorY, r, dwellTrackPaint);
            canvas.drawArc(dwellRect, -90f, 360f * dwellProgress, false, dwellArcPaint);
        }

        // 3. Soft translucent amber outer halo & borderless tonal HOLD / RELEASE pill
        if (isHolding) {
            float haloR = 21f * density;
            canvas.drawCircle(cursorX, cursorY, haloR, holdHaloFillPaint);
            canvas.drawCircle(cursorX, cursorY, haloR, holdHaloStrokePaint);

            String label = (badgeMode == BADGE_HOLD) ? "HOLD" : "RELEASE";
            float padH = 10f * density;
            float textW = badgeTextPaint.measureText(label);
            float pillW = textW + 2f * padH;
            float pillH = 22f * density;

            float left = cursorX + 28f * density;
            if (left + pillW > getWidth() - 6f * density) {
                left = cursorX - 28f * density - pillW;
            }
            left = CursorMath.clamp(left, 6f * density, Math.max(6f * density, getWidth() - pillW - 6f * density));
            float top = CursorMath.clamp(
                    cursorY - pillH / 2f,
                    6f * density,
                    Math.max(6f * density, getHeight() - pillH - 6f * density));

            badgeRect.set(left, top, left + pillW, top + pillH);
            canvas.drawRoundRect(badgeRect, pillH / 2f, pillH / 2f, badgeBgPaint);
            Paint.FontMetrics fm = badgeTextPaint.getFontMetrics();
            float textY = badgeRect.centerY() - (fm.ascent + fm.descent) / 2f;
            canvas.drawText(label, badgeRect.centerX(), textY, badgeTextPaint);
        }

        // 4. Whisper-soft translucent Material You touch-dot pointer centered at (cursorX, cursorY)
        float orbR = 13f * density;
        int centerAlpha = isHolding ? 66 : 56;
        int midAlpha = isHolding ? 30 : 26;
        RadialGradient grad = new RadialGradient(
                cursorX,
                cursorY,
                orbR,
                new int[] {
                    MaterialYouTheme.withAlpha(accent, centerAlpha),
                    MaterialYouTheme.withAlpha(accent, midAlpha),
                    MaterialYouTheme.withAlpha(accent, 0)
                },
                new float[] {0f, 0.72f, 1f},
                Shader.TileMode.CLAMP);
        orbFillPaint.setShader(grad);
        canvas.drawCircle(cursorX, cursorY, orbR, orbFillPaint);

        orbRingPaint.setColor(MaterialYouTheme.withAlpha(accent, isHolding ? 174 : 134));
        canvas.drawCircle(cursorX, cursorY, orbR, orbRingPaint);

        float coreR = (isHolding ? 3.5f : 3.0f) * density;
        coreDotPaint.setColor(MaterialYouTheme.withAlpha(accent, isHolding ? 242 : 230));
        canvas.drawCircle(cursorX, cursorY, coreR, coreDotPaint);
    }
}
