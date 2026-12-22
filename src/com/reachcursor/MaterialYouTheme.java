package com.reachcursor;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;

/**
 * Single source of truth for Material You (Material 3 Expressive) Light & Dark tokens,
 * using a Mineral Cobalt-Slate + warm amber HOLD palette.
 */
public final class MaterialYouTheme {

    public static final int POS_SINGLE = 0;
    public static final int POS_TOP = 1;
    public static final int POS_MIDDLE = 2;
    public static final int POS_BOTTOM = 3;

    public final boolean isDark;
    public final int surface;
    public final int surfaceContainerLow;
    public final int surfaceContainer;
    public final int surfaceContainerHigh;
    public final int surfaceContainerHighest;
    public final int onSurface;
    public final int onSurfaceVariant;
    public final int outline;
    public final int outlineVariant;
    public final int primary;
    public final int onPrimary;
    public final int primaryContainer;
    public final int onPrimaryContainer;
    public final int secondaryContainer;
    public final int onSecondaryContainer;
    public final int tertiary;
    public final int tertiaryContainer;
    public final int onTertiaryContainer;

    private MaterialYouTheme(boolean isDark) {
        this.isDark = isDark;
        if (isDark) {
            surface = 0xFF111318;
            surfaceContainerLow = 0xFF191C20;
            surfaceContainer = 0xFF1D2024;
            surfaceContainerHigh = 0xFF282A2F;
            surfaceContainerHighest = 0xFF33353A;
            onSurface = 0xFFE2E2E9;
            onSurfaceVariant = 0xFFC3C6CF;
            outline = 0xFF8D9199;
            outlineVariant = 0xFF43474E;
            primary = 0xFFAAC7FF;
            onPrimary = 0xFF003063;
            primaryContainer = 0xFF0D468D;
            onPrimaryContainer = 0xFFD6E3FF;
            secondaryContainer = 0xFF3B4858;
            onSecondaryContainer = 0xFFD8E3F8;
            tertiary = 0xFFFFB951;
            tertiaryContainer = 0xFF633F00;
            onTertiaryContainer = 0xFFFFDDB3;
        } else {
            surface = 0xFFF7F9FC;
            surfaceContainerLow = 0xFFF1F4F9;
            surfaceContainer = 0xFFEBEFF5;
            surfaceContainerHigh = 0xFFE3E8F0;
            surfaceContainerHighest = 0xFFDCE2EC;
            onSurface = 0xFF191C20;
            onSurfaceVariant = 0xFF43474E;
            outline = 0xFF73777F;
            outlineVariant = 0xFFC3C6CF;
            primary = 0xFF2B5EA7;
            onPrimary = 0xFFFFFFFF;
            primaryContainer = 0xFFD6E3FF;
            onPrimaryContainer = 0xFF001B3E;
            secondaryContainer = 0xFFD8E3F8;
            onSecondaryContainer = 0xFF111C2B;
            tertiary = 0xFF825500;
            tertiaryContainer = 0xFFFFDDB3;
            onTertiaryContainer = 0xFF291800;
        }
    }

    public static MaterialYouTheme from(Context context) {
        int nightMask = context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return new MaterialYouTheme(nightMask == Configuration.UI_MODE_NIGHT_YES);
    }

    public static int withAlpha(int color, int alpha) {
        int a = CursorMath.clampInt(alpha, 0, 255);
        return (color & 0x00FFFFFF) | (a << 24);
    }

    public static GradientDrawable roundedRect(int fillColor, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(radiusPx);
        return d;
    }

    public static GradientDrawable outlinedRoundedRect(
            int fillColor, int strokeColor, int strokeWidthPx, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setStroke(strokeWidthPx, strokeColor);
        d.setCornerRadius(radiusPx);
        return d;
    }

    public static GradientDrawable groupedRowBackground(
            int fillColor, int position, float outerRadiusPx, float innerRadiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        float tl = outerRadiusPx;
        float tr = outerRadiusPx;
        float br = outerRadiusPx;
        float bl = outerRadiusPx;
        if (position == POS_TOP) {
            br = innerRadiusPx;
            bl = innerRadiusPx;
        } else if (position == POS_MIDDLE) {
            tl = innerRadiusPx;
            tr = innerRadiusPx;
            br = innerRadiusPx;
            bl = innerRadiusPx;
        } else if (position == POS_BOTTOM) {
            tl = innerRadiusPx;
            tr = innerRadiusPx;
        }
        d.setCornerRadii(new float[] {tl, tl, tr, tr, br, br, bl, bl});
        return d;
    }
}
