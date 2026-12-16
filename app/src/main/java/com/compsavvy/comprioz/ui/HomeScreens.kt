package com.compsavvy.comprioz.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.compsavvy.comprioz.data.Levels
import com.compsavvy.comprioz.data.Profile
import com.compsavvy.comprioz.data.Task
import com.compsavvy.comprioz.data.isDone
import com.compsavvy.comprioz.logic.DAY
import com.compsavvy.comprioz.logic.Smart
import com.compsavvy.comprioz.logic.TaskParser
import com.compsavvy.comprioz.logic.formatDue
import com.compsavvy.comprioz.logic.formatTime
import com.compsavvy.comprioz.logic.startOfDay
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class EditorRequest(val task: Task? = null, val text: String? = null, val brainDump: Boolean = false)

private data class Tab(val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab("Home", Icons.Filled.Home),
    Tab("Tasks", Icons.Filled.Checklist),
    Tab("Matrix", Icons.Filled.GridView),
    Tab("Progress", Icons.Filled.EmojiEvents),
    Tab("Settings", Icons.Filled.Settings),
)

@Composable
fun HomeScreen(
    vm: MainViewModel,
    profile: Profile,
    biometric: BiometricLauncher,
    sharedText: String?,
    onShareConsumed: () -> Unit,
) {
    val context = LocalContext.current
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editor by remember { mutableStateOf<EditorRequest?>(null) }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    LaunchedEffect(sharedText) {
        val text = sharedText
        if (!text.isNullOrBlank()) {
            editor = EditorRequest(text = TaskParser.splitMany(text).joinToString("\n"), brainDump = true)
            onShareConsumed()
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == Activity.RESULT_OK && !heard.isNullOrBlank()) {
            val parts = TaskParser.splitMany(heard)
            editor = if (parts.size > 1) EditorRequest(text = parts.joinToString("\n"), brainDump = true)
            else EditorRequest(text = heard)
        }
    }
    val startVoice: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say your task, for example: call the client tomorrow at 10 am")
            if (profile.voiceLang.isNotBlank()) putExtra(RecognizerIntent.EXTRA_LANGUAGE, profile.voiceLang)
        }
        try {
            voiceLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "Speech recognition isn't available on this phone. Type your task instead.", Toast.LENGTH_LONG).show()
            editor = EditorRequest()
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                TABS.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label) }
                    )
                }
            }
        },
        floatingActionButton = {
            if (tab <= 2) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SmallFloatingActionButton(onClick = { editor = EditorRequest() }) {
                        Icon(Icons.Filled.Add, contentDescription = "Add task")
                    }
                    FloatingActionButton(onClick = startVoice, containerColor = ElectricBlue, contentColor = Color.White) {
                        Icon(Icons.Filled.Mic, contentDescription = "Add task by voice")
                    }
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            Crossfade(targetState = tab, label = "tabs") { current ->
                when (current) {
                    0 -> DashboardTab(
                        vm, profile, tasks,
                        onEdit = { editor = EditorRequest(task = it) },
                        onVoice = startVoice,
                        onBrainDump = { editor = EditorRequest(brainDump = true) },
                        onOpenTasks = { tab = 1 }
                    )
                    1 -> TasksTab(vm, tasks) { editor = EditorRequest(task = it) }
                    2 -> MatrixTab(tasks) { editor = EditorRequest(task = it) }
                    3 -> ProgressTab(vm, profile, tasks)
                    else -> SettingsTab(vm, profile, tasks, biometric)
                }
            }
        }
    }

    editor?.let { request ->
        TaskEditorDialog(
            request = request,
            onDismiss = { editor = null },
            onSave = { list ->
                list.forEach { t -> if (t.id == 0L) vm.addTask(t) else vm.updateTask(t) }
                editor = null
                Toast.makeText(context, if (list.size == 1) "Task saved" else "${list.size} tasks saved", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

// ---------------- Dashboard ----------------

@Composable
private fun DashboardTab(
    vm: MainViewModel,
    profile: Profile,
    tasks: List<Task>,
    onEdit: (Task) -> Unit,
    onVoice: () -> Unit,
    onBrainDump: () -> Unit,
    onOpenTasks: () -> Unit,
) {
    val context = LocalContext.current
    val now = remember(tasks) { System.currentTimeMillis() }
    val todayStart = startOfDay(now)
    val tomorrow = todayStart + DAY
    val pending = Smart.pending(tasks)
    val doneToday = tasks.count { it.isDone() && (it.completedAt ?: 0L) >= todayStart }
    val dueToday = pending.count { (it.dueAt ?: Long.MAX_VALUE) < tomorrow }
    val progress = if (doneToday + dueToday == 0) 0f else doneToday.toFloat() / (doneToday + dueToday)
    val overdue = pending.count { Smart.isOverdue(it, now) }
    val minutesToday = pending.filter { (it.dueAt ?: Long.MAX_VALUE) < tomorrow }.sumOf { it.estimatedMinutes }
    var energy by rememberSaveable { mutableIntStateOf(1) }
    val next = Smart.nextBest(tasks, now, energy)
    val top = Smart.top3(tasks, now)
    var showPlan by remember { mutableStateOf(false) }
    var confirmTomorrow by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            val hour = LocalTime.now().hour
            val greeting = when {
                hour < 12 -> "Good morning"
                hour < 17 -> "Good afternoon"
                else -> "Good evening"
            }
            Column {
                Text("$greeting, ${profile.firstName}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item { HeroCard(progress, doneToday, dueToday, profile) }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = onVoice, label = { Text("Voice add") }, leadingIcon = { Icon(Icons.Filled.Mic, null) })
                AssistChip(onClick = onBrainDump, label = { Text("Brain dump") }, leadingIcon = { Icon(Icons.Filled.Psychology, null) })
                AssistChip(onClick = { showPlan = true }, label = { Text("Plan my day") }, leadingIcon = { Icon(Icons.Filled.AutoAwesome, null) })
                AssistChip(onClick = { confirmTomorrow = true }, label = { Text("Tomorrow ready") }, leadingIcon = { Icon(Icons.Filled.Event, null) })
            }
        }
        if (overdue > 0) {
            item {
                NoticeCard(
                    "$overdue overdue " + if (overdue == 1) "task" else "tasks",
                    "Open them to reschedule or complete.",
                    onClick = onOpenTasks
                )
            }
        }
        if (minutesToday > 8 * 60) {
            item {
                NoticeCard(
                    "Today holds ${minutesToday / 60} hours of work",
                    "That is more than an 8-hour day. Postpone some P4 and P5 tasks.",
                    onClick = onOpenTasks
                )
            }
        }
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Bolt, null, tint = RewardGold)
                        Spacer(Modifier.width(6.dp))
                        Text("Next best task", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Low energy", "Medium", "High energy").forEachIndexed { i, label ->
                            FilterChip(selected = energy == i, onClick = { energy = i }, label = { Text(label) })
                        }
                    }
                    if (next == null) {
                        Text("Nothing pending. Add a task with the mic button.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(next.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            priorityLabel(next.priority) + " · about ${next.estimatedMinutes} min" +
                                (next.dueAt?.let { " · due " + formatDue(it) } ?: ""),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { vm.toggleDone(next) }) { Text("Complete") }
                            OutlinedButton(onClick = { vm.postpone(next) }) { Text("Postpone a day") }
                        }
                    }
                }
            }
        }
        item { SectionTitle("Top 3 priorities") }
        if (top.isEmpty()) {
            item { Text("Your top priorities appear here once you add tasks.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(top, key = { it.id }) { t -> TaskCard(t, now, vm, onEdit) }
        item { DeadlineRadar(pending, now) }
        item {
            Text(
                "Developed by Compsavvy Solutions",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
        }
    }

    if (showPlan) {
        val plan = remember(tasks) { Smart.planDay(tasks, System.currentTimeMillis()) }
        AlertDialog(
            onDismissRequest = { showPlan = false },
            title = { Text("Your plan for today") },
            text = {
                if (plan.isEmpty()) {
                    Text("No time left in today's 9 AM to 7 PM window, or nothing is pending. Use Tomorrow ready to move today's work.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(plan) { b ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ColorDot(priorityColor(b.task.priority))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(b.task.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${formatTime(b.start)} – ${formatTime(b.end)}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        item {
                            Text(
                                "Includes a 10-minute break between tasks. Deadlines and appointments are not changed.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPlan = false }) { Text("Done") } }
        )
    }

    if (confirmTomorrow) {
        AlertDialog(
            onDismissRequest = { confirmTomorrow = false },
            title = { Text("Move today's unfinished tasks to tomorrow?") },
            text = { Text("Each task keeps its time of day. Completed tasks are not touched.") },
            confirmButton = {
                TextButton(onClick = {
                    val moved = vm.moveTodayToTomorrow()
                    confirmTomorrow = false
                    Toast.makeText(context, "$moved tasks moved to tomorrow", Toast.LENGTH_SHORT).show()
                }) { Text("Move tasks") }
            },
            dismissButton = { TextButton(onClick = { confirmTomorrow = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun HeroCard(progress: Float, doneToday: Int, dueToday: Int, profile: Profile) {
    val animated by animateFloatAsState(progress, tween(900), label = "progress")
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(ElectricBlue, Color(0xFF0A2C8F), MidnightNavy)))
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { animated },
                    modifier = Modifier.size(92.dp),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.2f),
                    strokeWidth = 9.dp
                )
                Text("${(animated * 100).toInt()}%", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.width(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Today's progress", color = Color.White.copy(alpha = 0.8f))
                Text("$doneToday done · $dueToday to go", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                if (profile.gamification) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Star, null, tint = RewardGold, modifier = Modifier.size(16.dp))
                        Text(" ${profile.xp} XP · ${Levels.name(profile.xp)}", color = Color.White)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocalFireDepartment, null, tint = RewardGold, modifier = Modifier.size(16.dp))
                        Text(" ${profile.activeStreak}-day streak", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun NoticeCard(title: String, body: String, onClick: () -> Unit) {
    Card(
        onClick = onClick, shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CriticalRed.copy(alpha = 0.10f))
    ) {
        Row(Modifier.padding(14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Warning, null, tint = CriticalRed)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold, color = CriticalRed)
                Text(body, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun DeadlineRadar(pending: List<Task>, now: Long) {
    val windows = listOf("24 hours" to DAY, "3 days" to 3 * DAY, "7 days" to 7 * DAY, "30 days" to 30 * DAY)
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Schedule, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text("Deadline radar", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                windows.forEach { (label, span) ->
                    val count = pending.count { t -> t.dueAt?.let { it in now..(now + span) } ?: false }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$count", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// ---------------- Task card ----------------

@Composable
fun TaskCard(task: Task, now: Long, vm: MainViewModel, onEdit: (Task) -> Unit, modifier: Modifier = Modifier) {
    var menu by remember { mutableStateOf(false) }
    val done = task.isDone()
    val overdue = Smart.isOverdue(task, now)
    val pColor = priorityColor(task.priority)
    Card(
        onClick = { onEdit(task) },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(pColor))
            Row(Modifier.weight(1f).padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.toggleDone(task) }) {
                    Icon(
                        if (done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                        contentDescription = if (done) "Mark as not done" else "Mark as done",
                        tint = if (done) SuccessGreen else pColor
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        task.title,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                        textDecoration = if (done) TextDecoration.LineThrough else null,
                        color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PriorityPill(task.priority)
                        Text(task.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    task.dueAt?.let {
                        Text(
                            (if (overdue) "Overdue · " else "") + formatDue(it),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More actions") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; onEdit(task) })
                        if (!done) DropdownMenuItem(text = { Text("Postpone a day") }, onClick = { menu = false; vm.postpone(task) })
                        DropdownMenuItem(text = { Text("Duplicate") }, onClick = { menu = false; vm.duplicate(task) })
                        DropdownMenuItem(text = { Text("Move to recycle bin") }, onClick = { menu = false; vm.delete(task) })
                    }
                }
            }
        }
    }
}

// ---------------- Tasks list ----------------

private val FILTERS = listOf("All", "Today", "Upcoming", "Overdue", "High priority", "Done")

@Composable
private fun TasksTab(vm: MainViewModel, tasks: List<Task>, onEdit: (Task) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(FILTERS.first()) }
    val now = remember(tasks) { System.currentTimeMillis() }
    val tomorrow = startOfDay(now) + DAY
    val list = tasks.filter { t ->
        val matches = query.isBlank() || t.title.contains(query, true) ||
            t.category.contains(query, true) || t.description.contains(query, true)
        matches && when (filter) {
            "Today" -> !t.isDone() && (t.dueAt ?: Long.MAX_VALUE) < tomorrow
            "Upcoming" -> !t.isDone() && (t.dueAt ?: 0L) >= tomorrow
            "Overdue" -> Smart.isOverdue(t, now)
            "High priority" -> !t.isDone() && t.priority <= 2
            "Done" -> t.isDone()
            else -> true
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(20.dp))
        Text("My tasks", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("Search tasks") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, "Clear search") }
            },
            singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FILTERS.forEach { f -> FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f) }) }
        }
        if (list.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Checklist, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                Text(
                    if (tasks.isEmpty()) "No tasks yet. Tap the mic and say what you need to do." else "No tasks match this filter.",
                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 140.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(list, key = { it.id }) { t -> TaskCard(t, now, vm, onEdit, Modifier.animateItem()) }
            }
        }
    }
}

// ---------------- Eisenhower matrix ----------------

private data class Quadrant(val title: String, val subtitle: String, val color: Color)

@Composable
private fun MatrixTab(tasks: List<Task>, onEdit: (Task) -> Unit) {
    val now = remember(tasks) { System.currentTimeMillis() }
    val groups = Smart.pending(tasks).groupBy { Smart.quadrant(it, now) }
    val quads = listOf(
        Quadrant("Do first", "Urgent and important", CriticalRed),
        Quadrant("Schedule", "Important, not urgent", ElectricBlue),
        Quadrant("Delegate", "Urgent, not important", HighOrange),
        Quadrant("Defer or remove", "Neither urgent nor important", SomedayGrey),
    )
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 140.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column {
                Text("Priority matrix", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Urgent means P1 or due within 48 hours. Set importance when you edit a task.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        for (row in 0..1) {
            item {
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (col in 0..1) {
                        val q = row * 2 + col
                        QuadrantCard(quads[q], groups[q].orEmpty(), Modifier.weight(1f).fillMaxHeight(), onEdit)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuadrantCard(q: Quadrant, tasks: List<Task>, modifier: Modifier, onEdit: (Task) -> Unit) {
    Card(modifier = modifier, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = q.color.copy(alpha = 0.10f))) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(q.title, fontWeight = FontWeight.Bold, color = q.color, modifier = Modifier.weight(1f))
                Text("${tasks.size}", fontWeight = FontWeight.Bold, color = q.color, style = MaterialTheme.typography.titleLarge)
            }
            Text(q.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            if (tasks.isEmpty()) Text("Clear", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            tasks.take(5).forEach { t ->
                Text(
                    "• " + t.title, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().clickable { onEdit(t) }.padding(vertical = 4.dp)
                )
            }
            if (tasks.size > 5) Text("+${tasks.size - 5} more", style = MaterialTheme.typography.labelSmall, color = q.color)
        }
    }
}

// ---------------- Progress, rewards and reports ----------------

@Composable
private fun ProgressTab(vm: MainViewModel, profile: Profile, tasks: List<Task>) {
    val context = LocalContext.current
    val now = remember(tasks) { System.currentTimeMillis() }
    val today = startOfDay(now)
    val weekStart = today - 6 * DAY
    val done = tasks.filter { it.isDone() }
    val doneWeek = done.filter { (it.completedAt ?: 0L) >= weekStart }
    val onTime = doneWeek.count { (it.completedAt ?: 0L) <= (it.dueAt ?: Long.MAX_VALUE) }
    val onTimeRate = if (doneWeek.isEmpty()) 0 else onTime * 100 / doneWeek.size
    val pending = Smart.pending(tasks)
    val overdue = pending.count { Smart.isOverdue(it, now) }
    val daily = (6 downTo 0).map { d ->
        val start = today - d * DAY
        done.count { (it.completedAt ?: 0L) in start until start + DAY }
    }
    val labels = (6 downTo 0).map { d -> LocalDate.now().minusDays(d.toLong()).dayOfWeek.name.take(1) }

    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text("Progress", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        if (profile.gamification) item { LevelCard(profile) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Done in 7 days", "${doneWeek.size}", Icons.Filled.CheckCircle, SuccessGreen, Modifier.weight(1f))
                StatTile("Pending", "${pending.size}", Icons.Filled.Checklist, ElectricBlue, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Overdue", "$overdue", Icons.Filled.Warning, CriticalRed, Modifier.weight(1f))
                StatTile("On time", "$onTimeRate%", Icons.Filled.Schedule, RewardGold, Modifier.weight(1f))
            }
        }
        item { WeeklyChart(daily, labels) }
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Completion by priority", fontWeight = FontWeight.Bold)
                    for (p in 1..5) {
                        val total = tasks.count { it.priority == p }
                        val completed = done.count { it.priority == p }
                        Column {
                            Row {
                                Text(priorityLabel(p), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Text("$completed / $total", style = MaterialTheme.typography.bodySmall)
                            }
                            LinearProgressIndicator(
                                progress = { if (total == 0) 0f else completed.toFloat() / total },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                color = priorityColor(p),
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
            }
        }
        if (profile.gamification) item { Badges(profile, done, now) }
        item {
            Button(
                onClick = {
                    val report = buildString {
                        appendLine("ComPrioZ weekly report for ${profile.name}")
                        appendLine("Completed in the last 7 days: ${doneWeek.size}")
                        appendLine("Pending: ${pending.size}  ·  Overdue: $overdue")
                        appendLine("On-time completion: $onTimeRate%")
                        if (profile.gamification) appendLine("XP: ${profile.xp} (${Levels.name(profile.xp)})")
                        appendLine()
                        appendLine("Top priorities:")
                        Smart.top3(tasks, now).forEach { appendLine("• ${it.title} (${priorityLabel(it.priority)})") }
                        appendLine()
                        append("Sent from ComPrioZ by Compsavvy Solutions")
                    }
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, "ComPrioZ weekly report")
                        .putExtra(Intent.EXTRA_TEXT, report)
                    context.startActivity(Intent.createChooser(send, "Share report"))
                },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Filled.Share, null)
                Spacer(Modifier.width(8.dp))
                Text("Share weekly report")
            }
        }
    }
}

@Composable
private fun LevelCard(profile: Profile) {
    val level = Levels.level(profile.xp)
    val next = Levels.nextAt(profile.xp)
    val animated by animateFloatAsState(Levels.progress(profile.xp), tween(900), label = "level")
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(MidnightNavy, Color(0xFF0A2C8F))))
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.EmojiEvents, null, tint = RewardGold, modifier = Modifier.size(36.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Level $level", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelLarge)
                    Text(Levels.name(profile.xp), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                }
                Text("${profile.xp} XP", color = RewardGold, fontWeight = FontWeight.Bold)
            }
            LinearProgressIndicator(
                progress = { animated },
                modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                color = RewardGold, trackColor = Color.White.copy(alpha = 0.18f)
            )
            Text(
                if (next == null) "Top level reached." else "${next - profile.xp} XP to the next level",
                color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocalFireDepartment, null, tint = RewardGold, modifier = Modifier.size(18.dp))
                Text(" ${profile.activeStreak}-day streak", color = Color.White)
            }
        }
    }
}

@Composable
private fun WeeklyChart(values: List<Int>, labels: List<String>) {
    val barColor = MaterialTheme.colorScheme.primary
    val maxValue = maxOf(1, values.maxOrNull() ?: 0)
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp)) {
            Text("Tasks completed, last 7 days", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            Canvas(Modifier.fillMaxWidth().height(120.dp)) {
                val slot = size.width / values.size
                val barWidth = slot * 0.5f
                values.forEachIndexed { i, v ->
                    val h = if (v == 0) 6f else size.height * v / maxValue
                    drawRoundRect(
                        color = if (i == values.lastIndex) barColor else barColor.copy(alpha = 0.45f),
                        topLeft = Offset(i * slot + (slot - barWidth) / 2f, size.height - h),
                        size = Size(barWidth, h),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                }
            }
            Row(Modifier.fillMaxWidth()) {
                values.forEachIndexed { i, v ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(labels[i], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$v", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun Badges(profile: Profile, done: List<Task>, now: Long) {
    val badges = listOf(
        Triple("First win", "Complete your first task", done.isNotEmpty()),
        Triple("Getting going", "Complete 10 tasks", done.size >= 10),
        Triple("Half century", "Complete 50 tasks", done.size >= 50),
        Triple("Critical crusher", "Complete 10 P1 tasks", done.count { it.priority == 1 } >= 10),
        Triple("On fire", "Reach a 7-day streak", profile.activeStreak >= 7),
        Triple("Early bird", "Finish 5 tasks before their deadline",
            done.count { t -> t.dueAt?.let { (t.completedAt ?: now) <= it } ?: false } >= 5),
    )
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Badges", fontWeight = FontWeight.Bold)
            badges.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { (name, desc, earned) ->
                        Row(
                            Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                                .background(if (earned) RewardGold.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.EmojiEvents, null,
                                tint = if (earned) RewardGold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text(desc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
