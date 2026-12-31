package com.example.storesv2

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import coil.Coil
import coil.ImageLoader
import coil.decode.DataSource
import coil.intercept.Interceptor
import coil.request.ImageResult
import coil.request.SuccessResult
import com.example.data.model.*
import com.example.ui.screens.*
import com.example.ui.theme.SndmartTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Phone-size pictures of the Stores v2 screens with sample data (photos are drawn by the test, no network). */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class StoresV2ScreenshotTest {
  @get:Rule val rule = createComposeRule()

  /** Every image URL becomes a simple drawn product picture: a coloured tile with a round "product" and its first letter. */
  @Before fun fakeImages() {
    val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    val palette = listOf(0xFFFFE0B2, 0xFFC8E6C9, 0xFFFFCDD2, 0xFFD1C4E9, 0xFFB3E5FC, 0xFFFFF9C4).map { it.toInt() }
    val fg = listOf(0xFFEF6C00, 0xFF2E7D32, 0xFFC62828, 0xFF5E35B1, 0xFF0277BD, 0xFFF9A825).map { it.toInt() }
    Coil.setImageLoader(ImageLoader.Builder(ctx).components {
      add(object : Interceptor {
        override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
          val key = chain.request.data.toString()
          val i = Math.floorMod(key.hashCode(), palette.size)
          val bmp = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
          val c = Canvas(bmp)
          c.drawColor(palette[i])
          val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fg[i] }
          c.drawCircle(120f, 125f, 70f, p)
          p.color = android.graphics.Color.WHITE; p.textSize = 72f; p.textAlign = Paint.Align.CENTER; p.isFakeBoldText = true
          c.drawText(key.substringAfterLast('/').take(1).uppercase(), 120f, 150f, p)
          return SuccessResult(BitmapDrawable(ctx.resources, bmp), chain.request, DataSource.MEMORY)
        }
      })
    }.build())
  }

  private val now = System.currentTimeMillis()
  private val cfg = StoreDeliveryCfg(true, 0.0, true, 0.0, 8, 21, 120, 120, 2)
  private fun iso(ms: Long) = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.format(java.util.Date(ms))
  private fun tomorrow7am(): String {
    val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Kolkata")).apply { timeInMillis = now; add(java.util.Calendar.DAY_OF_YEAR, 1); set(java.util.Calendar.HOUR_OF_DAY, 7); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0) }
    return iso(cal.timeInMillis)
  }

  private val shops = listOf(
    StoreListItem("s1", "Sri Balaji Kirana", "img/balaji", null, "c1", "Kirana & Grocery", 0.8, true, true),
    StoreListItem("s2", "Green Leaf Sabzi", "img/green", null, "c2", "Vegetables & Fruits", 1.6, true, false),
    StoreListItem("s3", "Sweet Home Bakery", "img/sweet", null, "c3", "Bakery & Cakes", 2.4, false, false)
  )
  private fun thumbs(vararg n: String) = n.mapIndexed { i, s -> StoreThumb("t$s", s, "img/$s", listOf(45.0, 62.0, 30.0, 120.0)[i % 4]) }
  private val info = mapOf(
    "s1" to StoreCardInfo("s1", 4.6, 128, true, 199.0, popular = true, logoUrl = "img/Balaji", verified = true, prepMinutes = 10, open = StoreOpenInfo("open", null, false), topProducts = thumbs("Atta", "Dal", "Oil", "Rice")),
    "s2" to StoreCardInfo("s2", null, 1, false, null, verified = false, prepMinutes = 8, open = StoreOpenInfo("open", null, false), topProducts = thumbs("Tomato", "Onion", "Banana", "Spinach")),
    "s3" to StoreCardInfo("s3", 4.2, 22, false, null, logoUrl = "img/Sweet", verified = true, prepMinutes = 20, open = StoreOpenInfo("closed", tomorrow7am(), false), topProducts = thumbs("Cake", "Bun", "Cookies"))
  )

  private fun prod(id: String, name: String, price: Double, mrp: Double?, unit: String?, kn: String? = null, available: Boolean = true, variants: Boolean = false, cat: String = "c1") =
    StoreMenuProduct(id, name, "img/$name", price, mrp, unit, null, null, cat, available, nameKn = kn, brand = "Tata", description = "Freshly packed by the shop. Same price as the shop counter.",
      variants = if (variants) listOf(StoreVariant("v1", "500 g", price, true), StoreVariant("v2", "1 kg", price * 1.9, true)) else emptyList())
  private val products = listOf(
    prod("p1", "Toor Dal", 128.0, 150.0, "1 kg", "ತೊಗರಿ ಬೇಳೆ"),
    prod("p2", "Sunflower Oil", 165.0, null, "1 L"),
    prod("p3", "Aashirvaad Atta", 290.0, 320.0, "5 kg", "ಗೋಧಿ ಹಿಟ್ಟು"),
    prod("p4", "Sona Masoori Rice", 62.0, null, null, available = false),
    prod("p5", "Sugar", 46.0, 50.0, "1 kg", "ಸಕ್ಕರೆ"),
    prod("p6", "Groundnuts", 70.0, null, "500 g", variants = true)
  )
  private val menu = StoreMenu("s1", "Sri Balaji Kirana", null, "Main Road, Sindhanur", "Kirana & Grocery", true, 10,
    listOf("c1" to "Staples", "c2" to "Oil & Ghee", "c3" to "Snacks", "c4" to "Personal care"), products, logoUrl = "img/Balaji", isVerified = true)

  private fun phone(content: @androidx.compose.runtime.Composable ColumnScope.() -> Unit) {
    rule.setContent {
      SndmartTheme {
        Column(Modifier.fillMaxSize().background(Color(0xFFF7F6FB)).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
      }
    }
  }

  @Test fun a_stores_home() {
    phone {
      HomePillSearch(value = "", onChange = {}, hint = "Search products in nearby shops", onVoice = {})
      SearchSuggestions(listOf("milk", "toor dal"), listOf("atta", "sugar", "onion"), {}, {})
      Text("Shops near you · 3", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
      ShopFilterRow(setOf(ShopFilter.OPEN_NOW), showFavourites = true) {}
      shops.forEach { s -> ShopCardV2(s, info[s.storeId], cfg, s.storeId == "s1", if (s.isOpen) "50% OFF up to ₹100 · code SND50" else null, {}, {}) }
    }
    rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/storesv2/01_stores_home.png")
  }

  @Test fun b_stores_home_shelves_and_cart() {
    val quick = listOf(
      StoreQuickItem("p5", "Sugar", "img/Sugar", 46.0, 50.0, "1 kg", "s1", "Sri Balaji Kirana", true, false, 1),
      StoreQuickItem("q2", "Tomato", "img/Tomato", 28.0, null, "1 kg", "s2", "Green Leaf Sabzi", true, false, 1),
      StoreQuickItem("q3", "Milk", "img/Milk", 27.0, null, "500 ml", "s1", "Sri Balaji Kirana", true, false, 1),
      StoreQuickItem("q4", "Bread", "img/Bread", 40.0, 45.0, "400 g", "s3", "Sweet Home Bakery", false, false, 1)
    )
    phone {
      QuickItemShelf("Buy again", "From your past shop orders", quick, { if (it.productId == "p5") 2 else 0 }, {}, {}, "buy_again")
      QuickItemShelf("Under ₹99", "Everyday items from open shops near you", quick.reversed(), { 0 }, {}, {}, "under_99")
      StoresErrorCard("Unable to resolve host", {})
      MissingItemChoiceCard(MissingItemChoice.SIMILAR, {})
      StoresCartBar(listOf(CartItem(productId = "p1", vendorId = "s1", quantity = 2), CartItem(productId = "q2", vendorId = "s2", quantity = 1)), {})
    }
    rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/storesv2/02_shelves_error_checkout_cartbar.png")
  }

  @Test fun c_shop_page_open() {
    phone {
      StoreInfoCard(menu, StoreRatingSummary(4.6, 128, mapOf(1 to 2, 2 to 3, 3 to 8, 4 to 30, 5 to 85), emptyList()))
      StoreInfoStrip(menu, 20.0)
      StoreOfferStrip("50% OFF up to ₹100", "SND50")
      FreeDeliveryProgress(159.0, 199.0)
      StoreCategoryTiles(menu, null) {}
      products.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          row.forEach { p -> StoreGridProductCard(p, true, if (p.id == "p1") 2 else 0, p.id == "p4", {}, {}, {}, {}, {}, Modifier.weight(1f)) }
        }
      }
      StoreBottomBar(2, 256.0) {}
    }
    rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/storesv2/03_shop_page_open.png")
  }

  @Test fun d_shop_page_closed() {
    val closed = menu.copy(isOpen = false, open = StoreOpenInfo("closed", tomorrow7am(), false), name = "Sweet Home Bakery", categoryName = "Bakery & Cakes")
    phone {
      StoreHero(closed, {})
      StoreInfoStrip(closed, 20.0)
      ClosedShopNote(closed.open, cfg)
      products.take(3).let { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { p -> StoreGridProductCard(p, true, 0, false, {}, {}, {}, {}, {}, Modifier.weight(1f)) } }
      }
      StoreBottomBar(1, 128.0, "Order for later") {}
    }
    rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/storesv2/04_shop_page_closed.png")
  }

  @Test fun e_product_sheet() {
    rule.setContent {
      SndmartTheme {
        Box(Modifier.fillMaxSize().background(Color(0xFFF7F6FB))) {
          ProductDetailSheet(products[0], products.drop(1), true, { if (it == "p1") 0 else 0 }, { false }, { _, _ -> }, {}, {}, {}, {}, {})
        }
      }
    }
    rule.waitForIdle()
    captureScreenRoboImage("src/test/screenshots/storesv2/05_product_sheet.png")
  }

  @Test fun f_aisle_view() {
    val big = menu.copy(products = (1..4).flatMap { k -> products.map { it.copy(id = it.id + k, categoryId = "c${(k % 4) + 1}") } })
    rule.setContent {
      SndmartTheme {
        StoreAisleView(big, "c2", true, { 0 }, { false }, { _, _ -> }, {}, {}, {}, {}, { StoreBottomBar(3, 410.0) {} }, {})
      }
    }
    rule.waitForIdle()
    captureScreenRoboImage("src/test/screenshots/storesv2/06_aisle_view.png")
  }

  @Test fun g_search_results() {
    phone {
      HomePillSearch(value = "bal", onChange = {}, hint = "Search products in nearby shops")
      ShopNameHits(shops.take(1)) {}
      Text("Products", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
      StoreProductRow(StoreProductHit("p1", "Toor Dal", 128.0, 150.0, "1 kg", 128.0, "kg", "img/Dal", "s1", "Sri Balaji Kirana", 0.8), onAdd = {}) {}
      StoreProductRow(StoreProductHit("p9", "Toor Dal Premium", 139.0, null, "1 kg", 139.0, "kg", "img/Toor", "s3", "Sweet Home Bakery", 2.4, isOpen = false), onAdd = {}) {}
    }
    rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/storesv2/07_search_results.png")
  }
}
