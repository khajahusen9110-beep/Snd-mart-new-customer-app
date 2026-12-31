package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.FoodPrefs
import com.example.ui.theme.*
import com.example.util.FoodSounds
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/*
 * Offer and discount moments for the food section: a celebratory offer popup with confetti and a
 * chime, and a "discount unlocked" banner that drops in when the cart crosses an offer's amount.
 * Sndmart colours throughout; the confetti and sounds are drawn / synthesised by the app itself.
 */

private val OfferMagenta = Color(0xFFC2410C)
private val UnlockGreen = Color(0xFF0E9F6E)
private val UnlockTeal = Color(0xFF0F766E)
private val ConfettiColors = listOf(
    NaturalPrimary, Color(0xFFFFC233), OfferMagenta, Color(0xFF22C55E), Color(0xFFF97316), Color(0xFF5BB0B6)
)

private class ConfettiPiece(
    val x: Float, val startY: Float, val speed: Float, val drift: Float, val wobble: Float,
    val spin: Float, val w: Float, val h: Float, val color: Color
)

/**
 * Falling confetti drawn on a Canvas. [progress] runs 0..1 once; pieces fall from above the top
 * edge and drift sideways. [seed] keeps the pattern the same between recompositions.
 */
@Composable
fun ConfettiBurst(modifier: Modifier = Modifier, pieces: Int = 70, durationMs: Int = 2600, seed: Int = 7) {
    val confetti = remember(pieces, seed) {
        val r = Random(seed)
        List(pieces) {
            ConfettiPiece(
                x = r.nextFloat(),
                startY = -0.1f - r.nextFloat() * 0.5f,
                speed = 0.8f + r.nextFloat() * 0.8f,
                drift = 0.02f + r.nextFloat() * 0.05f,
                wobble = 1f + r.nextFloat() * 2f,
                spin = 180f + r.nextFloat() * 540f,
                w = 6f + r.nextFloat() * 7f,
                h = 9f + r.nextFloat() * 9f,
                color = ConfettiColors[r.nextInt(ConfettiColors.size)]
            )
        }
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(durationMs, easing = LinearEasing)) }
    Canvas(modifier = modifier.testTag("confetti")) {
        val p = progress.value
        confetti.forEach { c ->
            val y = (c.startY + p * c.speed * 1.4f) * size.height
            if (y < -40f || y > size.height + 40f) return@forEach
            val x = (c.x + sin(p * PI.toFloat() * 2f * c.wobble) * c.drift) * size.width
            val fade = if (p > 0.8f) (1f - p) / 0.2f else 1f
            rotate(degrees = c.spin * p, pivot = Offset(x, y)) {
                drawRect(
                    color = c.color.copy(alpha = fade.coerceIn(0f, 1f)),
                    topLeft = Offset(x - c.w / 2, y - c.h / 2),
                    size = Size(c.w * density / 2.6f, c.h * density / 2.6f)
                )
            }
        }
    }
}

/**
 * Celebratory offer popup: confetti, a spring-in card with the deal in large type, the coupon code
 * in a dashed ticket with Copy, and a big "Order now". Plays the offer chime once when it opens.
 */
@Composable
fun OfferCelebrationDialog(
    headline: String,
    terms: String,
    code: String,
    onCopyCode: (String) -> Unit,
    onDismiss: () -> Unit,
    ctaLabel: String = "Order now"
) {
    val context = LocalContext.current
    remember { FoodPrefs.load(context); true }
    val soundsOn by FoodPrefs.soundsOn.collectAsState()
    val cardScale = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) {
        FoodSounds.celebrate()
        cardScale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 380f))
    }
    var copied by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ConfettiBurst(modifier = Modifier.fillMaxSize())
            OfferCard(
                headline = headline,
                terms = terms,
                code = code,
                copied = copied,
                soundsOn = soundsOn,
                onToggleSound = { FoodPrefs.setSoundsOn(context, !soundsOn) },
                onCopy = { onCopyCode(code); copied = true },
                onDismiss = onDismiss,
                ctaLabel = ctaLabel,
                modifier = Modifier.scale(cardScale.value)
            )
        }
    }
}

