package com.gainforge.wear

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.wear.compose.material.*
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.math.max

private const val STATE_PATH = "/gainforge/state"

class MainActivity : ComponentActivity(), DataClient.OnDataChangedListener {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WatchStore.init(this)
        setContent { WearApp(this) }
    }

    override fun onResume() {
        super.onResume()
        Wearable.getDataClient(this).addListener(this)
        lifecycleScope.launch {
            WatchStore.flush(this@MainActivity)
            runCatching {
                val items = Wearable.getDataClient(this@MainActivity).dataItems.await()
                items.forEach { item ->
                    if (item.uri.path == STATE_PATH) DataMapItem.fromDataItem(item).dataMap.getString("json")?.let(WatchStore::set)
                }
                items.release()
            }
            PhoneLink.send(this@MainActivity, "/gainforge/request", "")
        }
    }

    override fun onPause() {
        super.onPause()
        Wearable.getDataClient(this).removeListener(this)
    }

    override fun onDataChanged(events: DataEventBuffer) {
        events.forEach { e ->
            if (e.type == DataEvent.TYPE_CHANGED && e.dataItem.uri.path == STATE_PATH) {
                DataMapItem.fromDataItem(e.dataItem).dataMap.getString("json")?.let(WatchStore::set)
            }
        }
    }

    fun keepScreenOn(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /** Send queued logs to the phone. */
    fun sync() { lifecycleScope.launch { WatchStore.flush(this@MainActivity) } }
}

private val Blue = Color(0xFF0A84FF)
private val Orange = Color(0xFFFF9F0A)
private val Gray = Color(0xFFAAAAAA)
private val Dark = Color(0xFF22252B)

private const val PAGE_WORKOUT = 0
private const val PAGE_REST = 1
private const val PAGE_MEAL = 2

@Composable
fun WearApp(activity: MainActivity) {
    val ctx = LocalContext.current
    val pager = rememberPagerState { 3 }
    val scope = rememberCoroutineScope()

    // ---- rest timer ----
    var restEnd by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val restSec = WatchStore.payload?.restSec ?: 120
    LaunchedEffect(restEnd) {
        if (restEnd == 0L) return@LaunchedEffect
        activity.keepScreenOn(true)
        while (true) {
            now = SystemClock.elapsedRealtime()
            if (now >= restEnd) {
                restEnd = 0L
                buzz(ctx)
                pager.animateScrollToPage(PAGE_WORKOUT)
                break
            }
            delay(200)
        }
        activity.keepScreenOn(false)
    }
    fun startRest() { now = SystemClock.elapsedRealtime(); restEnd = now + restSec * 1000L }

    MaterialTheme(colors = Colors(primary = Blue, secondary = Orange, background = Color.Black, surface = Dark, onPrimary = Color.White, onSurface = Color.White)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val p = WatchStore.current()
            if (p == null) {
                Message("Open GainForge on your phone to sync")
            } else {
                HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                    when (page) {
                        PAGE_WORKOUT -> WorkoutPage(p, onLogged = { finished ->
                            activity.sync()
                            if (!finished) {
                                startRest()
                                scope.launch { pager.animateScrollToPage(PAGE_REST) }
                            }
                        }, onDay = { WatchStore.chooseDay(it); activity.sync() })
                        PAGE_REST -> RestPage(
                            remainingMs = if (restEnd == 0L) 0 else max(0, restEnd - now),
                            totalMs = restSec * 1000L,
                            onStart = { startRest() },
                            onSkip = { restEnd = 0L; activity.keepScreenOn(false) }
                        )
                        else -> MealPage(p) { WatchStore.check(it); activity.sync() }
                    }
                }
                Dots(pager, Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp))
            }
        }
    }
}

// ---------------- Workout ----------------

