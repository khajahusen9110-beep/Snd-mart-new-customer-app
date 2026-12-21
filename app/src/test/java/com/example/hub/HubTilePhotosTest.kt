package com.example.hub

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import coil.Coil
import coil.ImageLoader
import coil.decode.DataSource
import coil.intercept.Interceptor
import coil.request.ImageResult
import coil.request.SuccessResult
import com.example.data.model.City
import com.example.data.remote.SupabaseApi
import com.example.data.remote.SupabaseClient
import com.example.data.repository.MarketRepository
import com.example.data.repository.SndmartRepository
import com.example.data.session.UserSessionManager
import com.example.ui.screens.hub.*
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

private const val CITY = "a5cd2248-f0f9-41b4-ad54-a31293a8257f"

/** Photos on the home section tiles: which photo wins, and how the tiles look with photos. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class HubTilePhotosTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var session: UserSessionManager
    private lateinit var repo: SndmartRepository
    @Volatile private var tileRows = "[]"
    @Volatile private var lastQuery: HttpUrl? = null

    @Before fun setup() {
        val fake = OkHttpClient.Builder().addInterceptor { chain ->
            val u = chain.request().url
            val body = if (u.encodedPath.endsWith("/hub_tile_images")) { lastQuery = u; tileRows } else "[]"
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://fake.example/").client(fake)
            .addConverterFactory(MoshiConverterFactory.create(SupabaseClient.moshi)).build().create(SupabaseApi::class.java)
        val f = SupabaseClient::class.java.getDeclaredField("api\$delegate"); f.isAccessible = true
        val lz = f.get(SupabaseClient)!!
        lz.javaClass.getDeclaredField("_value").apply { isAccessible = true; set(lz, api) }
        lz.javaClass.getDeclaredField("initializer").apply { isAccessible = true; set(lz, null) }
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        session = UserSessionManager(ctx)
        session.setSelectedCity(City(id = CITY, name = "Sindhanur", state = "Karnataka"))
        repo = SndmartRepository(api = api, sessionManager = session)
    }

    @After fun tearDown() = Coil.reset()

    @Test fun cityPhotoWinsOverEveryCityPhoto() = runBlocking {
        tileRows = """[
          {"section":"jobs","image_url":"https://cdn.example/all-jobs.jpg","city_id":null},
          {"section":"jobs","image_url":"https://cdn.example/sindhanur-jobs.jpg","city_id":"$CITY"},
          {"section":"food","image_url":"https://cdn.example/all-food.jpg","city_id":null},
          {"section":"property","image_url":"http://not-https.example/p.jpg","city_id":"$CITY"}]"""
        val m = MarketRepository.hubTileImages(CITY)
        assertEquals("https://cdn.example/sindhanur-jobs.jpg", m["jobs"])
        assertEquals("https://cdn.example/all-food.jpg", m["food"])
        assertEquals(null, m["property"]) // only https photos are used
        assertEquals("(city_id.is.null,city_id.eq.$CITY)", lastQuery?.queryParameter("or"))
    }

    @Test fun noTableYetMeansNoPhotos() = runBlocking {
        tileRows = """{"code":"PGRST205","message":"Could not find the table"}"""
        assertEquals(emptyMap<String, String>(), MarketRepository.hubTileImages(CITY))
    }

    @Test fun keys() {
        assertEquals("second_hand", HubSection.SecondHand.photoKey)
        assertEquals("jobs", HubSection.Jobs.photoKey)
    }

    @Test fun tilesWithPhotos() {
        // stand-in pictures: a colour per section, drawn here so the test needs no network
        val colors = mapOf("food" to (0xFFE8743B to 0xFF9C2F1A), "stores" to (0xFF4CAF50 to 0xFF1B5E20), "jobs" to (0xFF42A5F5 to 0xFF0D47A1),
            "property" to (0xFFFFB300 to 0xFFE65100), "second_hand" to (0xFF9575CD to 0xFF4527A0))
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Coil.setImageLoader(ImageLoader.Builder(ctx).components {
            add(object : Interceptor {
                override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
                    val key = chain.request.data.toString().substringAfterLast('/').substringBefore('.')
                    val (a, b) = colors[key] ?: (0xFF888888 to 0xFF444444)
                    val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
                    val c = Canvas(bmp)
                    c.drawRect(0f, 0f, 256f, 256f, Paint().apply { shader = LinearGradient(0f, 0f, 256f, 256f, a.toInt(), b.toInt(), Shader.TileMode.CLAMP) })
                    val p = Paint().apply { color = android.graphics.Color.WHITE; alpha = 90 }
                    c.drawCircle(70f, 80f, 46f, p); c.drawCircle(190f, 170f, 70f, p)
                    return SuccessResult(BitmapDrawable(ctx.resources, bmp), chain.request, DataSource.MEMORY)
                }
            })
        }.build())
        val photos = colors.keys.associateWith { "https://cdn.example/$it.jpg" }
        val noop = HubActions({}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {}, {})
        rule.setContent { HubHomeScreen(repo, noop, HubTiles(storesAreShops = true, helper = true), preview = HubPreviewData(tileImages = photos)) }
        rule.mainClock.advanceTimeBy(1500); rule.waitForIdle()
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/hub/10_hub_tiles_with_photos.png")
    }
}
