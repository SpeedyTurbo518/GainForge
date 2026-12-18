package com.gainforge.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gainforge.app.data.Plan
import com.gainforge.app.data.Store
import com.gainforge.app.data.today

@Composable
fun MealsScreen() {
    val date = today()
    val checked = Store.log(date).checked
    val eaten = Plan.meals.filter { it.id in checked }
    val kcal = eaten.sumOf { it.kcal }
    val protein = eaten.sumOf { it.protein }

    LazyColumn(
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = BottomInset),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding()
    ) {
        item {
            LargeTitle("Meals", overline = "Today", action = if (checked.isNotEmpty()) ({
                ResetButton("Reset today's meals?", "All meal and creatine checks for today are cleared.") { Store.resetMeals(date) }
            }) else null)
            GlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Gauge("Calories", kcal, Plan.KCAL_TARGET, "", Brush.sweepGradient(listOf(GF.Blue, Color(0xFF9EDCFF), GF.Blue)))
                    Gauge("Protein", protein, Plan.PROTEIN_TARGET, " g", Brush.sweepGradient(listOf(GF.Aqua, Color(0xFF9DF2DD), GF.Aqua)))
                }
            }
        }
        items(Plan.meals, key = { it.id }) { m ->
            val on = m.id in checked
            CheckRow(on, { Store.setChecked(m.id, !on, date) }, m.name, "≈ ${m.kcal} cal · ${m.protein} g protein", m.items.joinToString(" · "))
        }
        item {
            val on = Plan.CREATINE_ID in checked
            CheckRow(on, { Store.setChecked(Plan.CREATINE_ID, !on, date) }, "Creatine taken", "5 g", null)
        }
    }
}

@Composable
private fun Gauge(label: String, value: Int, target: Int, unit: String, brush: Brush) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(128.dp), contentAlignment = Alignment.Center) {
            Ring(value / target.toFloat(), Modifier.fillMaxSize(), stroke = 12.dp, brush = brush)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("%,d".format(value), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("of %,d$unit".format(target), color = GF.Gray, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CheckRow(checked: Boolean, onToggle: () -> Unit, title: String, subtitle: String, detail: String?) {
    Row(
        Modifier.fillMaxWidth().bounceClick(onClick = onToggle).glass().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CheckCircle(checked, 30.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = if (checked) GF.Gray else Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = GF.Gray, fontSize = 14.sp)
            if (detail != null) {
                Spacer(Modifier.height(6.dp))
                Text(detail, color = Color.White.copy(alpha = if (checked) .4f else .75f), fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
    }
}
