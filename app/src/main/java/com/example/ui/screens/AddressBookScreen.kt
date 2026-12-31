package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CustomerAddress
import com.example.data.repository.SndmartRepository
import com.example.data.session.UserSessionManager
import com.example.ui.components.AddressPickerDialog
import com.example.ui.components.ErrorCard
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddressBookScreen(
    repository: SndmartRepository,
    sessionManager: UserSessionManager,
    onBack: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val userId = sessionManager.userId.collectAsState().value
    val snackbarHostState = remember { SnackbarHostState() }

    var addresses by remember { mutableStateOf<List<CustomerAddress>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<CustomerAddress?>(null) }
    var showAddEdit by remember { mutableStateOf(false) }

    fun loadAddresses() {
        if (userId.isNullOrBlank()) {
            isLoading = false
            return
        }
        coroutineScope.launch {
            isLoading = true
            errorMessage = null
            val res = repository.getAddresses(userId)
            if (res.isSuccess) {
                val list = res.getOrNull() ?: emptyList()
                addresses = list
                sessionManager.setHasSavedAddress(list.isNotEmpty(), list.firstOrNull { it.isDefault }?.label ?: list.firstOrNull()?.label)
            } else errorMessage = res.exceptionOrNull()?.message
            isLoading = false
        }
    }

    LaunchedEffect(userId) { loadAddresses() }

    Scaffold(
        topBar = {
            com.example.ui.components.SheetTopBar(
                title = { com.example.ui.components.ScreenTitle("Saved addresses") },
                navigationIcon = {
                    com.example.ui.components.RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = onBack, modifier = Modifier.padding(start = 12.dp, end = 6.dp), size = 42.dp)
                },
                below = { com.example.ui.components.BandIntro(com.example.R.drawable.art_pin, "Where should we deliver?", if (addresses.isEmpty()) null else "${addresses.size} saved") },
                actions = {
                    IconButton(onClick = { editing = null; showAddEdit = true }, modifier = Modifier.testTag("add_address_button")) {
                        Icon(Icons.Default.Add, contentDescription = "Add Address")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = NaturalPrimary)
            } else if (errorMessage != null) {
                ErrorCard(message = errorMessage!!, onRetry = { loadAddresses() }, modifier = Modifier.align(Alignment.Center))
            } else if (addresses.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    com.example.ui.components.BrandEmpty(
                        com.example.R.drawable.art_home, "No saved addresses", "Detect your location via GPS to set exact doorstep delivery.",
                        action = "Use my location", onAction = { editing = null; showAddEdit = true }
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Swiggy-Style Quick Detect Location Top Card
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editing = null; showAddEdit = true }
                                .testTag("detect_my_location_card"),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = PastelSage),
                            border = androidx.compose.foundation.BorderStroke(1.dp, NaturalPrimary.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = NaturalPrimary,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        Icons.Default.MyLocation,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.padding(9.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Use my location",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = NaturalOnPrimaryContainer
                                    )
                                    Text(
                                        "Find this place with your phone",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                Icon(
                                    Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = NaturalPrimary
                                )
                            }
                        }
                    }

                    items(addresses, key = { it.id ?: it.addressLine }) { addr ->
                        AddressCard(
                            address = addr,
                            onSetDefault = {
                                coroutineScope.launch {
                                    val res = repository.setDefaultAddress(userId ?: "", addr.id ?: "")
                                    if (res.isSuccess) {
                                        snackbarHostState.showSnackbar("Default address updated")
                                        loadAddresses()
                                    } else {
                                        snackbarHostState.showSnackbar("Failed: ${res.exceptionOrNull()?.message}")
                                    }
                                }
                            },
                            onEdit = { editing = addr; showAddEdit = true },
                            onDelete = {
                                coroutineScope.launch {
                                    val res = repository.deleteAddress(addr.id ?: "")
                                    if (res.isSuccess) {
                                        snackbarHostState.showSnackbar("Address deleted")
                                        loadAddresses()
                                    } else {
                                        snackbarHostState.showSnackbar(res.exceptionOrNull()?.message ?: "Could not delete the address")
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAddEdit) {
        val userPhone = sessionManager.userPhone.collectAsState().value ?: ""
        val selectedCity = sessionManager.selectedCity.collectAsState().value
        AddressPickerDialog(
            repository = repository,
            userId = userId ?: "",
            existing = editing,
            defaultPhone = userPhone,
            cityCenter = selectedCity?.centerLat?.let { lat ->
                selectedCity.centerLng?.let { lng -> com.example.ui.components.map.GeoLatLng(lat, lng) }
            },
            onDismiss = { showAddEdit = false; editing = null },
            onSaved = {
                showAddEdit = false
                editing = null
                loadAddresses()
            }
        )
    }
}

@Composable
private fun AddressCard(
    address: CustomerAddress,
    onSetDefault: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = AppCardShape,
        colors = appCardColors(),
        elevation = appCardElevation(),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (address.isDefault) NaturalPrimary else com.example.ui.theme.OutlineSoft
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(50.dp).background(if (address.isDefault) NaturalPrimary else NaturalPrimaryContainer, RoundedCornerShape(17.dp)), contentAlignment = Alignment.Center) {
                        val l = address.label.lowercase()
                        Icon(if ("home" in l) Icons.Default.Home else if ("work" in l || "office" in l) Icons.Default.Work else Icons.Default.LocationOn, contentDescription = null, tint = if (address.isDefault) Color.White else NaturalPrimary, modifier = Modifier.size(27.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(address.label, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                }
                if (address.isDefault) {
                    Surface(shape = RoundedCornerShape(12.dp), color = PastelSage) {
                        Text(
                            "Default",
                            color = DarkGreenText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(address.recipientName.ifBlank { "Recipient" }, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            if (address.phone.isNotBlank()) {
                Text(address.phone, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Text(address.addressLine, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            if (!address.landmark.isNullOrBlank()) {
                Text("Landmark: ${address.landmark}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
            if (address.lat != null && address.lng != null && address.lat != 0.0) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PinDrop, contentDescription = null, tint = NaturalPrimary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "Map Pin: %.4f, %.4f".format(address.lat, address.lng),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!address.isDefault) {
                    OutlinedButton(onClick = onSetDefault, shape = RoundedCornerShape(50), modifier = Modifier.testTag("set_default_button")) {
                        Text("Make default", fontSize = 12.sp)
                    }
                }
                OutlinedButton(onClick = onEdit, shape = RoundedCornerShape(50), modifier = Modifier.testTag("edit_address_button")) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit on map", fontSize = 12.sp)
                }
                OutlinedButton(onClick = onDelete, shape = RoundedCornerShape(50), colors = ButtonDefaults.outlinedButtonColors(contentColor = NaturalBadgeRed), modifier = Modifier.testTag("delete_address_button")) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Delete", fontSize = 12.sp)
                }
            }
        }
    }
}
