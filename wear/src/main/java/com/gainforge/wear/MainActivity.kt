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
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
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

// ---------------- look ----------------

private val Blue = Color(0xFF6CCBFF)
private val Aqua = Color(0xFF4FE3C1)
private val Gray = Color(0xFF8E8E93)
private val Accent = Brush.linearGradient(listOf(Blue, Aqua))
private val AccentSweep = Brush.sweepGradient(listOf(Blue, Aqua, Blue))

private fun Modifier.glass(shape: androidx.compose.ui.graphics.Shape = CircleShape): Modifier = this
    .clip(shape)
    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .17f), Color.White.copy(alpha = .08f))))
    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .28f), Color.White.copy(alpha = .05f))), shape)

private fun Modifier.bounceClick(onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) .9f else 1f, label = "press")
    graphicsLayer { scaleX = s; scaleY = s }.clickable(src, null, onClick = onClick)
}

private fun DrawScope.drawCheck(progress: Float, color: Color, width: Float) {
    val w = size.width; val h = size.height
    val path = Path().apply { moveTo(w * .29f, h * .52f); lineTo(w * .44f, h * .66f); lineTo(w * .72f, h * .37f) }
    val pm = PathMeasure().apply { setPath(path, false) }
    val seg = Path()
    pm.getSegment(0f, pm.length * progress, seg, true)
    drawPath(seg, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.ringArc(progress: Float, stroke: Float, brush: Brush = AccentSweep) {
    val arc = Size(size.width - stroke, size.height - stroke)
    val o = Offset(stroke / 2, stroke / 2)
    drawArc(Color.White.copy(alpha = .12f), 0f, 360f, false, o, arc, style = Stroke(stroke))
    if (progress > 0f) drawArc(brush, -90f, 360f * progress, false, o, arc, style = Stroke(stroke, cap = StrokeCap.Round))
}

@Composable
private fun GradText(text: String, size: TextUnit, weight: FontWeight = FontWeight.SemiBold) {
    Text(text, style = TextStyle(brush = Accent, fontSize = size, fontWeight = weight))
}

// ---------------- app ----------------

private const val PAGE_WORKOUT = 0
private const val PAGE_REST = 1
private const val PAGE_LIST = 2
private const val PAGE_MEAL = 3

@Composable
fun WearApp(activity: MainActivity) {
    val ctx = LocalContext.current
    val pager = rememberPagerState { 4 }
    val scope = rememberCoroutineScope()
    val p = WatchStore.current()

    // which exercise the workout page shows: null = follow the next unfinished one
    var manual by remember(p?.day, p?.date) { mutableStateOf<Int?>(null) }
    var celebrate by remember { mutableStateOf<String?>(null) }

    // ---- rest timer ----
    var restEnd by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val restSec = p?.restSec ?: 120
    LaunchedEffect(restEnd) {
        if (restEnd == 0L) return@LaunchedEffect
        activity.keepScreenOn(true)
        while (true) {
            now = SystemClock.elapsedRealtime()
            if (now >= restEnd) {
                restEnd = 0L
                buzz(ctx, longArrayOf(0, 500, 200, 500, 200, 700))
                pager.animateScrollToPage(PAGE_WORKOUT)
                break
            }
            delay(200)
        }
        activity.keepScreenOn(false)
    }
    fun startRest() { now = SystemClock.elapsedRealtime(); restEnd = now + restSec * 1000L }

    MaterialTheme {
        Box(
            Modifier.fillMaxSize().background(Color.Black).drawBehind {
                drawCircle(
                    Brush.radialGradient(listOf(Blue.copy(alpha = .22f), Color.Transparent), center = Offset(size.width * .5f, 0f), radius = size.width * .8f),
                    radius = size.width * .8f, center = Offset(size.width * .5f, 0f)
                )
            }
        ) {
            if (p == null) {
                Message("Open GainForge on your phone to sync")
            } else {
                HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                    when (page) {
                        PAGE_WORKOUT -> WorkoutPage(p, manual, { manual = it }, onLogged = { finished ->
                            activity.sync()
                            if (finished) {
                                restEnd = 0L
                                celebrate = Plan.title(p.day)
                            } else {
                                startRest()
                                scope.launch { pager.animateScrollToPage(PAGE_REST) }
                            }
                        }, onDay = { WatchStore.chooseDay(it); activity.sync() })
                        PAGE_REST -> RestPage(
                            remainingMs = if (restEnd == 0L) 0 else max(0, restEnd - now),
                            totalMs = restSec * 1000L,
                            upNext = upNext(p),
                            onStart = { startRest() },
                            onSkip = { restEnd = 0L; activity.keepScreenOn(false) }
                        )
                        PAGE_LIST -> ChecklistPage(p) { i -> manual = i; scope.launch { pager.animateScrollToPage(PAGE_WORKOUT) } }
                        else -> MealPage(p) { WatchStore.check(it); activity.sync() }
                    }
                }
                Dots(pager, Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp))
            }
            celebrate?.let { title ->
                CompleteOverlay("$title complete") { celebrate = null }
            }
        }
    }
}

