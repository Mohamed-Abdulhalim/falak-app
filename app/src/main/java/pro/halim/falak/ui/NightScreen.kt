package pro.halim.falak.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import pro.halim.falak.FalakViewModel
import pro.halim.falak.Night
import pro.halim.falak.Stage
import pro.halim.falak.data.Entry
import pro.halim.falak.data.Fault
import pro.halim.falak.data.Simulation
import pro.halim.falak.data.Sky

@Composable
fun textHeight(): Float {
    val density = LocalDensity.current
    val compact = LocalConfiguration.current.screenHeightDp < 700
    return with(density) { (if (compact) 272.dp else 312.dp).toPx() } + WindowInsets.navigationBars.getBottom(density)
}

@Composable
fun NightScreen(
    model: FalakViewModel,
    entries: List<Entry>,
    visiting: Boolean,
    covered: Boolean,
    onWhy: (Fault) -> Unit,
    onSide: () -> Unit,
) {
    val pack = model.pack
    val progress = model.progress
    val rest = pack.faults.firstOrNull { it.id !in progress.lit }?.sky ?: Sky.Desert
    val pages = remember(entries, pack, visiting, if (visiting) null else rest) {
        entries.map {
            val fault = pack.byId.getValue(it.id)
            Page(fault.sky, fault, model.night(it, visiting), it.recall)
        } + if (visiting) emptyList() else listOf(Page(entries.lastOrNull()?.let { pack.byId.getValue(it.id).sky } ?: rest, null, null, false))
    }
    val pager = rememberPagerState(initialPage = if (visiting) 0 else progress.position.coerceIn(0, pages.lastIndex)) { pages.size }
    val tilt = rememberTilt()
    var screen by remember { mutableStateOf(IntSize.Zero) }
    var header by remember { mutableFloatStateOf(0f) }
    val field = fieldOf(screen, header, textHeight())
    val skies = rememberSkies(field, pages[pager.currentPage.coerceAtMost(pages.lastIndex)].sky)
    if (!visiting) {
        LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect(model::visit) }
    }
    fun position() = pager.currentPage + pager.currentPageOffsetFraction
    fun level(): Float {
        val at = position().coerceIn(0f, pages.lastIndex.toFloat())
        val low = floor(at).toInt()
        val a = pages[low].sky.ordinal
        val b = pages[(low + 1).coerceAtMost(pages.lastIndex)].sky.ordinal
        return a + (b - a) * (at - low)
    }

    val current = pages[pager.currentPage.coerceAtMost(pages.lastIndex)]
    Box(Modifier.fillMaxSize().background(current.sky.land).onSizeChanged { screen = it }) {
        if (field != null) {
            SkyView(field, skies, ::level, { tilt.value })
            ConstellationView(field, pages, ::position, running = !covered)
        }
        VerticalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            flingBehavior = PagerDefaults.flingBehavior(pager, snapPositionalThreshold = 0.15f),
        ) { index ->
            val page = pages[index]
            Box(Modifier.fillMaxSize()) {
                if (field != null) {
                    val fault = page.fault
                    val night = page.night
                    if (fault != null && night != null) {
                        val entry = entries[index]
                        if (night.stage == Stage.Running) {
                            val motion = LocalMotion.current
                            LaunchedEffect(night.began) {
                                if (motion) delay((Simulation.duration(fault.broken) * 1000).toLong())
                                night.stage = Stage.Broken
                            }
                        }
                        Stars(field, page, night) { model.tap(entry, night, it) }
                        Words(field) {
                            NightText(model, entry, fault, night, onWhy)
                        }
                    } else {
                        Words(field) { Closing(progress.lit.size, pack.faults.size, entries.isEmpty(), onSide) }
                    }
                }
            }
        }
        Header(
            place = if (visiting) current.sky.label else if (current.fault == null) "Done tonight" else "${pager.currentPage + 1} of ${entries.size}",
            action = if (visiting) "Close" else "Map",
            onAction = onSide,
        ) { header = it }
    }
}

@Composable
private fun Stars(field: Field, page: Page, night: Night, onTap: (Char) -> Unit) {
    val scene = page.scene() ?: return
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val width = 124.dp
    val height = 68.dp
    scene.stars.forEach { star ->
        val above = Simulation.labelAbove(star, scene)
        val x = field.x(star) - with(density) { width.toPx() } / 2
        val y = field.y(star) - with(density) { (if (above) 46.dp else 22.dp).toPx() }
        Box(
            Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.size(width, height)
                .clickable(
                    remember { MutableInteractionSource() },
                    indication = null,
                    enabled = night.stage == Stage.Broken,
                    role = Role.Button,
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onTap(star.id)
                },
            contentAlignment = if (above) Alignment.TopCenter else Alignment.BottomCenter,
        ) {
            Text(star.name, style = Type.star, color = Color.White, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun Words(field: Field, content: @Composable () -> Unit) {
    val top = with(LocalDensity.current) { field.land.toDp() }
    Box(Modifier.fillMaxSize().padding(top = top).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 26.dp, bottom = 20.dp)) {
        content()
    }
}

@Composable
private fun NightText(model: FalakViewModel, entry: Entry, fault: Fault, night: Night, onWhy: (Fault) -> Unit) {
    val stage = night.stage
    val tapped = night.tapped
    val body = when {
        stage == Stage.Fixed && entry.recall -> {
            val due = model.progress.learned[fault.id]?.due ?: 0
            if (fault.id in model.progress.missed) "That’s the one. ${fault.done} It comes back tomorrow."
            else "Right first time. It comes back ${whenDue(due)}."
        }
        stage == Stage.Fixed -> fault.done
        stage == Stage.Broken && tapped != null -> fault.wrong.getValue(tapped)
        stage == Stage.Broken && entry.recall -> "You fixed this one before. Tap the star you’d fix."
        stage == Stage.Broken -> fault.seen
        else -> fault.body
    }
    Panel(fault.title, body) {
        when (stage) {
            Stage.Idle -> FillAction("Run it") { model.run(night) }
            Stage.Running -> LineAction("Running", enabled = false) {}
            Stage.Broken -> LineAction(if (entry.recall && tapped == null) "Run it first" else "Run it again") { model.run(night) }
            Stage.Fixed -> FillAction("Why it works") { onWhy(fault) }
        }
    }
}

@Composable
private fun Closing(lit: Int, all: Int, empty: Boolean, onMap: () -> Unit) {
    val title = when {
        lit == all && empty -> "The whole sky is lit"
        empty -> "Nothing broke tonight"
        else -> "That’s all for tonight"
    }
    val body = if (lit == all) {
        "All $all stars are yours. Each one still comes back now and then, to check you’ve kept it."
    } else {
        "$lit of $all stars are lit. The ones you fix come back in a few days, to check you’ve kept them."
    }
    Panel(title, body) { FillAction("Open the map", onClick = onMap) }
}

@Composable
fun Panel(title: String, body: String, action: @Composable () -> Unit) {
    val compact = LocalConfiguration.current.screenHeightDp < 700
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            Text(title, style = if (compact) Type.compact else Type.title, color = Tone.light, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(10.dp))
            Text(
                body,
                style = if (compact) Type.read else Type.body,
                color = Tone.light,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Spacer(Modifier.height(10.dp))
        }
        action()
    }
}

fun whenDue(due: Long): String {
    val days = due - LocalDate.now().toEpochDay()
    return if (days <= 1) "tomorrow" else "on " + LocalDate.ofEpochDay(due).format(DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH))
}
