package com.gainforge.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gainforge.app.data.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun WorkoutScreen() {
    val date = today()
    val key = Store.dayKey(date)
    val day = Plan.day(key)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding()
    ) {
        item {
            Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d")), fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(Plan.SCHEDULE, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("A" to "Day A", "B" to "Day B", null to "Rest").forEach { (k, label) ->
                    FilterChip(selected = key == k, onClick = { Store.chooseDay(k, date) }, label = { Text(label) })
                }
            }
        }
        if (day == null) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Text("Rest day. Hit your shakes and sleep well.", Modifier.padding(20.dp), fontSize = 18.sp)
                }
            }
        } else {
            items(day.exercises, key = { it.id }) { ex ->
                ExerciseCard(ex, date, isLast = ex == day.exercises.last())
            }
        }
    }
}

@Composable
private fun ExerciseCard(ex: Exercise, date: String, isLast: Boolean) {
    val sets = Store.setsFor(ex, date)
    val prev = Store.previous(ex.id, date)
    var open by remember { mutableStateOf(false) }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(ex.name, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Text("${ex.sets} × ${ex.target}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, "Easier / harder options")
            }
            AnimatedVisibility(open) {
                Column(Modifier.padding(top = 8.dp)) {
                    Text("Easier: ${ex.easier}")
                    Spacer(Modifier.height(4.dp))
                    Text("Harder: ${ex.harder}")
                }
            }
            if (prev != null && Store.hitTop(ex, prev) && sets.none { it.done }) {
                Text(
                    "Last time you maxed every set. Go harder today.",
                    color = GoHarderColor, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            sets.forEachIndexed { i, s ->
                SetRow(ex, i, s, date, isLastSet = isLast && i == ex.sets - 1)
            }
            if (Store.hitTop(ex, sets)) {
                Surface(color = GoHarderColor, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Go harder", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = androidx.compose.ui.graphics.Color.Black)
                        Text("Every set hit the top. Next time: ${ex.harder.replaceFirstChar { it.lowercase() }}, or add weight.", color = androidx.compose.ui.graphics.Color.Black)
                    }
                }
            }
        }
    }
}

@Composable
private fun SetRow(ex: Exercise, index: Int, s: SetEntry, date: String, isLastSet: Boolean) {
    fun save(e: SetEntry) = Store.setEntry(ex.id, index, e, date)
    val step = if (ex.unit == RepUnit.SEC) 5 else 1
    var lbText by remember(ex.id, index) { mutableStateOf(fmtLb(s.lb)) }

    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("${index + 1}", Modifier.width(22.dp), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FilledTonalIconButton(onClick = { save(s.copy(reps = (s.reps - step).coerceAtLeast(0))) }, Modifier.size(40.dp)) {
            Icon(Icons.Rounded.Remove, "Less")
        }
        Text(
            "${s.reps}", Modifier.width(42.dp), textAlign = TextAlign.Center, fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = if (s.done && s.reps >= ex.high) GoHarderColor else MaterialTheme.colorScheme.onSurface
        )
        FilledTonalIconButton(onClick = { save(s.copy(reps = s.reps + step)) }, Modifier.size(40.dp)) {
            Icon(Icons.Rounded.Add, "More")
        }
        Text(if (ex.unit == RepUnit.SEC) "s" else "", Modifier.width(14.dp))
        OutlinedTextField(
            value = lbText,
            onValueChange = { t ->
                lbText = t.filter { it.isDigit() || it == '.' }.take(5)
                save(s.copy(lb = lbText.toDoubleOrNull() ?: 0.0))
            },
            singleLine = true,
            suffix = { Text("lb") },
            placeholder = { Text("+0") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
        )
        FilledIconToggleButton(
            checked = s.done,
            onCheckedChange = { done ->
                save(s.copy(done = done))
                if (done && !isLastSet) RestTimer.start()
            },
            colors = IconButtonDefaults.filledIconToggleButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .5f),
                checkedContainerColor = MaterialTheme.colorScheme.primary,
                checkedContentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier.size(48.dp)
        ) { Icon(Icons.Rounded.Check, "Set done") }
    }
}

private fun fmtLb(lb: Double): String = when {
    lb == 0.0 -> ""
    lb % 1.0 == 0.0 -> lb.toInt().toString()
    else -> lb.toString()
}
