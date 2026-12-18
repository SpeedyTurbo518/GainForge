package com.gainforge.app.ui

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gainforge.app.data.*
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild

private enum class Tab(val label: String, val icon: ImageVector) {
    WORKOUT("Workout", Icons.Rounded.FitnessCenter),
    MEALS("Meals", Icons.Rounded.Restaurant),
    SHOPPING("Shopping", Icons.Rounded.ShoppingCart)
}

/** Frosted glass for floating bars. */
val BarGlass = HazeStyle(Color.Black, HazeTint(Color(0xFF15181D).copy(alpha = .55f)), 26.dp, .05f)

/** Space screens leave at the bottom so content can scroll under the floating bars. */
val BottomInset = 150.dp

@Composable
fun GainForgeApp() {
    val scheme = darkColorScheme(
        primary = GF.Blue, onPrimary = Color.Black, secondary = GF.Aqua, onSecondary = Color.Black,
        background = Color.Black, onBackground = Color.White, surface = Color.Black, onSurface = Color.White,
        onSurfaceVariant = GF.Gray
    )
    MaterialTheme(colorScheme = scheme) {
        var tab by rememberSaveable { mutableStateOf(Tab.WORKOUT) }
        val haze = remember { HazeState() }

        // Keep the screen awake while resting so the countdown stays visible.
        val view = LocalView.current
        val resting = RestTimer.active
        DisposableEffect(resting) {
            view.keepScreenOn = resting
            onDispose { view.keepScreenOn = false }
        }

        // Celebrate the moment the last set of the day is ticked (not when opening a finished day).
        val key = Store.dayKey()
        val complete = Store.dayComplete(key)
        var seen by remember { mutableStateOf<Pair<String?, Boolean>?>(null) }
        var celebrate by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(key, complete) {
            val before = seen
            if (before != null && before.first == key && !before.second && complete) {
                celebrate = key
                RestTimer.skip()
            }
            seen = key to complete
        }

        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Box(Modifier.fillMaxSize().haze(haze).glow()) {
                AnimatedContent(tab, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tabs") { t ->
                    when (t) {
                        Tab.WORKOUT -> WorkoutScreen()
                        Tab.MEALS -> MealsScreen()
                        Tab.SHOPPING -> ShoppingScreen()
                    }
                }
            }
            Column(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(resting, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 }) {
                    RestBar(haze)
                }
                TabBar(tab, haze) { tab = it }
            }
            celebrate?.let { k ->
                val day = Plan.day(k)
                val sets = day?.exercises?.sumOf { it.sets } ?: 0
                val harder = day?.exercises?.count { Store.hitTop(it, Store.setsFor(it)) } ?: 0
                CompletionOverlay(
                    title = "${day?.title ?: "Workout"} complete",
                    subtitle = "$sets sets" + if (harder > 0) " · $harder ready to go harder" else "",
                    haze = haze
                ) { celebrate = null }
            }
        }
    }
}

@Composable
private fun TabBar(current: Tab, haze: HazeState, onSelect: (Tab) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(66.dp)
            .clip(CircleShape)
            .hazeChild(haze, BarGlass)
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .22f), Color.White.copy(alpha = .06f))), CircleShape)
            .padding(6.dp)
    ) {
        Tab.entries.forEach { t ->
            val sel = t == current
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(if (sel) Color.White.copy(alpha = .12f) else Color.Transparent)
                    .bounceClick { onSelect(t) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(t.icon, t.label, tint = if (sel) GF.Blue else GF.Gray, modifier = Modifier.size(24.dp))
                Text(t.label, fontSize = 11.sp, color = if (sel) Color.White else GF.Gray, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun RestBar(haze: HazeState) {
    val left = RestTimer.remainingMs
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .hazeChild(haze, BarGlass)
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .22f), Color.White.copy(alpha = .06f))), CircleShape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Ring(left / (Plan.REST_SEC * 1000f), Modifier.size(42.dp), stroke = 4.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("REST", color = GF.Gray, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .6.sp)
            Text(fmtSec(left), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }
        GlassPillButton("+15s") { RestTimer.add(15) }
        Spacer(Modifier.width(8.dp))
        GlassPillButton("Skip", filled = true) { RestTimer.skip() }
    }
}
