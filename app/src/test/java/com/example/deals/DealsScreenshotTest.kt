package com.example.deals

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import coil.Coil
import coil.ImageLoader
import coil.decode.DataSource
import coil.intercept.Interceptor
import coil.request.ImageResult
import coil.request.SuccessResult
import com.example.data.model.DealSort
import com.example.ui.screens.HomeModeTabs
import com.example.ui.screens.deals.*
import com.example.ui.theme.SndmartTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Phone-size pictures of the Online Deals screens with sample deals (logos and photos are drawn by the test). */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class DealsScreenshotTest {
  @get:Rule val rule = createComposeRule()

  @Before fun fakeImages() {
    val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    val logoColors = mapOf("Ajio" to 0xFF2C4152, "Myntra" to 0xFFFF3F6C, "Amazon" to 0xFF232F3E, "Tata" to 0xFF8B1E5B, "Pepperfry" to 0xFFF16521, "FirstCry" to 0xFF1E88E5, "Plum" to 0xFF5B2C83)
    val tiles = listOf(0xFFF1F5F9, 0xFFFFF7ED, 0xFFF0FDF4, 0xFFFDF2F8).map { it.toInt() }
    val things = listOf(0xFF334155, 0xFF0F766E, 0xFF9333EA, 0xFFB91C1C).map { it.toInt() }
    Coil.setImageLoader(ImageLoader.Builder(ctx).components {
      add(object : Interceptor {
        override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
          val key = chain.request.data.toString()
          if (key.startsWith("https://images.unsplash.com/")) {
            // the real category photos, downloaded by the screenshot run (missing locally: drawn shapes below)
            val name = key.substringBefore('?').substringAfterLast('/')
            javaClass.classLoader?.getResourceAsStream("deals_photos/$name.jpg")?.use { BitmapFactory.decodeStream(it) }?.let {
              return SuccessResult(BitmapDrawable(ctx.resources, it), chain.request, DataSource.DISK)
            }
          }
          val bmp = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
          val c = Canvas(bmp)
          val p = Paint(Paint.ANTI_ALIAS_FLAG)
          if (key.startsWith("logo/")) {
            val name = key.removePrefix("logo/")
            c.drawColor(android.graphics.Color.WHITE)
            p.color = (logoColors[name] ?: 0xFF6236D9).toInt()
            c.drawCircle(120f, 120f, 110f, p)
            p.color = android.graphics.Color.WHITE; p.textSize = 120f; p.textAlign = Paint.Align.CENTER; p.isFakeBoldText = true
            c.drawText(name.take(1), 120f, 162f, p)
          } else {
            val i = Math.floorMod(key.hashCode(), tiles.size)
            c.drawColor(tiles[i])
            p.color = things[i]
            c.drawRoundRect(RectF(70f, 30f, 170f, 210f), 22f, 22f, p) // a phone / bottle / box shape
            p.color = android.graphics.Color.WHITE; p.alpha = 70
            c.drawRoundRect(RectF(80f, 45f, 160f, 180f), 12f, 12f, p)
          }
          return SuccessResult(BitmapDrawable(ctx.resources, bmp), chain.request, DataSource.MEMORY)
        }
      })
    }.build())
  }

  private fun screen(content: @androidx.compose.runtime.Composable () -> Unit) {
    rule.setContent { SndmartTheme { Box(Modifier.fillMaxSize().background(Color(0xFFF7F6FB))) { content() } } }
  }

  @Test fun a_home_top() {
    screen {
      Column {
        HomeModeTabs(foodSelected = false, groceryTitle = "Stores", grocerySub = "Local shops", onGrocery = {}, onFood = {})
        DealsHomeContent(DealsSample.home, onOpenDeal = {}, onOpenList = {})
      }
    }
    rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/deals/01_deals_home.png")
  }

  @Test fun b_home_shelves() {
    // the lower part of the home: ending soon and the category shelves
    val h = DealsSample.home.copy(featured = emptyList(), stores = emptyList(), categories = emptyList())
    screen { DealsHomeContent(h, onOpenDeal = {}, onOpenList = {}) }
    rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/deals/02_deals_shelves.png")
  }

  @Test fun c_category_list() {
    screen {
      DealsListContent(
        deals = DealsSample.listMen, total = 41, categories = DealsSample.categories, loading = false, error = null,
        query = "", onQuery = {}, onSearch = {}, sort = DealSort.DISCOUNT, onSort = {}, couponsOnly = false, onCouponsOnly = {},
        minDiscount = 50, onMinDiscount = {}, onOpenDeal = {}, onLoadMore = {}
      )
    }
    rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/deals/03_category_list.png")
  }

  @Test fun d_detail_coupon() {
    screen { DealDetailContent(DealsSample.detailCoupon, opening = false, onCopy = {}, onBuy = {}, onOpenDeal = {}, categories = DealsSample.categories) }
    rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/deals/04_deal_coupon.png")
  }

  @Test fun e_detail_product() {
    screen { DealDetailContent(DealsSample.detailProduct, opening = false, onCopy = {}, onBuy = {}, onOpenDeal = {}, categories = DealsSample.categories) }
    rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/deals/05_deal_product.png")
  }
}
