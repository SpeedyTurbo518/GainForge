package com.gainforge.app.data

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * The fixed training + meal plan. Edit this file to change the program.
 *
 * Schedule: Monday = Day A, Tuesday = Day B, 7:00–8:15 AM at Gold's Gym LaGrange.
 */

enum class RepUnit(val label: String) { REPS("reps"), REPS_LEG("reps/leg"), SEC("sec") }

data class Exercise(
    val id: String,
    val name: String,
    val sets: Int,
    val low: Int,
    /** Top of the range. Every set at or above this = "Go harder". */
    val high: Int,
    val unit: RepUnit,
    val easier: String,
    val harder: String,
    /** Overrides the "5–8 reps" style label when set. */
    val targetText: String? = null
) {
    val target: String get() = targetText ?: (if (low == high) "$high" else "$low–$high") + " " + unit.label

    /** Short name that fits on one line of a watch screen. */
    val watchName: String get() = Plan.watchNames[id] ?: name

    /** Short goal line for the watch, e.g. "goal 5–8" or "goal 8–10 / leg". */
    val watchGoal: String get() = when (unit) {
        RepUnit.SEC -> "hold max · goal $high s"
        RepUnit.REPS_LEG -> "goal " + (if (low == high) "$high" else "$low–$high") + " / leg"
        RepUnit.REPS -> "goal " + if (low == high) "$high" else "$low–$high"
    }
}

data class TrainingDay(val key: String, val title: String, val exercises: List<Exercise>)

data class Meal(val id: String, val name: String, val items: List<String>, val kcal: Int, val protein: Int)

data class ShopItem(val id: String, val name: String, val amount: String)

object Plan {
    const val REST_SEC = 120
    const val KCAL_TARGET = 2780
    const val PROTEIN_TARGET = 150
    const val SCHEDULE = "Mon = Day A · Tue = Day B · 7:00–8:15 AM · Gold's Gym LaGrange"

    val watchNames = mapOf(
        "bss" to "Split squats",
        "hkr" to "Knee raises",
        "pistol" to "Pistol squats",
        "slgb" to "Glute bridges",
        "lsit" to "L-sit",
    )

    val dayA = TrainingDay(
        "A", "Day A", listOf(
            Exercise("pullup", "Pull-ups", 4, 5, 8, RepUnit.REPS,
                easier = "Band-assisted pull-ups, or negatives (jump up, lower in 5 s)",
                harder = "Weighted pull-ups (belt or dumbbell between feet)"),
            Exercise("pushup", "Push-ups", 4, 8, 12, RepUnit.REPS,
                easier = "Incline push-ups (hands on a bench)",
                harder = "Feet-elevated or weighted push-ups"),
            Exercise("bss", "Bulgarian split squats", 3, 8, 10, RepUnit.REPS_LEG,
                easier = "Split squats with the back foot on the floor",
                harder = "Hold dumbbells, or take 3 s on the way down"),
            Exercise("invrow", "Inverted rows", 3, 8, 12, RepUnit.REPS,
                easier = "Bend your knees or raise the bar higher",
                harder = "Feet up on a bench, or wear a weight vest"),
            Exercise("hkr", "Hanging knee raises", 3, 10, 10, RepUnit.REPS,
                easier = "Knee raises on the captain's chair",
                harder = "Hanging straight-leg raises"),
        )
    )

    val dayB = TrainingDay(
        "B", "Day B", listOf(
            Exercise("dip", "Dips", 4, 6, 10, RepUnit.REPS,
                easier = "Assisted dip machine, or bench dips",
                harder = "Weighted dips (belt or dumbbell)"),
            Exercise("chinup", "Chin-ups", 3, 6, 10, RepUnit.REPS,
                easier = "Band-assisted chin-ups, or slow negatives",
                harder = "Weighted chin-ups"),
            Exercise("pistol", "Box pistol squats", 3, 5, 8, RepUnit.REPS_LEG,
                easier = "Use a higher box, or hold a rack for balance",
                harder = "Lower box, or full pistol squats"),
            Exercise("pike", "Pike push-ups", 3, 8, 12, RepUnit.REPS,
                easier = "Hands on a bench (less weight on the shoulders)",
                harder = "Feet up on a box (elevated pike push-ups)"),
            Exercise("slgb", "Single-leg glute bridges", 3, 10, 10, RepUnit.REPS_LEG,
                easier = "Two-leg glute bridges",
                harder = "Shoulders on a bench (single-leg hip thrusts)"),
            Exercise("lsit", "L-sit hold", 3, 5, 30, RepUnit.SEC,
                easier = "Tuck L-sit (knees bent to chest)",
                harder = "Straight-leg L-sit on the floor or parallettes",
                targetText = "max time (30 s = go harder)"),
        )
    )

    val days = listOf(dayA, dayB)
    fun day(key: String?): TrainingDay? = days.firstOrNull { it.key == key }
    fun exercise(id: String): Exercise? = days.flatMap { it.exercises }.firstOrNull { it.id == id }

    /** Default day for a date: Monday → A, Tuesday → B, anything else → rest day. */
    fun scheduledDay(date: LocalDate): String? = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "A"
        DayOfWeek.TUESDAY -> "B"
        else -> null
    }

    // Calories/protein are estimates for each recipe.
    val meals = listOf(
        Meal("shake1", "Shake 1", listOf("16 oz 2% milk", "½ scoop unflavored whey", "½ cup oats", "1 banana", "2 tbsp peanut butter", "Vanilla", "5 g creatine"), 760, 42),
        Meal("shake2", "Shake 2", listOf("16 oz 2% milk", "½ scoop whey", "2 tbsp peanut butter", "1 banana", "Vanilla"), 610, 37),
        Meal("dinner", "Dinner: beef pasta", listOf("4 oz beef", "2 oz pasta (dry)", "Tomato sauce", "1 oz cheese", "1 tbsp olive oil"), 720, 37),
        Meal("shake3", "Shake 3", listOf("16 oz 2% milk", "½ cup oats", "2 tbsp peanut butter", "Vanilla"), 595, 29),
    )
    const val CREATINE_ID = "creatine"

    /** Order the watch walks through: meals with creatine right after Shake 1. */
    val checklistOrder = listOf("shake1", CREATINE_ID, "shake2", "dinner", "shake3")

    /** Weekly amounts (7 days of the plan). */
    val shopping: List<Pair<String, List<ShopItem>>> = listOf(
        "Supplements" to listOf(
            ShopItem("whey", "Unflavored whey protein", "1 scoop/day · 7 scoops/week"),
            ShopItem("creatine", "Creatine monohydrate", "5 g/day · 35 g/week"),
        ),
        "Dairy" to listOf(
            ShopItem("milk", "2% milk", "48 oz/day · 3 gallons/week"),
            ShopItem("cheese", "Cheese", "1 oz/day · 8 oz/week"),
        ),
        "Meat" to listOf(
            ShopItem("beef", "Ground beef", "4 oz/day · 2 lb/week"),
        ),
        "Pantry" to listOf(
            ShopItem("oats", "Oats", "1 cup/day · 7 cups/week"),
            ShopItem("pb", "Peanut butter", "6 tbsp/day · two 16 oz jars/week"),
            ShopItem("pasta", "Pasta", "2 oz/day · 1 lb box/week"),
            ShopItem("sauce", "Tomato sauce", "2 jars (24 oz)/week"),
            ShopItem("oil", "Olive oil", "1 tbsp/day"),
            ShopItem("vanilla", "Vanilla extract", "Small bottle"),
        ),
        "Produce" to listOf(
            ShopItem("banana", "Bananas", "2/day · 14/week"),
        ),
    )
}
