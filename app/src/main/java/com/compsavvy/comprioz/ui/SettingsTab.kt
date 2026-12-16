package com.compsavvy.comprioz.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.compsavvy.comprioz.data.LOCK_NONE
import com.compsavvy.comprioz.data.LOCK_PATTERN
import com.compsavvy.comprioz.data.LOCK_PIN
import com.compsavvy.comprioz.data.Profile
import com.compsavvy.comprioz.data.Task
import com.compsavvy.comprioz.logic.VOICE_LANGUAGES
import com.compsavvy.comprioz.reminders.ReminderScheduler

@Composable
fun SettingsTab(vm: MainViewModel, profile: Profile, tasks: List<Task>, biometric: BiometricLauncher) {
    val context = LocalContext.current
    val bin by vm.bin.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<String?>(null) }
    var resumeTick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumeTick++ }
    val bioHardware = remember(resumeTick) { isBiometricAvailable(context) }
    val exactAllowed = remember(resumeTick) { ReminderScheduler.canExact(context) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(4.dp))
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        // Profile
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).background(ElectricBlue, CircleShape), contentAlignment = Alignment.Center) {
                    Text(profile.firstName.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(profile.name, fontWeight = FontWeight.Bold)
                    Text(profile.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        listOf(profile.phone, profile.business).filter { it.isNotBlank() }.joinToString("  ·  "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { dialog = "profile" }) { Text("Edit") }
            }
        }

        Section("Appearance") {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("SYSTEM" to "Phone setting", "LIGHT" to "Light", "DARK" to "Dark").forEach { (key, label) ->
                    FilterChip(selected = profile.theme == key, onClick = { vm.setTheme(key) }, label = { Text(label) })
                }
            }
        }

        Section("Voice") {
            val current = VOICE_LANGUAGES.firstOrNull { it.first == profile.voiceLang }?.second ?: "Phone default"
            SettingRow(Icons.Filled.Language, "Voice language", "$current. Available languages depend on your phone's speech service.") { dialog = "lang" }
        }

        Section("Security") {
            SettingRow(
                Icons.Filled.Dialpad, if (profile.lockType == LOCK_PIN) "Change PIN" else "Use a PIN",
                if (profile.lockType == LOCK_PIN) "PIN lock is on" else "Lock the app with a 4 to 6 digit PIN"
            ) { dialog = "pin" }
            SettingRow(
                Icons.Filled.Apps, if (profile.lockType == LOCK_PATTERN) "Change pattern" else "Use a pattern",
                if (profile.lockType == LOCK_PATTERN) "Pattern lock is on" else "Lock the app with a pattern"
            ) { dialog = "pattern" }
            SwitchRow(
                Icons.Filled.Fingerprint, "Fingerprint or face unlock",
                when {
                    !bioHardware -> "Enrol a fingerprint or face in your phone's settings first"
                    profile.lockType == LOCK_NONE -> "Set a PIN or pattern first"
                    else -> "Uses the biometrics enrolled on this phone"
                },
                checked = profile.biometric,
                enabled = bioHardware && profile.lockType != LOCK_NONE
            ) { on -> if (on) biometric { vm.setBiometric(true) } else vm.setBiometric(false) }
            if (profile.lockType != LOCK_NONE) {
                SettingRow(Icons.Filled.LockOpen, "Turn off app lock", "Removes your PIN, pattern and biometric unlock") { dialog = "unlock" }
            }
        }

        Section("Reminders") {
            if (Build.VERSION.SDK_INT >= 31 && !exactAllowed) {
                SettingRow(Icons.Filled.Alarm, "Allow on-time reminders", "Android needs your permission for exact alarms") {
                    try {
                        context.startActivity(
                            Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName))
                        )
                    } catch (e: Exception) {
                        Toast.makeText(context, "Open Settings › Apps › ComPrioZ › Alarms & reminders", Toast.LENGTH_LONG).show()
                    }
                }
            }
            SettingRow(Icons.Filled.Notifications, "Notification settings", "Sound, vibration and pop-up style") {
                context.startActivity(
                    Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                )
            }
            Text(
                "If reminders arrive late, set ComPrioZ's battery usage to Unrestricted in your phone settings.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        Section("Rewards") {
            SwitchRow(Icons.Filled.EmojiEvents, "XP, levels and badges", "Turn off for a plain task list", checked = profile.gamification, enabled = true) {
                vm.setGamification(it)
            }
        }

        Section("Your data") {
            SettingRow(Icons.Filled.Download, "Export tasks (CSV)", "Share to email, WhatsApp or Drive") {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "ComPrioZ tasks export")
                    .putExtra(Intent.EXTRA_TEXT, vm.csv(tasks))
                context.startActivity(Intent.createChooser(send, "Export tasks"))
            }
            SettingRow(Icons.Filled.RestoreFromTrash, "Recycle bin", "${bin.size} deleted " + if (bin.size == 1) "task" else "tasks") { dialog = "bin" }
            SettingRow(Icons.Filled.DeleteForever, "Delete account and all data", "Permanently erases everything on this phone", danger = true) { dialog = "delete" }
        }

        // About
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(20.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BrandMark(56.dp)
                Text("ComPrioZ 1.0.0", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text("Speak. Prioritize. Achieve.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                CompanyLogo(Modifier.width(200.dp))
                Text("Developed by Compsavvy Solutions", style = MaterialTheme.typography.bodySmall)
                Text(
                    "Your tasks, profile and voice text stay on this phone. ComPrioZ has no ads, no tracking and no account server. Voice input is processed by your phone's speech service.",
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    when (dialog) {
        "pin" -> FullScreen(onDismiss = { dialog = null }) {
            PinCreate(onCancel = { dialog = null }) {
                vm.savePin(it)
                dialog = null
                Toast.makeText(context, "PIN saved", Toast.LENGTH_SHORT).show()
            }
        }
        "pattern" -> FullScreen(onDismiss = { dialog = null }) {
            PatternCreate(onCancel = { dialog = null }) {
                vm.savePattern(it)
                dialog = null
                Toast.makeText(context, "Pattern saved", Toast.LENGTH_SHORT).show()
            }
        }
        "unlock" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Turn off app lock?") },
            text = { Text("Anyone with your phone will be able to open ComPrioZ.") },
            confirmButton = { TextButton(onClick = { vm.disableLock(); dialog = null }) { Text("Turn off") } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } }
        )
        "profile" -> ProfileDialog(profile, onDismiss = { dialog = null }) { n, p, b ->
            vm.updateProfile(n, p, b)
            dialog = null
        }
        "lang" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Voice language") },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(VOICE_LANGUAGES) { (tag, label) ->
                        Row(
                            Modifier.fillMaxWidth().clickable { vm.setVoiceLanguage(tag); dialog = null }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = profile.voiceLang == tag, onClick = { vm.setVoiceLanguage(tag); dialog = null })
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("Close") } }
        )
        "bin" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Recycle bin") },
            text = {
                if (bin.isEmpty()) {
                    Text("The recycle bin is empty.")
                } else {
                    LazyColumn(Modifier.heightIn(max = 400.dp)) {
                        items(bin, key = { it.id }) { t ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ColorDot(priorityColor(t.priority))
                                Spacer(Modifier.width(10.dp))
                                Text(t.title, modifier = Modifier.weight(1f))
                                IconButton(onClick = { vm.restore(t) }) { Icon(Icons.Filled.Restore, contentDescription = "Restore") }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("Close") } },
            dismissButton = {
                if (bin.isNotEmpty()) TextButton(onClick = { vm.emptyBin() }) { Text("Empty bin", color = MaterialTheme.colorScheme.error) }
            }
        )
        "delete" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Delete account and all data?") },
            text = { Text("This permanently erases your profile, tasks, rewards and settings from this phone. It can't be undone.") },
            confirmButton = {
                TextButton(onClick = { dialog = null; vm.deleteEverything() }) {
                    Text("Delete everything", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
        )
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(vertical = 6.dp)) { content() }
        }
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, subtitle: String, danger: Boolean = false, onClick: () -> Unit) {
    val tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SwitchRow(
    icon: ImageVector, title: String, subtitle: String,
    checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun FullScreen(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) { content() }
        }
    }
}

@Composable
private fun ProfileDialog(profile: Profile, onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    var name by remember { mutableStateOf(profile.name) }
    var phone by remember { mutableStateOf(profile.phone) }
    var business by remember { mutableStateOf(profile.business) }
    val valid = name.trim().length >= 2 && phone.count { it.isDigit() } in 10..15
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Full name") }, singleLine = true)
                OutlinedTextField(phone, { v -> phone = v.filter { it.isDigit() || it == '+' || it == ' ' } }, label = { Text("Mobile number") }, singleLine = true)
                OutlinedTextField(business, { business = it }, label = { Text("Business (optional)") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name.trim(), phone.trim(), business.trim()) }, enabled = valid) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
