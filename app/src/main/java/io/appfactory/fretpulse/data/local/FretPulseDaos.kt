package io.appfactory.fretpulse.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {
    @Query("SELECT * FROM songs ORDER BY updatedAtMs DESC")
    fun observeSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs ORDER BY updatedAtMs DESC")
    suspend fun getAllSongs(): List<SongEntity>

    @Query("SELECT * FROM songs WHERE id = :id LIMIT 1")
    suspend fun getSongById(id: String): SongEntity?

    @Upsert
    suspend fun upsert(entity: SongEntity)

    @Query("DELETE FROM songs WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CustomTuningDao {
    @Query("SELECT * FROM custom_tunings ORDER BY createdAtMs ASC")
    fun observeCustomTunings(): Flow<List<CustomTuningEntity>>

    @Query("SELECT * FROM custom_tunings ORDER BY createdAtMs ASC")
    suspend fun getAllCustomTunings(): List<CustomTuningEntity>

    @Upsert
    suspend fun upsert(entity: CustomTuningEntity)

    @Query("DELETE FROM custom_tunings WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface PracticeStatsDao {
    @Query("SELECT * FROM practice_stats WHERE id = 'summary' LIMIT 1")
    fun observeStats(): Flow<PracticeStatsEntity?>

    @Query("SELECT * FROM practice_stats WHERE id = 'summary' LIMIT 1")
    suspend fun getStats(): PracticeStatsEntity?

    @Upsert
    suspend fun upsert(entity: PracticeStatsEntity)
}
