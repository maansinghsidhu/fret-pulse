package io.appfactory.fretpulse.platform

import android.content.Context
import android.os.Build
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import io.appfactory.fretpulse.BuildConfig
import io.appfactory.fretpulse.data.repository.LocalBackupCodec
import io.appfactory.fretpulse.domain.model.ChordEvent
import io.appfactory.fretpulse.domain.model.PracticeStats
import io.appfactory.fretpulse.domain.model.SongPracticePreset
import io.appfactory.fretpulse.domain.model.TuningPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import java.io.File
import java.util.Date

/**
 * Play-flavor tenant-isolated Firestore sync (`tenants/fret-pulse/users/{uid}/...`).
 * Falls back cleanly to a local preview snapshot when unprovisioned, signed out,
 * in preview OAuth mode, or running under Robolectric.
 */
class PlatformCloudSyncRepository(private val context: Context) : CloudSyncRepository {
    override suspend fun syncPracticeState(request: CloudSyncRequest): Result<CloudSyncSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val now = System.currentTimeMillis()
                val signedIn = request.accountState as? AccountState.SignedIn
                val isRobolectric = Build.FINGERPRINT.contains("robolectric", ignoreCase = true)
                val hasFirebase = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

                if (!isRobolectric && hasFirebase && signedIn != null && !signedIn.isPreviewSession) {
                    syncToFirestore(
                        uid = signedIn.uid,
                        songs = request.songs,
                        customTunings = request.customTunings,
                        stats = request.stats,
                        referenceA4Hz = request.referenceA4Hz,
                        appVersion = request.appVersion,
                        syncedAtMs = now,
                    )
                } else {
                    writeLocalPreviewSnapshot(
                        signedIn = signedIn,
                        songs = request.songs,
                        customTunings = request.customTunings,
                        stats = request.stats,
                        syncedAtMs = now,
                    )
                }
            }
        }

    override suspend fun deleteUserCloudData(uid: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val previewSnapshot = File(File(context.filesDir, "backups"), "play-preview-snapshot.json")
            if (previewSnapshot.exists()) previewSnapshot.delete()

            val cleanUid = uid.trim()
            val isRobolectric = Build.FINGERPRINT.contains("robolectric", ignoreCase = true)
            val hasFirebase = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
            if (!isRobolectric && hasFirebase && cleanUid.isNotEmpty() && !cleanUid.startsWith("preview-")) {
                deleteFirestoreUserTree(cleanUid)
            }
            Unit
        }
    }

    private suspend fun deleteFirestoreUserTree(uid: String) {
        val firestore = resolveFirestore()
        val userRef =
            firestore
                .collection("tenants")
                .document(TenantConfig.APP_TENANT_ID)
                .collection("users")
                .document(uid)

        withTimeoutOrNull(SYNC_TIMEOUT_MS) {
            for (subcollection in listOf("songs", "tunings", "stats")) {
                val snapshot = userRef.collection(subcollection).get().await()
                if (!snapshot.isEmpty) {
                    snapshot.documents.chunked(FIRESTORE_BATCH_LIMIT).forEach { chunk ->
                        val batch = firestore.batch()
                        chunk.forEach { doc -> batch.delete(doc.reference) }
                        batch.commit().await()
                    }
                }
            }
            userRef.delete().await()
        } ?: error("Firestore cloud data deletion timed out")
    }

    private suspend fun syncToFirestore(
        uid: String,
        songs: List<SongPracticePreset>,
        customTunings: List<TuningPreset>,
        stats: PracticeStats,
        referenceA4Hz: Float,
        appVersion: String,
        syncedAtMs: Long,
    ): CloudSyncSummary {
        val firestore = resolveFirestore()
        val userRef =
            firestore
                .collection("tenants")
                .document(TenantConfig.APP_TENANT_ID)
                .collection("users")
                .document(uid)

        val syncableTunings =
            customTunings.filter { tuning ->
                val idLen = tuning.id.trim().length
                val notesLen = tuning.notesCsv.trim().length
                idLen in 1..128 && tuning.strings.size in 4..12 && notesLen in 7..64
            }
        val syncableSongs = songs.filter { it.id.trim().length in 1..128 }

        withTimeoutOrNull(SYNC_TIMEOUT_MS) {
            val userCreatedAt = fetchCreatedAtOrNow(userRef, Timestamp.now())
            userRef.set(buildUserDocPayload(uid, appVersion, userCreatedAt)).await()

            syncableSongs.forEach { song ->
                val songRef = userRef.collection("songs").document(song.id.trim())
                val fallbackCreated = Timestamp(Date(song.createdAtMs.coerceAtLeast(1L)))
                val songCreatedAt = fetchCreatedAtOrNow(songRef, fallbackCreated)
                songRef.set(buildSongPayload(uid, song, songCreatedAt)).await()
            }

            syncableTunings.forEach { tuning ->
                val tuningRef = userRef.collection("tunings").document(tuning.id.trim())
                val tuningCreatedAt = fetchCreatedAtOrNow(tuningRef, Timestamp.now())
                tuningRef.set(buildTuningPayload(uid, tuning, referenceA4Hz, tuningCreatedAt)).await()
            }

            val statsRef = userRef.collection("stats").document("summary")
            val statsCreatedAt = fetchCreatedAtOrNow(statsRef, Timestamp.now())
            statsRef.set(buildStatsPayload(uid, stats, statsCreatedAt)).await()
        } ?: error("Firestore cloud sync timed out")

        return CloudSyncSummary(
            syncedAtMs = syncedAtMs,
            songsSynced = syncableSongs.size,
            tuningsSynced = syncableTunings.size,
            destinationLabel = "Firebase (${TenantConfig.APP_TENANT_ID})",
            isPreviewOnly = false,
        )
    }

    private fun writeLocalPreviewSnapshot(
        signedIn: AccountState.SignedIn?,
        songs: List<SongPracticePreset>,
        customTunings: List<TuningPreset>,
        stats: PracticeStats,
        syncedAtMs: Long,
    ): CloudSyncSummary {
        val snapshotJson =
            LocalBackupCodec.encode(
                songs = songs,
                customTunings = customTunings,
                stats = stats,
                exportedAtMs = syncedAtMs,
            )
        val backupDir = File(context.filesDir, "backups").apply { mkdirs() }
        File(backupDir, "play-preview-snapshot.json").writeText(snapshotJson)
        val label =
            if (signedIn != null) {
                "Local Preview (${signedIn.provider})"
            } else {
                "Local Preview Snapshot"
            }
        return CloudSyncSummary(
            syncedAtMs = syncedAtMs,
            songsSynced = songs.size,
            tuningsSynced = customTunings.size,
            destinationLabel = label,
            isPreviewOnly = true,
        )
    }

    private fun resolveFirestore(): FirebaseFirestore {
        val dbId = BuildConfig.FIRESTORE_DATABASE_ID.trim()
        return if (dbId.isNotEmpty() && dbId != "(default)") {
            FirebaseFirestore.getInstance(FirebaseApp.getInstance(), dbId)
        } else {
            FirebaseFirestore.getInstance()
        }
    }

    private suspend fun fetchCreatedAtOrNow(docRef: DocumentReference, fallback: Timestamp): Timestamp = runCatching {
        val snapshot = docRef.get().await()
        snapshot.getTimestamp("createdAt") ?: fallback
    }.getOrDefault(fallback)

    private fun buildUserDocPayload(uid: String, appVersion: String, createdAt: Timestamp): Map<String, Any> =
        buildMap {
            put("tenantId", TenantConfig.APP_TENANT_ID)
            put("ownerUid", uid)
            put("schemaVersion", 1)
            put("syncEnabled", true)
            val cleanVersion = appVersion.trim().take(32)
            if (cleanVersion.isNotEmpty()) put("appVersion", cleanVersion)
            val deviceLabel = Build.MODEL?.trim()?.take(64).orEmpty()
            if (deviceLabel.isNotEmpty()) put("lastDeviceLabel", deviceLabel)
            put("createdAt", createdAt)
            put("updatedAt", Timestamp.now())
        }

    private fun buildSongPayload(uid: String, song: SongPracticePreset, createdAt: Timestamp): Map<String, Any> =
        buildMap {
            put("tenantId", TenantConfig.APP_TENANT_ID)
            put("ownerUid", uid)
            put("songId", song.id.trim().take(128))
            put("title", song.title.trim().take(120).ifEmpty { "Untitled Track" })
            put("artist", song.artist.trim().take(120))
            put("bpm", song.bpm.coerceIn(20, 320))
            put("timeSignature", song.timeSignature.label)
            val cleanKey = song.keySignature.trim().take(12)
            if (cleanKey.isNotEmpty()) put("keySignature", cleanKey)
            put("capoFret", song.capoFret.coerceIn(0, 12))
            val cleanTuningId = song.tuningId.trim().take(128)
            if (cleanTuningId.isNotEmpty()) put("tuningId", cleanTuningId)
            put("loopBars", song.loopBars.coerceIn(1, 64))
            put("chordChartJson", boundedChordsJson(song.chords))
            put("notes", song.notes.take(2000))
            put("createdAt", createdAt)
            put("updatedAt", Timestamp.now())
        }

    private fun buildTuningPayload(
        uid: String,
        tuning: TuningPreset,
        referenceA4Hz: Float,
        createdAt: Timestamp,
    ): Map<String, Any> = mapOf(
        "tenantId" to TenantConfig.APP_TENANT_ID,
        "ownerUid" to uid,
        "tuningId" to tuning.id.trim().take(128),
        "name" to tuning.name.trim().take(80).ifEmpty { "Custom Tuning" },
        "instrument" to tuning.instrument.firestoreKey,
        "stringCount" to tuning.strings.size.coerceIn(4, 12),
        "notesCsv" to tuning.notesCsv.trim().take(64),
        "referenceA4Hz" to referenceA4Hz.coerceIn(415f, 466f),
        "createdAt" to createdAt,
        "updatedAt" to Timestamp.now(),
    )

    private fun buildStatsPayload(uid: String, stats: PracticeStats, createdAt: Timestamp): Map<String, Any> =
        buildMap {
            val currentStreak = stats.currentStreakDays.coerceIn(0, 36_500)
            val longestStreak = stats.longestStreakDays.coerceIn(currentStreak, 36_500)
            put("tenantId", TenantConfig.APP_TENANT_ID)
            put("ownerUid", uid)
            put("currentStreakDays", currentStreak)
            put("longestStreakDays", longestStreak)
            put("totalPracticeMinutes", stats.totalPracticeMinutes.coerceIn(0, 10_000_000))
            put("totalSessions", stats.totalSessions.coerceIn(0, 10_000_000))
            val cleanDate = stats.lastPracticeDate.trim()
            if (ISO_DATE_REGEX.matches(cleanDate)) {
                put("lastPracticeDate", cleanDate)
            }
            put("createdAt", createdAt)
            put("updatedAt", Timestamp.now())
        }

    private fun boundedChordsJson(chords: List<ChordEvent>): String {
        val full = LocalBackupCodec.json.encodeToString(chords)
        if (full.length <= MAX_CHORD_JSON_CHARS) return full
        var limit = chords.size
        while (limit > 0) {
            limit /= 2
            val candidate = LocalBackupCodec.json.encodeToString(chords.take(limit))
            if (candidate.length <= MAX_CHORD_JSON_CHARS) return candidate
        }
        return "[]"
    }

    private companion object {
        const val SYNC_TIMEOUT_MS = 12_000L
        const val MAX_CHORD_JSON_CHARS = 65_536
        const val FIRESTORE_BATCH_LIMIT = 400
        val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    }
}
