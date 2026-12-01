package io.appfactory.fretpulse.data.local

import android.content.Context
import android.os.Build
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SongEntity::class,
        CustomTuningEntity::class,
        PracticeStatsEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class FretPulseDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao

    abstract fun customTuningDao(): CustomTuningDao

    abstract fun practiceStatsDao(): PracticeStatsDao

    companion object {
        @Volatile
        private var instance: FretPulseDatabase? = null

        @Volatile
        private var ownerAppContext: Context? = null

        fun getInstance(context: Context): FretPulseDatabase {
            val appCtx = context.applicationContext
            val existing = instance
            return if (existing != null && ownerAppContext === appCtx) {
                existing
            } else {
                synchronized(this) {
                    val syncedExisting = instance
                    if (syncedExisting != null && ownerAppContext === appCtx) {
                        syncedExisting
                    } else {
                        val isRobolectric = Build.FINGERPRINT.contains("robolectric", ignoreCase = true)
                        val built =
                            if (isRobolectric) {
                                createInMemory(appCtx)
                            } else {
                                Room.databaseBuilder(
                                    appCtx,
                                    FretPulseDatabase::class.java,
                                    "fretpulse.db",
                                ).build()
                            }
                        instance = built
                        ownerAppContext = appCtx
                        built
                    }
                }
            }
        }

        fun createInMemory(context: Context): FretPulseDatabase = Room.inMemoryDatabaseBuilder(
            context.applicationContext,
            FretPulseDatabase::class.java,
        ).allowMainThreadQueries()
            .build()
    }
}
