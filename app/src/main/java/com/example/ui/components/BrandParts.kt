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
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontSize = 23.sp, lineHeight = 27.sp, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!subtitle.isNullOrBlank()) Text(subtitle, fontSize = 12.5.sp, lineHeight = 16.sp, color = TextMuted, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

/** Two big soft circles, the pattern on every green header. */
fun Modifier.greenHeaderPattern(): Modifier = drawBehind {
    drawRect(NaturalPrimary)
    drawCircle(Color(0xFF1F8A53), radius = size.width * 0.27f, center = Offset(size.width * 0.93f, size.height * 0.22f))
    drawCircle(Color(0xFF1F8A53), radius = size.width * 0.13f, center = Offset(size.width * 0.05f, size.height * 0.96f))
}

/** Drawing, one line, one small line and maybe a button: for empty lists. */
@Composable
fun BrandEmpty(@DrawableRes art: Int, title: String, body: String?, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Column(modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(148.dp).clip(CircleShape).background(PastelMint), contentAlignment = Alignment.Center) { Art(art, 92.dp) }
        Spacer(Modifier.height(18.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, fontSize = 20.sp, color = TextPrimary, textAlign = TextAlign.Center)
        if (!body.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(body, fontSize = 14.sp, lineHeight = 20.sp, color = TextSecondary, textAlign = TextAlign.Center)
        }
        if (action != null) {
            Spacer(Modifier.height(18.dp))
            Button(onClick = onAction, shape = RoundedCornerShape(50), modifier = Modifier.heightIn(min = 50.dp), contentPadding = PaddingValues(horizontal = 26.dp)) {
                Text(action, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ bottom menu

class BrandTab(@DrawableRes val icon: Int, val label: String, val tag: String, val badge: Int = 0, val onClick: () -> Unit)

/** Dark floating pill at the bottom: the open tab is a green pill with its name, the others are an icon with a small name. */
@Composable
fun BrandBottomBar(tabs: List<BrandTab>, selected: Int, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().background(BackgroundLight).padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 10.dp)) {
        Row(
            Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(32.dp)).clip(RoundedCornerShape(32.dp)).background(InkGreen).padding(6.dp).height(52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { i, t ->
                val on = i == selected
                Box(
                    Modifier.weight(if (on) 1.55f else 1f).fillMaxHeight().clip(RoundedCornerShape(26.dp)).background(if (on) NaturalPrimary else Color.Transparent)
                        .clickable(role = Role.Tab, onClick = t.onClick).semantics { this.selected = on }.testTag(t.tag),
                    contentAlignment = Alignment.Center,
                ) {
                    if (on) Row(verticalAlignment = Alignment.CenterVertically) {
                        TabIcon(t, Color.White, 22.dp)
                        Spacer(Modifier.width(7.dp))
                        Text(t.label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, maxLines = 1, softWrap = false)
                    } else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        TabIcon(t, Color(0xFFDCE6DF), 21.dp)
                        Text(t.label, color = Color(0xFFC9D6CE), fontWeight = FontWeight.Medium, fontSize = 10.5.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIcon(t: BrandTab, tint: Color, size: Dp) {
    Box {
        Icon(painterResource(t.icon), contentDescription = null, tint = tint, modifier = Modifier.size(size))
        if (t.badge > 0) {
            val pop = remember { Animatable(1f) }
            LaunchedEffect(t.badge) { pop.snapTo(0.5f); pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 500f)) }
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = 9.dp, y = (-5).dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                    .clip(RoundedCornerShape(50)).background(BrandOrange).defaultMinSize(minWidth = 17.dp, minHeight = 17.dp).padding(horizontal = 4.dp)
                    .semantics { contentDescription = "${t.badge} items in cart" },
                contentAlignment = Alignment.Center,
            ) { Text(if (t.badge > 99) "99+" else "${t.badge}", color = InkOnOrange, fontSize = 10.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.ExtraBold) }
        }
    }
}
