package com.flowtap.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.flowtap.app.R
import com.flowtap.app.model.StepRole
import com.flowtap.app.model.ThemeMode

val PlusJakartaFamily = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold)
)

object GoogleM3Colors {
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceContainerLow = Color(0xFFF8FAFD)
    val LightSurfaceContainer = Color(0xFFF0F4F9)
    val LightSurfaceContainerHigh = Color(0xFFE9EEF6)
    val LightPrimary = Color(0xFF0B57D0)
    val LightPrimaryContainer = Color(0xFFD3E3FD)
    val LightOnPrimaryContainer = Color(0xFF041E49)
    val LightFabContainer = Color(0xFFC2E7FF)
    val LightOnFabContainer = Color(0xFF001D35)

    val LightSuccessContainer = Color(0xFFC4EED0)
    val LightOnSuccessContainer = Color(0xFF072711)
    val LightWarningContainer = Color(0xFFFEF0C7)
    val LightOnWarningContainer = Color(0xFF5F370E)
    val LightErrorContainer = Color(0xFFF9DEDC)
    val LightOnErrorContainer = Color(0xFF410E0B)
    val LightLogicContainer = Color(0xFFE8DEF8)
    val LightOnLogicContainer = Color(0xFF1D192B)
    val LightWebContainer = Color(0xFFFDE293)
    val LightOnWebContainer = Color(0xFF3E2700)

    val DarkSurface = Color(0xFF131314)
    val DarkSurfaceContainerLow = Color(0xFF1B1B1D)
    val DarkSurfaceContainer = Color(0xFF1E1F20)
    val DarkSurfaceContainerHigh = Color(0xFF282A2C)
    val DarkPrimary = Color(0xFFA8C7FA)
    val DarkPrimaryContainer = Color(0xFF0842A0)
    val DarkOnPrimaryContainer = Color(0xFFD3E3FD)
    val DarkFabContainer = Color(0xFF004A77)
    val DarkOnFabContainer = Color(0xFFC2E7FF)

    val DarkSuccessContainer = Color(0xFF0F5223)
    val DarkOnSuccessContainer = Color(0xFFC4EED0)
    val DarkWarningContainer = Color(0xFF5B3B00)
    val DarkOnWarningContainer = Color(0xFFFEF0C7)
    val DarkErrorContainer = Color(0xFF8C1D18)
    val DarkOnErrorContainer = Color(0xFFF9DEDC)
    val DarkLogicContainer = Color(0xFF4A4458)
    val DarkOnLogicContainer = Color(0xFFE8DEF8)
    val DarkWebContainer = Color(0xFF5C4300)
    val DarkOnWebContainer = Color(0xFFFDE293)

    fun roleColors(role: StepRole, dark: Boolean): Pair<Color, Color> = when (role) {
        StepRole.TRIGGER -> if (dark) DarkPrimaryContainer to DarkOnPrimaryContainer else LightPrimaryContainer to LightOnPrimaryContainer
        StepRole.LOGIC -> if (dark) DarkLogicContainer to DarkOnLogicContainer else LightLogicContainer to LightOnLogicContainer
        StepRole.ACTION -> if (dark) DarkSuccessContainer to DarkOnSuccessContainer else LightSuccessContainer to LightOnSuccessContainer
        StepRole.WEB -> if (dark) DarkWebContainer to DarkOnWebContainer else LightWebContainer to LightOnWebContainer
    }
}

private val LightColors = lightColorScheme(
    primary = GoogleM3Colors.LightPrimary,
    onPrimary = Color.White,
    primaryContainer = GoogleM3Colors.LightPrimaryContainer,
    onPrimaryContainer = GoogleM3Colors.LightOnPrimaryContainer,
    secondary = Color(0xFF444746),
    onSecondary = Color.White,
    secondaryContainer = GoogleM3Colors.LightFabContainer,
    onSecondaryContainer = GoogleM3Colors.LightOnFabContainer,
    tertiary = Color(0xFF6750A4),
    tertiaryContainer = GoogleM3Colors.LightLogicContainer,
    onTertiaryContainer = GoogleM3Colors.LightOnLogicContainer,
    background = GoogleM3Colors.LightSurface,
    onBackground = Color(0xFF1F1F1F),
    surface = GoogleM3Colors.LightSurface,
    onSurface = Color(0xFF1F1F1F),
    surfaceVariant = GoogleM3Colors.LightSurfaceContainer,
    onSurfaceVariant = Color(0xFF444746),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = GoogleM3Colors.LightSurfaceContainerLow,
    surfaceContainer = GoogleM3Colors.LightSurfaceContainer,
    surfaceContainerHigh = GoogleM3Colors.LightSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFFDDE3EA),
    outline = Color(0xFF747775),
    outlineVariant = Color(0xFFC4C7C5),
    error = Color(0xFFB3261E),
    errorContainer = GoogleM3Colors.LightErrorContainer,
    onErrorContainer = GoogleM3Colors.LightOnErrorContainer
)

private val DarkColors = darkColorScheme(
    primary = GoogleM3Colors.DarkPrimary,
    onPrimary = Color(0xFF062E6F),
    primaryContainer = GoogleM3Colors.DarkPrimaryContainer,
    onPrimaryContainer = GoogleM3Colors.DarkOnPrimaryContainer,
    secondary = Color(0xFFC4C7C5),
    onSecondary = Color(0xFF2D312F),
    secondaryContainer = GoogleM3Colors.DarkFabContainer,
    onSecondaryContainer = GoogleM3Colors.DarkOnFabContainer,
    tertiary = Color(0xFFD0BCFF),
    tertiaryContainer = GoogleM3Colors.DarkLogicContainer,
    onTertiaryContainer = GoogleM3Colors.DarkOnLogicContainer,
    background = GoogleM3Colors.DarkSurface,
    onBackground = Color(0xFFE3E3E3),
    surface = GoogleM3Colors.DarkSurface,
    onSurface = Color(0xFFE3E3E3),
    surfaceVariant = GoogleM3Colors.DarkSurfaceContainer,
    onSurfaceVariant = Color(0xFFC4C7C5),
    surfaceContainerLowest = Color(0xFF0E0E0F),
    surfaceContainerLow = GoogleM3Colors.DarkSurfaceContainerLow,
    surfaceContainer = GoogleM3Colors.DarkSurfaceContainer,
    surfaceContainerHigh = GoogleM3Colors.DarkSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFF333537),
    outline = Color(0xFF8E918F),
    outlineVariant = Color(0xFF444746),
    error = Color(0xFFF2B8B5),
    errorContainer = GoogleM3Colors.DarkErrorContainer,
    onErrorContainer = GoogleM3Colors.DarkOnErrorContainer
)

private val FlowTapTypography = Typography(
    headlineMedium = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = (-0.2).sp),
    titleSmall = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, lineHeight = 18.sp),
    bodyLarge = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Normal, fontSize = 13.5.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = PlusJakartaFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp)
)

@Composable
fun FlowTapTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val currentDensity = LocalDensity.current
    val clampedDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale.coerceIn(0.85f, 1.25f)
    )
    CompositionLocalProvider(LocalDensity provides clampedDensity) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = FlowTapTypography,
            content = content
        )
    }
}
