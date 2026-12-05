package io.appfactory.fretpulse.platform

import android.content.Context
import io.appfactory.fretpulse.data.repository.LocalBackupCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Zero-GMS, strictly offline FOSS backup snapshot writer for F-Droid & GitHub Releases.
 */
class PlatformCloudSyncRepository(private val context: Context) : CloudSyncRepository {
    override suspend fun syncPracticeState(request: CloudSyncRequest): Result<CloudSyncSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val now = System.currentTimeMillis()
                val snapshotJson =
                    LocalBackupCodec.encode(
                        songs = request.songs,
                        customTunings = request.customTunings,
                        stats = request.stats,
                        exportedAtMs = now,
                    )
                val backupDir = File(context.filesDir, "backups").apply { mkdirs() }
                File(backupDir, "foss-local-snapshot.json").writeText(snapshotJson)
                CloudSyncSummary(
                    syncedAtMs = now,
                    songsSynced = request.songs.size,
                    tuningsSynced = request.customTunings.size,
                    destinationLabel = "Local Device Only (FOSS)",
                    isPreviewOnly = true,
                )
            }
        }

    override suspend fun deleteUserCloudData(uid: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val snapshot = File(File(context.filesDir, "backups"), "foss-local-snapshot.json")
            if (snapshot.exists()) snapshot.delete()
            Unit
        }
    }
}
