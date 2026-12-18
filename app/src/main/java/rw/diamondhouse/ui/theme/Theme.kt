package rw.diamondhouse.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import rw.diamondhouse.R

/** Soft Monochrome palette, taken from the prototype's style.css. */
object Dh {
    val Canvas = Color(0xFFF0F1F5)
    val Card = Color.White
    val Ink = Color(0xFF0C0C0F)
    val Text = Color(0xFF121216)
    val Muted = Color(0xFF707079)
    val Faint = Color(0xFF626269)
    val Primary = Color(0xFF19191C)
    /** The one colour: progress, charts and what is chosen. Buttons stay black. */
    val Accent = Color(0xFFF26522)
    /** Behind something chosen. */
    val AccentSoft = Color(0xFFFFE4D6)
    val Chip = Color(0xFFECECEF)
    /** Behind the small round buttons (back, plus, bell). Dark enough to stand out on the page. */
    val Circle = Color(0xFFDCDDE4)
    /** Behind the open tab in the bottom bar. Darker than Circle so it shows on a phone outdoors. */
    val TabOn = Color(0xFFDADBE2)
    val Alt = Color(0xFFE2E3E9)
    val Divider = Color(0xFFEDEEF1)
    val Danger = Color(0xFFA23232)
    val GoodBg = Color(0xFFE3F5EA)
    val Good = Color(0xFF1E7A45)
    /** The Synced pill on the black card. */
    val Synced = Color(0xFF1F9D55)
    val WarnBg = Color(0xFFFCEBD9)
    val Warn = Color(0xFF8A4B12)
    val GaugeEmpty = Color(0xFFE6E7EB)
    /** Soft card shadow, like the prototype's `0 5px 18px -4px #17244112`. */
    val ShadowSpot = Color(0x2E172441)
    val ShadowAmbient = Color(0x14172441)
}

@OptIn(ExperimentalTextApi::class)
private fun inter(weight: Int) = Font(
    R.font.inter,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

@OptIn(ExperimentalTextApi::class)
val Inter = FontFamily(
    listOf(400, 430, 500, 540, 600, 640, 700, 760, 780).map { inter(it) }
)

private val base = TextStyle(fontFamily = Inter, color = Dh.Text, letterSpacing = (-0.035).em)

val DhType = Typography(
    displayLarge = base.copy(fontSize = 37.sp, fontWeight = FontWeight(780), letterSpacing = (-0.055).em, color = Dh.Ink),
    headlineLarge = base.copy(fontSize = 29.sp, fontWeight = FontWeight(760), letterSpacing = (-0.055).em, color = Dh.Ink),
    headlineSmall = base.copy(fontSize = 22.sp, fontWeight = FontWeight(740), letterSpacing = (-0.045).em, color = Dh.Ink),
    titleMedium = base.copy(fontSize = 17.sp, fontWeight = FontWeight(700), letterSpacing = (-0.04).em, color = Dh.Ink),
    titleSmall = base.copy(fontSize = 15.sp, fontWeight = FontWeight(695), color = Dh.Ink),
    bodyLarge = base.copy(fontSize = 15.sp, fontWeight = FontWeight(500)),
    bodyMedium = base.copy(fontSize = 14.sp, fontWeight = FontWeight(430), color = Dh.Muted, letterSpacing = (-0.022).em),
    bodySmall = base.copy(fontSize = 12.sp, fontWeight = FontWeight(430), color = Dh.Muted),
    labelLarge = base.copy(fontSize = 15.sp, fontWeight = FontWeight(640), letterSpacing = (-0.025).em),
    labelMedium = base.copy(fontSize = 13.sp, fontWeight = FontWeight(540)),
    labelSmall = base.copy(fontSize = 12.sp, fontWeight = FontWeight(540)),
)

@Composable
fun DiamondHouseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Dh.Primary, onPrimary = Color.White,
            background = Dh.Canvas, surface = Dh.Card, onSurface = Dh.Text,
            onBackground = Dh.Text, error = Dh.Danger,
        ),
        typography = DhType,
        content = content,
    )
}
