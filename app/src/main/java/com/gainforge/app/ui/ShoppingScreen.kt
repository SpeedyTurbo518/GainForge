package com.gainforge.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gainforge.app.data.Plan
import com.gainforge.app.data.Store

@Composable
fun ShoppingScreen() {
    val got = Store.data.shopping
    val total = Plan.shopping.sumOf { it.second.size }
    val have = Plan.shopping.sumOf { (_, list) -> list.count { it.id in got } }

    LazyColumn(
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = BottomInset),
        modifier = Modifier.fillMaxSize().statusBarsPadding()
    ) {
        item {
            LargeTitle("Shopping", overline = "For one week", action = if (got.isNotEmpty()) ({
                ResetButton("Reset shopping list?", "Every item goes back to unchecked.") { Store.clearShopping() }
            }) else null)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$have of $total in the cart", color = GF.Gray, fontSize = 15.sp, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            ThinProgress(have / total.toFloat())
        }
        Plan.shopping.forEach { (group, list) ->
            item(key = group) {
                SectionLabel(group)
                Column(Modifier.fillMaxWidth().glass().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    list.forEachIndexed { i, item ->
                        val done = item.id in got
                        Row(
                            Modifier.fillMaxWidth().bounceClick { Store.toggleShop(item.id) }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CheckCircle(done, 28.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    item.name, fontSize = 17.sp, fontWeight = FontWeight.Medium,
                                    color = if (done) GF.Gray else Color.White,
                                    textDecoration = if (done) TextDecoration.LineThrough else null
                                )
                                Text(item.amount, color = GF.Gray, fontSize = 13.sp)
                            }
                        }
                        if (i < list.lastIndex) Box(Modifier.padding(start = 42.dp)) { Hairline() }
                    }
                }
            }
        }
    }
}
