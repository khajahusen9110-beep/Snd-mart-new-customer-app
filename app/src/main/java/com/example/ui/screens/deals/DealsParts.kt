package com.example.ui.screens.deals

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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.*

// =====================================================================================================================
// Online Deals design: Sndmart purple for the frame, one hot red for discounts, a soft colour per category.
// Most network offers have no product photo, so a card without a photo shows designed "deal art" (category colour,
// the discount in big type and the store's logo) instead of an empty grey box. Every Deals screen uses only this file.
// =====================================================================================================================

internal object Dl {
    val Brand = Color(0xFF6236D9)
    val BrandDeep = Color(0xFF3B1E9A)
    val BrandSoft = Color(0xFFEFE9FF)
    val Hot = Color(0xFFE11D48)
    val HotSoft = Color(0xFFFFE4E9)
    val Green = Color(0xFF15803D)
    val GreenSoft = Color(0xFFDCFCE7)
    val Amber = Color(0xFFB45309)
    val AmberSoft = Color(0xFFFEF3C7)
    val Ink = Color(0xFF17161C)
    val Ink2 = Color(0xFF4A4853)
    val Muted = Color(0xFF86848F)
    val Line = Color(0xFFE9E6F2)
    val Page = Color(0xFFF7F6FB)
    val Card = Color.White
}

internal fun catColor(c: Long) = Color(c)

/** Our icon key (from aff_categories.icon) -> a Material icon. */
internal fun categoryIcon(key: String): ImageVector = when (key) {
    "phone" -> Icons.Filled.PhoneAndroid
    "tv" -> Icons.Filled.Tv
    "shirt" -> Icons.Filled.Checkroom
    "dress" -> Icons.Filled.Woman
    "shoe" -> Icons.AutoMirrored.Filled.DirectionsRun
    "watch" -> Icons.Filled.Watch
    "beauty" -> Icons.Filled.Face
    "home" -> Icons.Filled.Chair
    "basket" -> Icons.Filled.ShoppingBasket
    "baby" -> Icons.Filled.ChildCare
    "health" -> Icons.Filled.FitnessCenter
    "book" -> Icons.AutoMirrored.Filled.MenuBook
    "plane" -> Icons.Filled.Flight
    else -> Icons.Filled.LocalOffer
}

/** Category colour for a deal card, from the home's category list (purple when unknown). */
internal fun colorFor(categoryId: String, categories: List<DealCategory>): Color =
    categories.firstOrNull { it.id == categoryId }?.let { catColor(it.color) } ?: DEFAULT_CAT_COLORS[categoryId] ?: Dl.Brand

internal val DEFAULT_CAT_COLORS = mapOf(
    "mobiles" to Color(0xFF2563EB), "electronics" to Color(0xFF0891B2), "fashion_men" to Color(0xFF1D4ED8), "fashion_women" to Color(0xFFDB2777),
    "footwear" to Color(0xFFB45309), "watches" to Color(0xFF7C3AED), "beauty" to Color(0xFFE11D48), "home_kitchen" to Color(0xFF059669),
    "grocery" to Color(0xFF16A34A), "kids" to Color(0xFFF59E0B), "health" to Color(0xFFDC2626), "books" to Color(0xFF4F46E5),
    "travel" to Color(0xFF0EA5E9), "other" to Color(0xFF64748B),
)

// ------------------------------------------------------------------------------------------------ small pieces

@Composable
internal fun StoreLogo(name: String, logo: String?, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(CircleShape).background(Color.White).border(1.dp, Dl.Line, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (logo != null) AsyncImage(model = logo, contentDescription = name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(size / 8))
        else Text(name.take(1).uppercase(), fontWeight = FontWeight.Black, color = Dl.BrandDeep, fontSize = (size.value * 0.42f).sp)
    }
}

