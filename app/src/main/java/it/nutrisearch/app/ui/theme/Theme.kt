package it.nutrisearch.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.nutrisearch.app.R
import it.nutrisearch.app.data.Meal

/** Colori "d'accento" per sezioni e pasti, oltre allo schema Material. */
@Immutable
data class Accents(
    val rose: Color,
    val water: Color,
    val lavender: Color,
    val sage: Color,
    val peach: Color,
    val coral: Color,
    val danger: Color,
    val textSoft: Color,
    val card: Color,
    val cardBorder: Color,
    val notes: Color,
    val notesBorder: Color,
    val gold: Color,
) {
    fun meal(m: Meal) = when (m) {
        Meal.COLAZIONE -> peach
        Meal.PRANZO -> coral
        Meal.CENA -> sage
        Meal.SPUNTINO -> lavender
    }
}

private val LightAccents = Accents(
    rose = Color(0xFFE0668A),
    water = Color(0xFF4FA3E0),
    lavender = Color(0xFF9A82D6),
    sage = Color(0xFF5FAA86),
    peach = Color(0xFFF09A5B),
    coral = Color(0xFFEA7A6B),
    danger = Color(0xFFE05A6A),
    textSoft = Color(0xFF8E7880),
    card = Color(0xFFFFFFFF),
    cardBorder = Color(0xFFF6E1E6),
    notes = Color(0xFFFFF6E3),
    notesBorder = Color(0xFFF7DFA8),
    gold = Color(0xFFE2A93B),
)

private val DarkAccents = Accents(
    rose = Color(0xFFF48FAE),
    water = Color(0xFF7CC0F2),
    lavender = Color(0xFFBBA8F2),
    sage = Color(0xFF8ED1B0),
    peach = Color(0xFFF7B486),
    coral = Color(0xFFF59D90),
    danger = Color(0xFFFF8A96),
    textSoft = Color(0xFFBCA6AF),
    card = Color(0xFF2A2026),
    cardBorder = Color(0xFF3B2E35),
    notes = Color(0xFF332A1E),
    notesBorder = Color(0xFF5A4A2C),
    gold = Color(0xFFF2C46A),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFFE0668A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE1EA),
    onPrimaryContainer = Color(0xFF5A1830),
    secondary = Color(0xFF5FAA86),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDF3E7),
    onSecondaryContainer = Color(0xFF173D2B),
    tertiary = Color(0xFF9A82D6),
    tertiaryContainer = Color(0xFFEDE6FF),
    background = Color(0xFFFFF7F6),
    onBackground = Color(0xFF3B2A31),
    surface = Color(0xFFFFF7F6),
    onSurface = Color(0xFF3B2A31),
    surfaceVariant = Color(0xFFFBEAEE),
    onSurfaceVariant = Color(0xFF7E6870),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFFFF0F3),
    surfaceContainerLow = Color(0xFFFFFBFA),
    outline = Color(0xFFE8CDD5),
    outlineVariant = Color(0xFFF4E1E6),
    error = Color(0xFFE05A6A),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFF48FAE),
    onPrimary = Color(0xFF4A1027),
    primaryContainer = Color(0xFF5C2A3C),
    onPrimaryContainer = Color(0xFFFFD9E3),
    secondary = Color(0xFF8ED1B0),
    onSecondary = Color(0xFF0F3324),
    secondaryContainer = Color(0xFF244536),
    onSecondaryContainer = Color(0xFFCDEFDD),
    tertiary = Color(0xFFBBA8F2),
    tertiaryContainer = Color(0xFF3E3460),
    background = Color(0xFF1C1519),
    onBackground = Color(0xFFF6E8EE),
    surface = Color(0xFF1C1519),
    onSurface = Color(0xFFF6E8EE),
    surfaceVariant = Color(0xFF34282E),
    onSurfaceVariant = Color(0xFFC9B3BC),
    surfaceContainer = Color(0xFF2A2026),
    surfaceContainerHigh = Color(0xFF30252B),
    surfaceContainerHighest = Color(0xFF382C33),
    surfaceContainerLow = Color(0xFF221A1F),
    outline = Color(0xFF55444C),
    outlineVariant = Color(0xFF3B2E35),
    error = Color(0xFFFF8A96),
)

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun nunito(w: Int) = Font(
    R.font.nunito,
    weight = FontWeight(w),
    variationSettings = FontVariation.Settings(FontVariation.weight(w)),
)

val Nunito = FontFamily(nunito(400), nunito(500), nunito(600), nunito(700), nunito(800), nunito(900))

private val AppTypography = Typography().let { t ->
    fun TextStyle.n() = copy(fontFamily = Nunito)
    Typography(
        displayLarge = t.displayLarge.n(),
        displayMedium = t.displayMedium.n().copy(fontWeight = FontWeight.ExtraBold),
        displaySmall = t.displaySmall.n().copy(fontWeight = FontWeight.ExtraBold),
        headlineLarge = t.headlineLarge.n().copy(fontWeight = FontWeight.ExtraBold),
        headlineMedium = t.headlineMedium.n().copy(fontWeight = FontWeight.ExtraBold),
        headlineSmall = t.headlineSmall.n().copy(fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.n().copy(fontWeight = FontWeight.ExtraBold),
        titleMedium = t.titleMedium.n().copy(fontWeight = FontWeight.Bold),
        titleSmall = t.titleSmall.n().copy(fontWeight = FontWeight.Bold),
        bodyLarge = t.bodyLarge.n().copy(fontSize = 16.sp, lineHeight = 23.sp),
        bodyMedium = t.bodyMedium.n().copy(fontSize = 15.sp, lineHeight = 21.sp),
        bodySmall = t.bodySmall.n().copy(fontSize = 13.sp, lineHeight = 18.sp),
        labelLarge = t.labelLarge.n().copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
        labelMedium = t.labelMedium.n().copy(fontWeight = FontWeight.Bold),
        labelSmall = t.labelSmall.n().copy(fontWeight = FontWeight.Bold),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

val LocalAccents = staticCompositionLocalOf { LightAccents }

@Composable
fun NutriTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAccents provides if (dark) DarkAccents else LightAccents) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

object Nutri {
    val accents: Accents
        @Composable get() = LocalAccents.current
}
