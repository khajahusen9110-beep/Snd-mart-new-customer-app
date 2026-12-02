package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.example.data.model.TodayDiscountRow
import com.example.ui.screens.TodaysDiscountsRow
import com.example.ui.screens.DiscountCard
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.layout.Arrangement
import com.example.ui.theme.SndmartTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Screenshot of the real "Today's Discounts" composable with today's live rows (names/prices from the database). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class TodaysDiscountsScreenshotTest {
  @get:Rule val rule = createComposeRule()

  private fun row(id: String, name: String, hotel: String, price: Double, mrp: Double, pct: Int) =
    TodayDiscountRow(productId = id, vendorId = "v-$hotel", vendorName = hotel, name = name, imageUrl = null, price = price, mrp = mrp, discountPct = pct)

  @Test
  fun todays_discounts() {
    val rows = listOf(
      row("1", "Phulka", "Hotel pallavi", 17.0, 37.0, 54),
      row("2", "Chapati", "Hotel pallavi", 23.0, 43.0, 46),
      row("3", "Chapati", "Hotel brundavana", 27.0, 47.0, 42),
      row("4", "Tandoori Roti", "Hotel pallavi", 29.0, 49.0, 40),
      row("5", "Tandoori Roti", "Hotel brundavana", 39.0, 59.0, 33),
      row("6", "Plain Kulcha", "Hotel brundavana", 45.0, 65.0, 30),
      row("7", "Tandoori Roti", "Hotel Bawarchi", 45.0, 65.0, 30)
    )
    rule.setContent {
      SndmartTheme {
        Column(Modifier.background(Color(0xFFF4F3F8)).padding(14.dp).width(412.dp)) {
          Text("Food home (search bar above, budget cards below)", fontSize = 12.sp, color = Color.Gray)
          TodaysDiscountsRow(items = rows, onOpen = {})
        }
      }
    }
    rule.onRoot().captureRoboImage("src/test/screenshots/todays_discounts.png")
  }

  @Test
  fun all_discounts_grid() {
    val rows = listOf(
      row("1", "Phulka", "Hotel pallavi", 17.0, 37.0, 54), row("2", "Chapati", "Hotel pallavi", 23.0, 43.0, 46),
      row("3", "Chapati", "Hotel brundavana", 27.0, 47.0, 42), row("4", "Tandoori Roti", "Hotel pallavi", 29.0, 49.0, 40),
      row("5", "Tandoori Roti", "Hotel brundavana", 39.0, 59.0, 33), row("6", "Plain Kulcha", "Hotel brundavana", 45.0, 65.0, 30)
    )
    rule.setContent {
      SndmartTheme {
        Column(Modifier.background(Color(0xFFF5F5F8)).width(412.dp).height(640.dp)) {
          Text("\uD83D\uDD25 Today's Discounts   (View all screen)", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(14.dp))
          LazyVerticalGrid(
            columns = GridCells.Fixed(2), contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            items(rows.size) { i -> DiscountCard(rows[i], Modifier.fillMaxWidth(), {}) }
          }
        }
      }
    }
    rule.onRoot().captureRoboImage("src/test/screenshots/all_discounts.png")
  }
}
