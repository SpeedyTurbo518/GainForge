package com.gainforge.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gainforge.app.data.Plan
import com.gainforge.app.data.RestTimer
import com.gainforge.app.data.fmtSec

private val Accent = Color(0xFF0A84FF)
val GoHarderColor = Color(0xFFFF9F0A)

private enum class Tab(val label: String, val icon: ImageVector) {
    WORKOUT("Workout", Icons.Rounded.FitnessCenter),
    MEALS("Meals", Icons.Rounded.Restaurant),
    SHOPPING("Shopping", Icons.Rounded.ShoppingCart)
}

@Composable
fun GainForgeApp() {
    val scheme = if (isSystemInDarkTheme()) darkColorScheme(
        primary = Accent, onPrimary = Color.White,
        primaryContainer = Color(0xFF0B3A6E), onPrimaryContainer = Color.White,
        secondary = Accent, onSecondary = Color.White,
        secondaryContainer = Color(0xFF1E3A5C), onSecondaryContainer = Color.White,
        background = Color(0xFF0E0F12), surface = Color(0xFF0E0F12),
        surfaceVariant = Color(0xFF2A2D33), onSurfaceVariant = Color(0xFFB4B8C0),
        surfaceContainer = Color(0xFF17191D), surfaceContainerHighest = Color(0xFF22252A)
    ) else lightColorScheme(
        primary = Accent, onPrimary = Color.White,
        primaryContainer = Color(0xFFD6E8FF), onPrimaryContainer = Color(0xFF00264D),
        secondary = Accent, onSecondary = Color.White,
        secondaryContainer = Color(0xFFD6E8FF), onSecondaryContainer = Color(0xFF00264D)
    )

    MaterialTheme(colorScheme = scheme) {
        var tab by rememberSaveable { mutableStateOf(Tab.WORKOUT) }

        // Keep the screen awake while resting so the countdown stays visible.
        val view = LocalView.current
        val resting = RestTimer.active
        DisposableEffect(resting) {
            view.keepScreenOn = resting
            onDispose { view.keepScreenOn = false }
        }

        Scaffold(
            bottomBar = {
                Column {
                    RestBar()
                    NavigationBar {
                        Tab.entries.forEach { t ->
                            NavigationBarItem(
                                selected = tab == t,
                                onClick = { tab = t },
                                icon = { Icon(t.icon, null) },
                                label = { Text(t.label) }
                            )
                        }
                    }
                }
            }
        ) { pad ->
            Box(Modifier.padding(pad).consumeWindowInsets(pad)) {
                when (tab) {
                    Tab.WORKOUT -> WorkoutScreen()
                    Tab.MEALS -> MealsScreen()
                    Tab.SHOPPING -> ShoppingScreen()
                }
            }
        }
    }
}

@Composable
private fun RestBar() {
    if (!RestTimer.active) return
    val left = RestTimer.remainingMs
    Surface(color = MaterialTheme.colorScheme.primaryContainer) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Rest", fontSize = 18.sp, modifier = Modifier.weight(1f))
                Text(fmtSec(left), fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(12.dp))
                OutlinedButton(onClick = { RestTimer.add(15) }) { Text("+15s") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { RestTimer.skip() }) { Text("Skip") }
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (left / (Plan.REST_SEC * 1000f)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
