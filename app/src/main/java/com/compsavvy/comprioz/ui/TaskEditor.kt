package com.compsavvy.comprioz.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.compsavvy.comprioz.data.DEFAULT_CATEGORIES
import com.compsavvy.comprioz.data.STATUS_DONE
import com.compsavvy.comprioz.data.STATUS_HOLD
import com.compsavvy.comprioz.data.STATUS_NEW
import com.compsavvy.comprioz.data.STATUS_PROGRESS
import com.compsavvy.comprioz.data.Task
import com.compsavvy.comprioz.data.isDone
import com.compsavvy.comprioz.logic.TaskParser
import com.compsavvy.comprioz.logic.at
import com.compsavvy.comprioz.logic.formatDue
import java.time.LocalDate
import java.util.Calendar

@Composable
fun TaskEditorDialog(request: EditorRequest, onDismiss: () -> Unit, onSave: (List<Task>) -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (request.brainDump) {
                BrainDumpEditor(request.text.orEmpty(), onDismiss, onSave)
            } else {
                SingleTaskEditor(request, onDismiss) { onSave(listOf(it)) }
            }
        }
    }
}

@Composable
private fun EditorTopBar(title: String, action: String, enabled: Boolean, onClose: () -> Unit, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close") }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Button(onClick = onAction, enabled = enabled, shape = RoundedCornerShape(12.dp)) { Text(action) }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SingleTaskEditor(request: EditorRequest, onDismiss: () -> Unit, onSave: (Task) -> Unit) {
    val context = LocalContext.current
    val base = request.task
    val parsed = remember(request) { request.text?.let { TaskParser.parse(it) } }

    var title by rememberSaveable { mutableStateOf(base?.title ?: parsed?.title ?: "") }
    var description by rememberSaveable { mutableStateOf(base?.description ?: "") }
    var category by rememberSaveable { mutableStateOf(base?.category ?: parsed?.category ?: "Personal") }
    var priority by rememberSaveable { mutableIntStateOf(base?.priority ?: parsed?.priority ?: 3) }
    var important by rememberSaveable { mutableStateOf(base?.important ?: ((parsed?.priority ?: 3) <= 3)) }
    var due by rememberSaveable { mutableStateOf<Long?>(base?.dueAt ?: parsed?.dueAt) }
    var minutes by rememberSaveable { mutableIntStateOf(base?.estimatedMinutes ?: 30) }
    var status by rememberSaveable { mutableStateOf(base?.status ?: STATUS_NEW) }
    var titleError by remember { mutableStateOf(false) }

    val pickDateTime: () -> Unit = {
        val cal = Calendar.getInstance()
        due?.let { cal.timeInMillis = it }
        DatePickerDialog(context, { _, y, m, d ->
            TimePickerDialog(context, { _, h, min ->
                cal.set(y, m, d, h, min, 0)
                cal.set(Calendar.MILLISECOND, 0)
                due = cal.timeInMillis
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show()
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        EditorTopBar(if (base == null) "New task" else "Edit task", "Save", true, onDismiss) {
            if (title.isBlank()) {
                titleError = true
            } else {
                val keepStatus = if (base?.isDone() == true) STATUS_DONE else status
                onSave(
                    (base ?: Task(title = "")).copy(
                        title = title.trim(), description = description.trim(), category = category,
                        priority = priority, important = important, dueAt = due,
                        estimatedMinutes = minutes, status = keepStatus
                    )
                )
            }
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (request.text != null) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Heard: “${request.text}”", fontWeight = FontWeight.SemiBold)
                        Text("Check the details below, then save.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            OutlinedTextField(
                value = title, onValueChange = { title = it; titleError = false },
                label = { Text("Task") },
                isError = titleError, supportingText = supporting(titleError, "Give the task a name"),
                trailingIcon = {
                    IconButton(onClick = {
                        if (title.isNotBlank()) {
                            val p = TaskParser.parse(title)
                            title = p.title
                            p.dueAt?.let { due = it }
                            priority = p.priority
                            if (p.category != "Personal") category = p.category
                        }
                    }) { Icon(Icons.Filled.AutoAwesome, contentDescription = "Detect date, time and priority") }
                },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            )
            OutlinedTextField(
                value = description, onValueChange = { description = it },
                label = { Text("Notes (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth()
            )

            FieldLabel("Priority")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..5).forEach { p ->
                    FilterChip(
                        selected = priority == p, onClick = { priority = p },
                        label = { Text(priorityLabel(p)) },
                        leadingIcon = { ColorDot(priorityColor(p)) }
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Important")
                    Text("Used by the priority matrix", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = important, onCheckedChange = { important = it })
            }

            FieldLabel("Due")
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = pickDateTime) {
                    Icon(Icons.Filled.Event, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(due?.let { formatDue(it) } ?: "Add date and time")
                }
                if (due != null) {
                    IconButton(onClick = { due = null }) { Icon(Icons.Filled.Close, contentDescription = "Remove due date") }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val today = LocalDate.now()
                FilterChip(selected = false, onClick = { due = at(today, 18) }, label = { Text("Today 6 PM") })
                FilterChip(selected = false, onClick = { due = at(today.plusDays(1), 10) }, label = { Text("Tomorrow 10 AM") })
                FilterChip(selected = false, onClick = { due = at(today.plusDays(7), 10) }, label = { Text("Next week") })
            }

            FieldLabel("Category")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DEFAULT_CATEGORIES.forEach { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) }) }
            }

            FieldLabel("Estimated time")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 45, 60, 90, 120).forEach { m ->
                    FilterChip(
                        selected = minutes == m, onClick = { minutes = m },
                        label = { Text(if (m < 60) "$m min" else "${m / 60.0}".removeSuffix(".0") + " h") }
                    )
                }
            }

            if (base != null && !base.isDone()) {
                FieldLabel("Status")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(STATUS_NEW to "New", STATUS_PROGRESS to "In progress", STATUS_HOLD to "On hold").forEach { (key, label) ->
                        FilterChip(selected = status == key, onClick = { status = key }, label = { Text(label) })
                    }
                }
            }

            Text(
                "Reminders follow priority. P1: 24 hours, 1 hour and 15 minutes before, and at the deadline. " +
                    "P2: 1 hour before and at the deadline. P3: 30 minutes before and at the deadline. P4: at the deadline. P5: none.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.padding(bottom = 24.dp))
        }
    }
}

