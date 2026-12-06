package io.appfactory.fretpulse.ui.viewmodels

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.appfactory.fretpulse.AppContainer
import io.appfactory.fretpulse.BuildConfig
import io.appfactory.fretpulse.R
import io.appfactory.fretpulse.domain.model.PracticeStats
import io.appfactory.fretpulse.domain.model.ThemeMode
import io.appfactory.fretpulse.domain.model.UserSettings
import io.appfactory.fretpulse.platform.AccountState
import io.appfactory.fretpulse.platform.AppLocaleManager
import io.appfactory.fretpulse.platform.AppTier
import io.appfactory.fretpulse.platform.CloudSyncRequest
import io.appfactory.fretpulse.platform.DeleteAccountResult
import io.appfactory.fretpulse.platform.DistributionInfo
import io.appfactory.fretpulse.platform.EntitlementSource
import io.appfactory.fretpulse.platform.widget.FretPulseWidgetUpdater
import io.appfactory.fretpulse.ui.UiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val tier: AppTier = AppTier.FREE,
    val entitlementSource: EntitlementSource = EntitlementSource.DEFAULT_FREE,
    val isBillingLive: Boolean = BuildConfig.BILLING_ENABLED,
    val accountState: AccountState = AccountState.SignedOut,
    val isFirebaseConfigured: Boolean = false,
    val isFossFlavor: Boolean = DistributionInfo.IS_FOSS,
    val distributionChannel: String = DistributionInfo.CHANNEL,
    val stats: PracticeStats = PracticeStats(),
    val isSyncing: Boolean = false,
    val isDeletingAccount: Boolean = false,
    val statusMessage: UiText? = null,
    val exportedBackupJson: String? = null,
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val transientState = MutableStateFlow(TransientSettingsState())

    val uiState: StateFlow<SettingsUiState> =
        combine(
            container.preferencesRepository.settings,
            container.entitlementRepository.tier,
            container.entitlementRepository.source,
            container.accountAuthRepository.accountState,
            container.practiceRepository.stats,
            transientState,
        ) { flows ->
            val transient = flows[5] as TransientSettingsState
            SettingsUiState(
                settings = flows[0] as UserSettings,
                tier = flows[1] as AppTier,
                entitlementSource = flows[2] as EntitlementSource,
                isBillingLive = container.entitlementRepository.isBillingLive,
                accountState = flows[3] as AccountState,
                isFirebaseConfigured = container.accountAuthRepository.isFirebaseConfigured,
                isFossFlavor = DistributionInfo.IS_FOSS,
                distributionChannel = DistributionInfo.CHANNEL,
                stats = flows[4] as PracticeStats,
                isSyncing = transient.isSyncing,
                isDeletingAccount = transient.isDeletingAccount,
                statusMessage = transient.statusMessage,
                exportedBackupJson = transient.exportedBackupJson,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setPreviewTier(tier: AppTier) {
        viewModelScope.launch {
            container.entitlementRepository.setPreviewTier(tier)
            val locCtx = AppLocaleManager.wrapContext(container.appContext)
            val tierLabel = locCtx.getString(tier.labelRes)
            transientState.update {
                it.copy(statusMessage = UiText.Resource(R.string.settings_status_tier_switched_format, tierLabel))
            }
        }
    }

    fun updatePreferences(
        themeMode: ThemeMode? = null,
        dynamicColor: Boolean? = null,
        strobeRingEnabled: Boolean? = null,
    ) {
        viewModelScope.launch {
            if (themeMode != null || dynamicColor != null) {
                container.preferencesRepository.updateAppearance(themeMode, dynamicColor)
            }
            if (strobeRingEnabled != null) {
                container.preferencesRepository.updateTuner(strobeRingEnabled = strobeRingEnabled)
            }
        }
    }

    fun handleAuth(activity: Activity?, signOut: Boolean = false) {
        viewModelScope.launch {
            if (signOut) {
                container.accountAuthRepository.signOut()
                transientState.update { it.copy(statusMessage = UiText.Resource(R.string.settings_status_signed_out)) }
            } else {
                container.accountAuthRepository.signIn(activity).onSuccess { signedIn ->
                    transientState.update {
                        it.copy(
                            statusMessage =
                            UiText.Resource(R.string.settings_status_signed_in_format, signedIn.displayName),
                        )
                    }
                }.onFailure { err ->
                    val msg =
                        err.message?.let { UiText.Dynamic(it) }
                            ?: UiText.Resource(R.string.settings_status_sign_in_failed)
                    transientState.update { it.copy(statusMessage = msg) }
                }
            }
        }
    }

    fun syncNow() {
        if (transientState.value.isSyncing) return
        viewModelScope.launch {
            transientState.update { it.copy(isSyncing = true, statusMessage = null) }
            try {
                val outcome =
                    runCatching {
                        val songs = container.practiceRepository.songs.first()
                        val customTunings = container.practiceRepository.allTunings.first().filter { it.isCustom }
                        val stats = container.practiceRepository.stats.first()
                        val settings = container.preferencesRepository.settings.first()
                        container.cloudSyncRepository.syncPracticeState(
                            CloudSyncRequest(
                                accountState = uiState.value.accountState,
                                songs = songs,
                                customTunings = customTunings,
                                stats = stats,
                                referenceA4Hz = settings.referenceA4Hz,
                                appVersion = BuildConfig.VERSION_NAME,
                            ),
                        ).getOrThrow()
                    }
                val err = outcome.exceptionOrNull()
                if (err is CancellationException) throw err
                outcome.onSuccess { summary ->
                    container.preferencesRepository.updateSyncMetadata(lastSyncedAtMs = summary.syncedAtMs)
                    transientState.update {
                        it.copy(
                            statusMessage =
                            UiText.Resource(
                                R.string.settings_status_synced_format,
                                summary.songsSynced,
                                summary.tuningsSynced,
                                summary.destinationLabel,
                            ),
                        )
                    }
                }.onFailure { failure ->
                    val msg =
                        failure.message?.takeIf { it.isNotBlank() }?.let { UiText.Dynamic(it) }
                            ?: UiText.Resource(R.string.settings_status_sync_failed)
                    transientState.update { it.copy(statusMessage = msg) }
                }
            } finally {
                transientState.update { it.copy(isSyncing = false) }
            }
        }
    }

    fun deleteAccount() {
        if (transientState.value.isDeletingAccount) return
        viewModelScope.launch {
            transientState.update { it.copy(isDeletingAccount = true, statusMessage = null) }
            try {
                val outcome =
                    runCatching {
                        container.accountAuthRepository.deleteAccount { uid ->
                            container.cloudSyncRepository.deleteUserCloudData(uid)
                        }
                    }
                val err = outcome.exceptionOrNull()
                if (err is CancellationException) throw err
                outcome.onSuccess { result ->
                    val msg =
                        when (result) {
                            DeleteAccountResult.Deleted -> {
                                container.preferencesRepository.updateSyncMetadata(lastSyncedAtMs = 0L)
                                UiText.Resource(R.string.settings_status_account_deleted)
                            }
                            DeleteAccountResult.RequiresRecentLogin ->
                                UiText.Resource(R.string.settings_status_account_reauth_required)
                            is DeleteAccountResult.Failure ->
                                result.errorMessage?.takeIf { it.isNotBlank() }?.let { UiText.Dynamic(it) }
                                    ?: UiText.Resource(R.string.settings_status_account_delete_failed)
                        }
                    transientState.update { it.copy(statusMessage = msg) }
                }.onFailure { failure ->
                    val msg =
                        failure.message?.takeIf { it.isNotBlank() }?.let { UiText.Dynamic(it) }
                            ?: UiText.Resource(R.string.settings_status_account_delete_failed)
                    transientState.update { it.copy(statusMessage = msg) }
                }
            } finally {
                transientState.update { it.copy(isDeletingAccount = false) }
            }
        }
    }

    fun reportExternalBrowserUnavailable() {
        transientState.update {
            it.copy(statusMessage = UiText.Resource(R.string.settings_status_no_browser))
        }
    }

    fun logPracticeSession(minutes: Int = 10) {
        viewModelScope.launch {
            container.practiceRepository.recordPracticeSession(minutes, LocalDate.now().toString())
            FretPulseWidgetUpdater.refreshAll(container.appContext)
            transientState.update {
                it.copy(statusMessage = UiText.Resource(R.string.settings_status_logged_session_format, minutes))
            }
        }
    }

    fun generateLocalBackup() {
        viewModelScope.launch {
            val outcome = runCatching { container.practiceRepository.exportBackupJson() }
            val err = outcome.exceptionOrNull()
            if (err is CancellationException) throw err
            outcome.onSuccess { json ->
                transientState.update {
                    it.copy(
                        exportedBackupJson = json,
                        statusMessage = UiText.Resource(R.string.settings_status_backup_ready_format, json.length),
                    )
                }
            }.onFailure { failure ->
                val msg =
                    failure.message?.takeIf { it.isNotBlank() }?.let { UiText.Dynamic(it) }
                        ?: UiText.Resource(R.string.settings_status_invalid_backup)
                transientState.update { it.copy(statusMessage = msg) }
            }
        }
    }

    fun importLocalBackup(json: String) {
        viewModelScope.launch {
            container.practiceRepository.importBackupJson(json).onSuccess { count ->
                FretPulseWidgetUpdater.refreshAll(container.appContext)
                transientState.update {
                    it.copy(statusMessage = UiText.Resource(R.string.settings_status_restored_format, count))
                }
            }.onFailure { err ->
                val msg =
                    err.message?.let { UiText.Dynamic(it) }
                        ?: UiText.Resource(R.string.settings_status_invalid_backup)
                transientState.update { it.copy(statusMessage = msg) }
            }
        }
    }

    fun dismissBackupPreview() {
        transientState.update { it.copy(exportedBackupJson = null) }
    }

    fun reportBackupCopied() {
        transientState.update {
            it.copy(statusMessage = UiText.Resource(R.string.settings_status_backup_copied))
        }
    }

    private data class TransientSettingsState(
        val isSyncing: Boolean = false,
        val isDeletingAccount: Boolean = false,
        val statusMessage: UiText? = null,
        val exportedBackupJson: String? = null,
    )

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = SettingsViewModel(container) as T
        }
    }
}