@Composable
internal fun OffBadge(percent: Int?, modifier: Modifier = Modifier, big: Boolean = false) {
    if (percent == null) return
    Box(modifier.clip(RoundedCornerShape(6.dp)).background(Dl.Hot).padding(horizontal = if (big) 8.dp else 6.dp, vertical = if (big) 4.dp else 2.dp)) {
        Text("$percent% OFF", color = Color.White, fontWeight = FontWeight.Black, fontSize = if (big) 13.sp else 10.sp, letterSpacing = 0.3.sp)
    }
}

@Composable
internal fun EndsChip(endsOn: String?, modifier: Modifier = Modifier) {
    val label = DealText.endsLabel(endsOn) ?: return
    Row(
        modifier.clip(RoundedCornerShape(6.dp)).background(Dl.AmberSoft).padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Schedule, null, tint = Dl.Amber, modifier = Modifier.size(11.dp))
        Spacer(Modifier.width(3.dp))
        Text(label, color = Dl.Amber, fontWeight = FontWeight.Bold, fontSize = 10.sp)
    }
}

@Composable
internal fun PriceLine(d: DealCard, big: Boolean = false) {
    val now = DealText.rupees(d.dealPrice) ?: return
    Row(verticalAlignment = Alignment.Bottom) {
        Text(now, fontWeight = FontWeight.Black, fontSize = if (big) 24.sp else 15.sp, color = Dl.Ink)
        val was = DealText.rupees(d.originalPrice)
        if (was != null && (d.originalPrice ?: 0.0) > (d.dealPrice ?: 0.0)) {
            Spacer(Modifier.width(6.dp))
            Text(was, fontSize = if (big) 15.sp else 11.sp, color = Dl.Muted, textDecoration = TextDecoration.LineThrough, modifier = Modifier.padding(bottom = if (big) 3.dp else 1.dp))
        }
    }
}

@Composable
internal fun CouponTag(code: String?, modifier: Modifier = Modifier) {
    if (code == null) return
    Row(
        modifier.clip(RoundedCornerShape(6.dp)).background(Dl.GreenSoft).dashedBorder(Dl.Green, 6.dp).padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.ConfirmationNumber, null, tint = Dl.Green, modifier = Modifier.size(11.dp))
        Spacer(Modifier.width(3.dp))
        Text(code, color = Dl.Green, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

internal fun Modifier.dashedBorder(color: Color, radius: Dp): Modifier = drawBehind {
    drawRoundRect(color = color, style = Stroke(width = 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))), cornerRadius = CornerRadius(radius.toPx()))
}

/** The picture area of a card: the product photo when there is one, else designed deal art. */
@Composable
internal fun DealArt(d: DealCard, color: Color, modifier: Modifier = Modifier, headlineSize: Int = 22) {
    Box(modifier.clip(RoundedCornerShape(12.dp))) {
        val scene = d.scenePhoto
        if (d.imageUrl != null) {
            Box(Modifier.fillMaxSize().background(Color.White))
            AsyncImage(model = d.imageUrl, contentDescription = d.title, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(8.dp))
        } else if (scene != null) {
            // store cover or category photo, full-bleed, with the discount on a shade of the category colour
            Box(Modifier.fillMaxSize().background(color))
            AsyncImage(model = dealPhotoSized(scene, if (headlineSize > 30) 900 else 480), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.04f), 0.5f to color.deep(0.55f), 1f to color.deep(0.92f))))
            Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(DealText.headline(d), color = Color.White, fontWeight = FontWeight.Black, fontSize = headlineSize.sp, lineHeight = (headlineSize + 2).sp, maxLines = 1)
                Text(if (d.isCoupon) "with coupon" else "on ${d.storeName}", color = Color.White.copy(alpha = 0.92f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.78f).compositeDark()))))
            // soft rings for depth
            Box(Modifier.size(120.dp).align(Alignment.BottomEnd).offset(30.dp, 30.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f)))
            Box(Modifier.size(70.dp).align(Alignment.TopEnd).offset(18.dp, (-18).dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)))
            Column(Modifier.align(Alignment.CenterStart).padding(horizontal = 12.dp)) {
                Text(DealText.headline(d), color = Color.White, fontWeight = FontWeight.Black, fontSize = headlineSize.sp, lineHeight = (headlineSize + 2).sp, maxLines = 1)
                Text(if (d.isCoupon) "with coupon" else "on ${d.storeName}", color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
        StoreLogo(d.storeName, d.storeLogo, 26.dp, Modifier.align(Alignment.TopStart).padding(6.dp))
    }
}

