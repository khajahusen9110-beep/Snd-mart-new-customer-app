package com.example.ui.screens.market

import android.provider.Settings
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Visual effects for the Marketplace home: glass tiles, radar tags, trust temperature, gold key, SELL orb.
// Every looping animation stops when the phone has "Remove animations" switched on (accessibility + battery),
// and all animated values are read inside draw / graphicsLayer lambdas so the list does not recompose every frame.

internal val FxNight = Color(0xFF140F2E)
internal val FxIndigo = Color(0xFF2B1B6B)
internal val FxPurple = Color(0xFF6236D9)
internal val FxNeon = Color(0xFF34F5A1)
internal val FxGold = Color(0xFFFFC233)
internal val FxGoldDeep = Color(0xFFE59400)

/** false when the user turned animations off in phone settings. */
@Composable
internal fun rememberMotionOn(): Boolean {
    val ctx = LocalContext.current
    return remember {
        runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f) > 0f
    }
}

/** 0f..1f looping value; stays at [still] when motion is off. */
@Composable
private fun loop(ms: Int, still: Float = 0f, reverse: Boolean = false): State<Float> {
    if (!rememberMotionOn()) return remember { mutableFloatStateOf(still) }
    val t = rememberInfiniteTransition(label = "fx")
    return t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(ms, easing = LinearEasing), if (reverse) RepeatMode.Reverse else RepeatMode.Restart),
        label = "fx",
    )
}

// ------------------------------------------------------------------------------------ safety shield ticker

private val SAFETY_LINES = listOf(
    "Every seller is checked: phone + selfie video",
    "Never pay any advance before you see the house or meet the employer",
    "Phone number unlocks only after the seller accepts your offer",
    "Sndmart never asks for OTP, UPI PIN or QR scan",
    "See something wrong? Tap Report. We check every report",
)

/** Dark glowing banner at the top with a pulsing shield and scrolling safety lines. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SafetyShieldTicker(modifier: Modifier = Modifier) {
    val pulse by loop(1600, still = 0.5f, reverse = true)
    val motion = rememberMotionOn()
    Row(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.horizontalGradient(listOf(FxNight, FxIndigo, FxNight)))
            .border(1.dp, Brush.horizontalGradient(listOf(FxNeon.copy(alpha = 0.6f), FxGold.copy(alpha = 0.5f), FxNeon.copy(alpha = 0.6f))), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(30.dp)) {
            Box(
                Modifier.size(30.dp).graphicsLayer { scaleX = 0.8f + pulse * 0.4f; scaleY = scaleX; alpha = 0.6f - pulse * 0.4f }
                    .background(FxNeon.copy(alpha = 0.45f), CircleShape),
            )
            Icon(Icons.Filled.Shield, null, tint = FxNeon, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text("SAFETY SHIELD", color = FxGold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
            Text(
                SAFETY_LINES.joinToString("     •     "),
                color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                modifier = if (motion) Modifier.basicMarquee(iterations = Int.MAX_VALUE, velocity = 40.dp) else Modifier,
            )
        }
    }
}

// ------------------------------------------------------------------------------------ hero + glass tiles

/** Deep night gradient with soft glowing colour blobs, the stage for the glass tiles. */
@Composable
internal fun GlassStage(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val drift by loop(9000, still = 0.25f, reverse = true)
    Box(modifier.clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(FxNight, FxIndigo, Color(0xFF3B1E8C))))) {
        Box(
            Modifier.matchParentSize().blur(40.dp).drawBehind {
                val w = size.width; val h = size.height
                if (w <= 1f || h <= 1f) return@drawBehind
                drawCircle(FxPurple.copy(alpha = 0.75f), radius = w * 0.32f, center = Offset(w * (0.15f + drift * 0.25f), h * 0.2f))
                drawCircle(FxNeon.copy(alpha = 0.30f), radius = w * 0.24f, center = Offset(w * (0.9f - drift * 0.3f), h * 0.85f))
                drawCircle(FxGold.copy(alpha = 0.28f), radius = w * 0.18f, center = Offset(w * 0.75f, h * (0.15f + drift * 0.2f)))
            },
        )
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

/**
 * Translucent glass tile that floats gently and tilts in 3D toward the finger while pressed
 * (phones have no hover, so press-and-hold gives the "hover" depth).
 */
@Composable
internal fun GlassTile(
    title: String,
    sub: String,
    icon: ImageVector,
    glow: Color,
    selected: Boolean,
    imageUrl: String?,
    phase: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val f by loop(3200, still = 0.5f)
    var size by remember { mutableStateOf(IntSize.Zero) }
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }
    val rx by animateFloatAsState(tiltX, spring(dampingRatio = 0.5f), label = "rx")
    val ry by animateFloatAsState(tiltY, spring(dampingRatio = 0.5f), label = "ry")
    val shape = RoundedCornerShape(22.dp)

    Box(
        modifier
            .graphicsLayer {
                translationY = sin((f + phase) * 2f * PI.toFloat()) * 4.dp.toPx()
                rotationX = rx; rotationY = ry
                cameraDistance = 14f * density
            }
            .drawBehind {
                // soft coloured glow under the glass (a real shadow shows through translucent glass as a dark box)
                if (size.width > 1f && size.height > 1f) drawCircle(
                    Brush.radialGradient(listOf(glow.copy(alpha = if (selected) 0.55f else 0.3f), Color.Transparent), center = Offset(size.width * 0.3f, size.height * 0.35f), radius = size.width * 0.8f),
                    radius = size.width * 0.8f, center = Offset(size.width * 0.3f, size.height * 0.35f),
                )
            }
            .clip(shape)
            .background(
                Brush.linearGradient(
                    if (selected) listOf(glow.copy(alpha = 0.85f), glow.copy(alpha = 0.45f))
                    else listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.06f)),
                ),
            )
            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.7f), Color.White.copy(alpha = 0.08f), glow.copy(alpha = 0.7f))), shape)
            .pointerInput(Unit) {
                size = this.size
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val w = this.size.width.coerceAtLeast(1); val h = this.size.height.coerceAtLeast(1)
                    tiltY = ((down.position.x / w) - 0.5f) * 16f
                    tiltX = -((down.position.y / h) - 0.5f) * 16f
                    val up = waitForUpOrCancellation()
                    tiltX = 0f; tiltY = 0f
                    if (up != null) onClick()
                }
            },
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                Modifier.size(46.dp).shadow(10.dp, RoundedCornerShape(14.dp), ambientColor = glow, spotColor = glow)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(glow, glow.copy(alpha = 0.55f)))),
                contentAlignment = Alignment.Center,
            ) {
                if (imageUrl != null) AsyncImage(imageUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(2.dp))
            Text(title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, maxLines = 1)
            Text(sub, color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, maxLines = 1)
        }
    }
}

