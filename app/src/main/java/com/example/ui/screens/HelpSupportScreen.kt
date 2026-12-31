package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.util.SupportConstants

// Support is the Sndmart WhatsApp bot (no personal number) and the support e-mail.
private const val SUPPORT_BOT_WHATSAPP = SupportConstants.BOT_WHATSAPP
private const val SUPPORT_EMAIL = SupportConstants.EMAIL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpSupportScreen(
    orderNumber: String? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    Scaffold(
        topBar = {
            com.example.ui.components.SheetTopBar(
                title = { com.example.ui.components.ScreenTitle("Help and support") },
                navigationIcon = {
                    com.example.ui.components.RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = onBack, modifier = Modifier.padding(start = 12.dp, end = 6.dp), size = 42.dp)
                },
                below = { com.example.ui.components.BandIntro(com.example.R.drawable.art_chat, "How can we help you?", if (orderNumber != null) "We've pre-filled your order number ($orderNumber) for faster support." else "9 AM to 9 PM, all days") },
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // WhatsApp Support
            SupportOptionCard(
                icon = Icons.Default.Chat,
                iconTint = SuccessGreen,
                iconBg = PastelSage,
                title = "WhatsApp",
                subtitle = "Chat with the Myzaar assistant",
                onClick = {
                    val text = if (orderNumber != null)
                        "Hi, I need help with my order $orderNumber"
                    else
                        "Hi"
                    val encoded = java.net.URLEncoder.encode(text, "UTF-8")
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$SUPPORT_BOT_WHATSAPP?text=$encoded")))
                },
                testTag = "help_whatsapp_button"
            )

            // Email Support
            SupportOptionCard(
                icon = Icons.Default.Email,
                iconTint = NaturalPrimary,
                iconBg = PastelSand,
                title = "Email",
                subtitle = SUPPORT_EMAIL,
                onClick = {
                    val subject = if (orderNumber != null) "Help with Order $orderNumber" else "Myzaar Support"
                    context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$SUPPORT_EMAIL?subject=${Uri.encode(subject)}")))
                },
                testTag = "help_email_button"
            )

            // Privacy Policy and Terms (open on the website)
            SupportOptionCard(
                icon = Icons.Default.Policy,
                iconTint = TextSecondary,
                iconBg = PastelSand,
                title = "Privacy and terms",
                subtitle = "How we use your data, and the rules for using Myzaar",
                onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SupportConstants.PRIVACY_URL)))
                },
                testTag = "help_privacy_button"
            )

            Spacer(modifier = Modifier.weight(1f))
            Text(
                "Our support team is available 9 AM – 9 PM, all days.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun SupportOptionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag(testTag),
        shape = AppCardShape,
        colors = appCardColors(),
        border = AppCardBorder,
        elevation = appCardElevation()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = RoundedCornerShape(20.dp), color = iconBg, border = null, modifier = Modifier.size(58.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(30.dp))
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, lineHeight = 24.sp)
                Text(subtitle, fontSize = 14.sp, lineHeight = 19.sp, color = TextSecondary)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
        }
    }
}
