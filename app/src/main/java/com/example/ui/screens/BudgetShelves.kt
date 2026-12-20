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
 * "Restaurants for every budget": one themed shelf per price tier (Luxury, Medium, Low budget) with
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
    val cardBorder: Color,
    val nameColor: Color,
    val metaColor: Color,
    val ribbonBg: Color,
    val ribbonFg: Color
)

private fun PriceTier.shelfStyle(): ShelfStyle = when (this) {
    PriceTier.LUXURY -> ShelfStyle(
        tagline = "Fine dining, delivered",
        ribbon = "LUXE",
        ribbonIcon = Icons.Filled.Diamond,
        cardBg = Color(0xFF17120A),
        cardBorder = Color(0xFFB8913A),
        nameColor = Color(0xFFFFE7A3),
        metaColor = Color(0xFFD6C49A),
        ribbonBg = Color(0xFFFFD84D),
        ribbonFg = Color(0xFF241A04)
    )
    PriceTier.MEDIUM -> ShelfStyle(
        tagline = "Everyday favourites",
        ribbon = "POPULAR",
        ribbonIcon = Icons.Filled.LocalFireDepartment,
        cardBg = Color.White,
        cardBorder = Color(0xFFFBD5B5),
        nameColor = TextPrimary,
        metaColor = TextSecondary,
        ribbonBg = Color(0xFFF08A24),
        ribbonFg = Color.White
    )
    PriceTier.LOW_BUDGET -> ShelfStyle(
        tagline = "Big taste, small bill",
        ribbon = "VALUE",
        ribbonIcon = Icons.Filled.Savings,
        cardBg = Color.White,
        cardBorder = Color(0xFFBDE5C8),
        nameColor = TextPrimary,
        metaColor = TextSecondary,
        ribbonBg = Color(0xFF17713A),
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
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        ListingSectionHeader("Restaurants for every budget")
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
    Column(modifier = Modifier.fillMaxWidth().testTag("budget_shelf_${tier.key}")) {
        ShelfBanner(tier = tier, tagline = style.tagline, band = tier.band(meta), count = count, onSeeAll = onSeeAll)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 4.dp, end = 4.dp)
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

/** Gradient banner with a moving light sweep (stronger on Luxury). */
@Composable
private fun ShelfBanner(tier: PriceTier, tagline: String, band: String, count: Int, onSeeAll: () -> Unit) {
    val sweep = rememberInfiniteTransition(label = "shelf_sweep_${tier.key}")
    val x by sweep.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            tween(if (tier == PriceTier.LUXURY) 2600 else 3600, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "sweep_x"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(tier.start, tier.end)))
            .clickable(onClick = onSeeAll)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val cx = x * size.width
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        (if (tier == PriceTier.LUXURY) Color(0xFFFFE7A3) else Color.White).copy(alpha = if (tier == PriceTier.LUXURY) 0.28f else 0.16f),
                        Color.Transparent
                    ),
                    start = Offset(cx - 140f, 0f),
                    end = Offset(cx + 140f, size.height)
                )
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            Box(
                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(tier.icon, contentDescription = null, tint = tier.accent, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("RESTAURANTS", color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text(tier.label, color = tier.accent, fontSize = 19.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(tagline, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(band, color = Color.White.copy(alpha = 0.8f), fontSize = 11.5.sp, maxLines = 1)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (tier == PriceTier.LUXURY) Color(0xFFFFD84D) else Color.White)
                    .padding(start = 11.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
            ) {
                Text(
                    "See all $count",
                    color = if (tier == PriceTier.LUXURY) Color(0xFF241A04) else tier.end,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = if (tier == PriceTier.LUXURY) Color(0xFF241A04) else tier.end,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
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
    val grayscale = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
    Card(
        modifier = Modifier.width(236.dp).clickable(onClick = onClick).testTag("tier_card_${vendor.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = style.cardBg),
        border = BorderStroke(if (tier == PriceTier.LUXURY) 1.2.dp else 1.dp, style.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = if (tier == PriceTier.LUXURY) 6.dp else 2.dp)
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f)) {
                ProductImage(
                    url = vendor.bannerUrl,
                    contentDescription = vendor.name,
                    modifier = Modifier.fillMaxSize(),
                    colorFilter = if (isOpen) null else grayscale
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))))
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(style.ribbonBg)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Icon(style.ribbonIcon, contentDescription = null, tint = style.ribbonFg, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(style.ribbon, color = style.ribbonFg, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                }
                if (!isOpen) {
                    Text(
                        "CLOSED NOW",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF4B5563))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
                val r = rating?.first
                if (r != null && r > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color(0xFF1F7A3A))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("%.1f".format(r), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.width(2.dp))
                        Icon(Icons.Default.Star, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                    }
                }
            }
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    vendor.name,
                    color = style.nameColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOfNotNull(
                    if (isOpen) deliveryEtaLabel(distanceKm) else null,
                    distanceKm?.let { distanceLabel(it) }
                ).ifEmpty { listOfNotNull(vendor.address?.takeIf { it.isNotBlank() }) }
                if (meta.isNotEmpty()) {
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = style.metaColor, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(meta.joinToString("  •  "), color = style.metaColor, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun SeeAllTile(tier: PriceTier, count: Int, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(120.dp)
            .height(208.dp)
            .clip(RoundedCornerShape(18.dp))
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
