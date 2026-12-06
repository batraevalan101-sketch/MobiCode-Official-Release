package com.mobicode.agent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mobicode.agent.ui.screens.AppShell
import com.mobicode.agent.ui.screens.SettingsScreen
import com.mobicode.agent.ui.theme.MobiTheme

/**
 * Entry point (same class name and exported MAIN/LAUNCHER activity as 0.1).
 * The 0.1 composables (ChatScreen, MsgBubble, SettingsScreen) were presentation-only and are replaced by ui/screens + ui/components.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { App() }
    }
}

@Composable
fun App() {
    val vm: ChatVM = viewModel()
    MobiTheme(vm.themeMode) {
        var settings by rememberSaveable { mutableStateOf(false) }
        if (settings) SettingsScreen(vm, onDone = { settings = false })
        else AppShell(vm, onSettings = { settings = true })
    }
}
