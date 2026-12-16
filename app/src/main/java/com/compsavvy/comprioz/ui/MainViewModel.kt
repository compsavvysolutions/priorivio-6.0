package com.compsavvy.comprioz.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.compsavvy.comprioz.data.AppDatabase
import com.compsavvy.comprioz.data.LOCK_NONE
import com.compsavvy.comprioz.data.LOCK_PATTERN
import com.compsavvy.comprioz.data.LOCK_PIN
import com.compsavvy.comprioz.data.PrefKeys
import com.compsavvy.comprioz.data.Profile
import com.compsavvy.comprioz.data.STATUS_NEW
import com.compsavvy.comprioz.data.Task
import com.compsavvy.comprioz.data.TaskOps
import com.compsavvy.comprioz.data.UserPrefs
import com.compsavvy.comprioz.data.isDone
import com.compsavvy.comprioz.logic.DAY
import com.compsavvy.comprioz.logic.Secure
import com.compsavvy.comprioz.logic.formatDue
import com.compsavvy.comprioz.logic.startOfDay
import com.compsavvy.comprioz.reminders.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val dao = db.tasks()
    private val prefs = UserPrefs(app)
    private val ctx: Application get() = getApplication()

    val profile: StateFlow<Profile?> = prefs.flow.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val tasks: StateFlow<List<Task>> = dao.observeActive().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val bin: StateFlow<List<Task>> = dao.observeDeleted().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // ---------- Account & security ----------

    fun register(name: String, email: String, phone: String, business: String, role: String) {
        viewModelScope.launch { prefs.register(name, email, phone, business, role) }
    }

    fun updateProfile(name: String, phone: String, business: String) {
        viewModelScope.launch {
            prefs.edit {
                it[PrefKeys.NAME] = name
                it[PrefKeys.PHONE] = phone
                it[PrefKeys.BUSINESS] = business
            }
        }
    }

    private fun salt(): String = profile.value?.salt.orEmpty()

    fun savePin(pin: String) {
        val hash = Secure.hash(pin, salt())
        viewModelScope.launch {
            prefs.edit {
                it[PrefKeys.PIN] = hash
                it[PrefKeys.LOCK] = LOCK_PIN
            }
        }
    }

    fun savePattern(pattern: List<Int>) {
        val hash = Secure.hash(pattern.joinToString("-"), salt())
        viewModelScope.launch {
            prefs.edit {
                it[PrefKeys.PATTERN] = hash
                it[PrefKeys.LOCK] = LOCK_PATTERN
            }
        }
    }

    fun verifyPin(pin: String): Boolean = profile.value?.let { it.pinHash.isNotEmpty() && Secure.hash(pin, it.salt) == it.pinHash } ?: false

    fun verifyPattern(pattern: List<Int>): Boolean = profile.value?.let {
        it.patternHash.isNotEmpty() && Secure.hash(pattern.joinToString("-"), it.salt) == it.patternHash
    } ?: false

    fun setBiometric(on: Boolean) {
        viewModelScope.launch { prefs.edit { it[PrefKeys.BIOMETRIC] = on } }
    }

    fun finishSecurity() {
        viewModelScope.launch { prefs.edit { it[PrefKeys.SECURITY_DONE] = true } }
    }

    fun disableLock() {
        viewModelScope.launch {
            prefs.edit {
                it[PrefKeys.LOCK] = LOCK_NONE
                it[PrefKeys.BIOMETRIC] = false
                it.remove(PrefKeys.PIN)
                it.remove(PrefKeys.PATTERN)
            }
        }
    }

    fun setTheme(theme: String) {
        viewModelScope.launch { prefs.edit { it[PrefKeys.THEME] = theme } }
    }

    fun setGamification(on: Boolean) {
        viewModelScope.launch { prefs.edit { it[PrefKeys.GAMIFY] = on } }
    }

    fun setVoiceLanguage(tag: String) {
        viewModelScope.launch { prefs.edit { it[PrefKeys.VOICE_LANG] = tag } }
    }

    fun deleteEverything() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                dao.pendingWithDue().forEach { ReminderScheduler.cancel(ctx, it.id) }
                db.clearAllTables()
            }
            prefs.clear()
        }
    }

    // ---------- Tasks ----------

    fun addTask(task: Task) {
        viewModelScope.launch {
            val id = dao.insert(task.copy(id = 0))
            ReminderScheduler.schedule(ctx, task.copy(id = id))
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch {
            dao.update(task)
            ReminderScheduler.schedule(ctx, task)
        }
    }

    fun toggleDone(task: Task) {
        viewModelScope.launch {
            if (task.isDone()) {
                val reopened = task.copy(status = STATUS_NEW, completedAt = null)
                dao.update(reopened)
                ReminderScheduler.schedule(ctx, reopened)
            } else {
                TaskOps.complete(ctx, task)
            }
        }
    }

    fun postpone(task: Task) {
        val now = System.currentTimeMillis()
        updateTask(task.copy(dueAt = maxOf(task.dueAt ?: now, now) + DAY))
    }

    fun duplicate(task: Task) {
        addTask(task.copy(id = 0, status = STATUS_NEW, completedAt = null, xpAwarded = false, createdAt = System.currentTimeMillis()))
    }

    fun delete(task: Task) {
        viewModelScope.launch {
            dao.update(task.copy(deleted = true))
            ReminderScheduler.cancel(ctx, task.id)
        }
    }

    fun restore(task: Task) = updateTask(task.copy(deleted = false))

    fun emptyBin() {
        viewModelScope.launch { dao.emptyBin() }
    }

    /** Tomorrow Ready: moves every unfinished task due today (or earlier) to tomorrow, keeping its clock time. */
    fun moveTodayToTomorrow(): Int {
        val now = System.currentTimeMillis()
        val tomorrow = startOfDay(now) + DAY
        val toMove = tasks.value.filter { !it.isDone() && (it.dueAt ?: Long.MAX_VALUE) < tomorrow }
        toMove.forEach { t ->
            val due = t.dueAt ?: return@forEach
            updateTask(t.copy(dueAt = tomorrow + (due - startOfDay(due))))
        }
        return toMove.size
    }

    fun csv(list: List<Task>): String = buildString {
        appendLine("ID,Title,Description,Category,Priority,Status,Due,Estimated minutes,Completed")
        list.forEach { t ->
            val cells = listOf(
                t.id, t.title, t.description, t.category, "P${t.priority}", t.status,
                t.dueAt?.let { formatDue(it) } ?: "", t.estimatedMinutes,
                t.completedAt?.let { formatDue(it) } ?: ""
            )
            appendLine(cells.joinToString(",") { "\"" + it.toString().replace("\"", "\"\"") + "\"" })
        }
    }
}