private object Plan {
    fun title(day: String?) = if (day == null) "Workout" else "Day $day"
}

// ---------------- Workout ----------------

@Composable
private fun WorkoutPage(p: WatchPayload, manual: Int?, setManual: (Int?) -> Unit, onLogged: (finishedWorkout: Boolean) -> Unit, onDay: (String) -> Unit) {
    val day = p.day
    val list = day?.let { p.plans[it] }.orEmpty()
    if (day == null || list.isEmpty()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Rest day", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Train anyway?", color = Gray, fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("A", "B").forEach { k ->
                    Box(Modifier.size(width = 76.dp, height = 46.dp).bounceClick { onDay(k) }.glass(), contentAlignment = Alignment.Center) {
                        Text("Day $k", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        return
    }

    val firstOpen = list.indexOfFirst { ex -> ex.sets.any { !it.done } }
    if (firstOpen == -1) {
        val maxed = list.count { ex -> ex.sets.all { it.done && it.reps >= ex.high } }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(64.dp)) {
                ringArc(1f, 5.dp.toPx())
                inset(size.width * .2f) { drawCircle(Accent); drawCheck(1f, Color.Black, 3.dp.toPx()) }
            }
            Spacer(Modifier.height(8.dp))
            Text("Day $day done", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (maxed > 0) GradText("$maxed to go harder", 14.sp)
        }
        return
    }

    val exIndex = (manual ?: firstOpen).coerceIn(0, list.lastIndex)
    val ex = list[exIndex]
    val setIndex = ex.sets.indexOfFirst { !it.done }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (setIndex == -1) {
            // Picked a finished exercise from the checklist.
            Text(ex.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            if (ex.sets.all { it.reps >= ex.high }) GradText("Done · go harder", 16.sp, FontWeight.Bold)
            else GradText("Done ✓", 16.sp, FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            Box(Modifier.size(width = 120.dp, height = 44.dp).bounceClick { setManual(null) }.glass(), contentAlignment = Alignment.Center) {
                Text("Next exercise", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            return@Column
        }
        GradText("SET ${setIndex + 1} OF ${ex.sets.size}", 14.sp, FontWeight.Bold)
        Text(ex.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val step = if (ex.unit == "sec") 5 else 1
        var reps by remember(ex.id, setIndex) { mutableIntStateOf(ex.sets[setIndex].reps) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
            Box(Modifier.size(50.dp).bounceClick { reps = max(0, reps - step) }.glass(), contentAlignment = Alignment.Center) {
                Text("−", color = Color.White, fontSize = 30.sp)
            }
            Text("$reps", color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(76.dp))
            Box(Modifier.size(50.dp).bounceClick { reps += step }.glass(), contentAlignment = Alignment.Center) {
                Text("+", color = Color.White, fontSize = 30.sp)
            }
        }
        Text(ex.target, color = Gray, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier.size(width = 124.dp, height = 46.dp).bounceClick {
                val lastOpenSet = list.sumOf { e -> e.sets.count { !it.done } } == 1
                WatchStore.logSet(day, exIndex, setIndex, reps)
                if (setIndex == ex.sets.lastIndex) setManual(null) // move on to the next exercise
                onLogged(lastOpenSet)
            }.clip(CircleShape).background(Accent),
            contentAlignment = Alignment.Center
        ) { Text("LOG SET", color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = .5.sp) }
    }
}

// ---------------- Rest ----------------

@Composable
private fun RestPage(remainingMs: Long, totalMs: Long, upNext: String?, onStart: () -> Unit, onSkip: () -> Unit) {
    val active = remainingMs > 0
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(5.dp)) { ringArc(if (active) remainingMs / totalMs.toFloat() else 0f, 7.dp.toPx()) }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Rest", fontSize = 15.sp, color = Gray, fontWeight = FontWeight.SemiBold)
            Text(fmt(if (active) remainingMs else totalMs), color = Color.White, fontSize = 50.sp, fontWeight = FontWeight.Bold)
            if (upNext != null) Text(upNext, color = Color.White.copy(alpha = .8f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 28.dp))
            Spacer(Modifier.height(8.dp))
            if (active) {
                Box(Modifier.size(width = 80.dp, height = 38.dp).bounceClick(onSkip).glass(), contentAlignment = Alignment.Center) {
                    Text("Skip", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Box(Modifier.size(width = 80.dp, height = 38.dp).bounceClick(onStart).clip(CircleShape).background(Accent), contentAlignment = Alignment.Center) {
                    Text("Start", color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ---------------- Checklist ----------------

@Composable
private fun ChecklistPage(p: WatchPayload, onJump: (Int) -> Unit) {
    val day = p.day
    val list = day?.let { p.plans[it] }.orEmpty()
    if (list.isEmpty()) {
        Message("Rest day\nNo checklist today")
        return
    }
    val done = list.count { ex -> ex.sets.all { it.done } }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.Center) {
            Text("Day $day  ", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            GradText("$done of ${list.size}", 15.sp, FontWeight.Bold)
        }
        list.forEachIndexed { i, ex ->
            val n = ex.sets.count { it.done }
            Row(
                Modifier.fillMaxWidth().height(24.dp).clickable { onJump(i) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Canvas(Modifier.size(17.dp)) {
                    when {
                        n == ex.sets.size -> { drawCircle(Accent); drawCheck(1f, Color.Black, 2.dp.toPx()) }
                        n > 0 -> ringArc(n / ex.sets.size.toFloat(), 2.4.dp.toPx())
                        else -> drawCircle(Color.White.copy(alpha = .4f), radius = size.minDimension / 2 - 1.dp.toPx(), style = Stroke(1.5.dp.toPx()))
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    ex.name, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (n == ex.sets.size) Gray else Color.White, modifier = Modifier.weight(1f)
                )
                if (n in 1 until ex.sets.size) Text("$n/${ex.sets.size}", fontSize = 12.sp, color = Gray)
            }
        }
    }
}

/** "Next: Push-ups · set 2" for the rest screen. */
private fun upNext(p: WatchPayload): String? {
    val list = p.day?.let { p.plans[it] } ?: return null
    val ex = list.firstOrNull { e -> e.sets.any { !it.done } } ?: return null
    return "Next: ${ex.name} · set ${ex.sets.indexOfFirst { !it.done } + 1}"
}

// ---------------- Meals ----------------

@Composable
private fun MealPage(p: WatchPayload, onCheck: (String) -> Unit) {
    val next = p.items.firstOrNull { !it.done }
    val done = p.items.count { it.done }
    if (next == null) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(52.dp)) { drawCircle(Accent); drawCheck(1f, Color.Black, 3.dp.toPx()) }
            Spacer(Modifier.height(8.dp))
            Text("All meals done", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("${p.items.size} of ${p.items.size}", color = Gray, fontSize = 12.sp)
        }
        return
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Next up", fontSize = 14.sp, color = Gray, fontWeight = FontWeight.SemiBold)
        Text(next.name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(next.detail, fontSize = 14.sp, color = Gray)
        Spacer(Modifier.height(10.dp))
        Box(Modifier.size(64.dp).bounceClick { onCheck(next.id) }.glass(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(64.dp)) { drawCheck(1f, Aqua, 3.5.dp.toPx()) }
        }
        Spacer(Modifier.height(4.dp))
        Text("$done of ${p.items.size} done", fontSize = 12.sp, color = Gray)
    }
}

// ---------------- completion ----------------

@Composable
private fun CompleteOverlay(title: String, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val fade = remember { Animatable(0f) }
    val scale = remember { Animatable(.7f) }
    val ring = remember { Animatable(0f) }
    val check = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { fade.animateTo(1f, tween(250)) }
        launch { scale.animateTo(1f, spring(dampingRatio = .55f, stiffness = 260f)) }
        ring.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        buzz(ctx, longArrayOf(0, 60, 80, 60, 80, 220))
        check.animateTo(1f, tween(300))
        delay(2000)
        fade.animateTo(0f, tween(250))
        onDone()
    }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }.background(Color.Black)
            .clickable(remember { MutableInteractionSource() }, null) { onDone() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(104.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value }) {
                drawCircle(Brush.radialGradient(listOf(Aqua.copy(alpha = .4f * ring.value), Color.Transparent)), radius = size.minDimension * .75f)
                ringArc(ring.value, 8.dp.toPx())
                inset(size.width * .2f) {
                    drawCircle(Accent, alpha = check.value)
                    drawCheck(check.value, Color.Black, 5.dp.toPx())
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(title, color = Color.White.copy(alpha = check.value), fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ---------------- bits ----------------

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Color.White, textAlign = TextAlign.Center, fontSize = 15.sp)
    }
}

@Composable
private fun Dots(pager: PagerState, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(pager.pageCount) { i ->
            val sel = i == pager.currentPage
            Box(Modifier.height(5.dp).width(if (sel) 12.dp else 5.dp).clip(CircleShape).background(if (sel) Color.White else Color.White.copy(alpha = .3f)))
        }
    }
}

private fun fmt(ms: Long): String {
    val s = (ms + 999) / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

private fun buzz(ctx: Context, pattern: LongArray) = runCatching {
    val v = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
    else @Suppress("DEPRECATION") ctx.getSystemService(Vibrator::class.java)
    v?.vibrate(VibrationEffect.createWaveform(pattern, -1))
}
