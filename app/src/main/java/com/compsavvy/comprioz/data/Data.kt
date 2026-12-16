package com.compsavvy.comprioz.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import com.compsavvy.comprioz.reminders.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.UUID

const val STATUS_NEW = "NEW"
const val STATUS_PROGRESS = "IN_PROGRESS"
const val STATUS_HOLD = "ON_HOLD"
const val STATUS_DONE = "COMPLETED"

const val LOCK_NONE = "NONE"
const val LOCK_PIN = "PIN"
const val LOCK_PATTERN = "PATTERN"

val DEFAULT_CATEGORIES = listOf(
    "Personal", "Business", "Office", "Client Follow-up", "Meetings",
    "Payments and Collections", "Projects", "Health", "Family", "Education",
    "Shopping", "Financial Planning", "Daily Routine"
)

// ---------------- Room ----------------

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val category: String = "Personal",
    val priority: Int = 3,
    val important: Boolean = true,
    val dueAt: Long? = null,
    val estimatedMinutes: Int = 30,
    val status: String = STATUS_NEW,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val xpAwarded: Boolean = false,
    val deleted: Boolean = false,
)

fun Task.isDone(): Boolean = status == STATUS_DONE

@Dao
interface TaskDao {
    @Query(
        "SELECT * FROM tasks WHERE deleted = 0 ORDER BY " +
            "CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END, priority ASC, " +
            "CASE WHEN dueAt IS NULL THEN 1 ELSE 0 END, dueAt ASC, createdAt DESC"
    )
    fun observeActive(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE deleted = 1 ORDER BY createdAt DESC")
    fun observeDeleted(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun get(id: Long): Task?

    @Query("SELECT * FROM tasks WHERE deleted = 0 AND status != 'COMPLETED' AND dueAt IS NOT NULL")
    suspend fun pendingWithDue(): List<Task>

    @Insert
    suspend fun insert(task: Task): Long

    @Update
    suspend fun update(task: Task)

    @Query("DELETE FROM tasks WHERE deleted = 1")
    suspend fun emptyBin()
}

@Database(entities = [Task::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tasks(): TaskDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, AppDatabase::class.java, "comprioz.db"
            ).build().also { instance = it }
        }
    }
}

// ---------------- Preferences (profile, security, rewards) ----------------

private val Context.dataStore by preferencesDataStore(name = "comprioz_prefs")

data class Profile(
    val registered: Boolean = false,
    val securityDone: Boolean = false,
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val business: String = "",
    val role: String = "",
    val salt: String = "",
    val lockType: String = LOCK_NONE,
    val pinHash: String = "",
    val patternHash: String = "",
    val biometric: Boolean = false,
    val xp: Int = 0,
    val streak: Int = 0,
    val lastDoneDay: Long = 0,
    val theme: String = "SYSTEM",
    val gamification: Boolean = true,
    val voiceLang: String = "",
) {
    val firstName: String get() = name.trim().substringBefore(' ').ifBlank { "there" }

    /** A streak only counts if a task was completed today or yesterday. */
    val activeStreak: Int
        get() {
            val today = LocalDate.now().toEpochDay()
            return if (lastDoneDay >= today - 1) streak else 0
        }
}

object PrefKeys {
    val REGISTERED = booleanPreferencesKey("registered")
    val SECURITY_DONE = booleanPreferencesKey("security_done")
    val NAME = stringPreferencesKey("name")
    val EMAIL = stringPreferencesKey("email")
    val PHONE = stringPreferencesKey("phone")
    val BUSINESS = stringPreferencesKey("business")
    val ROLE = stringPreferencesKey("role")
    val SALT = stringPreferencesKey("salt")
    val LOCK = stringPreferencesKey("lock_type")
    val PIN = stringPreferencesKey("pin_hash")
    val PATTERN = stringPreferencesKey("pattern_hash")
    val BIOMETRIC = booleanPreferencesKey("biometric")
    val XP = intPreferencesKey("xp")
    val STREAK = intPreferencesKey("streak")
    val LAST_DAY = longPreferencesKey("last_done_day")
    val THEME = stringPreferencesKey("theme")
    val GAMIFY = booleanPreferencesKey("gamification")
    val VOICE_LANG = stringPreferencesKey("voice_lang")
}

