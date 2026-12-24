package pro.halim.falak.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import pro.halim.falak.data.Question
import pro.halim.falak.data.Sky

object Placement {
    fun level(test: List<Question>, answers: List<Int>): Int {
        val right = test.zip(answers) { q, a -> q.sky to (q.answer == a) }
        return Sky.entries.takeWhile { sky -> right.count { it.first == sky } == test.count { it.sky == sky } && right.filter { it.first == sky }.let { r -> r.isNotEmpty() && r.all { it.second } } }
            .size.coerceAtMost(Sky.entries.lastIndex)
    }

    fun over(test: List<Question>, answers: List<Int>): Boolean {
        if (answers.size >= test.size) return true
        val next = test[answers.size].sky
        val last = test.getOrNull(answers.size - 1)?.sky ?: return false
        return next != last && level(test, answers) <= last.ordinal
    }
}

@Composable
fun TestScreen(test: List<Question>, onPlace: (Int) -> Unit) {
    var started by rememberSaveable { mutableStateOf(false) }
    var answers by rememberSaveable { mutableStateOf("") }
    val given = answers.map { it.digitToInt() }
    val level = Placement.level(test, given)
    val over = Placement.over(test, given)
    val shown by animateFloatAsState(level.toFloat(), if (LocalMotion.current) tween(1600) else tween(0), label = "sky")
    val tilt = rememberTilt()
    var screen by remember { mutableStateOf(IntSize.Zero) }
    var header by remember { mutableFloatStateOf(0f) }
    val field = fieldOf(screen, header, textHeight())
    val skies = rememberSkies(field, Sky.City)
    Box(Modifier.fillMaxSize().background(Sky.City.land).onSizeChanged { screen = it }) {
        if (field != null) SkyView(field, skies, { shown }, { tilt.value })
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                !started -> {
                    Title("Find your sky")
                    Text("The better you get, the darker the sky, and the more stars you see. A few questions tell me where to start you.", style = Type.body, color = Tone.light)
                    FillAction("Ask me", Modifier.padding(top = 10.dp)) { started = true }
                    LineAction("Start from the beginning") { onPlace(0) }
                }
                over -> {
                    Title("You start under the ${Sky.entries[level].label.lowercase()}")
                    Text(
                        if (level == 0) "Good place to begin. Every fault you fix lights a star."
                        else "${level * 6} stars are lit for you already. They’re on the map if you want to try them.",
                        style = Type.body,
                        color = Tone.light,
                    )
                    FillAction("Show me the first fault", Modifier.padding(top = 10.dp)) { onPlace(level) }
                }
                else -> {
                    val question = test[given.size]
                    Title(question.text)
                    question.options.forEachIndexed { i, text -> LineAction(text, start = true) { answers += i } }
                }
            }
        }
        Header(if (started && !over) "Question ${given.size + 1}" else "", if (started && !over) "Skip" else "", { if (started && !over) onPlace(level) }) { header = it }
    }
}

@Composable
private fun Title(text: String) {
    Text(text, style = Type.title.copy(fontSize = Type.brand.fontSize, lineHeight = Type.brand.lineHeight), color = Tone.light, modifier = Modifier.semantics { heading() })
}
