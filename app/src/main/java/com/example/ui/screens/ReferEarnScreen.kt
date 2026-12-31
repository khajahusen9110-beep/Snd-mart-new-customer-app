package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.SndmartRepository
import com.example.ui.theme.*
import com.example.util.rupees
import kotlinx.coroutines.launch

private const val SHARE_URL = "https://sndmart.in"

private fun shareMessage(code: String, friendReward: Double) =
    "Myzaar se order karo aur ₹${friendReward.toInt()} paao! Mera referral code use karo: $code\n$SHARE_URL"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReferEarnScreen(
    repository: SndmartRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var code by remember { mutableStateOf<String?>(null) }
    var totalReferred by remember { mutableStateOf(0) }
    var totalEarned by remember { mutableStateOf(0.0) }
    var referrerReward by remember { mutableStateOf(50.0) }
    var friendReward by remember { mutableStateOf(30.0) }
    var minOrderAmount by remember { mutableStateOf(99.0) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }

    var applyCode by remember { mutableStateOf("") }
    var applying by remember { mutableStateOf(false) }
    var applyError by remember { mutableStateOf<String?>(null) }
    var applied by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val res = repository.getMyReferralStats()
        res.onSuccess { s ->
            code = s.referralCode
            totalReferred = s.totalReferred
            totalEarned = s.totalEarned
            referrerReward = s.referrerReward
            friendReward = s.friendReward
            minOrderAmount = s.minOrderAmount
            isLoading = false
        }.onFailure {
            error = it.message ?: "Failed to load referral info"
            isLoading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { com.example.ui.components.ScreenTitle("Refer and earn") },
                navigationIcon = {
                    com.example.ui.components.RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = onBack, modifier = Modifier.padding(start = 12.dp, end = 6.dp), size = 42.dp)
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = com.example.ui.theme.BackgroundLight)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NaturalPrimary)
                }
            } else if (error != null) {
                Text(error!!, color = NaturalBadgeRed)
            } else {
                Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = PastelPeach), elevation = appCardElevation()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        com.example.ui.components.Art(com.example.R.drawable.art_gift, 92.dp)
                        Text("Refer friends, earn wallet cash", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, lineHeight = 27.sp, textAlign = TextAlign.Center)
                        Text(
                            "Share your code. Your friend gets ₹${friendReward.toInt()} on their first order, and you get ₹${referrerReward.toInt()} in your Myzaar wallet.",
                            color = TextSecondary, fontSize = 14.sp, lineHeight = 19.sp, textAlign = TextAlign.Center
                        )
                    }
                }

                Card(shape = AppCardShape, colors = appCardColors(), border = AppCardBorder, elevation = appCardElevation()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Your referral code", color = TextSecondary, fontSize = 12.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(NaturalPrimaryContainer)
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(code ?: "••••••", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, letterSpacing = 3.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    code?.let {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Referral code", it))
                                        copied = true
                                    }
                                },
                                enabled = code != null,
                                modifier = Modifier.testTag("refer_copy_button")
                            ) {
                                Icon(if (copied) Icons.Filled.Check else Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (copied) "Copied" else "Copy")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    code?.let {
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareMessage(it, friendReward))
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Share your referral code"))
                                    }
                                },
                                enabled = code != null,
                                modifier = Modifier.weight(1f).testTag("refer_share_button")
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share")
                            }
                            OutlinedButton(
                                onClick = {
                                    code?.let {
                                        val encoded = Uri.encode(shareMessage(it, friendReward))
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=$encoded")))
                                    }
                                },
                                enabled = code != null,
                                modifier = Modifier.weight(1f).testTag("refer_whatsapp_button")
                            ) {
                                Icon(Icons.Outlined.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("WhatsApp")
                            }
                        }
                    }
                }

                Card(shape = AppCardShape, colors = appCardColors(), border = AppCardBorder, elevation = appCardElevation()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Outlined.People, contentDescription = null, tint = NaturalPrimary)
                            Text("$totalReferred", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text("Friends referred", color = TextSecondary, fontSize = 12.sp)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, tint = NaturalPrimary)
                            Text(rupees(totalEarned), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text("Total earned", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                }

                if (totalReferred == 0) {
                    Card(shape = AppCardShape, colors = appCardColors(), border = AppCardBorder, elevation = appCardElevation()) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Got a friend's code?", color = TextSecondary, fontSize = 12.sp)
                            if (applied) {
                                Text("Code applied — place your first order to unlock ₹${friendReward.toInt()} bonus.", color = SuccessGreen, fontSize = 13.sp)
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = applyCode,
                                        onValueChange = { applyCode = it.uppercase() },
                                        placeholder = { Text("Enter referral code") },
                                        singleLine = true,
                                        shape = AppFieldShape,
                                        colors = appFieldColors(),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = {
                                            applying = true
                                            applyError = null
                                            coroutineScope.launch {
                                                repository.applyReferralCode(applyCode.trim())
                                                    .onSuccess {
                                                        applied = true
                                                        applying = false
                                                    }
                                                    .onFailure {
                                                        applyError = it.message ?: "Could not apply code"
                                                        applying = false
                                                    }
                                            }
                                        },
                                        enabled = !applying && applyCode.isNotBlank(),
                                        modifier = Modifier.testTag("refer_apply_button")
                                    ) {
                                        if (applying) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                        else Text("Apply")
                                    }
                                }
                                applyError?.let { Text(it, color = NaturalBadgeRed, fontSize = 12.sp) }
                            }
                        }
                    }
                }

                Card(shape = AppCardShape, colors = appCardColors(), border = AppCardBorder, elevation = appCardElevation()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("How it works", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        Text("1. Share your code with a friend who hasn't ordered on Myzaar yet.", color = TextSecondary, fontSize = 13.sp)
                        Text("2. They enter it on this page before placing their first order.", color = TextSecondary, fontSize = 13.sp)
                        Text("3. When their first order (₹${minOrderAmount.toInt()}+) is delivered, you both get wallet cash.", color = TextSecondary, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
