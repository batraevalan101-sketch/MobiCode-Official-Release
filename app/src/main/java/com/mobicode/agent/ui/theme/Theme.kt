package com.mobicode.agent.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/** Shortcut: `Mobi.colors.accent`. */
object Mobi {
    val colors: MobiColors @Composable @ReadOnlyComposable get() = LocalMobi.current
}

/**
 * System sans / mono. Inter, Geist and JetBrains Mono are NOT bundled (no licence-checked font files in this repo);
 * to switch, drop the .ttf into res/font and replace the two FontFamily values below – nothing else changes.
 */
val Sans: FontFamily = FontFamily.SansSerif
val Mono: FontFamily = FontFamily.Monospace

/** Scale 12/13/14/16/18/20/24/32; UI line-height ~1.45, message text 1.7. */
val MobiTypography = Typography(
    bodyLarge = TextStyle(fontFamily = Sans, fontSize = 16.sp, lineHeight = 27.sp),           // message text: 1.7
    bodyMedium = TextStyle(fontFamily = Sans, fontSize = 14.sp, lineHeight = 20.sp),          // UI
    bodySmall = TextStyle(fontFamily = Sans, fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontFamily = Sans, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontFamily = Sans, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontFamily = Sans, fontSize = 12.sp, lineHeight = 17.sp),
    titleSmall = TextStyle(fontFamily = Sans, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    titleMedium = TextStyle(fontFamily = Sans, fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium),
    titleLarge = TextStyle(fontFamily = Sans, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    headlineSmall = TextStyle(fontFamily = Sans, fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold),
)

/** 1px hairline in the theme's border colour. */
@Composable
fun Modifier.hairline(shape: Shape): Modifier = border(Dp.Hairline, Mobi.colors.border, shape)

/** Standard motion spec; collapses to an instant change when the user disabled animations. */
@Composable
fun <T> mobiTween(ms: Int = Motion.base): FiniteAnimationSpec<T> =
    if (LocalReducedMotion.current) snap() else tween(ms, easing = Motion.easing)

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

/** @param mode "system" | "light" | "dark" (Features.theme). */
@Composable
fun MobiTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val c = if (dark) DarkMobi else LightMobi
    val ctx = LocalContext.current
    val reduced = remember { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }

    // Material components (Switch, dialogs, menus, sheets) read this scheme, so they inherit the palette.
    val scheme = if (dark) darkColorScheme(
        primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accentSoft, onPrimaryContainer = c.text,
        secondaryContainer = c.accentSoft, onSecondaryContainer = c.text,
        background = c.bg, onBackground = c.text, surface = c.surface, onSurface = c.text,
        surfaceVariant = c.surfaceAlt, onSurfaceVariant = c.textMuted, surfaceTint = Color.Transparent,
        outline = c.textMuted, outlineVariant = c.border, error = c.danger, onError = c.onAccent,
        errorContainer = c.dangerSoft, onErrorContainer = c.danger,
        surfaceContainerLowest = c.bg, surfaceContainerLow = c.surface, surfaceContainer = c.surface,
        surfaceContainerHigh = c.surface, surfaceContainerHighest = c.surfaceAlt,
        inverseSurface = c.text, inverseOnSurface = c.bg,
    ) else lightColorScheme(
        primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accentSoft, onPrimaryContainer = c.text,
        secondaryContainer = c.accentSoft, onSecondaryContainer = c.text,
        background = c.bg, onBackground = c.text, surface = c.surface, onSurface = c.text,
        surfaceVariant = c.surfaceAlt, onSurfaceVariant = c.textMuted, surfaceTint = Color.Transparent,
        outline = c.textMuted, outlineVariant = c.border, error = c.danger, onError = c.onAccent,
        errorContainer = c.dangerSoft, onErrorContainer = c.danger,
        surfaceContainerLowest = c.bg, surfaceContainerLow = c.surface, surfaceContainer = c.surface,
        surfaceContainerHigh = c.surface, surfaceContainerHighest = c.surfaceAlt,
        inverseSurface = c.text, inverseOnSurface = c.bg,
    )

    // status/navigation bar icons follow OUR theme, not only the system one
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val w = view.context.findActivity()?.window ?: return@SideEffect
            WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    CompositionLocalProvider(LocalMobi provides c, LocalReducedMotion provides reduced) {
        MaterialTheme(colorScheme = scheme, typography = MobiTypography, content = content)
    }
}
