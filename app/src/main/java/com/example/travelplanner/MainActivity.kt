package com.example.travelplanner

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.travelplanner.data.*
import com.example.travelplanner.domain.StatusKind
import com.example.travelplanner.domain.calculateActivityStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import android.content.Context

private val Ink = Color(0xFF24312D)
private val Muted = Color(0xFF718078)
private val Paper = Color(0xFFF7F7F2)
private val Green = Color(0xFF39765B)
private val Red = Color(0xFFB54742)
private val Amber = Color(0xFFB7791F)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = TravelDatabase.get(this).travelDao()
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Green, background = Paper, surface = Color.White)) {
                TravelPlannerApp(dao)
            }
        }
    }
}

@Composable
private fun TravelPlannerApp(dao: TravelDao) {
    val trips by dao.observeTrips().collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var selectedTrip by remember { mutableStateOf<TripEntity?>(null) }
    var selectedDay by remember { mutableStateOf<TripDayEntity?>(null) }
    var showTripDialog by remember { mutableStateOf(false) }
    var showActivityDialog by remember { mutableStateOf(false) }

    Surface(Modifier.fillMaxSize(), color = Paper) {
        when {
            selectedDay != null -> DayScreen(
                dao = dao,
                day = selectedDay!!,
                onBack = { selectedDay = null },
                onAddActivity = { showActivityDialog = true }
            )
            selectedTrip != null -> TripScreen(
                dao = dao,
                trip = selectedTrip!!,
                onBack = { selectedTrip = null },
                onSelectDay = { selectedDay = it }
            )
            else -> HomeScreen(
                trips = trips,
                onCreate = { showTripDialog = true },
                onSelect = { selectedTrip = it },
                onDeleteTrip = { trip -> scope.launch { dao.deleteTripWithContents(trip.id) } }
            )
        }
    }

    if (showTripDialog) NewTripDialog(
        onDismiss = { showTripDialog = false },
        onSave = { title, destination, start, end ->
            scope.launch { dao.insertTrip(TripEntity(title = title, destination = destination, startDate = start, endDate = end)) }
            showTripDialog = false
        }
    )

    if (showActivityDialog && selectedDay != null) NewActivityDialog(
        dao = dao,
        day = selectedDay!!,
        onDismiss = { showActivityDialog = false },
        onSave = { title, location, start, end ->
            val dayId = selectedDay!!.id
            scope.launch {
                val last = dao.lastActivity(dayId)
                dao.insertActivity(
                    ActivityEntity(
                        dayId = dayId,
                        title = title,
                        location = location,
                        estimatedStart = start,
                        estimatedEnd = end,
                        sortOrder = (last?.sortOrder ?: -1) + 1
                    )
                )
            }
            showActivityDialog = false
        }
    )
}

