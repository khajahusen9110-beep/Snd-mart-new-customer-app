package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

/** Opens the app's permission page (when the permission was refused for good) or the phone's location (GPS) switch. */
fun openLocationSettings(context: Context, appPermissionPage: Boolean) {
    val intent = if (appPermissionPage) Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
    else Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/**
 * Checkout needs the phone's exact position: the rider is sent to where the customer stands and the delivery distance is measured from it.
 * Shown while the permission is off, the position is being found, or it could not be found; gone once a position is known.
 * The order button stays off until then.
 */
@Composable
fun CheckoutLocationGate(
    allowed: Boolean, searching: Boolean, ready: Boolean,
    onAllow: () -> Unit, onRetry: () -> Unit, onSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (ready) return
    Surface(
        shape = RoundedCornerShape(22.dp), color = NaturalPrimaryContainer, 
        modifier = modifier.fillMaxWidth().testTag("checkout_location_hint")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (allowed && searching) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = NaturalPrimary)
                else Icon(Icons.Filled.MyLocation, contentDescription = null, tint = NaturalPrimary)
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            !allowed -> "Your location is needed to place the order"
                            searching -> "Finding your exact location..."
                            else -> "We could not find your location"
                        },
                        fontWeight = FontWeight.Bold, fontSize = 14.sp
                    )
                    Text(
                        when {
                            !allowed -> "The delivery partner comes to where you are, and the delivery distance is measured from it. Please allow location."
                            searching -> "Please wait a few seconds."
                            else -> "Switch on GPS (location) on your phone, stay in an open place and try again."
                        },
                        fontSize = 12.sp, color = TextMuted
                    )
                    if (!allowed) Text("ಆರ್ಡರ್ ಮಾಡಲು ನಿಮ್ಮ ಲೊಕೇಶನ್ ಬೇಕು. ದಯವಿಟ್ಟು Allow ಒತ್ತಿ.", fontSize = 12.sp, color = TextMuted)
                }
            }
            if (!allowed) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onAllow, contentPadding = PaddingValues(horizontal = 6.dp), modifier = Modifier.weight(1f)) { Text("Allow location", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
                    OutlinedButton(onClick = onSettings, contentPadding = PaddingValues(horizontal = 6.dp), modifier = Modifier.weight(1f)) { Text("Open settings", fontSize = 13.sp) }
                }
            } else if (!searching) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onRetry, contentPadding = PaddingValues(horizontal = 6.dp), modifier = Modifier.weight(1f)) { Text("Try again", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
                    OutlinedButton(onClick = onSettings, contentPadding = PaddingValues(horizontal = 6.dp), modifier = Modifier.weight(1f)) { Text("Turn on GPS", fontSize = 13.sp) }
                }
            }
        }
    }
}
