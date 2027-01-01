package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.*

// The "big photo" layout every page is built from:
//   1. a dark green or photo top that runs into the phone's own status strip,
//   2. a cream sheet with round top corners that slides over it and holds the page,
//   3. cards with a clean photo and their words on a plain panel under it (see ShopBlocks.kt for the coloured blocks).
// No words and no shade go on a photo: shop and hotel photos have their own sign.

/** Dark green of the top band; the strip behind the clock has the same colour, so the two read as one. */
val BandGreen = Color(0xFF0E4F30)
private val BandGlow = Color(0xFF176340)
val SheetTop = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/** Text on the band is white. Titles look this up, so the same title works on the band and on the page. */
val LocalOnBand = compositionLocalOf { false }

fun Modifier.bandPattern(): Modifier = drawBehind {
    drawRect(BandGreen)
    // a soft glow that fades out before the top edge, so there is no hard line under the phone's status strip
    val c = Offset(size.width * 0.94f, size.height * 0.62f)
    val r = minOf(size.width * 0.5f, size.height * 0.6f)
    if (r > 1f) clipRect { drawCircle(Brush.radialGradient(listOf(BandGlow, BandGlow.copy(alpha = 0f)), center = c, radius = r), radius = r, center = c) }
}

/** The round lip of the cream sheet, drawn at the bottom of a band. */
@Composable
fun SheetLip(modifier: Modifier = Modifier, height: Dp = 22.dp) {
    Box(modifier.fillMaxWidth().height(height).clip(SheetTop).background(BackgroundLight))
}

/**
 * The top of every inner page: a dark green band with a round white back button and a big white title,
 * closed by the lip of the cream sheet that holds the page. [photo] puts a picture (the hotel, the shop) behind it.
 */
@Composable
fun SheetTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    photo: String? = null,
    below: (@Composable ColumnScope.() -> Unit)? = null,
) {
    CompositionLocalProvider(LocalContentColor provides Color.White, LocalOnBand provides true) {
        Box(modifier.fillMaxWidth().clip(RoundedCornerShape(0.dp)).bandPattern()) {
            if (!photo.isNullOrBlank()) {
                AsyncImage(photo, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(BandGreen, BandGreen.copy(alpha = 0.66f), BandGreen.copy(alpha = 0.82f)))))
            }
            Column(Modifier.statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(end = 6.dp, top = 6.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    navigationIcon?.invoke()
                    Box(Modifier.weight(1f).padding(start = if (navigationIcon == null) 20.dp else 8.dp, end = 6.dp)) { title() }
                    actions()
                }
                below?.invoke(this)
                SheetLip(Modifier.padding(top = if (below != null) 12.dp else 4.dp))
            }
        }
    }
}

/** The usual case: back button, title, small line. */
@Composable
fun SheetTopBar(title: String, onBack: (() -> Unit)?, subtitle: String? = null, photo: String? = null, actions: @Composable RowScope.() -> Unit = {}) =
    SheetTopBar(
        title = { ScreenTitle(title, subtitle) }, photo = photo, actions = actions,
        navigationIcon = { if (onBack != null) RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, Modifier.padding(start = 14.dp), size = 42.dp) },
    )

/** Photo that fills its box, with a drawing on a soft colour until it loads or when there is none. */
@Composable
fun FillPhoto(url: String?, @DrawableRes art: Int, name: String?, modifier: Modifier = Modifier, artSize: Dp = 84.dp, background: Color? = null, artBias: Float = 0f) {
    Box(modifier.background(background ?: pastelFor(name)), contentAlignment = BiasAlignment(0f, artBias)) {
        Art(art, artSize)
        if (!url.isNullOrBlank()) AsyncImage(url, name, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
    }
}

/** Small tile: a clean photo with its name on a plain strip under it. */
@Composable
fun PhotoTile(title: String, url: String?, @DrawableRes art: Int, onClick: () -> Unit, modifier: Modifier = Modifier, background: Color? = null, selected: Boolean = false, artSize: Dp = 54.dp) {
    // long names get smaller on a narrow phone or with a big phone font, so they stay whole
    val conf = androidx.compose.ui.platform.LocalConfiguration.current
    val small = conf.screenWidthDp < 350 || conf.fontScale > 1.15f
    val bg = background ?: pastelFor(title)
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(if (selected) NaturalPrimary else Color.White)
            .border(if (selected) 2.5.dp else 1.dp, if (selected) NaturalPrimary else OutlineSoft, RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FillPhoto(url, art, title, Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(14.dp)), artSize = artSize, background = bg)
        Text(
            title, color = if (selected) Color.White else TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = if (title.length > 9) (if (small) 11.5.sp else 13.sp) else 14.5.sp, lineHeight = 18.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 3.dp, end = 3.dp, top = 5.dp, bottom = 4.dp),
        )
    }
}

