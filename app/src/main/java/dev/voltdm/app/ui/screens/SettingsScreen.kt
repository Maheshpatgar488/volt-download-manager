package dev.voltdm.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.StorageStats
import dev.voltdm.app.ui.theme.VoltNumericStyles
import dev.voltdm.app.ui.theme.voltSemantics
import dev.voltdm.app.ui.theme.voltSpacing
import dev.voltdm.app.util.Formatters

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    storageStats: StorageStats,
    isExpandedWidth: Boolean = false,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSetVaultPin: (String) -> Unit,
    onOpenScheduler: () -> Unit,
    onExportAllLinks: () -> String,
    onShowMessage: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val sem = MaterialTheme.voltSemantics
    val sp = MaterialTheme.voltSpacing
    val clipboard = LocalClipboardManager.current
    val horizontalGutter = if (isExpandedWidth) sp.screenGutterExpanded else sp.screenGutterCompact

    var showPinDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(cs.background)) {
        Surface(color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = horizontalGutter, vertical = sp.sm)) {
                Text("Settings", style = MaterialTheme.typography.headlineSmall, color = cs.onSurface)
                Text(
                    "Engine, network guards, browser privacy, Vault PIN, and appearance",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = horizontalGutter,
                end = horizontalGutter,
                top = sp.md,
                bottom = sp.xl
            ),
            verticalArrangement = Arrangement.spacedBy(sp.md)
        ) {
            // Appearance
            item(key = "sec_appearance") {
                SettingsGroupCard(title = "Appearance", icon = Icons.Rounded.LightMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = sp.touchTarget),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Theme palette", style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
                        Row(horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
                            FilterChip(
                                selected = !settings.useLightTheme,
                                onClick = { onUpdateSettings { it.copy(useLightTheme = false) } },
                                label = { Text("Dark") },
                                modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                            )
                            FilterChip(
                                selected = settings.useLightTheme,
                                onClick = { onUpdateSettings { it.copy(useLightTheme = true) } },
                                label = { Text("Light") },
                                modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                            )
                        }
                    }
                    HorizontalDivider(color = cs.outlineVariant)
                    SettingsSwitchRow(
                        title = "Force Dark Web CSS",
                        subtitle = "Apply dark contrast styling to bright websites",
                        checked = settings.darkWebCssEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(darkWebCssEnabled = v) } }
                    )
                }
            }

            // Connections & Downloads
            item(key = "sec_downloads") {
                SettingsGroupCard(title = "Downloads & Connections", icon = Icons.Rounded.Tune) {
                    Column(verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Default connections", style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
                            Text("${settings.defaultThreads}x", style = VoltNumericStyles.statCounter, color = cs.primary)
                        }
                        Slider(
                            value = settings.defaultThreads.toFloat(),
                            onValueChange = { v -> onUpdateSettings { it.copy(defaultThreads = v.toInt().coerceIn(1, 32)) } },
                            valueRange = 1f..32f,
                            steps = 30
                        )
                    }
                    HorizontalDivider(color = cs.outlineVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Concurrent active transfers", style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
                            Text("${settings.maxConcurrentDownloads}", style = VoltNumericStyles.statCounter, color = cs.primary)
                        }
                        Slider(
                            value = settings.maxConcurrentDownloads.toFloat(),
                            onValueChange = { v -> onUpdateSettings { it.copy(maxConcurrentDownloads = v.toInt().coerceIn(1, 8)) } },
                            valueRange = 1f..8f,
                            steps = 6
                        )
                    }
                    HorizontalDivider(color = cs.outlineVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, tint = cs.primary, modifier = Modifier.size(sp.iconSm))
                            Text("Global speed limit", style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(sp.xs),
                            verticalArrangement = Arrangement.spacedBy(sp.xs)
                        ) {
                            listOf(
                                0 to "Unlimited",
                                512 to "512 KB/s",
                                2048 to "2 MB/s",
                                5120 to "5 MB/s",
                                10240 to "10 MB/s"
                            ).forEach { (kbps, label) ->
                                FilterChip(
                                    selected = settings.globalSpeedLimitKbps == kbps,
                                    onClick = { onUpdateSettings { it.copy(globalSpeedLimitKbps = kbps) } },
                                    label = { Text(label) },
                                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = cs.outlineVariant)
                    SettingsSwitchRow(
                        title = "Wi-Fi-only guard by default",
                        subtitle = "Auto-pause active guarded tasks on cellular data",
                        checked = settings.wifiOnlyDefault,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(wifiOnlyDefault = v) } }
                    )
                    HorizontalDivider(color = cs.outlineVariant)
                    SettingsSwitchRow(
                        title = "Smart auto-retry backoff",
                        subtitle = "Respect HTTP 429 / 503 Retry-After headers",
                        checked = settings.smartAutoRetry,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(smartAutoRetry = v) } }
                    )
                    HorizontalDivider(color = cs.outlineVariant)
                    SettingsSwitchRow(
                        title = "Clipboard URL detection",
                        subtitle = "Offer quick-add banner for copied download links",
                        checked = settings.clipboardMonitorEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(clipboardMonitorEnabled = v) } }
                    )
                }
            }

            // Scheduler & Browser
            item(key = "sec_browser_schedule") {
                SettingsGroupCard(title = "Browser & Scheduler", icon = Icons.Rounded.Shield) {
                    SettingsSwitchRow(
                        title = "Ad & tracker blocker",
                        subtitle = "Block known ad hosts before download snippets trigger",
                        checked = settings.adBlockEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(adBlockEnabled = v) } }
                    )
                    HorizontalDivider(color = cs.outlineVariant)
                    SettingsSwitchRow(
                        title = "Popup window blocker",
                        subtitle = "Prevent scripted new-window popups in WebView tabs",
                        checked = settings.popupBlockEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(popupBlockEnabled = v) } }
                    )
                    HorizontalDivider(color = cs.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = sp.touchTarget)
                            .semantics { role = Role.Button }
                            .clickable(onClick = onOpenScheduler),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(sp.xs)
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = cs.secondary, modifier = Modifier.size(sp.iconMd))
                            Column {
                                Text("Overnight Scheduler", style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
                                Text(
                                    if (settings.scheduleEnabled) {
                                        "Active ${Formatters.minuteOfDay(settings.scheduleStartMinute)} → ${Formatters.minuteOfDay(settings.scheduleEndMinute)}"
                                    } else {
                                        "Disabled"
                                    },
                                    style = VoltNumericStyles.inlineMetric,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                        Text("Configure", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                    }
                }
            }

            // Private Vault Security
            item(key = "sec_vault") {
                SettingsGroupCard(title = "Private Vault Security", icon = Icons.Rounded.Lock) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (settings.hasVaultPin) "Vault PIN is set (SHA-256 salted)" else "No Vault PIN configured",
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (settings.hasVaultPin) sem.success else cs.onSurface
                            )
                            Text(
                                "Vault items seal via Keystore AES-256-GCM at rest",
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { showPinDialog = true },
                            modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                        ) {
                            Text(if (settings.hasVaultPin) "Change / Clear" else "Set PIN")
                        }
                    }
                    HorizontalDivider(color = cs.outlineVariant)
                    SettingsSwitchRow(
                        title = "Auto-lock Vault on background",
                        subtitle = "Clear preview cache and lock Vault when leaving app",
                        checked = settings.vaultAutoLockOnBackground,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(vaultAutoLockOnBackground = v) } }
                    )
                }
            }

            // Storage & Export
            item(key = "sec_storage") {
                SettingsGroupCard(title = "Storage & Utilities", icon = Icons.Rounded.Storage) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("VoltDM local storage", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                        Text(Formatters.bytes(storageStats.voltUsedBytes), style = VoltNumericStyles.inlineMetric, color = cs.onSurface)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Available device space", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                        Text(
                            "${Formatters.bytes(storageStats.freeBytes)} / ${Formatters.bytes(storageStats.totalBytes)}",
                            style = VoltNumericStyles.inlineMetric,
                            color = cs.onSurface
                        )
                    }
                    HorizontalDivider(color = cs.outlineVariant)
                    OutlinedButton(
                        onClick = {
                            val text = onExportAllLinks()
                            if (text.isBlank()) {
                                onShowMessage("No download links to export")
                            } else {
                                clipboard.setText(AnnotatedString(text))
                                onShowMessage("Copied ${text.lines().size} URLs to clipboard")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(sp.iconMd))
                        Spacer(Modifier.width(sp.xs))
                        Text("Export all transfer URLs")
                    }
                }
            }

            // About
            item(key = "sec_about") {
                SettingsGroupCard(title = "About VoltDM", icon = Icons.Rounded.Info) {
                    Text("VoltDM v1.0.1 • Native Kotlin + Jetpack Compose", style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
                    Text(
                        "Pure-Kotlin 32-connection segmented HTTP downloader, AES-128 HLS muxer, Keystore AES-256-GCM Vault, and tracker-filtering WebView.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (settings.hasVaultPin) "Update or Clear Vault PIN" else "Set Vault PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(sp.sm)) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 12 && it.all(Char::isDigit)) { newPin = it; pinError = null } },
                        label = { Text("Enter 4–12 digits (leave blank to clear)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    pinError?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = sem.danger) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newPin.isNotEmpty() && newPin.length < 4) {
                            pinError = "PIN must be at least 4 digits"
                        } else {
                            onSetVaultPin(newPin)
                            showPinDialog = false
                            onShowMessage(if (newPin.isEmpty()) "Vault PIN cleared" else "Vault PIN saved")
                        }
                    },
                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showPinDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val sp = MaterialTheme.voltSpacing
    Surface(
        color = cs.surfaceContainerLowest,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(sp.md),
            verticalArrangement = Arrangement.spacedBy(sp.sm)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
                Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(sp.iconMd))
                Text(title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val sp = MaterialTheme.voltSpacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = sp.touchTarget)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = sp.xxs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = sp.sm)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