@Composable
private fun WorkoutPage(p: WatchPayload, onLogged: (finishedWorkout: Boolean) -> Unit, onDay: (String) -> Unit) {
    val day = p.day
    val list = day?.let { p.plans[it] }.orEmpty()
    if (day == null || list.isEmpty()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Rest day", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(onClick = { onDay("A") }, label = { Text("Day A") })
                Chip(onClick = { onDay("B") }, label = { Text("Day B") })
            }
        }
        return
    }

    val firstOpen = list.indexOfFirst { ex -> ex.sets.any { !it.done } }
    if (firstOpen == -1) {
        val maxed = list.count { ex -> ex.sets.all { it.done && it.reps >= ex.high } }
        Message(if (maxed > 0) "Workout done 💪\n$maxed × go harder" else "Workout done 💪")
        return
    }

    // Auto-follows the next unfinished exercise; ‹ › lets you jump around.
    var manual by remember(day) { mutableStateOf<Int?>(null) }
    val exIndex = (manual ?: firstOpen).coerceIn(0, list.lastIndex)
    val ex = list[exIndex]
    val setIndex = ex.sets.indexOfFirst { !it.done }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Day $day · ${exIndex + 1}/${list.size}", fontSize = 11.sp, color = Gray)
        Text(ex.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (setIndex == -1) {
            val maxed = ex.sets.all { it.reps >= ex.high }
            Text(if (maxed) "Go harder 🔥" else "All sets done ✓", fontSize = 16.sp, color = if (maxed) Orange else Blue, modifier = Modifier.padding(vertical = 14.dp))
        } else {
            Text("Set ${setIndex + 1} of ${ex.sets.size} · ${ex.target}", fontSize = 12.sp, color = Gray)
            val step = if (ex.unit == "sec") 5 else 1
            var reps by remember(ex.id, setIndex) { mutableIntStateOf(ex.sets[setIndex].reps) }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                Button(onClick = { reps = max(0, reps - step) }, Modifier.size(46.dp), colors = ButtonDefaults.secondaryButtonColors()) { Text("−", fontSize = 26.sp) }
                Text("$reps", fontSize = 36.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(64.dp))
                Button(onClick = { reps += step }, Modifier.size(46.dp), colors = ButtonDefaults.secondaryButtonColors()) { Text("+", fontSize = 26.sp) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompactButton(onClick = { manual = (exIndex - 1).coerceAtLeast(0) }, colors = ButtonDefaults.secondaryButtonColors()) { Text("‹") }
                Button(onClick = {
                    val lastOpenSet = list.sumOf { e -> e.sets.count { !it.done } } == 1
                    WatchStore.logSet(day, exIndex, setIndex, reps)
                    if (setIndex == ex.sets.lastIndex) manual = null // move on to the next exercise
                    onLogged(lastOpenSet)
                }, Modifier.size(width = 72.dp, height = 40.dp), shape = CircleShape) { Text("✓ Log", fontSize = 14.sp) }
                CompactButton(onClick = { manual = (exIndex + 1).coerceAtMost(list.lastIndex) }, colors = ButtonDefaults.secondaryButtonColors()) { Text("›") }
            }
        }
    }
}

// ---------------- Rest ----------------

@Composable
private fun RestPage(remainingMs: Long, totalMs: Long, onStart: () -> Unit, onSkip: () -> Unit) {
    val active = remainingMs > 0
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = if (active) remainingMs / totalMs.toFloat() else 0f,
            modifier = Modifier.fillMaxSize().padding(4.dp),
            strokeWidth = 8.dp,
            indicatorColor = Blue,
            trackColor = Dark
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Rest", fontSize = 13.sp, color = Gray)
            Text(fmt(if (active) remainingMs else totalMs), fontSize = 44.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            if (active) Chip(onClick = onSkip, label = { Text("Skip") }, colors = ChipDefaults.secondaryChipColors())
            else Chip(onClick = onStart, label = { Text("Start") })
        }
    }
}

// ---------------- Meals ----------------

@Composable
private fun MealPage(p: WatchPayload, onCheck: (String) -> Unit) {
    val next = p.items.firstOrNull { !it.done }
    val done = p.items.count { it.done }
    if (next == null) {
        Message("All meals done ✅\n${p.items.size}/${p.items.size}")
        return
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Next up · $done/${p.items.size} done", fontSize = 11.sp, color = Gray)
        Text(next.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(next.detail, fontSize = 12.sp, color = Gray)
        Spacer(Modifier.height(10.dp))
        Button(onClick = { onCheck(next.id) }, Modifier.size(64.dp)) { Text("✓", fontSize = 28.sp) }
    }
}

// ---------------- bits ----------------

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, fontSize = 16.sp)
    }
}

@Composable
private fun Dots(pager: PagerState, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(pager.pageCount) { i ->
            Box(Modifier.size(5.dp).background(if (i == pager.currentPage) Color.White else Color.DarkGray, CircleShape))
        }
    }
}

private fun fmt(ms: Long): String {
    val s = (ms + 999) / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

private fun buzz(ctx: Context) = runCatching {
    val v = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
    else @Suppress("DEPRECATION") ctx.getSystemService(Vibrator::class.java)
    v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 200, 500, 200, 700), -1))
}
