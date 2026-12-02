package com.example.ui

import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.example.data.model.FoodHomeMeta
import com.example.data.model.TierCounts
import com.example.ui.screens.PriceTierCards
import com.example.ui.theme.SndmartTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The three budget cards with a dish photo each (photos are local copies of today's real tier photos). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class TierCardsScreenshotTest {
  @get:Rule val rule = createComposeRule()

  @Test
  fun tier_cards() {
    val dir = System.getProperty("tier.photos.dir") ?: "/tmp/claude-0/-home-user/b4204dc5-1c1c-5583-9f50-4a10fbf04304/scratchpad/tiers"
    val meta = FoodHomeMeta(lowThreshold = 100.0, highThreshold = 200.0, tierCounts = TierCounts(luxury = 2, medium = 14, lowBudget = 6))
    rule.mainClock.autoAdvance = false
    rule.setContent {
      SndmartTheme {
        Column(Modifier.background(Color(0xFFF4F3F8)).padding(16.dp).width(412.dp)) {
          PriceTierCards(meta = meta, photos = mapOf("luxury" to "file://$dir/lux.jpg", "medium" to "file://$dir/med.jpg", "low_budget" to "file://$dir/low.jpg"), onSelect = {})
        }
      }
    }
    // let Coil read the local photos, then let the glow animation run a little
    Thread.sleep(2500)
    org.robolectric.shadows.ShadowLooper.idleMainLooper()
    rule.mainClock.advanceTimeBy(1500)
    rule.onRoot().captureRoboImage("src/test/screenshots/tier_cards.png")
  }
}
