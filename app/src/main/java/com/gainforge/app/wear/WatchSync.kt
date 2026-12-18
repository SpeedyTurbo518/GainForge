package com.gainforge.app.wear

import android.content.Context
import com.gainforge.app.data.*
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService

/**
 * Phone ⇄ Wear OS watch sync over Bluetooth (Wearable Data Layer). No internet needed.
 * The phone is the source of truth: the watch sends small messages, the phone applies them
 * and pushes the full state for today back.
 */
object WatchSync {
    const val STATE_PATH = "/gainforge/state"

    fun payload(data: AppData): WatchPayload {
        val date = today()
        val key = Store.dayKey(date)
        val checked = data.logs[date]?.checked.orEmpty()
        val items = Plan.checklistOrder.map { id ->
            if (id == Plan.CREATINE_ID) WItem(id, "Creatine", "5 g", id in checked)
            else Plan.meals.first { it.id == id }.let { m -> WItem(m.id, m.name, "${m.kcal} cal · ${m.protein} g", m.id in checked) }
        }
        return WatchPayload(
            date = date,
            day = key,
            plans = Plan.days.associate { d ->
                d.key to d.exercises.map { ex ->
                    WExercise(ex.id, ex.name, if (ex.unit == RepUnit.SEC) "max sec" else ex.target, ex.high, ex.unit.label,
                        Store.setsFor(ex, date).map { WSet(it.reps, it.lb, it.done) })
                }
            },
            items = items,
            restSec = Plan.REST_SEC
        )
    }

    fun push(context: Context, data: AppData) {
        runCatching {
            val json = Store.json.encodeToString(WatchPayload.serializer(), payload(data))
            val req = PutDataMapRequest.create(STATE_PATH).apply {
                dataMap.putString("json", json)
                dataMap.putLong("ts", System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(context).putDataItem(req)
        }
    }
}

/** Receives set logs, meal checks and day changes from the watch. */
class PhoneListenerService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        Store.init(applicationContext)
        val body = String(event.data)
        val j = Store.json
        runCatching {
            when (event.path) {
                "/gainforge/set" -> j.decodeFromString(WSetMsg.serializer(), body).let {
                    Store.setEntry(it.exId, it.index, SetEntry(it.reps, it.lb, it.done), it.date, it.day)
                }
                "/gainforge/check" -> j.decodeFromString(WCheckMsg.serializer(), body).let {
                    Store.setChecked(it.id, it.done, it.date)
                }
                "/gainforge/day" -> j.decodeFromString(WDayMsg.serializer(), body).let {
                    Store.chooseDay(it.day, it.date)
                }
                "/gainforge/request" -> WatchSync.push(applicationContext, Store.data)
            }
        }
    }
}
