package com.mobicode.agent.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mobicode.agent.ui.theme.Mobi

/**
 * The MobiCode mark (">_"), drawn from the same 32×32 geometry as brand/logo.svg.
 * [tint] defaults to the current content colour (the `currentColor` of the SVG); [accent] is the cursor block.
 * Pass `contentDescription = null` when the logo is purely decorative next to a text label.
 */
@Composable
fun Logo(
    size: Dp = 24.dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = "MobiCode",
    tint: Color = LocalContentColor.current,
    accent: Color = Mobi.colors.accent,
) {
    val a11y = if (contentDescription != null)
        Modifier.semantics { this.contentDescription = contentDescription; role = Role.Image }
    else Modifier.clearAndSetSemantics { }
    Canvas(modifier.size(size).then(a11y)) {
        val u = this.size.minDimension / 32f
        val chevron = Path().apply { moveTo(7.5f * u, 9f * u); lineTo(15.5f * u, 16f * u); lineTo(7.5f * u, 23f * u) }
        drawPath(chevron, tint, style = Stroke(width = 3f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawRoundRect(accent, topLeft = Offset(17.5f * u, 20.5f * u), size = Size(7f * u, 3f * u), cornerRadius = CornerRadius(1.5f * u))
    }
}