private fun Color.compositeDark(): Color = Color(red * 0.72f, green * 0.72f, blue * 0.72f, 1f)

/** The colour darkened a lot, at some opacity: the shade laid over a photo so white text stays readable. */
private fun Color.deep(alpha: Float): Color = Color(red * 0.45f, green * 0.45f, blue * 0.45f, alpha)

// ------------------------------------------------------------------------------------------------ cards

/** Shelf card (fixed width, in a horizontal row). */
@Composable
internal fun DealTile(d: DealCard, color: Color, onOpen: (DealCard) -> Unit, modifier: Modifier = Modifier, width: Dp = 158.dp) {
    Surface(
        shape = RoundedCornerShape(16.dp), color = Dl.Card, border = BorderStroke(1.dp, Dl.Line),
        modifier = modifier.width(width).clip(RoundedCornerShape(16.dp)).clickable { onOpen(d) }.testTag("deal_tile_${d.id}")
    ) {
        Column(Modifier.padding(8.dp)) {
            Box {
                DealArt(d, color, Modifier.fillMaxWidth().height(110.dp), headlineSize = 20)
                if (d.imageUrl != null) OffBadge(d.percentOff, Modifier.align(Alignment.BottomStart).padding(6.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(d.storeName, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Dl.Muted, maxLines = 1)
            Text(d.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Dl.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp, modifier = Modifier.heightIn(min = 32.dp))
            // price and tag rows always keep their space, so cards in one row are the same height
            Spacer(Modifier.height(4.dp))
            Box(Modifier.heightIn(min = 22.dp), contentAlignment = Alignment.CenterStart) { PriceLine(d) }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.heightIn(min = 20.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) { CouponTag(d.couponCode); if (d.couponCode == null) EndsChip(d.endsOn) }
        }
    }
}

/** Grid card (half the screen width) for category lists and search results. */
@Composable
internal fun DealGridCard(d: DealCard, color: Color, onOpen: (DealCard) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp), color = Dl.Card, border = BorderStroke(1.dp, Dl.Line),
        modifier = modifier.clip(RoundedCornerShape(16.dp)).clickable { onOpen(d) }.testTag("deal_card_${d.id}")
    ) {
        Column(Modifier.padding(8.dp)) {
            Box {
                DealArt(d, color, Modifier.fillMaxWidth().aspectRatio(1.25f), headlineSize = 22)
                if (d.imageUrl != null) OffBadge(d.percentOff, Modifier.align(Alignment.BottomStart).padding(6.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(d.storeName, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Dl.Muted, maxLines = 1)
            Text(d.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Dl.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp, modifier = Modifier.heightIn(min = 32.dp))
            Spacer(Modifier.height(4.dp))
            Box(Modifier.heightIn(min = 22.dp), contentAlignment = Alignment.CenterStart) { PriceLine(d) }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.heightIn(min = 20.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) { CouponTag(d.couponCode); EndsChip(d.endsOn) }
        }
    }
}

/** Big card at the top of Deals home (featured deals). */
@Composable
internal fun FeaturedCard(d: DealCard, color: Color, onOpen: (DealCard) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.width(300.dp).height(150.dp).clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.7f).compositeDark())))
            .clickable { onOpen(d) }.testTag("featured_${d.id}")
    ) {
        val scene = d.scenePhoto
        if (scene != null) {
            AsyncImage(model = dealPhotoSized(scene, 900), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to color.deep(0.95f), 0.5f to color.deep(0.75f), 1f to Color.Black.copy(alpha = 0.08f))))
        } else {
            Box(Modifier.size(170.dp).align(Alignment.CenterEnd).offset(60.dp, 0.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)))
        }
        if (d.imageUrl != null) {
            AsyncImage(model = d.imageUrl, contentDescription = null, contentScale = ContentScale.Fit,
                modifier = Modifier.align(Alignment.CenterEnd).size(118.dp).padding(end = 10.dp).clip(RoundedCornerShape(14.dp)).background(Color.White).padding(6.dp))
        }
        Column(Modifier.fillMaxHeight().padding(14.dp).fillMaxWidth(if (d.imageUrl != null) 0.6f else 0.92f), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StoreLogo(d.storeName, d.storeLogo, 24.dp)
                Spacer(Modifier.width(6.dp))
                Text(d.storeName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
            }
            Column {
                Text(DealText.headline(d), color = Color.White, fontWeight = FontWeight.Black, fontSize = 26.sp, lineHeight = 28.sp, maxLines = 1)
                Text(d.title, color = Color.White.copy(alpha = 0.92f), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
            }
            Row(Modifier.clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 12.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Shop now", color = color.compositeDark(), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = color.compositeDark(), modifier = Modifier.size(13.dp))
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ rows & sections

@Composable
internal fun SectionHead(title: String, sub: String? = null, action: String? = "See all", onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Dl.Ink)
            if (sub != null) Text(sub, fontSize = 12.sp, color = Dl.Muted)
        }
        if (action != null) Text(
            "$action →", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Dl.Brand,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(6.dp)
        )
    }
}

