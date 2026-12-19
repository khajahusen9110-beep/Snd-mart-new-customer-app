package com.example.screens

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.painter.Painter
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Simple, original food illustrations drawn in code, used only for screenshots in place of real
 * dish and restaurant photos. Address format: "art://<kind>/<seed>".
 */
class FoodArtPainter(private val kind: String, private val seed: Int) : Painter() {
    override val intrinsicSize: Size = Size.Unspecified

    private val backgrounds = listOf(
        Color(0xFF7C2D12) to Color(0xFFEA580C),
        Color(0xFF14532D) to Color(0xFF65A30D),
        Color(0xFF3B0764) to Color(0xFFA21CAF),
        Color(0xFF7F1D1D) to Color(0xFFDC2626),
        Color(0xFF713F12) to Color(0xFFCA8A04),
        Color(0xFF0C4A6E) to Color(0xFF0891B2),
        Color(0xFF292524) to Color(0xFF78716C)
    )

    override fun DrawScope.onDraw() {
        val rnd = Random(seed * 31 + kind.hashCode())
        val (bgA, bgB) = backgrounds[(seed + kind.length) % backgrounds.size]
        drawRect(Brush.linearGradient(listOf(bgA, bgB), Offset.Zero, Offset(size.width, size.height)))
        // faint table pattern
        val step = size.minDimension / 6f
        var x = -size.height
        while (x < size.width) {
            drawLine(Color.White.copy(alpha = 0.05f), Offset(x, 0f), Offset(x + size.height, size.height), strokeWidth = step / 5f)
            x += step
        }
        val c = Offset(size.width * (0.5f + (rnd.nextFloat() - 0.5f) * 0.1f), size.height * 0.52f)
        val r = min(size.width, size.height) * 0.42f
        when (kind) {
            "pizza" -> pizza(c, r, rnd)
            "burger" -> burger(c, r)
            "dosa" -> { plate(c, r); dosa(c, r) }
            "curry" -> bowl(c, r * 0.9f, Color(0xFFE76F24), cubes = true, rnd = rnd)
            "noodles" -> noodles(c, r)
            "cake" -> { plate(c, r); cake(c, r) }
            "thali" -> { plate(c, r); thali(c, r) }
            "rolls" -> { plate(c, r); rolls(c, r) }
            else -> { plate(c, r); biryani(c, r, rnd) }
        }
    }

    private fun DrawScope.plate(c: Offset, r: Float) {
        drawCircle(Color.Black.copy(alpha = 0.25f), r * 1.02f, c + Offset(r * 0.06f, r * 0.08f))
        drawCircle(Color(0xFFF5F5F4), r, c)
        drawCircle(Color(0xFFE7E5E4), r * 0.82f, c, style = Stroke(r * 0.03f))
    }

    private fun DrawScope.biryani(c: Offset, r: Float, rnd: Random) {
        drawCircle(Color(0xFFF2C14E), r * 0.66f, c)
        repeat(160) {
            val a = rnd.nextFloat() * 6.283f
            val d = rnd.nextFloat() * r * 0.62f
            val p = c + Offset(cos(a) * d, sin(a) * d)
            val col = if (rnd.nextInt(4) == 0) Color(0xFFFFF7E0) else Color(0xFFE9A23B)
            rotate(rnd.nextFloat() * 180f, p) { drawOval(col, p - Offset(r * 0.03f, r * 0.012f), Size(r * 0.06f, r * 0.024f)) }
        }
        repeat(6) {
            val a = rnd.nextFloat() * 6.283f
            val d = rnd.nextFloat() * r * 0.4f
            drawCircle(Color(0xFF8B3A1A), r * 0.11f, c + Offset(cos(a) * d, sin(a) * d))
            drawCircle(Color(0xFFB5541F), r * 0.07f, c + Offset(cos(a) * d - r * 0.02f, sin(a) * d - r * 0.02f))
        }
        repeat(10) {
            val a = rnd.nextFloat() * 6.283f
            val d = rnd.nextFloat() * r * 0.55f
            drawCircle(Color(0xFF2F9E44), r * 0.025f, c + Offset(cos(a) * d, sin(a) * d))
        }
        // lemon wedge and onion rings
        drawArc(Color(0xFFFDE047), 200f, 140f, true, c + Offset(r * 0.45f, -r * 0.75f), Size(r * 0.4f, r * 0.4f))
        drawCircle(Color(0xFFF0ABFC), r * 0.09f, c + Offset(-r * 0.62f, r * 0.45f), style = Stroke(r * 0.025f))
    }

