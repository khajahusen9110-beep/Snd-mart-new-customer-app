package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*

// The pieces that make every screen look like Myzaar: the name, the drawings, the floating bottom menu,
// round white buttons, the green rating pill and the screen title.

/** The name as drawn letters with the orange leaf. White on green, or green on white. */
@Composable
fun BrandWordmark(height: Dp, modifier: Modifier = Modifier, onGreen: Boolean = false) {
    Image(
        painterResource(if (onGreen) R.drawable.brand_wordmark_white else R.drawable.brand_wordmark_green), contentDescription = "Myzaar",
        contentScale = ContentScale.Fit, modifier = modifier.height(height).testTag("brand_logo"),
    )
}

/** One of the app's own drawings (food, shop, house...). They stand in wherever there is no photo. */
@Composable
fun Art(@DrawableRes id: Int, size: Dp, modifier: Modifier = Modifier) {
    Image(painterResource(id), contentDescription = null, modifier = modifier.size(size))
}

/** The drawing that fits a dish, product or category name; a plain meal plate when nothing fits. */
@DrawableRes
fun artForFood(name: String?): Int {
    val n = name.orEmpty().lowercase()
    fun has(vararg w: String) = w.any { it in n }
    return when {
        has("biryani", "biriyani", "pulao", "fried rice", "ಬಿರಿಯಾನಿ", "chicken", "mutton") -> R.drawable.art_biryani
        has("dosa", "idli", "idly", "vada", "uttap", "ದೋಸೆ", "ಇಡ್ಲಿ", "breakfast", "tiffin") -> R.drawable.art_dosa
        has("chapati", "roti", "rotti", "paratha", "parota", "naan", "kulcha", "ಚಪಾತಿ", "ರೊಟ್ಟಿ") -> R.drawable.art_chapati
        has("tomato", "ಟೊಮ") -> R.drawable.art_tomato
        has("banana", "fruit", "ಬಾಳೆ", "ಹಣ್ಣು") -> R.drawable.art_banana
        has("milk", "curd", "dairy", "paneer", "ಹಾಲು", "ಮೊಸರು") -> R.drawable.art_milk
        has("vegetable", "sabzi", "leaf", "ತರಕಾರಿ") -> R.drawable.art_veg
        has("rice", "atta", "dal", "flour", "grain", "staple", "ಅಕ್ಕಿ") -> R.drawable.art_rice
        has("medic", "tablet", "syrup", "pharma") -> R.drawable.art_medicine
        has("soap", "shampoo", "deterg", "oil", "tooth", "brush", "clean", "salt", "sugar", "coffee", "biscuit", "snack", "powder", "bakery", "bread",
            "kirana", "grocer", "store", "shop", "mart", "ಅಂಗಡಿ", "ಕಿರಾಣಿ") -> R.drawable.art_basket
        else -> R.drawable.art_thali
    }
}

/** Soft tile colour that stays the same for the same name. */
fun pastelFor(name: String?): Color = listOf(PastelSage, PastelPeach, PastelMist, PastelMint)[Math.floorMod(name.orEmpty().hashCode(), 4)]

/** Round white button: back, search, bell. */
@Composable
fun RoundIconButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 44.dp, badge: Int = 0, tint: Color = TextPrimary, container: Color = Color.White) {
    Box(modifier.size(size)) {
        Box(
            Modifier.matchParentSize().clip(CircleShape).background(container).clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(size * 0.52f)) }
        AppBadgeCount(badge, Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-3).dp))
    }
}

/** Big screen title on the page colour, with a small line under it. */
@Composable
fun ScreenTitle(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    val onBand = LocalOnBand.current
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontSize = 23.sp, lineHeight = 28.sp, color = if (onBand) Color.White else TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!subtitle.isNullOrBlank()) Text(subtitle, fontSize = 12.5.sp, lineHeight = 17.sp, color = if (onBand) Color(0xFFD3EBDC) else TextMuted, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Green pill with a star. */
@Composable
fun RatingPill(rating: String, modifier: Modifier = Modifier) {
    Row(modifier.clip(RoundedCornerShape(50)).background(NaturalPrimary).padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Star, contentDescription = "Rating", tint = Color.White, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(3.dp))
        Text(rating, color = Color.White, fontSize = 12.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold)
    }
}

