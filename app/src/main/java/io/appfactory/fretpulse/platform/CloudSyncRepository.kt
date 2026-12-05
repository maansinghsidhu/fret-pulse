package io.appfactory.fretpulse.platform

import io.appfactory.fretpulse.domain.model.PracticeStats
import io.appfactory.fretpulse.domain.model.SongPracticePreset
import io.appfactory.fretpulse.domain.model.TuningPreset

data class CloudSyncRequest(
    val accountState: AccountState,
    val songs: List<SongPracticePreset>,
    val customTunings: List<TuningPreset>,
    val stats: PracticeStats,
    val referenceA4Hz: Float,
    val appVersion: String,
)

data class CloudSyncSummary(
    val syncedAtMs: Long,
    val songsSynced: Int,
    val tuningsSynced: Int,
    val destinationLabel: String,
    val isPreviewOnly: Boolean,
)

/**
 * Optional tenant-isolated cloud metadata sync interface (`tenants/fret-pulse/users/{uid}/...`).
 */
interface CloudSyncRepository {
    suspend fun syncPracticeState(request: CloudSyncRequest): Result<CloudSyncSummary>

    suspend fun deleteUserCloudData(uid: String): Result<Unit>
}
