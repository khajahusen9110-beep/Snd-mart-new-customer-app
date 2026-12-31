package com.example.ui.screens.market

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.MarketCategory
import com.example.data.repository.MarketListing
import com.example.ui.components.photoShade

// Cards used on the Marketplace home, the detail page ("More like this") and the map.

/** Where and what: "Gandhi Nagar · 0.8 km · House for rent". */
internal fun metaLine(l: MarketListing, withDistance: Boolean = true): String =
    listOfNotNull(l.locality?.takeIf { it.isNotBlank() }, l.distanceKm?.takeIf { withDistance }?.let { distanceText(it) }, l.categoryName.takeIf { it.isNotBlank() }).joinToString("  ·  ")

/** The main card in the list: big photo, price, title, place, seller and trust. */
@Composable
internal fun ListingCard(
    l: MarketListing, modifier: Modifier = Modifier, fav: Boolean = false, compared: Boolean? = null,
    onFav: (() -> Unit)? = null, onCompare: (() -> Unit)? = null, onClick: () -> Unit,
) {
    val temp = remember(l) { trustTemperature(l) }
    val src = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick, interactionSource = src, shape = MkShape.Lg, color = Mk.Surface, border = MkHairline,
        modifier = modifier.fillMaxWidth().pressScale(src, 0.985f),
    ) {
        Column {
            // the photo carries the words: price, what it is, where and how far
            Box(Modifier.fillMaxWidth().height(224.dp)) {
                ListingImage(l.coverUrl, l.title, categoryIcon(l.categoryName), Modifier.matchParentSize(), iconBias = -0.35f)
                Box(Modifier.matchParentSize().photoShade(0.2f))
                Row(Modifier.align(Alignment.TopStart).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (l.featured) MkTag("Featured", Tone.Gold, icon = Icons.Rounded.Star)
                    if (l.hasVideo) MkTag("Video", Tone.Dark, icon = Icons.Rounded.PlayArrow)
                    // how far from the buyer's phone (to the post's approximate point)
                    l.distanceKm?.let { DistanceTag(it) }
                }
                if (onFav != null) HeartButton(fav, onFav, Modifier.align(Alignment.TopEnd).padding(4.dp), light = true)
                Column(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 14.dp, bottom = 12.dp)) {
                    PriceText(l.price, l.period, style = MkType.PriceLg, color = Color.White, periodColor = Color(0xFFE9F3EC))
                    Text(l.title, style = MkType.Title, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(metaLine(l, withDistance = false), style = MkType.BodySm, color = Color(0xFFE9F3EC), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (l.needsConfirmation) Text("Seller has not confirmed lately. Ask before you go.", style = MkType.Caption, color = Mk.Warn, modifier = Modifier.padding(start = 16.dp, end = 14.dp, top = 8.dp))
            Row(Modifier.padding(start = 16.dp, end = if (onCompare != null) 4.dp else 14.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                SellerLine(l.sellerName, l.sellerVerified, l.rating, l.ratingCount, Modifier.weight(1f).padding(vertical = 10.dp))
                TrustTempChip(temp)
                if (onCompare != null && compared != null) CompareToggle(compared, onCompare)
            }
        }
    }
}

@Composable
private fun CompareToggle(on: Boolean, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Row(
        Modifier.clip(MkShape.Md).clickable(role = Role.Checkbox, onClickLabel = if (on) "Remove from compare" else "Add to compare") { haptics.tick(); onClick() }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (on) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, null, tint = if (on) Mk.Brand else Mk.Ink3, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (on) "Added to compare" else "Compare", style = MkType.Caption, color = if (on) Mk.Brand else Mk.Ink2)
    }
}

/** Smaller card for side-scrolling rows (top posts, more like this). */
@Composable
internal fun CompactListingCard(l: MarketListing, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Surface(onClick = onClick, interactionSource = src, shape = MkShape.Lg, color = Mk.Surface, border = MkHairline, modifier = modifier.width(212.dp).pressScale(src)) {
        Box(Modifier.fillMaxWidth().height(232.dp)) {
            ListingImage(l.coverUrl, l.title, categoryIcon(l.categoryName), Modifier.matchParentSize(), iconBias = -0.35f)
            Box(Modifier.matchParentSize().photoShade(0.25f))
            Column(Modifier.align(Alignment.TopStart).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (l.featured) MkTag("Featured", Tone.Gold, icon = Icons.Rounded.Star)
                if (l.sellerVerified) MkTag("Verified", Tone.Success, icon = Icons.Rounded.CheckCircle)
            }
            Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 14.dp, vertical = 12.dp)) {
                PriceText(l.price, l.period, color = Color.White, periodColor = Color(0xFFE9F3EC))
                Text(l.title, style = MkType.Label, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(metaLine(l, withDistance = true), style = MkType.Caption, color = Color(0xFFE9F3EC), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** One category to filter by: icon, name, how many live posts. Tap again to clear. */
@Composable
internal fun CategoryCard(cat: MarketCategory, title: String, sub: String, count: Long?, selected: Boolean, modifier: Modifier = Modifier, wide: Boolean = false, onClick: () -> Unit) {
    val motion = rememberMotionOn()
    val border by animateColorAsState(if (selected) Mk.Brand else Mk.Line, mkTween(motion, 160), label = "catBorder")
    val bg by animateColorAsState(if (selected) Mk.BrandSoft else Mk.Surface, mkTween(motion, 160), label = "catBg")
    val src = remember { MutableInteractionSource() }
    val icon: @Composable () -> Unit = {
        Box(Modifier.size(if (wide) 48.dp else 42.dp).clip(MkShape.Md).background(if (selected) Mk.Surface else Mk.BrandSoft), contentAlignment = Alignment.Center) {
            if (cat.imageUrl != null) ListingImage(cat.imageUrl, null, categoryIcon(cat.name, cat.kind), Modifier.matchParentSize())
            else Icon(categoryIcon(cat.name, cat.kind), null, tint = Mk.BrandDeep, modifier = Modifier.size(22.dp))
        }
    }
    // a category with no post yet still shows (a new city looks alive) and invites the first post
    val countText = when {
        count == null -> null
        count > 0 -> "$count ${if (count == 1L) "post" else "posts"}"
        else -> "Be the first to post"
    }
    Surface(
        onClick = onClick, interactionSource = src, shape = MkShape.Lg, color = bg,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, border), modifier = modifier.pressScale(src),
    ) {
        // only one category in the row: lay it out sideways so it does not look half empty
        if (wide) Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            icon()
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MkType.Title, color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sub, style = MkType.Caption, color = Mk.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (countText != null) Text(countText, style = MkType.Caption, color = Mk.Brand, modifier = Modifier.padding(horizontal = 8.dp))
            if (selected) Icon(Icons.Rounded.CheckCircle, "Selected", tint = Mk.Brand, modifier = Modifier.size(20.dp))
            else Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Mk.Ink3)
        }
        else Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                icon()
                Spacer(Modifier.weight(1f))
                if (selected) Icon(Icons.Rounded.CheckCircle, "Selected", tint = Mk.Brand, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MkType.Title, color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MkType.Caption, color = Mk.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (countText != null) Text(countText, style = MkType.Caption, color = Mk.Brand)
        }
    }
}

/** Round icon with a label under it (Saved, My offers, Map, Dashboard). */
@Composable
internal fun QuickAction(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Column(
        modifier.clip(MkShape.Md).clickable(interactionSource = src, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(52.dp).pressScale(src, 0.92f).clip(CircleShape).background(Mk.Surface).border(1.dp, Mk.Line, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = Mk.Ink, modifier = Modifier.size(24.dp)) }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MkType.Caption, color = Mk.Ink, maxLines = 1)
    }
}

/** Dark bar at the bottom while posts are picked for comparing. */
@Composable
internal fun CompareBar(count: Int, onClear: () -> Unit, onCompare: () -> Unit) {
    Surface(color = Mk.BrandDeep, shape = MkShape.Lg, shadowElevation = 10.dp, modifier = Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp).fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("$count selected", style = MkType.Label, color = Color.White)
                Text(if (count < 2) "Pick 1 more post to compare" else "You can compare up to 3", style = MkType.Caption, color = Color.White.copy(alpha = 0.7f))
            }
            TextButton(onClick = onClear) { Text("Clear", style = MkType.Label, color = Color.White.copy(alpha = 0.85f)) }
            Button(
                onClick = onCompare, enabled = count >= 2, shape = MkShape.Md,
                colors = ButtonDefaults.buttonColors(containerColor = Mk.Orange, contentColor = Mk.OnOrange, disabledContainerColor = Color.White.copy(alpha = 0.15f), disabledContentColor = Color.White.copy(alpha = 0.5f)),
            ) {
                Icon(Icons.Outlined.CompareArrows, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                Text("Compare ($count)", style = MkType.Label)
            }
        }
    }
}
