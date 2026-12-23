package com.example.english.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.english.theme.En
import com.example.english.theme.LocalStillMotion
import com.example.english.voice.OrbState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** A 0..1 looping phase. Holds [still] when motion is off (screenshots, "Remove animations"). */
@Composable
fun loopPhase(durationMs: Int, still: Float = 0.3f, reverse: Boolean = false): Float {
    if (LocalStillMotion.current) return still
    val t = rememberInfiniteTransition(label = "loop")
    val v by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(durationMs, easing = LinearEasing), if (reverse) RepeatMode.Reverse else RepeatMode.Restart),
        label = "phase"
    )
    return v
}

/**
 * The voice orb: the heart of every speaking screen.
 * Idle = slow breathing (calm), Listening = ripples that grow with the learner's voice,
 * Thinking = a soft swirl, Speaking = the tutor's wave. Same shape, so the screen never jumps.
 */
@Composable
fun VoiceOrb(state: OrbState, loudness: Float, modifier: Modifier = Modifier, size: Dp = 220.dp, onDark: Boolean = true) {
    val phase = loopPhase(4200, still = 0.15f)
    val fast = loopPhase(1400, still = 0.6f)
    val amp by animateFloatAsState(
        targetValue = when (state) {
            OrbState.Idle -> 0.025f
            OrbState.Listening -> 0.03f + loudness * 0.06f
            OrbState.Thinking -> 0.03f
            OrbState.Speaking -> 0.035f + loudness * 0.045f
        }, animationSpec = tween(180), label = "amp"
    )
    val core = when (state) {
        OrbState.Listening -> listOf(Color(0xFF8B7BFF), En.Indigo)
        OrbState.Speaking -> listOf(Color(0xFFFFD27A), En.MarigoldDeep)
        OrbState.Thinking -> listOf(Color(0xFFB7AEFF), En.Violet)
        OrbState.Idle -> listOf(Color(0xFF9D90FF), En.Indigo)
    }
    Canvas(modifier.size(size)) {
        val c = center
        val r = min(this.size.width, this.size.height) * 0.30f
        val glow = if (state == OrbState.Speaking) En.Marigold else En.Violet
        // soft outer glow
        drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = if (onDark) 0.35f else 0.22f), Color.Transparent), c, r * 1.9f), r * 1.9f, c)
        // ripples when listening
        if (state == OrbState.Listening || state == OrbState.Speaking) {
            for (i in 0..2) {
                val p = (fast + i / 3f) % 1f
                val rr = r * (1.05f + p * (0.55f + loudness * 0.35f))
                drawCircle((if (state == OrbState.Speaking) En.Marigold else Color.White).copy(alpha = (1f - p) * 0.28f), rr, c, style = Stroke(width = 3.dp.toPx()))
            }
        }
        // the blob
        drawPath(blobPath(c, r * 1.07f, amp * 0.8f, phase * 2f * PI.toFloat(), 3), color = core[0].copy(alpha = 0.30f))
        drawPath(blobPath(c, r, amp, phase * 2f * PI.toFloat() * -1f + 1f, 3), brush = Brush.radialGradient(core, Offset(c.x - r * 0.3f, c.y - r * 0.35f), r * 1.4f))
        // shine
        drawCircle(Color.White.copy(alpha = 0.28f), r * 0.28f, Offset(c.x - r * 0.32f, c.y - r * 0.36f))
        if (state == OrbState.Thinking) {
            rotate(fast * 360f, c) {
                for (i in 0..2) {
                    val a = i * 2f * PI.toFloat() / 3f
                    drawCircle(Color.White.copy(alpha = 0.85f), r * 0.07f, Offset(c.x + cos(a) * r * 0.45f, c.y + sin(a) * r * 0.45f))
                }
            }
        }
    }
}

