package com.example.ui.screens.market

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The big banner on top of the Marketplace home. The City Admin can change its words. */
@Composable
internal fun MarketBanner(title: String?, subtitle: String?, city: String?, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().clip20().background(Brush.linearGradient(listOf(FxIndigo, FxPurple, Color(0xFFB4308A)))).padding(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.16f)) {
                Text("🛡️  Sndmart Marketplace", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
            }
            Text(
                title?.takeIf { it.isNotBlank() } ?: "Rent a house. Find a job. Safe and local.",
                color = Color.White, fontWeight = FontWeight.Black, fontSize = 24.sp, lineHeight = 28.sp,
            )
            Text(
                subtitle?.takeIf { it.isNotBlank() } ?: "Verified sellers${city?.let { " in $it" } ?: " near you"}. You see the real place before you pay anything.",
                color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, lineHeight = 17.sp,
            )
        }
    }
}

private fun Modifier.clip20() = this.then(Modifier.clip(RoundedCornerShape(22.dp)))

/** Small strip between the top posts and "Near you": invites people to post. */
@Composable
internal fun SellSplashStrip(onSell: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFFFFF3CC), Color(0xFFFFE08A))))
            .clickable(onClick = onSell).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🔑", fontSize = 22.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Have a house to rent or a job to give?", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = Color(0xFF3B2300))
            Text("Post it free in 2 minutes", fontSize = 12.sp, color = Color(0xFF6B4A00))
        }
        Text("SELL ›", fontWeight = FontWeight.Black, color = Color(0xFF3B2300))
    }
}

private val KN_POINTS = listOf(
    "ಜಾಗ ಅಥವಾ ವಸ್ತುವನ್ನು ನೇರವಾಗಿ ನೋಡುವ ಮೊದಲು ಯಾರಿಗೂ ಮುಂಗಡ ಹಣ (ಅಡ್ವಾನ್ಸ್ / ಟೋಕನ್) ಕೊಡಬೇಡಿ.",
    "ಮಾರಾಟಗಾರರನ್ನು ಹಗಲಿನಲ್ಲಿ, ಜನರಿರುವ ಸ್ಥಳದಲ್ಲಿ ಭೇಟಿಯಾಗಿ. ಸಾಧ್ಯವಾದರೆ ಯಾರನ್ನಾದರೂ ಜೊತೆಗೆ ಕರೆದುಕೊಂಡು ಹೋಗಿ.",
    "OTP, UPI PIN, ಬ್ಯಾಂಕ್ ವಿವರ ಅಥವಾ ಆಧಾರ್ ಫೋಟೋವನ್ನು ಯಾರೊಂದಿಗೂ ಹಂಚಿಕೊಳ್ಳಬೇಡಿ.",
    "Sndmart ಕೇವಲ ಖರೀದಿದಾರರು ಮತ್ತು ಮಾರಾಟಗಾರರನ್ನು ಸಂಪರ್ಕಿಸುತ್ತದೆ. ನಿಮ್ಮ ಮತ್ತು ಮಾರಾಟಗಾರರ ನಡುವೆ ನಡೆಯುವ ಯಾವುದೇ ವಂಚನೆ, ನಷ್ಟ ಅಥವಾ ವಿವಾದಕ್ಕೆ Sndmart ಮತ್ತು ಅದರ ಮಾಲೀಕರು ಜವಾಬ್ದಾರರಲ್ಲ. ಎಲ್ಲಾ ವ್ಯವಹಾರ ನಿಮ್ಮದೇ ಜವಾಬ್ದಾರಿ.",
)
private val EN_POINTS = listOf(
    "Never give advance money (advance / token / booking) to anyone before you see the place or the item in person.",
    "Meet the seller in daylight, in a place with people. Take someone with you if you can.",
    "Never share your OTP, UPI PIN, bank details or Aadhaar photo with anyone.",
    "Sndmart only connects buyers and sellers. Sndmart and its owners are not responsible for any fraud, loss or dispute between you and the seller. Every deal is at your own risk.",
)

/**
 * The warning every buyer reads, in Kannada and English, before the seller's WhatsApp number opens.
 * [fee] is the unlock fee the buyer still has to pay (null / 0 = free).
 */
@Composable
internal fun SafetyDialog(intro: String, confirmLabel: String, fee: Double?, onAgree: () -> Unit, onDismiss: () -> Unit) {
    var agreed by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("⚠️  ಸುರಕ್ಷತೆ ಸೂಚನೆ / Safety first", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(intro, fontSize = 13.sp, color = Color(0xFF374151))
                Text("ಕನ್ನಡ", fontWeight = FontWeight.Black, color = MarketGreen)
                KN_POINTS.forEachIndexed { i, t -> Text("${i + 1}. $t", fontSize = 14.sp, lineHeight = 20.sp) }
                HorizontalDivider()
                Text("English", fontWeight = FontWeight.Black, color = MarketGreen)
                EN_POINTS.forEachIndexed { i, t -> Text("${i + 1}. $t", fontSize = 13.sp, lineHeight = 18.sp, color = Color(0xFF374151)) }
                if (fee != null && fee > 0) Notice("Unlock fee: ${rupees(fee)}. You pay it once to see this seller's number. It is not refunded.", error = false)
                Row(Modifier.fillMaxWidth().clickable { agreed = !agreed }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = agreed, onCheckedChange = { agreed = it })
                    Text("ನಾನು ಓದಿದ್ದೇನೆ ಮತ್ತು ಒಪ್ಪುತ್ತೇನೆ.\nI have read this and I agree.", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            Button(enabled = agreed, onClick = onAgree, colors = ButtonDefaults.buttonColors(containerColor = MarketGreen)) { Text(confirmLabel, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
