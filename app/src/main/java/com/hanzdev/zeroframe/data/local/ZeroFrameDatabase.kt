package com.hanzdev.zeroframe.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        GameProfileEntity::class,
        QuickChatAppEntity::class,
        BoostSessionLogEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class ZeroFrameDatabase : RoomDatabase() {
    abstract fun gameProfileDao(): GameProfileDao
    abstract fun quickChatAppDao(): QuickChatAppDao
    abstract fun boostSessionLogDao(): BoostSessionLogDao

    companion object {
        @Volatile
        private var instance: ZeroFrameDatabase? = null

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE game_profiles ADD COLUMN lockPeakRefreshRate INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE game_profiles ADD COLUMN targetRefreshRateHz INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE game_profiles ADD COLUMN enableAdbBoost INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE game_profiles ADD COLUMN adbForceStopBackground INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE game_profiles ADD COLUMN adbCompileSpeedProfile INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): ZeroFrameDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZeroFrameDatabase::class.java,
                    "zeroframe.db"
                ).addMigrations(MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

