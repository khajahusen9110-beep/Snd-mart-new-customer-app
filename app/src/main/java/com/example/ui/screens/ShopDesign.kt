package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.screens.market.mkTween
import com.example.ui.screens.market.rememberMotionOn

// Look of the redesigned Food and Stores screens: SND MART purple, a warm amber accent, soft tinted shadows and
// rounded cards. Small building blocks only; the screens put them together. Motion follows the phone's
// "remove animations" setting.

internal object Sk {
    val Brand = Color(0xFF6236D9)
    val BrandDeep = Color(0xFF2A1470)
    val BrandMid = Color(0xFF4A22B8)
    val BrandSoft = Color(0xFFF1ECFF)
    val BrandLine = Color(0xFFE2D8FB)
    val Amber = Color(0xFFFFB020)
    val AmberSoft = Color(0xFFFFF4DC)
    val AmberInk = Color(0xFF8A5300)
    val Ink = Color(0xFF17161C)
    val Sub = Color(0xFF4A4853)
    val Muted = Color(0xFF86848F)
    val Line = Color(0xFFEBEAF0)
    val Page = Color(0xFFF5F5F8)
    val Open = Color(0xFF16A34A)
    val OpenSoft = Color(0xFFDCFCE7)
    val OpenInk = Color(0xFF166534)
    val Rose = Color(0xFFE11D48)
    val RoseSoft = Color(0xFFFFE4EA)
    val Veg = Color(0xFF15803D)
    val NonVeg = Color(0xFFB45309)
    val hero = Brush.linearGradient(listOf(Color(0xFF241063), Color(0xFF5B2FD0), Color(0xFF8B5CF6)))
    val cta = Brush.horizontalGradient(listOf(Color(0xFF5B2FD0), Color(0xFF7C4DFF)))
    val gold = Brush.horizontalGradient(listOf(Color(0xFFFFC94D), Color(0xFFFF9F1C)))
    val bar = Brush.verticalGradient(listOf(Color(0xFF7C4DFF), Color(0xFF5B2FD0)))
    val greyscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
}

/** Section heading with a purple accent bar, an optional line under it and an optional "See all →". */
@Composable
fun SkSectionTitle(title: String, modifier: Modifier = Modifier, sub: String? = null, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(if (sub != null) 34.dp else 20.dp).clip(RoundedCornerShape(2.dp)).background(Sk.bar))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Sk.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, fontSize = 12.5.sp, color = Sk.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (action != null) Text(
            "$action →", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Sk.Brand,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(horizontal = 6.dp, vertical = 8.dp)
        )
    }
}

/**
 * The purple greeting card at the top of Food and Stores: small line, big title, a sentence, live numbers in
 * glass pills and buttons. Two soft circles give it depth; nothing moves.
 */
@Composable
fun SkHero(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
    emoji: String? = null,
    stats: List<Pair<String, String>> = emptyList(),
    tag: String = "sk_hero",
    actions: @Composable RowScope.() -> Unit = {}
) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier.fillMaxWidth()
            .shadow(14.dp, shape, ambientColor = Sk.Brand, spotColor = Sk.Brand)
            .clip(shape)
            .background(Sk.hero)
            .drawBehind {
                drawCircle(Color.White.copy(alpha = 0.08f), radius = size.height * 0.85f, center = Offset(size.width * 0.98f, -size.height * 0.05f))
                drawCircle(Color.White.copy(alpha = 0.06f), radius = size.height * 0.5f, center = Offset(size.width * 0.74f, size.height * 1.08f))
            }
            .testTag(tag)
    ) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(eyebrow.uppercase(), color = Color(0xFFFFD79A), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp, maxLines = 1)
            Text(title, color = Color.White, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(end = if (emoji != null) 52.dp else 0.dp))
            if (sub != null) Text(sub, color = Color.White.copy(alpha = 0.86f), fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.padding(end = if (emoji != null) 40.dp else 0.dp))
            if (stats.isNotEmpty()) Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                stats.forEach { (value, label) ->
                    Column(
                        Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.14f))
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(value, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        Text(label, color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
        }
        if (emoji != null) Text(emoji, fontSize = 40.sp, modifier = Modifier.align(Alignment.TopEnd).padding(14.dp))
    }
}

/** Button on the purple hero: white (main) or glass (second). */
@Composable
fun SkHeroButton(label: String, icon: ImageVector?, onClick: () -> Unit, main: Boolean = true, tag: String? = null) {
    Surface(
        onClick = onClick, shape = RoundedCornerShape(999.dp),
        color = if (main) Color.White else Color.White.copy(alpha = 0.16f),
        border = if (main) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
        modifier = Modifier.heightIn(min = 40.dp).then(if (tag != null) Modifier.testTag(tag) else Modifier)
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (icon != null) Icon(icon, null, tint = if (main) Sk.Brand else Color.White, modifier = Modifier.size(17.dp))
            Text(label, color = if (main) Sk.Brand else Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1)
        }
    }
}

