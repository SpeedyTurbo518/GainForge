package com.gainforge.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Black and white with bright baby-blue → aqua accents. */
object GF {
    val Blue = Color(0xFF6CCBFF)
    val Aqua = Color(0xFF4FE3C1)
    val Gray = Color(0xFF8E8E93)
    val Gray2 = Color(0xFF48484A)
    val Accent = Brush.linearGradient(listOf(Blue, Aqua))
    val AccentSweep = Brush.sweepGradient(listOf(Blue, Aqua, Blue))
}

// ---------------- surfaces ----------------

/** Frosted-glass surface: translucent white fill with a soft top-lit edge. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(26.dp), strong: Boolean = false): Modifier = this
    .clip(shape)
    .background(
        Brush.verticalGradient(
            if (strong) listOf(Color.White.copy(alpha = .16f), Color.White.copy(alpha = .09f))
            else listOf(Color.White.copy(alpha = .095f), Color.White.copy(alpha = .045f))
        )
    )
    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .24f), Color.White.copy(alpha = .05f))), shape)

/** Black canvas with soft baby-blue and aqua light behind the glass. */
fun Modifier.glow(): Modifier = this
    .background(Color.Black)
    .drawBehind {
        fun orb(c: Color, a: Float, x: Float, y: Float, r: Float) = drawCircle(
            Brush.radialGradient(listOf(c.copy(alpha = a), Color.Transparent), center = Offset(size.width * x, size.height * y), radius = size.width * r),
            radius = size.width * r, center = Offset(size.width * x, size.height * y)
        )
        orb(GF.Blue, .30f, .05f, .04f, .95f)
        orb(GF.Aqua, .20f, 1.0f, .48f, .85f)
        orb(GF.Blue, .14f, .15f, .98f, .9f)
    }

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().glass().padding(18.dp), content = content)
}

// ---------------- text ----------------

@Composable
fun LargeTitle(
    title: String,
    overline: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    action: @Composable (() -> Unit)? = null
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 38.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(overline?.uppercase() ?: "", color = GF.Gray, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .6.sp, modifier = Modifier.weight(1f))
            if (action != null) action()
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.6).sp, modifier = Modifier.weight(1f, fill = false))
            if (trailing != null) { Spacer(Modifier.width(10.dp)); trailing() }
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp), color = GF.Gray, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .6.sp)
}

/** Text filled with the accent gradient. */
@Composable
fun AccentText(text: String, fontSize: androidx.compose.ui.unit.TextUnit, weight: FontWeight = FontWeight.SemiBold) {
    Text(text, style = TextStyle(brush = GF.Accent, fontSize = fontSize, fontWeight = weight))
}

