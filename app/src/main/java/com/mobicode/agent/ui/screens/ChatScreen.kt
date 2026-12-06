package com.mobicode.agent.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mobicode.agent.ChatVM
import com.mobicode.agent.chats.UiItem
import com.mobicode.agent.chats.buildUiItems
import com.mobicode.agent.ui.S
import com.mobicode.agent.ui.components.EmptyState
import com.mobicode.agent.ui.components.IconAction
import com.mobicode.agent.ui.components.InputBar
import com.mobicode.agent.ui.components.MessageItem
import com.mobicode.agent.ui.components.WorkingIndicator
import com.mobicode.agent.ui.theme.LocalReducedMotion
import com.mobicode.agent.ui.theme.Mobi
import com.mobicode.agent.ui.theme.Radius
import com.mobicode.agent.ui.theme.hairline

private val ContentMaxWidth = 760.dp

/** Centre column: top bar, message log (aria "log" ≈ polite live region on the busy indicator), input. */
@Composable
fun ChatPane(
    vm: ChatVM, wide: Boolean, onMenu: (() -> Unit)?, onSettings: () -> Unit,
    onMemory: () -> Unit, onPalette: () -> Unit, modifier: Modifier = Modifier,
) {
    val c = Mobi.colors
    val reduced = LocalReducedMotion.current
    val clipboard = LocalClipboardManager.current
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    val items = buildUiItems(vm.msgs, vm.memoryUses)
    val total = items.size + if (vm.busy) 1 else 0
    // restored history appears instantly; only messages that arrive while you watch are animated
    val animateFrom = remember(vm.activeChatId) { vm.msgs.size }

    LaunchedEffect(vm.activeChatId) { if (vm.msgs.isNotEmpty()) listState.scrollToItem(maxOf(0, total - 1)) }
    LaunchedEffect(total) {
        if (total > 0) { if (reduced) listState.scrollToItem(total - 1) else listState.animateScrollToItem(total - 1) }   // same as 0.1
    }

    val copy: (String) -> Unit = { clipboard.setText(AnnotatedString(it)); vm.events.tryEmit(S.COPIED) }
    val send: () -> Unit = { vm.send(input); if (vm.busy) input = "" }      // keep the text when the request was refused (e.g. no API key yet)

    Column(modifier.fillMaxSize().background(c.bg)) {
        TopBar(vm, wide, onMenu, onSettings, onMemory, onPalette)

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            if (vm.msgs.isEmpty()) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyState(onPrompt = { input = it })
                }
            } else {
                LazyColumn(
                    state = listState, modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(items, key = { it.key }) { item ->
                        MessageItem(
                            item, animate = itemIndex(item) >= animateFrom, canAct = !vm.busy,
                            onCopy = copy, onReuse = { input = it }, onRepeat = { vm.send(it) },
                        )
                    }
                    if (vm.busy) item(key = "working") { WorkingIndicator() }
                }
            }
        }

        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 12.dp).navigationBarsPadding().imePadding(), contentAlignment = Alignment.BottomCenter) {
            InputBar(
                value = input, onValueChange = { input = it }, busy = vm.busy, onSend = send, onStop = { vm.stop() }, onPalette = onPalette,
                showForgetOnce = vm.memoryActive || (vm.chatsOn && vm.memoryOn && vm.skipMemoryOnce),
                forgetOnce = vm.skipMemoryOnce, onForgetOnce = { vm.skipMemoryOnce = it },
                modifier = Modifier.widthIn(max = ContentMaxWidth),
            )
        }
    }
}

private fun itemIndex(i: UiItem): Int = when (i) {
    is UiItem.User -> i.index; is UiItem.Assistant -> i.index; is UiItem.Tool -> i.index; is UiItem.Error -> i.index
}

@Composable
private fun TopBar(vm: ChatVM, wide: Boolean, onMenu: (() -> Unit)?, onSettings: () -> Unit, onMemory: () -> Unit, onPalette: () -> Unit) {
    val c = Mobi.colors
    val noKey = vm.prefs.apiKey.isBlank()
    val memoryPart = if (vm.chatsOn && vm.memoryModuleOn) " · " + (if (vm.memoryOn) S.memoryStatus(vm.memoryStats.first, vm.memoryStats.second) else S.MEMORY_OFF) else ""
    Column(Modifier.fillMaxWidth().background(c.bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onMenu != null) IconAction(Icons.Default.Menu, S.MENU, onMenu) else Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    vm.activeMeta?.title ?: S.APP, style = MaterialTheme.typography.titleSmall, color = c.text,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() },
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // model status: warning = not configured, accent = working, green = ready
                    Box(Modifier.size(7.dp).background(if (noKey) c.warning else if (vm.busy) c.accent else c.success, CircleShape))
                    Text(
                        (if (noKey) S.MODEL_NO_KEY else vm.prefs.model) + memoryPart,
                        style = MaterialTheme.typography.labelSmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            if (wide && vm.chatsOn && vm.memoryModuleOn) {
                Text(
                    if (vm.memoryOn) "${S.MEMORY}: вкл" else "${S.MEMORY}: выкл", style = MaterialTheme.typography.labelMedium,
                    color = if (vm.memoryOn) c.text else c.textMuted,
                    modifier = Modifier.background(if (vm.memoryOn) c.accentSoft else c.surfaceAlt, Radius.pill).hairline(Radius.pill)
                        .clickable(onClick = onMemory).padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            IconAction(Icons.Default.Search, S.PALETTE, onPalette)
            IconAction(Icons.Default.Add, S.NEW_CHAT, { vm.newChat() })
            IconAction(Icons.Default.Settings, S.SETTINGS, onSettings)
        }
        HorizontalDivider(color = c.border)
    }
}
