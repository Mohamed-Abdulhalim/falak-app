package pro.halim.falak.ui

import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pro.halim.falak.Night
import pro.halim.falak.Stage
import pro.halim.falak.data.Fault
import pro.halim.falak.data.Scene
import pro.halim.falak.data.Simulation
import pro.halim.falak.data.Sky
import pro.halim.falak.data.Star

val LocalEager = compositionLocalOf { false }

data class Field(val size: IntSize, val density: Float, val top: Float, val land: Float) {
    private val high = top + 52 * density
    private val low = land - (if (land - top > 380 * density) 100 else 66) * density
    val unit = size.width / 390f

    fun x(star: Star) = star.x * unit
    fun y(star: Star) = y(star.y)
    fun x(x: Float) = x * unit
    fun y(y: Float) = high + (y - 146f) / 250f * (low - high)
}

class Page(val sky: Sky, val fault: Fault?, val night: Night?, val mirrored: Boolean) {
    private val broken = fault?.broken?.let { if (mirrored) Simulation.mirror(it) else it }
    private val fixed = fault?.fixed?.let { if (mirrored) Simulation.mirror(it) else it }

    fun scene(): Scene? = if (night?.stage == Stage.Fixed) fixed else broken
}

@Composable
fun rememberSkies(field: Field?, first: Sky): Map<Sky, Bitmap> {
    val skies = remember { mutableStateMapOf<Sky, Bitmap>() }
    if (field == null) return skies
    val unit = field.unit
    val height = field.size.height / unit
    val horizon = field.land / unit
    val scale = unit.coerceAtMost(2.2f)
    val order = remember { Sky.entries.sortedBy { abs(it.ordinal - first.ordinal) } }
    if (LocalEager.current) {
        remember(field) { order.forEach { skies[it] = SkyPainter.night(it, height, horizon, scale) } }
    } else {
        LaunchedEffect(field) {
            order.forEach { sky ->
                skies[sky] = withContext(Dispatchers.Default) { SkyPainter.night(sky, height, horizon, scale) }
            }
        }
    }
    return skies
}

@Composable
fun SkyView(
    field: Field,
    skies: Map<Sky, Bitmap>,
    level: () -> Float,
    tilt: () -> Offset,
    modifier: Modifier = Modifier,
) {
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
    val target = remember { RectF() }
    val first = remember { SkyPainter.colors(Sky.entries[level().roundToInt().coerceIn(0, Sky.entries.lastIndex)]).map { Color(it) } }
    Canvas(
        modifier.fillMaxSize().graphicsLayer {
            scaleX = 1.03f
            scaleY = 1.03f
            translationX = tilt().x * 5 * density
            translationY = tilt().y * 5 * density
        },
    ) {
        val at = level().coerceIn(0f, Sky.entries.lastIndex.toFloat())
        val low = floor(at).toInt()
        val part = at - low
        target.set(0f, 0f, size.width, size.height)
        val canvas = drawContext.canvas.nativeCanvas
        val here = skies[Sky.entries[low]]
        if (here == null) {
            drawRect(
                Brush.verticalGradient(0f to first[0], 0.62f to first[1], 1f to first[2], endY = field.land),
                size = Size(size.width, field.land),
            )
        }
        val next = if (part > 0.002f) skies[Sky.entries[low + 1]] else null
        if (here != null) {
            paint.alpha = 255
            canvas.drawBitmap(here, null, target, paint)
        }
        if (next != null) {
            paint.alpha = if (here == null) 255 else (part * 255).toInt()
            canvas.drawBitmap(next, null, target, paint)
        }
    }
}

private class Ink {
    val add = PorterDuffXfermode(PorterDuff.Mode.ADD)
    val sprite = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = add }
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        xfermode = add
    }
    val box = RectF()
}

@Composable
fun ConstellationView(
    field: Field,
    pages: List<Page>,
    position: () -> Float,
    running: Boolean,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotion.current
    val shown by rememberUpdatedState(pages)
    var clock by remember { mutableLongStateOf(System.nanoTime()) }
    if (motion && running) {
        LaunchedEffect(Unit) {
            var odd = false
            while (true) {
                withFrameNanos { now ->
                    odd = !odd
                    val at = position()
                    val stage = shown.getOrNull((at + 0.5f).toInt())?.night?.stage
                    if (at != floor(at) || stage != null && (odd || stage != Stage.Idle)) clock = now
                }
            }
        }
    }
    val ink = remember { Ink() }
    Canvas(modifier.fillMaxSize()) {
        val at = position()
        val now = clock
        val canvas = drawContext.canvas.nativeCanvas
        pages.forEachIndexed { index, page ->
            val near = 1 - abs(at - index)
            if (near > 0.02f && page.night != null) {
                canvas.save()
                canvas.translate(0f, (index - at) * size.height)
                drawNight(canvas, ink, field, page, page.night, near, now, motion)
                canvas.restore()
            }
        }
    }
}

