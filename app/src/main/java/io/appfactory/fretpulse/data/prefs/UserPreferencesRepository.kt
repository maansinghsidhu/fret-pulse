package io.appfactory.fretpulse.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.appfactory.fretpulse.domain.model.Subdivision
import io.appfactory.fretpulse.domain.model.ThemeMode
import io.appfactory.fretpulse.domain.model.TimeSignature
import io.appfactory.fretpulse.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.fretPulseDataStore: DataStore<Preferences> by preferencesDataStore(name = "fretpulse_prefs")

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val themeMode = stringPreferencesKey("theme_mode")
        val dynamicColorEnabled = booleanPreferencesKey("dynamic_color_enabled")
        val referenceA4Hz = floatPreferencesKey("reference_a4_hz")
        val selectedTuningId = stringPreferencesKey("selected_tuning_id")
        val strobeRingEnabled = booleanPreferencesKey("strobe_ring_enabled")
        val metronomeBpm = intPreferencesKey("metronome_bpm")
        val metronomeTimeSignature = stringPreferencesKey("metronome_time_signature")
        val metronomeSubdivision = intPreferencesKey("metronome_subdivision")
        val metronomeHapticsEnabled = booleanPreferencesKey("metronome_haptics_enabled")
        val metronomeSoundEnabled = booleanPreferencesKey("metronome_sound_enabled")
        val cloudSyncEnabled = booleanPreferencesKey("cloud_sync_enabled")
        val lastSyncedAtMs = longPreferencesKey("last_synced_at_ms")
    }

    val settings: Flow<UserSettings> =
        context.fretPulseDataStore.data
            .catch { error ->
                if (error is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw error
                }
            }.map { prefs ->
                UserSettings(
                    themeMode = ThemeMode.fromName(prefs[Keys.themeMode]),
                    dynamicColorEnabled = prefs[Keys.dynamicColorEnabled] ?: false,
                    referenceA4Hz = (prefs[Keys.referenceA4Hz] ?: 440f).coerceIn(415f, 466f),
                    selectedTuningId = prefs[Keys.selectedTuningId]?.takeIf { it.isNotBlank() } ?: "guitar_standard",
                    strobeRingEnabled = prefs[Keys.strobeRingEnabled] ?: true,
                    metronomeBpm = (prefs[Keys.metronomeBpm] ?: 100).coerceIn(20, 320),
                    metronomeTimeSignature =
                    TimeSignature.fromLabel(
                        prefs[Keys.metronomeTimeSignature] ?: TimeSignature.FOUR_FOUR.label,
                    ),
                    metronomeSubdivision =
                    Subdivision.fromFactor(
                        prefs[Keys.metronomeSubdivision] ?: Subdivision.QUARTER.factor,
                    ),
                    metronomeHapticsEnabled = prefs[Keys.metronomeHapticsEnabled] ?: true,
                    metronomeSoundEnabled = prefs[Keys.metronomeSoundEnabled] ?: true,
                    cloudSyncEnabled = prefs[Keys.cloudSyncEnabled] ?: false,
                    lastSyncedAtMs = (prefs[Keys.lastSyncedAtMs] ?: 0L).coerceAtLeast(0L),
                )
            }

    suspend fun updateAppearance(themeMode: ThemeMode? = null, dynamicColorEnabled: Boolean? = null) {
        context.fretPulseDataStore.edit { prefs ->
            themeMode?.let { prefs[Keys.themeMode] = it.name }
            dynamicColorEnabled?.let { prefs[Keys.dynamicColorEnabled] = it }
        }
    }

    suspend fun updateTuner(
        referenceA4Hz: Float? = null,
        selectedTuningId: String? = null,
        strobeRingEnabled: Boolean? = null,
    ) {
        context.fretPulseDataStore.edit { prefs ->
            referenceA4Hz?.let { prefs[Keys.referenceA4Hz] = it.coerceIn(415f, 466f) }
            selectedTuningId?.trim()?.takeIf { it.isNotEmpty() }?.let { prefs[Keys.selectedTuningId] = it }
            strobeRingEnabled?.let { prefs[Keys.strobeRingEnabled] = it }
        }
    }

    suspend fun updateMetronome(
        bpm: Int? = null,
        timeSignature: TimeSignature? = null,
        subdivision: Subdivision? = null,
        hapticsEnabled: Boolean? = null,
        soundEnabled: Boolean? = null,
    ) {
        context.fretPulseDataStore.edit { prefs ->
            bpm?.let { prefs[Keys.metronomeBpm] = it.coerceIn(20, 320) }
            timeSignature?.let { prefs[Keys.metronomeTimeSignature] = it.label }
            subdivision?.let { prefs[Keys.metronomeSubdivision] = it.factor }
            hapticsEnabled?.let { prefs[Keys.metronomeHapticsEnabled] = it }
            soundEnabled?.let { prefs[Keys.metronomeSoundEnabled] = it }
        }
    }

    suspend fun updateSyncMetadata(cloudSyncEnabled: Boolean? = null, lastSyncedAtMs: Long? = null) {
        context.fretPulseDataStore.edit { prefs ->
            cloudSyncEnabled?.let { prefs[Keys.cloudSyncEnabled] = it }
            lastSyncedAtMs?.let { prefs[Keys.lastSyncedAtMs] = it.coerceAtLeast(0L) }
        }
    }
}
