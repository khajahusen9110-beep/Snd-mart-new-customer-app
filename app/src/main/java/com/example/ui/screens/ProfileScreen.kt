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
import com.example.ui.components.greenHeaderPattern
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
        topBar = {
            TopAppBar(
                title = { com.example.ui.components.ScreenTitle("My Account") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // User Header Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = NaturalPrimary, contentColor = Color.White)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().greenHeaderPattern().padding(horizontal = 18.dp, vertical = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            modifier = Modifier.size(60.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = NaturalPrimary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            if (isLoggedIn) {
                                Text(
                                    text = userName?.takeIf { it.isNotBlank() } ?: "Myzaar customer",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 20.sp
                                )
                                if (!userEmail.isNullOrBlank()) {
                                    Text(
                                        text = userEmail!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFD9EFE1)
                                    )
                                }
                                if (!userPhone.isNullOrBlank()) {
                                    Text(
                                        text = userPhone!!,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD9EFE1)
                                    )
                                }
                            } else {
                                Text(
                                    text = "Welcome to Myzaar",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp
                                )
                                Text(
                                    text = "Log in or sign up to manage your orders",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD9EFE1)
                                )
                            }
                        }

                        if (!isLoggedIn) {
                            Button(
                                onClick = onRequireLogin,
                                colors = ButtonDefaults.buttonColors(containerColor = BrandOrange, contentColor = InkOnOrange),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("profile_login_button")
                            ) {
                                Text("Login")
                            }
                        }
                    }
                }
            }

            // Quick Menu Items
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = null,
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column {
                        ProfileMenuItem(
                            icon = Icons.Outlined.Person,
                            title = "Edit profile",
                            subtitle = "Update your name and phone number",
                            onClick = {
                                if (isLoggedIn) onNavigateToEditProfile()
                                else onRequireLogin()
                            },
                            testTag = "menu_item_edit_profile"
                        )
                        HorizontalDivider(Modifier.padding(start = 72.dp), color = OutlineSoft)
                        ProfileMenuItem(
                            icon = Icons.Outlined.LocationCity,
                            title = "Delivery City",
                            subtitle = currentCity?.let { "${it.name}, ${it.state ?: ""}" } ?: "Not selected",
                            onClick = onNavigateToCityPicker,
                            testTag = "menu_item_city"
                        )
                        HorizontalDivider(Modifier.padding(start = 72.dp), color = OutlineSoft)
                        ProfileMenuItem(
                            icon = Icons.Outlined.Notifications,
                            title = "Notifications & Alerts",
                            subtitle = if (unreadNotifications > 0) "$unreadNotifications unread updates" else "Order status & city updates",
                            onClick = {
                                if (isLoggedIn) onNavigateToNotifications?.invoke()
                                else onRequireLogin()
                            },
                            testTag = "menu_item_notifications"
                        )
                        HorizontalDivider(Modifier.padding(start = 72.dp), color = OutlineSoft)
                        ProfileMenuItem(
                            icon = Icons.Outlined.LocationOn,
                            title = "Saved addresses",
                            subtitle = "Manage delivery addresses",
                            onClick = {
                                if (isLoggedIn) onNavigateToAddresses()
                                else onRequireLogin()
                            },
                            testTag = "menu_item_addresses"
                        )
                        HorizontalDivider(Modifier.padding(start = 72.dp), color = OutlineSoft)
                        ProfileMenuItem(
                            icon = Icons.Outlined.AccountBalanceWallet,
                            title = "Myzaar Wallet",
                            subtitle = walletBalance?.let { "Balance ${com.example.util.rupees(it)} · cashback & history" }
                                ?: "Cashback balance & history",
                            onClick = {
                                if (isLoggedIn) onNavigateToWallet()
                                else onRequireLogin()
                            },
                            testTag = "menu_item_wallet"
                        )
                        if (marketOn) {
                            HorizontalDivider(Modifier.padding(start = 72.dp), color = OutlineSoft)
                            ProfileMenuItem(
                                icon = Icons.Outlined.Storefront,
                                title = "Marketplace",
                                subtitle = "Houses for rent, jobs and more near you",
                                onClick = { onNavigateToMarket() },
                                testTag = "menu_item_marketplace"
                            )
                        }
                        HorizontalDivider(Modifier.padding(start = 72.dp), color = OutlineSoft)
                        ProfileMenuItem(
                            icon = Icons.Outlined.CardGiftcard,
                            title = "Refer and earn",
                            subtitle = "Share your code, earn wallet cash",
                            onClick = {
                                if (isLoggedIn) onNavigateToReferEarn()
                                else onRequireLogin()
                            },
                            testTag = "menu_item_refer"
                        )
                        HorizontalDivider(Modifier.padding(start = 72.dp), color = OutlineSoft)
                        ProfileMenuItem(
                            icon = Icons.Outlined.Work,
                            title = "Agent code",
                            subtitle = "Referred by a Myzaar Agent? Enter their code",
                            onClick = {
                                if (isLoggedIn) onNavigateToAgentCode()
                                else onRequireLogin()
                            },
                            testTag = "menu_item_agent_code"
                        )
                        HorizontalDivider(Modifier.padding(start = 72.dp), color = OutlineSoft)
                        ProfileMenuItem(
                            icon = Icons.Outlined.Star,
                            title = "My reviews",
                            subtitle = "Reviews you have submitted",
                            onClick = {
                                if (isLoggedIn) onNavigateToMyReviews()
                                else onRequireLogin()
                            },
                            testTag = "menu_item_reviews"
                        )
                        HorizontalDivider(Modifier.padding(start = 72.dp), color = OutlineSoft)
                        ProfileMenuItem(
                            icon = Icons.Outlined.HelpOutline,
                            title = "Help and support",
                            subtitle = "Call, WhatsApp or email us",
                            onClick = onNavigateToHelp,
                            testTag = "menu_item_help"
                        )
                        HorizontalDivider(color = OutlineSoft)
                        ProfileMenuItem(
                            icon = Icons.Outlined.AutoAwesome,
                            title = "App tour",
                            subtitle = "See what is new in Myzaar",
                            onClick = { com.example.ui.components.AppTourState.replay() },
                            testTag = "menu_item_app_tour"
                        )
                    }
                }
            }

            if (isLoggedIn) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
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
                            .height(48.dp)
                            .testTag("logout_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = PastelCoral),
                        shape = RoundedCornerShape(50)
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
