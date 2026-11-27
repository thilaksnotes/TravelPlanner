# Travel Planner (Android)

A personal, offline-first Android travel planner built with Kotlin, Jetpack Compose and Room.

## Version 0.2.0 – itinerary + manual live tracking

- Create trips with a name, destination and date range.
- Add trip days within the trip date range.
- Add timed activities with optional locations.
- The first activity defaults to 8:00 AM (editable).
- Each subsequent activity inherits the previous activity's estimated end time.
- Planned/estimated times are immutable during live tracking.
- Manually check in and check out of activities.
- Show actual check-in/check-out timestamps.
- Show activity status: upcoming, not started/late, in progress, completed ahead, on time or behind.
- Show a day progress count and progress bar.
- Store all trip data locally in Room; no account, internet or location permission is required.
- Includes a Room migration from database version 1 to 2, preserving trips already created in 0.1.0.

## Architecture

- **UI:** Jetpack Compose screens in `MainActivity.kt`.
- **Persistence:** Room entities, DAO and database under `data/`.
- **Domain rules:** `domain/ActivityTiming.kt` derives status from planned minutes-from-midnight and actual epoch-millisecond timestamps. Live status is derived at display time; it never rewrites the estimated schedule.
- **Migration:** `MIGRATION_1_2` adds nullable actual-time columns without deleting existing trip data.

## Open the project

1. Install Android Studio.
2. Open this `TravelPlanner` folder using **File → Open**.
3. Use JDK 17 for Gradle.
4. Allow Gradle sync and install the requested Android SDK components (compile SDK 36).
5. Select an Android device or emulator and press **Run**.

The source package does not include a prebuilt APK or Gradle wrapper. Android Studio can import the Gradle project and generate the wrapper/build output locally.

## Current limitations / next work

- Activity editing, deletion and reordering are not implemented yet.
- PDF/CSV export is not implemented yet.
- Overnight activities spanning midnight are not supported in this milestone.
- The live screen refreshes its displayed clock/status every 30 seconds while open. Actual timestamps are saved immediately when Check In/Check Out is tapped.
- No GPS, background location, cloud sync or user accounts are used.

## Suggested next milestone

Add editing/deleting/reordering with safe propagation of estimated start times, then add planned and actual PDF/CSV reports.
