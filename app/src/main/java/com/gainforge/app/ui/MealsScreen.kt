package com.gainforge.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding()
    ) {
        item {
            Text("Meals", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Progress("Calories", kcal, Plan.KCAL_TARGET, "")
                    Spacer(Modifier.height(12.dp))
                    Progress("Protein", protein, Plan.PROTEIN_TARGET, " g")
                }
            }
        }
        items(Plan.meals, key = { it.id }) { m ->
            CheckCard(
                checked = m.id in checked,
                onToggle = { Store.setChecked(m.id, it, date) },
                title = m.name,
                subtitle = "≈ ${m.kcal} cal · ${m.protein} g protein",
                detail = m.items.joinToString(" · ")
            )
        }
        item {
            CheckCard(
                checked = Plan.CREATINE_ID in checked,
                onToggle = { Store.setChecked(Plan.CREATINE_ID, it, date) },
                title = "Creatine taken",
                subtitle = "5 g",
                detail = null
            )
        }
    }
}

@Composable
private fun Progress(label: String, value: Int, target: Int, unit: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(label, Modifier.weight(1f), fontSize = 16.sp)
        Text("%,d".format(value), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(" / ~%,d$unit".format(target), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(6.dp))
    LinearProgressIndicator(progress = { (value / target.toFloat()).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp), trackColor = MaterialTheme.colorScheme.surfaceVariant, drawStopIndicator = {})
}

@Composable
private fun CheckCard(checked: Boolean, onToggle: (Boolean) -> Unit, title: String, subtitle: String, detail: String?) {
    Card(Modifier.fillMaxWidth().clickable { onToggle(!checked) }) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = checked, onCheckedChange = onToggle)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (detail != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(detail, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