/** Filter chip: white with a lilac edge, purple when on (with a tick). */
@Composable
fun SkChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, tag: String? = null) {
    val motion = rememberMotionOn()
    val bg by animateColorAsState(if (selected) Sk.Brand else Color.White, mkTween(motion), label = "chipBg")
    Surface(
        onClick = onClick, shape = RoundedCornerShape(999.dp), color = bg,
        border = if (selected) null else BorderStroke(1.dp, Sk.BrandLine),
        shadowElevation = if (selected) 3.dp else 0.dp,
        modifier = modifier.heightIn(min = 36.dp).semantics { this.selected = selected }.then(if (tag != null) Modifier.testTag(tag) else Modifier)
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            val ic = if (selected) Icons.Filled.Check else icon
            if (ic != null) Icon(ic, null, tint = if (selected) Color.White else Sk.Brand, modifier = Modifier.size(16.dp))
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (selected) Color.White else Sk.Ink, maxLines = 1)
        }
    }
}

/** "Sort: Rating ▾" chip with a small menu of the choices. */
@Composable
fun <T> SkSortChip(current: T, options: List<T>, label: (T) -> String, onPick: (T) -> Unit, tag: String = "sk_sort") {
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { open = true }, shape = RoundedCornerShape(999.dp), color = Sk.BrandSoft, border = BorderStroke(1.dp, Sk.BrandLine),
            modifier = Modifier.heightIn(min = 36.dp).testTag(tag)
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.SwapVert, null, tint = Sk.Brand, modifier = Modifier.size(16.dp))
                Text(label(current), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Sk.BrandMid, maxLines = 1)
                Icon(Icons.Filled.KeyboardArrowDown, "Change order", tint = Sk.Brand, modifier = Modifier.size(16.dp))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                DropdownMenuItem(
                    text = { Text(label(o), fontWeight = if (o == current) FontWeight.ExtraBold else FontWeight.Medium, color = if (o == current) Sk.Brand else Sk.Ink) },
                    trailingIcon = if (o == current) ({ Icon(Icons.Filled.Check, null, tint = Sk.Brand) }) else null,
                    onClick = { open = false; onPick(o) }
                )
            }
        }
    }
}

/** A row of chips that scrolls sideways. */
@Composable
fun SkChipRow(modifier: Modifier = Modifier, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 6.dp), content = content)
}

/** Heart button on cards and headers. Pops a little when switched on (unless animations are off). */
@Composable
fun SkHeart(fav: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, size: Dp = 34.dp, tag: String = "fav_toggle") {
    val motion = rememberMotionOn()
    val scale = remember { Animatable(1f) }
    var seen by remember { mutableStateOf(fav) }
    LaunchedEffect(fav) {
        if (fav != seen) {
            seen = fav
            if (fav && motion) { scale.snapTo(0.72f); scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 700f)) }
        }
    }
    Box(
        modifier.size(size + 10.dp).clip(CircleShape)
            .clickable(onClick = onToggle)
            .semantics { role = Role.Button; contentDescription = if (fav) "Remove from favourites" else "Add to favourites" }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(size).shadow(4.dp, CircleShape).clip(CircleShape).background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null,
                tint = if (fav) Sk.Rose else Sk.Sub,
                modifier = Modifier.size(size * 0.56f).graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            )
        }
    }
}