@Composable
private fun BrainDumpEditor(initial: String, onDismiss: () -> Unit, onSave: (List<Task>) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val parsed = remember(text) { TaskParser.splitMany(text).map { TaskParser.parse(it) } }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        EditorTopBar("Brain dump", if (parsed.size == 1) "Add 1 task" else "Add ${parsed.size} tasks", parsed.isNotEmpty(), onDismiss) {
            onSave(parsed.map { p ->
                Task(title = p.title, priority = p.priority, dueAt = p.dueAt, category = p.category, important = p.priority <= 3)
            })
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Type, paste or dictate everything on your mind, one task per line. Dates, times and words like “urgent” are picked up automatically.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = text, onValueChange = { text = it },
                placeholder = { Text("Call the client tomorrow at 10 am\nUrgent: send the quotation before 4 pm\nउद्या सकाळी ९ वाजता बँकेत जा") },
                minLines = 6, modifier = Modifier.fillMaxWidth()
            )
            if (parsed.isNotEmpty()) FieldLabel("Preview")
            parsed.forEach { p ->
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        ColorDot(priorityColor(p.priority), 12.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(p.title, fontWeight = FontWeight.SemiBold)
                            Text(
                                priorityLabel(p.priority) + " · " + p.category + (p.dueAt?.let { " · " + formatDue(it) } ?: ""),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.padding(bottom = 24.dp))
        }
    }
}