@Composable
fun Pill(text: String) {
    Box(Modifier.clip(CircleShape).background(GF.Accent).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(text, color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

// ---------------- controls ----------------

/** Click with a gentle shrink, no ripple. */
fun Modifier.bounceClick(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) .93f else 1f, spring(stiffness = Spring.StiffnessMedium), label = "press")
    graphicsLayer { scaleX = s; scaleY = s }.clickable(src, indication = null, enabled = enabled, onClick = onClick)
}

@Composable
fun GlassCircleButton(label: String, size: Dp = 44.dp, onClick: () -> Unit) {
    Box(Modifier.size(size).bounceClick(onClick = onClick).glass(CircleShape, strong = true), contentAlignment = Alignment.Center) {
        Text(label, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun GlassPillButton(label: String, filled: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val m = modifier.bounceClick(onClick = onClick).height(38.dp)
    Box(
        (if (filled) m.clip(CircleShape).background(GF.Accent) else m.glass(CircleShape, strong = true)).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (filled) Color.Black else Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Apple-style segmented control with a sliding white thumb. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(40.dp).glass(CircleShape).padding(3.dp)) {
        val w = maxWidth / options.size
        val x by animateDpAsState(w * selected.coerceAtLeast(0), spring(dampingRatio = .8f, stiffness = 500f), label = "thumb")
        if (selected >= 0) Box(Modifier.offset(x = x).width(w).fillMaxHeight().clip(CircleShape).background(Color.White))
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, o ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, null) { onSelect(i) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(o, color = if (i == selected) Color.Black else Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** Round checkbox: an empty ring that springs into a filled accent circle with a drawn check. */
@Composable
fun CheckCircle(checked: Boolean, size: Dp = 30.dp, onClick: (() -> Unit)? = null) {
    val p by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = .55f, stiffness = 380f), label = "check")
    val mod = if (onClick != null) Modifier.bounceClick(onClick = onClick) else Modifier
    Box(mod.size(size).drawBehind {
        val r = this.size.minDimension / 2
        drawCircle(Color.White.copy(alpha = .30f * (1 - p.coerceIn(0f, 1f))), radius = r - 1.dp.toPx(), style = Stroke(1.6.dp.toPx()))
        if (p > 0.01f) {
            drawCircle(GF.Accent, radius = r * (.55f + .45f * p.coerceIn(0f, 1.1f)), alpha = p.coerceIn(0f, 1f))
            drawCheck(p.coerceIn(0f, 1f), Color.Black, 2.2.dp.toPx())
        }
    })
}

/** Draws a check mark across the current bounds, trimmed to [progress]. */
fun DrawScope.drawCheck(progress: Float, color: Color, width: Float) {
    val w = size.width; val h = size.height
    val path = Path().apply {
        moveTo(w * .29f, h * .52f)
        lineTo(w * .44f, h * .66f)
        lineTo(w * .72f, h * .37f)
    }
    val pm = PathMeasure().apply { setPath(path, false) }
    val seg = Path()
    pm.getSegment(0f, pm.length * progress, seg, true)
    drawPath(seg, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Activity-style ring. */
@Composable
fun Ring(progress: Float, modifier: Modifier, stroke: Dp = 10.dp, brush: Brush = GF.AccentSweep) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(700, easing = FastOutSlowInEasing), label = "ring")
    Box(modifier.drawBehind {
        val s = stroke.toPx()
        val inset = s / 2
        val arcSize = androidx.compose.ui.geometry.Size(size.width - s, size.height - s)
        drawArc(Color.White.copy(alpha = .10f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(s))
        if (p > 0f) drawArc(brush, -90f, 360f * p, false, Offset(inset, inset), arcSize, style = Stroke(s, cap = StrokeCap.Round))
    })
}

@Composable
fun ThinProgress(progress: Float, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(500), label = "bar")
    Box(modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = .10f))) {
        Box(Modifier.fillMaxWidth(p).fillMaxHeight().clip(CircleShape).background(GF.Accent))
    }
}

@Composable
fun Hairline() {
    Box(Modifier.fillMaxWidth().height(.5.dp).background(Color.White.copy(alpha = .10f)))
}

/** Frosted confirm sheet, e.g. before a reset. */
@Composable
fun ConfirmDialog(title: String, message: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF23272D), Color(0xFF15181C))))
                .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .22f), Color.White.copy(alpha = .05f))), RoundedCornerShape(28.dp))
                .padding(22.dp)
        ) {
            Text(title, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(message, color = GF.Gray, fontSize = 15.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassPillButton("Cancel", modifier = Modifier.weight(1f), onClick = onDismiss)
                GlassPillButton(confirm, filled = true, modifier = Modifier.weight(1f)) { onConfirm(); onDismiss() }
            }
        }
    }
}

/** Small "Reset" pill that asks before doing anything. */
@Composable
fun ResetButton(title: String, message: String, onReset: () -> Unit) {
    var ask by remember { mutableStateOf(false) }
    GlassPillButton("Reset") { ask = true }
    if (ask) ConfirmDialog(title, message, "Reset", onReset) { ask = false }
}