    private fun DrawScope.pizza(c: Offset, r: Float, rnd: Random) {
        drawCircle(Color.Black.copy(alpha = 0.25f), r * 1.02f, c + Offset(r * 0.06f, r * 0.08f))
        drawCircle(Color(0xFFD08C3E), r, c)
        drawCircle(Color(0xFFE85D2A), r * 0.86f, c)
        drawCircle(Color(0xFFFBD38D), r * 0.82f, c)
        repeat(9) {
            val a = it * 0.7f + rnd.nextFloat()
            val d = r * (0.25f + rnd.nextFloat() * 0.45f)
            drawCircle(Color(0xFFB91C1C), r * 0.11f, c + Offset(cos(a) * d, sin(a) * d))
        }
        repeat(14) {
            val a = rnd.nextFloat() * 6.283f
            val d = rnd.nextFloat() * r * 0.75f
            drawCircle(Color(0xFF15803D), r * 0.03f, c + Offset(cos(a) * d, sin(a) * d))
        }
        repeat(4) { i ->
            val a = i * 0.785f
            drawLine(Color(0x55783F04), c - Offset(cos(a) * r * 0.86f, sin(a) * r * 0.86f), c + Offset(cos(a) * r * 0.86f, sin(a) * r * 0.86f), r * 0.02f)
        }
    }

    private fun DrawScope.burger(c: Offset, r: Float) {
        val w = r * 1.6f
        fun layer(y: Float, h: Float, col: Color, round: Float) =
            drawRoundRect(col, Offset(c.x - w / 2, c.y + y), Size(w, h), CornerRadius(round, round))
        drawOval(Color.Black.copy(alpha = 0.25f), Offset(c.x - w * 0.55f, c.y + r * 0.62f), Size(w * 1.1f, r * 0.25f))
        layer(r * 0.35f, r * 0.3f, Color(0xFFC77D32), r * 0.12f)
        layer(r * 0.12f, r * 0.25f, Color(0xFF5B2C12), r * 0.1f)
        layer(r * 0.02f, r * 0.14f, Color(0xFFFACC15), r * 0.05f)
        layer(-r * 0.1f, r * 0.14f, Color(0xFF4ADE80), r * 0.07f)
        layer(-r * 0.18f, r * 0.1f, Color(0xFFEF4444), r * 0.05f)
        drawArc(Color(0xFFD9913F), 180f, 180f, true, Offset(c.x - w / 2, c.y - r * 0.85f), Size(w, r * 1.3f))
        repeat(8) { drawCircle(Color(0xFFFFF4D6), r * 0.03f, Offset(c.x - w * 0.3f + it * w * 0.08f, c.y - r * 0.55f + (it % 2) * r * 0.1f)) }
    }

    private fun DrawScope.dosa(c: Offset, r: Float) {
        val p = Path().apply {
            moveTo(c.x - r * 0.95f, c.y + r * 0.1f)
            lineTo(c.x + r * 0.95f, c.y - r * 0.25f)
            lineTo(c.x + r * 0.9f, c.y + r * 0.25f)
            close()
        }
        drawPath(p, Color(0xFFD4882B))
        drawLine(Color(0xFF9A5B13), Offset(c.x - r * 0.9f, c.y + r * 0.1f), Offset(c.x + r * 0.9f, c.y - r * 0.05f), r * 0.02f)
        drawCircle(Color(0xFFFAFAF9), r * 0.2f, c + Offset(-r * 0.35f, r * 0.5f))
        drawCircle(Color(0xFFE76F24), r * 0.2f, c + Offset(r * 0.2f, r * 0.55f))
        drawCircle(Color(0xFF65A30D), r * 0.14f, c + Offset(r * 0.6f, r * 0.42f))
    }

