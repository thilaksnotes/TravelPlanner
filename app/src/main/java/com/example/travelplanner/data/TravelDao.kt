package com.example.travelplanner.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TravelDao {
    @Query("SELECT * FROM trips ORDER BY startDate") fun observeTrips(): Flow<List<TripEntity>>
    @Insert suspend fun insertTrip(trip: TripEntity): Long
    @Query("SELECT * FROM trips WHERE id = :tripId LIMIT 1") suspend fun getTrip(tripId: Long): TripEntity?
    @Query("SELECT * FROM trip_days WHERE tripId = :tripId ORDER BY dayNumber") suspend fun getDaysForTrip(tripId: Long): List<TripDayEntity>
    @Query("DELETE FROM activities WHERE dayId IN (SELECT id FROM trip_days WHERE tripId = :tripId)") suspend fun deleteTripActivities(tripId: Long)
    @Query("DELETE FROM trip_days WHERE tripId = :tripId") suspend fun deleteTripDays(tripId: Long)
    @Query("DELETE FROM trips WHERE id = :tripId") suspend fun deleteTripRow(tripId: Long)

    @Transaction
    suspend fun deleteTripWithContents(tripId: Long) {
        deleteTripActivities(tripId)
        deleteTripDays(tripId)
        deleteTripRow(tripId)
    }

    @Query("SELECT * FROM trip_days WHERE tripId = :tripId ORDER BY dayNumber")
    fun observeDays(tripId: Long): Flow<List<TripDayEntity>>
    @Insert suspend fun insertDay(day: TripDayEntity): Long

    @Query("SELECT * FROM activities WHERE dayId = :dayId ORDER BY estimatedStart, sortOrder, id")
    fun observeActivities(dayId: Long): Flow<List<ActivityEntity>>
    @Insert suspend fun insertActivity(activity: ActivityEntity): Long
    @Query("SELECT * FROM trip_days WHERE id = :dayId LIMIT 1") suspend fun getDay(dayId: Long): TripDayEntity?
    @Query("SELECT * FROM activities WHERE dayId = :dayId ORDER BY estimatedStart DESC, estimatedEnd DESC, id DESC LIMIT 1")
    suspend fun lastActivity(dayId: Long): ActivityEntity?


    @Query("SELECT * FROM activities WHERE dayId = :dayId ORDER BY estimatedStart, estimatedEnd, id")
    suspend fun getActivitiesForDay(dayId: Long): List<ActivityEntity>

    @Query("UPDATE activities SET estimatedStart = :start, estimatedEnd = :end WHERE id = :activityId")
    suspend fun updateEstimatedTimes(activityId: Long, start: Int, end: Int)

    /**
     * Updates one planned activity and pushes any overlapping activity (and the
     * remainder of that chronological tail) forward by the same amount.
     * Activity durations and gaps are preserved. The operation is atomic.
     */
    @Transaction
    suspend fun rescheduleActivity(dayId: Long, activityId: Long, newStart: Int, newEnd: Int): Boolean {
        if (newStart < 0 || newEnd > 1439 || newEnd <= newStart) return false
        val all = getActivitiesForDay(dayId)
        val edited = all.firstOrNull { it.id == activityId } ?: return false
        if (edited.actualStartMillis != null) return false
        val others = all.filter { it.id != activityId }.sortedBy { it.estimatedStart }
        val firstConflictIndex = others.indexOfFirst { it.estimatedStart < newEnd && it.estimatedEnd > newStart }

        // If the edited activity overlaps an earlier or later activity, move the
        // first conflicting activity to the edited activity's end and shift the
        // complete following tail by the same delta.
        if (firstConflictIndex >= 0) {
            val first = others[firstConflictIndex]
            val delta = newEnd - first.estimatedStart
            if (others.drop(firstConflictIndex).any { it.estimatedEnd + delta > 1439 }) return false
            updateEstimatedTimes(activityId, newStart, newEnd)
            others.drop(firstConflictIndex).forEach { item ->
                updateEstimatedTimes(item.id, item.estimatedStart + delta, item.estimatedEnd + delta)
            }
        } else {
            updateEstimatedTimes(activityId, newStart, newEnd)
        }
        return true
    }

    @Query("UPDATE activities SET actualStartMillis = :startedAt WHERE id = :activityId AND actualStartMillis IS NULL")
    suspend fun checkIn(activityId: Long, startedAt: Long): Int

    @Query("UPDATE activities SET actualEndMillis = :endedAt WHERE id = :activityId AND actualStartMillis IS NOT NULL AND actualEndMillis IS NULL")
    suspend fun checkOut(activityId: Long, endedAt: Long): Int

    @Query("UPDATE activities SET actualStartMillis = :startMillis, actualEndMillis = :endMillis WHERE id = :activityId")
    suspend fun updateActualTimes(activityId: Long, startMillis: Long, endMillis: Long?)

    @Query("UPDATE activities SET actualStartMillis = :startMillis, actualEndMillis = :endMillis WHERE id = :activityId")
    suspend fun shiftActualTimes(activityId: Long, startMillis: Long, endMillis: Long?)

    /**
     * Corrects a logged activity. For a completed activity, every later checked activity
     * is shifted by the change in this activity's checkout time; its duration is preserved.
     * The edit and all shifts are committed atomically.
     */
    @Transaction
    suspend fun correctActualTimes(
        dayId: Long,
        activityId: Long,
        newStartMillis: Long,
        newEndMillis: Long?
    ): Boolean {
        val all = getActivitiesForDay(dayId)
        val edited = all.firstOrNull { it.id == activityId } ?: return false
        val oldStart = edited.actualStartMillis ?: return false
        if (newEndMillis != null && newEndMillis < newStartMillis) return false

        val delta = when {
            edited.actualEndMillis != null && newEndMillis != null && newEndMillis != edited.actualEndMillis ->
                newEndMillis - edited.actualEndMillis
            newStartMillis != oldStart -> newStartMillis - oldStart
            else -> 0L
        }

        // Do not allow the corrected activity to end after the next logged activity begins.
        val laterLogged = all.filter { it.id != activityId && it.actualStartMillis != null && it.actualStartMillis!! >= oldStart }
            .sortedBy { it.actualStartMillis }
        if (newEndMillis != null && laterLogged.isNotEmpty() && newEndMillis > (laterLogged.first().actualStartMillis!! + delta)) return false

        updateActualTimes(activityId, newStartMillis, newEndMillis)
        if (delta != 0L) {
            laterLogged.forEach { item ->
                val shiftedStart = item.actualStartMillis!! + delta
                val shiftedEnd = item.actualEndMillis?.plus(delta)
                shiftActualTimes(item.id, shiftedStart, shiftedEnd)
            }
        }
        return true
    }
}
