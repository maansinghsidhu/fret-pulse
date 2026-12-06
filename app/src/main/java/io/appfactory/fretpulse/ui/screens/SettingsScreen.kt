package io.appfactory.fretpulse.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.appfactory.fretpulse.BuildConfig
import io.appfactory.fretpulse.R
import io.appfactory.fretpulse.domain.model.ThemeMode
import io.appfactory.fretpulse.platform.AccountState
import io.appfactory.fretpulse.platform.AppLocaleManager
import io.appfactory.fretpulse.platform.AppTier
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
    val activity = context.findActivity()
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showPrivacyDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteAccountDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier =
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsHeader(isFossFlavor = state.isFossFlavor)

        if (BuildConfig.DEBUG || BuildConfig.FLAVOR == "foss") {
            TierPreviewCard(state = state, onSwitchTier = viewModel::setPreviewTier)
        }
        PracticeStatsCard(state = state, onLogTenMinutes = { viewModel.logPracticeSession(10) })
        AppearanceAndCalibrationCard(state = state, viewModel = viewModel)
        LanguageSectionCard(onOpenLanguagePicker = { showLanguageDialog = true })
        BackupAndAccountCard(
            state = state,
            onSignIn = { viewModel.handleAuth(activity, signOut = false) },
            onSignOut = { viewModel.handleAuth(activity, signOut = true) },
            onSyncNow = viewModel::syncNow,
            onRequestDeleteAccount = { showDeleteAccountDialog = true },
            onExportBackup = viewModel::generateLocalBackup,
            onOpenImportDialog = { showImportDialog = true },
        )
        PrivacyAndLegalCard(
            isFossFlavor = state.isFossFlavor,
            onOpenPrivacyPolicy = { showPrivacyDialog = true },
            onOpenDeletePortal = {
                openExternalUrl(context, DELETE_ACCOUNT_URL) {
                    viewModel.showUiNotice(R.string.settings_status_no_browser)
                }
            },
        )

        state.statusMessage?.let { msg ->
            Text(
                text = msg.asString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    SettingsDialogs(
        context = context,
        state = state,
        viewModel = viewModel,
        showImportDialog = showImportDialog,
        showLanguageDialog = showLanguageDialog,
        showPrivacyDialog = showPrivacyDialog,
        showDeleteAccountDialog = showDeleteAccountDialog,
        onDismissImport = { showImportDialog = false },
        onDismissLanguage = { showLanguageDialog = false },
        onDismissPrivacy = { showPrivacyDialog = false },
        onDismissDeleteAccount = { showDeleteAccountDialog = false },
    )
}

@Composable
private fun SettingsHeader(isFossFlavor: Boolean) {
    val channelLabel =
        if (isFossFlavor) {
            stringResource(R.string.settings_channel_foss)
        } else {
            stringResource(R.string.settings_channel_play)
        }
    Column {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.settings_workspace_format, channelLabel, TenantConfig.APP_TENANT_ID),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsDialogs(
    context: Context,
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    showImportDialog: Boolean,
    showLanguageDialog: Boolean,
    showPrivacyDialog: Boolean,
    showDeleteAccountDialog: Boolean,
    onDismissImport: () -> Unit,
    onDismissLanguage: () -> Unit,
    onDismissPrivacy: () -> Unit,
    onDismissDeleteAccount: () -> Unit,
) {
    val clipLabel = stringResource(R.string.settings_backup_clip_label)
    state.exportedBackupJson?.let { json ->
        BackupExportDialog(
            json = json,
            onCopy = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText(clipLabel, json))
                viewModel.showUiNotice(R.string.settings_status_backup_copied)
            },
            onDismiss = viewModel::dismissBackupPreview,
        )
    }

    if (showImportDialog) {
        BackupImportDialog(
            onDismiss = onDismissImport,
            onRestore = { raw ->
                viewModel.importLocalBackup(raw)
                onDismissImport()
            },
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(onDismiss = onDismissLanguage)
    }

    if (showPrivacyDialog) {
        PrivacyPolicyDialog(
            onOpenWebPolicy = {
                openExternalUrl(context, PRIVACY_POLICY_URL) {
                    viewModel.showUiNotice(R.string.settings_status_no_browser)
                }
            },
            onDismiss = onDismissPrivacy,
        )
    }

    if (showDeleteAccountDialog) {
        DeleteAccountConfirmDialog(
            isDeleting = state.isDeletingAccount,
            onOpenPortal = {
                openExternalUrl(context, DELETE_ACCOUNT_URL) {
                    viewModel.showUiNotice(R.string.settings_status_no_browser)
                }
            },
            onConfirmDelete = {
                onDismissDeleteAccount()
                viewModel.deleteAccount()
            },
            onDismiss = onDismissDeleteAccount,
        )
    }
}

@Composable
private fun TierPreviewCard(state: SettingsUiState, onSwitchTier: (AppTier) -> Unit) {
    val tierLabel = stringResource(state.entitlementSource.labelRes)
    val tierName = stringResource(state.tier.labelRes)
    BenchSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.settings_tier_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.width(8.dp))
                if (state.tier == AppTier.PRO) ProBadge()
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text =
                if (state.isBillingLive) {
                    stringResource(R.string.settings_tier_billing_live)
                } else {
                    stringResource(R.string.settings_tier_preview_mode)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.settings_tier_desc_format, tierName, tierLabel),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = state.tier == AppTier.FREE,
                onClick = { onSwitchTier(AppTier.FREE) },
                label = {
                    Text(stringResource(R.string.settings_tier_free_chip), style = MaterialTheme.typography.labelLarge)
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            )
            FilterChip(
                selected = state.tier == AppTier.PRO,
                onClick = { onSwitchTier(AppTier.PRO) },
                label = {
                    Text(stringResource(R.string.settings_tier_pro_chip), style = MaterialTheme.typography.labelLarge)
                },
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
            Text(stringResource(R.string.settings_stats_title), style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = onLogTenMinutes, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.settings_stats_add_10m))
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TabularMetricChip(
                stringResource(R.string.settings_stat_streak),
                stringResource(R.string.settings_stat_days_format, state.stats.currentStreakDays),
            )
            TabularMetricChip(
                stringResource(R.string.settings_stat_best),
                stringResource(R.string.settings_stat_days_format, state.stats.longestStreakDays),
            )
            TabularMetricChip(
                stringResource(R.string.settings_stat_minutes),
                stringResource(R.string.settings_stat_minutes_format, state.stats.totalPracticeMinutes),
            )
            TabularMetricChip(stringResource(R.string.settings_stat_tuned), state.stats.lastTunedNote)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceAndCalibrationCard(state: SettingsUiState, viewModel: SettingsViewModel) {
    BenchSectionCard {
        Text(stringResource(R.string.settings_appearance_title), style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = state.settings.themeMode == mode,
                    onClick = { viewModel.updatePreferences(themeMode = mode) },
                    label = { Text(stringResource(mode.labelRes), style = MaterialTheme.typography.bodySmall) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(
                    value = state.settings.dynamicColorEnabled,
                    role = Role.Switch,
                    onValueChange = { enabled -> viewModel.updatePreferences(dynamicColor = enabled) },
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_dynamic_color_title), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.settings_dynamic_color_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = state.settings.dynamicColorEnabled,
                onCheckedChange = null,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(
                    value = state.settings.strobeRingEnabled,
                    role = Role.Switch,
                    onValueChange = { enabled -> viewModel.updatePreferences(strobeRingEnabled = enabled) },
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_strobe_title), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.settings_strobe_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = state.settings.strobeRingEnabled,
                onCheckedChange = null,
            )
        }
    }
}

@Composable
private fun LanguageSectionCard(onOpenLanguagePicker: () -> Unit) {
    val context = LocalContext.current
    val currentLanguage =
        AppLocaleManager.displayNameForTag(
            AppLocaleManager.getSelectedLocaleTag(context),
            stringResource(R.string.language_system_default),
        )
    Surface(
        onClick = onOpenLanguagePicker,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Outlined.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.settings_language_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = currentLanguage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = stringResource(R.string.settings_language_change),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun LanguagePickerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val currentTag = AppLocaleManager.getSelectedLocaleTag(context)
    val options =
        listOf(AppLocaleManager.SYSTEM_DEFAULT_TAG to stringResource(R.string.language_system_default)) +
            AppLocaleManager.supportedLocales.map { it.languageTag to it.nativeName }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_language_dialog_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                for ((tag, label) in options) {
                    val selected = currentTag.equals(tag, ignoreCase = true)
                    Row(
                        modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = {
                                    onDismiss()
                                    context.findActivity()?.let { activity ->
                                        AppLocaleManager.setApplicationLocale(activity, tag)
                                    }
                                },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun BackupAndAccountCard(
    state: SettingsUiState,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    onRequestDeleteAccount: () -> Unit,
    onExportBackup: () -> Unit,
    onOpenImportDialog: () -> Unit,
) {
    BenchSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.settings_account_title), style = MaterialTheme.typography.titleMedium)
            Icon(
                if (state.isFossFlavor) Icons.Outlined.CloudOff else Icons.Outlined.CloudDone,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        if (state.isFossFlavor) {
            Text(
                text = stringResource(R.string.settings_account_foss_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            PlayCloudSyncControls(state, onSignIn, onSignOut, onSyncNow, onRequestDeleteAccount)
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
                Text(stringResource(R.string.settings_export_json))
            }
            OutlinedButton(
                onClick = onOpenImportDialog,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Icon(Icons.Outlined.Upload, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.settings_restore_json))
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
    onRequestDeleteAccount: () -> Unit,
) {
    val signedIn = state.accountState as? AccountState.SignedIn
    if (signedIn != null) {
        Text(
            text = stringResource(R.string.settings_signed_in_format, signedIn.displayName, signedIn.provider),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
        )
        if (state.settings.lastSyncedAtMs > 0L) {
            val formatted =
                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                    .format(Date(state.settings.lastSyncedAtMs))
            Text(
                text = stringResource(R.string.settings_last_synced_format, formatted),
                style = TabularMetricStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onSyncNow,
                enabled = !state.isSyncing && !state.isDeletingAccount,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Icon(Icons.Outlined.Sync, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (state.isSyncing) {
                        stringResource(R.string.settings_syncing)
                    } else {
                        stringResource(R.string.settings_sync_backup)
                    },
                )
            }
            OutlinedButton(
                onClick = onSignOut,
                enabled = !state.isDeletingAccount,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.settings_sign_out))
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onRequestDeleteAccount,
            enabled = !state.isDeletingAccount,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Icon(Icons.Outlined.DeleteForever, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                if (state.isDeletingAccount) {
                    stringResource(R.string.settings_deleting_account)
                } else {
                    stringResource(R.string.settings_delete_account_button)
                },
            )
        }
    } else {
        Text(
            text = stringResource(R.string.settings_sign_in_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(onClick = onSignIn, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.settings_sign_in_cta))
        }
    }
}

@Composable
private fun PrivacyAndLegalCard(
    isFossFlavor: Boolean,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenDeletePortal: () -> Unit,
) {
    BenchSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.Policy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
                text = stringResource(R.string.settings_privacy_section_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onOpenPrivacyPolicy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Icon(Icons.Outlined.Policy, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.settings_privacy_policy_button))
        }
        if (!isFossFlavor) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenDeletePortal,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.settings_delete_account_portal_button))
            }
        }
    }
}