/** The card inside [OfferCelebrationDialog] (separate so it can be shown in previews and tests). */
@Composable
fun OfferCard(
    headline: String,
    terms: String,
    code: String,
    copied: Boolean,
    soundsOn: Boolean,
    onToggleSound: () -> Unit,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
    ctaLabel: String = "Order now",
    modifier: Modifier = Modifier
) {
    val shine = rememberInfiniteTransition(label = "offer_shine")
    val shineX by shine.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "shine_x"
    )
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color.White,
        shadowElevation = 18.dp,
        modifier = modifier.fillMaxWidth(0.86f).testTag("coupon_popup_dialog")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(NaturalPrimaryDark, NaturalPrimary, OfferMagenta)))
            ) {
                // A soft light sweep across the header.
                Canvas(modifier = Modifier.matchParentSize()) {
                    val cx = shineX * size.width
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.22f), Color.Transparent),
                            start = Offset(cx - 120f, 0f),
                            end = Offset(cx + 120f, size.height)
                        )
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 22.dp)
                ) {
                    Box(
                        modifier = Modifier.size(64.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Redeem, contentDescription = null, tint = Color(0xFFFFD84D), modifier = Modifier.size(36.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "You got an offer",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        headline,
                        color = Color.White,
                        fontSize = 30.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center
                    )
                }
                Row(modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                    IconButton(onClick = onToggleSound, modifier = Modifier.testTag("offer_sound_toggle")) {
                        Icon(
                            if (soundsOn) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                            contentDescription = if (soundsOn) "Turn food sounds off" else "Turn food sounds on",
                            tint = Color.White.copy(alpha = 0.9f)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().padding(20.dp)
            ) {
                Text(terms, fontSize = 14.sp, color = TextSecondary, textAlign = TextAlign.Center, lineHeight = 19.sp)
                if (code.isNotBlank()) {
                    Spacer(Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(NaturalPrimaryContainer)
                            .clickable(onClick = onCopy)
                            .testTag("copy_coupon_code_button")
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawRoundRect(
                                color = NaturalPrimary.copy(alpha = 0.6f),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(14.dp.toPx()),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = 1.6.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                                )
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Use code", fontSize = 10.sp, color = TextMuted, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Text(code, fontSize = 19.sp, fontWeight = FontWeight.Black, color = NaturalPrimaryDark, letterSpacing = 1.5.sp)
                            }
                            Surface(shape = RoundedCornerShape(14.dp), color = if (copied) UnlockGreen else NaturalPrimary, contentColor = Color.White) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
                                    Icon(if (copied) Icons.Default.Check else Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(if (copied) "COPIED" else "COPY", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandOrange, contentColor = InkOnOrange),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("coupon_popup_dismiss_button")
                ) {
                    Text(ctaLabel, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/**
 * Banner that drops in from the top when the cart crosses an offer's amount ("Free delivery
 * unlocked!"), with a small confetti burst. Shown by the screen for a few seconds.
 */
@Composable
fun DiscountUnlockedBanner(
    title: String?,
    subtitle: String?,
    modifier: Modifier = Modifier
) {
    // Keep the last text while the banner slides away.
    val last = remember { mutableStateOf<Pair<String, String?>>("" to null) }
    if (title != null && last.value.first != title) last.value = title to subtitle
    AnimatedVisibility(
        visible = title != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier
    ) {
        DiscountUnlockedCard(title = last.value.first, subtitle = last.value.second)
    }
}

@Composable
fun DiscountUnlockedCard(title: String, subtitle: String?, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.Transparent,
            shadowElevation = 10.dp,
            modifier = Modifier.fillMaxWidth().testTag("discount_unlocked_banner")
        ) {
            Box(modifier = Modifier.background(Brush.horizontalGradient(listOf(UnlockGreen, UnlockTeal)))) {
                ConfettiBurst(modifier = Modifier.matchParentSize(), pieces = 26, durationMs = 1800, seed = 3)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Box(
                        modifier = Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Celebration, contentDescription = null, tint = Color(0xFFFFE066), modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Yay! $title", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black)
                        if (!subtitle.isNullOrBlank()) {
                            Text(subtitle, color = Color.White.copy(alpha = 0.92f), fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

/** Little "Add ₹60 more to unlock free delivery" nudge shown above the dish list. */
@Composable
fun UnlockNudge(text: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = UnlockGreen.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, UnlockGreen.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth().testTag("unlock_nudge")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
            Icon(Icons.Default.LocalOffer, contentDescription = null, tint = UnlockGreen, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(text, color = UnlockTeal, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