    private fun DrawScope.bowl(c: Offset, r: Float, food: Color, cubes: Boolean, rnd: Random) {
        drawCircle(Color.Black.copy(alpha = 0.28f), r * 1.02f, c + Offset(r * 0.06f, r * 0.08f))
        drawCircle(Color(0xFF44403C), r, c)
        drawCircle(food, r * 0.85f, c)
        drawCircle(Color.White.copy(alpha = 0.25f), r * 0.25f, c + Offset(-r * 0.3f, -r * 0.3f))
        if (cubes) repeat(7) {
            val a = rnd.nextFloat() * 6.283f
            val d = rnd.nextFloat() * r * 0.55f
            val p = c + Offset(cos(a) * d, sin(a) * d)
            rotate(rnd.nextFloat() * 90f, p) { drawRect(Color(0xFFFFF8E7), p - Offset(r * 0.08f, r * 0.08f), Size(r * 0.16f, r * 0.16f)) }
        }
        drawCircle(Color(0xFF16A34A), r * 0.05f, c + Offset(r * 0.2f, -r * 0.1f))
        drawCircle(Color(0xFF16A34A), r * 0.04f, c + Offset(-r * 0.1f, r * 0.3f))
    }

    private fun DrawScope.noodles(c: Offset, r: Float) {
        drawCircle(Color.Black.copy(alpha = 0.28f), r * 1.02f, c + Offset(r * 0.06f, r * 0.08f))
        drawCircle(Color(0xFFB91C1C), r, c)
        drawCircle(Color(0xFFF59E0B), r * 0.85f, c)
        repeat(9) { i ->
            val path = Path()
            val y0 = c.y - r * 0.6f + i * r * 0.15f
            path.moveTo(c.x - r * 0.7f, y0)
            var xx = c.x - r * 0.7f
            while (xx < c.x + r * 0.7f) {
                path.quadraticBezierTo(xx + r * 0.08f, y0 + (if ((xx / r).toInt() % 2 == 0) r * 0.08f else -r * 0.08f), xx + r * 0.16f, y0)
                xx += r * 0.16f
            }
            drawPath(path, Color(0xFFFDE68A), style = Stroke(r * 0.04f))
        }
        drawCircle(Color(0xFF22C55E), r * 0.06f, c + Offset(r * 0.25f, -r * 0.2f))
        drawCircle(Color(0xFFEF4444), r * 0.06f, c + Offset(-r * 0.3f, r * 0.15f))
    }

    private fun DrawScope.cake(c: Offset, r: Float) {
        val p = Path().apply {
            moveTo(c.x - r * 0.55f, c.y + r * 0.35f)
            lineTo(c.x + r * 0.6f, c.y + r * 0.35f)
            lineTo(c.x + r * 0.6f, c.y - r * 0.2f)
            lineTo(c.x - r * 0.55f, c.y + r * 0.0f)
            close()
        }
        drawPath(p, Color(0xFFF9A8D4))
        drawRect(Color(0xFF7C2D12), Offset(c.x - r * 0.55f, c.y + r * 0.12f), Size(r * 1.15f, r * 0.08f))
        drawCircle(Color(0xFFDC2626), r * 0.1f, c + Offset(r * 0.42f, -r * 0.3f))
    }

    private fun DrawScope.thali(c: Offset, r: Float) {
        val cols = listOf(Color(0xFFE76F24), Color(0xFFFACC15), Color(0xFF65A30D), Color(0xFFB91C1C), Color(0xFFFAFAF9))
        cols.forEachIndexed { i, col ->
            val a = i * 1.2566f - 1.57f
            val p = c + Offset(cos(a) * r * 0.55f, sin(a) * r * 0.55f)
            drawCircle(Color(0xFFA8A29E), r * 0.22f, p)
            drawCircle(col, r * 0.18f, p)
        }
        drawCircle(Color(0xFFFFF7E0), r * 0.22f, c)
    }

    private fun DrawScope.rolls(c: Offset, r: Float) {
        repeat(3) { i ->
            val p = c + Offset((i - 1) * r * 0.45f, (i % 2) * r * 0.1f)
            rotate(-25f, p) {
                drawRoundRect(Color(0xFFD4A373), p - Offset(r * 0.18f, r * 0.5f), Size(r * 0.36f, r * 1.0f), CornerRadius(r * 0.18f))
                drawCircle(Color(0xFF16A34A), r * 0.08f, p - Offset(0f, r * 0.42f))
                drawCircle(Color(0xFFDC2626), r * 0.05f, p - Offset(-r * 0.05f, r * 0.45f))
            }
        }
    }
}

/** "art://biryani/3" -> painter; anything else -> null (keeps the normal placeholder). */
fun foodArtFor(url: String?): Painter? {
    if (url == null || !url.startsWith("art://")) return null
    val parts = url.removePrefix("art://").split("/")
    return FoodArtPainter(parts.getOrElse(0) { "biryani" }, parts.getOrNull(1)?.toIntOrNull() ?: 1)
}