private fun drawNight(
    canvas: android.graphics.Canvas,
    ink: Ink,
    field: Field,
    page: Page,
    night: Night,
    alpha: Float,
    now: Long,
    motion: Boolean,
) {
    val fault = page.fault ?: return
    val scene = page.scene() ?: return
    val dp = field.density
    val stage = night.stage
    val length = Simulation.duration(scene)
    val passed = max(0L, now - night.began) / 1e9f
    val time = when {
        stage == Stage.Idle -> -1f
        !motion -> length * 0.55f
        stage == Stage.Running -> passed
        else -> passed % (length + 1.2f)
    }
    val seconds = (now / 1_000_000L % 1_000_000L) / 1000f

    canvas.save()
    scene.stars.forEach { star ->
        val half = (star.name.length * 7.9f + 12) / 2 * dp
        val x = field.x(star)
        val y = field.y(star)
        if (Simulation.labelAbove(star, scene)) canvas.clipOutRect(x - half, y - 46 * dp, x + half, y - 6 * dp)
        else canvas.clipOutRect(x - half, y + 6 * dp, x + half, y + 45 * dp)
    }
    ink.line.shader = null
    ink.line.strokeWidth = 1.3f * dp
    ink.line.color = 0xFFFFFF or ((alpha * 0.42f * 255).toInt() shl 24)
    scene.links.forEach { link ->
        val a = scene.byId.getValue(link.from)
        val b = scene.byId.getValue(link.to)
        val dx = field.x(b) - field.x(a)
        val dy = field.y(b) - field.y(a)
        val d = kotlin.math.hypot(dx, dy)
        val gap = 17 * dp / d
        canvas.drawLine(field.x(a) + dx * gap, field.y(a) + dy * gap, field.x(b) - dx * gap, field.y(b) - dy * gap, ink.line)
    }
    canvas.restore()

    val places = if (time < 0) emptyList() else scene.signals.mapNotNull { s -> Simulation.at(scene, s, time)?.let { s to it } }
    val heat = HashMap<Char, Float>()
    places.forEach { (_, p) ->
        p.waiting?.let { heat[it] = 1f }
        p.arrived?.let { heat[it] = max(heat[it] ?: 0f, exp(-p.since * 1.5f)) }
    }
    scene.stars.forEachIndexed { i, star ->
        val sick = stage == Stage.Broken && star.id == fault.sick
        val fresh = stage == Stage.Fixed && star.id == (fault.added ?: fault.fix)
        val twinkle = if (motion) 1 + 0.07f * sin(seconds * 2.3f + i * 2.1f) + 0.05f * sin(seconds * 5.1f + i) else 1f
        val radius = (25 + (heat[star.id] ?: 0f) * 12 + if (sick) 9 else 0) * twinkle * dp
        val sprite = if (sick) Sprite.sick else if (fresh) Sprite.fresh else Sprite.star
        stamp(canvas, ink, sprite, field.x(star), field.y(star), radius, alpha)
    }
    places.forEach { (signal, p) ->
        val x = field.x(p.x)
        val y = field.y(p.y)
        val color = if (signal.bad) 0xFF603C else 0x96D6FF
        if (p.moving > 0) {
            val vx = p.dx * field.unit
            val vy = field.y(p.y + p.dy) - y
            val norm = 46 * p.moving * dp / kotlin.math.hypot(vx, vy)
            ink.line.strokeWidth = 3.4f * dp
            ink.line.color = -1
            ink.line.alpha = (alpha * 255).toInt()
            ink.line.shader = LinearGradient(x, y, x - vx * norm, y - vy * norm, color or (0xF2 shl 24), color, Shader.TileMode.CLAMP)
            canvas.drawLine(x, y, x - vx * norm, y - vy * norm, ink.line)
            ink.line.shader = null
        }
        if (p.waiting != null) {
            ink.line.strokeWidth = 2 * dp
            ink.line.color = color or ((alpha * 217).toInt() shl 24)
            ink.box.set(x - 17 * dp, y - 17 * dp, x + 17 * dp, y + 17 * dp)
            canvas.drawArc(ink.box, seconds * 172f % 360f, 110f, false, ink.line)
        }
        if (p.arrived == null || signal.stay) {
            stamp(canvas, ink, if (signal.bad) Sprite.alarm else Sprite.signal, x, y, 17 * dp, alpha)
        }
        if (motion && p.arrived != null && p.since < 1.1f) {
            ink.line.strokeWidth = 1.6f * dp
            ink.line.color = color or ((alpha * (1 - p.since / 1.1f) * 255).toInt() shl 24)
            canvas.drawCircle(x, y, (10 + p.since * 34) * dp, ink.line)
        }
    }
}

private fun stamp(canvas: android.graphics.Canvas, ink: Ink, sprite: Bitmap, x: Float, y: Float, radius: Float, alpha: Float) {
    ink.box.set(x - radius, y - radius, x + radius, y + radius)
    ink.sprite.alpha = (alpha * 255).toInt()
    canvas.drawBitmap(sprite, null, ink.box, ink.sprite)
}

@Composable
fun fieldOf(size: IntSize, top: Float, text: Float): Field? =
    if (size.height == 0 || top == 0f) null else Field(size, LocalDensity.current.density, top, size.height - text)
