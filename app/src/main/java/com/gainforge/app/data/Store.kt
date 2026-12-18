package com.gainforge.app.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.gainforge.app.wear.WatchSync
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

@Serializable
data class SetEntry(val reps: Int = 0, val lb: Double = 0.0, val done: Boolean = false)

@Serializable
data class DayLog(
    /** "A", "B", or null for a rest day. Null also means "use the weekly schedule". */
    val day: String? = null,
    val dayChosen: Boolean = false,
    /** exercise id → one entry per set */
    val sets: Map<String, List<SetEntry>> = emptyMap(),
    /** checked meal ids, plus "creatine" */
    val checked: Set<String> = emptySet()
)

@Serializable
data class AppData(
    val logs: Map<String, DayLog> = emptyMap(),
    val shopping: Set<String> = emptySet()
)

fun today(): String = LocalDate.now().toString()

/** Single source of truth, saved offline as one JSON file. Changes are pushed to the watch. */
object Store {
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    var data by mutableStateOf(AppData())
        private set

    private var file: File? = null
    private var appContext: Context? = null
    private val main = Handler(Looper.getMainLooper())

    fun init(context: Context) {
        if (file != null) return
        appContext = context.applicationContext
        val f = File(context.filesDir, "gainforge-v2.json")
        file = f
        data = runCatching { json.decodeFromString(AppData.serializer(), f.readText()) }.getOrElse { AppData() }
    }

    fun update(block: (AppData) -> AppData) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            main.post { update(block) }
            return
        }
        data = block(data)
        save()
        appContext?.let { WatchSync.push(it, data) }
    }

    private fun save() {
        val f = file ?: return
        runCatching {
            val tmp = File(f.parentFile, "gainforge-v2.tmp")
            tmp.writeText(json.encodeToString(AppData.serializer(), data))
            if (!tmp.renameTo(f)) { f.writeText(tmp.readText()); tmp.delete() }
        }
    }

    // ---------- reads ----------

    fun log(date: String = today()): DayLog = data.logs[date] ?: DayLog()

    /** The training day for a date: what the user picked, else the weekly schedule. */
    fun dayKey(date: String = today()): String? {
        val l = log(date)
        return if (l.dayChosen) l.day else Plan.scheduledDay(LocalDate.parse(date))
    }

    /** Most recent earlier session for an exercise, or null. */
    fun previous(exId: String, before: String = today()): List<SetEntry>? =
        data.logs.entries
            .filter { it.key < before && it.value.sets[exId]?.any { s -> s.done } == true }
            .maxByOrNull { it.key }
            ?.value?.sets?.get(exId)

    /**
     * Sets for an exercise on a date, always [Exercise.sets] long. Unlogged sets are pre-filled
     * from last session (or the bottom of the range) so logging is one tap.
     */
    fun setsFor(ex: Exercise, date: String = today()): List<SetEntry> {
        val logged = log(date).sets[ex.id].orEmpty()
        val prev = previous(ex.id, date).orEmpty()
        val lastLb = logged.lastOrNull { it.done }?.lb ?: prev.lastOrNull { it.done }?.lb ?: 0.0
        return List(ex.sets) { i ->
            logged.getOrNull(i)
                ?: prev.getOrNull(i)?.takeIf { it.done }?.copy(done = false, lb = lastLb)
                ?: SetEntry(reps = ex.low, lb = lastLb)
        }
    }

    /** True when every set is done at or above the top of the range. */
    fun hitTop(ex: Exercise, sets: List<SetEntry>?): Boolean =
        sets != null && sets.size >= ex.sets && sets.take(ex.sets).all { it.done && it.reps >= ex.high }

    fun exerciseDone(ex: Exercise, date: String = today()): Boolean = setsFor(ex, date).all { it.done }

    /** Every set of the day's exercises is done. */
    fun dayComplete(key: String?, date: String = today()): Boolean {
        val day = Plan.day(key) ?: return false
        return day.exercises.all { exerciseDone(it, date) }
    }

    // ---------- writes ----------

    /** Checklist tick: mark every set of an exercise done (with its current reps) or undone. */
    fun setExerciseDone(ex: Exercise, done: Boolean, date: String = today()) {
        val sets = setsFor(ex, date).map { it.copy(done = done) }
        update { d -> d.withLog(date) { it.copy(sets = it.sets + (ex.id to sets)) } }
    }

    private fun AppData.withLog(date: String, f: (DayLog) -> DayLog): AppData =
        copy(logs = logs + (date to f(logs[date] ?: DayLog())))

    fun chooseDay(key: String?, date: String = today()) = update { d ->
        d.withLog(date) { it.copy(day = key, dayChosen = true) }
    }

    fun setEntry(exId: String, index: Int, entry: SetEntry, date: String = today(), dayKey: String? = null) {
        val ex = Plan.exercise(exId) ?: return
        if (index !in 0 until ex.sets) return
        val current = setsFor(ex, date).toMutableList()
        current[index] = entry
        update { d ->
            d.withLog(date) { l ->
                // Logging a set from the watch on an unscheduled day locks in that day.
                val pinned = if (!l.dayChosen && dayKey != null && dayKey != Plan.scheduledDay(LocalDate.parse(date)))
                    l.copy(day = dayKey, dayChosen = true) else l
                pinned.copy(sets = pinned.sets + (exId to current))
            }
        }
    }

    fun setChecked(id: String, checked: Boolean, date: String = today()) = update { d ->
        d.withLog(date) { it.copy(checked = if (checked) it.checked + id else it.checked - id) }
    }

    /** Clear today's logged sets (the chosen day stays). */
    fun resetWorkout(date: String = today()) = update { d -> d.withLog(date) { it.copy(sets = emptyMap()) } }

    /** Clear today's meal and creatine checks. */
    fun resetMeals(date: String = today()) = update { d -> d.withLog(date) { it.copy(checked = emptySet()) } }

    fun toggleShop(id: String) = update { d ->
        d.copy(shopping = if (id in d.shopping) d.shopping - id else d.shopping + id)
    }

    fun clearShopping() = update { it.copy(shopping = emptySet()) }
}