private fun blobPath(c: Offset, r: Float, amp: Float, phase: Float, lobes: Int): Path {
    val path = Path()
    val n = 72
    for (i in 0..n) {
        val a = i * 2f * PI.toFloat() / n
        val k = 1f + amp * sin(lobes * a + phase) + amp * 0.5f * sin((lobes + 2) * a - phase * 1.3f)
        val x = c.x + cos(a) * r * k
        val y = c.y + sin(a) * r * k
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

enum class MitraMood { Happy, Listening, Celebrate, Sleepy }

/**
 * "Mitra", the app's friend character (working name): a round speech bubble with a voice-wave smile.
 * Original shape language: one circle, a tail, two oval eyes. Drawn in code, so it costs no download.
 */
@Composable
fun Mitra(modifier: Modifier = Modifier, size: Dp = 120.dp, mood: MitraMood = MitraMood.Happy, color: Color = En.Marigold) {
    val bob = loopPhase(2600, still = 0.25f, reverse = true)
    val blink = loopPhase(4000, still = 0.5f)
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val lift = (bob - 0.5f) * w * 0.04f
        val c = Offset(w * 0.5f, w * 0.47f + lift)
        val r = w * 0.36f
        // shadow
        drawOval(Color.Black.copy(alpha = 0.08f), Offset(w * 0.28f, w * 0.9f), Size(w * 0.44f * (1f - lift / w), w * 0.06f))
        // tail
        val tail = Path().apply {
            moveTo(c.x - r * 0.55f, c.y + r * 0.6f)
            lineTo(c.x - r * 0.85f, c.y + r * 1.12f)
            lineTo(c.x - r * 0.05f, c.y + r * 0.85f)
            close()
        }
        drawPath(tail, color)
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 1f), lerpColor(color, Color(0xFFB86A00), 0.35f)), Offset(c.x - r * 0.3f, c.y - r * 0.3f), r * 1.6f), r, c)
        drawCircle(Color.White.copy(alpha = 0.35f), r * 0.18f, Offset(c.x - r * 0.45f, c.y - r * 0.45f))
        // eyes
        val eyeY = c.y - r * 0.12f
        val eyeH = if (mood == MitraMood.Sleepy || blink > 0.96f) r * 0.04f else r * 0.2f
        for (dx in listOf(-0.32f, 0.32f)) {
            if (mood == MitraMood.Celebrate) {
                // happy closed eyes ^ ^
                val e = Path().apply {
                    moveTo(c.x + dx * r - r * 0.12f, eyeY + r * 0.05f)
                    quadraticBezierTo(c.x + dx * r, eyeY - r * 0.14f, c.x + dx * r + r * 0.12f, eyeY + r * 0.05f)
                }
                drawPath(e, En.Ink, style = Stroke(r * 0.07f, cap = StrokeCap.Round))
            } else {
                drawOval(En.Ink, Offset(c.x + dx * r - r * 0.075f, eyeY - eyeH / 2), Size(r * 0.15f, eyeH))
            }
        }
        // cheeks
        drawCircle(En.Coral.copy(alpha = 0.35f), r * 0.1f, Offset(c.x - r * 0.55f, c.y + r * 0.12f))
        drawCircle(En.Coral.copy(alpha = 0.35f), r * 0.1f, Offset(c.x + r * 0.55f, c.y + r * 0.12f))
        // mouth: a little voice wave when listening, smile otherwise
        val my = c.y + r * 0.28f
        if (mood == MitraMood.Listening) {
            val wave = Path()
            for (i in 0..20) {
                val x = c.x - r * 0.3f + i * r * 0.03f
                val y = my + sin(i / 20f * 4f * PI.toFloat() + bob * 6f) * r * 0.06f
                if (i == 0) wave.moveTo(x, y) else wave.lineTo(x, y)
            }
            drawPath(wave, En.Ink, style = Stroke(r * 0.06f, cap = StrokeCap.Round))
        } else {
            val smile = Path().apply {
                moveTo(c.x - r * 0.22f, my)
                quadraticBezierTo(c.x, my + r * (if (mood == MitraMood.Celebrate) 0.32f else 0.2f), c.x + r * 0.22f, my)
            }
            drawPath(smile, En.Ink, style = Stroke(r * 0.065f, cap = StrokeCap.Round))
        }
        if (mood == MitraMood.Celebrate) {
            // two little sparkles
            sparkle(Offset(c.x + r * 1.05f, c.y - r * 0.85f), r * 0.16f, En.Marigold)
            sparkle(Offset(c.x - r * 1.1f, c.y - r * 0.5f), r * 0.1f, En.Violet)
        }
    }
}

private fun lerpColor(a: Color, b: Color, t: Float) = Color(
    a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, 1f
)

private fun DrawScope.sparkle(c: Offset, s: Float, color: Color) {
    val p = Path().apply {
        moveTo(c.x, c.y - s); quadraticBezierTo(c.x, c.y, c.x + s, c.y)
        quadraticBezierTo(c.x, c.y, c.x, c.y + s); quadraticBezierTo(c.x, c.y, c.x - s, c.y)
        quadraticBezierTo(c.x, c.y, c.x, c.y - s); close()
    }
    drawPath(p, color)
}