@Composable
private fun PrivacyPolicyDialog(onOpenWebPolicy: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.settings_privacy_policy_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_privacy_policy_summary_foss),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = stringResource(R.string.settings_privacy_policy_summary_play),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(onClick = onOpenWebPolicy, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.settings_privacy_policy_open_web))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
private fun DeleteAccountConfirmDialog(
    isDeleting: Boolean,
    onOpenPortal: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.settings_delete_account_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.settings_delete_account_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = onOpenPortal, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_delete_account_portal_button))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                enabled = !isDeleting,
                colors =
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.settings_delete_account_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun BackupExportDialog(json: String, onCopy: () -> Unit, onDismiss: () -> Unit) {
    var copied by remember(json) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.settings_backup_export_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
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
            Button(
                onClick = {
                    onCopy()
                    copied = true
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    stringResource(
                        if (copied) R.string.settings_backup_copied else R.string.settings_backup_copy,
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
private fun BackupImportDialog(onDismiss: () -> Unit, onRestore: (String) -> Unit) {
    var rawJson by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.settings_backup_import_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            OutlinedTextField(
                value = rawJson,
                onValueChange = { rawJson = it.take(MAX_BACKUP_IMPORT_CHARS) },
                label = { Text(stringResource(R.string.settings_backup_import_label)) },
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
            ) { Text(stringResource(R.string.settings_backup_restore_cta)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

private fun openExternalUrl(context: Context, url: String, onUnavailable: () -> Unit) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    if (context.findActivity() == null) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
        .onFailure { err ->
            if (err is ActivityNotFoundException || err is SecurityException) {
                onUnavailable()
            } else {
                onUnavailable()
            }
        }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private const val MAX_BACKUP_IMPORT_CHARS = 524_288
private const val PRIVACY_POLICY_URL =
    "https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#fret-pulse"
private const val DELETE_ACCOUNT_URL =
    "https://maansinghsidhu.github.io/northfield-software-ltd/delete-account.html#fret-pulse"
