package com.mobicode.agent.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mobicode.agent.ui.S
import com.mobicode.agent.ui.theme.LocalReducedMotion
import com.mobicode.agent.ui.theme.Mobi
import com.mobicode.agent.ui.theme.Radius
import com.mobicode.agent.ui.theme.hairline

/** 48dp touch target, mandatory contentDescription (a11y rule: no unlabeled icon buttons). */
@Composable
fun IconAction(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = Mobi.colors.textMuted, enabled: Boolean = true) {
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** Soft pulse (alpha 0.35 ↔ 1). Static when the user disabled animations. */
@Composable
fun PulseDot(color: Color, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 8.dp) {
    val reduced = LocalReducedMotion.current
    val a = if (reduced) 1f else {
        val t = rememberInfiniteTransition(label = "pulse")
        val v by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "alpha")
        v
    }
    Box(modifier.size(size).alpha(a).background(color, CircleShape))
}

/** Replaces the web "streaming indicator": 0.1 requests are not token-streamed, so this shows "the agent is busy". */
@Composable
fun WorkingIndicator(modifier: Modifier = Modifier) {
    Row(
        modifier.semantics { liveRegion = LiveRegionMode.Polite }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PulseDot(Mobi.colors.accent)
        Text(S.WORKING, style = MaterialTheme.typography.bodySmall, color = Mobi.colors.textMuted)
    }
}

/** Grey placeholder block (alpha pulse, no gradients). Hidden from screen readers. */
@Composable
fun Skeleton(modifier: Modifier = Modifier) {
    val reduced = LocalReducedMotion.current
    val a = if (reduced) 0.6f else {
        val t = rememberInfiniteTransition(label = "skeleton")
        val v by t.animateFloat(0.45f, 0.85f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "alpha")
        v
    }
    Box(modifier.alpha(a).background(Mobi.colors.surfaceAlt, Radius.r8).clearAndSetSemantics { })
}

@Composable
fun EmptyState(onPrompt: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Logo(size = 48.dp, contentDescription = null, tint = Mobi.colors.text)
        Text(S.APP, style = MaterialTheme.typography.titleLarge, color = Mobi.colors.text)
        Text(
            S.EMPTY, style = MaterialTheme.typography.bodyMedium, color = Mobi.colors.textMuted,
            textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 420.dp),
        )
        Spacer(Modifier.height(8.dp))
        S.SUGGESTIONS.forEach { s ->
            Text(
                s, style = MaterialTheme.typography.bodyMedium, color = Mobi.colors.text,
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth()
                    .clickable(role = Role.Button) { onPrompt(s) }
                    .background(Mobi.colors.surface, Radius.r12).hairline(Radius.r12)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit, danger: Boolean = false) {
    AlertDialog(
        onDismissRequest = onDismiss, shape = Radius.r16,
        title = { Text(title) }, text = { Text(text, color = Mobi.colors.textMuted) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) {
                Text(confirmLabel, color = if (danger) Mobi.colors.danger else Mobi.colors.accent)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(S.CANCEL, color = Mobi.colors.textMuted) } },
    )
}

@Composable
fun TextPromptDialog(title: String, initial: String, label: String, confirmLabel: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit, singleLine: Boolean = true) {
    var v by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss, shape = Radius.r16, title = { Text(title) },
        text = {
            OutlinedTextField(
                value = v, onValueChange = { v = it }, label = { Text(label) }, singleLine = singleLine,
                minLines = if (singleLine) 1 else 4, maxLines = if (singleLine) 1 else 10, shape = Radius.r8,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(v); onDismiss() }) { Text(confirmLabel, color = Mobi.colors.accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(S.CANCEL, color = Mobi.colors.textMuted) } },
    )
}

/** Whole row is the switch (48dp+ target, one TalkBack stop). */
@Composable
fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChecked: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = Mobi.colors
    Row(
        modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.5f)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChecked).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = c.text)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        }
        Switch(
            checked = checked, onCheckedChange = null, enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onAccent, checkedTrackColor = c.accent,
                uncheckedThumbColor = c.textMuted, uncheckedTrackColor = c.surfaceAlt, uncheckedBorderColor = c.textMuted,
            ),
        )
    }
}

/** Outlined secondary action used in panels and settings. */
@Composable
fun ActionButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, danger: Boolean = false) {
    val c = Mobi.colors
    Text(
        label, style = MaterialTheme.typography.labelLarge, color = if (danger) c.danger else c.text, textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth().background(c.surface, Radius.r8).hairline(Radius.r8)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
    )
}
