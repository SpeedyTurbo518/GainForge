package com.gainforge.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-screen "Day complete" moment: the screen frosts over, a gradient ring sweeps closed,
 * a check draws in, then the title fades up. Tap anywhere (or wait) to dismiss.
 */
@Composable
fun CompletionOverlay(title: String, subtitle: String, haze: HazeState, onDismiss: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val fade = remember { Animatable(0f) }
    val scale = remember { Animatable(.7f) }
    val ring = remember { Animatable(0f) }
    val check = remember { Animatable(0f) }
    val text = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }

    fun close() { closing = true }

    LaunchedEffect(Unit) {
        launch { fade.animateTo(1f, tween(280)) }
        launch { scale.animateTo(1f, spring(dampingRatio = .55f, stiffness = 260f)) }
        ring.animateTo(1f, tween(750, easing = FastOutSlowInEasing))
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        launch { text.animateTo(1f, tween(350)) }
        check.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
        delay(2200)
        close()
    }
    LaunchedEffect(closing) {
        if (closing) { fade.animateTo(0f, tween(300)); onDismiss() }
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = fade.value }
            .hazeChild(haze, HazeStyle(Color.Black, HazeTint(Color.Black.copy(alpha = .45f)), 30.dp, .06f))
            .clickable(remember { MutableInteractionSource() }, null) { close() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(168.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value }) {
                val s = 11.dp.toPx()
                // soft glow that blooms as the ring closes
                drawCircle(
                    Brush.radialGradient(listOf(GF.Aqua.copy(alpha = .40f * ring.value), Color.Transparent)),
                    radius = size.minDimension * .75f
                )
                val arc = Size(size.width - s, size.height - s)
                drawArc(Color.White.copy(alpha = .10f), 0f, 360f, false, Offset(s / 2, s / 2), arc, style = Stroke(s))
                drawArc(GF.AccentSweep, -90f, 360f * ring.value, false, Offset(s / 2, s / 2), arc, style = Stroke(s, cap = StrokeCap.Round))
                inset(size.width * .18f) {
                    drawCircle(GF.Accent, alpha = check.value)
                    drawCheck(check.value, Color.Black, 7.dp.toPx())
                }
            }
            Spacer(Modifier.height(26.dp))
            Column(Modifier.graphicsLayer { alpha = text.value; translationY = (1 - text.value) * 24f }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.4).sp)
                Spacer(Modifier.height(6.dp))
                Text(subtitle, color = GF.Gray, fontSize = 16.sp)
            }
        }
    }
}

/** Small static "done" badge: gradient ring around a filled check. */
@Composable
fun DoneBadge(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension * .09f
        val arc = Size(size.width - s, size.height - s)
        drawArc(GF.AccentSweep, 0f, 360f, false, Offset(s / 2, s / 2), arc, style = Stroke(s))
        inset(size.width * .2f) {
            drawCircle(GF.Accent)
            drawCheck(1f, Color.Black, size.width * .11f)
        }
    }
}
