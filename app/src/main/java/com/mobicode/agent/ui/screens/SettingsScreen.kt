package com.mobicode.agent.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mobicode.agent.ChatVM
import com.mobicode.agent.ui.S
import com.mobicode.agent.ui.components.ActionButton
import com.mobicode.agent.ui.components.IconAction
import com.mobicode.agent.ui.components.SwitchRow
import com.mobicode.agent.ui.theme.Mobi
import com.mobicode.agent.ui.theme.Radius
import com.mobicode.agent.ui.theme.hairline

/**
 * Same four fields, labels and the same "Сохранить" semantics as 0.1 (writes the "agent" prefs, then onDone).
 * New: key masking, theme, module switches. Those take effect immediately and are stored separately.
 */
@Composable
fun SettingsScreen(vm: ChatVM, onDone: () -> Unit) {
    val c = Mobi.colors
    val ctx = LocalContext.current
    var key by remember { mutableStateOf(vm.prefs.apiKey) }
    var url by remember { mutableStateOf(vm.prefs.baseUrl) }
    var model by remember { mutableStateOf(vm.prefs.model) }
    var ws by remember { mutableStateOf(vm.prefs.workspace) }
    var showKey by remember { mutableStateOf(false) }
    BackHandler(onBack = onDone)

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(Icons.AutoMirrored.Filled.ArrowBack, S.CANCEL, onDone)
            Text(S.SETTINGS, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.semantics { heading() })
        }
        HorizontalDivider(color = c.border)

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Section(S.SECTION_CONNECTION) {
                    Field(S.API_KEY, key, { key = it }, if (showKey) VisualTransformation.None else PasswordVisualTransformation())
                    Text(
                        if (showKey) S.HIDE_KEY else S.SHOW_KEY, style = MaterialTheme.typography.labelMedium, color = c.accent,
                        modifier = Modifier.clickable(role = Role.Button) { showKey = !showKey }.padding(vertical = 4.dp),
                    )
                    Field(S.BASE_URL, url, { url = it }, keyboardType = KeyboardType.Uri)
                    Field(S.MODEL, model, { model = it })
                }
                Section(S.SECTION_WORKSPACE) {
                    Field(S.WORKSPACE, ws, { ws = it }, support = S.DEFAULT_PREFIX + vm.defaultWorkspace)
                    ActionButton(S.GRANT_FILES, {
                        if (Build.VERSION.SDK_INT >= 30) {
                            try {
                                ctx.startActivity(Intent("android.settings.MANAGE_APP_ALL_FILES_ACCESS_PERMISSION", Uri.parse("package:" + ctx.packageName)))
                            } catch (_: ActivityNotFoundException) { vm.events.tryEmit(S.NEEDS_ANDROID_11) }
                        } else vm.events.tryEmit(S.NEEDS_ANDROID_11)
                    })
                }
                Section(S.SECTION_LOOK) {
                    Text(S.THEME, style = MaterialTheme.typography.bodyMedium, color = c.text)
                    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Choice(S.THEME_SYSTEM, vm.themeMode == "system") { vm.setTheme("system") }
                        Choice(S.THEME_LIGHT, vm.themeMode == "light") { vm.setTheme("light") }
                        Choice(S.THEME_DARK, vm.themeMode == "dark") { vm.setTheme("dark") }
                    }
                }
                Section(S.SECTION_MODULES) {
                    SwitchRow(S.MODULE_CHATS, S.MODULE_CHATS_SUB, vm.chatsOn, { vm.setChatsEnabled(it) })
                    SwitchRow(S.MODULE_MEMORY, S.MODULE_MEMORY_SUB, vm.memoryModuleOn && vm.chatsOn, { vm.setMemoryModule(it) }, enabled = vm.chatsOn)
                    SwitchRow(S.MEMORY_LLM, S.MEMORY_LLM_SUB, vm.memoryLlm, { vm.updateMemoryLlm(it) }, enabled = vm.chatsOn && vm.memoryModuleOn)
                }
            }
        }

        HorizontalDivider(color = c.border)
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), contentAlignment = Alignment.Center) {
            Text(
                S.SAVE, style = MaterialTheme.typography.labelLarge, color = c.onAccent, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().clip(Radius.r8).background(c.accent)
                    .clickable(role = Role.Button) {
                        vm.prefs.apiKey = key; vm.prefs.baseUrl = url; vm.prefs.model = model; vm.prefs.workspace = ws
                        onDone()
                    }.padding(vertical = 14.dp),
            )
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    val c = Mobi.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = c.textMuted, modifier = Modifier.semantics { heading() })
        Column(
            Modifier.fillMaxWidth().background(c.surface, Radius.r12).hairline(Radius.r12).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) { content() }
    }
}

@Composable
private fun Field(
    label: String, value: String, onChange: (String) -> Unit,
    visual: VisualTransformation = VisualTransformation.None, keyboardType: KeyboardType = KeyboardType.Text, support: String? = null,
) {
    val c = Mobi.colors
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true, shape = Radius.r8,
        visualTransformation = visual, keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        supportingText = support?.let { { Text(it) } },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.accent, unfocusedBorderColor = c.textMuted.copy(alpha = 0.5f),
            focusedLabelColor = c.accent, cursorColor = c.accent,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = Mobi.colors
    Text(
        label, style = MaterialTheme.typography.labelLarge, color = if (selected) c.onAccent else c.text,
        modifier = Modifier.clip(Radius.pill).background(if (selected) c.accent else c.surfaceAlt)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp),
    )
}
