package com.example.travelplanner.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [TripEntity::class, TripDayEntity::class, ActivityEntity::class], version = 2, exportSchema = false)
abstract class TravelDatabase : RoomDatabase() {
    abstract fun travelDao(): TravelDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE activities ADD COLUMN actualStartMillis INTEGER")
                db.execSQL("ALTER TABLE activities ADD COLUMN actualEndMillis INTEGER")
            }
        }

        @Volatile private var INSTANCE: TravelDatabase? = null
        fun get(context: Context): TravelDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                TravelDatabase::class.java,
                "travel_planner.db"
            ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
        }
    }
}
