package pro.halim.falak.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pro.halim.falak.data.Fault

@Composable
fun WhySheet(fault: Fault, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Tone.paper)
            .navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 18.dp),
    ) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(top = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(fault.idea, style = Type.title, color = Tone.ink, modifier = Modifier.semantics { heading() })
            Text(fault.why, style = Type.body, color = Tone.ink)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(fault.sky.land).padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("In practice", style = Type.label, color = Tone.light, modifier = Modifier.semantics { heading() })
                Text(fault.tool, style = Type.read, color = Tone.light)
            }
            Part("What catches people who know this", fault.trap)
            Part("When to skip it", fault.skip)
            Text(fault.source, style = Type.small, color = Tone.soft)
        }
        FillAction("Back to the sky", fill = Tone.ink, ink = Tone.paper, onClick = onClose)
    }
}

@Composable
private fun Part(title: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = Type.label, color = Tone.ink, modifier = Modifier.semantics { heading() })
        Text(text, style = Type.read, color = Tone.ink)
    }
}