@Composable
private fun HomeScreen(
    trips: List<TripEntity>,
    onCreate: () -> Unit,
    onSelect: (TripEntity) -> Unit,
    onDeleteTrip: (TripEntity) -> Unit
) {
    var tripPendingDelete by remember { mutableStateOf<TripEntity?>(null) }

    Column(Modifier.fillMaxSize().padding(22.dp)) {
        Spacer(Modifier.height(18.dp))
        Text("Steps Together", color = Ink, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(26.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("My trips", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            FilledTonalButton(onClick = onCreate) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(4.dp)); Text("New trip") }
        }
        Spacer(Modifier.height(12.dp))
        if (trips.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.CalendarMonth, null, tint = Green, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("No trips yet", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    Text("Create your first itinerary to get started.", color = Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = onCreate) { Text("Create a trip") }
                }
            }
        } else LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(trips, key = { it.id }) { trip ->
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(
                        Modifier.fillMaxWidth().clickable { onSelect(trip) }.padding(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(trip.title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Place, null, tint = Green, modifier = Modifier.size(15.dp))
                                    Text(trip.destination, color = Muted, fontSize = 13.sp)
                                }
                            }
                            IconButton(
                                onClick = { tripPendingDelete = trip },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete ${trip.title}", tint = Red)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("${trip.startDate}  –  ${trip.endDate}", color = Muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }

    tripPendingDelete?.let { trip ->
        AlertDialog(
            onDismissRequest = { tripPendingDelete = null },
            title = { Text("Delete trip?") },
            text = { Text("This will permanently delete ${trip.title}, all its days and all activities. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    tripPendingDelete = null
                    onDeleteTrip(trip)
                }) { Text("Delete", color = Red) }
            },
            dismissButton = {
                TextButton(onClick = { tripPendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TripScreen(dao: TravelDao, trip: TripEntity, onBack: () -> Unit, onSelectDay: (TripDayEntity) -> Unit) {
    val days by dao.observeDays(trip.id).collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri: Uri? ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                val currentTrip = dao.getTrip(trip.id) ?: return@withContext
                val tripDays = dao.getDaysForTrip(trip.id)
                val rows = tripDays.map { day -> day to dao.getActivitiesForDay(day.id) }
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    createTripPdf(currentTrip, rows, output)
                }
            }
        }
    }
    val nextDayDate = runCatching { LocalDate.parse(trip.startDate).plusDays(days.size.toLong()).toString() }.getOrDefault(trip.startDate)
    val canAddDay = days.size < 100 && nextDayDate <= trip.endDate

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            TopBar("My trips", onBack)
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(18.dp))
        Text(trip.title, color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text(trip.destination, color = Muted)
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Itinerary", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { pdfLauncher.launch("${safeFileName(trip.title)}-itinerary.pdf") }) {
                    Icon(Icons.Default.PictureAsPdf, "Export trip to PDF", tint = Green)
                }
                FilledTonalButton(enabled = canAddDay, onClick = {
                    scope.launch {
                        val next = days.size + 1
                        dao.insertDay(TripDayEntity(tripId = trip.id, dayNumber = next, date = nextDayDate, title = "Day $next"))
                    }
                }) { Icon(Icons.Default.Add, null); Text("Add day") }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (days.isEmpty()) {
            Text("No days added. Add your first day to start building the itinerary.", color = Muted, fontSize = 14.sp)
        } else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(days, key = { it.id }) { day ->
                Card(Modifier.fillMaxWidth().clickable { onSelectDay(day) }, shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).background(Color(0xFFE8F0E9), RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                            Text(day.dayNumber.toString(), color = Green, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(13.dp))
                        Column(Modifier.weight(1f)) {
                            Text(day.title, color = Ink, fontWeight = FontWeight.SemiBold)
                            Text(day.date, color = Muted, fontSize = 12.sp)
                        }
                        Text("Open  ›", color = Green, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun DayScreen(dao: TravelDao, day: TripDayEntity, onBack: () -> Unit, onAddActivity: () -> Unit) {
    val activities by dao.observeActivities(day.id).collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(day.id) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val today = LocalDate.now().toString() == day.date
    val completedCount = activities.count { it.actualEndMillis != null }
    val listState = rememberLazyListState()
    var autoScrolled by remember(day.id) { mutableStateOf(false) }
    LaunchedEffect(day.id, activities) {
        if (!autoScrolled && activities.isNotEmpty()) {
            // First active (checked in but not checked out), otherwise first unfinished activity.
            val activeIndex = activities.indexOfFirst { it.actualStartMillis != null && it.actualEndMillis == null }
            val nextIndex = activities.indexOfFirst { it.actualEndMillis == null }
            listState.scrollToItem(if (activeIndex >= 0) activeIndex else nextIndex.coerceAtLeast(0))
            autoScrolled = true
        }
    }
    var pendingTimeEntry by remember { mutableStateOf<Pair<ActivityEntity, Boolean>?>(null) }
    var pendingPlannedEdit by remember { mutableStateOf<ActivityEntity?>(null) }
    var pendingActualEdit by remember { mutableStateOf<ActivityEntity?>(null) }
    var actualEditError by remember { mutableStateOf(false) }
    var plannedEditError by remember { mutableStateOf(false) }
    pendingPlannedEdit?.let { activity ->
        EditPlannedTimeDialog(
            activity = activity,
            shiftError = plannedEditError,
            onDismiss = { pendingPlannedEdit = null; plannedEditError = false },
            onSave = { start, end ->
                scope.launch {
                    val saved = dao.rescheduleActivity(day.id, activity.id, start, end)
                    if (saved) { pendingPlannedEdit = null; plannedEditError = false }
                    else plannedEditError = true
                }
            }
        )
    }
    pendingActualEdit?.let { activity ->
        EditActualTimesDialog(
            activity = activity,
            saveError = actualEditError,
            onDismiss = { pendingActualEdit = null; actualEditError = false },
            onSave = { startMillis, endMillis ->
                scope.launch {
                    val saved = dao.correctActualTimes(day.id, activity.id, startMillis, endMillis)
                    if (saved) { pendingActualEdit = null; actualEditError = false }
                    else actualEditError = true
                }
            }
        )
    }
    pendingTimeEntry?.let { (activity, isCheckIn) ->
        ActualTimeDialog(
            dayDate = day.date,
            title = if (isCheckIn) "Check in: ${activity.title}" else "Check out: ${activity.title}",
            earliestMillis = if (isCheckIn) null else activity.actualStartMillis,
            onDismiss = { pendingTimeEntry = null },
            onSave = { selectedMillis ->
                scope.launch {
                    if (isCheckIn) dao.checkIn(activity.id, selectedMillis)
                    else dao.checkOut(activity.id, selectedMillis)
                }
                pendingTimeEntry = null
            }
        )
    }

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        TopBar("Day ${day.dayNumber}", onBack)
        Spacer(Modifier.height(12.dp))
        Text(day.title, color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text(day.date, color = Muted)
        Spacer(Modifier.height(12.dp))
        if (activities.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$completedCount of ${activities.size} activities completed", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Text("${if (activities.isEmpty()) 0 else completedCount * 100 / activities.size}%", color = Green, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            Spacer(Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { if (activities.isEmpty()) 0f else completedCount.toFloat() / activities.size },
                modifier = Modifier.fillMaxWidth(),
                color = Green,
                trackColor = Color(0xFFE4EAE4)
            )
            Spacer(Modifier.height(18.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Activities", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            FilledTonalButton(onClick = onAddActivity) { Icon(Icons.Default.Add, null); Text("Add activity") }
        }
        Spacer(Modifier.height(12.dp))
        if (activities.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.TopStart
            ) {
                Text(
                    "Add your first activity. The next activity will automatically start when the previous activity is estimated to end.",
                    color = Muted,
                    fontSize = 14.sp
                )
            }
        } else LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(activities, key = { it.id }) { activity ->
                val index = activities.indexOf(activity)
                val previousIsComplete = index == 0 || activities.getOrNull(index - 1)?.actualEndMillis != null
                val status = calculateActivityStatus(activity, day.date, today, nowMillis)
                val statusColor = when (status.kind) { StatusKind.LATE -> Red; StatusKind.EARLY -> Green; StatusKind.ON_TIME -> Green; StatusKind.UPCOMING -> Muted; StatusKind.IN_PROGRESS -> Amber; StatusKind.NOT_STARTED -> Amber }
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(15.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.width(92.dp)) {
                                Text(formatTime(activity.estimatedStart), color = Green, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(formatTime(activity.estimatedEnd), color = Muted, fontSize = 12.sp)
                                Text("PLANNED", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
                            }
                            Box(Modifier.width(2.dp).height(48.dp).background(Color(0xFFB8D0BE)))
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text(activity.title, color = Ink, fontWeight = FontWeight.SemiBold)
                                if (activity.location.isNotBlank()) Text(activity.location, color = Muted, fontSize = 12.sp)
                                Spacer(Modifier.height(5.dp))
                                Text(status.label, color = statusColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                if (activity.actualStartMillis != null && activity.actualEndMillis == null) {
                                    val plannedEndMillis = plannedTimestamp(day.date, activity.estimatedEnd)
                                    val remaining = plannedEndMillis - nowMillis
                                    Text(
                                        if (remaining >= 0) formatCountdown(remaining) else "−${formatCountdown(-remaining)}",
                                        color = if (remaining >= 0) Green else Red,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                if (activity.actualStartMillis == null) {
                                    IconButton(
                                        onClick = { pendingPlannedEdit = activity },
                                        modifier = Modifier.size(30.dp)
                                    ) { Icon(Icons.Default.Edit, "Edit planned time", tint = Muted, modifier = Modifier.size(17.dp)) }
                                }
                            }
                            if (activity.actualStartMillis != null || activity.actualEndMillis != null) {
                                IconButton(
                                    onClick = { pendingActualEdit = activity },
                                    modifier = Modifier.size(30.dp)
                                ) { Icon(Icons.Default.Edit, "Edit actual times", tint = Muted, modifier = Modifier.size(17.dp)) }
                            }
                        }
                        if (activity.actualStartMillis != null || activity.actualEndMillis != null) {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = Color(0xFFE9EDE8))
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("ACTUAL CHECK IN", color = Muted, fontSize = 9.sp, letterSpacing = .7.sp)
                                    Text(activity.actualStartMillis?.let(::formatTimestamp) ?: "—", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("ACTUAL CHECK OUT", color = Muted, fontSize = 9.sp, letterSpacing = .7.sp)
                                    Text(activity.actualEndMillis?.let(::formatTimestamp) ?: "—", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                        if (activity.actualStartMillis == null) {
                            Spacer(Modifier.height(10.dp))
                            Button(
                                enabled = previousIsComplete,
                                onClick = { pendingTimeEntry = activity to true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Schedule, null); Spacer(Modifier.width(6.dp)); Text("Check In")
                            }
                        } else if (activity.actualEndMillis == null) {
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { pendingTimeEntry = activity to false },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Green)
                            ) {
                                Icon(Icons.Default.Check, null); Spacer(Modifier.width(6.dp)); Text("Check Out")
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun TopBar(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back", tint = Ink) }
        Text(title, color = Muted, fontSize = 14.sp)
    }
}

@Composable
private fun NewTripDialog(onDismiss: () -> Unit, onSave: (String, String, String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var start by remember { mutableStateOf(LocalDate.now().toString()) }
    var end by remember { mutableStateOf(LocalDate.now().plusDays(1).toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create a trip") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Trip name") }, singleLine = true)
                OutlinedTextField(destination, { destination = it }, label = { Text("Destination") }, singleLine = true)
                DateField("Start date", start) { start = it; if (end < it) end = it }
                DateField("End date", end) { end = it }
            }
        },
        confirmButton = { TextButton(enabled = title.isNotBlank() && destination.isNotBlank() && end >= start, onClick = { onSave(title.trim(), destination.trim(), start, end) }) { Text("Create") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun NewActivityDialog(dao: TravelDao, day: TripDayEntity, onDismiss: () -> Unit, onSave: (String, String, Int, Int) -> Unit) {
    val activities by dao.observeActivities(day.id).collectAsStateWithLifecycle(initialValue = emptyList())
    var title by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var start by remember { mutableIntStateOf(8 * 60) }
    var end by remember { mutableIntStateOf(9 * 60) }
    LaunchedEffect(day.id, activities) {
        val previous = activities.maxByOrNull { it.estimatedStart }
        if (activities.isEmpty()) start = 8 * 60 else start = previous!!.estimatedEnd
        end = (start + 60).coerceAtMost(1439)
    }
    // A completed activity releases its planned slot at its actual checkout time.
    // This allows a new activity to use time saved by finishing early.
    fun occupiedEnd(activity: ActivityEntity): Int {
        val actualEnd = activity.actualEndMillis ?: return activity.estimatedEnd
        val actualDateTime = Instant.ofEpochMilli(actualEnd).atZone(ZoneId.systemDefault()).toLocalDateTime()
        if (actualDateTime.toLocalDate().toString() != day.date) return activity.estimatedEnd
        return (actualDateTime.hour * 60 + actualDateTime.minute).coerceIn(0, 1439)
    }
    val conflicts = activities.filter { start < occupiedEnd(it) && end > it.estimatedStart }
    val duration = end - start
    val suggestedStart = remember(start, end, activities) {
        var candidate = start
        val sorted = activities.sortedBy { it.estimatedStart }
        var changed: Boolean
        do {
            changed = false
            val collision = sorted.firstOrNull { candidate < occupiedEnd(it) && candidate + duration > it.estimatedStart }
            if (collision != null) {
                candidate = occupiedEnd(collision)
                changed = true
            }
        } while (changed && candidate + duration <= 1439)
        candidate.takeIf { it + duration <= 1439 && it != start }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add activity") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Activity name") }, singleLine = true)
                OutlinedTextField(location, { location = it }, label = { Text("Location (optional)") }, singleLine = true)
                Text("Estimated timing", fontWeight = FontWeight.SemiBold, color = Ink)
                TimeField("Start", start) { start = it; if (end <= it) end = (it + 60).coerceAtMost(1439) }
                TimeField("End", end) { end = it }
                Text("Start defaults to the latest activity's end. You can change it, provided there is no overlap.", color = Muted, fontSize = 12.sp)
                if (conflicts.isNotEmpty()) {
                    Text("Timing conflict: this activity overlaps with ${conflicts.joinToString { it.title }}. Resolve the overlap before adding it.", color = Red, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    if (suggestedStart != null) {
                        TextButton(onClick = { start = suggestedStart; end = suggestedStart + duration }) {
                            Text("Use next available time: ${formatTime(suggestedStart)} – ${formatTime(suggestedStart + duration)}")
                        }
                    } else {
                        Text("No adjacent time slot of this duration is available later today.", color = Red, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = title.isNotBlank() && end > start && end <= 1439 && conflicts.isEmpty(), onClick = { onSave(title.trim(), location.trim(), start, end) }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EditPlannedTimeDialog(
    activity: ActivityEntity,
    shiftError: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int, Int) -> Unit
) {
    var start by remember(activity.id) { mutableIntStateOf(activity.estimatedStart) }
    var end by remember(activity.id) { mutableIntStateOf(activity.estimatedEnd) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit planned time") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(activity.title, color = Ink, fontWeight = FontWeight.SemiBold)
                TimeField("Start", start) { start = it; if (end <= it) end = (it + (activity.estimatedEnd - activity.estimatedStart)).coerceAtMost(1439) }
                TimeField("End", end) { end = it }
                Text("If the new time overlaps another activity, the conflicting activity and subsequent schedule will be shifted forward. Activity durations and gaps are preserved.", color = Muted, fontSize = 12.sp)
                if (shiftError) Text("The schedule cannot be shifted further within this day. Choose an earlier time or shorter duration.", color = Red, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(enabled = end > start && end <= 1439, onClick = { onSave(start, end) }) { Text("Save changes") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}


@Composable
private fun EditActualTimesDialog(
    activity: ActivityEntity,
    saveError: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long, Long?) -> Unit
) {
    val zone = ZoneId.systemDefault()
    val initialStart = remember(activity.id, activity.actualStartMillis) {
        Instant.ofEpochMilli(activity.actualStartMillis!!).atZone(zone).toLocalDateTime()
    }
    val initialEnd = remember(activity.id, activity.actualEndMillis) {
        activity.actualEndMillis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime() }
    }
    var start by remember(activity.id, activity.actualStartMillis) { mutableStateOf(initialStart) }
    var end by remember(activity.id, activity.actualEndMillis) { mutableStateOf(initialEnd) }
    val context = LocalContext.current
    fun pickDate(value: LocalDateTime, onPicked: (LocalDateTime) -> Unit) {
        DatePickerDialog(context, { _, y, m, d -> onPicked(LocalDate.of(y, m + 1, d).atTime(value.toLocalTime())) }, value.year, value.monthValue - 1, value.dayOfMonth).show()
    }
    fun pickTime(value: LocalDateTime, onPicked: (LocalDateTime) -> Unit) {
        TimePickerDialog(context, { _, h, m -> onPicked(value.withHour(h).withMinute(m).withSecond(0).withNano(0)) }, value.hour, value.minute, false).show()
    }
    val startMillis = start.atZone(zone).toInstant().toEpochMilli()
    val endMillis = end?.atZone(zone)?.toInstant()?.toEpochMilli()
    val valid = endMillis == null || endMillis >= startMillis
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Correct actual times") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(activity.title, fontWeight = FontWeight.SemiBold, color = Ink)
                Text("Actual check-in", color = Muted, fontSize = 12.sp)
                OutlinedButton(onClick = { pickDate(start) { start = it } }, modifier = Modifier.fillMaxWidth()) { Text("Date: ${start.toLocalDate()}") }
                OutlinedButton(onClick = { pickTime(start) { start = it } }, modifier = Modifier.fillMaxWidth()) { Text("Time: ${start.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))}") }
                if (end != null) {
                    Text("Actual check-out", color = Muted, fontSize = 12.sp)
                    OutlinedButton(onClick = { pickDate(end!!) { end = it } }, modifier = Modifier.fillMaxWidth()) { Text("Date: ${end!!.toLocalDate()}") }
                    OutlinedButton(onClick = { pickTime(end!!) { end = it } }, modifier = Modifier.fillMaxWidth()) { Text("Time: ${end!!.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))}") }
                } else {
                    Text("This activity is still in progress. Only its check-in time can be corrected.", color = Muted, fontSize = 12.sp)
                }
                Text("If checkout changes, later checked activities will shift by the same amount, preserving their durations.", color = Muted, fontSize = 12.sp)
                if (!valid) Text("Check-out cannot be earlier than check-in.", color = Red, fontSize = 12.sp)
                if (saveError) Text("This correction conflicts with the next logged activity. Adjust the times and try again.", color = Red, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onSave(startMillis, endMillis) }) { Text("Save correction") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Date + time editor supports logging forgotten entries later and crossing midnight. */
@Composable
private fun ActualTimeDialog(
    dayDate: String,
    title: String,
    earliestMillis: Long?,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    val zone = ZoneId.systemDefault()
    val now = remember { LocalDateTime.now(zone).withSecond(0).withNano(0) }
    val initialDate = remember(dayDate) { runCatching { LocalDate.parse(dayDate) }.getOrDefault(now.toLocalDate()) }
    var chosenDate by remember(dayDate) { mutableStateOf(initialDate) }
    var chosenTime by remember { mutableStateOf(now.toLocalTime()) }
    val context = LocalContext.current
    val millis = LocalDateTime.of(chosenDate, chosenTime).atZone(zone).toInstant().toEpochMilli()
    val valid = earliestMillis == null || millis >= earliestMillis
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Select the actual date and time. You can log an earlier event.", color = Muted, fontSize = 13.sp)
                OutlinedButton(onClick = {
                    DatePickerDialog(context, { _, year, month, day ->
                        chosenDate = LocalDate.of(year, month + 1, day)
                    }, chosenDate.year, chosenDate.monthValue - 1, chosenDate.dayOfMonth).show()
                }, modifier = Modifier.fillMaxWidth()) { Text("Date: $chosenDate") }
                OutlinedButton(onClick = {
                    TimePickerDialog(context, { _, hour, minute ->
                        chosenTime = LocalTime.of(hour, minute)
                    }, chosenTime.hour, chosenTime.minute, false).show()
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("Time: ${chosenTime.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))}")
                }
                if (!valid) Text("Check-out must not be before check-in.", color = Red, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onSave(millis) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun DateField(label: String, value: String, onChange: (String) -> Unit) {
    val context = LocalContext.current
    OutlinedButton(onClick = {
        val date = runCatching { LocalDate.parse(value) }.getOrDefault(LocalDate.now())
        DatePickerDialog(context, { _, y, m, d -> onChange(LocalDate.of(y, m + 1, d).toString()) }, date.year, date.monthValue - 1, date.dayOfMonth).show()
    }, modifier = Modifier.fillMaxWidth()) { Text("$label: $value", modifier = Modifier.fillMaxWidth()) }
}

@Composable
private fun TimeField(label: String, minutes: Int, enabled: Boolean = true, onChange: (Int) -> Unit) {
    val context = LocalContext.current
    OutlinedButton(enabled = enabled, onClick = {
        TimePickerDialog(context, { _, h, m -> onChange(h * 60 + m) }, (minutes / 60) % 24, minutes % 60, false).show()
    }, modifier = Modifier.fillMaxWidth()) { Text("$label: ${formatTime(minutes)}", modifier = Modifier.fillMaxWidth()) }
}

private fun safeFileName(value: String): String = value.replace(Regex("[^A-Za-z0-9._-]+"), "-").trim('-').ifBlank { "travel" }

private fun createTripPdf(
    trip: TripEntity,
    dayRows: List<Pair<TripDayEntity, List<ActivityEntity>>>,
    output: java.io.OutputStream
) {
    val document = PdfDocument()
    val pageWidth = 595
    val pageHeight = 842
    val margin = 40f
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 22f; isFakeBoldText = true; color = android.graphics.Color.rgb(36, 49, 45) }
    val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 15f; isFakeBoldText = true; color = android.graphics.Color.rgb(57, 118, 91) }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10.5f; color = android.graphics.Color.rgb(45, 55, 50) }
    val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f; color = android.graphics.Color.GRAY }
    var pageNumber = 0
    var page: PdfDocument.Page? = null
    var canvas: android.graphics.Canvas? = null
    var y = 0f
    fun newPage() {
        page?.let { document.finishPage(it) }
        pageNumber++
        page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        canvas = page!!.canvas
        y = 48f
        if (pageNumber == 1) {
            canvas!!.drawText("${trip.title}", margin, y, titlePaint); y += 27f
            canvas!!.drawText(trip.destination, margin, y, bodyPaint); y += 16f
            canvas!!.drawText("${trip.startDate} to ${trip.endDate}", margin, y, mutedPaint); y += 26f
            canvas!!.drawLine(margin, y, pageWidth - margin, y, mutedPaint); y += 22f
        }
        canvas!!.drawText("Steps Together  •  ${trip.title}", margin, pageHeight - 24f, mutedPaint)
    }
    fun ensureSpace(required: Float) { if (y + required > pageHeight - 55f) newPage() }
    newPage()
    dayRows.forEach { (day, activities) ->
        ensureSpace(34f)
        canvas!!.drawText("${day.title}  •  ${day.date}", margin, y, headingPaint); y += 21f
        if (activities.isEmpty()) {
            canvas!!.drawText("No activities planned", margin + 8f, y, mutedPaint); y += 17f
        }
        activities.forEach { activity ->
            ensureSpace(48f)
            canvas!!.drawText(activity.title, margin + 8f, y, bodyPaint); y += 14f
            val planned = "Planned: ${formatTime(activity.estimatedStart)} – ${formatTime(activity.estimatedEnd)}"
            val actual = "Actual: ${activity.actualStartMillis?.let(::formatTimestamp) ?: "—"} – ${activity.actualEndMillis?.let(::formatTimestamp) ?: "—"}"
            canvas!!.drawText(planned, margin + 18f, y, mutedPaint); y += 12f
            canvas!!.drawText(actual, margin + 18f, y, mutedPaint); y += 16f
        }
        y += 8f
    }
    page?.let { document.finishPage(it) }
    document.writeTo(output)
    document.close()
}

private fun plannedTimestamp(dayDate: String, minutes: Int): Long {
    val date = runCatching { LocalDate.parse(dayDate) }.getOrDefault(LocalDate.now())
    return LocalDateTime.of(date, LocalTime.of((minutes / 60).coerceIn(0, 23), (minutes % 60).coerceIn(0, 59)))
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

private fun formatCountdown(millis: Long): String {
    val totalSeconds = (millis / 1_000L).coerceAtLeast(0)
    val hours = totalSeconds / 3_600
    val minutes = (totalSeconds % 3_600) / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, seconds)
}

private fun formatTime(minutes: Int): String {
    val h = (minutes / 60) % 24
    val m = minutes % 60
    val suffix = if (h < 12) "AM" else "PM"
    val hour = when (h % 12) { 0 -> 12; else -> h % 12 }
    return String.format(Locale.getDefault(), "%d:%02d %s", hour, m, suffix)
}

private fun formatTimestamp(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
