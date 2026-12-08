package cm.camtel.nextfleet.mobile.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import cm.camtel.nextfleet.mobile.R

/**
 * Charte CAMTEL (bleu ESTIMÉ, aucune valeur officielle publiée) — mêmes valeurs que le bureau
 * (nextfleet.css « CHARTE CAMTEL », ui/Brand.java) et que res/values/colors.xml.
 */
object Nf {
    val Ink = Color(0xFF061830)
    val Navy = Color(0xFF0B2447)
    val Blue = Color(0xFF0057B8)
    val BlueDeep = Color(0xFF0047A0)
    val BlueBright = Color(0xFF1A6FD6)
    val Sky = Color(0xFF2BB3F3)
    val SkySoft = Color(0xFF5CC8FF)
    val Bg = Color(0xFFF2F5FA)
    val Surface = Color(0xFFFFFFFF)
    val Text = Color(0xFF0A1B33)
    val Muted = Color(0xFF52617A)
    val Tertiary = Color(0xFF8A97AB)
    val Separator = Color(0x170A1B33)
    val Green = Color(0xFF2EE58B)
    val GreenText = Color(0xFF008932)
    val Orange = Color(0xFFFF9F43)
    val OrangeText = Color(0xFFC55300)
    val Red = Color(0xFFFF453A)
    val RedText = Color(0xFFE9152D)
    val OnDarkMuted = Color(0xFFA9C2E2)

    /** Dégradé de signature : encre → bleu CAMTEL (écrans de marque, bandeaux). */
    val hero = Brush.linearGradient(listOf(Ink, Navy, BlueDeep, Color(0xFF0B6BD3)))
    val primary = Brush.verticalGradient(listOf(BlueBright, Blue))
}

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_display_bold, FontWeight.Bold),
    Font(R.font.inter_display_bold, FontWeight.ExtraBold),
)

private val typography = Typography(
    displayLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 48.sp),
    headlineLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    labelMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
    labelSmall = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 0.4.sp),
)

private val light = lightColorScheme(
    primary = Nf.Blue, onPrimary = Color.White, primaryContainer = Color(0xFFDCE9FB), onPrimaryContainer = Nf.Navy,
    secondary = Nf.Sky, background = Nf.Bg, onBackground = Nf.Text, surface = Nf.Surface, onSurface = Nf.Text,
    surfaceVariant = Color(0xFFE8EEF7), onSurfaceVariant = Nf.Muted, outline = Nf.Tertiary, error = Nf.RedText,
)

private val dark = darkColorScheme(
    primary = Color(0xFF6CB4FF), onPrimary = Nf.Ink, primaryContainer = Nf.BlueDeep, onPrimaryContainer = Color.White,
    secondary = Nf.Sky, background = Color(0xFF060C17), onBackground = Color(0xFFEEF3FA), surface = Color(0xFF0E1626),
    onSurface = Color(0xFFEEF3FA), surfaceVariant = Color(0xFF142036), onSurfaceVariant = Color(0xFF9FB0C8),
    outline = Color(0xFF6A7B94), error = Color(0xFFFF6165),
)

@Composable
fun NexFleetTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) dark else light, typography = typography, content = content)
}
