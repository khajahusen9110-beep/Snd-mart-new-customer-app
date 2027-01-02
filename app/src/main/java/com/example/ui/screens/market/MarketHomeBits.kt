package com.example.ui.screens.market

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Top of the Marketplace home. The City Admin can change the two lines in Settings. */
@Composable
internal fun MarketHero(title: String?, subtitle: String?, city: String?, modifier: Modifier = Modifier) {
    // a brand green banner, like the logo and the banners on the app home
    Column(
        modifier.fillMaxWidth().clip(MkShape.Lg)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Mk.Brand, Mk.BrandDeep)))
            .padding(20.dp),
    ) {
        Row(
            Modifier.clip(MkShape.Pill).background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Place, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                listOfNotNull(city, "Karnataka".takeIf { city != null }).joinToString(", ").ifBlank { "Your city" },
                style = MkType.Caption, color = androidx.compose.ui.graphics.Color.White,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(title?.takeIf { it.isNotBlank() } ?: "Rent a house. Sell old things.\nSafe and local.", style = MkType.Display, color = androidx.compose.ui.graphics.Color.White)
        Spacer(Modifier.height(6.dp))
        Text(
            subtitle?.takeIf { it.isNotBlank() } ?: "Verified sellers${city?.let { " in $it" } ?: " near you"}. See the real place before you pay anything.",
            style = MkType.BodySm, color = Mk.BrandSoft,
        )
    }
}

internal val SAFETY_LINES = listOf(
    Icons.Outlined.VerifiedUser to "Every seller is checked: phone number and a selfie video.",
    Icons.Outlined.Lock to "Property: signed-in buyers can ask for the owner's number. Second-hand: it opens only after the seller accepts your offer.",
    Icons.Outlined.MoneyOff to "Never pay any advance before you see the house or the item.",
    Icons.Outlined.Password to "Myzaar never asks for your OTP, UPI PIN or a QR scan.",
    Icons.Outlined.Flag to "See something wrong? Tap Report. We check every report.",
)

/** What a seller is told about their phone number on this section's posts. */
internal fun phoneNote(section: String?): String = when (section) {
    "property" -> "Signed-in buyers can ask for your WhatsApp number."
    "item" -> "Your phone number stays hidden until you accept an offer."
    else -> "Property buyers can ask for your number. For other posts it stays hidden until you accept an offer."
}

/** One calm line about safety. "Safety tips" opens all of them. */
@Composable
internal fun SafetyStrip(onTips: () -> Unit, modifier: Modifier = Modifier, offers: Boolean = false) {
    Row(
        modifier.fillMaxWidth().clip(MkShape.Md).background(Mk.BrandSoft)
            .clickable(role = Role.Button, onClickLabel = "Open safety tips", onClick = onTips)
            .padding(start = 12.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Shield, null, tint = Mk.BrandDeep, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Safe by design", style = MkType.Label, color = Mk.BrandDeep)
            Text(if (offers) "Number opens only after the seller accepts your offer." else "See it yourself before you pay anyone.", style = MkType.Caption, color = Mk.BrandDeep)
        }
        Spacer(Modifier.width(10.dp))
        Text("Safety tips", style = MkType.Caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = Mk.Brand)
        Icon(Icons.Outlined.ChevronRight, null, tint = Mk.Brand, modifier = Modifier.size(18.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SafetySheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Mk.Surface, shape = MkShape.Sheet) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("How we keep you safe", style = MkType.H1, color = Mk.Ink)
            SAFETY_LINES.forEach { (icon, line) ->
                Row(verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Mk.BrandSoft), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = Mk.BrandDeep, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(line, style = MkType.Body, color = Mk.Ink, modifier = Modifier.padding(top = 6.dp))
                }
            }
            MkPrimaryButton("Got it", onDismiss, Modifier.fillMaxWidth())
        }
    }
}

/** Invites people to post. Sits between the top posts and the full list. */
@Composable
internal fun PostInviteCard(onSell: () -> Unit, modifier: Modifier = Modifier) {
    MkCard(modifier, onClick = onSell) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(MkShape.Md).background(Mk.GoldSoft), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.AddHomeWork, null, tint = Mk.Gold, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Have a house to rent or something to sell?", style = MkType.Title, color = Mk.Ink)
                Text("Post it free in 2 minutes. We check every post.", style = MkType.BodySm, color = Mk.Ink2)
            }
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, "Post", tint = Mk.Ink)
        }
    }
}

