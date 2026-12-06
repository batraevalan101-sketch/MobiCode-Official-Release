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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mobicode.agent.ChatVM
import com.mobicode.agent.chats.ChatMeta
import com.mobicode.agent.ui.S
import com.mobicode.agent.ui.theme.Mobi
import com.mobicode.agent.ui.theme.Radius
import com.mobicode.agent.ui.theme.hairline
import kotlinx.coroutines.delay

class PaletteAction(val label: String, val hint: String? = null, val run: () -> Unit)

/** Ctrl/Cmd+K (hardware keyboard) or the search button: actions + full-text search over chats. Enter runs the first hit. */
@Composable
fun CommandPalette(vm: ChatVM, actions: List<PaletteAction>, onDismiss: () -> Unit) {
    val c = Mobi.colors
    var q by remember { mutableStateOf("") }
    var chatHits by remember { mutableStateOf<List<ChatMeta>>(emptyList()) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(q, vm.chatList, vm.chatsOn) {
        chatHits = when {
            !vm.chatsOn -> emptyList()
            q.isBlank() -> vm.chatList.take(6)
            else -> { delay(150); vm.searchChats(q).take(20) }
        }
    }
    val filtered = actions.filter { q.isBlank() || it.label.contains(q.trim(), ignoreCase = true) }
    fun runFirst() {
        val a = filtered.firstOrNull()
        if (a != null) { onDismiss(); a.run() } else chatHits.firstOrNull()?.let { onDismiss(); vm.openChat(it.id) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.padding(16.dp).widthIn(max = 560.dp).fillMaxWidth().background(c.surface, Radius.r16).hairline(Radius.r16)) {
            Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Search, null, Modifier.size(18.dp), tint = c.textMuted)
                Box(Modifier.weight(1f).padding(vertical = 14.dp)) {
                    if (q.isEmpty()) Text(S.PALETTE_HINT, style = MaterialTheme.typography.bodyMedium, color = c.textMuted)
                    BasicTextField(
                        q, { q = it }, singleLine = true, textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.text),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = S.PALETTE }
                            .onPreviewKeyEvent { e -> if (e.type == KeyEventType.KeyDown && e.key == Key.Enter) { runFirst(); true } else false },
                    )
                }
            }
            HorizontalDivider(color = c.border)
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                if (filtered.isNotEmpty()) {
                    item { SectionLabel("Действия") }
                    items(filtered) { a -> Entry(a.label, a.hint) { onDismiss(); a.run() } }
                }
                if (chatHits.isNotEmpty()) {
                    item { SectionLabel("Чаты") }
                    items(chatHits, key = { it.id }) { m -> Entry(m.title, m.preview.ifEmpty { null }) { onDismiss(); vm.openChat(m.id) } }
                }
                if (filtered.isEmpty() && chatHits.isEmpty()) item {
                    Text(S.NOTHING_FOUND, style = MaterialTheme.typography.bodySmall, color = c.textMuted, modifier = Modifier.padding(16.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(t: String) =
    Text(t, style = MaterialTheme.typography.labelMedium, color = Mobi.colors.textMuted, modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp))

@Composable
private fun Entry(label: String, hint: String?, onClick: () -> Unit) {
    val c = Mobi.colors
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (hint != null) Text(hint, style = MaterialTheme.typography.labelSmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
