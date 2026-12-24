package pro.halim.falak.ui

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pro.halim.falak.data.Fault
import pro.halim.falak.data.Pack
import pro.halim.falak.data.Progress
import pro.halim.falak.data.Scheduler
import pro.halim.falak.data.Sky

private val Shade = Color(0xFF05070E)

private object Chart {
    val spots = listOf(92 to 96, 262 to 62, 306 to 178, 150 to 212, 84 to 316, 268 to 332)
    const val STEP = 505

    fun top(sky: Sky) = 100 + (Sky.entries.lastIndex - sky.ordinal) * STEP
    fun x(index: Int) = spots[index % spots.size].first
    fun y(sky: Sky, index: Int) = top(sky) + 24 + spots[index % spots.size].second + index / spots.size * 400
    fun left(index: Int) = (x(index) - 70).coerceIn(8, 242)
}

@Composable
fun MapScreen(
    pack: Pack,
    progress: Progress,
    updating: Boolean,
    updateNote: String?,
    onOpen: (Fault) -> Unit,
    onResize: (Int) -> Unit,
    onRetest: () -> Unit,
    onUpdate: () -> Unit,
    onClose: () -> Unit,
) {
    val lit = progress.lit
    val next = pack.faults.firstOrNull { it.id !in lit }
    val groups = Sky.entries.map { sky -> sky to pack.faults.filter { it.sky == sky }.take(Chart.spots.size) }
    val density = LocalDensity.current.density
    val scroll = rememberScrollState(((Chart.top(next?.sky ?: Sky.Desert) - 136) * density).toInt().coerceAtLeast(0))
    BoxWithConstraints(Modifier.fillMaxSize().background(Sky.City.land)) {
        val unit = maxWidth.value / 390f
        val scale = (unit * density).coerceAtMost(2f)
        val eager = LocalEager.current
        var tiles by remember { mutableStateOf<List<Bitmap>>(if (eager) SkyPainter.mapTiles(scale) else emptyList()) }
        if (!eager) LaunchedEffect(Unit) { tiles = withContext(Dispatchers.Default) { SkyPainter.mapTiles(scale) } }
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Box(Modifier.fillMaxWidth().height((SkyPainter.MAP_HORIZON * unit).dp)) {
                val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
                val target = remember { RectF() }
                Canvas(Modifier.fillMaxSize()) {
                    val canvas = drawContext.canvas.nativeCanvas
                    val px = unit * density
                    val tall = SkyPainter.MAP_TILE * px
                    val from = scroll.value.toFloat()
                    tiles.forEachIndexed { i, tile ->
                        if ((i + 1) * tall >= from && i * tall <= from + scroll.viewportSize) {
                            target.set(0f, i * tall, size.width, (i + 1) * tall)
                            canvas.drawBitmap(tile, null, target, paint)
                        }
                    }
                    groups.forEach { (sky, faults) ->
                        canvas.save()
                        faults.forEachIndexed { i, fault ->
                            val left = Chart.left(i) * px
                            val top = (Chart.y(sky, i) + 17) * px
                            canvas.clipOutRect(left + 6 * px, top, left + 134 * px, top + (if (fault.name.length > 17) 42 else 24) * px)
                        }
                        faults.indices.drop(1).forEach { i ->
                            drawLine(
                                Color.White.copy(alpha = if (faults[i].id in lit) 0.6f else 0.22f),
                                Offset(Chart.x(i - 1) * px, Chart.y(sky, i - 1) * px),
                                Offset(Chart.x(i) * px, Chart.y(sky, i) * px),
                                1.2f * density,
                            )
                        }
                        canvas.restore()
                        faults.forEachIndexed { i, fault ->
                            val x = Chart.x(i) * px
                            val y = Chart.y(sky, i) * px
                            val sprite = if (fault.id in lit) Sprite.star else if (fault == next) Sprite.fresh else null
                            if (sprite == null) {
                                drawCircle(Color.White.copy(alpha = 0.75f), 2 * density, Offset(x, y))
                            } else {
                                val r = 27 * density
                                target.set(x - r, y - r, x + r, y + r)
                                canvas.drawBitmap(sprite, null, target, paint)
                            }
                        }
                    }
                }
                groups.forEach { (sky, faults) ->
                    Row(
                        Modifier.offset(y = (Chart.top(sky) * unit).dp).fillMaxWidth().padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(sky.label, style = Type.title, color = Tone.light, modifier = Modifier.weight(1f).semantics { heading() })
                        Text("${faults.count { it.id in lit }} of ${faults.size}", style = Type.label, color = Color.White)
                    }
                    faults.forEachIndexed { i, fault ->
                        val on = fault.id in lit
                        val now = fault == next
                        Box(
                            Modifier.offset((Chart.left(i) * unit).dp, ((Chart.y(sky, i) - 26) * unit).dp).size((140 * unit).dp, 88.dp)
                                .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) { onOpen(fault) }
                                .semantics { stateDescription = if (on) "Lit" else if (now) "Next" else "Not lit yet" },
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Text(
                                fault.name,
                                style = Type.star.copy(fontWeight = if (on || now) FontWeight.SemiBold else FontWeight.Normal),
                                color = if (now) Tone.fresh else Color.White,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 45.dp),
                            )
                        }
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("How many a night", style = Type.brand, color = Tone.light, modifier = Modifier.semantics { heading() })
                Dropdown(
                    current = nightly(progress.size),
                    options = Scheduler.sizes.map { it.toString() to nightly(it) },
                    onSelect = { onResize(it.toInt()) },
                )
                Text("Old ones come back on top of these, two at most. A change starts tomorrow.", style = Type.small, color = Tone.light)
                Text("New faults", style = Type.brand, color = Tone.light, modifier = Modifier.padding(top = 22.dp).semantics { heading() })
                Text("Falak works offline and never updates by itself. It only goes online when you tap this.", style = Type.read, color = Tone.light)
                FillAction(if (updating) "Checking" else "Update faults", onClick = onUpdate)
                Text(
                    updateNote ?: "Pack ${pack.version}, ${pack.faults.size} faults.",
                    style = Type.small,
                    color = Tone.light,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                Text("Your level", style = Type.brand, color = Tone.light, modifier = Modifier.padding(top = 22.dp).semantics { heading() })
                Text("Take the questions again if the faults feel too easy or too hard. Stars you’ve fixed stay lit.", style = Type.read, color = Tone.light)
                LineAction("Find my sky again", onClick = onRetest)
            }
        }
        Box(Modifier.fillMaxWidth().height(132.dp).background(Brush.verticalGradient(0f to Shade, 0.62f to Shade.copy(alpha = 0.94f), 1f to Color.Transparent)))
        Header("${pack.faults.count { it.id in lit }} of ${pack.faults.size}", "Close", onClose)
    }
}

private fun nightly(count: Int) = if (count == 1) "1 new fault" else "$count new faults"
