package com.reachcursor

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import kotlin.math.abs
import kotlin.math.max

/**
 * Full-screen non-touchable overlay rendering both the Material You tracker pad
 * and the whisper-soft translucent touch-dot pointer, tap ripple, HOLD/RELEASE badge,
 * and clamped top-edge dwell progress arc in a single zero-IPC Canvas pass.
 */
class CursorOverlayView(context: Context) : View(context) {

    enum class BadgeMode { NONE, HOLD, RELEASE }
    enum class TrackerVisualMode { NORMAL, HOLD_REALTIME, HOLD_FALLBACK }

    private val density = context.resources.displayMetrics.density
    private var theme: OverlayTheme = OverlayTheme.from(context)

    private val trackerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val trackerStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
    }
    private val trackerInnerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        pathEffect = DashPathEffect(floatArrayOf(4f * density, 4f * density), 0f)
    }
    private val trackerCenterDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private val orbFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val orbRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
    }
    private val coreDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
    }
    private val holdHaloFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val holdHaloStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
    }
    private val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 11f * density
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    private val dwellTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
    }
    private val dwellArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
        strokeCap = Paint.Cap.ROUND
    }

    private val badgeRect = RectF()
    private val dwellRect = RectF()

    private var cursorVisible = false
    private var cursorX = 0f
    private var cursorY = 0f
    private var trackerCenterX = 0f
    private var trackerCenterY = 0f
    private var trackerSizePx = 76f * density
    private var trackerVisualMode = TrackerVisualMode.NORMAL
    private var badgeMode = BadgeMode.NONE
    private var tapFlashStartMs = -1L
    private var dwellProgress = 0f

    init {
        applyTheme(theme)
    }

    fun applyTheme(newTheme: OverlayTheme) {
        theme = newTheme
        badgeBgPaint.color = newTheme.tertiaryContainer
        badgeTextPaint.color = newTheme.onTertiaryContainer
        dwellTrackPaint.color = OverlayTheme.withAlpha(newTheme.surfaceContainerHighest, 155)
        dwellArcPaint.color = newTheme.primary
        holdHaloFillPaint.color = OverlayTheme.withAlpha(newTheme.tertiary, 26)
        holdHaloStrokePaint.color = OverlayTheme.withAlpha(newTheme.tertiary, 115)
        updateTrackerPaints()
        invalidate()
    }

    private fun updateTrackerPaints() {
        if (trackerVisualMode == TrackerVisualMode.NORMAL) {
            trackerFillPaint.color = OverlayTheme.withAlpha(theme.surfaceContainerHigh, 232)
            trackerStrokePaint.color = theme.primary
            trackerInnerRingPaint.color = OverlayTheme.withAlpha(theme.primary, 92)
            trackerCenterDotPaint.color = OverlayTheme.withAlpha(theme.primary, 180)
        } else {
            trackerFillPaint.color = OverlayTheme.withAlpha(theme.tertiaryContainer, 236)
            trackerStrokePaint.color = theme.tertiary
            trackerInnerRingPaint.color = OverlayTheme.withAlpha(theme.tertiary, 145)
            trackerCenterDotPaint.color = theme.tertiary
        }
    }

    fun setCursorVisible(visible: Boolean) {
        if (cursorVisible != visible) {
            cursorVisible = visible
            if (!visible) {
                badgeMode = BadgeMode.NONE
                trackerVisualMode = TrackerVisualMode.NORMAL
                updateTrackerPaints()
                dwellProgress = 0f
                tapFlashStartMs = -1L
            }
            invalidate()
        }
    }

    fun setCursorPosition(x: Float, y: Float) {
        cursorX = x
        cursorY = y
        if (cursorVisible) invalidate()
    }

    fun setTrackerGeometry(centerX: Float, centerY: Float, sizePx: Float) {
        trackerCenterX = centerX
        trackerCenterY = centerY
        trackerSizePx = sizePx
        if (cursorVisible) invalidate()
    }

    fun setTrackerPosition(centerX: Float, centerY: Float) {
        trackerCenterX = centerX
        trackerCenterY = centerY
        if (cursorVisible) invalidate()
    }

    fun setTrackerVisualMode(mode: TrackerVisualMode) {
        if (trackerVisualMode != mode) {
            trackerVisualMode = mode
            updateTrackerPaints()
            invalidate()
        }
    }

    fun setBadgeMode(mode: BadgeMode) {
        if (badgeMode != mode) {
            badgeMode = mode
            invalidate()
        }
    }

    fun setDwellProgress(progress: Float) {
        val clamped = CursorMath.clamp(progress, 0f, 1f)
        if (abs(dwellProgress - clamped) > 0.005f) {
            dwellProgress = clamped
            invalidate()
        }
    }

    fun triggerTapFlash() {
        tapFlashStartMs = SystemClock.uptimeMillis()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!cursorVisible) return

        // 0. Tracker pad (drawn beneath pointer so cursor stays clearly visible if overlapping)
        val trackerRadius = trackerSizePx / 2f - 2f * density
        if (trackerRadius > 0f) {
            canvas.drawCircle(trackerCenterX, trackerCenterY, trackerRadius, trackerFillPaint)
            canvas.drawCircle(trackerCenterX, trackerCenterY, trackerRadius, trackerStrokePaint)
            canvas.drawCircle(trackerCenterX, trackerCenterY, trackerRadius * 0.68f, trackerInnerRingPaint)
            val dotR = (if (trackerVisualMode == TrackerVisualMode.NORMAL) 6f else 8f) * density
            canvas.drawCircle(trackerCenterX, trackerCenterY, dotR, trackerCenterDotPaint)
        }

        val isHolding = badgeMode != BadgeMode.NONE
        val accent = if (isHolding) theme.tertiary else theme.primary

        // 1. Concentric tap ripple
        if (tapFlashStartMs > 0L) {
            val elapsed = SystemClock.uptimeMillis() - tapFlashStartMs
            if (elapsed < TAP_FLASH_DURATION_MS) {
                val t = elapsed / TAP_FLASH_DURATION_MS.toFloat()
                val r = (13f + 16f * t) * density
                ripplePaint.color = OverlayTheme.withAlpha(theme.primary, (130 * (1f - t)).toInt())
                canvas.drawCircle(cursorX, cursorY, r, ripplePaint)
                postInvalidateOnAnimation()
            } else {
                tapFlashStartMs = -1L
            }
        }

        // 2. Top-edge dwell progress ring (clamped inside screen bezels)
        if (dwellProgress > 0f) {
            val r = 21f * density
            val center = CursorMath.computeDwellRingCenter(
                cursorX,
                cursorY,
                r,
                4f * density,
                width,
                height,
            )
            dwellRect.set(center[0] - r, center[1] - r, center[0] + r, center[1] + r)
            canvas.drawCircle(center[0], center[1], r, dwellTrackPaint)
            canvas.drawArc(dwellRect, -90f, 360f * dwellProgress, false, dwellArcPaint)
        }

        // 3. Soft translucent outer halo & borderless tonal HOLD / RELEASE pill
        if (isHolding) {
            val haloR = 21f * density
            canvas.drawCircle(cursorX, cursorY, haloR, holdHaloFillPaint)
            canvas.drawCircle(cursorX, cursorY, haloR, holdHaloStrokePaint)

            val label = if (badgeMode == BadgeMode.HOLD) "HOLD" else "RELEASE"
            val padH = 10f * density
            val textW = badgeTextPaint.measureText(label)
            val pillW = textW + 2f * padH
            val pillH = 22f * density

            var left = cursorX + 28f * density
            if (left + pillW > width - 6f * density) {
                left = cursorX - 28f * density - pillW
            }
            left = CursorMath.clamp(left, 6f * density, max(6f * density, width - pillW - 6f * density))
            val top = CursorMath.clamp(
                cursorY - pillH / 2f,
                6f * density,
                max(6f * density, height - pillH - 6f * density),
            )

            badgeRect.set(left, top, left + pillW, top + pillH)
            canvas.drawRoundRect(badgeRect, pillH / 2f, pillH / 2f, badgeBgPaint)
            val fm = badgeTextPaint.fontMetrics
            val textY = badgeRect.centerY() - (fm.ascent + fm.descent) / 2f
            canvas.drawText(label, badgeRect.centerX(), textY, badgeTextPaint)
        }

        // 4. Whisper-soft translucent Material You touch-dot pointer centered at (cursorX, cursorY)
        val orbR = 13f * density
        val centerAlpha = if (isHolding) 66 else 56
        val midAlpha = if (isHolding) 30 else 26
        orbFillPaint.shader = RadialGradient(
            cursorX,
            cursorY,
            orbR,
            intArrayOf(
                OverlayTheme.withAlpha(accent, centerAlpha),
                OverlayTheme.withAlpha(accent, midAlpha),
                OverlayTheme.withAlpha(accent, 0),
            ),
            GRADIENT_STOPS,
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cursorX, cursorY, orbR, orbFillPaint)

        orbRingPaint.color = OverlayTheme.withAlpha(accent, if (isHolding) 174 else 134)
        canvas.drawCircle(cursorX, cursorY, orbR, orbRingPaint)

        val coreR = (if (isHolding) 3.5f else 3.0f) * density
        coreDotPaint.color = OverlayTheme.withAlpha(accent, if (isHolding) 242 else 230)
        canvas.drawCircle(cursorX, cursorY, coreR, coreDotPaint)
    }

    private companion object {
        const val TAP_FLASH_DURATION_MS = 220L
        val GRADIENT_STOPS = floatArrayOf(0f, 0.72f, 1f)
    }
}
