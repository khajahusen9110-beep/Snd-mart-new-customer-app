package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.BrandWordmark
import com.example.ui.components.RoundIconButton
import com.example.ui.theme.*

// The top of the Food, Grocery and Stores screens: a cream header (back or menu, title with the city, bell, WhatsApp),
// round pills for the sections, a white pill search box and a section heading. Kept out of HomeScreen on purpose: that
// function is at the compiler's size limit.

/** Cream bar: round back or menu button · screen title with the city under it · bell with count · WhatsApp. */
@Composable
fun HomeBrandHeader(
    cityName: String?,
    unreadCount: Int,
    onMenu: () -> Unit,
    onCity: () -> Unit,
    onBell: () -> Unit,
    onWhatsApp: () -> Unit,
    /** The screen's name; without one the Myzaar name is shown. */
    title: String? = null,
    leading: (@Composable () -> Unit)? = null
) {
    Surface(color = BackgroundLight, contentColor = TextPrimary) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp).testTag("home_brand_header"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leading != null) leading() else RoundIconButton(Icons.Filled.Menu, "Menu", onMenu, Modifier.testTag("header_menu"))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                if (title != null) Text(title, style = MaterialTheme.typography.titleLarge, fontSize = 23.sp, lineHeight = 26.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp))
                else BrandWordmark(28.dp, Modifier.padding(start = 4.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onCity).padding(horizontal = 3.dp, vertical = 2.dp).testTag("header_city"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.LocationOn, contentDescription = null, tint = NaturalPrimary, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(2.dp))
                    Text(cityName ?: "Select city", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 16.sp, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Change city", tint = TextSecondary, modifier = Modifier.size(17.dp))
                }
            }
            Spacer(Modifier.width(8.dp))
            RoundIconButton(Icons.Outlined.Notifications, "Notifications", onBell, Modifier.testTag("header_bell"), badge = unreadCount)
            Spacer(Modifier.width(8.dp))
            RoundIconButton(Icons.Filled.Chat, "Chat with us on WhatsApp", onWhatsApp, Modifier.testTag("header_whatsapp"), tint = NaturalPrimary)
        }
    }
}

/** One round tab: icon, title and a small line; the chosen one is green. */
@Composable
private fun RowScope.ModeTab(icon: ImageVector, title: String, sub: String, selected: Boolean, enabled: Boolean = true, tag: String, compact: Boolean = false, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) NaturalPrimary else Color.White,
        contentColor = if (selected) Color.White else TextPrimary,
        modifier = Modifier.weight(1f).clip(RoundedCornerShape(50)).clickable(enabled = enabled, onClick = onClick).testTag(tag)
    ) {
        Row(Modifier.heightIn(min = 50.dp).padding(horizontal = if (compact) 6.dp else 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, tint = if (selected) Color.White else NaturalPrimary, modifier = Modifier.size(if (compact) 19.dp else 24.dp))
            Spacer(Modifier.width(if (compact) 4.dp else 8.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold, fontSize = if (compact) 13.sp else 15.sp, lineHeight = 18.sp, maxLines = 1)
                if (!compact || !enabled) Text(if (enabled) sub else "Coming soon", fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (selected) Color.White.copy(alpha = 0.88f) else TextMuted)
            }
        }
    }
}

/**
 * Grocery / Food tabs (and Quick Helper when the city has it). [groceryIsStores] true: the first tab is the Grocery (Stores) screen.
 * [first] is selected when [foodSelected] is false.
 */
