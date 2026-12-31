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
//   3. photo cards with their words on the photo.

/** Dark green of the top band; the strip behind the clock has the same colour, so the two read as one. */
val BandGreen = Color(0xFF0E4F30)
private val BandGlow = Color(0xFF176340)
val SheetTop = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/** Text on the band is white. Titles look this up, so the same title works on the band and on the page. */
val LocalOnBand = compositionLocalOf { false }

fun Modifier.bandPattern(): Modifier = drawBehind {
    drawRect(BandGreen)
    clipRect {
        drawCircle(BandGlow, radius = size.width * 0.26f, center = Offset(size.width * 0.94f, size.height * 0.1f))
        drawCircle(BandGlow, radius = size.width * 0.12f, center = Offset(size.width * 0.04f, size.height * 0.95f))
    }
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

/** Dark green shade that keeps white words readable on any photo. */
fun Modifier.photoShade(from: Float = 0.35f, strength: Float = 0.9f): Modifier = background(
    Brush.verticalGradient(0f to Color.Transparent, from to Color.Transparent, 1f to Color(0xFF072A19).copy(alpha = strength))
)

/**
 * The big photo on top of a page. The shade at the top is the band's own green, so the photo seems to start under the clock.
 * Without a photo the drawing sits on the green band.
 */
@Composable
fun PhotoHero(url: String?, @DrawableRes art: Int, height: Dp, modifier: Modifier = Modifier, bottomShade: Boolean = true, /** shown instead of [url]: sliding photos */ media: (@Composable () -> Unit)? = null, content: @Composable BoxScope.() -> Unit) {
    CompositionLocalProvider(LocalContentColor provides Color.White, LocalOnBand provides true) {
        Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(0.dp)).bandPattern()) {
            Art(art, height * 0.62f, Modifier.align(Alignment.CenterEnd).padding(end = 8.dp))
            if (media != null) Box(Modifier.matchParentSize()) { media() }
            else if (!url.isNullOrBlank()) AsyncImage(url, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
            Box(Modifier.fillMaxWidth().height(110.dp).background(Brush.verticalGradient(0f to BandGreen, 0.35f to BandGreen.copy(alpha = 0.72f), 1f to Color.Transparent)))
            if (bottomShade) Box(Modifier.fillMaxWidth().height(height * 0.68f).align(Alignment.BottomCenter).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF072A19).copy(alpha = 0.94f)))))
            content()
        }
    }
}

/** Small photo tile with its name on the photo: a section or a food group. */
@Composable
fun PhotoTile(title: String, url: String?, @DrawableRes art: Int, onClick: () -> Unit, modifier: Modifier = Modifier, background: Color? = null, selected: Boolean = false, artSize: Dp = 54.dp) {
    val small = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 350
    Box(
        modifier.clip(RoundedCornerShape(20.dp)).background(if (selected) NaturalPrimary else Color.Transparent).padding(if (selected) 3.dp else 0.dp)
            .clip(RoundedCornerShape(if (selected) 17.dp else 20.dp)).background(background ?: pastelFor(title)).clickable(role = Role.Button, onClick = onClick),
    ) {
        Art(art, artSize, Modifier.align(Alignment.TopCenter).padding(top = 8.dp))
        if (!url.isNullOrBlank()) AsyncImage(url, title, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0x000B3B24), Color(0xE60B3B24)))).padding(start = 4.dp, end = 4.dp, top = 18.dp, bottom = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = if (title.length > 9) (if (small) 12.sp else 13.5.sp) else 15.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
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

/** A hotel or shop as one wide photo, with its name and one line on the photo. */
@Composable
fun WidePhotoCard(
    title: String, line: String, url: String?, @DrawableRes art: Int, onClick: () -> Unit, modifier: Modifier = Modifier,
    chip: String? = null, chipIcon: ImageVector? = Icons.Rounded.Schedule, rating: String? = null, dimmed: Boolean = false, height: Dp = 188.dp,
) {
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onClick)) {
        FillPhoto(url, art, title, Modifier.matchParentSize().alpha(if (dimmed) 0.72f else 1f), artSize = 112.dp, artBias = -0.35f)
        Box(Modifier.matchParentSize().photoShade(0.3f))
        if (chip != null) PhotoChip(chip, Modifier.align(Alignment.TopStart).padding(12.dp), icon = chipIcon)
        if (rating != null) RatingPill(rating, Modifier.align(Alignment.TopEnd).padding(12.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp, vertical = 13.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, lineHeight = 26.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (line.isNotBlank()) Text(line, color = Color(0xFFE9F3EC), fontSize = 14.sp, lineHeight = 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Two or three facts side by side on soft green: rating, time, delivery fee. */
@Composable
fun FactStrip(facts: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(NaturalPrimaryContainer).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        facts.forEachIndexed { i, (big, small) ->
            if (i > 0) Box(Modifier.width(1.dp).height(32.dp).background(Color(0xFFB9D6C1)))
            Column(Modifier.weight(1f).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(big, color = NaturalPrimaryDark, fontWeight = FontWeight.ExtraBold, fontSize = 16.5.sp, lineHeight = 21.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(small, color = Color(0xFF3D5B48), fontSize = 12.5.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

/** A dish or hotel for a row that slides sideways: one photo with a small tag, the name, a line and the price on it. */
@Composable
fun PhotoDealCard(
    title: String, line: String?, url: String?, onClick: () -> Unit, modifier: Modifier = Modifier,
    price: String? = null, oldPrice: String? = null, tag: String? = null, tagColor: Color = BrandOrange, tagText: Color = InkOnOrange,
    rating: String? = null, dimmed: Boolean = false, height: Dp = 184.dp,
) {
    Box(modifier.height(height).clip(RoundedCornerShape(22.dp)).clickable(role = Role.Button, onClick = onClick)) {
        FillPhoto(url, artForFood(title), title, Modifier.matchParentSize().alpha(if (dimmed) 0.7f else 1f), artSize = 88.dp, artBias = -0.45f)
        Box(Modifier.matchParentSize().photoShade(0.22f))
        if (tag != null) PhotoChip(tag, Modifier.align(Alignment.TopStart).padding(9.dp), icon = null, container = tagColor, content = tagText)
        if (rating != null) RatingPill(rating, Modifier.align(Alignment.TopEnd).padding(9.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 12.dp, vertical = 11.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, lineHeight = 21.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!line.isNullOrBlank()) Text(line, color = Color(0xFFE9F3EC), fontSize = 12.5.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (price != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(price, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, lineHeight = 23.sp, maxLines = 1)
                if (oldPrice != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(oldPrice, color = Color(0xFFD9E7DE), fontSize = 13.sp, maxLines = 1, textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough)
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