private val KN_POINTS = listOf(
    "ಜಾಗ ಅಥವಾ ವಸ್ತುವನ್ನು ನೇರವಾಗಿ ನೋಡುವ ಮೊದಲು ಯಾರಿಗೂ ಮುಂಗಡ ಹಣ (ಅಡ್ವಾನ್ಸ್ / ಟೋಕನ್) ಕೊಡಬೇಡಿ.",
    "ಮಾರಾಟಗಾರರನ್ನು ಹಗಲಿನಲ್ಲಿ, ಜನರಿರುವ ಸ್ಥಳದಲ್ಲಿ ಭೇಟಿಯಾಗಿ. ಸಾಧ್ಯವಾದರೆ ಯಾರನ್ನಾದರೂ ಜೊತೆಗೆ ಕರೆದುಕೊಂಡು ಹೋಗಿ.",
    "OTP, UPI PIN, ಬ್ಯಾಂಕ್ ವಿವರ ಅಥವಾ ಆಧಾರ್ ಫೋಟೋವನ್ನು ಯಾರೊಂದಿಗೂ ಹಂಚಿಕೊಳ್ಳಬೇಡಿ.",
    "Myzaar ಕೇವಲ ಖರೀದಿದಾರರು ಮತ್ತು ಮಾರಾಟಗಾರರನ್ನು ಸಂಪರ್ಕಿಸುತ್ತದೆ. ನಿಮ್ಮ ಮತ್ತು ಮಾರಾಟಗಾರರ ನಡುವೆ ನಡೆಯುವ ಯಾವುದೇ ವಂಚನೆ, ನಷ್ಟ ಅಥವಾ ವಿವಾದಕ್ಕೆ Myzaar ಮತ್ತು ಅದರ ಮಾಲೀಕರು ಜವಾಬ್ದಾರರಲ್ಲ. ಎಲ್ಲಾ ವ್ಯವಹಾರ ನಿಮ್ಮದೇ ಜವಾಬ್ದಾರಿ.",
)
private val EN_POINTS = listOf(
    "Never give advance money (advance / token / booking) to anyone before you see the place or the item in person.",
    "Meet the seller in daylight, in a place with people. Take someone with you if you can.",
    "Never share your OTP, UPI PIN, bank details or Aadhaar photo with anyone.",
    "Myzaar only connects buyers and sellers. Myzaar and its owners are not responsible for any fraud, loss or dispute between you and the seller. Every deal is at your own risk.",
)

/**
 * The warning every buyer reads, in Kannada and English, before the seller's WhatsApp number opens.
 * [fee] is the unlock fee the buyer still has to pay (null / 0 = free).
 */
@Composable
internal fun SafetyDialog(intro: String, confirmLabel: String, fee: Double?, onAgree: () -> Unit, onDismiss: () -> Unit) {
    var agreed by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss, shape = MkShape.Sheet, containerColor = Mk.Surface,
        icon = {
            Box(Modifier.size(48.dp).clip(CircleShape).background(Mk.WarnSoft), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Shield, null, tint = Mk.Warn, modifier = Modifier.size(26.dp))
            }
        },
        title = { Text("ಸುರಕ್ಷತೆ ಸೂಚನೆ / Safety first", style = MkType.H2, color = Mk.Ink) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(intro, style = MkType.BodySm, color = Mk.Ink2)
                SafetyBlock("ಕನ್ನಡ", KN_POINTS)
                SafetyBlock("English", EN_POINTS)
                if (fee != null && fee > 0) MkNotice(
                    "Unlock fee: ${rupees(fee)}. You pay it once to see this seller's number. It is not refunded.",
                    Tone.Gold, icon = Icons.Outlined.Payments,
                )
                Row(
                    Modifier.fillMaxWidth().clip(MkShape.Md).background(if (agreed) Mk.BrandSoft else Mk.Sunken)
                        .clickable(role = Role.Checkbox) { agreed = !agreed }.padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = agreed, onCheckedChange = { agreed = it })
                    Text("ನಾನು ಓದಿದ್ದೇನೆ ಮತ್ತು ಒಪ್ಪುತ್ತೇನೆ.\nI have read this and I agree.", style = MkType.Label, color = Mk.Ink)
                }
            }
        },
        confirmButton = { MkPrimaryButton(confirmLabel, onAgree, enabled = agreed) },
        dismissButton = { MkTextButton("Cancel", onDismiss, color = Mk.Ink2) },
    )
}

@Composable
private fun SafetyBlock(heading: String, points: List<String>) {
    Column(Modifier.fillMaxWidth().clip(MkShape.Md).background(Mk.Canvas).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(heading, style = MkType.Micro, color = Mk.Brand)
        points.forEachIndexed { i, t ->
            Row {
                Text("${i + 1}.", style = MkType.BodySm, color = Mk.Ink2, modifier = Modifier.width(20.dp))
                Text(t, style = MkType.BodySm.copy(lineHeight = 19.sp), color = Mk.Ink)
            }
        }
    }
}
