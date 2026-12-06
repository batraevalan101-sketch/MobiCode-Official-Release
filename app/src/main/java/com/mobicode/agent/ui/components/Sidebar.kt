package com.mobicode.agent.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mobicode.agent.ChatVM
import com.mobicode.agent.Kind
import com.mobicode.agent.chats.ChatMeta
import com.mobicode.agent.chats.groupChats
import com.mobicode.agent.ui.S
import com.mobicode.agent.ui.shareFile
import com.mobicode.agent.ui.theme.Mobi
import com.mobicode.agent.ui.theme.Radius
import com.mobicode.agent.ui.theme.hairline
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Left column (applyInsets=false inside ModalDrawerSheet, which already pads for the system bars): new chat, search, chats grouped by date (virtualised LazyColumn), memory status, settings. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Sidebar(vm: ChatVM, onNavigate: () -> Unit, onSettings: () -> Unit, onMemory: () -> Unit, applyInsets: Boolean, modifier: Modifier = Modifier) {
    val c = Mobi.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var found by remember { mutableStateOf<List<ChatMeta>?>(null) }
    var renaming by remember { mutableStateOf<ChatMeta?>(null) }
    var deleting by remember { mutableStateOf<ChatMeta?>(null) }

    // full-text search over titles AND message bodies, debounced 200 ms
    LaunchedEffect(query) {
        if (query.isBlank()) found = null else { delay(200); found = vm.searchChats(query) }
    }
    val shown = found ?: vm.chatList
    val groups = remember(shown) { groupChats(shown, System.currentTimeMillis()) }

    fun export(m: ChatMeta, fmt: String) {
        scope.launch {
            vm.exportChat(m.id, fmt)?.let {
                shareFile(ctx, m.title + if (fmt == "json") ".json" else ".md", if (fmt == "json") "application/json" else "text/markdown", it)
            }
        }
    }

    Column(modifier.fillMaxHeight().background(c.bg).then(if (applyInsets) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Logo(size = 24.dp, contentDescription = null, tint = c.text)
            Text(S.APP, style = MaterialTheme.typography.titleMedium, color = c.text)
        }
        Row(
            Modifier.padding(horizontal = 12.dp).fillMaxWidth().clip(Radius.r8).background(c.accent)
                .clickable(role = Role.Button) { vm.newChat(); onNavigate() }.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Default.Add, null, Modifier.size(18.dp), tint = c.onAccent)
            Text(S.NEW_CHAT, style = MaterialTheme.typography.labelLarge, color = c.onAccent)
        }
        SearchField(query, { query = it }, Modifier.padding(12.dp))

        LazyColumn(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            when {
                vm.chatListLoading -> items(5) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Skeleton(Modifier.fillMaxWidth(0.7f).height(14.dp)); Skeleton(Modifier.fillMaxWidth(0.45f).height(11.dp))
                    }
                }
                groups.isEmpty() -> item {
                    Text(
                        if (query.isBlank()) S.NO_CHATS else S.NOTHING_FOUND, style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted, modifier = Modifier.padding(16.dp),
                    )
                }
                else -> groups.forEach { (group, list) ->
                    item(key = "h-${group.name}") {
                        Text(
                            group.label, style = MaterialTheme.typography.labelMedium, color = c.textMuted,
                            modifier = Modifier.padding(start = 10.dp, top = 14.dp, bottom = 4.dp).semantics { heading() },
                        )
                    }
                    items(list, key = { it.id }) { m ->
                        val isActive = m.id == vm.activeChatId
                        ChatListItem(
                            m, active = isActive, running = isActive && vm.busy,
                            failed = isActive && !vm.busy && vm.msgs.lastOrNull()?.kind == Kind.ERROR,
                            onOpen = { vm.openChat(m.id); onNavigate() },
                            onRename = { renaming = m }, onPin = { vm.pinChat(m.id, !m.pinned) },
                            onDuplicate = { vm.duplicateChat(m.id) }, onExport = { export(m, it) },
                            onArchive = { vm.archiveChat(m.id) }, onDelete = { deleting = m },
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = c.border)
        if (vm.memoryModuleOn) {
            FooterRow(onClick = { onMemory(); }) {
                Box(Modifier.size(8.dp).background(if (vm.memoryOn) c.success else c.textMuted, CircleShape))
                Text(
                    if (vm.memoryOn) S.memoryStatus(vm.memoryStats.first, vm.memoryStats.second) else S.MEMORY_OFF,
                    style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        FooterRow(onClick = { onSettings(); onNavigate() }) {
            Icon(Icons.Default.Settings, null, Modifier.size(18.dp), tint = c.textMuted)
            Text(S.SETTINGS, style = MaterialTheme.typography.bodyMedium, color = c.text)
        }
    }

    renaming?.let { m ->
        TextPromptDialog(S.RENAME, m.title, S.RENAME, S.SAVE, onConfirm = { vm.renameChat(m.id, it) }, onDismiss = { renaming = null })
    }
    deleting?.let { m ->
        ConfirmDialog(S.DELETE_CHAT_TITLE, S.DELETE_CHAT_TEXT, S.DELETE, onConfirm = { vm.deleteChat(m.id) }, onDismiss = { deleting = null }, danger = true)
    }
}

@Composable
private fun FooterRow(onClick: () -> Unit, content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = Mobi.colors
    Row(
        modifier.fillMaxWidth().background(c.surface, Radius.r8).hairline(Radius.r8).padding(start = 10.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Default.Search, null, Modifier.size(18.dp), tint = c.textMuted)
        Box(Modifier.weight(1f).padding(vertical = 10.dp)) {
            if (value.isEmpty()) Text(S.SEARCH_CHATS, style = MaterialTheme.typography.bodyMedium, color = c.textMuted)
            BasicTextField(
                value, onChange, singleLine = true, textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.text),
                cursorBrush = SolidColor(c.accent), modifier = Modifier.fillMaxWidth().semantics { this.contentDescription = S.SEARCH_CHATS },
            )
        }
        if (value.isNotEmpty()) IconAction(Icons.Default.Close, S.CANCEL, { onChange("") })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatListItem(
    meta: ChatMeta, active: Boolean, running: Boolean, failed: Boolean,
    onOpen: () -> Unit, onRename: () -> Unit, onPin: () -> Unit, onDuplicate: () -> Unit,
    onExport: (String) -> Unit, onArchive: () -> Unit, onDelete: () -> Unit,
) {
    val c = Mobi.colors
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().clip(Radius.r8).background(if (active) c.accentSoft else Color.Transparent)
                .combinedClickable(role = Role.Button, onClick = onOpen, onLongClick = { menu = true })
                .semantics { selected = active }
                .padding(start = 10.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (running) PulseDot(c.accent, size = 7.dp)
                    else if (failed) Box(Modifier.size(7.dp).background(c.danger, CircleShape))
                    if (meta.pinned) Icon(Glyphs.Pin, null, Modifier.size(12.dp), tint = c.textMuted)
                    Text(
                        meta.title, style = MaterialTheme.typography.bodyMedium, color = c.text, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                    )
                }
                if (meta.preview.isNotEmpty()) {
                    Text(meta.preview, style = MaterialTheme.typography.labelSmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Text(timeLabel(meta.lastMessageAt), style = MaterialTheme.typography.labelSmall, color = c.textMuted, modifier = Modifier.padding(start = 6.dp))
            IconAction(Icons.Default.MoreVert, S.MORE, { menu = true })
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            MenuEntry(S.RENAME) { menu = false; onRename() }
            MenuEntry(if (meta.pinned) S.UNPIN else S.PIN) { menu = false; onPin() }
            MenuEntry(S.DUPLICATE) { menu = false; onDuplicate() }
            MenuEntry(S.EXPORT_MD) { menu = false; onExport("md") }
            MenuEntry(S.EXPORT_JSON) { menu = false; onExport("json") }
            MenuEntry(S.ARCHIVE) { menu = false; onArchive() }
            MenuEntry(S.DELETE, danger = true) { menu = false; onDelete() }
        }
    }
}

@Composable
private fun MenuEntry(label: String, danger: Boolean = false, onClick: () -> Unit) {
    val c = Mobi.colors
    DropdownMenuItem(text = { Text(label, color = if (danger) c.danger else c.text) }, onClick = onClick)
}

internal fun timeLabel(ts: Long): String {
    val z = ZoneId.systemDefault()
    val d = Instant.ofEpochMilli(ts).atZone(z)
    return if (d.toLocalDate() == LocalDate.now(z)) d.format(DateTimeFormatter.ofPattern("HH:mm"))
    else d.format(DateTimeFormatter.ofPattern("d MMM", Locale("ru")))
}
