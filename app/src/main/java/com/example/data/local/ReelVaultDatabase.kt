package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [DownloadTaskEntity::class, LibraryItemEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ReelVaultDatabase : RoomDatabase() {
    abstract fun downloadTaskDao(): DownloadTaskDao
    abstract fun libraryItemDao(): LibraryItemDao

    companion object {
        @Volatile
        private var INSTANCE: ReelVaultDatabase? = null

        fun getInstance(context: Context): ReelVaultDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ReelVaultDatabase::class.java,
                    "reelvault_database"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
