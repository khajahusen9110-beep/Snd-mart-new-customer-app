package com.example.ui.screens.market

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Thermostat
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
    val (label, tone) = when {
        v >= 39.0 -> "Trusted" to Tone.Success
        v >= 37.5 -> "Warm" to Tone.Gold
        v >= 36.5 -> "New" to Tone.Info
        else -> "Cold" to Tone.Neutral
    }
    return TrustTemp(v, label, tone, why)
}

/** "38.9° Trusted" chip. Tap it to see why. */
@Composable
internal fun TrustTempChip(temp: TrustTemp, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Row(
        modifier.clip(MkShape.Pill).background(temp.tone.bg)
            .clickable(role = Role.Button, onClickLabel = "Why this trust score") { open = true }
            .padding(start = 6.dp, end = 9.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Thermostat, null, tint = temp.tone.fg, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(3.dp))
        Text("%.1f° %s".format(temp.value, temp.label), style = MkType.Micro, color = temp.tone.fg)
    }
    if (open) TrustDialog(temp) { open = false }
}

@Composable
internal fun TrustDialog(temp: TrustTemp, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, shape = MkShape.Sheet, containerColor = Mk.Surface,
        confirmButton = { MkTextButton("OK", onDismiss) },
        title = { Text("Trust %.1f°C · %s".format(temp.value, temp.label), style = MkType.H2, color = Mk.Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                temp.reasons.forEach { Text(it, style = MkType.BodySm, color = Mk.Ink) }
                Spacer(Modifier.height(4.dp))
                Text("Higher is safer. It goes up only when Sndmart really checks something.", style = MkType.Caption, color = Mk.Ink3)
            }
        },
    )
}
