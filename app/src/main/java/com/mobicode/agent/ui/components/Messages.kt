package com.mobicode.agent.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mobicode.agent.chats.UiItem
import com.mobicode.agent.memory.MemoryUse
import com.mobicode.agent.ui.S
import com.mobicode.agent.ui.theme.LocalReducedMotion
import com.mobicode.agent.ui.theme.Mobi
import com.mobicode.agent.ui.theme.Mono
import com.mobicode.agent.ui.theme.Motion
import com.mobicode.agent.ui.theme.Radius
import com.mobicode.agent.ui.theme.hairline
import com.mobicode.agent.ui.theme.mobiTween

/** fade + 8dp slide-up for items that appear while the user is looking at the chat (not for restored history). */
@Composable
private fun Modifier.enter(animate: Boolean): Modifier {
    val reduced = LocalReducedMotion.current
    var shown by remember { mutableStateOf(!animate || reduced) }
    LaunchedEffect(Unit) { shown = true }
    val p by animateFloatAsState(if (shown) 1f else 0f, mobiTween(Motion.base), label = "enter")
    return graphicsLayer { alpha = p; translationY = (1f - p) * 8.dp.toPx() }
}

@Composable
fun MessageItem(
    item: UiItem, animate: Boolean, canAct: Boolean,
    onCopy: (String) -> Unit, onReuse: (String) -> Unit, onRepeat: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.enter(animate)) {
        when (item) {
            is UiItem.User -> UserMessage(item.text, canAct, onCopy, onReuse, onRepeat)
            is UiItem.Assistant -> AssistantMessage(item.text, item.memory, onCopy)
            is UiItem.Tool -> ToolCallCard(item)
            is UiItem.Error -> ErrorNotice(item.text)
        }
    }
}

@Composable
private fun UserMessage(text: String, canAct: Boolean, onCopy: (String) -> Unit, onReuse: (String) -> Unit, onRepeat: (String) -> Unit) {
    val c = Mobi.colors
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        SelectionContainer {
            Text(
                text, style = MaterialTheme.typography.bodyLarge, color = c.text,
                modifier = Modifier.widthIn(max = 560.dp)
                    .background(c.accentSoft, Radius.r16).hairline(Radius.r16)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
            IconAction(Glyphs.Copy, S.COPY, { onCopy(text) })
            IconAction(Icons.Default.Create, S.EDIT, { onReuse(text) })
            IconAction(Icons.Default.Refresh, S.REPEAT, { onRepeat(text) }, enabled = canAct)
        }
    }
}

@Composable
private fun AssistantMessage(text: String, memory: MemoryUse?, onCopy: (String) -> Unit) {
    val c = Mobi.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(28.dp).background(c.surfaceAlt, Radius.pill).hairline(Radius.pill), contentAlignment = Alignment.Center) {
            Logo(size = 16.dp, contentDescription = null, tint = c.text)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SelectionContainer { Markdown(text, onCopyCode = onCopy) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconAction(Glyphs.Copy, S.COPY, { onCopy(text) })
            }
            if (memory != null) MemoryBadge(memory)
        }
    }
}

/** "использована память: 3 источника" – tap to see exactly which chats were mixed into the prompt. */
@Composable
fun MemoryBadge(use: MemoryUse) {
    val c = Mobi.colors
    var open by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.clip(Radius.r8).background(c.accentSoft).clickable(role = Role.Button) { open = !open }
            .animateContentSize().padding(horizontal = 10.dp, vertical = 6.dp)
            .semantics { stateDescription = if (open) "развёрнуто" else "свёрнуто" },
    ) {
        Text(S.memoryBadge(use.count) + " · ~${use.approxTokens} ток.", style = MaterialTheme.typography.labelMedium, color = c.text)
        if (open) use.titles.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** One tool call: collapsed by default (icon · name · command/path · state), expands to full args and result. */
@Composable
fun ToolCallCard(item: UiItem.Tool, modifier: Modifier = Modifier) {
    val c = Mobi.colors
    var open by rememberSaveable(item.key) { mutableStateOf(false) }
    Column(
        modifier.fillMaxWidth().clip(Radius.r12).background(c.surfaceAlt).hairline(Radius.r12)
            .animateContentSize(mobiTween(Motion.base)),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { open = !open }
                .semantics { stateDescription = if (open) "развёрнуто" else "свёрнуто" }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Default.Build, null, Modifier.size(16.dp), tint = c.textMuted)
            Text(item.name, fontFamily = Mono, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.text)
            Text(item.preview, Modifier.weight(1f), fontFamily = Mono, fontSize = 12.sp, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (item.result == null) PulseDot(c.warning, size = 8.dp)
            else Icon(Icons.Default.Check, S.OK, Modifier.size(16.dp), tint = c.success)
            Icon(if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null, Modifier.size(18.dp), tint = c.textMuted)
        }
        if (open) {
            HorizontalDivider(color = c.border)
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Label(S.ARGS)
                SelectionContainer { Text(item.args, fontFamily = Mono, fontSize = 12.sp, lineHeight = 17.sp, color = c.text) }
                Label(S.RESULT)
                Box(Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                    SelectionContainer {
                        Text(item.result ?: S.RUNNING, fontFamily = Mono, fontSize = 12.sp, lineHeight = 17.sp, color = if (item.result == null) c.textMuted else c.text)
                    }
                }
            }
        }
    }
}

@Composable
private fun Label(t: String) = Text(t, style = MaterialTheme.typography.labelSmall, color = Mobi.colors.textMuted)

@Composable
fun ErrorNotice(text: String) {
    val c = Mobi.colors
    Row(
        Modifier.fillMaxWidth().background(c.dangerSoft, Radius.r12).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Default.Warning, null, Modifier.size(18.dp), tint = c.danger)
        SelectionContainer { Text(text, style = MaterialTheme.typography.bodyMedium, color = c.danger) }
    }
}
