package pro.halim.falak.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import pro.halim.falak.data.Sky

class Dice(private var seed: Long) {
    fun next(): Float {
        seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
        return (seed / 4294967296.0).toFloat()
    }
}

object Noise {
    private val grid = Dice(7).let { dice -> FloatArray(4096) { dice.next() } }

    private fun cell(x: Int, y: Int) = grid[((y and 63) shl 6) or (x and 63)]

    private fun smooth(x: Float, y: Float): Float {
        val a = floor(x).toInt()
        val b = floor(y).toInt()
        val u = x - a
        val v = y - b
        val s = u * u * (3 - 2 * u)
        val t = v * v * (3 - 2 * v)
        val top = cell(a, b) * (1 - s) + cell(a + 1, b) * s
        val low = cell(a, b + 1) * (1 - s) + cell(a + 1, b + 1) * s
        return top * (1 - t) + low * t
    }

    fun at(x: Float, y: Float) =
        smooth(x, y) * 0.5f + smooth(x * 2.1f + 9, y * 2.1f) * 0.26f + smooth(x * 4.3f, y * 4.3f + 5) * 0.15f + smooth(x * 8.7f + 3, y * 8.7f) * 0.09f
}

object Sprite {
    private const val HALF = 96f

    val star = make(255, 240, 214, true)
    val fresh = make(120, 255, 214, true)
    val sick = make(255, 86, 52, true)
    val signal = make(150, 214, 255, false)
    val alarm = make(255, 96, 60, false)

    private fun make(r: Int, g: Int, b: Int, spikes: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap((HALF * 2).toInt(), (HALF * 2).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val brush = SkyBrush()
        brush.glow(canvas, HALF, HALF, HALF, r, g, b, if (spikes) 0.8f else 0.95f)
        if (spikes) brush.spikes(canvas, HALF, HALF, HALF * 0.8f, r, g, b)
        brush.dot(canvas, HALF, HALF, HALF / if (spikes) 8f else 6.8f, 255, 255, 255, 1f)
        return bitmap
    }
}

class SkyBrush {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }

    private fun tint(r: Int, g: Int, b: Int, a: Float) =
        ((a.coerceIn(0f, 1f) * 255).toInt() shl 24) or (r shl 16) or (g shl 8) or b