/** The streak is a diya: each practice day keeps the lamp lit. Flame flickers gently. */
@Composable
fun Diya(modifier: Modifier = Modifier, size: Dp = 44.dp, lit: Boolean = true) {
    val flick = loopPhase(900, still = 0.4f, reverse = true)
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        if (lit) {
            drawCircle(Brush.radialGradient(listOf(En.Marigold.copy(alpha = 0.45f), Color.Transparent), Offset(w / 2, h * 0.38f), w * 0.5f), w * 0.5f, Offset(w / 2, h * 0.38f))
            val fh = h * (0.42f + flick * 0.06f)
            val sway = (flick - 0.5f) * w * 0.05f
            val flame = Path().apply {
                moveTo(w / 2 + sway, h * 0.58f - fh)
                cubicTo(w * 0.72f, h * 0.36f, w * 0.66f, h * 0.6f, w / 2, h * 0.6f)
                cubicTo(w * 0.34f, h * 0.6f, w * 0.28f, h * 0.36f, w / 2 + sway, h * 0.58f - fh)
                close()
            }
            drawPath(flame, Brush.verticalGradient(listOf(Color(0xFFFFE08A), En.Marigold, En.Coral), h * 0.1f, h * 0.62f))
            drawOval(Color.White.copy(alpha = 0.7f), Offset(w * 0.46f, h * 0.44f), Size(w * 0.08f, h * 0.12f))
        }
        // clay lamp
        val bowl = Path().apply {
            moveTo(w * 0.1f, h * 0.62f)
            quadraticBezierTo(w * 0.5f, h * 1.02f, w * 0.9f, h * 0.62f)
            lineTo(w * 0.78f, h * 0.62f)
            lineTo(w * 0.22f, h * 0.62f)
            close()
        }
        drawPath(bowl, Brush.verticalGradient(listOf(Color(0xFFD9733B), Color(0xFF9E4A1F)), h * 0.6f, h * 0.9f))
        drawRoundRect(Color(0xFFB85A28), Offset(w * 0.08f, h * 0.58f), Size(w * 0.84f, h * 0.08f), CornerRadius(h * 0.04f))
        if (!lit) drawCircle(En.InkMuted.copy(alpha = 0.5f), w * 0.04f, Offset(w / 2, h * 0.55f))
    }
}

/** Celebration: marigold petals drift down. [progress] 0..1 drives a one-shot fall. */
@Composable
fun MarigoldPetals(progress: Float, modifier: Modifier = Modifier, count: Int = 36, seed: Int = 7) {
    val petals = remember(seed, count) {
        val rnd = Random(seed)
        List(count) {
            floatArrayOf(rnd.nextFloat(), rnd.nextFloat() * 0.4f, 0.6f + rnd.nextFloat() * 0.8f, rnd.nextFloat() * 360f, rnd.nextFloat())
        }
    }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        petals.forEach { p ->
            val x = p[0] * w + sin((progress * 6f + p[4] * 6f)) * w * 0.04f
            val y = -h * 0.1f + (p[1] + progress * p[2]) * h
            if (y < -20f || y > h + 20f) return@forEach
            val color = when ((p[4] * 4).toInt()) { 0 -> En.Marigold; 1 -> En.MarigoldDeep; 2 -> En.Coral; else -> Color(0xFFFFD45E) }
            rotate(p[3] + progress * 400f * (p[4] - 0.5f), Offset(x, y)) {
                drawOval(color, Offset(x - 7.dp.toPx(), y - 4.dp.toPx()), Size(14.dp.toPx(), 8.dp.toPx()))
            }
        }
    }
}

/** Ring that fills from the top; used for daily minutes and scores. */
@Composable
fun ProgressRing(
    progress: Float, modifier: Modifier = Modifier, size: Dp = 64.dp, stroke: Dp = 7.dp,
    color: Color = En.Indigo, track: Color = En.IndigoSoft, label: String? = null, sub: String? = null, labelColor: Color = En.Ink
) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(700), label = "ring")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val s = stroke.toPx()
            drawArc(track, 0f, 360f, false, Offset(s / 2, s / 2), Size(this.size.width - s, this.size.height - s), style = Stroke(s))
            drawArc(color, -90f, 360f * p, false, Offset(s / 2, s / 2), Size(this.size.width - s, this.size.height - s), style = Stroke(s, cap = StrokeCap.Round))
        }
        if (label != null) {
            androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, style = MaterialTheme.typography.titleMedium, color = labelColor, fontWeight = FontWeight.ExtraBold, fontSize = (size.value / 4.2f).sp)
                if (sub != null) Text(sub, style = MaterialTheme.typography.labelSmall, color = labelColor.copy(alpha = 0.65f))
            }
        }
    }
}

/** Five small bars for a level's steps. */
@Composable
fun StepBars(done: Int, total: Int = 5, modifier: Modifier = Modifier, color: Color = En.Indigo) {
    Canvas(modifier.size(width = (total * 22).dp, height = 8.dp)) {
        val gap = 4.dp.toPx()
        val bw = (size.width - gap * (total - 1)) / total
        for (i in 0 until total) {
            drawRoundRect(if (i < done) color else color.copy(alpha = 0.18f), Offset(i * (bw + gap), 0f), Size(bw, size.height), CornerRadius(size.height / 2))
        }
    }
}

/** Little live wave used while the tutor speaks in captions. */
@Composable
fun WaveBars(active: Boolean, modifier: Modifier = Modifier, color: Color = Color.White, bars: Int = 5) {
    val ph = loopPhase(700, still = 0.4f)
    Canvas(modifier.size(width = (bars * 6).dp, height = 18.dp)) {
        val bw = 3.dp.toPx()
        for (i in 0 until bars) {
            val k = if (active) 0.3f + 0.7f * ((sin((ph * 2f * PI.toFloat()) + i * 1.3f) + 1f) / 2f) else 0.25f
            val bh = size.height * k
            drawRoundRect(color, Offset(i * (bw + 3.dp.toPx()), (size.height - bh) / 2), Size(bw, bh), CornerRadius(bw / 2))
        }
    }
}
