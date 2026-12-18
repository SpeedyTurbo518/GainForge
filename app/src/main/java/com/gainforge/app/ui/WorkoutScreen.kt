package com.gainforge.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gainforge.app.data.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val HEADER_ITEMS = 2 // title block + checklist card come before the exercise cards

@Composable
fun WorkoutScreen() {
    val date = today()
    val key = Store.dayKey(date)
    val day = Plan.day(key)
    val complete = Store.dayComplete(key, date)
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LazyColumn(
        state = list,
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = BottomInset),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding()
    ) {
        item {
            LargeTitle(
                title = day?.title ?: "Rest Day",
                overline = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d")),
                trailing = if (complete) ({ Pill("Done") }) else null,
                action = if (Store.log(date).sets.values.any { l -> l.any { it.done } }) ({
                    ResetButton("Reset today's workout?", "All sets you logged today are cleared, on the phone and the watch.") {
                        RestTimer.skip()
                        Store.resetWorkout(date)
                    }
                }) else null
            )
            Text("7:00–8:15 AM · Gold's Gym LaGrange", color = GF.Gray, fontSize = 15.sp, modifier = Modifier.padding(bottom = 14.dp))
            Segmented(listOf("Day A", "Day B", "Rest"), when (key) { "A" -> 0; "B" -> 1; else -> 2 }) { i ->
                Store.chooseDay(listOf("A", "B", null)[i], date)
            }
        }
        if (day == null) {
            item {
                GlassCard {
                    Text("Recover today", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text("Monday is Day A and Tuesday is Day B. Hit your shakes and sleep well.", color = GF.Gray, fontSize = 15.sp)
                }
            }
        } else {
            item {
                Checklist(day, date, complete) { i -> scope.launch { list.animateScrollToItem(HEADER_ITEMS + i) } }
            }
            itemsIndexed(day.exercises, key = { _, ex -> ex.id }) { _, ex ->
                ExerciseCard(ex, date, isLast = ex == day.exercises.last())
            }
        }
    }
}

@Composable
private fun Checklist(day: TrainingDay, date: String, complete: Boolean, onJump: (Int) -> Unit) {
    val done = day.exercises.count { Store.exerciseDone(it, date) }
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (complete) { DoneBadge(Modifier.size(42.dp)); Spacer(Modifier.width(12.dp)) }
            Column(Modifier.weight(1f)) {
                Text("Checklist", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(if (complete) "${day.title} complete" else "$done of ${day.exercises.size} exercises", color = GF.Gray, fontSize = 14.sp)
            }
            AccentText("${(done * 100) / day.exercises.size}%", 22.sp, FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        ThinProgress(done / day.exercises.size.toFloat())
        Spacer(Modifier.height(6.dp))
        day.exercises.forEachIndexed { i, ex ->
            val sets = Store.setsFor(ex, date)
            val exDone = sets.all { it.done }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CheckCircle(exDone, 28.dp) { Store.setExerciseDone(ex, !exDone, date) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f).clickable { onJump(i) }) {
                    Text(
                        ex.name, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (exDone) GF.Gray else Color.White
                    )
                    Text("${ex.sets} × ${ex.target}", fontSize = 13.sp, color = GF.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("${sets.count { it.done }}/${ex.sets}", color = GF.Gray, fontSize = 15.sp)
            }
            if (i < day.exercises.lastIndex) Box(Modifier.padding(start = 42.dp)) { Hairline() }
        }
    }
}

@Composable
private fun ExerciseCard(ex: Exercise, date: String, isLast: Boolean) {
    val sets = Store.setsFor(ex, date)
    val prev = Store.previous(ex.id, date)
    var open by remember { mutableStateOf(false) }
    val arrow by animateFloatAsState(if (open) 180f else 0f, label = "arrow")

    GlassCard {
        Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(ex.name, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.2).sp)
                Text("${ex.sets} × ${ex.target}", color = GF.Gray, fontSize = 15.sp)
            }
            Box(Modifier.size(32.dp).glass(CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.KeyboardArrowDown, "Easier / harder", tint = Color.White, modifier = Modifier.rotate(arrow))
            }
        }
        AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Option("Easier", ex.easier)
                Option("Harder", ex.harder)
            }
        }
        if (prev != null && Store.hitTop(ex, prev) && sets.none { it.done }) {
            Spacer(Modifier.height(10.dp))
            AccentText("Last time you maxed every set. Go harder today.", 14.sp)
        }
        Spacer(Modifier.height(10.dp))
        sets.forEachIndexed { i, s ->
            SetRow(ex, i, s, date, isLastSet = isLast && i == ex.sets - 1)
        }
        AnimatedVisibility(Store.hitTop(ex, sets), enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(
                Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(GF.Accent).padding(14.dp)
            ) {
                Text("Go harder", color = Color.Black, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Every set hit the top. Next time: ${ex.harder.replaceFirstChar { it.lowercase() }}, or add weight.",
                    color = Color.Black.copy(alpha = .8f), fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
private fun Option(label: String, text: String) {
    Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(14.dp)).padding(12.dp)) {
        Text(label, color = if (label == "Easier") GF.Blue else GF.Aqua, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(62.dp))
        Text(text, color = Color.White, fontSize = 14.sp)
    }
}

@Composable
private fun SetRow(ex: Exercise, index: Int, s: SetEntry, date: String, isLastSet: Boolean) {
    fun save(e: SetEntry) = Store.setEntry(ex.id, index, e, date)
    val haptics = LocalHapticFeedback.current
    val step = if (ex.unit == RepUnit.SEC) 5 else 1
    var lbText by remember(ex.id, index) { mutableStateOf(fmtLb(s.lb)) }
    val maxed = s.done && s.reps >= ex.high

    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("${index + 1}", Modifier.width(20.dp), color = if (s.done) GF.Blue else GF.Gray, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        GlassCircleButton("−", 40.dp) { save(s.copy(reps = (s.reps - step).coerceAtLeast(0))) }
        Column(Modifier.width(52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (maxed) AccentText("${s.reps}", 24.sp, FontWeight.Bold)
            else Text("${s.reps}", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(if (ex.unit == RepUnit.SEC) "sec" else "reps", color = GF.Gray, fontSize = 11.sp)
        }
        GlassCircleButton("+", 40.dp) { save(s.copy(reps = s.reps + step)) }
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = lbText,
            onValueChange = { t ->
                lbText = t.filter { it.isDigit() || it == '.' }.take(5)
                save(s.copy(lb = lbText.toDoubleOrNull() ?: 0.0))
            },
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.End),
            cursorBrush = SolidColor(GF.Blue),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).height(44.dp).glass(RoundedCornerShape(14.dp)),
            decorationBox = { inner ->
                Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        if (lbText.isEmpty()) Text("+0", color = GF.Gray2, fontSize = 17.sp)
                        inner()
                    }
                    Text(" lb", color = GF.Gray, fontSize = 14.sp)
                }
            }
        )
        Spacer(Modifier.width(12.dp))
        CheckCircle(s.done, 36.dp) {
            val done = !s.done
            save(s.copy(done = done))
            if (done) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (!isLastSet) RestTimer.start()
            }
        }
    }
}

private fun fmtLb(lb: Double): String = when {
    lb == 0.0 -> ""
    lb % 1.0 == 0.0 -> lb.toInt().toString()
    else -> lb.toString()
}
