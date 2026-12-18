package com.gainforge.wear

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate

// Field names must match com.gainforge.app.data.WatchModels in the phone app.

@Serializable
data class WSet(val reps: Int, val lb: Double, val done: Boolean)

@Serializable
data class WExercise(val id: String, val name: String, val target: String, val high: Int, val unit: String, val sets: List<WSet>)

@Serializable
data class WItem(val id: String, val name: String, val detail: String, val done: Boolean)

@Serializable
data class WatchPayload(
    val date: String,
    val day: String?,
    val plans: Map<String, List<WExercise>>,
    val items: List<WItem>,
    val restSec: Int
)

@Serializable
data class WSetMsg(val date: String, val day: String?, val exId: String, val index: Int, val reps: Int, val lb: Double, val done: Boolean)

@Serializable
data class WCheckMsg(val date: String, val id: String, val done: Boolean)

@Serializable
data class WDayMsg(val date: String, val day: String?)

@Serializable
private data class Outgoing(val path: String, val body: String)

/**
 * Today's plan as last received from the phone. Taps update it instantly on the watch and are
 * sent to the phone; if the phone is out of range they wait in an outbox and are sent later.
 */
object WatchStore {
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    var payload by mutableStateOf<WatchPayload?>(null)
        private set
    private var ctx: Context? = null
    private fun prefs() = ctx!!.getSharedPreferences("gf2", Context.MODE_PRIVATE)

    fun init(context: Context) {
        ctx = context.applicationContext
        if (payload == null) {
            payload = prefs().getString("payload", null)?.let {
                runCatching { json.decodeFromString(WatchPayload.serializer(), it) }.getOrNull()
            }
        }
    }

    /** Fresh state from the phone. */
    fun set(raw: String) {
        val p = runCatching { json.decodeFromString(WatchPayload.serializer(), raw) }.getOrNull() ?: return
        save(p)
    }

    private fun save(p: WatchPayload) {
        payload = p
        prefs().edit().putString("payload", json.encodeToString(WatchPayload.serializer(), p)).apply()
    }

    /** If the phone hasn't synced today yet, start a clean day from the cached plan. */
    fun current(): WatchPayload? {
        val p = payload ?: return null
        val today = LocalDate.now()
        if (p.date == today.toString()) return p
        return p.copy(
            date = today.toString(),
            day = when (today.dayOfWeek) { DayOfWeek.MONDAY -> "A"; DayOfWeek.TUESDAY -> "B"; else -> null },
            plans = p.plans.mapValues { (_, list) -> list.map { ex -> ex.copy(sets = ex.sets.map { it.copy(done = false) }) } },
            items = p.items.map { it.copy(done = false) }
        )
    }

    fun logSet(day: String, exIndex: Int, setIndex: Int, reps: Int) {
        val p = current() ?: return
        val ex = p.plans[day]?.getOrNull(exIndex) ?: return
        val old = ex.sets.getOrNull(setIndex) ?: return
        val s = old.copy(reps = reps, done = true)
        val newEx = ex.copy(sets = ex.sets.toMutableList().also { it[setIndex] = s })
        save(p.copy(day = day, plans = p.plans + (day to p.plans[day]!!.toMutableList().also { it[exIndex] = newEx })))
        queue("/gainforge/set", json.encodeToString(WSetMsg.serializer(), WSetMsg(p.date, day, ex.id, setIndex, reps, s.lb, true)))
    }

    fun check(id: String) {
        val p = current() ?: return
        save(p.copy(items = p.items.map { if (it.id == id) it.copy(done = true) else it }))
        queue("/gainforge/check", json.encodeToString(WCheckMsg.serializer(), WCheckMsg(p.date, id, true)))
    }

    fun chooseDay(day: String?) {
        val p = current() ?: return
        save(p.copy(day = day))
        queue("/gainforge/day", json.encodeToString(WDayMsg.serializer(), WDayMsg(p.date, day)))
    }

    // ---- outbox ----
    private val outSer = ListSerializer(Outgoing.serializer())
    private fun outbox(): List<Outgoing> =
        prefs().getString("outbox", null)?.let { runCatching { json.decodeFromString(outSer, it) }.getOrNull() } ?: emptyList()
    private fun setOutbox(list: List<Outgoing>) = prefs().edit().putString("outbox", json.encodeToString(outSer, list)).apply()

    private fun queue(path: String, body: String) = setOutbox(outbox() + Outgoing(path, body))

    /** Send everything waiting, in order. Stops at the first failure and keeps the rest. */
    suspend fun flush(context: Context) {
        val pending = outbox()
        var sent = 0
        for (m in pending) {
            if (!PhoneLink.send(context, m.path, m.body)) break
            sent++
        }
        if (sent > 0) setOutbox(outbox().drop(sent))
    }
}

object PhoneLink {
    suspend fun send(context: Context, path: String, body: String): Boolean = runCatching {
        val nodes = Wearable.getNodeClient(context).connectedNodes.await()
        nodes.forEach { Wearable.getMessageClient(context).sendMessage(it.id, path, body.toByteArray()).await() }
        nodes.isNotEmpty()
    }.getOrDefault(false)
}
