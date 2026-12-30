package dev.voltdm.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.DownloadTask
import dev.voltdm.app.ui.components.DownloadTaskCard
import dev.voltdm.app.ui.theme.LocalVoltPalette

private enum class MorePane(val label: String) {
    VAULT("Private Vault"),
    SETTINGS("Settings")
}

@Composable
fun VaultAndSettingsScreen(
    tasks: List<DownloadTask>,
    settings: AppSettings,
    vaultUnlocked: Boolean,
    isExpandedWidth: Boolean = false,
    onUnlockVault: (String) -> Boolean,
    onLockVault: () -> Unit,
    onSetVaultPin: (String) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onToggleTask: (DownloadTask) -> Unit,
    onInspectTask: (DownloadTask) -> Unit,
    onOpenCompletedFile: (DownloadTask) -> Unit,
    onRefreshExpiredLink: (DownloadTask) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val p = LocalVoltPalette.current
    var pane by remember { mutableStateOf(MorePane.VAULT) }
    val vaultTasks = remember(tasks) { tasks.filter { it.isVault } }
    val horizontalMargin = if (isExpandedWidth) 24.dp else 16.dp

    Column(modifier = Modifier.fillMaxSize().background(p.bg)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.surface)
                .padding(horizontal = horizontalMargin, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Vault & Engine", style = MaterialTheme.typography.headlineSmall, color = p.text)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MorePane.entries.forEach { tab ->
                    FilterChip(
                        selected = pane == tab,
                        onClick = { pane = tab },
                        label = { Text(if (tab == MorePane.VAULT) "Private Vault (${vaultTasks.size})" else tab.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.accent,
                            selectedLabelColor = p.onAccent
                        )
                    )
                }
            }
        }

        if (pane == MorePane.VAULT) {
            if (!vaultUnlocked) {
                VaultLockScreen(
                    onSubmitPin = { attempt ->
                        val ok = onUnlockVault(attempt)
                        if (!ok) onShowMessage("Incorrect PIN")
                    }
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalMargin, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Hidden from Android Gallery (.nomedia)",
                            style = MaterialTheme.typography.labelMedium,
                            color = p.textMuted,
                            modifier = Modifier.weight(1f)
                        )
                        if (settings.hasVaultPin) {
                            OutlinedButton(onClick = onLockVault, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Lock")
                            }
                        }
                    }

                    if (vaultTasks.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = p.accentText, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(10.dp))
                            Text("Private Vault is Empty", style = MaterialTheme.typography.titleMedium, color = p.text, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Enable \"Private Vault\" in New Download to hide videos or files from system apps and gallery.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = p.textMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = if (isExpandedWidth) GridCells.Adaptive(minSize = 320.dp) else GridCells.Fixed(1),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = horizontalMargin, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(vaultTasks, key = { it.id }) { task ->
                                DownloadTaskCard(
                                    task = task,
                                    onTogglePauseResume = { onToggleTask(task) },
                                    onInspect = { onInspectTask(task) },
                                    onOpenFile = { onOpenCompletedFile(task) },
                                    onRefreshExpiredLink = { onRefreshExpiredLink(task) }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Box(modifier = Modifier.fillMaxSize().widthIn(max = 640.dp)) {
                    SettingsPane(
                        settings = settings,
                        onSetVaultPin = onSetVaultPin,
                        onUpdateSettings = onUpdateSettings,
                        onShowMessage = onShowMessage
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultLockScreen(onSubmitPin: (String) -> Unit) {
    val p = LocalVoltPalette.current
    var pin by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Rounded.Lock, contentDescription = null, tint = p.accentText, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text("Vault Locked", style = MaterialTheme.typography.headlineSmall, color = p.text)
        Spacer(Modifier.height(6.dp))
        Text("Enter your Vault PIN to access hidden downloads", style = MaterialTheme.typography.bodyMedium, color = p.textMuted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = { if (it.length <= 8) pin = it },
            label = { Text("Vault PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = p.accent,
                unfocusedBorderColor = p.borderInput,
                focusedTextColor = p.text,
                unfocusedTextColor = p.text
            )
        )
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = { onSubmitPin(pin) },
            colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
            modifier = Modifier.defaultMinSize(minWidth = 180.dp, minHeight = 48.dp)
        ) {
            Text("Unlock Vault", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SettingsPane(
    settings: AppSettings,
    onSetVaultPin: (String) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val p = LocalVoltPalette.current
    var pinDraft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(color = p.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.border(1.dp, p.border, RoundedCornerShape(14.dp))) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = p.accentText)
                    Text("Turbo Transfer Engine", style = MaterialTheme.typography.titleMedium, color = p.text)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Default Connections", style = MaterialTheme.typography.bodyMedium, color = p.text)
                    Text("${settings.defaultThreads} / 32", style = MaterialTheme.typography.labelSmall, color = p.accentText, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = settings.defaultThreads.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(defaultThreads = v.toInt().coerceIn(1, 32)) } },
                    valueRange = 1f..32f,
                    steps = 30,
                    colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent)
                )

                SettingToggleRow("Smart Auto-Retry & HTTP 429 Backoff", settings.smartAutoRetry) { v ->
                    onUpdateSettings { it.copy(smartAutoRetry = v) }
                }
                SettingToggleRow("Wi-Fi Only by Default", settings.wifiOnlyDefault) { v ->
                    onUpdateSettings { it.copy(wifiOnlyDefault = v) }
                }
                SettingToggleRow("Clipboard URL Auto-Detector", settings.clipboardMonitorEnabled) { v ->
                    onUpdateSettings { it.copy(clipboardMonitorEnabled = v) }
                }
            }
        }

        Surface(color = p.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.border(1.dp, p.border, RoundedCornerShape(14.dp))) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = p.success)
                    Text("Adblock & Privacy Browser", style = MaterialTheme.typography.titleMedium, color = p.text)
                }
                SettingToggleRow("Block Ads & Trackers", settings.adBlockEnabled) { v ->
                    onUpdateSettings { it.copy(adBlockEnabled = v) }
                }
                SettingToggleRow("Block Popups & Redirects", settings.popupBlockEnabled) { v ->
                    onUpdateSettings { it.copy(popupBlockEnabled = v) }
                }
                SettingToggleRow("Force Dark Pages in Browser", settings.darkWebCssEnabled) { v ->
                    onUpdateSettings { it.copy(darkWebCssEnabled = v) }
                }
            }
        }

        Surface(color = p.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.border(1.dp, p.border, RoundedCornerShape(14.dp))) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = p.accentText)
                    Text("Vault PIN & Appearance", style = MaterialTheme.typography.titleMedium, color = p.text)
                }
                SettingToggleRow("Use Light Crisp Theme", settings.useLightTheme) { v ->
                    onUpdateSettings { it.copy(useLightTheme = v) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = pinDraft,
                        onValueChange = { if (it.length <= 8) pinDraft = it },
                        label = { Text(if (!settings.hasVaultPin) "Set Vault PIN" else "Change / Clear PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = p.accent,
                            unfocusedBorderColor = p.borderInput,
                            focusedTextColor = p.text,
                            unfocusedTextColor = p.text
                        )
                    )
                    Button(
                        onClick = {
                            onSetVaultPin(pinDraft.trim())
                            onShowMessage(if (pinDraft.isBlank()) "Vault PIN cleared" else "Vault PIN hashed & saved")
                            pinDraft = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(if (pinDraft.isBlank() && settings.hasVaultPin) "Clear" else "Save")
                    }
                }
                Text(
                    "Zero battery drain: VoltDM keeps zero background service or idle notification running when nothing is downloading.",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.textMuted
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalVoltPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = p.text, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
