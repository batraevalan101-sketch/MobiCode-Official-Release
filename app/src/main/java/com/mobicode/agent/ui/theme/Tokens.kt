package com.mobicode.agent.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Design tokens (docs/design-system.md). Neutral stone base + ONE accent (indigo) + semantic colours.
 * Every text/background pair used by the app is >= 4.5:1 (WCAG AA); see the table in the docs.
 * Change the accent in one place: [accentLight] / [accentDark].
 */
@Immutable
data class MobiColors(
    val bg: Color, val surface: Color, val surfaceAlt: Color,
    val text: Color, val textMuted: Color,
    /** 1px hairline: the text colour at ~10% alpha (the web "color-mix(currentColor 8%)" equivalent). */
    val border: Color,
    val accent: Color, val onAccent: Color, val accentSoft: Color,
    val success: Color, val warning: Color, val danger: Color, val info: Color, val dangerSoft: Color,
    val isDark: Boolean,
)

private val accentLight = Color(0xFF5B5BD6)
private val accentDark = Color(0xFF8B8BF5)

val LightMobi = MobiColors(
    bg = Color(0xFFFAFAF9), surface = Color(0xFFFFFFFF), surfaceAlt = Color(0xFFF5F5F4),
    text = Color(0xFF1C1917), textMuted = Color(0xFF57534E),
    border = Color(0xFF1C1917).copy(alpha = 0.10f),
    accent = accentLight, onAccent = Color.White, accentSoft = accentLight.copy(alpha = 0.10f),
    success = Color(0xFF15803D), warning = Color(0xFFB45309), danger = Color(0xFFB91C1C), info = Color(0xFF1D4ED8),
    dangerSoft = Color(0xFFB91C1C).copy(alpha = 0.08f), isDark = false,
)

val DarkMobi = MobiColors(
    bg = Color(0xFF0C0A09), surface = Color(0xFF151413), surfaceAlt = Color(0xFF1C1917),
    text = Color(0xFFE7E5E4), textMuted = Color(0xFFA8A29E),
    border = Color(0xFFE7E5E4).copy(alpha = 0.12f),
    accent = accentDark, onAccent = Color(0xFF0C0A09), accentSoft = accentDark.copy(alpha = 0.14f),
    success = Color(0xFF4ADE80), warning = Color(0xFFFBBF24), danger = Color(0xFFF87171), info = Color(0xFF60A5FA),
    dangerSoft = Color(0xFFF87171).copy(alpha = 0.12f), isDark = true,
)

val LocalMobi = staticCompositionLocalOf { LightMobi }
/** True when the user disabled system animations (animator scale 0). All non-essential motion checks this. */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** Radii 6 / 8 / 12 / 16 – buttons 8, cards 12, modals 16. */
object Radius {
    val r6 = RoundedCornerShape(6.dp)
    val r8 = RoundedCornerShape(8.dp)
    val r12 = RoundedCornerShape(12.dp)
    val r16 = RoundedCornerShape(16.dp)
    val pill = RoundedCornerShape(50)
}

/** Spacing scale 4 / 8 / 12 / 16 / 24 / 32 / 48. */
object Space { val s4 = 4.dp; val s8 = 8.dp; val s12 = 12.dp; val s16 = 16.dp; val s24 = 24.dp; val s32 = 32.dp; val s48 = 48.dp }

/** Motion: 150–250 ms, cubic-bezier(0.2, 0, 0, 1). */
object Motion {
    val easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    const val fast = 150
    const val base = 200
    const val slow = 250
}