/** "Shop by category": round coloured icons, four to a row. */
@Composable
internal fun CategoryGrid(categories: List<DealCategory>, onPick: (DealCategory) -> Unit) {
    Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        categories.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { c ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { onPick(c) }.padding(vertical = 4.dp).testTag("deal_cat_${c.id}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (c.imageUrl != null) {
                            Box(Modifier.size(62.dp).clip(RoundedCornerShape(20.dp)).background(catColor(c.color).copy(alpha = 0.13f))) {
                                AsyncImage(model = dealPhotoSized(c.imageUrl, 200), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                        } else {
                            Box(Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(catColor(c.color).copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                                Icon(categoryIcon(c.icon), null, tint = catColor(c.color), modifier = Modifier.size(27.dp))
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(c.name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Dl.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        Text("${c.count} deals", fontSize = 10.sp, color = Dl.Muted)
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
internal fun StoreRow(stores: List<DealStore>, onPick: (DealStore) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(stores, key = { it.id }) { s ->
            Column(Modifier.width(66.dp).clip(RoundedCornerShape(12.dp)).clickable { onPick(s) }.testTag("deal_store_${s.id}"), horizontalAlignment = Alignment.CenterHorizontally) {
                StoreLogo(s.name, s.logoUrl, 56.dp)
                Spacer(Modifier.height(4.dp))
                Text(s.name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Dl.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${s.count} offers", fontSize = 10.sp, color = Dl.Muted)
            }
        }
    }
}

@Composable
internal fun DealShelfRow(deals: List<DealCard>, categories: List<DealCategory>, onOpen: (DealCard) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(deals, key = { it.id }) { d -> DealTile(d, colorFor(d.categoryId, categories), onOpen) }
    }
}

/** The commission line Indian advertising rules ask for. */
@Composable
internal fun DisclosureNote(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Dl.BrandSoft).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(Icons.Outlined.Info, null, tint = Dl.BrandDeep, modifier = Modifier.size(16.dp).padding(top = 1.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 11.sp, color = Dl.BrandDeep, lineHeight = 15.sp)
    }
}

@Composable
internal fun FilterChipPill(label: String, on: Boolean, onClick: () -> Unit, icon: ImageVector? = null) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(if (on) Dl.Ink else Color.White).border(1.dp, if (on) Dl.Ink else Dl.Line, RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { Icon(icon, null, tint = if (on) Color.White else Dl.Ink2, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)) }
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else Dl.Ink2, maxLines = 1)
    }
}
