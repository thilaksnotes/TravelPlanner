package com.example.travelplanner.domain

import com.example.travelplanner.data.ActivityEntity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Derived display state. It is deliberately not persisted and never changes planned times. */
enum class StatusKind { UPCOMING, NOT_STARTED, IN_PROGRESS, ON_TIME, LATE, EARLY }
data class ActivityStatus(val kind: StatusKind, val label: String)

/**
 * Compares actual timestamps with the immutable planned date/time. Planned times are minutes
 * from midnight; actual times are epoch milliseconds. The device's current time zone is used.
 */
fun calculateActivityStatus(
    activity: ActivityEntity,
    date: String,
    today: Boolean,
    nowMillis: Long,
    zoneId: ZoneId = ZoneId.systemDefault()
): ActivityStatus {
    val localDate = runCatching { LocalDate.parse(date) }.getOrDefault(LocalDate.now(zoneId))
    fun plannedInstant(minutes: Int): Long = LocalDateTime.of(
        localDate,
        LocalTime.of((minutes / 60).coerceIn(0, 23), (minutes % 60).coerceIn(0, 59))
    ).atZone(zoneId).toInstant().toEpochMilli()

    val plannedStartMillis = plannedInstant(activity.estimatedStart)
    val plannedEndMillis = plannedInstant(activity.estimatedEnd)

    activity.actualEndMillis?.let { actualEnd ->
        val variance = ((actualEnd - plannedEndMillis) / 60_000L).toInt()
        return when {
            variance > 0 -> ActivityStatus(StatusKind.LATE, "Completed · ${formatVariance(variance)} behind")
            variance < 0 -> ActivityStatus(StatusKind.EARLY, "Completed · ${formatVariance(-variance)} ahead")
            else -> ActivityStatus(StatusKind.ON_TIME, "Completed on time")
        }
    }

    activity.actualStartMillis?.let { actualStart ->
        val startVariance = ((actualStart - plannedStartMillis) / 60_000L).toInt()
        val overrun = if (today) ((nowMillis - plannedEndMillis) / 60_000L).toInt().coerceAtLeast(0) else 0
        val startText = when {
            startVariance > 0 -> "Started ${formatVariance(startVariance)} late"
            startVariance < 0 -> "Started ${formatVariance(-startVariance)} early"
            else -> "Started on time"
        }
        val progressText = if (overrun > 0) " · ${formatVariance(overrun)} past planned end" else " · In progress"
        return ActivityStatus(if (overrun > 0 || startVariance > 0) StatusKind.LATE else StatusKind.IN_PROGRESS, startText + progressText)
    }

    if (!today || nowMillis < plannedStartMillis) return ActivityStatus(StatusKind.UPCOMING, "Upcoming")
    val overdue = ((nowMillis - plannedStartMillis) / 60_000L).toInt().coerceAtLeast(0)
    return ActivityStatus(StatusKind.NOT_STARTED, "Not started · ${formatVariance(overdue)} past planned start")
}

/** Formats a minute difference as HH:MM, retaining hours beyond 24. */
private fun formatVariance(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    return "%02d:%02d".format(safe / 60, safe % 60)
}
