package com.compsavvy.comprioz.logic

import com.compsavvy.comprioz.data.Task
import com.compsavvy.comprioz.data.isDone
import java.security.MessageDigest
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

const val DAY = 86_400_000L
private const val HOUR = 3_600_000L

fun startOfDay(ms: Long): Long {
    val zone = ZoneId.systemDefault()
    return Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
}

fun formatTime(ms: Long): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))

fun formatDue(ms: Long): String {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    val time = formatTime(ms)
    return when (date) {
        today -> "Today, $time"
        today.plusDays(1) -> "Tomorrow, $time"
        today.minusDays(1) -> "Yesterday, $time"
        else -> date.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)) + ", " + time
    }
}

fun at(date: LocalDate, hour: Int, minute: Int = 0): Long =
    date.atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

object Secure {
    fun hash(input: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest("$salt:$input".toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}

val VOICE_LANGUAGES = listOf(
    "" to "Phone default",
    "en-IN" to "English (India)", "en-US" to "English (US)", "mr-IN" to "मराठी – Marathi",
    "hi-IN" to "हिन्दी – Hindi", "ur-IN" to "اردو – Urdu", "gu-IN" to "ગુજરાતી – Gujarati",
    "ta-IN" to "தமிழ் – Tamil", "te-IN" to "తెలుగు – Telugu", "kn-IN" to "ಕನ್ನಡ – Kannada",
    "ml-IN" to "മലയാളം – Malayalam", "bn-IN" to "বাংলা – Bengali", "pa-IN" to "ਪੰਜਾਬੀ – Punjabi",
    "ar-SA" to "العربية – Arabic", "fr-FR" to "Français – French", "de-DE" to "Deutsch – German",
    "es-ES" to "Español – Spanish", "ja-JP" to "日本語 – Japanese", "zh-CN" to "中文 – Chinese",
    "ko-KR" to "한국어 – Korean",
)

// ---------------- Smart priority engine ----------------

data class PlanBlock(val task: Task, val start: Long, val end: Long)

object Smart {
    fun pending(tasks: List<Task>): List<Task> = tasks.filter { !it.isDone() }

    fun isOverdue(t: Task, now: Long): Boolean = !t.isDone() && (t.dueAt?.let { it < now } ?: false)

    fun isUrgent(t: Task, now: Long): Boolean =
        t.priority == 1 || (t.dueAt?.let { it - now <= 48 * HOUR } ?: false)

    /** 0 = Do first, 1 = Schedule, 2 = Delegate, 3 = Defer / remove */
    fun quadrant(t: Task, now: Long): Int {
        val urgent = isUrgent(t, now)
        return when {
            urgent && t.important -> 0
            !urgent && t.important -> 1
            urgent -> 2
            else -> 3
        }
    }

    fun score(t: Task, now: Long): Double {
        val priority = (6 - t.priority) * 20.0
        val urgency = t.dueAt?.let {
            val hours = (it - now) / HOUR.toDouble()
            when {
                hours < 0 -> 60.0
                hours < 3 -> 50.0
                hours < 24 -> 35.0
                hours < 72 -> 20.0
                hours < 168 -> 10.0
                else -> 0.0
            }
        } ?: 0.0
        val importance = if (t.important) 10.0 else 0.0
        val quickWin = if (t.estimatedMinutes <= 15) 5.0 else 0.0
        return priority + urgency + importance + quickWin
    }

    fun top3(tasks: List<Task>, now: Long): List<Task> =
        pending(tasks).sortedByDescending { score(it, now) }.take(3)

    /** energy: 0 = low, 1 = medium, 2 = high */
    fun nextBest(tasks: List<Task>, now: Long, energy: Int): Task? {
        val all = pending(tasks)
        val pool = when (energy) {
            0 -> all.filter { it.estimatedMinutes <= 30 || it.priority >= 4 }
            else -> all
        }.ifEmpty { all }
        return pool.maxByOrNull { score(it, now) + if (energy == 2 && it.priority <= 2) 15.0 else 0.0 }
    }

    /** Builds a realistic plan for the rest of today with 10-minute breaks. Never changes deadlines. */
    fun planDay(tasks: List<Task>, now: Long, startHour: Int = 9, endHour: Int = 19): List<PlanBlock> {
        val today = LocalDate.now()
        val dayEnd = at(today, endHour)
        val slot = 15 * 60_000L
        var cursor = maxOf(now, at(today, startHour))
        cursor = ((cursor + slot - 1) / slot) * slot
        val plan = mutableListOf<PlanBlock>()
        for (t in pending(tasks).sortedByDescending { score(it, now) }) {
            val duration = t.estimatedMinutes.coerceIn(10, 240) * 60_000L
            if (cursor + duration > dayEnd) continue
            plan += PlanBlock(t, cursor, cursor + duration)
            cursor += duration + 10 * 60_000L
        }
        return plan
    }
}

// ---------------- Multilingual rule-based task parser (works offline) ----------------

data class ParsedTask(val title: String, val dueAt: Long?, val priority: Int, val category: String)

object TaskParser {
    private const val DEVANAGARI = "०१२३४५६७८९"
    private const val ARABIC_INDIC = "٠١٢٣٤٥٦٧٨٩"

    private val timeRx = Regex(
        "(\\d{1,2})(?:[:.](\\d{2}))?\\s*(a\\.?\\s?m\\.?|p\\.?\\s?m\\.?|बजे|वाजता|वाजे)(?![a-z])",
        RegexOption.IGNORE_CASE
    )
    private val clock24 = Regex("(?<!\\d)(\\d{1,2}):(\\d{2})(?!\\d)")
    private val spokenHourRx = Regex("(\\S+)\\s*(बजे|वाजता|वाजे)")

    private val numberWords = mapOf(
        "एक" to "1", "दो" to "2", "दोन" to "2", "तीन" to "3", "चार" to "4", "पांच" to "5", "पाँच" to "5",
        "पाच" to "5", "छह" to "6", "सहा" to "6", "सात" to "7", "आठ" to "8", "नौ" to "9", "नऊ" to "9",
        "दस" to "10", "दहा" to "10", "ग्यारह" to "11", "अकरा" to "11", "बारह" to "12", "बारा" to "12",
    )

    private val weekdaysEn = listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")
    private val weekdaysHi = listOf("सोमवार", "मंगलवार", "बुधवार", "गुरुवार", "शुक्रवार", "शनिवार", "रविवार")
    private val weekdaysMr = listOf("सोमवारी", "मंगळवारी", "बुधवारी", "गुरुवारी", "शुक्रवारी", "शनिवारी", "रविवारी")

    private val urgentWords = listOf("urgent", "urgently", "critical", "asap", "immediately", "emergency",
        "तातडीने", "तातडीचे", "अर्जंट", "तुरंत", "फौरन", "अत्यावश्यक")
    private val highWords = listOf("important", "high priority", "महत्वाचे", "महत्त्वाचे", "ज़रूरी", "जरूरी", "महत्वपूर्ण")
    private val lowWords = listOf("low priority", "not urgent", "whenever", "कमी महत्वाचे")
    private val somedayWords = listOf("someday", "some day", "कभी भी", "कधीतरी")

    private val categories = listOf(
        listOf("meeting", "मीटिंग", "बैठक") to "Meetings",
        listOf("payment", "invoice", "collection", "quotation", "पेमेंट", "कोटेशन", "बिल") to "Payments and Collections",
        listOf("call", "phone", "client", "follow up", "follow-up", "फोन", "क्लायंट", "क्लाइंट") to "Client Follow-up",
        listOf("doctor", "gym", "medicine", "hospital", "workout", "डॉक्टर", "दवा", "औषध") to "Health",
        listOf("buy", "shopping", "grocery", "खरेदी", "खरीद") to "Shopping",
        listOf("project", "website") to "Projects",
        listOf("study", "exam", "class", "course", "अभ्यास", "पढ़ाई") to "Education",
        listOf("family", "kids", "birthday", "परिवार") to "Family",
    )

    private val removals = listOf(
        "remind me to", "remind me about", "remind me", "add an urgent task to", "add a task to",
        "add task to", "add task", "create a task to", "i need to", "please", "day after tomorrow",
        "tomorrow", "today", "tonight", "this evening", "in the evening", "in the morning",
        "in the afternoon", "high priority", "low priority", "not urgent", "urgently", "urgent", "asap",
        "करण्याची आठवण करून दे", "ची आठवण करून दे", "आठवण करून दे", "याद दिलाना", "याद दिलाओ",
        "उद्या", "परवा", "परसों", "आज", "कल", "सकाळी", "संध्याकाळी", "दुपारी", "रात्री", "सुबह", "शाम", "दोपहर",
    )

    fun normalizeDigits(s: String): String = buildString(s.length) {
        for (c in s) {
            val d = DEVANAGARI.indexOf(c)
            val a = ARABIC_INDIC.indexOf(c)
            append(
                when {
                    d >= 0 -> '0' + d
                    a >= 0 -> '0' + a
                    else -> c
                }
            )
        }
    }

    /** Splits a brain-dump, voice sentence or pasted message into separate task phrases. */
    fun splitMany(text: String): List<String> =
        normalizeDigits(text)
            .split(Regex("\\n+|;|\\s+and then\\s+|\\s+also\\s+|।\\s*(?=\\S)|(?<=[a-z)])\\.\\s+(?=[A-Za-z])", RegexOption.IGNORE_CASE))
            .map { it.trim().replace(Regex("^(\\d+[.)]|[-•*])\\s+"), "").trim(',', '.', '।', ' ') }
            .filter { it.length >= 2 }

    private fun has(lower: String, vararg words: String): Boolean = words.any { w ->
        if (w.first() in 'a'..'z') Regex("\\b" + Regex.escape(w) + "\\b").containsMatchIn(lower)
        else lower.contains(w)
    }

    fun parse(raw: String, now: ZonedDateTime = ZonedDateTime.now()): ParsedTask {
        var text = normalizeDigits(raw.trim())
        // "पाँच बजे" -> "5 बजे"
        text = spokenHourRx.replace(text) { m ->
            val n = numberWords[m.groupValues[1]]
            if (n != null) "$n ${m.groupValues[2]}" else m.value
        }
        val lower = text.lowercase()

        val dayOffset: Long? = when {
            has(lower, "day after tomorrow", "परसों", "परवा") -> 2L
            has(lower, "tomorrow", "tmrw", "उद्या", "कल") -> 1L
            has(lower, "today", "tonight", "आज") -> 0L
            else -> null
        }

        var weekday: Int? = null
        for ((i, w) in weekdaysEn.withIndex()) if (has(lower, w)) weekday = i + 1
        for ((i, w) in weekdaysHi.withIndex()) if (lower.contains(w)) weekday = i + 1
        for ((i, w) in weekdaysMr.withIndex()) if (lower.contains(w)) weekday = i + 1

        var hour: Int? = null
        var minute = 0
        val timeMatch = timeRx.find(text)
        val clockMatch = if (timeMatch == null) clock24.find(text) else null
        if (timeMatch != null) {
            var h = timeMatch.groupValues[1].toInt()
            minute = timeMatch.groupValues[2].toIntOrNull() ?: 0
            when (timeMatch.groupValues[3].lowercase().replace(".", "").replace(" ", "")) {
                "pm" -> { if (h < 12) h += 12 }
                "am" -> { if (h == 12) h = 0 }
                else -> {
                    val evening = has(lower, "शाम", "संध्याकाळी", "संध्याकाळ", "रात", "रात्री", "evening", "night")
                    val afternoon = has(lower, "दोपहर", "दुपारी", "afternoon")
                    val morning = has(lower, "सुबह", "सकाळी", "सकाळ", "morning")
                    if ((evening || afternoon) && h < 12) h += 12
                    else if (!morning && h in 1..6) h += 12
                }
            }
            hour = h.coerceIn(0, 23)
        } else if (clockMatch != null) {
            hour = clockMatch.groupValues[1].toInt().coerceIn(0, 23)
            minute = clockMatch.groupValues[2].toInt()
        } else if (has(lower, "noon")) hour = 12
        else if (has(lower, "afternoon", "दोपहर", "दुपारी")) hour = 14
        else if (has(lower, "evening", "शाम", "संध्याकाळी")) hour = 18
        else if (has(lower, "tonight", "night", "रात्री")) hour = 20
        else if (has(lower, "morning", "सुबह", "सकाळी")) hour = 9
        minute = minute.coerceIn(0, 59)

        val wd = weekday
        val baseDate: LocalDate? = when {
            wd != null -> now.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.of(wd)))
            dayOffset != null -> now.toLocalDate().plusDays(dayOffset)
            else -> null
        }
        val h = hour
        val dueAt: Long? = when {
            baseDate != null -> baseDate.atTime(h ?: 9, if (h == null) 0 else minute)
                .atZone(now.zone).toInstant().toEpochMilli()
            h != null -> {
                var dt = now.toLocalDate().atTime(h, minute).atZone(now.zone)
                if (dt.isBefore(now)) dt = dt.plusDays(1)
                dt.toInstant().toEpochMilli()
            }
            else -> null
        }

        val priority = when {
            has(lower, *somedayWords.toTypedArray()) -> 5
            has(lower, *lowWords.toTypedArray()) -> 4
            has(lower, *urgentWords.toTypedArray()) -> 1
            has(lower, *highWords.toTypedArray()) -> 2
            else -> 3
        }
        val category = categories.firstOrNull { (words, _) -> has(lower, *words.toTypedArray()) }?.second ?: "Personal"

        var title = text
        if (timeMatch != null) title = title.replace(timeMatch.value, " ")
        if (clockMatch != null) title = title.replace(clockMatch.value, " ")
        val dayWords = weekdaysEn.flatMap { listOf("every $it", "on $it", it) } + weekdaysMr + weekdaysHi
        for (r in removals + dayWords) {
            val pattern = if (r.first() in 'a'..'z') "\\b" + Regex.escape(r) + "\\b" else Regex.escape(r)
            title = title.replace(Regex(pattern, RegexOption.IGNORE_CASE), " ")
        }
        title = title.replace(Regex("\\s+"), " ").trim().trim(',', '.', '-', ':', '।', ' ')
            .replace(Regex("^((to|that|at|by|on)\\b[\\s,]*)+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+(at|by|before|on|for)$", RegexOption.IGNORE_CASE), "")
            .trim()
        if (title.isBlank()) title = raw.trim()
        title = title.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }

        return ParsedTask(title, dueAt, priority, category)
    }
}
