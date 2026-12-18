package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Hotel menu additions: a facts card under the photo (rating, open / closing soon, hours, number of dishes,
// pure veg) and the Veg-only + sort controls over the dishes.

/** Facts card under the hotel photo. Only real facts; a fact with no data is left out. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HotelMenuInfoCard(rating: Double, isOpen: Boolean, closeIn: Int?, opensLabel: String?, hours: String?, dishCount: Int, vegKind: MenuVegKind, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(20.dp), color = Color.White, border = BorderStroke(1.dp, Sk.BrandLine),
        modifier = modifier.fillMaxWidth().testTag("hotel_menu_info")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    isOpen && closeIn != null && closeIn <= 45 -> SkStatusPill("Closes in $closeIn min", open = true, warn = true)
                    isOpen -> SkStatusPill("Open now", open = true, onLight = true)
                    else -> SkStatusPill(opensLabel?.let { "Closed · $it" } ?: "Closed now", open = false)
                }
                if (rating > 0) SkRating(rating)
                Spacer(Modifier.weight(1f))
                if (vegKind == MenuVegKind.PURE_VEG) Row(
                    Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFE8F7EE)).padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SkVegMark(true, size = 12.dp)
                    Spacer(Modifier.width(5.dp))
                    Text("Pure veg", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Sk.Veg)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hours != null) SkMeta(hours, Icons.Filled.Schedule, bg = Color(0xFFF4F3F8), fg = Sk.Sub)
                if (dishCount > 0) SkMeta("$dishCount dishes", Icons.Outlined.RestaurantMenu)
            }
        }
    }
}

/** "Veg only" switch chip (only when the menu has both veg and non-veg marked) and the sort chip. */
@Composable
fun MenuControlsRow(vegKind: MenuVegKind, vegOnly: Boolean, onVeg: (Boolean) -> Unit, sort: DishSort, onSort: (DishSort) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().testTag("hotel_menu_controls"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (vegKind == MenuVegKind.MIXED) Surface(
            onClick = { onVeg(!vegOnly) }, shape = RoundedCornerShape(999.dp),
            color = if (vegOnly) Color(0xFFE8F7EE) else Color.White,
            border = BorderStroke(1.dp, if (vegOnly) Sk.Veg else Sk.BrandLine),
            modifier = Modifier.heightIn(min = 36.dp).semantics { selected = vegOnly }.testTag("hotel_menu_veg_only")
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                SkVegMark(true, size = 13.dp)
                Spacer(Modifier.width(6.dp))
                Text("Veg only", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (vegOnly) Sk.Veg else Sk.Ink)
                Spacer(Modifier.width(8.dp))
                // a small switch drawn in the chip, so the on / off state is clear at a glance
                Box(Modifier.size(width = 28.dp, height = 16.dp).clip(RoundedCornerShape(999.dp)).background(if (vegOnly) Sk.Veg else Color(0xFFD9D8E1)), contentAlignment = if (vegOnly) Alignment.CenterEnd else Alignment.CenterStart) {
                    Box(Modifier.padding(2.dp).size(12.dp).clip(RoundedCornerShape(999.dp)).background(Color.White))
                }
            }
        }
        SkSortChip(sort, DishSort.entries, { it.label }, onSort, tag = "hotel_menu_sort")
    }
}
