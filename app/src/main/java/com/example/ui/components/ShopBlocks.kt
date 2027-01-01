package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

// Every shop, every hotel and every section is one closed block: its own soft colour, its own heading, its photo with clean
// edges and its items as white cards inside. Nothing is written on the photos, because real photos of shops and hotels
// already carry their own sign.

/** The colour of one block: [soft] behind everything, [deep] for its heading, [line] for its edge. */
@Immutable
data class BlockTint(val soft: Color, val deep: Color, val line: Color)

object BlockTints {
    val Mint = BlockTint(Color(0xFFD5EFD9), Color(0xFF0E5233), Color(0xFFAEDBB7))
    val Peach = BlockTint(Color(0xFFFFE0C4), Color(0xFF84370A), Color(0xFFF6C194))
    val Sky = BlockTint(Color(0xFFD3E8F8), Color(0xFF164A70), Color(0xFFA9CFEA))
    val Lavender = BlockTint(Color(0xFFE5DEF8), Color(0xFF463687), Color(0xFFC9BDEB))
    val Honey = BlockTint(Color(0xFFFBE8A8), Color(0xFF5E4600), Color(0xFFEBCF6E))
    val Rose = BlockTint(Color(0xFFFBD9E0), Color(0xFF872140), Color(0xFFF0B3C1))
    val Teal = BlockTint(Color(0xFFC9EDE8), Color(0xFF0B504D), Color(0xFF9AD6CE))
    val Sand = BlockTint(Color(0xFFECDFC8), Color(0xFF553C1F), Color(0xFFD6C29F))
    private val all = listOf(Mint, Peach, Sky, Lavender, Honey, Rose, Teal, Sand)

    private val given = mutableMapOf<String, Int>()
    private val recent = ArrayDeque<Int>()

    /**
     * The colour of a shop or hotel. It keeps the same one everywhere in the app while the app is open, and the next new
     * one never gets a colour that was just used, so two neighbours in a list always look different.
     */
    @Synchronized
    fun of(id: String): BlockTint = all[given.getOrPut(id) {
        var i = Math.floorMod(id.hashCode(), all.size)
        while (i in recent) i = (i + 1) % all.size
        recent.addLast(i)
        if (recent.size > 3) recent.removeFirst()
        i
    }]
}

val BlockShape = RoundedCornerShape(26.dp)
private val PhotoShape = RoundedCornerShape(18.dp)

/** One closed block in its own colour. */
@Composable
fun Block(tint: BlockTint, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: PaddingValues = PaddingValues(12.dp), content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(BlockShape).background(tint.soft).border(1.dp, tint.line, BlockShape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).padding(padding),
        content = content,
    )
}

/** A section of a page as one closed block: heading, "See all", and under it a row or list of white cards. */
@Composable
fun SectionBlock(
    title: String, tint: BlockTint, modifier: Modifier = Modifier, sub: String? = null, action: String? = null, onAction: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Block(tint, modifier, padding = PaddingValues(top = 12.dp, bottom = 14.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(start = 14.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = tint.deep, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, lineHeight = 26.sp)
                if (!sub.isNullOrBlank()) Text(sub, color = tint.deep.copy(alpha = 0.82f), fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (action != null) Row(
                Modifier.padding(start = 8.dp).clip(RoundedCornerShape(50)).background(Color.White).clickable(role = Role.Button, onClick = onAction).padding(start = 13.dp, end = 7.dp, top = 8.dp, bottom = 8.dp).testTag("block_see_all"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(action, color = tint.deep, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp, maxLines = 1)
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = tint.deep, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

/** A photo in full colour with its own clean, round edges. Nothing on top of it. */
@Composable
fun CleanPhoto(url: String?, @DrawableRes art: Int, name: String?, modifier: Modifier = Modifier, artSize: Dp = 92.dp, dimmed: Boolean = false) {
    Box(modifier.clip(PhotoShape).background(Color.White)) {
        FillPhoto(url, art, name, Modifier.matchParentSize().then(if (dimmed) Modifier.alpha(0.62f) else Modifier), artSize = artSize, background = Color.White)
    }
}


/** Round white heart in a block's heading. */
@Composable
fun BlockHeart(on: Boolean, addLabel: String, removeLabel: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.size(42.dp).clip(CircleShape).background(Color.White).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(if (on) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, contentDescription = if (on) removeLabel else addLabel, tint = if (on) Color(0xFFC2410C) else TextPrimary, modifier = Modifier.size(21.dp))
    }
}

/** One thing a shop or hotel sells, as a small white card inside its block: photo, price, name. */
@Composable
fun BlockItemCard(name: String, price: String, url: String?, onClick: () -> Unit, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    Column(modifier.width(98.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).clickable(role = Role.Button, onClick = onClick).padding(6.dp)) {
        FillPhoto(url, artForFood(name), name, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(11.dp)).then(if (dimmed) Modifier.alpha(0.62f) else Modifier), artSize = 46.dp)
        Text(price, color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, lineHeight = 19.sp, maxLines = 1, modifier = Modifier.padding(start = 3.dp, top = 5.dp))
        Text(name, color = TextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 3.dp, bottom = 2.dp))
    }
}

/** Small words on white inside a block: "25 min", "Closed", "Featured". */
@Composable
fun BlockChip(text: String, modifier: Modifier = Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, iconTint: Color = NaturalPrimary, container: Color = Color.White, content: Color = TextPrimary) =
    PhotoChip(text, modifier, icon, container, content, iconTint)

/**
 * The top of a hotel's or shop's own page: the buttons on the green band, and under them its photo as a complete picture
 * with clean edges on all four sides. The band ends behind the middle of the photo.
 */
@Composable
fun PageHero(
    url: String?, @DrawableRes art: Int, photoHeight: Dp, modifier: Modifier = Modifier, media: (@Composable () -> Unit)? = null,
    above: (@Composable ColumnScope.() -> Unit)? = null, bar: @Composable RowScope.() -> Unit,
) {
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.matchParentSize()) {
            Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).bandPattern())
            Spacer(Modifier.height(photoHeight * 0.45f))
        }
        Column(Modifier.fillMaxWidth()) {
            CompositionLocalProvider(LocalContentColor provides Color.White, LocalOnBand provides true) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = bar)
                above?.invoke(this)
            }
            Surface(shape = RoundedCornerShape(24.dp), color = Color.White, border = BorderStroke(3.dp, Color.White), shadowElevation = 3.dp, modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp).fillMaxWidth().height(photoHeight)) {
                Box(Modifier.padding(3.dp).clip(RoundedCornerShape(21.dp))) {
                    FillPhoto(if (media == null) url else null, art, null, Modifier.matchParentSize(), artSize = photoHeight * 0.6f, background = PastelMint)
                    if (media != null) Box(Modifier.matchParentSize()) { media() }
                }
            }
        }
    }
}
