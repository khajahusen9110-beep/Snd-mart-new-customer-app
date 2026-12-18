package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.MIN_REVIEWS_FOR_STARS
import com.example.data.model.StoreCardInfo
import com.example.data.model.StoreListItem
import com.example.data.model.StoreProductHit
import com.example.ui.theme.*

// Small pieces shared by the Stores screens (same look as the website's Stores).

internal fun rupee(n: Double): String = "₹" + if (n % 1.0 == 0.0) n.toLong().toString() else "%.2f".format(n)
internal fun kmLabel(km: Double?): String = when {
    km == null -> ""
    km < 1.0 -> "${(km * 1000).toInt()} m"
    else -> "%.1f km".format(km)
}

@Composable
internal fun StoreBadge(text: String, bg: Color, fg: Color) {
    Text(
        text, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = fg,
        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(bg).padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@Composable
internal fun StorePhoto(url: String?, size: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size.dp).clip(RoundedCornerShape(14.dp)).background(NaturalPrimaryContainer),
        contentAlignment = Alignment.Center
    ) {
        if (url != null) AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(Icons.Filled.Storefront, contentDescription = null, tint = NaturalPrimary)
    }
}

/**
 * A shop as a big banner card: wide photo with the open / closed state, a heart, the distance and the rating
 * (or "New") on it, then logo, name, category, free-delivery note, "You ordered here" and a purple "View store"
 * button. Open shops have a soft purple glow; closed ones are grey. Every badge comes from real data.
 */
@Composable
fun StoreCard(
    s: StoreListItem,
    info: StoreCardInfo? = null,
    isFav: Boolean = false,
    onToggleFav: (() -> Unit)? = null,
    orderedCount: Int = 0,
    onClick: () -> Unit
) {
    val rating = info.shownRating()
    val isNew = info != null && rating == null
    val free = info?.freeDelivery == true
    val fresh = s.categoryName.contains("vegetable", true) || s.categoryName.contains("fruit", true) || s.categoryName.contains("dairy", true)
    val shape = RoundedCornerShape(24.dp)
    Surface(
        shape = shape, color = Color.White,
        border = BorderStroke(1.dp, if (s.isOpen) Sk.BrandLine else OutlineSoft),
        modifier = Modifier.fillMaxWidth()
            .shadow(if (s.isOpen) 12.dp else 2.dp, shape, ambientColor = Sk.Brand, spotColor = Sk.Brand)
            .clip(shape).clickable(onClick = onClick).testTag("store_card")
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(168.dp).background(Brush.linearGradient(listOf(Color(0xFFF1ECFF), Color(0xFFE2D8FB))))) {
                if (s.bannerUrl != null) AsyncImage(
                    model = s.bannerUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                    colorFilter = if (s.isOpen) null else Sk.greyscale
                ) else Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Storefront, contentDescription = null, tint = Sk.Brand.copy(alpha = if (s.isOpen) 1f else 0.45f), modifier = Modifier.size(52.dp))
                    Text(s.categoryName, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Sk.BrandMid.copy(alpha = 0.7f), maxLines = 1)
                }
                // soft shade top and bottom so the chips stay readable on any photo
                if (s.bannerUrl != null) {
                    Box(Modifier.fillMaxWidth().height(60.dp).background(Brush.verticalGradient(listOf(Color(0x59000000), Color.Transparent))))
                    Box(Modifier.fillMaxWidth().height(64.dp).align(Alignment.BottomCenter).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x8C000000)))))
                }
                Row(Modifier.align(Alignment.TopStart).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SkStatusPill(if (s.isOpen) "Open now" else "Closed now", open = s.isOpen)
                    if (info?.popular == true) SkGoldTag("★ POPULAR")
                    else if (fresh) StoreBadge("🌿 Fresh", Color(0xFFE8F7EE), Color(0xFF166534))
                }
                if (onToggleFav != null) SkHeart(isFav, onToggleFav, Modifier.align(Alignment.TopEnd).padding(2.dp), tag = "store_fav_${s.storeId}")
                Row(Modifier.align(Alignment.BottomStart).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val dist = s.distanceKm?.let { kmLabel(it) }
                    when {
                        s.isNearest -> StoreBadge("📍 Nearest" + (dist?.let { " · $it" } ?: ""), Sk.AmberSoft, Sk.AmberInk)
                        dist != null -> StoreBadge("📍 $dist", Color(0xE6FFFFFF), TextPrimary)
                    }
                }
                Row(Modifier.align(Alignment.BottomEnd).padding(10.dp)) {
                    if (rating != null) SkRating(rating, info!!.reviewCount)
                    else if (isNew) StoreBadge("✨ New", Color(0xFFEDE9FE), Color(0xFF5B21B6))
                }
            }
            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!info?.logoUrl.isNullOrBlank()) {
                        AsyncImage(model = info!!.logoUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(NaturalPrimaryContainer))
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(s.name, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Filled.Verified, contentDescription = "Verified shop", tint = Sk.Brand, modifier = Modifier.size(20.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.categoryName, fontSize = 13.sp, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (free) Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.TwoWheeler, contentDescription = null, tint = Sk.Brand, modifier = Modifier.size(16.dp))
                        Text(" Free delivery" + (info!!.freeOver?.let { " ₹${it.toInt()}+" } ?: ""), fontSize = 13.sp, color = Sk.Brand, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                if (orderedCount > 0) SkMeta("You ordered here $orderedCount×", Icons.Filled.Replay, bg = Sk.AmberSoft, fg = Sk.AmberInk)
                SkCta(if (s.isOpen) "View store" else "View store (closed)", onClick, Modifier.padding(top = 4.dp), enabled = s.isOpen, trailing = Icons.Filled.ChevronRight)
            }
        }
    }
}

