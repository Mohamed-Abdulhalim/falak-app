package pro.halim.falak.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

val Pill = RoundedCornerShape(50)

@Composable
fun Header(place: String, action: String, onAction: () -> Unit, modifier: Modifier = Modifier, onBottom: (Float) -> Unit = {}) {
    Row(
        modifier.statusBarsPadding().fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 6.dp)
            .onGloballyPositioned { onBottom(it.boundsInRoot().bottom) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Falak", style = Type.brand, color = Tone.light, modifier = Modifier.weight(1f).semantics { heading() })
        Text(place, style = Type.label, color = Color.White)
        Box(
            Modifier.clip(Pill).clickable(role = Role.Button, onClick = onAction).heightIn(min = 48.dp).padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(action, style = Type.label, color = Color.White)
        }
    }
}

@Composable
fun FillAction(text: String, modifier: Modifier = Modifier, fill: Color = Tone.light, ink: Color = Tone.ink, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().clip(Pill).background(fill).clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = Type.action, color = ink, textAlign = TextAlign.Center)
    }
}

@Composable
fun LineAction(text: String, modifier: Modifier = Modifier, start: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().clip(Pill).border(1.5.dp, Tone.light, Pill).clickable(enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp).padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = if (start) Alignment.CenterStart else Alignment.Center,
    ) {
        Text(text, style = Type.action, color = Tone.light, textAlign = if (start) TextAlign.Start else TextAlign.Center)
    }
}

@Composable
fun Dropdown(current: String, options: List<Pair<String, String>>, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().clip(Pill).border(1.5.dp, Tone.light, Pill).clickable(role = Role.DropdownList) { open = true }
                .heightIn(min = 54.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(current, style = Type.body, color = Tone.light)
            Canvas(Modifier.size(13.dp, 7.dp)) {
                val tip = Offset(size.width / 2, size.height)
                drawLine(Tone.light, Offset.Zero, tip, 2.dp.toPx(), StrokeCap.Round)
                drawLine(Tone.light, Offset(size.width, 0f), tip, 2.dp.toPx(), StrokeCap.Round)
            }
        }
        DropdownMenu(open, { open = false }, containerColor = Tone.paper) {
            options.forEach { (key, label) ->
                DropdownMenuItem(
                    text = { Text(label, style = Type.body, color = Tone.ink) },
                    onClick = {
                        open = false
                        onSelect(key)
                    },
                )
            }
        }
    }
}
