package com.example.ui.screens.market

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import kotlin.math.roundToInt
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// The Marketplace's own bottom bar, the one-time safety rule, and the picture shown when a post has no photo.

enum class MarketTab { Home, Saved, Sell, Offers }

/** Home, Saved, Sell and Offers, so people can move around the Marketplace without going back to the app home. */
@Composable
internal fun MarketBottomBar(selected: MarketTab, onTab: (MarketTab) -> Unit) {
    NavigationBar(containerColor = Mk.BrandDeep, tonalElevation = 0.dp, modifier = Modifier.clip(com.example.ui.components.SheetTop)) {
        listOf(
            Triple(MarketTab.Home, "Home", Icons.Outlined.Home to Icons.Rounded.Home),
            Triple(MarketTab.Saved, "Saved", Icons.Outlined.FavoriteBorder to Icons.Rounded.Favorite),
            Triple(MarketTab.Sell, "Sell", Icons.Outlined.AddCircleOutline to Icons.Rounded.AddCircle),
            Triple(MarketTab.Offers, "Offers", Icons.Outlined.LocalOffer to Icons.Rounded.LocalOffer),
        ).forEach { (tab, label, icons) ->
            val on = tab == selected
            NavigationBarItem(
                selected = on, onClick = { if (!on) onTab(tab) },
                icon = { Icon(if (on) icons.second else icons.first, null) },
                label = { Text(label, style = MkType.Caption) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Mk.OnOrange, selectedTextColor = Color.White, indicatorColor = Mk.Orange,
                    unselectedIconColor = Color(0xFFD3EBDC), unselectedTextColor = Color(0xFFD3EBDC),
                ),
            )
        }
    }
}

// ------------------------------------------------------------------------------------------------ safety, once

private const val PREFS = "market_prefs"
private const val SAFETY_SEEN = "safety_seen_v1"

internal fun safetySeen(ctx: Context): Boolean = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(SAFETY_SEEN, false)
internal fun markSafetySeen(ctx: Context) { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(SAFETY_SEEN, true).apply() }

/** The full Kannada + English rules show the first time; after that one line is enough (and a link to read them again). */
@Composable
internal fun rememberSafetySeen(): MutableState<Boolean> {
    val ctx = LocalContext.current
    return remember { mutableStateOf(safetySeen(ctx)) }
}

/** The one-line reminder shown in place of the full rules once they were read. */
@Composable
internal fun SafetyReminder(onReadAgain: () -> Unit, modifier: Modifier = Modifier) {
    MkNotice("Never pay any advance before you see the place and meet the person.", Tone.Warn, modifier, icon = Icons.Outlined.Shield, action = "Rules", onAction = onReadAgain)
}

// ------------------------------------------------------------------------------------------------ seller words

internal fun sellerTypeLabel(t: String?): String = when (t) {
    "owner" -> "Owner"
    "broker" -> "Broker"
    else -> "Person"
}

/** "Member since Dec 2026" */
internal fun memberSince(iso: String?): String? = runCatching {
    val d = java.time.OffsetDateTime.parse(iso!!)
    "Member since " + d.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH) + " " + d.year
}.getOrNull()

// ------------------------------------------------------------------------------------------------ no-photo picture

/** Calm colours per kind of post, so a post with no photo still looks cared for (not a grey box). */
private data class ArtColors(val top: Color, val bottom: Color, val ink: Color)

private fun artFor(icon: ImageVector): ArtColors = when (icon) {
    Icons.Outlined.WorkOutline -> ArtColors(Color(0xFFE3F4F1), Color(0xFFC9EBE4), Color(0xFF0F6B5C))
    Icons.Outlined.Landscape -> ArtColors(Color(0xFFEAF5E1), Color(0xFFD3EBC2), Color(0xFF3B6B17))
    Icons.Outlined.Bed -> ArtColors(Color(0xFFFFF0E3), Color(0xFFFFDDC2), Color(0xFF9A4A0B))
    Icons.Outlined.Storefront -> ArtColors(Color(0xFFFFF5DB), Color(0xFFFFE8AD), Color(0xFF8F5A00))
    Icons.Outlined.TwoWheeler, Icons.Outlined.DirectionsCar -> ArtColors(Color(0xFFE1EFF0), Color(0xFFC9E2E4), Color(0xFF1B6670))
    else -> ArtColors(Color(0xFFE9F3EA), Color(0xFFCDE6D3), Mk.BrandDeep)
}

/** Soft gradient with the category's icon in a white circle. Used where a post has no photo, or while it loads. */
@Composable
internal fun CategoryArt(icon: ImageVector, modifier: Modifier = Modifier, iconSize: Dp = 30.dp, label: String? = null, iconBias: Float = 0f) {
    val c = remember(icon) { artFor(icon) }
    Box(modifier.background(Brush.verticalGradient(listOf(c.top, c.bottom))), contentAlignment = androidx.compose.ui.BiasAlignment(0f, iconBias)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(iconSize * 2).clip(CircleShape).background(Color.White.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = c.ink, modifier = Modifier.size(iconSize))
            }
            if (label != null) {
                Spacer(Modifier.height(8.dp))
                Text(label, style = MkType.Caption, color = c.ink)
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ distance from the buyer

/** The phone's last GPS fix in this app session, so the post page can say how far it is without asking again. */
internal object LastFix { @Volatile var value: Fix? = null }

/** "Under 1 km", "2.3 km", "12 km". The post's point is rounded to about 500 m for privacy, so no metres. */
internal fun distanceText(km: Double): String = when {
    km < 1.0 -> "Under 1 km"
    km < 10.0 -> String.format(java.util.Locale.US, "%.1f km", km)
    else -> "${km.roundToInt()} km"
}

/** Distance badge over a post's photo: "2.3 km away". */
@Composable
internal fun DistanceTag(km: Double, modifier: Modifier = Modifier) {
    MkTag(distanceText(km) + " away", Tone.Dark, modifier, icon = Icons.Outlined.NearMe)
}
