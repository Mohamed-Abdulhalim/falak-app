package pro.halim.falak

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import pro.halim.falak.data.Entry
import pro.halim.falak.ui.LocalMotion
import pro.halim.falak.ui.MapScreen
import pro.halim.falak.ui.NightScreen
import pro.halim.falak.ui.TestScreen
import pro.halim.falak.ui.WhySheet
import pro.halim.falak.ui.motionAllowed

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(AndroidColor.TRANSPARENT), SystemBarStyle.dark(AndroidColor.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val motion = motionAllowed(this)
        setContent {
            CompositionLocalProvider(LocalMotion provides motion) {
                FalakApp(viewModel())
            }
        }
    }
}

@Composable
fun FalakApp(model: FalakViewModel) {
    var map by rememberSaveable { mutableStateOf(false) }
    var visit by rememberSaveable { mutableStateOf<String?>(null) }
    var why by rememberSaveable { mutableStateOf<String?>(null) }
    var lastWhy by remember { mutableStateOf(why) }
    var lastVisit by remember { mutableStateOf(visit) }
    if (why != null) lastWhy = why
    if (visit != null) lastVisit = visit
    val progress = model.progress

    LifecycleResumeEffect(Unit) {
        model.refreshDay()
        onPauseOrDispose { }
    }

    fun endVisit() {
        visit?.let(model::leave)
        visit = null
    }

    if (!progress.placed) {
        TestScreen(model.pack.test) {
            model.place(it)
            map = false
        }
        return
    }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.hideBehind(map || visit != null || why != null)) {
            key(progress.day, progress.deck) {
                NightScreen(
                    model = model,
                    entries = progress.deck,
                    visiting = false,
                    covered = map || why != null,
                    onWhy = { why = it.id },
                    onSide = { map = true },
                )
            }
        }
        AnimatedVisibility(map, enter = fadeIn(), exit = fadeOut()) {
            BackHandler { map = false }
            Box(Modifier.hideBehind(visit != null || why != null)) {
                MapScreen(
                    pack = model.pack,
                    progress = progress,
                    updating = model.updating,
                    updateNote = model.updateNote,
                    onOpen = { visit = it.id },
                    onResize = model::resize,
                    onRetest = model::retest,
                    onUpdate = model::update,
                    onClose = { map = false },
                )
            }
        }
        AnimatedVisibility(visit != null, enter = fadeIn(), exit = fadeOut()) {
            BackHandler(onBack = ::endVisit)
            lastVisit?.takeIf { it in model.pack.byId }?.let { id ->
                Box(Modifier.hideBehind(why != null)) {
                    key(id) {
                        NightScreen(
                            model = model,
                            entries = remember(id) { listOf(Entry(id, false)) },
                            visiting = true,
                            covered = why != null,
                            onWhy = { why = it.id },
                            onSide = ::endVisit,
                        )
                    }
                }
            }
        }
        AnimatedVisibility(why != null, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f))
                    .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close") { why = null },
            )
        }
        AnimatedVisibility(
            why != null,
            modifier = Modifier.align(Alignment.BottomCenter).statusBarsPadding().padding(top = 32.dp),
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            BackHandler { why = null }
            model.pack.byId[lastWhy]?.let { WhySheet(it) { why = null } }
        }
    }
}

private fun Modifier.hideBehind(covered: Boolean) =
    if (covered) this.clearAndSetSemantics { } else this
