package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.MIN_REVIEWS_FOR_STARS
import com.example.data.model.StoreMenu
import com.example.data.model.StoreRatingSummary
import com.example.ui.theme.*

private val Brand = NaturalPrimary
private val Green = Color(0xFF1A9A49)

/** Big photo of the shop that runs up behind the clock, with the back button and the open / closed chip on it. */
@Composable
fun StoreHero(m: StoreMenu, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    com.example.ui.components.PhotoHero(m.bannerUrl ?: m.logoUrl, com.example.R.drawable.art_basket, 282.dp, Modifier.testTag("store_hero"), bottomShade = false) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            com.example.ui.components.RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = onBack, size = 44.dp)
            Spacer(Modifier.weight(1f))
            actions()
        }
        com.example.ui.components.PhotoChip(
            if (m.isOpen) "Open now" else "Closed now", Modifier.align(Alignment.BottomStart).padding(start = 18.dp, bottom = 36.dp),
            iconTint = if (m.isOpen) Green else Color(0xFFB3261E)
        )
        com.example.ui.components.SheetLip(Modifier.align(Alignment.BottomCenter))
    }
}

/** Shop name, tick, category, stars and address: the head of the cream sheet under the photo. */
@Composable
fun StoreInfoCard(m: StoreMenu, rating: StoreRatingSummary?) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(m.name, fontWeight = FontWeight.ExtraBold, fontSize = 27.sp, lineHeight = 35.sp, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (m.isVerified) {
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Filled.Verified, "Verified by Myzaar", tint = Brand, modifier = Modifier.size(23.dp).testTag("store_verified"))
            }
        }
        val stars = rating?.takeIf { it.count >= MIN_REVIEWS_FOR_STARS && it.avg != null }
        val line = listOfNotNull(m.categoryName, if (stars == null && rating != null) "New on Myzaar" else null, if (m.isVerified) "Checked by Myzaar" else null)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (stars != null) {
                Icon(Icons.Filled.Star, null, tint = Green, modifier = Modifier.size(18.dp))
                Text(" %.1f".format(stars.avg) + " (${stars.count} ratings)" + if (line.isNotEmpty()) "  ·  " else "", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = TextPrimary)
            }
            Text(line.joinToString("  ·  "), fontSize = 14.5.sp, lineHeight = 20.sp, color = TextSecondary, maxLines = 2)
        }
        if (m.address != null) Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Filled.LocationOn, null, tint = Brand, modifier = Modifier.size(17.dp).padding(top = 2.dp))
            Text(" ${m.address}", fontSize = 14.sp, lineHeight = 19.sp, color = TextSecondary)
        }
    }
}

/** Two or three facts in one soft green strip; a fact with no data is left out. */
@Composable
fun StoreInfoStrip(m: StoreMenu, deliveryFee: Double? = null) {
    val opens = if (m.isOpen) null else com.example.data.model.opensLabel(m.open)?.removePrefix("Opens ")?.removePrefix("Usually opens ")?.replaceFirstChar { it.uppercase() }
    com.example.ui.components.FactStrip(buildList {
        add(if (m.isOpen) "Open now" to "Taking orders" else (opens ?: "Later") to "Opens")
        if (m.prepMinutes != null) add("~${m.prepMinutes} min" to "Packs in")
        add((if (deliveryFee != null) "₹${if (deliveryFee % 1.0 == 0.0) "%.0f".format(deliveryFee) else "%.2f".format(deliveryFee)}" else "Available") to "Delivery")
    })
}

/** Category tiles with the photo of one of their products; "Recommended" first. */
@Composable
fun StoreCategoryTiles(m: StoreMenu, selected: String?, onSelect: (String?) -> Unit) {
    fun photo(catId: String) = m.products.firstOrNull { it.categoryId == catId && it.imageUrl != null }?.imageUrl
    val size = Modifier.size(width = 104.dp, height = 88.dp)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.padding(vertical = 8.dp).testTag("store_product_chips")) {
        item { com.example.ui.components.PhotoTile("Top Picks", m.products.firstOrNull { it.imageUrl != null }?.imageUrl, com.example.R.drawable.art_basket, { onSelect(null) }, size, selected = selected == null) }
        items(m.categories) { (id, name) -> com.example.ui.components.PhotoTile(name, photo(id), com.example.R.drawable.art_basket, { onSelect(id) }, size, selected = selected == id) }
    }
}

/** Sticky bottom bar: Checkout, once the cart has this shop's items. (No Call button: customers do not call shops; the shop number is not shown.) */
@Composable
fun StoreBottomBar(cartCount: Int, cartTotal: Double, note: String? = null, onCheckout: () -> Unit) {
    if (cartCount == 0) return
    Surface(
        shape = RoundedCornerShape(22.dp), color = NaturalPrimaryDark, contentColor = Color.White, shadowElevation = 10.dp, onClick = onCheckout,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp).testTag("store_checkout_bar")
    ) {
        Row(Modifier.heightIn(min = 62.dp).padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("$cartCount item${if (cartCount > 1) "s" else ""} · ${rupee(cartTotal)}", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, lineHeight = 22.sp, maxLines = 1)
                if (note != null) Text(note, color = Color(0xFFD3EBDC), fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1)
            }
            Box(Modifier.height(46.dp).clip(RoundedCornerShape(16.dp)).background(BrandOrange).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                Text("Checkout", color = InkOnOrange, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 1)
            }
        }
    }
}
