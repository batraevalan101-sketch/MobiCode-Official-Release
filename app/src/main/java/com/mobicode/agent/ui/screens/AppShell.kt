package com.mobicode.agent.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.mobicode.agent.ChatVM
import com.mobicode.agent.ui.S
import com.mobicode.agent.ui.components.CommandPalette
import com.mobicode.agent.ui.components.MemoryPanel
import com.mobicode.agent.ui.components.PaletteAction
import com.mobicode.agent.ui.components.Sidebar
import com.mobicode.agent.ui.theme.Mobi
import kotlinx.coroutines.launch

/**
 * Responsive shell.
 *  • chats module off      → the single-screen layout of 0.1 (no sidebar, no drawer)
 *  • width ≥ 840dp (tablet / foldable / landscape) → sidebar 280 | chat (max 760) | memory panel 320 (collapsible)
 *  • narrower              → chat full width, sidebar in a drawer, memory panel in a bottom sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppShell(vm: ChatVM, onSettings: () -> Unit) {
    val c = Mobi.colors
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.events.collect { snackbar.showSnackbar(it) } }

    var palette by remember { mutableStateOf(false) }
    var memorySheet by remember { mutableStateOf(false) }
    var sidePanel by rememberSaveable { mutableStateOf(vm.features.sidePanelOpen) }
    LaunchedEffect(sidePanel) { vm.features.sidePanelOpen = sidePanel }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(c.bg).onPreviewKeyEvent { e ->
            if (e.type == KeyEventType.KeyDown && e.key == Key.K && (e.isCtrlPressed || e.isMetaPressed)) { palette = true; true } else false
        },
    ) {
        val wide = maxWidth >= 840.dp
        val openMemory: () -> Unit = { if (wide) sidePanel = !sidePanel else memorySheet = true }

        val actions = buildList {
            add(PaletteAction(S.NEW_CHAT) { vm.newChat() })
            add(PaletteAction(S.SETTINGS) { onSettings() })
            if (vm.chatsOn && vm.memoryModuleOn) {
                add(PaletteAction("${S.MEMORY}: панель") { if (wide) sidePanel = true else memorySheet = true })
                add(PaletteAction(if (vm.memoryOn) "${S.MEMORY}: выключить" else "${S.MEMORY}: включить") {
                    // switching ON needs the one-time consent, which lives in the panel
                    if (vm.memoryOn) vm.setMemoryEnabled(false)
                    else if (vm.memoryConsented) vm.setMemoryEnabled(true)
                    else if (wide) sidePanel = true else memorySheet = true
                })
            }
            add(PaletteAction("${S.THEME}: ${S.THEME_SYSTEM.lowercase()}") { vm.setTheme("system") })
            add(PaletteAction("${S.THEME}: ${S.THEME_LIGHT.lowercase()}") { vm.setTheme("light") })
            add(PaletteAction("${S.THEME}: ${S.THEME_DARK.lowercase()}") { vm.setTheme("dark") })
        }

        when {
            !vm.chatsOn -> ChatPane(vm, wide = false, onMenu = null, onSettings = onSettings, onMemory = {}, onPalette = { palette = true })
            wide -> Row(Modifier.fillMaxSize()) {
                Sidebar(vm, onNavigate = {}, onSettings = onSettings, onMemory = { openMemory() }, applyInsets = true, modifier = Modifier.width(280.dp))
                VerticalDivider(color = c.border)
                ChatPane(vm, wide = true, onMenu = null, onSettings = onSettings, onMemory = { openMemory() }, onPalette = { palette = true }, modifier = Modifier.weight(1f))
                if (sidePanel && vm.memoryModuleOn) {
                    VerticalDivider(color = c.border)
                    MemoryPanel(vm, Modifier.width(320.dp).fillMaxHeight().background(c.bg).statusBarsPadding(), applyInsets = true)
                }
            }
            else -> {
                val drawer = rememberDrawerState(DrawerValue.Closed)
                BackHandler(enabled = drawer.isOpen) { scope.launch { drawer.close() } }
                ModalNavigationDrawer(
                    drawerState = drawer,
                    drawerContent = {
                        ModalDrawerSheet(drawerContainerColor = c.bg, modifier = Modifier.widthIn(max = 320.dp)) {
                            Sidebar(
                                vm, onNavigate = { scope.launch { drawer.close() } }, onSettings = onSettings,
                                onMemory = { scope.launch { drawer.close() }; memorySheet = true }, applyInsets = false,
                            )
                        }
                    },
                ) {
                    ChatPane(vm, wide = false, onMenu = { scope.launch { drawer.open() } }, onSettings = onSettings, onMemory = { memorySheet = true }, onPalette = { palette = true })
                }
            }
        }

        // toasts: stacked bottom-right, above the keyboard
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomEnd).navigationBarsPadding().imePadding().padding(16.dp))
        if (palette) CommandPalette(vm, actions) { palette = false }
        if (memorySheet && !wide && vm.chatsOn) {
            ModalBottomSheet(onDismissRequest = { memorySheet = false }, containerColor = c.surface) { MemoryPanel(vm) }
        }
    }
}
