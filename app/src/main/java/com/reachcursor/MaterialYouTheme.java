package com.reachcursor;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;

/**
 * Single source of truth for Material You (Material 3 Expressive) Light & Dark tokens.
 * Resolves live Android 14+ (API 34+) system dynamic color roles (wallpaper/accent palette)
 * with Mineral Cobalt-Slate + warm amber fallbacks.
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

    private MaterialYouTheme(Context context, boolean isDark) {
        this.isDark = isDark;
        if (isDark) {
            surface = resolveColor(context, android.R.color.system_surface_dark, 0xFF111318);
            surfaceContainerLow = resolveColor(
                    context, android.R.color.system_surface_container_low_dark, 0xFF191C20);
            surfaceContainer = resolveColor(
                    context, android.R.color.system_surface_container_dark, 0xFF1D2024);
            surfaceContainerHigh = resolveColor(
                    context, android.R.color.system_surface_container_high_dark, 0xFF282A2F);
            surfaceContainerHighest = resolveColor(
                    context, android.R.color.system_surface_container_highest_dark, 0xFF33353A);
            onSurface = resolveColor(context, android.R.color.system_on_surface_dark, 0xFFE2E2E9);
            onSurfaceVariant = resolveColor(
                    context, android.R.color.system_on_surface_variant_dark, 0xFFC3C6CF);
            outline = resolveColor(context, android.R.color.system_outline_dark, 0xFF8D9199);
            outlineVariant = resolveColor(
                    context, android.R.color.system_outline_variant_dark, 0xFF43474E);
            primary = resolveColor(context, android.R.color.system_primary_dark, 0xFFAAC7FF);
            onPrimary = resolveColor(context, android.R.color.system_on_primary_dark, 0xFF003063);
            primaryContainer = resolveColor(
                    context, android.R.color.system_primary_container_dark, 0xFF0D468D);
            onPrimaryContainer = resolveColor(
                    context, android.R.color.system_on_primary_container_dark, 0xFFD6E3FF);
            secondaryContainer = resolveColor(
                    context, android.R.color.system_secondary_container_dark, 0xFF3B4858);
            onSecondaryContainer = resolveColor(
                    context, android.R.color.system_on_secondary_container_dark, 0xFFD8E3F8);
            tertiary = resolveColor(context, android.R.color.system_tertiary_dark, 0xFFFFB951);
            tertiaryContainer = resolveColor(
                    context, android.R.color.system_tertiary_container_dark, 0xFF633F00);
            onTertiaryContainer = resolveColor(
                    context, android.R.color.system_on_tertiary_container_dark, 0xFFFFDDB3);
        } else {
            surface = resolveColor(context, android.R.color.system_surface_light, 0xFFF7F9FC);
            surfaceContainerLow = resolveColor(
                    context, android.R.color.system_surface_container_low_light, 0xFFF1F4F9);
            surfaceContainer = resolveColor(
                    context, android.R.color.system_surface_container_light, 0xFFEBEFF5);
            surfaceContainerHigh = resolveColor(
                    context, android.R.color.system_surface_container_high_light, 0xFFE3E8F0);
            surfaceContainerHighest = resolveColor(
                    context, android.R.color.system_surface_container_highest_light, 0xFFDCE2EC);
            onSurface = resolveColor(context, android.R.color.system_on_surface_light, 0xFF191C20);
            onSurfaceVariant = resolveColor(
                    context, android.R.color.system_on_surface_variant_light, 0xFF43474E);
            outline = resolveColor(context, android.R.color.system_outline_light, 0xFF73777F);
            outlineVariant = resolveColor(
                    context, android.R.color.system_outline_variant_light, 0xFFC3C6CF);
            primary = resolveColor(context, android.R.color.system_primary_light, 0xFF2B5EA7);
            onPrimary = resolveColor(context, android.R.color.system_on_primary_light, 0xFFFFFFFF);
            primaryContainer = resolveColor(
                    context, android.R.color.system_primary_container_light, 0xFFD6E3FF);
            onPrimaryContainer = resolveColor(
                    context, android.R.color.system_on_primary_container_light, 0xFF001B3E);
            secondaryContainer = resolveColor(
                    context, android.R.color.system_secondary_container_light, 0xFFD8E3F8);
            onSecondaryContainer = resolveColor(
                    context, android.R.color.system_on_secondary_container_light, 0xFF111C2B);
            tertiary = resolveColor(context, android.R.color.system_tertiary_light, 0xFF825500);
            tertiaryContainer = resolveColor(
                    context, android.R.color.system_tertiary_container_light, 0xFFFFDDB3);
            onTertiaryContainer = resolveColor(
                    context, android.R.color.system_on_tertiary_container_light, 0xFF291800);
        }
    }

    private static int resolveColor(Context context, int resId, int fallback) {
        try {
            return context.getColor(resId);
        } catch (Resources.NotFoundException e) {
            return fallback;
        }
    }

    public static MaterialYouTheme from(Context context) {
        int nightMask = context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return new MaterialYouTheme(context, nightMask == Configuration.UI_MODE_NIGHT_YES);
    }

    public boolean samePalette(MaterialYouTheme other) {
        return other != null
                && isDark == other.isDark
                && surface == other.surface
                && primary == other.primary
                && primaryContainer == other.primaryContainer
                && secondaryContainer == other.secondaryContainer
                && tertiary == other.tertiary
                && tertiaryContainer == other.tertiaryContainer;
    }

    public String debugSummary() {
        return String.format(
                "dark=%b primary=#%06X surface=#%06X tertiary=#%06X",
                isDark,
                primary & 0xFFFFFF,
                surface & 0xFFFFFF,
                tertiary & 0xFFFFFF);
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

    public static RippleDrawable rippleRoundedRect(
            int fillColor, int rippleBaseColor, float radiusPx) {
        Drawable content = roundedRect(fillColor, radiusPx);
        Drawable mask = roundedRect(0xFFFFFFFF, radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(withAlpha(rippleBaseColor, 36)), content, mask);
    }

    public static RippleDrawable rippleCornerRadii(
            int fillColor, int rippleBaseColor, float tl, float tr, float br, float bl) {
        GradientDrawable content = new GradientDrawable();
        content.setColor(fillColor);
        content.setCornerRadii(new float[] {tl, tl, tr, tr, br, br, bl, bl});
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadii(new float[] {tl, tl, tr, tr, br, br, bl, bl});
        return new RippleDrawable(ColorStateList.valueOf(withAlpha(rippleBaseColor, 36)), content, mask);
    }

    public static RippleDrawable rippleGroupedRowBackground(
            int fillColor, int rippleBaseColor, int position, float outerRadiusPx, float innerRadiusPx) {
        Drawable content = groupedRowBackground(fillColor, position, outerRadiusPx, innerRadiusPx);
        Drawable mask = groupedRowBackground(0xFFFFFFFF, position, outerRadiusPx, innerRadiusPx);
        return new RippleDrawable(ColorStateList.valueOf(withAlpha(rippleBaseColor, 36)), content, mask);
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
