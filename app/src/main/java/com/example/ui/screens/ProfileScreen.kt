package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.City
import com.example.data.repository.SndmartRepository
import com.example.SndmartApp
import com.example.data.session.UserSessionManager
import com.example.service.PushTokenManager
import androidx.compose.ui.draw.clip
import com.example.ui.components.bandPattern
import androidx.compose.ui.text.style.TextAlign
import com.example.ui.components.noTapFeedback
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    repository: SndmartRepository,
    sessionManager: UserSessionManager,
    onNavigateToCityPicker: () -> Unit,
    onNavigateToWallet: () -> Unit,
    onNavigateToReferEarn: () -> Unit,
    onNavigateToAgentCode: () -> Unit,
    onNavigateToMarket: () -> Unit = {},
    /** The person's own Property and Second-hand posts. */
    onNavigateToMyAds: () -> Unit = {},
    /** Past orders, for when the bottom bar has no Orders tab (Food and Stores off). */
    onNavigateToOrders: () -> Unit = {},
    onNavigateToEditProfile: () -> Unit,
    onNavigateToAddresses: () -> Unit,
    onNavigateToMyReviews: () -> Unit,
    onNavigateToHelp: () -> Unit,
    onRequireLogin: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    onNavigateToNotifications: (() -> Unit)? = null,
    onLogoutSuccess: () -> Unit = {}
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val isLoggedIn by sessionManager.isLoggedIn.collectAsState()
    val userEmail by sessionManager.userEmail.collectAsState()
    val userName by sessionManager.userName.collectAsState()
    val userPhone by sessionManager.userPhone.collectAsState()
    val currentCity by sessionManager.selectedCity.collectAsState()
    val unreadNotifications by sessionManager.unreadNotificationCount.collectAsState()
    // City Admin's Food and Stores switches: both off = only Property and Second-hand, so no talk of orders or delivery
    val shopping = com.example.data.sections.AppSections.state.collectAsState().value.shopping

    // Marketplace row: only where the City Admin has turned Marketplace on
    var marketOn by remember { mutableStateOf(false) }
    LaunchedEffect(currentCity?.id) {
        val id = currentCity?.id
        marketOn = id != null && com.example.data.repository.MarketRepository.settings(id).getOrNull()?.enabled == true
    }

    // Wallet balance for the menu row (cached for a minute in the repository).
    var walletBalance by remember { mutableStateOf<Double?>(null) }
    LaunchedEffect(isLoggedIn) {
        walletBalance = if (isLoggedIn) repository.getMyWallet().getOrNull()?.balance else null
    }

    // WhatsApp offers tick box (ticked unless the customer unticked it before)
    var offersOn by remember { mutableStateOf(true) }
    LaunchedEffect(isLoggedIn) { if (isLoggedIn) offersOn = repository.getOffersChoice() }
    val offersScope = rememberCoroutineScope()
    var showLogoutDialog by remember { mutableStateOf(false) }
    var isLoggingOut by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }
    var deleteUnderstood by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // green band with the person in the middle; the wallet card lies half on the band and half on the page
            item {
                Box(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp)).bandPattern().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = if (isLoggedIn) 66.dp else 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(Modifier.size(84.dp).clip(CircleShape).background(BrandOrange), contentAlignment = Alignment.Center) {
                            val first = userName?.trim()?.firstOrNull()?.uppercase()
                            if (isLoggedIn && first != null) Text(first, color = InkOnOrange, fontSize = 40.sp, lineHeight = 50.sp, fontWeight = FontWeight.ExtraBold)
                            else Icon(Icons.Default.Person, contentDescription = null, tint = InkOnOrange, modifier = Modifier.size(46.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        if (isLoggedIn) {
                            Text(userName?.takeIf { it.isNotBlank() } ?: "Myzaar customer", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 25.sp, lineHeight = 32.sp, textAlign = TextAlign.Center)
                            val line = listOfNotNull(userPhone?.takeIf { it.isNotBlank() }, userEmail?.takeIf { it.isNotBlank() })
                            line.forEach { Text(it, color = Color(0xFFD3EBDC), fontSize = 14.5.sp, lineHeight = 20.sp, textAlign = TextAlign.Center) }
                        } else {
                            Text("Welcome to Myzaar", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 25.sp, lineHeight = 32.sp, textAlign = TextAlign.Center)
                            Text(if (shopping) "Log in or sign up to manage your orders" else "Log in or sign up to post and manage your ads", color = Color(0xFFD3EBDC), fontSize = 14.5.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = onRequireLogin,
                                colors = ButtonDefaults.buttonColors(containerColor = BrandOrange, contentColor = InkOnOrange),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth(0.8f).height(54.dp).testTag("profile_login_button")
                            ) { Text("Login", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold) }
                        }
                    }
                    if (isLoggedIn) Surface(
                        onClick = onNavigateToWallet, shape = RoundedCornerShape(24.dp), color = Color.White, shadowElevation = 6.dp,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp).offset(y = 44.dp).fillMaxWidth().testTag("menu_item_wallet")
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            com.example.ui.components.Art(com.example.R.drawable.art_wallet, 52.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Myzaar Wallet", fontSize = 14.sp, lineHeight = 18.sp, color = TextSecondary)
                                Text(walletBalance?.let { com.example.util.rupees(it) } ?: "Cashback and history", fontSize = if (walletBalance != null) 25.sp else 17.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = NaturalPrimary)
                        }
                    }
                }
                if (isLoggedIn) Spacer(Modifier.height(38.dp))
            }

            // the four things people open most, as big tiles
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AccountTile("Saved addresses", if (shopping) "Where we deliver" else "Your home and places", com.example.R.drawable.art_pin, PastelMint, "menu_item_addresses", Modifier.weight(1f)) { if (isLoggedIn) onNavigateToAddresses() else onRequireLogin() }
                        AccountTile("Notifications", if (unreadNotifications > 0) "$unreadNotifications unread" else if (shopping) "Order and city updates" else "Updates on your ads", com.example.R.drawable.art_bell, PastelPeach, "menu_item_notifications", Modifier.weight(1f)) { if (isLoggedIn) onNavigateToNotifications?.invoke() else onRequireLogin() }
                    }
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AccountTile("Refer and earn", "Wallet cash for you", com.example.R.drawable.art_gift, PastelCoral, "menu_item_refer", Modifier.weight(1f)) { if (isLoggedIn) onNavigateToReferEarn() else onRequireLogin() }
                        AccountTile("Help and support", "Call or WhatsApp", com.example.R.drawable.art_chat, PastelMist, "menu_item_help", Modifier.weight(1f)) { onNavigateToHelp() }
                    }
                }
            }

            // the rest as one list
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = null,
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        ProfileMenuItem(Icons.Outlined.Person, "Edit profile", "Update your name and phone number", { if (isLoggedIn) onNavigateToEditProfile() else onRequireLogin() }, "menu_item_edit_profile")
                        if (!shopping) ProfileMenuItem(Icons.Outlined.Sell, "My ads", "Your property and second-hand posts", { if (isLoggedIn) onNavigateToMyAds() else onRequireLogin() }, "menu_item_my_ads")
                        // orders placed before stay open to see, even while Food and Stores are off
                        if (!shopping && isLoggedIn) ProfileMenuItem(Icons.Outlined.Receipt, "Past orders", "Orders you placed before", onNavigateToOrders, "menu_item_orders")
                        ProfileMenuItem(Icons.Outlined.LocationCity, if (shopping) "Delivery city" else "Your city", currentCity?.let { "${it.name}, ${it.state ?: ""}" } ?: "Not selected", onNavigateToCityPicker, "menu_item_city")
                        if (!isLoggedIn) ProfileMenuItem(Icons.Outlined.AccountBalanceWallet, "Myzaar Wallet", "Cashback balance & history", onRequireLogin, "menu_item_wallet")
                        if (marketOn && shopping) ProfileMenuItem(Icons.Outlined.Storefront, "Marketplace", "Houses, bikes and more near you", { onNavigateToMarket() }, "menu_item_marketplace")
                        ProfileMenuItem(Icons.Outlined.Work, "Agent code", "Referred by a Myzaar Agent? Enter their code", { if (isLoggedIn) onNavigateToAgentCode() else onRequireLogin() }, "menu_item_agent_code")
                        ProfileMenuItem(Icons.Outlined.Star, "My reviews", "Reviews you have submitted", { if (isLoggedIn) onNavigateToMyReviews() else onRequireLogin() }, "menu_item_reviews")
                        ProfileMenuItem(Icons.Outlined.AutoAwesome, "App tour", if (shopping) "See what is new in Myzaar" else "How to post and stay safe", { com.example.ui.components.AppTourState.replay() }, "menu_item_app_tour")
                    }
                }
            }

            if (isLoggedIn && shopping) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(modifier = Modifier.padding(start = 8.dp, end = 12.dp, top = 8.dp)) {
                            com.example.ui.components.WhatsAppOffersCheck(
                                checked = offersOn,
                                onChange = { on ->
                                    offersOn = on
                                    offersScope.launch { repository.setOffersChoice(on, "profile_app") }
                                }
                            )
                        }
                    }
                }
            }

            if (isLoggedIn) {
                item {
                    Button(
                        onClick = { showLogoutDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(54.dp)
                            .testTag("logout_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = PastelCoral),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Icon(Icons.Default.ExitToApp, contentDescription = null, tint = NaturalBadgeRed)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Log out", color = NaturalBadgeRed, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (isLoggedIn) {
                item {
                    TextButton(
                        onClick = {
                            deleteError = null
                            deleteUnderstood = false
                            showDeleteDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_account_button")
                    ) {
                        Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete my account", color = TextSecondary, fontSize = 14.sp)
                    }
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            modifier = com.example.ui.components.globalTapFeedbackModifier,
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Log out", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to log out of your Myzaar account?") },
            confirmButton = {
                Button(
                    onClick = {
                        coroutineScope.launch {
                            isLoggingOut = true
                            val loggingOutUserId = sessionManager.userId.value ?: sessionManager.getUserId()
                            withTimeoutOrNull(5000) {
                                // Stop pushes to this device before the session (and its ability
                                // to authenticate the PATCH) goes away.
                                if (!loggingOutUserId.isNullOrBlank()) {
                                    repository.deactivateDeviceToken(loggingOutUserId)
                                }
                                repository.signOut()
                            }
                            repository.resetInMemoryCart()
                            PushTokenManager.forgetRegistration(SndmartApp.instance)
                            sessionManager.logout()
                            isLoggingOut = false
                            showLogoutDialog = false
                            onLogoutSuccess()
                        }
                    },
                    enabled = !isLoggingOut,
                    colors = ButtonDefaults.buttonColors(containerColor = NaturalBadgeRed),
                    shape = RoundedCornerShape(50)
                ) {
                    if (isLoggingOut) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Logging out...")
                    } else {
                        Text("Log out")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showLogoutDialog = false },
                    enabled = !isLoggingOut
                ) {
                    Text("Cancel")
                }
            }
        )
    }
    if (showDeleteDialog) {
        DeleteAccountDialog(
            understood = deleteUnderstood,
            isDeleting = isDeleting,
            error = deleteError,
            onUnderstoodChange = { deleteUnderstood = it },
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                coroutineScope.launch {
                    isDeleting = true
                    deleteError = null
                    val result = repository.deleteMyAccount()
                    if (result.isSuccess) {
                        // The server has already ended every session; clear this device.
                        repository.resetInMemoryCart()
                        PushTokenManager.forgetRegistration(SndmartApp.instance)
                        sessionManager.logout()
                        isDeleting = false
                        showDeleteDialog = false
                        onLogoutSuccess()
                    } else {
                        isDeleting = false
                        deleteError = result.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                            ?: "Could not delete your account. Please try again."
                    }
                }
            }
        )
    }
}

/** One of the four big tiles: the words, and the drawing in its own place under them. It grows with a bigger phone font, so the two never meet. */
@Composable
private fun AccountTile(title: String, line: String, @androidx.annotation.DrawableRes art: Int, color: Color, tag: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.fillMaxHeight().heightIn(min = 128.dp).clip(RoundedCornerShape(24.dp)).background(color).clickable(onClick = onClick).testTag(tag).padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 8.dp)) {
        val small = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 350
        Text(title, fontSize = if (small) 15.sp else 16.5.sp, lineHeight = if (small) 20.sp else 22.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
        Text(line, fontSize = 13.sp, lineHeight = 17.sp, color = TextSecondary)
        Spacer(Modifier.weight(1f))
        com.example.ui.components.Art(art, 54.dp, Modifier.align(Alignment.End).padding(top = 2.dp))
    }
}

/** Soft circle colour behind each menu icon, always the same for the same row. */
private fun menuTint(title: String): Color = listOf(PastelSage, PastelPeach, PastelMist, PastelMint)[Math.floorMod(title.length, 4)]

@Composable
fun ProfileMenuItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(menuTint(title)), contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = null, tint = NaturalPrimaryDark, modifier = Modifier.size(22.dp))
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}
