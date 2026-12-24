package pro.halim.falak.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.sp
import pro.halim.falak.R
import pro.halim.falak.data.Sky

object Tone {
    val light = Color(0xFFF4EFE6)
    val paper = Color(0xFFEFE9DD)
    val ink = Color(0xFF17201F)
    val soft = Color(0xFF4C5553)
    val fresh = Color(0xFF9BFFE0)
}

val Sky.land: Color
    get() = when (this) {
        Sky.City -> Color(0xFF2A1419)
        Sky.Town -> Color(0xFF12202F)
        Sky.Village -> Color(0xFF071A1D)
        Sky.Desert -> Color(0xFF211B15)
    }

val Handjet = FontFamily(Font(R.font.handjet_500, FontWeight.Medium))

val Onest = FontFamily(
    Font(R.font.onest_400, FontWeight.Normal),
    Font(R.font.onest_500, FontWeight.Medium),
    Font(R.font.onest_600, FontWeight.SemiBold),
)

object Type {
    val title = TextStyle(fontFamily = Handjet, fontWeight = FontWeight.Medium, fontSize = 35.sp, lineHeight = 36.sp, lineBreak = LineBreak.Heading)
    val compact = title.copy(fontSize = 29.sp, lineHeight = 30.sp)
    val brand = title.copy(fontSize = 31.sp, lineHeight = 32.sp)
    val body = TextStyle(fontFamily = Onest, fontSize = 17.sp, lineHeight = 25.sp, lineBreak = LineBreak.Paragraph)
    val read = body.copy(fontSize = 16.sp, lineHeight = 23.sp)
    val action = TextStyle(fontFamily = Onest, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp)
    val label = action.copy(fontSize = 16.sp)
    val small = body.copy(fontSize = 15.sp, lineHeight = 22.sp)
    val star = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 18.sp)
}
