package com.hanzdev.zeroframe.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        GameProfileEntity::class,
        QuickChatAppEntity::class,
        BoostSessionLogEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class ZeroFrameDatabase : RoomDatabase() {
    abstract fun gameProfileDao(): GameProfileDao
    abstract fun quickChatAppDao(): QuickChatAppDao
    abstract fun boostSessionLogDao(): BoostSessionLogDao

    companion object {
        @Volatile
        private var instance: ZeroFrameDatabase? = null

        fun getInstance(context: Context): ZeroFrameDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZeroFrameDatabase::class.java,
                    "zeroframe.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
