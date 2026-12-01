package io.appfactory.fretpulse.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.appfactory.fretpulse.domain.model.ThemeMode
import io.appfactory.fretpulse.platform.AccountState
import io.appfactory.fretpulse.platform.AppTier
import io.appfactory.fretpulse.platform.EntitlementSource
import io.appfactory.fretpulse.platform.TenantConfig
import io.appfactory.fretpulse.ui.components.BenchSectionCard
import io.appfactory.fretpulse.ui.components.ProBadge
import io.appfactory.fretpulse.ui.components.TabularMetricChip
import io.appfactory.fretpulse.ui.theme.TabularMetricStyle
import io.appfactory.fretpulse.ui.viewmodels.SettingsUiState
import io.appfactory.fretpulse.ui.viewmodels.SettingsViewModel
import java.text.DateFormat
import java.util.Date

@Composable
fun SettingsScreen(state: SettingsUiState, viewModel: SettingsViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val activity = context as? Activity
    var showImportDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier =
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text(
                text = "Bench Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "${state.distributionChannel} · Workspace ${TenantConfig.APP_TENANT_ID}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        TierPreviewCard(state = state, onSwitchTier = viewModel::setPreviewTier)
        PracticeStatsCard(state = state, onLogTenMinutes = { viewModel.logPracticeSession(10) })
        AppearanceAndCalibrationCard(state = state, viewModel = viewModel)
        BackupAndAccountCard(
            state = state,
            onSignIn = { viewModel.handleAuth(activity, signOut = false) },
            onSignOut = { viewModel.handleAuth(activity, signOut = true) },
            onSyncNow = viewModel::syncNow,
            onExportBackup = viewModel::generateLocalBackup,
            onOpenImportDialog = { showImportDialog = true },
        )

        state.statusMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    state.exportedBackupJson?.let { json ->
        BackupExportDialog(
            json = json,
            onCopy = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("FretPulse Backup JSON", json))
            },
            onDismiss = viewModel::dismissBackupPreview,
        )
    }

    if (showImportDialog) {
        BackupImportDialog(
            onDismiss = { showImportDialog = false },
            onRestore = { raw ->
                viewModel.importLocalBackup(raw)
                showImportDialog = false
            },
        )
    }
}

@Composable
private fun TierPreviewCard(state: SettingsUiState, onSwitchTier: (AppTier) -> Unit) {
    val tierLabel =
        when (state.entitlementSource) {
            EntitlementSource.DEFAULT_FREE -> "Free Edition"
            EntitlementSource.LOCAL_PREVIEW_UNLOCK -> "Local Pro Preview"
            EntitlementSource.PLAY_BILLING -> "Google Play Pro"
        }
    BenchSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("FretPulse Tier Preview", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.width(8.dp))
                if (state.tier == AppTier.PRO) ProBadge()
            }
            Text(
                text = if (state.isBillingLive) "Play Billing" else "Preview Mode",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Active: ${state.tier.name} ($tierLabel). " +
                "Free includes unlimited offline Tuner, Metronome & A-B Looper; " +
                "Pro unlocks Chord/BPM Extractor, HPSS Focus Isolator, Speed-Ramp & PDF/WAV exports.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = state.tier == AppTier.FREE,
                onClick = { onSwitchTier(AppTier.FREE) },
                label = { Text("FREE Tier", style = MaterialTheme.typography.labelLarge) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            )
            FilterChip(
                selected = state.tier == AppTier.PRO,
                onClick = { onSwitchTier(AppTier.PRO) },
                label = { Text("PRO Preview", style = MaterialTheme.typography.labelLarge) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PracticeStatsCard(state: SettingsUiState, onLogTenMinutes: () -> Unit) {
    BenchSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Practice Bench Streak", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = onLogTenMinutes, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("+10m Session")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TabularMetricChip("STREAK", "${state.stats.currentStreakDays}d")
            TabularMetricChip("BEST", "${state.stats.longestStreakDays}d")
            TabularMetricChip("MINUTES", "${state.stats.totalPracticeMinutes}m")
            TabularMetricChip("TUNED", state.stats.lastTunedNote)
        }
    }
}

@Composable
private fun AppearanceAndCalibrationCard(state: SettingsUiState, viewModel: SettingsViewModel) {
    BenchSectionCard {
        Text("Bench Theme & Calibration", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                ThemeMode.SYSTEM to "System",
                ThemeMode.LIGHT to "Paper Ivory",
                ThemeMode.DARK to "Bakelite",
            ).forEach { (mode, label) ->
                FilterChip(
                    selected = state.settings.themeMode == mode,
                    onClick = { viewModel.updatePreferences(themeMode = mode) },
                    label = { Text(label, style = MaterialTheme.typography.bodySmall) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Material You Dynamic Color", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Default off to preserve Luthier Amber & Emerald palette",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = state.settings.dynamicColorEnabled,
                onCheckedChange = { enabled -> viewModel.updatePreferences(dynamicColor = enabled) },
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Strobe Ring Analyzer", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Rotating harmonic lock ring around tuner arc",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = state.settings.strobeRingEnabled,
                onCheckedChange = { enabled -> viewModel.updatePreferences(strobeRingEnabled = enabled) },
            )
        }
    }
}

@Composable
private fun BackupAndAccountCard(
    state: SettingsUiState,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    onExportBackup: () -> Unit,
    onOpenImportDialog: () -> Unit,
) {
    BenchSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Account & Offline Ownership", style = MaterialTheme.typography.titleMedium)
            Icon(
                if (state.isFossFlavor) Icons.Outlined.CloudOff else Icons.Outlined.CloudDone,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        if (state.isFossFlavor) {
            Text(
                text = "100% Open-Source FOSS Build — zero network permission, zero Google/Firebase SDKs.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            PlayCloudSyncControls(state, onSignIn, onSignOut, onSyncNow)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onExportBackup,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Export JSON")
            }
            OutlinedButton(
                onClick = onOpenImportDialog,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Icon(Icons.Outlined.Upload, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Restore JSON")
            }
        }
    }
}

@Composable
private fun PlayCloudSyncControls(
    state: SettingsUiState,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
) {
    val signedIn = state.accountState as? AccountState.SignedIn
    if (signedIn != null) {
        Text(
            text = "Signed in: ${signedIn.displayName} (${signedIn.provider})",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
        )
        if (state.settings.lastSyncedAtMs > 0L) {
            val formatted =
                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                    .format(Date(state.settings.lastSyncedAtMs))
            Text(
                text = "Last synced: $formatted",
                style = TabularMetricStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onSyncNow,
                enabled = !state.isSyncing,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Icon(Icons.Outlined.Sync, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (state.isSyncing) "Syncing..." else "Sync Backup")
            }
            OutlinedButton(onClick = onSignOut, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Sign Out")
            }
        }
    } else {
        Text(
            text = "Optional Google Sign-In for personal cloud backup. Core app runs 100% offline.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(onClick = onSignIn, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Sign In (Optional Cloud Sync)")
        }
    }
}

@Composable
private fun BackupExportDialog(json: String, onCopy: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Local JSON Backup", style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = json.take(1_600) + if (json.length > 1_600) "\n..." else "",
                onValueChange = {},
                readOnly = true,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = onCopy, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Full JSON")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close") }
        },
    )
}

@Composable
private fun BackupImportDialog(onDismiss: () -> Unit, onRestore: (String) -> Unit) {
    var rawJson by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restore Backup JSON", style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = rawJson,
                onValueChange = { rawJson = it },
                label = { Text("Paste FretPulse JSON backup") },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onRestore(rawJson) },
                enabled = rawJson.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Restore") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
        },
    )
}
