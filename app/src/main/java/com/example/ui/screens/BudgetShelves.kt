package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.City
import com.example.data.model.FoodHomeMeta
import com.example.data.model.Vendor
import com.example.data.model.isEffectivelyOpenNow
import com.example.data.repository.SndmartRepository
import com.example.ui.components.ProductImage
import com.example.ui.theme.*
import com.example.util.deliveryEtaLabel
import com.example.util.distanceLabel
import com.example.util.haversineKm

/*
 * "Hotels for every budget": one themed shelf per price tier (Luxury, Medium, Low budget) with
 * a gradient banner, tagline, price band and count, then a sideways row of restaurant cards styled
 * for that tier. Tiers come from each hotel's effective_price_tier (its typical dish price against
 * the city's thresholds, or the City Admin's choice).
 */

/** Look of each tier's shelf. */
private class ShelfStyle(
    val tagline: String,
    val ribbon: String,
    val ribbonIcon: ImageVector,
    val cardBg: Color,
    val nameColor: Color,
    val metaColor: Color,
    val ribbonBg: Color,
    val ribbonFg: Color
)

private fun PriceTier.shelfStyle(): ShelfStyle = when (this) {
    PriceTier.LUXURY -> ShelfStyle(
        tagline = "Fine dining, delivered",
        ribbon = "Luxury",
        ribbonIcon = Icons.Filled.Diamond,
        cardBg = Color.White,
        nameColor = TextPrimary,
        metaColor = TextSecondary,
        ribbonBg = Color(0xFF17241C),
        ribbonFg = Color(0xFFFBE9B7)
    )
    PriceTier.MEDIUM -> ShelfStyle(
        tagline = "Everyday favourites",
        ribbon = "Popular",
        ribbonIcon = Icons.Filled.LocalFireDepartment,
        cardBg = Color.White,
        nameColor = TextPrimary,
        metaColor = TextSecondary,
        ribbonBg = Color(0xFFC2500F),
        ribbonFg = Color.White
    )
    PriceTier.LOW_BUDGET -> ShelfStyle(
        tagline = "Big taste, small bill",
        ribbon = "Value",
        ribbonIcon = Icons.Filled.Savings,
        cardBg = Color.White,
        nameColor = TextPrimary,
        metaColor = TextSecondary,
        ribbonBg = Color(0xFF177A48),
        ribbonFg = Color.White
    )
}

/** Hotels for each tier, loaded once per city while the food home shows them. */
@Composable
fun rememberBudgetShelves(repository: SndmartRepository, cityId: String?, active: Boolean): Map<PriceTier, List<Vendor>> {
    var shelves by remember(cityId) { mutableStateOf<Map<PriceTier, List<Vendor>>>(emptyMap()) }
    LaunchedEffect(cityId, active) {
        if (cityId == null || !active || shelves.isNotEmpty()) return@LaunchedEffect
        val loaded = mutableMapOf<PriceTier, List<Vendor>>()
        PriceTier.values().forEach { tier ->
            loaded[tier] = repository.getHotelsByTier(cityId, tier.key).getOrNull().orEmpty()
        }
        shelves = loaded
    }
    return shelves
}

/** Section heading plus the three shelves (tiers with no restaurants are left out). */
@Composable
fun BudgetShelves(
    shelves: Map<PriceTier, List<Vendor>>,
    meta: FoodHomeMeta?,
    city: City?,
    repository: SndmartRepository,
    listing: FoodListingState?,
    onSeeAll: (PriceTier) -> Unit,
    onOpen: (Vendor) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp).testTag("budget_shelves"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ListingSectionHeader("Hotels for every budget")
        PriceTier.values().forEach { tier ->
            val hotels = shelves[tier].orEmpty()
            if (hotels.isNotEmpty()) {
                BudgetShelf(
                    tier = tier,
                    hotels = hotels,
                    meta = meta,
                    city = city,
                    repository = repository,
                    listing = listing,
                    onSeeAll = { onSeeAll(tier) },
                    onOpen = onOpen
                )
            }
        }
    }
}

