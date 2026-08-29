package com.willyshare.willykez.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

// version 5: FileItemEntity gained thumbnailUri (Apps' extracted-icon cache path) -
// fallbackToDestructiveMigration() below means this clears available_files (a
// re-populated scan cache, harmless) but also transfers (real history) since Room
// destructive fallback drops every table in the database, not just the changed one.
@Database(entities = [TransferEntity::class, FileItemEntity::class], version = 5, exportSchema = false)
abstract class PulseDatabase : RoomDatabase() {
    abstract fun pulseDao(): PulseDao

    companion object {
        @Volatile
        private var INSTANCE: PulseDatabase? = null

        fun getDatabase(context: Context): PulseDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    PulseDatabase::class.java,
                    "pulse_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