class UserPrefs(private val context: Context) {

    val flow: Flow<Profile> = context.dataStore.data.map { p ->
        Profile(
            registered = p[PrefKeys.REGISTERED] ?: false,
            securityDone = p[PrefKeys.SECURITY_DONE] ?: false,
            name = p[PrefKeys.NAME] ?: "",
            email = p[PrefKeys.EMAIL] ?: "",
            phone = p[PrefKeys.PHONE] ?: "",
            business = p[PrefKeys.BUSINESS] ?: "",
            role = p[PrefKeys.ROLE] ?: "",
            salt = p[PrefKeys.SALT] ?: "",
            lockType = p[PrefKeys.LOCK] ?: LOCK_NONE,
            pinHash = p[PrefKeys.PIN] ?: "",
            patternHash = p[PrefKeys.PATTERN] ?: "",
            biometric = p[PrefKeys.BIOMETRIC] ?: false,
            xp = p[PrefKeys.XP] ?: 0,
            streak = p[PrefKeys.STREAK] ?: 0,
            lastDoneDay = p[PrefKeys.LAST_DAY] ?: 0L,
            theme = p[PrefKeys.THEME] ?: "SYSTEM",
            gamification = p[PrefKeys.GAMIFY] ?: true,
            voiceLang = p[PrefKeys.VOICE_LANG] ?: "",
        )
    }

    suspend fun edit(block: (MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }

    suspend fun register(name: String, email: String, phone: String, business: String, role: String) = edit {
        it[PrefKeys.NAME] = name
        it[PrefKeys.EMAIL] = email
        it[PrefKeys.PHONE] = phone
        it[PrefKeys.BUSINESS] = business
        it[PrefKeys.ROLE] = role
        if (it[PrefKeys.SALT] == null) it[PrefKeys.SALT] = UUID.randomUUID().toString()
        it[PrefKeys.REGISTERED] = true
    }

    suspend fun awardXp(amount: Int) = edit { p ->
        p[PrefKeys.XP] = (p[PrefKeys.XP] ?: 0) + amount
        val today = LocalDate.now().toEpochDay()
        val last = p[PrefKeys.LAST_DAY] ?: 0L
        val streak = p[PrefKeys.STREAK] ?: 0
        p[PrefKeys.STREAK] = when (last) {
            today -> maxOf(streak, 1)
            today - 1 -> streak + 1
            else -> 1
        }
        p[PrefKeys.LAST_DAY] = today
    }

    suspend fun clear() = edit { it.clear() }
}

// ---------------- Shared task operations (used by UI and notification actions) ----------------

object TaskOps {
    fun xpFor(task: Task, completedAt: Long): Int {
        val base = when (task.priority) {
            1 -> 100
            2 -> 75
            3 -> 50
            4 -> 25
            else -> 10
        }
        val onTime = completedAt <= (task.dueAt ?: Long.MAX_VALUE)
        return base + if (onTime) 20 else 0
    }

    /** Completes a task. XP is granted only once per task, so re-completing can't farm points. */
    suspend fun complete(context: Context, task: Task) {
        val dao = AppDatabase.get(context).tasks()
        val now = System.currentTimeMillis()
        val award = !task.xpAwarded
        dao.update(task.copy(status = STATUS_DONE, completedAt = now, xpAwarded = true))
        ReminderScheduler.cancel(context, task.id)
        if (award) UserPrefs(context).awardXp(xpFor(task, now))
    }
}

object Levels {
    val names = listOf(
        "Starter", "Planner", "Achiever", "Performer", "Productivity Expert",
        "Priority Master", "Productivity Champion", "ComPrioZ Legend"
    )
    private val thresholds = listOf(0, 500, 1500, 3000, 5000, 8000, 12000, 20000)

    fun level(xp: Int): Int = thresholds.indexOfLast { xp >= it } + 1
    fun name(xp: Int): String = names[level(xp) - 1]
    fun nextAt(xp: Int): Int? = thresholds.getOrNull(level(xp))
    fun progress(xp: Int): Float {
        val l = level(xp)
        if (l >= thresholds.size) return 1f
        val from = thresholds[l - 1]
        val to = thresholds[l]
        return (xp - from).toFloat() / (to - from)
    }
}