@Composable
fun BudgetShelf(
    tier: PriceTier,
    hotels: List<Vendor>,
    meta: FoodHomeMeta?,
    city: City?,
    repository: SndmartRepository,
    listing: FoodListingState?,
    onSeeAll: () -> Unit,
    onOpen: (Vendor) -> Unit
) {
    val style = tier.shelfStyle()
    val count = meta.countFor(tier) ?: hotels.size
    // Open restaurants first; the shelf shows up to 10.
    val shown = remember(hotels, city) { hotels.sortedBy { if (it.isEffectivelyOpenNow(city)) 0 else 1 }.take(10) }
    val tint = when (tier) { PriceTier.LUXURY -> com.example.ui.components.BlockTints.Lavender; PriceTier.MEDIUM -> com.example.ui.components.BlockTints.Peach; PriceTier.LOW_BUDGET -> com.example.ui.components.BlockTints.Mint }
    com.example.ui.components.Block(tint, Modifier.testTag("budget_shelf_${tier.key}"), padding = PaddingValues(vertical = 12.dp)) {
        ShelfBanner(tier = tier, tagline = style.tagline, band = tier.band(meta), count = count, onSeeAll = onSeeAll)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp)
        ) {
            items(shown, key = { "${tier.key}_${it.id}" }) { v ->
                val latLng = listing?.customerLatLng
                val vLat = v.latitude
                val vLng = v.longitude
                val km = listing?.distancesKm?.get(v.id)
                    ?: if (latLng != null && vLat != null && vLng != null && !(vLat == 0.0 && vLng == 0.0)) {
                        haversineKm(latLng.first, latLng.second, vLat, vLng).takeIf { it <= 50.0 }
                    } else null
                TierHotelCard(
                    tier = tier,
                    style = style,
                    vendor = v,
                    isOpen = v.isEffectivelyOpenNow(city),
                    knownRating = listing?.ratings?.get(v.id),
                    distanceKm = km,
                    repository = repository,
                    onClick = { onOpen(v) }
                )
            }
            if (count > shown.size || hotels.size > shown.size) {
                item(key = "${tier.key}_see_all") {
                    SeeAllTile(tier = tier, count = count, onClick = onSeeAll)
                }
            }
        }
    }
}

/** Names the budget and opens the full list. */
@Composable
private fun ShelfBanner(tier: PriceTier, tagline: String, band: String, count: Int, onSeeAll: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onSeeAll), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(tier.start, tier.end))), contentAlignment = Alignment.Center) {
            Icon(tier.icon, contentDescription = null, tint = tier.accent, modifier = Modifier.size(23.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(tier.label, color = TextPrimary, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(band.ifBlank { tagline }, color = TextMuted, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("See all $count", color = NaturalPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = NaturalPrimary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun TierHotelCard(
    tier: PriceTier,
    style: ShelfStyle,
    vendor: Vendor,
    isOpen: Boolean,
    knownRating: Pair<Double, Int>?,
    distanceKm: Double?,
    repository: SndmartRepository,
    onClick: () -> Unit
) {
    var rating by remember(vendor.id) { mutableStateOf(knownRating) }
    LaunchedEffect(vendor.id, knownRating) {
        rating = knownRating ?: repository.getVendorRatingSummary(vendor.id)
    }
    val meta = listOfNotNull(if (isOpen) deliveryEtaLabel(distanceKm) else null, distanceKm?.let { distanceLabel(it) })
        .ifEmpty { listOfNotNull(vendor.address?.takeIf { it.isNotBlank() }) }
    com.example.ui.components.PhotoDealCard(
        vendor.name, meta.joinToString("  ·  "), vendor.bannerUrl, onClick, Modifier.width(206.dp).testTag("tier_card_${vendor.id}"),
        tag = if (isOpen) style.ribbon else "Closed now", tagColor = style.ribbonBg, tagText = style.ribbonFg,
        rating = rating?.first?.takeIf { it > 0 }?.let { "%.1f".format(it) }, dimmed = !isOpen, height = 112.dp
    )
}

@Composable
private fun SeeAllTile(tier: PriceTier, count: Int, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(120.dp)
            .height(204.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(listOf(tier.start, tier.end)))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = tier.accent, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text("See all", color = tier.accent, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            Text("$count places", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        }
    }
}
