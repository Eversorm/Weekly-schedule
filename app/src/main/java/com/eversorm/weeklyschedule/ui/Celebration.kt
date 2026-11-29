package com.eversorm.weeklyschedule.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.sin
import kotlin.random.Random

/** "Week complete" popup with falling confetti. Shown once per week (see WeekViewModel). */
@Composable
fun CelebrationDialog(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.padding(32.dp),
            ) {
                Column(
                    Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Congratulations!", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "You reached all your goals this week.",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                    Button(onClick = onDismiss) { Text("Thanks") }
                }
            }
            // Drawn on top of the card; it does not catch taps, so the button still works.
            Confetti(Modifier.fillMaxSize())
        }
    }
}

/** One piece of confetti. Positions are fractions of the screen (0..1), so they fit any size. */
private class Piece(
    var x: Float,
    var y: Float,
    val speedX: Float,
    var speedY: Float,
    val color: Color,
    val sizeDp: Float,
    var angle: Float,
    val spin: Float,
    val wobble: Float,
)

private val confettiColors = listOf(
    Color(0xFFE53935), Color(0xFFFDD835), Color(0xFF43A047),
    Color(0xFF1E88E5), Color(0xFF8E24AA), Color(0xFFFB8C00),
)

/** Simple animation: ~150 pieces fall from above the screen for about 5 seconds. */
@Composable
private fun Confetti(modifier: Modifier) {
    val pieces = remember {
        List(150) {
            Piece(
                x = Random.nextFloat(),
                y = -Random.nextFloat() * 0.8f - 0.05f,
                speedX = (Random.nextFloat() - 0.5f) * 0.15f,
                speedY = 0.15f + Random.nextFloat() * 0.25f,
                color = confettiColors.random(),
                sizeDp = 6f + Random.nextFloat() * 6f,
                angle = Random.nextFloat() * 360f,
                spin = (Random.nextFloat() - 0.5f) * 720f,
                wobble = Random.nextFloat() * 6.28f,
            )
        }
    }
    // Changing this value every frame makes the Canvas redraw.
    var frameTime by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        val end = last + 5_000_000_000L
        while (last < end) {
            withFrameNanos { now ->
                val dt = (now - last) / 1_000_000_000f
                last = now
                pieces.forEach { p ->
                    p.speedY += 0.25f * dt // gravity
                    p.y += p.speedY * dt
                    p.x += (p.speedX + sin(p.wobble + p.y * 12f) * 0.05f) * dt
                    p.angle += p.spin * dt
                }
                frameTime = now
            }
        }
    }

    Canvas(modifier) {
        frameTime // read the state so this redraws each frame
        pieces.forEach { p ->
            val w = p.sizeDp.dp.toPx()
            val center = Offset(p.x * size.width, p.y * size.height)
            rotate(p.angle, pivot = center) {
                drawRect(
                    color = p.color,
                    topLeft = Offset(center.x - w / 2, center.y - w * 0.3f),
                    size = Size(w, w * 0.6f),
                )
            }
        }
    }
}
