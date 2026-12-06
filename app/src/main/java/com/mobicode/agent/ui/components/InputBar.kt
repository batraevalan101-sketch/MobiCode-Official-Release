package com.mobicode.agent.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mobicode.agent.ui.S
import com.mobicode.agent.ui.theme.Mobi
import com.mobicode.agent.ui.theme.Radius
import com.mobicode.agent.ui.theme.hairline

/**
 * Auto-growing input (1–8 lines, then it scrolls). Hardware keyboard: Enter = send, Shift+Enter = newline,
 * Esc = stop, Ctrl/Cmd+K = command palette. The on-screen keyboard keeps Enter = newline; use the send button.
 *
 * @param showForgetOnce show the "without memory (this once)" chip (only when memory would be used)
 */
@Composable
fun InputBar(
    value: String, onValueChange: (String) -> Unit, busy: Boolean,
    onSend: () -> Unit, onStop: () -> Unit, onPalette: () -> Unit,
    showForgetOnce: Boolean, forgetOnce: Boolean, onForgetOnce: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Mobi.colors
    val canSend = value.isNotBlank() && !busy
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showForgetOnce) {
            Row(
                Modifier.clip(Radius.pill)
                    .background(if (forgetOnce) c.accent else c.surfaceAlt)
                    .clickable(role = Role.Switch) { onForgetOnce(!forgetOnce) }
                    .semantics { stateDescription = if (forgetOnce) "включено" else "выключено" }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(S.MEMORY_FORGET_ONCE, style = MaterialTheme.typography.labelMedium, color = if (forgetOnce) c.onAccent else c.textMuted)
            }
        }
        Row(
            Modifier.fillMaxWidth().background(c.surface, Radius.r16).hairline(Radius.r16).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.weight(1f).padding(vertical = 8.dp)) {
                if (value.isEmpty()) Text(S.TASK_HINT, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp), color = c.textMuted)
                BasicTextField(
                    value = value, onValueChange = onValueChange,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.text, fontSize = 16.sp),
                    cursorBrush = SolidColor(c.accent), minLines = 1, maxLines = 8,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp)
                        .semantics { contentDescription = S.TASK_HINT }
                        .onPreviewKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when {
                                e.key == Key.Enter && !e.isShiftPressed -> { if (canSend) onSend(); true }
                                e.key == Key.Escape && busy -> { onStop(); true }
                                e.key == Key.K && (e.isCtrlPressed || e.isMetaPressed) -> { onPalette(); true }
                                else -> false
                            }
                        },
                )
            }
            if (busy) RoundButton(S.STOP, onStop) { Box(Modifier.size(12.dp).background(c.onAccent, Radius.r6)) }
            else RoundButton(S.SEND, onSend, enabled = canSend) { Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(18.dp), tint = c.onAccent) }
        }
        if (value.isNotEmpty()) {
            Text(
                "${value.length} симв. · ~${(value.length + 3) / 4} ток.", style = MaterialTheme.typography.labelSmall,
                color = c.textMuted, modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}

@Composable
private fun RoundButton(description: String, onClick: () -> Unit, enabled: Boolean = true, content: @Composable () -> Unit) {
    Box(
        Modifier.size(44.dp).alpha(if (enabled) 1f else 0.4f).clip(Radius.pill).background(Mobi.colors.accent)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { content() }
}
