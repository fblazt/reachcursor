package com.reachcursor

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources

/**
 * Lean Material You dynamic color palette for ReachCursorService Canvas overlays.
 * Resolves live Android 14+ (API 34+) system dynamic colors with Cobalt-Slate + amber fallbacks.
 */
data class OverlayTheme(
    val isDark: Boolean,
    val surface: Int,
    val surfaceContainerHigh: Int,
    val surfaceContainerHighest: Int,
    val primary: Int,
    val tertiary: Int,
    val tertiaryContainer: Int,
    val onTertiaryContainer: Int,
) {
    fun samePalette(other: OverlayTheme?): Boolean = this == other

    fun debugSummary(): String = String.format(
        "dark=%b primary=#%06X surface=#%06X tertiary=#%06X",
        isDark,
        primary and 0xFFFFFF,
        surface and 0xFFFFFF,
        tertiary and 0xFFFFFF,
    )

    companion object {
        fun from(context: Context): OverlayTheme {
            val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            return if (isDark) {
                OverlayTheme(
                    isDark = true,
                    surface = resolve(context, android.R.color.system_surface_dark, 0xFF111318.toInt()),
                    surfaceContainerHigh = resolve(context, android.R.color.system_surface_container_high_dark, 0xFF282A2F.toInt()),
                    surfaceContainerHighest = resolve(context, android.R.color.system_surface_container_highest_dark, 0xFF33353A.toInt()),
                    primary = resolve(context, android.R.color.system_primary_dark, 0xFFAAC7FF.toInt()),
                    tertiary = resolve(context, android.R.color.system_tertiary_dark, 0xFFFFB951.toInt()),
                    tertiaryContainer = resolve(context, android.R.color.system_tertiary_container_dark, 0xFF633F00.toInt()),
                    onTertiaryContainer = resolve(context, android.R.color.system_on_tertiary_container_dark, 0xFFFFDDB3.toInt()),
                )
            } else {
                OverlayTheme(
                    isDark = false,
                    surface = resolve(context, android.R.color.system_surface_light, 0xFFF7F9FC.toInt()),
                    surfaceContainerHigh = resolve(context, android.R.color.system_surface_container_high_light, 0xFFE3E8F0.toInt()),
                    surfaceContainerHighest = resolve(context, android.R.color.system_surface_container_highest_light, 0xFFDCE2EC.toInt()),
                    primary = resolve(context, android.R.color.system_primary_light, 0xFF2B5EA7.toInt()),
                    tertiary = resolve(context, android.R.color.system_tertiary_light, 0xFF825500.toInt()),
                    tertiaryContainer = resolve(context, android.R.color.system_tertiary_container_light, 0xFFFFDDB3.toInt()),
                    onTertiaryContainer = resolve(context, android.R.color.system_on_tertiary_container_light, 0xFF291800.toInt()),
                )
            }
        }

        fun withAlpha(color: Int, alpha: Int): Int {
            val a = CursorMath.clampInt(alpha, 0, 255)
            return (color and 0x00FFFFFF) or (a shl 24)
        }

        private fun resolve(context: Context, resId: Int, fallback: Int): Int =
            try {
                context.getColor(resId)
            } catch (_: Resources.NotFoundException) {
                fallback
            }
    }
}
