package dev.voltdm.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import dev.voltdm.app.model.AdBlockLevel
import dev.voltdm.app.model.AppSettings
import dev.voltdm.app.model.CookieBlockMode
import dev.voltdm.app.model.DohMode
import dev.voltdm.app.model.DohProvider
import dev.voltdm.app.model.HttpsMode
import dev.voltdm.app.model.PopupBlockMode
import dev.voltdm.app.model.SearchEngine
import dev.voltdm.app.model.StorageStats
import dev.voltdm.app.ui.components.MonochromeFilterPill
import dev.voltdm.app.ui.theme.VoltAccentOption
import dev.voltdm.app.ui.theme.VoltNumericStyles
import dev.voltdm.app.ui.theme.VoltThemeMode
import dev.voltdm.app.ui.theme.voltSpacing
import dev.voltdm.app.ui.theme.voltTokens
import dev.voltdm.app.util.Formatters
import kotlin.math.roundToInt

/**
 * Step 4.6: Settings & Engine Controls
 * Grouped bg-surface cards with 1px border-subtle:
 * - Appearance: Theme mode (System / Light / Dark) + Accent toggle (Signal Orange / Precision Cobalt)
 * - Engine: Max concurrent downloads (1-10), default threads (1-16 / 32), buffer size, auto-retry count
 * - Bandwidth & Network: Global speed limiter, Wi-Fi-only, Roaming pause, Proxy (HTTP/SOCKS5)
 * - Automation & Storage: Clipboard monitor, browser intent handler, default save path, SAF storage info
 * - Private Vault Security & Native Runtime About info.
 */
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
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    val clipboard = LocalClipboardManager.current
    val horizontalGutter = if (isExpandedWidth) sp.screenGutterExpanded else sp.screenGutterCompact

    var showPinDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(t.bgCanvas)) {
        Surface(color = t.bgCanvas, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = horizontalGutter, vertical = sp.sm)) {
                Text("Settings", style = MaterialTheme.typography.headlineSmall, color = t.textPrimary)
                Text(
                    "Engine, network, proxy, automation, and Vault security",
                    style = MaterialTheme.typography.bodyMedium,
                    color = t.textSecondary
                )
            }
        }
        HorizontalDivider(thickness = sp.hairline, color = t.borderSubtle)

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
            // Appearance (System / Light / Dark + Signal Orange / Precision Cobalt)
            item(key = "sec_appearance") {
                SettingsGroupCard(title = "Appearance", icon = Icons.Rounded.LightMode) {
                    Text("Theme mode", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(sp.xs),
                        verticalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        VoltThemeMode.entries.forEach { mode ->
                            MonochromeFilterPill(
                                label = mode.label,
                                selected = settings.themeMode == mode.name,
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(
                                            themeMode = mode.name,
                                            useLightTheme = (mode == VoltThemeMode.LIGHT)
                                        )
                                    }
                                }
                            )
                        }
                    }
                    HorizontalDivider(color = t.borderSubtle)
                    Text("Brand accent", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(sp.xs),
                        verticalArrangement = Arrangement.spacedBy(sp.xs)
                    ) {
                        VoltAccentOption.entries.forEach { accent ->
                            MonochromeFilterPill(
                                label = accent.label,
                                selected = settings.accentOption == accent.name,
                                onClick = { onUpdateSettings { it.copy(accentOption = accent.name) } }
                            )
                        }
                    }
                    HorizontalDivider(color = t.borderSubtle)
                    SettingsSwitchRow(
                        title = "Force Dark Web CSS",
                        subtitle = "Apply dark contrast styling to bright websites",
                        checked = settings.darkWebCssEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(darkWebCssEnabled = v) } }
                    )
                }
            }

            // Engine Controls
            item(key = "sec_engine") {
                SettingsGroupCard(title = "Engine", icon = Icons.Rounded.Tune) {
                    Column(verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Max concurrent downloads", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                            Text("${settings.maxConcurrentDownloads}", style = VoltNumericStyles.statCounter, color = t.accentPrimary)
                        }
                        Slider(
                            value = settings.maxConcurrentDownloads.toFloat(),
                            onValueChange = { v -> onUpdateSettings { it.copy(maxConcurrentDownloads = v.roundToInt().coerceIn(1, 10)) } },
                            valueRange = 1f..10f,
                            steps = 0,
                            colors = SliderDefaults.colors(
                                thumbColor = t.accentPrimary,
                                activeTrackColor = t.accentPrimary,
                                inactiveTrackColor = t.bgElevated
                            )
                        )
                    }
                    HorizontalDivider(color = t.borderSubtle)
                    Column(verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Default thread count", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                            Text("${settings.defaultThreads}x", style = VoltNumericStyles.statCounter, color = t.accentPrimary)
                        }
                        Slider(
                            value = settings.defaultThreads.toFloat(),
                            onValueChange = { v -> onUpdateSettings { it.copy(defaultThreads = v.roundToInt().coerceIn(1, 32)) } },
                            valueRange = 1f..32f,
                            steps = 0,
                            colors = SliderDefaults.colors(
                                thumbColor = t.accentPrimary,
                                activeTrackColor = t.accentPrimary,
                                inactiveTrackColor = t.bgElevated
                            )
                        )
                    }
                    HorizontalDivider(color = t.borderSubtle)
                    Column(verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                        Text("I/O buffer size", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.xs), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                            listOf(32, 64, 128, 256).forEach { kb ->
                                MonochromeFilterPill(
                                    label = "$kb KB",
                                    selected = settings.bufferSizeKb == kb,
                                    onClick = { onUpdateSettings { it.copy(bufferSizeKb = kb) } }
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = t.borderSubtle)
                    Column(verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Auto-retry attempts", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                            Text("${settings.autoRetryCount}x", style = VoltNumericStyles.statCounter, color = t.textPrimary)
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.xs), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                            listOf(0, 1, 3, 5, 10).forEach { count ->
                                MonochromeFilterPill(
                                    label = if (count == 0) "Off" else "${count}x",
                                    selected = settings.autoRetryCount == count,
                                    onClick = { onUpdateSettings { it.copy(autoRetryCount = count, smartAutoRetry = count > 0) } }
                                )
                            }
                        }
                    }
                }
            }

            // Bandwidth & Network
            item(key = "sec_network") {
                SettingsGroupCard(title = "Bandwidth & Network", icon = Icons.Rounded.Speed) {
                    Column(verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                        Text("Global speed limiter", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.xs), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                            listOf(
                                0 to "Unlimited",
                                512 to "512 KB/s",
                                2048 to "2 MB/s",
                                5120 to "5 MB/s",
                                10240 to "10 MB/s"
                            ).forEach { (kbps, label) ->
                                MonochromeFilterPill(
                                    label = label,
                                    selected = settings.globalSpeedLimitKbps == kbps,
                                    onClick = { onUpdateSettings { it.copy(globalSpeedLimitKbps = kbps) } }
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = t.borderSubtle)
                    SettingsSwitchRow(
                        title = "Wi-Fi-only guard",
                        subtitle = "Auto-pause guarded tasks on cellular data",
                        checked = settings.wifiOnlyDefault,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(wifiOnlyDefault = v) } }
                    )
                    HorizontalDivider(color = t.borderSubtle)
                    SettingsSwitchRow(
                        title = "Roaming pause",
                        subtitle = "Pause all active transfers automatically when roaming",
                        checked = settings.roamingPauseEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(roamingPauseEnabled = v) } }
                    )
                    HorizontalDivider(color = t.borderSubtle)
                    SettingsSwitchRow(
                        title = "Enable Proxy (${settings.proxyType})",
                        subtitle = "Route engine sockets through HTTP or SOCKS5 proxy",
                        checked = settings.proxyEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(proxyEnabled = v) } }
                    )
                    if (settings.proxyEnabled) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.xs), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                            listOf("HTTP", "SOCKS5").forEach { pType ->
                                MonochromeFilterPill(
                                    label = pType,
                                    selected = settings.proxyType == pType,
                                    onClick = { onUpdateSettings { it.copy(proxyType = pType) } }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(sp.xs), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = settings.proxyHost,
                                onValueChange = { host -> onUpdateSettings { it.copy(proxyHost = host) } },
                                label = { Text("Proxy host") },
                                placeholder = { Text("127.0.0.1") },
                                singleLine = true,
                                modifier = Modifier.weight(1.6f)
                            )
                            OutlinedTextField(
                                value = settings.proxyPort.toString(),
                                onValueChange = { portStr ->
                                    val port = portStr.filter(Char::isDigit).toIntOrNull() ?: 8080
                                    onUpdateSettings { it.copy(proxyPort = port.coerceIn(1, 65535)) }
                                },
                                label = { Text("Port") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Automation & Storage
            item(key = "sec_automation") {
                SettingsGroupCard(title = "Automation & Storage", icon = Icons.Rounded.Storage) {
                    SettingsSwitchRow(
                        title = "Smart clipboard monitor",
                        subtitle = "Offer quick-add banner for copied download URLs & magnets",
                        checked = settings.clipboardMonitorEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(clipboardMonitorEnabled = v) } }
                    )
                    HorizontalDivider(color = t.borderSubtle)
                    SettingsSwitchRow(
                        title = "Browser integration intent handler",
                        subtitle = "Intercept shared URLs and magnet links from external apps",
                        checked = settings.browserIntentHandlerEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(browserIntentHandlerEnabled = v) } }
                    )
                    HorizontalDivider(color = t.borderSubtle)
                    Text("Default save path", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.xs), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                        listOf("Downloads/VoltDM", "Movies/VoltDM", "Documents/VoltDM").forEach { path ->
                            MonochromeFilterPill(
                                label = path,
                                selected = settings.defaultSavePath == path,
                                onClick = { onUpdateSettings { it.copy(defaultSavePath = path) } }
                            )
                        }
                    }
                    HorizontalDivider(color = t.borderSubtle)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("VoltDM local storage", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                        Text(Formatters.bytes(storageStats.voltUsedBytes), style = VoltNumericStyles.inlineMetric, color = t.textPrimary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Available device space", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                        Text(
                            "${Formatters.bytes(storageStats.freeBytes)} / ${Formatters.bytes(storageStats.totalBytes)}",
                            style = VoltNumericStyles.inlineMetric,
                            color = t.textPrimary
                        )
                    }
                    HorizontalDivider(color = t.borderSubtle)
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
                        border = BorderStroke(sp.hairline, t.borderSubtle),
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sp.touchTarget)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = t.textPrimary, modifier = Modifier.size(sp.iconMd))
                        Spacer(Modifier.width(sp.xs))
                        Text("Export all transfer URLs", color = t.textPrimary)
                    }
                }
            }

            // Browser & Scheduler
            item(key = "sec_browser_schedule") {
                SettingsGroupCard(title = "Browser & Scheduler", icon = Icons.Rounded.Public) {
                    val activeEngine = SearchEngine.fromKey(settings.defaultSearchEngine)
                    Text("Default search engine", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                    Text(
                        "Used by the browser address bar and speed dial search",
                        style = MaterialTheme.typography.bodyMedium,
                        color = t.textSecondary
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.xs), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                        SearchEngine.entries.forEach { engine ->
                            MonochromeFilterPill(
                                label = "${engine.badge} · ${engine.label}",
                                selected = activeEngine == engine,
                                onClick = { onUpdateSettings { it.copy(defaultSearchEngine = engine.name) } }
                            )
                        }
                    }
                    HorizontalDivider(color = t.borderSubtle)
                    SettingsSwitchRow(
                        title = "Live search suggestions",
                        subtitle = "Show autocomplete queries while typing (auto-disabled in Private tabs)",
                        checked = settings.searchSuggestionsEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(searchSuggestionsEnabled = v) } }
                    )
                    HorizontalDivider(color = t.borderSubtle)
                    val curAdLevel = AdBlockLevel.fromKey(settings.adBlockLevel)
                    Text("Ad & tracker blocking level", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                    Text(curAdLevel.summary, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.xs), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                        AdBlockLevel.entries.forEach { lvl ->
                            MonochromeFilterPill(
                                label = lvl.label,
                                selected = curAdLevel == lvl,
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(adBlockLevel = lvl.name, adBlockEnabled = lvl != AdBlockLevel.OFF)
                                    }
                                }
                            )
                        }
                    }
                    HorizontalDivider(color = t.borderSubtle)
                    val curPopupMode = PopupBlockMode.fromKey(settings.popupBlockMode)
                    Text("Popup blocking behavior", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                    Text(curPopupMode.summary, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.xs), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                        PopupBlockMode.entries.forEach { pm ->
                            MonochromeFilterPill(
                                label = pm.label,
                                selected = curPopupMode == pm,
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(popupBlockMode = pm.name, popupBlockEnabled = pm != PopupBlockMode.ALLOW_ALL)
                                    }
                                }
                            )
                        }
                    }
                    HorizontalDivider(color = t.borderSubtle)
                    val curDohMode = DohMode.fromKey(settings.dohMode)
                    val curDohProvider = DohProvider.fromKey(settings.dohProvider)
                    Text("DNS over HTTPS (DoH)", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                    Text(curDohMode.summary, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.xs), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                        DohMode.entries.forEach { dm ->
                            MonochromeFilterPill(
                                label = dm.label,
                                selected = curDohMode == dm,
                                onClick = { onUpdateSettings { it.copy(dohMode = dm.name) } }
                            )
                        }
                    }
                    if (curDohMode != DohMode.OFF) {
                        Text("DNS provider (${curDohProvider.label})", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                        Text(curDohProvider.summary, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.xs), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                            DohProvider.entries.forEach { dp ->
                                MonochromeFilterPill(
                                    label = dp.label,
                                    selected = curDohProvider == dp,
                                    onClick = { onUpdateSettings { it.copy(dohProvider = dp.name) } }
                                )
                            }
                        }
                        if (curDohProvider == DohProvider.CUSTOM) {
                            OutlinedTextField(
                                value = settings.customDohUrl,
                                onValueChange = { url -> onUpdateSettings { it.copy(customDohUrl = url) } },
                                label = { Text("Custom DoH resolver URL") },
                                placeholder = { Text("https://dns.example.com/dns-query") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    HorizontalDivider(color = t.borderSubtle)
                    val curHttpsMode = HttpsMode.fromKey(settings.httpsMode)
                    Text("HTTPS connection mode", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                    Text(curHttpsMode.summary, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.xs), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                        HttpsMode.entries.forEach { hm ->
                            MonochromeFilterPill(
                                label = hm.label,
                                selected = curHttpsMode == hm,
                                onClick = { onUpdateSettings { it.copy(httpsMode = hm.name) } }
                            )
                        }
                    }
                    HorizontalDivider(color = t.borderSubtle)
                    SettingsSwitchRow(
                        title = "Fingerprint protection",
                        subtitle = "Randomizes canvas/WebGL & hides device memory/battery",
                        checked = settings.fingerprintProtectionEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(fingerprintProtectionEnabled = v) } }
                    )
                    HorizontalDivider(color = t.borderSubtle)
                    SettingsSwitchRow(
                        title = "Block cookie banners & push prompts",
                        subtitle = "Hides GDPR banners and auto-denies notification popups",
                        checked = settings.cookieConsentBlockEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(cookieConsentBlockEnabled = v) } }
                    )
                    HorizontalDivider(color = t.borderSubtle)
                    SettingsSwitchRow(
                        title = "Block media autoplay",
                        subtitle = "Requires tap gesture before web video or audio starts",
                        checked = settings.blockAutoplayEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(blockAutoplayEnabled = v) } }
                    )
                    HorizontalDivider(color = t.borderSubtle)
                    SettingsSwitchRow(
                        title = "Block JavaScript globally",
                        subtitle = "Strict script shield (can also be toggled per-site)",
                        checked = settings.blockScriptsEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(blockScriptsEnabled = v) } }
                    )
                    HorizontalDivider(color = t.borderSubtle)
                    val curCookieMode = CookieBlockMode.fromKey(settings.cookieBlockMode)
                    Text("Cookie blocking policy", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                    Text(curCookieMode.summary, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.xs), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                        CookieBlockMode.entries.forEach { cm ->
                            MonochromeFilterPill(
                                label = cm.label,
                                selected = curCookieMode == cm,
                                onClick = { onUpdateSettings { it.copy(cookieBlockMode = cm.name) } }
                            )
                        }
                    }
                    HorizontalDivider(color = t.borderSubtle)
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
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = t.textSecondary, modifier = Modifier.size(sp.iconMd))
                            Column {
                                Text("Overnight Scheduler", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                                Text(
                                    if (settings.scheduleEnabled) {
                                        "Active ${Formatters.minuteOfDay(settings.scheduleStartMinute)} → ${Formatters.minuteOfDay(settings.scheduleEndMinute)}"
                                    } else {
                                        "Disabled"
                                    },
                                    style = VoltNumericStyles.inlineMetric,
                                    color = t.textSecondary
                                )
                            }
                        }
                        Text("Configure", style = MaterialTheme.typography.labelLarge, color = t.accentPrimary)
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
                                color = if (settings.hasVaultPin) t.statusComplete else t.textPrimary
                            )
                            Text(
                                "Vault items seal via Keystore AES-256-GCM at rest",
                                style = MaterialTheme.typography.bodyMedium,
                                color = t.textSecondary
                            )
                        }
                        OutlinedButton(
                            onClick = { showPinDialog = true },
                            border = BorderStroke(sp.hairline, t.borderSubtle),
                            modifier = Modifier.defaultMinSize(minHeight = sp.touchTarget)
                        ) {
                            Text(if (settings.hasVaultPin) "Change / Clear" else "Set PIN", color = t.textPrimary)
                        }
                    }
                    HorizontalDivider(color = t.borderSubtle)
                    SettingsSwitchRow(
                        title = "Auto-lock Vault on background",
                        subtitle = "Clear preview cache and lock Vault when leaving app",
                        checked = settings.vaultAutoLockOnBackground,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(vaultAutoLockOnBackground = v) } }
                    )
                }
            }

            // About & Native Engine Runtime
            item(key = "sec_about") {
                SettingsGroupCard(title = "About VoltDM Engine", icon = Icons.Rounded.Info) {
                    Text("VoltDM • Native Kotlin + Jetpack Compose", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                    Text(
                        "Includes 32x segmented HTTP range engine, libtorrent4j native BitTorrent P2P swarm, Chromium Cronet HTTP/3 QUIC, Media3 + FFmpeg HLS muxer, Platform TLS 1.3, and AES-256-GCM Vault.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = t.textSecondary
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
                    pinError?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = t.statusError) }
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
                    Text("Save", color = t.accentPrimary)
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
    val t = MaterialTheme.voltTokens
    val sp = MaterialTheme.voltSpacing
    Surface(
        color = t.bgSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(sp.hairline, t.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(sp.md),
            verticalArrangement = Arrangement.spacedBy(sp.sm)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
                Icon(icon, contentDescription = null, tint = t.textPrimary, modifier = Modifier.size(sp.iconMd))
                Text(title, style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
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
    val t = MaterialTheme.voltTokens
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
            Text(title, style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = t.accentOnPrimary,
                checkedTrackColor = t.accentPrimary,
                uncheckedThumbColor = t.textSecondary,
                uncheckedTrackColor = t.bgElevated,
                uncheckedBorderColor = t.borderSubtle
            )
        )
    }
}
