package com.mobicode.agent.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mobicode.agent.ChatVM
import com.mobicode.agent.memory.MemoryEntry
import com.mobicode.agent.ui.S
import com.mobicode.agent.ui.shareFile
import com.mobicode.agent.ui.theme.Mobi
import com.mobicode.agent.ui.theme.Radius
import com.mobicode.agent.ui.theme.hairline

/** Right column on wide screens / bottom sheet on phones. Everything about "what the model is told about my past chats". */
@Composable
fun MemoryPanel(vm: ChatVM, modifier: Modifier = Modifier, applyInsets: Boolean = false) {
    val c = Mobi.colors
    val ctx = LocalContext.current
    var consent by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MemoryEntry?>(null) }
    val chat = vm.activeMeta

    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).then(if (applyInsets) Modifier.navigationBarsPadding() else Modifier).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(S.MEMORY, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.semantics { heading() })

        // explicit status – no illusions about whether memory is in use
        Text(
            if (vm.memoryOn) S.memoryStatus(vm.memoryStats.first, vm.memoryStats.second) else S.MEMORY_OFF,
            style = MaterialTheme.typography.labelLarge, color = if (vm.memoryOn) c.success else c.warning,
            modifier = Modifier.fillMaxWidth().background(if (vm.memoryOn) c.accentSoft else c.surfaceAlt, Radius.r8).padding(12.dp),
        )

        SwitchRow(S.MEMORY_ON_TITLE, null, vm.memoryOn, { want ->
            if (want && !vm.memoryConsented) consent = true else vm.setMemoryEnabled(want)
        })
        SwitchRow(
            S.MEMORY_THIS_CHAT, null, chat?.memoryEnabled != false,
            { on -> chat?.let { vm.setChatMemory(it.id, on) } }, enabled = vm.memoryOn && chat != null,
        )
        HorizontalDivider(color = c.border)

        Text(S.MEMORY_SOURCES, style = MaterialTheme.typography.labelMedium, color = c.textMuted, modifier = Modifier.semantics { heading() })
        if (vm.memoryEntries.isEmpty()) {
            Text(S.MEMORY_EMPTY, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        } else vm.memoryEntries.forEach { e ->
            Column(Modifier.fillMaxWidth().background(c.surface, Radius.r12).hairline(Radius.r12).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(e.title, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(timeLabel(e.updatedAt), style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                Text(e.summary, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 4, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SwitchRow("В памяти", null, e.enabled, { vm.setSourceEnabled(e.chatId, it) }, Modifier.weight(1f))
                    IconAction(Icons.Default.Create, S.EDIT, { editing = e })
                    IconAction(Icons.Default.Delete, S.DELETE, { vm.removeSource(e.chatId) })
                }
            }
        }

        ActionButton(S.MEMORY_REBUILD, { vm.rebuildMemory() })
        ActionButton(S.MEMORY_EXPORT, { shareFile(ctx, "mobicode-memory.json", "application/json", vm.exportMemory()) })
        ActionButton(S.MEMORY_CLEAR, { confirmClear = true }, danger = true)
        Text(S.MEMORY_PRIVACY, style = MaterialTheme.typography.labelSmall, color = c.textMuted)
    }

    if (consent) {
        AlertDialog(
            onDismissRequest = { consent = false }, shape = Radius.r16,
            title = { Text(S.MEMORY_CONSENT_TITLE) }, text = { Text(S.MEMORY_CONSENT_TEXT, color = c.textMuted) },
            confirmButton = {
                TextButton(onClick = { consent = false; vm.consentToMemory(); vm.setMemoryEnabled(true); vm.rebuildMemory() }) {
                    Text(S.MEMORY_ENABLE, color = c.accent)
                }
            },
            dismissButton = { TextButton(onClick = { consent = false }) { Text(S.CANCEL, color = c.textMuted) } },
        )
    }
    if (confirmClear) ConfirmDialog(S.MEMORY_CLEAR, S.MEMORY_CLEAR_TEXT, S.DELETE, { vm.clearMemory() }, { confirmClear = false }, danger = true)
    editing?.let { e ->
        TextPromptDialog(S.MEMORY_EDIT_TITLE, e.summary, e.title, S.SAVE, { vm.editSource(e.chatId, it) }, { editing = null }, singleLine = false)
    }
}
