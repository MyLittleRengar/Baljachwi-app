package com.project.baljachwi.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Trip::class, TrackPoint::class, PlaceMarker::class, PendingDeletion::class, LocalReflection::class],
    version = 7,
    exportSchema = true
)
abstract class BaljachwiDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
    abstract fun trackPointDao(): TrackPointDao
    abstract fun placeMarkerDao(): PlaceMarkerDao
    abstract fun pendingDeletionDao(): PendingDeletionDao
    abstract fun reflectionDao(): ReflectionDao

    companion object {
        @Volatile private var instance: BaljachwiDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `pending_deletions` " +
                            "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`type` TEXT NOT NULL, `targetId` TEXT NOT NULL)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE track_points ADD COLUMN segment INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trips ADD COLUMN activityType TEXT NOT NULL DEFAULT 'other'")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trips ADD COLUMN distanceMeters REAL")
                db.execSQL("ALTER TABLE trips ADD COLUMN movingDistanceMeters REAL")
                db.execSQL("ALTER TABLE trips ADD COLUMN movingMillis INTEGER")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trips ADD COLUMN deletedAt INTEGER")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `reflections` (`day` TEXT NOT NULL, `body` TEXT NOT NULL, " +
                            "`mood` INTEGER, `emotions` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                            "`dirty` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, PRIMARY KEY(`day`))"
                )
            }
        }

        fun get(context: Context): BaljachwiDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BaljachwiDatabase::class.java,
                    "baljachwi.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7).build().also { instance = it }
            }
    }
}