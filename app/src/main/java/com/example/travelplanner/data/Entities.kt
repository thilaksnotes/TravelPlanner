package com.example.travelplanner.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val destination: String,
    val startDate: String,
    val endDate: String
)

@Entity(tableName = "trip_days")
data class TripDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long,
    val dayNumber: Int,
    val date: String,
    val title: String = ""
)

@Entity(tableName = "activities")
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayId: Long,
    val title: String,
    val location: String = "",
    // Planned times are minutes from midnight and are never changed by live tracking.
    val estimatedStart: Int,
    val estimatedEnd: Int,
    val sortOrder: Int,
    // Actual timestamps are stored as epoch milliseconds for accurate date/time capture.
    val actualStartMillis: Long? = null,
    val actualEndMillis: Long? = null
)
