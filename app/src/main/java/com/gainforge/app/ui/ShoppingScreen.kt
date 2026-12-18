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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gainforge.app.data.Plan
import com.gainforge.app.data.Store

@Composable
fun ShoppingScreen() {
    val got = Store.data.shopping

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding()
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Shopping", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text("Amounts for one week", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (got.isNotEmpty()) TextButton(onClick = { Store.clearShopping() }) { Text("Uncheck all") }
            }
        }
        Plan.shopping.forEach { (group, list) ->
            item(key = group) {
                Text(group, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 18.dp, bottom = 4.dp))
            }
            items(list, key = { it.id }) { item ->
                val done = item.id in got
                Row(
                    Modifier.fillMaxWidth().clickable { Store.toggleShop(item.id) }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = done, onCheckedChange = { Store.toggleShop(item.id) })
                    Column(Modifier.weight(1f)) {
                        Text(item.name, fontSize = 17.sp, textDecoration = if (done) TextDecoration.LineThrough else null)
                        Text(item.amount, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
