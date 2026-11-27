# Architecture and timing rules

## Product scope

Travel Planner is initially a personal Android app. It is offline-first, requires no sign-in, and does not request location or network permissions. Actual timing is captured manually with Check In and Check Out.

## Layers

```text
Compose UI (MainActivity)
    | observes Flow<List<...>> and sends user actions
    v
Room DAO (TravelDao)
    | reads/writes entities
    v
Room database (TravelDatabase)

Domain timing rules (domain/ActivityTiming.kt)
    | derives status from planned and actual timestamps
    v
Compose UI renders status; no estimated values are mutated
```

- `data/Entities.kt`: trip, day and activity persistence models.
- `data/TravelDao.kt`: reactive reads and atomic check-in/check-out updates.
- `data/TravelDatabase.kt`: Room database and non-destructive 1→2 migration.
- `domain/ActivityTiming.kt`: pure derived timing status logic.
- `MainActivity.kt`: Compose screens and interaction wiring.

## Timing data model

| Field | Representation | Meaning |
|---|---|---|
| `estimatedStart` | Integer minutes from midnight | Planned activity start; immutable during live tracking |
| `estimatedEnd` | Integer minutes from midnight | Planned activity end; immutable during live tracking |
| `actualStartMillis` | Nullable epoch milliseconds | Actual Check In timestamp |
| `actualEndMillis` | Nullable epoch milliseconds | Actual Check Out timestamp |

The trip day's ISO date plus estimated minutes produces the planned instant in the device's local time zone. Actual timestamps are stored as instants, so they remain unambiguous if the device time zone changes later.

## Status rules

- **Upcoming:** the planned start is still in the future, or the day is not today.
- **Not started / late:** today has passed the planned start and no check-in exists. Display minutes since planned start.
- **In progress:** a check-in exists and the planned end has not passed.
- **Running late:** the activity is still active after its planned end, or it started after its planned start. Display the relevant minute difference.
- **Completed:** compare actual checkout against planned end. Positive variance means behind; negative variance means ahead.

The live screen refreshes the clock-derived status every 30 seconds while visible. Tapping Check In/Out persists the timestamp immediately. The next activity's planned start is copied from the previous activity's planned end when it is created; actual delays do not cascade into or rewrite later planned times.

## Data safety

Database version 2 adds two nullable columns to the activities table. Migration 1→2 uses `ALTER TABLE` and preserves existing trips, days and activities. Do not replace this with destructive migration fallback.

## Known scope limits in this build

- No overnight activity spanning midnight.
- No edit/delete/reorder UI yet.
- No report export yet.
- Check In is enabled only on the matching trip date; Check Out remains available for an already-started activity.
- No automatic location tracking, background service, push notification, cloud sync or account.