// ------------------------------------------------------------------------------------ radar + video

/** Neon "LIVE VERIFIED" tag with a radar ping. Shown only when the seller really is verified. */
@Composable
internal fun RadarVerifiedTag(modifier: Modifier = Modifier) {
    val p by loop(1400)
    Row(
        modifier.clip(RoundedCornerShape(50)).background(Color(0xE6101828)).border(1.dp, FxNeon.copy(alpha = 0.7f), RoundedCornerShape(50))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(10.dp).drawBehind {
                drawCircle(FxNeon.copy(alpha = (1f - p) * 0.8f), radius = size.minDimension / 2f * (0.6f + p * 1.2f))
                drawCircle(FxNeon, radius = size.minDimension / 4f)
            },
        )
        Spacer(Modifier.width(4.dp))
        Text("LIVE VERIFIED", color = FxNeon, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
    }
}

/** Round play button with a pulsing ring, drawn over a listing photo that has a video. */
@Composable
internal fun VideoPlayBadge(modifier: Modifier = Modifier) {
    val p by loop(1600)
    Box(modifier.size(40.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.matchParentSize().drawBehind {
                drawCircle(Color.White.copy(alpha = (1f - p) * 0.7f), radius = size.minDimension / 2f * (0.7f + p * 0.5f), style = Stroke(2.dp.toPx()))
            },
        )
        Box(Modifier.size(30.dp).background(Color(0xCC000000), CircleShape).border(1.5.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.PlayArrow, "Has video", tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

// ------------------------------------------------------------------------------------ trust temperature

/**
 * Trust temperature, the idea Karrot (Daangn) made popular: everyone starts at 36.5°C and goes up as trust grows.
 * Ours is built only from REAL checks we have today (no made-up numbers). When ratings arrive they can add to it.
 */
internal data class TrustTemp(val value: Double, val label: String, val color: Color, val reasons: List<String>)

internal fun trustTemperature(l: com.example.data.repository.MarketListing): TrustTemp {
    var t = 36.5
    val why = mutableListOf("Everyone starts at 36.5°C")
    fun add(v: Double, text: String) { t += v; why += (if (v >= 0) "+%.1f  %s" else "%.1f  %s").format(v, text) }
    if ("phone_verified" in l.badges) add(0.6, "Phone number verified")
    if ("selfie_verified" in l.badges) add(0.8, "Selfie video checked by Sndmart")
    if ("documents_checked" in l.badges) add(0.6, "Documents checked")
    if ("ownership_proof" in l.badges) add(0.6, "Ownership proof seen")
    if ("sndmart_checked" in l.badges) add(1.0, "Visited / checked by Sndmart team")
    if (l.hasVideo) add(0.3, "Listing has a real video")
    if (l.needsConfirmation) add(-0.8, "Seller has not confirmed it is still available")
    val v = (t * 10).toLong() / 10.0
    val (label, color) = when {
        v >= 39.0 -> "Trusted" to Color(0xFFFF5A3C)
        v >= 37.5 -> "Warm" to Color(0xFFFF9F1C)
        v >= 36.5 -> "New" to Color(0xFF38BDF8)
        else -> "Cold" to Color(0xFF64748B)
    }
    return TrustTemp(v, label, color, why)
}

/** Small thermometer chip: "🌡 39.2°C Trusted". Tap opens why. */
@Composable
internal fun TrustTempChip(temp: TrustTemp, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val fill = ((temp.value - 35.0) / 6.0).coerceIn(0.08, 1.0).toFloat()
    Row(
        modifier.clip(RoundedCornerShape(50)).background(temp.color.copy(alpha = 0.12f))
            .border(1.dp, temp.color.copy(alpha = 0.5f), RoundedCornerShape(50))
            .clickable { open = true }.padding(start = 4.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Thermostat, null, tint = temp.color, modifier = Modifier.size(15.dp))
        Box(Modifier.width(22.dp).height(5.dp).clip(RoundedCornerShape(50)).background(Color(0x22000000))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFFFF9F1C), Color(0xFFFF5A3C)))))
        }
        Spacer(Modifier.width(4.dp))
        Text("%.1f°C %s".format(temp.value, temp.label), color = temp.color, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        confirmButton = { TextButton(onClick = { open = false }) { Text("OK") } },
        title = { Text("Trust temperature %.1f°C".format(temp.value)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                temp.reasons.forEach { Text(it, fontSize = 13.sp) }
                Spacer(Modifier.height(6.dp))
                Text("Higher is safer. It only goes up when Sndmart really checks something.", fontSize = 12.sp, color = Color(0xFF6B7280))
            }
        },
    )
}