/** The grey pill under the shop list: "Open shops first · nearest first · within 5 km". */
@Composable
fun StoresFootnote(text: String) {
    Surface(shape = RoundedCornerShape(16.dp), color = SurfaceVariantLight, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.AccessTime, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
        }
    }
}

/** One search hit: product, unit price (per kg / litre), shop and distance, and the price. */
@Composable
fun StoreProductRow(hit: StoreProductHit, onAdd: (() -> Unit)? = null, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp), color = SurfaceLight, border = BorderStroke(1.dp, OutlineSoft),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).testTag("store_product_hit")
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StorePhoto(hit.imageUrl, 56)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(hit.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val unitLine = listOfNotNull(hit.unit, hit.unitPrice?.let { "${rupee(it)}/${hit.unitLabel}" }).joinToString(" · ")
                if (unitLine.isNotBlank()) Text(unitLine, fontSize = 12.sp, color = TextMuted)
                Text(hit.storeName + if (hit.distanceKm != null) " · ${kmLabel(hit.distanceKm)}" else "", fontSize = 12.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!hit.isOpen) StoreBadge("Closed now", Color(0xFFFEE2E2), Color(0xFF991B1B))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(rupee(hit.price), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = TextPrimary)
                if (hit.mrp != null && hit.mrp > hit.price) Text(rupee(hit.mrp), fontSize = 11.sp, color = TextMuted, textDecoration = TextDecoration.LineThrough)
                if (onAdd != null && hit.isOpen) Surface(
                    onClick = onAdd, shape = RoundedCornerShape(10.dp), color = Color.White, border = BorderStroke(1.5.dp, Sk.Brand),
                    modifier = Modifier.padding(top = 4.dp).heightIn(min = 34.dp).testTag("store_search_add")
                ) { Text("ADD", fontWeight = FontWeight.Black, fontSize = 13.sp, color = Sk.Brand, letterSpacing = 0.5.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)) }
            }
        }
    }
}

/** Pill chips for the sort choice and the shop's product categories. */
@Composable
fun StoreChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(999.dp), color = if (selected) NaturalPrimary else SurfaceVariantLight,
        modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable(onClick = onClick)
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (selected) Color.White else TextSecondary, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
    }
}
