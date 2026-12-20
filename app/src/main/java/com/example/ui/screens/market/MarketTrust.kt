package com.example.ui.screens.market

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.data.repository.MarketListing

/**
 * Trust temperature, the idea Karrot (Daangn) made popular: everyone starts at 36.5°C and goes up as trust grows.
 * Built only from REAL checks we have today (no made-up numbers).
 */
internal data class TrustTemp(val value: Double, val label: String, val tone: Tone, val reasons: List<String>)

internal fun trustTemperature(l: MarketListing): TrustTemp {
    var t = 36.5
    val why = mutableListOf("Everyone starts at 36.5°C")
    fun add(v: Double, text: String) { t += v; why += (if (v >= 0) "+%.1f  %s" else "%.1f  %s").format(v, text) }
    if ("phone_verified" in l.badges) add(0.6, "Phone number verified")
    if ("selfie_verified" in l.badges) add(0.8, "Selfie video checked by Sndmart")
    if ("documents_checked" in l.badges) add(0.6, "Documents checked")
    if ("ownership_proof" in l.badges) add(0.6, "Ownership proof seen")
    if ("sndmart_checked" in l.badges) add(1.0, "Visited / checked by Sndmart team")
    if (l.hasVideo) add(0.3, "Post has a real video")
    if (l.needsConfirmation) add(-0.8, "Seller has not confirmed it is still available")
    val v = (t * 10).toLong() / 10.0
    // plain words, not degrees: "39.1° Trusted" meant nothing to most people
    val (label, tone) = when {
        v >= 39.0 -> "Very trusted" to Tone.Success
        v >= 37.5 -> "Trusted" to Tone.Success
        v >= 36.5 -> "New seller" to Tone.Info
        else -> "Ask first" to Tone.Warn
    }
    return TrustTemp(v, label, tone, why)
}

/** "Trust: Very trusted" chip. Tap it to see why. */
@Composable
internal fun TrustTempChip(temp: TrustTemp, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Row(
        modifier.clip(MkShape.Pill).background(temp.tone.bg)
            .clickable(role = Role.Button, onClickLabel = "Why this trust score") { open = true }
            .padding(start = 6.dp, end = 9.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.VerifiedUser, null, tint = temp.tone.fg, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(3.dp))
        Text(temp.label, style = MkType.Micro, color = temp.tone.fg)
    }
    if (open) TrustDialog(temp) { open = false }
}

@Composable
internal fun TrustDialog(temp: TrustTemp, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, shape = MkShape.Sheet, containerColor = Mk.Surface,
        confirmButton = { MkTextButton("OK", onDismiss) },
        title = { Text("Trust: ${temp.label}", style = MkType.H2, color = Mk.Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                trustReasons(temp).forEach { Text(it, style = MkType.BodySm, color = Mk.Ink) }
                Spacer(Modifier.height(4.dp))
                Text("Trust goes up only when Sndmart really checks something. Still meet in person before you pay anything.", style = MkType.Caption, color = Mk.Ink3)
            }
        },
    )
}

/** The reasons in plain words ("✓ Phone number verified"), without the numbers behind them. */
internal fun trustReasons(temp: TrustTemp): List<String> =
    temp.reasons.drop(1).map { r ->
        val text = r.substringAfter("  ", r)
        if (r.startsWith("-")) "!  $text" else "✓  $text"
    }.ifEmpty { listOf("No checks yet. This seller is new on Sndmart.") }