/** White pill on a photo: "25 min", "Closed". */
@Composable
fun PhotoChip(text: String, modifier: Modifier = Modifier, icon: ImageVector? = Icons.Rounded.Schedule, container: Color = Color.White, content: Color = TextPrimary, iconTint: Color = NaturalPrimary) {
    Row(modifier.clip(RoundedCornerShape(50)).background(container).padding(horizontal = 9.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, null, tint = iconTint, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)) }
        Text(text, color = content, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** A hotel as its own block: a clean photo, and under it the name, one line and whether it is open. */
@Composable
fun WidePhotoCard(
    title: String, line: String, url: String?, @DrawableRes art: Int, onClick: () -> Unit, modifier: Modifier = Modifier,
    chip: String? = null, chipIcon: ImageVector? = Icons.Rounded.Schedule, rating: String? = null, dimmed: Boolean = false, height: Dp = 148.dp, tint: BlockTint = BlockTints.of(title),
) {
    Block(tint, modifier, onClick = onClick, padding = PaddingValues(10.dp)) {
        CleanPhoto(url, art, title, Modifier.fillMaxWidth().height(if (url.isNullOrBlank()) 92.dp else height), artSize = 78.dp, dimmed = dimmed)
        Text(title, color = tint.deep, fontWeight = FontWeight.ExtraBold, fontSize = 18.5.sp, lineHeight = 25.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 5.dp, end = 5.dp, top = 9.dp))
        Row(Modifier.padding(start = 5.dp, end = 3.dp, top = 2.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (chip != null) PhotoChip(chip, icon = chipIcon, iconTint = if (dimmed) Color(0xFFB3261E) else NaturalPrimary)
            if (rating != null) RatingPill(rating)
            Text(line, color = TextSecondary, fontSize = 13.5.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
    }
}

/** Two or three facts side by side on soft green: rating, time, delivery fee. */
@Composable
fun FactStrip(facts: List<Pair<String, String>>, modifier: Modifier = Modifier, container: Color = NaturalPrimaryContainer) {
    val big = androidx.compose.ui.platform.LocalConfiguration.current.fontScale > 1.15f
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(container).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        facts.forEachIndexed { i, (value, label) ->
            if (i > 0) Box(Modifier.width(1.dp).height(32.dp).background(Color(0xFFB9D6C1)))
            Column(Modifier.weight(1f).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value, color = NaturalPrimaryDark, fontWeight = FontWeight.ExtraBold, fontSize = if (value.length > 10) 13.sp else if (big) 14.sp else 16.5.sp, lineHeight = if (big) 19.sp else 21.sp, maxLines = if (value.length > 10) 2 else 1, textAlign = androidx.compose.ui.text.style.TextAlign.Center, overflow = TextOverflow.Ellipsis)
                Text(label, color = Color(0xFF3D5B48), fontSize = if (big) 11.sp else 12.5.sp, lineHeight = if (big) 14.sp else 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Words with a green line under the chosen one. Used for menu groups and filters inside a page. */
@Composable
fun UnderlineTab(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    Column(modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Tab, onClick = onClick).padding(horizontal = 10.dp, vertical = 9.dp).alpha(if (dimmed) 0.5f else 1f).width(IntrinsicSize.Max), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, color = if (selected) NaturalPrimary else TextSecondary, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold, fontSize = 15.5.sp, lineHeight = 20.sp, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (selected) NaturalPrimary else Color.Transparent))
    }
}

/** A dish or hotel for a row that slides sideways: a white card with a clean photo, and the tag, name, line and price under it. */
@Composable
fun PhotoDealCard(
    title: String, line: String?, url: String?, onClick: () -> Unit, modifier: Modifier = Modifier,
    price: String? = null, oldPrice: String? = null, tag: String? = null, tagColor: Color = BrandOrange, tagText: Color = InkOnOrange,
    rating: String? = null, dimmed: Boolean = false, height: Dp = 104.dp, /** keeps the cards of one row equally tall */ titleLines: Int = if (price != null) 2 else 1,
) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(Color.White).clickable(role = Role.Button, onClick = onClick).padding(7.dp)) {
        FillPhoto(url, artForFood(title), title, Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(14.dp)).alpha(if (dimmed) 0.62f else 1f), artSize = 76.dp)
        Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 3.dp)) {
            if (tag != null || rating != null) Row(Modifier.padding(bottom = 4.dp).heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (tag != null) PhotoChip(tag, icon = null, container = tagColor, content = tagText)
                if (rating != null) RatingPill(rating)
            }
            Text(title, color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, lineHeight = 20.sp, minLines = titleLines, maxLines = titleLines, overflow = TextOverflow.Ellipsis)
            if (!line.isNullOrBlank()) Text(line, color = TextSecondary, fontSize = 12.5.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (price != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(price, color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, lineHeight = 23.sp, maxLines = 1)
                if (oldPrice != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(oldPrice, color = TextMuted, fontSize = 13.sp, maxLines = 1, textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough)
                }
            }
        }
    }
}

/** Heading of a block inside a page. */
@Composable
fun BlockTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary, modifier = modifier)

/** One choice as a tile with a green ring when it is picked: a way to pay, an address, a delivery time. */
@Composable
fun ChoiceTile(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(if (selected) NaturalPrimaryContainer else BackgroundLight)
            .then(if (selected) Modifier.border(2.5.dp, NaturalPrimary, RoundedCornerShape(20.dp)) else Modifier.border(1.dp, OutlineSoft, RoundedCornerShape(20.dp)))
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp),
        content = content,
    )
}

/** Under the title of a small page: a drawing and one or two lines that say what the page is for. */
@Composable
fun BandIntro(@DrawableRes art: Int, headline: String, line: String? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(headline, color = Color.White, fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold)
            if (line != null) Text(line, color = Color(0xFFD3EBDC), fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 3.dp))
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(96.dp).clip(RoundedCornerShape(30.dp)).background(PastelMint), contentAlignment = Alignment.Center) { Art(art, 74.dp) }
    }
}