// ------------------------------------------------------------------------------------ gold key

/**
 * Golden "Unlock WhatsApp" button. It does NOT take money: the seller's WhatsApp unlocks for free once they accept
 * your offer (that is what keeps sellers safe from spam). Tapping it opens the listing to make an offer.
 */
@Composable
internal fun GoldKeyUnlock(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shine by loop(2600)
    Box(
        modifier.clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(FxGold, FxGoldDeep)))
            .drawBehind {
                val x = size.width * (shine * 1.6f - 0.3f)
                drawRect(
                    Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent), start = Offset(x - 40f, 0f), end = Offset(x + 40f, size.height)),
                )
            }
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🔑", fontSize = 13.sp)
            Spacer(Modifier.width(4.dp))
            Column {
                Text("Unlock WhatsApp", color = Color(0xFF3B2300), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                Text("Opens after the seller accepts your offer", color = Color(0xFF5C3A00), fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ------------------------------------------------------------------------------------ SELL orb

/** Round golden SELL button with a breathing glow and particles orbiting around it. */
@Composable
internal fun SellOrb(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val spin by loop(6000)
    val breathe by loop(1800, still = 0.5f, reverse = true)
    Box(modifier.size(96.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.matchParentSize().drawBehind {
                val c = center; val r = size.minDimension / 2f
                if (r <= 1f) return@drawBehind
                drawCircle(Brush.radialGradient(listOf(FxGold.copy(alpha = 0.55f * (0.6f + breathe * 0.4f)), Color.Transparent), c, r), r, c)
                for (i in 0 until 10) {
                    val a = (spin * 2f * PI + i * (2 * PI / 10)).toFloat()
                    val rr = r * (0.78f + 0.06f * sin(a * 3f))
                    drawCircle(
                        if (i % 3 == 0) Color.White else FxGold,
                        radius = (if (i % 2 == 0) 2.2f else 1.5f) * density,
                        center = Offset(c.x + cos(a) * rr, c.y + sin(a) * rr),
                        alpha = 0.5f + 0.5f * ((i % 4) / 3f),
                    )
                }
            },
        )
        Box(
            Modifier.size(64.dp)
                .graphicsLayer { scaleX = 0.97f + breathe * 0.06f; scaleY = scaleX }
                .shadow(16.dp, CircleShape, ambientColor = FxGold, spotColor = FxGoldDeep)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFFFFE08A), FxGold, FxGoldDeep)))
                .border(2.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                .clickable(onClickLabel = "Sell or post", onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Add, null, tint = Color(0xFF3B2300), modifier = Modifier.size(22.dp))
                Text("SELL", color = Color(0xFF3B2300), fontSize = 12.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Dark dock at the bottom; the SELL orb sits in the middle and pops out above it. */
@Composable
internal fun SellDock(onSell: () -> Unit, left: @Composable () -> Unit, right: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier.fillMaxWidth().height(64.dp)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(Brush.horizontalGradient(listOf(FxNight, FxIndigo, FxNight)))
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { left() }
            Spacer(Modifier.width(96.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { right() }
        }
        SellOrb(onSell, Modifier.align(Alignment.TopCenter))
    }
}