/** "● Open now" (the dot breathes unless animations are off), amber when closing soon, dark when closed. */
@Composable
fun SkStatusPill(text: String, open: Boolean, warn: Boolean = false, modifier: Modifier = Modifier, onLight: Boolean = false) {
    val motion = rememberMotionOn()
    val dot = if (open && motion) {
        val t = rememberInfiniteTransition(label = "live")
        t.animateFloat(1f, 0.35f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "dot").value
    } else 1f
    val (bg, fg) = when {
        warn -> Sk.AmberSoft to Sk.AmberInk
        open -> (if (onLight) Sk.OpenSoft else Color.White) to Sk.OpenInk
        else -> Color(0xE6111014) to Color.White
    }
    Row(
        modifier.clip(RoundedCornerShape(999.dp)).background(bg).padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (open) {
            Box(Modifier.size(7.dp).graphicsLayer { alpha = dot }.clip(CircleShape).background(if (warn) Sk.Amber else Sk.Open))
            Spacer(Modifier.width(5.dp))
        }
        Text(text, color = fg, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

/** Small gold "★ FEATURED" tag. */
@Composable
fun SkGoldTag(text: String, modifier: Modifier = Modifier) {
    Text(
        text, color = Color(0xFF3B2300), fontSize = 10.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp, maxLines = 1,
        modifier = modifier.clip(RoundedCornerShape(999.dp)).background(Sk.gold).padding(horizontal = 9.dp, vertical = 4.dp)
    )
}

/** Purple rating pill: "4.3 ★". */
@Composable
fun SkRating(avg: Double, count: Int? = null, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(9.dp)).background(Sk.Brand).padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("%.1f".format(avg), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp)
        Spacer(Modifier.width(2.dp))
        Icon(Icons.Filled.Star, null, tint = Sk.Amber, modifier = Modifier.size(13.dp))
        if (count != null) Text(" ($count)", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
    }
}

/** Soft info chip: icon + text in lilac. */
@Composable
fun SkMeta(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, bg: Color = Sk.BrandSoft, fg: Color = Sk.BrandMid) {
    Row(
        modifier.clip(RoundedCornerShape(8.dp)).background(bg).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(13.dp)); Spacer(Modifier.width(4.dp)) }
        Text(text, color = fg, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Small card for the "Your favourites" / "Order again" rows: photo, a badge on it, name and one line. */
@Composable
fun SkMiniCard(
    title: String,
    sub: String?,
    imageUrl: String?,
    open: Boolean,
    fallback: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    tag: String? = null
) {
    Column(
        modifier.width(136.dp).clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick).then(if (tag != null) Modifier.testTag(tag) else Modifier)
    ) {
        Box(
            Modifier.fillMaxWidth().height(92.dp).shadow(6.dp, RoundedCornerShape(18.dp), ambientColor = Sk.Brand, spotColor = Sk.Brand)
                .clip(RoundedCornerShape(18.dp)).background(Sk.BrandSoft),
            contentAlignment = Alignment.Center
        ) {
            if (imageUrl != null) AsyncImage(imageUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(), colorFilter = if (open) null else Sk.greyscale)
            else Icon(fallback, null, tint = Sk.Brand, modifier = Modifier.size(34.dp))
            if (imageUrl != null || badge != null) Box(
                Modifier.fillMaxWidth().height(40.dp).align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, if (imageUrl != null) Color(0x8C000000) else Sk.Brand.copy(alpha = 0.75f))))
            )
            if (badge != null) Text(
                badge, color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1,
                modifier = Modifier.align(Alignment.BottomStart).padding(7.dp)
            )
            if (!open) Text(
                "Closed", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.align(Alignment.TopStart).padding(7.dp).clip(RoundedCornerShape(999.dp)).background(Color(0xCC111014)).padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = Sk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 2.dp))
        if (sub != null) Text(sub, fontSize = 11.5.sp, color = Sk.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 2.dp))
    }
}

/** Friendly empty state with an optional button. */
@Composable
fun SkEmpty(emoji: String, title: String, text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}, tag: String? = null) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White).padding(horizontal = 20.dp, vertical = 22.dp)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(Sk.BrandSoft), contentAlignment = Alignment.Center) { Text(emoji, fontSize = 30.sp) }
        Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Sk.Ink, textAlign = TextAlign.Center)
        Text(text, fontSize = 13.sp, color = Sk.Muted, textAlign = TextAlign.Center)
        if (action != null) Surface(onClick = onAction, shape = RoundedCornerShape(999.dp), color = Sk.Brand, modifier = Modifier.padding(top = 6.dp).heightIn(min = 40.dp)) {
            Text(action, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
        }
    }
}

/** Full-width purple gradient button. */
@Composable
fun SkCta(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, trailing: ImageVector? = null, tag: String? = null) {
    Box(
        modifier.fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(16.dp))
            .background(if (enabled) Sk.cta else Brush.horizontalGradient(listOf(Color(0xFF9CA3AF), Color(0xFF9CA3AF))))
            .clickable(onClick = onClick)
            .semantics { role = Role.Button }
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            if (trailing != null) Icon(trailing, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

/** Veg / non-veg mark used on Indian menus: a square with a dot (green) or a triangle (brown). */
@Composable
fun SkVegMark(isVeg: Boolean, modifier: Modifier = Modifier, size: Dp = 14.dp) {
    val c = if (isVeg) Sk.Veg else Sk.NonVeg
    Box(
        modifier.size(size).clip(RoundedCornerShape(3.dp)).background(Color.White)
            .drawBehind {
                val s = this.size.minDimension
                drawRect(c, style = androidx.compose.ui.graphics.drawscope.Stroke(width = s * 0.12f))
                if (isVeg) drawCircle(c, radius = s * 0.24f)
                else {
                    val p = androidx.compose.ui.graphics.Path().apply {
                        moveTo(s * 0.5f, s * 0.24f); lineTo(s * 0.78f, s * 0.74f); lineTo(s * 0.22f, s * 0.74f); close()
                    }
                    drawPath(p, c)
                }
            }
            .semantics { contentDescription = if (isVeg) "Veg" else "Non-veg" }
    )
}