@Composable
fun HomeModeTabs(
    foodSelected: Boolean,
    groceryTitle: String = "Grocery",
    grocerySub: String = "Daily Needs",
    groceryEnabled: Boolean = true,
    foodEnabled: Boolean = true,
    helperOn: Boolean = false,
    onGrocery: () -> Unit,
    onFood: () -> Unit,
    onHelper: () -> Unit = {},
    // Marketplace: third tab, shown only in cities where the City Admin turned it on
    marketCityId: String? = null,
    onMarket: (() -> Unit)? = null,
    // Online Deals: shown in every city once the team switches the Deals section on in City Admin
    onDeals: (() -> Unit)? = null
) {
    val marketOn = onMarket != null && rememberMarketEnabled(marketCityId)
    val dealsOn = onDeals != null && rememberDealsEnabled()
    val compact = listOf(marketOn, helperOn, dealsOn).count { it } >= 2
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp).testTag("home_mode_toggle"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ModeTab(Icons.Filled.ShoppingCart, groceryTitle, grocerySub, selected = !foodSelected, enabled = groceryEnabled, tag = "toggle_grocery", compact = compact, onClick = onGrocery)
        ModeTab(Icons.Filled.Restaurant, "Food", if (helperOn || marketOn) "Hot meals" else "Delicious Food", selected = foodSelected, enabled = foodEnabled, tag = "toggle_hotels", compact = compact, onClick = onFood)
        if (marketOn) ModeTab(Icons.Filled.Handshake, "Market", "Rent & Jobs", selected = false, tag = "toggle_market", compact = compact, onClick = { onMarket?.invoke() })
        if (helperOn) ModeTab(Icons.Filled.Handyman, "Helper", "Any request", selected = false, tag = "toggle_helper", compact = compact, onClick = onHelper)
        if (dealsOn) ModeTab(Icons.Filled.LocalOffer, "Deals", "Online sale", selected = false, tag = "toggle_deals", compact = compact, onClick = { onDeals?.invoke() })
    }
}

/** White pill search box with a filter button on the right (shown only when [onFilter] is given and nothing is typed). */
@Composable
fun HomePillSearch(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    filterActive: Boolean = false,
    onFilter: (() -> Unit)? = null,
    tag: String = "home_search_input",
    /** Mic button for voice search, shown while nothing is typed */
    onVoice: (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        placeholder = { Text(hint, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search", tint = NaturalPrimary) },
        trailingIcon = {
            when {
                value.isNotEmpty() -> IconButton(onClick = { onChange("") }) { Icon(Icons.Filled.Clear, contentDescription = "Clear search", tint = TextMuted) }
                onVoice != null -> RoundIconButton(Icons.Filled.Mic, "Search by voice", onVoice, Modifier.padding(end = 6.dp).testTag("voice_search"), size = 42.dp, tint = Color.White, container = BrandOrange)
                onFilter != null -> IconButton(onClick = onFilter) { Icon(Icons.Filled.Tune, contentDescription = "Filters", tint = if (filterActive) NaturalPrimary else TextPrimary) }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
            focusedBorderColor = NaturalPrimary, unfocusedBorderColor = Color.Transparent
        ),
        modifier = modifier.fillMaxWidth().testTag(tag)
    )
}

/** Section heading with a "See all" link. */
@Composable
fun HomeSectionHeader(title: String, action: String? = "See all", onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = TextPrimary, modifier = Modifier.weight(1f))
        if (action != null) Text(action, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = NaturalPrimary, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onAction).padding(4.dp).testTag("section_see_all"))
    }
}

/** The menu that opens from the header: a list of rows. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeMenuSheet(items: List<Pair<String, () -> Unit>>, onDismiss: () -> Unit) {
    ModalBottomSheet(modifier = com.example.ui.components.globalTapFeedbackModifier, onDismissRequest = onDismiss, containerColor = com.example.ui.theme.BackgroundLight) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp).testTag("home_menu_sheet")) {
            items.forEach { (label, action) ->
                Text(
                    label, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = TextPrimary,
                    modifier = Modifier.fillMaxWidth().clickable { onDismiss(); action() }.padding(horizontal = 24.dp, vertical = 16.dp)
                )
                HorizontalDivider(color = Color(0xFFECE5D5))
            }
        }
    }
}

/** Opens the SND Mart WhatsApp chat. */
fun openSupportWhatsApp(context: android.content.Context) {
    runCatching {
        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://wa.me/${com.example.util.SupportConstants.BOT_WHATSAPP}?text=${android.net.Uri.encode("Hi SND Mart")}")))
    }
}

/** True once the team has switched the Online Deals section on (City Admin > Online Deals > Settings). */
@Composable
fun rememberDealsEnabled(): Boolean {
    val enabled by androidx.compose.runtime.produceState(initialValue = false) {
        value = com.example.data.repository.DealsRepository.enabled()
    }
    return enabled
}

/** True where the City Admin has turned Marketplace on. */
@Composable
fun rememberMarketEnabled(cityId: String?): Boolean {
    val enabled by androidx.compose.runtime.produceState(initialValue = false, cityId) {
        value = cityId != null && com.example.data.repository.MarketRepository.settings(cityId).getOrNull()?.enabled == true
    }
    return enabled
}
