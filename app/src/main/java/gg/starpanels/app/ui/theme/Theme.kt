package gg.starpanels.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import gg.starpanels.app.R

/** "Avionica pulita": graphite panels, ivory text, teal nominal, amber/red reserved for alerts. */
object Av {
    val Ink = Color(0xFF070B0D)
    val InkHi = Color(0xFF0A1114)
    val PanelHi = Color(0xDB131D21)
    val PanelLo = Color(0xE00B1114)
    val PanelSolid = Color(0xFF0E1619)
    val PanelRaised = Color(0xFF122026)

    val Line = Color(0x21C6DED8)
    val LineStrong = Color(0x42C6DED8)

    val Text = Color(0xFFEEF2EA)
    val Text2 = Color(0xFFC4CFCA)
    val Muted = Color(0xFF899893)
    val Dim = Color(0xFF5E6D69)

    val Ok = Color(0xFF7FE7D0)
    val OkSoft = Color(0x217FE7D0)
    val OkLine = Color(0x6B7FE7D0)
    val OkInk = Color(0xFF05130F)

    val Warn = Color(0xFFFFB454)
    val WarnSoft = Color(0x24FFB454)
    val WarnLine = Color(0x6BFFB454)
    val WarnText = Color(0xFFFFE5C1)

    val Crit = Color(0xFFFF645B)
    val CritSoft = Color(0x26FF645B)
    val CritLine = Color(0x80FF645B)
    val CritText = Color(0xFFFFE9E6)
    val CritInk = Color(0xFF260A08)

    val Info = Color(0xFF8BC7FF)
    val InfoSoft = Color(0x1A8BC7FF)
    val InfoLine = Color(0x668BC7FF)
}

val BarlowFamily = FontFamily(
    Font(R.font.barlow_condensed_regular, FontWeight.Normal),
    Font(R.font.barlow_condensed_medium, FontWeight.Medium),
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
)

val PlexFamily = FontFamily(
    Font(R.font.ibm_plex_sans, FontWeight.Normal),
    Font(R.font.ibm_plex_sans, FontWeight.Medium),
    Font(R.font.ibm_plex_sans, FontWeight.SemiBold),
)

val MonoFamily = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
)

/** Shared text styles; screens use `.copy(color = …, fontSize = …)` where a variant is needed. */
object AvType {
    val eyebrow = TextStyle(
        fontFamily = PlexFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 9.5.sp,
        letterSpacing = 1.7.sp,
        color = Av.Muted,
        lineHeight = 11.sp,
    )
    val mono = TextStyle(
        fontFamily = MonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 9.sp,
        letterSpacing = 0.5.sp,
        color = Av.Dim,
        lineHeight = 12.sp,
    )
    val kicker = TextStyle(
        fontFamily = MonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 8.5.sp,
        letterSpacing = 0.9.sp,
        color = Av.Dim,
        lineHeight = 11.sp,
    )
    val cardTitle = TextStyle(
        fontFamily = BarlowFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        letterSpacing = 1.1.sp,
        color = Av.Text,
        lineHeight = 21.sp,
    )
    val rowTitle = TextStyle(
        fontFamily = BarlowFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        letterSpacing = 1.0.sp,
        color = Av.Text,
        lineHeight = 23.sp,
    )
    val body = TextStyle(
        fontFamily = PlexFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        letterSpacing = 0.1.sp,
        color = Av.Muted,
        lineHeight = 15.sp,
    )
    val button = TextStyle(
        fontFamily = PlexFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 9.5.sp,
        letterSpacing = 1.15.sp,
        lineHeight = 12.sp,
    )
    val number = TextStyle(
        fontFamily = BarlowFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 34.sp,
        letterSpacing = 0.2.sp,
        color = Av.Text,
        lineHeight = 34.sp,
        fontFeatureSettings = "tnum",
    )
}

private val StarColorScheme = darkColorScheme(
    primary = Av.Ok,
    onPrimary = Av.OkInk,
    secondary = Av.Ok,
    onSecondary = Av.OkInk,
    background = Av.Ink,
    onBackground = Av.Text,
    surface = Av.PanelSolid,
    onSurface = Av.Text,
    surfaceVariant = Av.PanelRaised,
    onSurfaceVariant = Av.Text2,
    outline = Av.LineStrong,
    error = Av.Crit,
    onError = Av.CritInk,
)

@Composable
fun StarPanelsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StarColorScheme,
        typography = Typography(),
        content = content,
    )
}