    fun glow(canvas: Canvas, x: Float, y: Float, radius: Float, r: Int, g: Int, b: Int, power: Float) {
        paint.shader = RadialGradient(
            x, y, radius,
            intArrayOf(tint(r, g, b, power), tint(r, g, b, power * 0.42f), tint(r, g, b, power * 0.1f), tint(r, g, b, 0f)),
            floatArrayOf(0f, 0.18f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(x - radius, y - radius, x + radius, y + radius, paint)
        paint.shader = null
    }

    fun spikes(canvas: Canvas, x: Float, y: Float, length: Float, r: Int, g: Int, b: Int) {
        val colors = intArrayOf(tint(r, g, b, 0f), tint(r, g, b, 0.75f), tint(r, g, b, 0f))
        val half = length / 32f
        paint.shader = LinearGradient(x - length, y, x + length, y, colors, null, Shader.TileMode.CLAMP)
        canvas.drawRect(x - length, y - half, x + length, y + half, paint)
        paint.shader = LinearGradient(x, y - length, x, y + length, colors, null, Shader.TileMode.CLAMP)
        canvas.drawRect(x - half, y - length, x + half, y + length, paint)
        paint.shader = null
    }

    fun dot(canvas: Canvas, x: Float, y: Float, radius: Float, r: Int, g: Int, b: Int, alpha: Float) {
        paint.color = tint(r, g, b, alpha)
        canvas.drawCircle(x, y, radius, paint)
    }
}

object SkyPainter {
    const val WIDTH = 390f
    private const val QUIET = 84f
    const val MAP_HORIZON = 2200f
    const val MAP_TILE = 550f

    private class Air(val top: FloatArray, val mid: FloatArray, val low: FloatArray, val stars: Int, val way: Float)

    private val air = mapOf(
        Sky.City to Air(rgb(74, 44, 58), rgb(132, 66, 58), rgb(226, 138, 74), 26, 0f),
        Sky.Town to Air(rgb(22, 48, 78), rgb(46, 82, 108), rgb(214, 142, 112), 150, 0f),
        Sky.Village to Air(rgb(6, 30, 42), rgb(12, 62, 72), rgb(92, 166, 146), 420, 0.5f),
        Sky.Desert to Air(rgb(5, 7, 14), rgb(10, 18, 28), rgb(44, 84, 72), 1100, 1f),
    )
    fun colors(sky: Sky): IntArray = air.getValue(sky).let { a ->
        listOf(a.top, a.mid, a.low).map { (255 shl 24) or (it[0].toInt() shl 16) or (it[1].toInt() shl 8) or it[2].toInt() }.toIntArray()
    }

    private val tints = arrayOf(intArrayOf(255, 214, 176), intArrayOf(255, 241, 222), intArrayOf(236, 242, 255), intArrayOf(196, 216, 255))

    fun night(sky: Sky, height: Float, horizon: Float, scale: Float): Bitmap {
        val a = air.getValue(sky)
        val dice = Dice(41L + sky.ordinal)
        val small = haze((WIDTH / 2).toInt(), (height / 2).toInt()) { i, j, out ->
            val x = i * 2f
            val y = j * 2f
            val t = y / horizon
            if (t < 0.62f) blend(a.top, a.mid, step(0f, 0.62f, t), out)
            else blend(a.mid, a.low, ((t - 0.62f) / 0.38f).coerceAtMost(1f).pow(1.7f), out)
            shade(out, 1 + (Noise.at(x * 0.008f + sky.ordinal * 5, y * 0.02f) - 0.5f) * 0.34f)
            if (a.way > 0) gas(out, x, y, a.way * (1 - step(0.62f, 1f, t)), horizon)
            dice
        }
        val bitmap = Bitmap.createBitmap((WIDTH * scale).toInt(), (height * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        canvas.drawBitmap(small, null, RectF(0f, 0f, WIDTH, height), Paint(Paint.FILTER_BITMAP_FLAG))
        dust(canvas, dice, a.stars, 0f, horizon, a.way > 0, horizon, QUIET)
        land(canvas, sky, horizon, height, dice)
        return bitmap
    }

    private val mapStops = floatArrayOf(0f, 0.2f, 0.36f, 0.5f, 0.62f, 0.74f, 0.86f, 1f)
    private val mapColors = arrayOf(
        rgb(5, 7, 14), rgb(8, 14, 26), rgb(6, 34, 46), rgb(12, 58, 70), rgb(26, 58, 88), rgb(44, 62, 88), rgb(92, 52, 62), rgb(196, 104, 62),
    )

    fun mapTiles(scale: Float): List<Bitmap> {
        val q = 3
        val reach = MAP_HORIZON * 0.62f
        val dice = Dice(5)
        val small = haze((WIDTH / q).toInt(), (MAP_HORIZON / q).toInt()) { i, j, out ->
            val x = i * q.toFloat()
            val y = j * q.toFloat()
            val t = y / MAP_HORIZON
            var k = 0
            while (k < mapStops.size - 2 && t > mapStops[k + 1]) k++
            blend(mapColors[k], mapColors[k + 1], step(mapStops[k], mapStops[k + 1], t), out)
            shade(out, 1 + (Noise.at(x * 0.008f, y * 0.012f) - 0.5f) * 0.3f)
            gas(out, x, y, 1 - step(0.16f, 0.6f, t), reach)
            dice
        }
        return (0 until (MAP_HORIZON / MAP_TILE).toInt()).map { index ->
            val bitmap = Bitmap.createBitmap((WIDTH * scale).toInt(), (MAP_TILE * scale).toInt(), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val stars = Dice(99)
            canvas.scale(scale, scale)
            canvas.translate(0f, -index * MAP_TILE)
            canvas.drawBitmap(small, null, RectF(0f, 0f, WIDTH, MAP_HORIZON), Paint(Paint.FILTER_BITMAP_FLAG))
            dust(canvas, stars, 1500, 0f, 560f, true, reach)
            dust(canvas, stars, 460, 480f, 1100f, true, reach)
            dust(canvas, stars, 150, 1000f, 1650f, false, 1f)
            dust(canvas, stars, 34, 1600f, 2150f, false, 1f)
            land(canvas, Sky.City, MAP_HORIZON, MAP_HORIZON, stars)
            bitmap
        }
    }

    private inline fun haze(w: Int, h: Int, color: (Int, Int, FloatArray) -> Dice): Bitmap {
        val pixels = IntArray(w * h)
        val out = FloatArray(3)
        for (j in 0 until h) for (i in 0 until w) {
            val grain = color(i, j, out).next() * 1.6f - 0.8f
            pixels[j * w + i] = (255 shl 24) or (channel(out[0] + grain) shl 16) or (channel(out[1] + grain) shl 8) or channel(out[2] + grain)
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun channel(v: Float) = (v + 0.5f).toInt().coerceIn(0, 255)

    private fun rgb(r: Int, g: Int, b: Int) = floatArrayOf(r.toFloat(), g.toFloat(), b.toFloat())

    private fun blend(a: FloatArray, b: FloatArray, t: Float, out: FloatArray) {
        for (i in 0..2) out[i] = a[i] + (b[i] - a[i]) * t
    }

    private fun shade(out: FloatArray, by: Float) {
        for (i in 0..2) out[i] *= by
    }

    private fun step(a: Float, b: Float, x: Float): Float {
        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }

    private fun band(y: Float, height: Float) = 330 - y / height * 250

    private fun gas(out: FloatArray, x: Float, y: Float, way: Float, height: Float) {
        if (way <= 0f) return
        val off = (x - band(y, height)) * 0.92f
        val spread = exp(-off * off / 5200f)
        if (spread < 0.004f) return
        val core = spread * (0.35f + Noise.at(x * 0.021f + 3, y * 0.021f) * 1.15f)
        val lane = step(0.5f, 0.68f, Noise.at(x * 0.034f + 20, y * 0.026f + 8)) * exp(-(off + 8) * (off + 8) / 1500f)
        val warm = step(0.35f, 0.7f, Noise.at(x * 0.012f, y * 0.012f + 30))
        val light = core * 0.62f * way * (1 - lane * 0.82f)
        out[0] += (92 + 104 * warm) * light
        out[1] += (104 + 54 * warm) * light
        out[2] += (138 - 10 * warm) * light
    }

    private fun dust(canvas: Canvas, dice: Dice, count: Int, from: Float, to: Float, way: Boolean, height: Float, quiet: Float = 0f) {
        val brush = SkyBrush()
        repeat(count) {
            var x = dice.next() * WIDTH
            var y = from + dice.next() * (to - from)
            if (way && dice.next() < 0.5f) {
                y = from + dice.next() * (to - from)
                x = band(y, height) + (dice.next() + dice.next() + dice.next() - 1.5f) * 105
            }
            val m = dice.next().pow(5)
            val fade = if (y > to - 130) ((to - y) / 130).coerceAtLeast(0f) else if (y < quiet) 0.25f else 1f
            val alpha = (0.26f + dice.next() * 0.5f) * fade
            val tint = tints[(dice.next() * 4).toInt().coerceAtMost(3)]
            brush.dot(canvas, x, y, 0.32f + m * 1.15f, tint[0], tint[1], tint[2], alpha)
            if (m > 0.55f) brush.glow(canvas, x, y, 5 + m * 7, tint[0], tint[1], tint[2], 0.3f * fade)
        }
    }

    private fun land(canvas: Canvas, sky: Sky, y: Float, bottom: Float, dice: Dice) {
        val ground = when (sky) {
            Sky.City -> 0xFF2A1419.toInt()
            Sky.Town -> 0xFF12202F.toInt()
            Sky.Village -> 0xFF071A1D.toInt()
            Sky.Desert -> 0xFF211B15.toInt()
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ground }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ground
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val lamp = Paint()
        canvas.drawRect(0f, y - 1, WIDTH, bottom + 1, fill)
        when (sky) {
            Sky.City -> {
                var x = -6f
                while (x < WIDTH) {
                    val w = 22 + dice.next() * 34
                    val h = 16 + dice.next() * 50
                    canvas.drawRect(x, y - h, x + w + 1, y + 1, fill)
                    if (dice.next() > 0.4f) canvas.drawRect(x + w * 0.2f, y - h - 7, x + w * 0.5f, y - h + 1, fill)
                    if (dice.next() > 0.5f) {
                        val mast = x + w * 0.75f
                        line.strokeWidth = 1.2f
                        canvas.drawLine(mast, y - h, mast, y - h - 9, line)
                        canvas.drawArc(RectF(mast - 6, y - h - 16, mast + 4, y - h - 6), 20f, 158f, false, fill)
                    }
                    var a = 5f
                    while (a < w - 5) {
                        var b = 7f
                        while (b < h - 3) {
                            if (dice.next() > 0.72f) {
                                lamp.color = ((0.35f + dice.next() * 0.5f) * 255).toInt() shl 24 or 0xFFC478
                                canvas.drawRect(x + a, y - h + b, x + a + 2.6f, y - h + b + 3.8f, lamp)
                            }
                            b += 10
                        }
                        a += 8
                    }
                    x += w
                }
            }
            Sky.Town -> {
                lamp.color = 0xCCFFCE8C.toInt()
                val houses = floatArrayOf(
                    -4f, 40f, 13f, 30f, 26f, 22f, 58f, 44f, 10f, 120f, 34f, 17f, 150f, 22f, 28f, 174f, 40f, 12f,
                    238f, 30f, 20f, 264f, 48f, 11f, 308f, 24f, 25f, 330f, 34f, 14f, 366f, 30f, 19f,
                )
                for (k in 0 until houses.size / 3) {
                    val x = houses[k * 3]
                    val w = houses[k * 3 + 1]
                    val h = houses[k * 3 + 2]
                    canvas.drawRect(x, y - h, x + w, y + 1, fill)
                    if (k % 3 == 1) canvas.drawRect(x + 6, y - h - 6, x + 14, y - h + 1, fill)
                    if (k % 2 == 1) canvas.drawRect(x + w * 0.55f, y - h + 5, x + w * 0.55f + 2.8f, y - h + 9, lamp)
                }
                palm(canvas, line, 108f, y, 46f, 5f)
                palm(canvas, line, 222f, y, 58f, -7f)
                palm(canvas, line, 232f, y, 36f, 6f)
                palm(canvas, line, 298f, y, 40f, -4f)
            }
            Sky.Village -> {
                val hill = Path().apply { moveTo(0f, y) }
                var x = 0f
                while (x <= WIDTH) {
                    hill.lineTo(x, y - 5 - Noise.at(x * 0.012f, 3f) * 24)
                    x += 6
                }
                hill.lineTo(WIDTH, y)
                canvas.drawPath(hill, fill)
                palm(canvas, line, 34f, y - 8, 58f, 7f)
                palm(canvas, line, 58f, y - 8, 42f, -5f)
                palm(canvas, line, 318f, y - 8, 64f, -8f)
                palm(canvas, line, 346f, y - 8, 46f, 6f)
                palm(canvas, line, 366f, y - 8, 34f, 3f)
            }
            Sky.Desert -> {
                val dune = Path().apply { moveTo(0f, y) }
                var x = 0f
                while (x <= WIDTH) {
                    dune.lineTo(x, y - 4 - 15 * sin(x * 0.0088f + 0.5f).pow(2))
                    x += 4
                }
                dune.lineTo(WIDTH, y)
                canvas.drawPath(dune, fill)
                rock(canvas, fill, 62f, y - 6, 1f)
                rock(canvas, fill, 306f, y - 6, 1.35f)
                rock(canvas, fill, 352f, y - 6, 0.6f)
            }
        }
    }

    private fun palm(canvas: Canvas, line: Paint, x: Float, y: Float, h: Float, lean: Float) {
        line.strokeWidth = h * 0.045f
        canvas.drawPath(Path().apply { moveTo(x, y); quadTo(x + lean * 0.2f, y - h * 0.5f, x + lean, y - h) }, line)
        line.strokeWidth = h * 0.032f
        val e = h * 0.42f
        val top = x + lean
        repeat(9) { k ->
            val a = (PI * (1.08 + k * 0.105)).toFloat()
            canvas.drawPath(
                Path().apply {
                    moveTo(top, y - h)
                    quadTo(top + cos(a) * e * 0.7f, y - h + sin(a) * e * 0.75f, top + cos(a) * e, y - h + sin(a) * e * 0.2f + e * 0.26f)
                },
                line,
            )
        }
    }

    private fun rock(canvas: Canvas, fill: Paint, x: Float, b: Float, k: Float) {
        canvas.drawPath(
            Path().apply {
                moveTo(x - 13 * k, b + 4)
                quadTo(x - 5 * k, b - 14 * k, x - 7 * k, b - 24 * k)
                quadTo(x - 27 * k, b - 30 * k, x - 21 * k, b - 41 * k)
                quadTo(x - 4 * k, b - 54 * k, x + 17 * k, b - 45 * k)
                quadTo(x + 28 * k, b - 34 * k, x + 9 * k, b - 25 * k)
                quadTo(x + 6 * k, b - 12 * k, x + 15 * k, b + 4)
                close()
            },
            fill,
        )
    }
}