/** The full green screens (start, order placed) use the same band as every page top. */
fun Modifier.greenHeaderPattern(): Modifier = bandPattern()

/** Drawing, one line, one small line and maybe a button: for empty lists. */
@Composable
fun BrandEmpty(@DrawableRes art: Int, title: String, body: String?, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Column(modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth(0.86f).height(176.dp).clip(RoundedCornerShape(34.dp)).background(PastelMint), contentAlignment = Alignment.Center) { Art(art, 128.dp) }
        Spacer(Modifier.height(18.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, fontSize = 23.sp, lineHeight = 30.sp, color = TextPrimary, textAlign = TextAlign.Center)
        if (!body.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(body, fontSize = 15.sp, lineHeight = 21.sp, color = TextSecondary, textAlign = TextAlign.Center)
        }
        if (action != null) {
            Spacer(Modifier.height(18.dp))
            Button(onClick = onAction, shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = BrandOrange, contentColor = InkOnOrange), modifier = Modifier.heightIn(min = 56.dp), contentPadding = PaddingValues(horizontal = 30.dp)) {
                Text(action, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ bottom menu

class BrandTab(@DrawableRes val icon: Int, val label: String, val tag: String, val badge: Int = 0, val onClick: () -> Unit)

/**
 * White bar across the bottom. The middle tab (the cart) is a big orange button that rises above the bar;
 * the others are an icon with a small name, green when open.
 */
@Composable
fun BrandBottomBar(tabs: List<BrandTab>, selected: Int, modifier: Modifier = Modifier, raised: Int = tabs.size / 2) {
    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(top = 20.dp).shadow(14.dp).background(Color.White).windowInsetsPadding(WindowInsets.navigationBars).height(62.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { i, t ->
                val on = i == selected
                Column(
                    Modifier.weight(1f).fillMaxHeight().clickable(role = Role.Tab, onClick = t.onClick).semantics { this.selected = on }.testTag(t.tag),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
                ) {
                    if (i != raised) TabIcon(t, if (on) NaturalPrimary else Color(0xFF66736A), 23.dp)
                    Spacer(Modifier.height(4.dp))
                    Text(t.label, color = if (on || i == raised) (if (on) NaturalPrimary else TextPrimary) else Color(0xFF5F6C63), fontWeight = if (on || i == raised) FontWeight.ExtraBold else FontWeight.SemiBold, fontSize = 11.5.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false)
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
        tabs.getOrNull(raised)?.let { t ->
            Box(
                Modifier.align(Alignment.TopCenter).size(58.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(Color.White).padding(3.dp).clip(CircleShape).background(BrandOrange).clickable(onClick = t.onClick),
                contentAlignment = Alignment.Center,
            ) { TabIcon(t, InkOnOrange, 26.dp, badgeColor = NaturalPrimaryDark, badgeText = Color.White) }
        }
    }
}

@Composable
private fun TabIcon(t: BrandTab, tint: Color, size: Dp, badgeColor: Color = BrandOrange, badgeText: Color = InkOnOrange) {
    Box {
        Icon(painterResource(t.icon), contentDescription = null, tint = tint, modifier = Modifier.size(size))
        if (t.badge > 0) {
            val pop = remember { Animatable(1f) }
            LaunchedEffect(t.badge) { pop.snapTo(0.5f); pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 500f)) }
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = 9.dp, y = (-5).dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                    .clip(RoundedCornerShape(50)).background(badgeColor).defaultMinSize(minWidth = 17.dp, minHeight = 17.dp).padding(horizontal = 4.dp)
                    .semantics { contentDescription = "${t.badge} items in cart" },
                contentAlignment = Alignment.Center,
            ) { Text(if (t.badge > 99) "99+" else "${t.badge}", color = badgeText, fontSize = 10.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.ExtraBold) }
        }
    }
}
