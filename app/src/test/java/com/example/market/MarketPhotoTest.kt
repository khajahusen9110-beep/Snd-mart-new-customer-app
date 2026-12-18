package com.example.market

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.example.util.MARKET_PHOTO_MAX_BYTES
import com.example.util.fitBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class MarketPhotoTest {
  /** A busy picture like a phone photo: a gradient, many shapes and a little noise. */
  private fun photoLike(w: Int, h: Int): Bitmap {
    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(b)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), Color.rgb(40, 90, 160), Color.rgb(240, 200, 120), Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p); p.shader = null
    val r = Random(7)
    repeat(250) {
      p.color = Color.rgb(r.nextInt(256), r.nextInt(256), r.nextInt(256))
      c.drawCircle(r.nextInt(w).toFloat(), r.nextInt(h).toFloat(), r.nextInt(8, 90).toFloat(), p)
    }
    return b
  }

  @Test fun a_big_photo_ends_up_under_50_kb_and_still_opens() {
    val out = fitBitmap(photoLike(3000, 2250), MARKET_PHOTO_MAX_BYTES)
    assertTrue("size was ${out.size}", out.size <= MARKET_PHOTO_MAX_BYTES)
    val back = BitmapFactory.decodeByteArray(out, 0, out.size)
    assertNotNull(back)
    assertTrue(back.width >= 400)
    println("PHOTO 3000x2250 -> ${out.size} bytes, ${back.width}x${back.height}")
  }

  @Test fun a_small_simple_photo_keeps_its_size() {
    val src = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888).also { it.eraseColor(Color.rgb(20, 120, 60)) }
    val out = fitBitmap(src, MARKET_PHOTO_MAX_BYTES)
    val back = BitmapFactory.decodeByteArray(out, 0, out.size)
    assertEquals(300, back.width)
    assertTrue(out.size < 5_000)
  }
}
