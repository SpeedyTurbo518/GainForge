package com.gainforge.app.data

import kotlinx.serialization.Serializable

// Keep these identical to com.gainforge.wear.WatchData in the :wear module.

@Serializable
data class WSet(val reps: Int, val lb: Double, val done: Boolean)

@Serializable
data class WExercise(
    val id: String,
    val name: String,
    val target: String,
    val high: Int,
    val unit: String,
    val sets: List<WSet>
)

@Serializable
data class WItem(val id: String, val name: String, val detail: String, val done: Boolean)

@Serializable
data class WatchPayload(
    val date: String,
    /** "A", "B" or null = rest day */
    val day: String?,
    /** "A" and "B" → that day's exercises with today's sets */
    val plans: Map<String, List<WExercise>>,
    val items: List<WItem>,
    val restSec: Int
)

// Watch → phone
@Serializable
data class WSetMsg(val date: String, val day: String?, val exId: String, val index: Int, val reps: Int, val lb: Double, val done: Boolean)

@Serializable
data class WCheckMsg(val date: String, val id: String, val done: Boolean)

@Serializable
data class WDayMsg(val date: String, val day: String?)
