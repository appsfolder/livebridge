package com.appsfolder.livebridge.ui.oneui

import android.graphics.Typeface
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

/** Samsung One UI 9 gray scale [DECODED basic_token_gray_*]. */
object OneUiGray {
    val G01 = Color(0xFFFCFCFF)
    val G05 = Color(0xFFF3F3F5)
    val G10 = Color(0xFFE9E9EC)
    val G15 = Color(0xFFE4E4E7)
    val G20 = Color(0xFFCCCCCE)
    val G30 = Color(0xFFB7B7BB)
    val G40 = Color(0xFFA3A3A7)
    val G50 = Color(0xFF848487)
    val G60 = Color(0xFF636368)
    val G70 = Color(0xFF4D4D52)
    val G80 = Color(0xFF3A3A3D)
    val G90 = Color(0xFF252528)
    val G95 = Color(0xFF17171A)
    val G100 = Color(0xFF010102)
}

@Immutable
data class OneUiColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val onSurfaceTertiary: Color,
    val divider: Color,
    val glass: Color,
    val glassTint: Color,
    val glassRim: Color,
    val pressed: Color,
    val selectedCapsule: Color,
    val scrim: Color,
    val searchPill: Color,
    val toast: Color,
    val onToast: Color,
    val accent: Color,
    val positive: Color,
    val negative: Color,
    val warning: Color,
    val warningSurface: Color,
)

val OneUiLightColors = OneUiColors(
    isDark = false,
    background = OneUiGray.G05,
    surface = OneUiGray.G01,
    surfaceContainer = OneUiGray.G15,
    surfaceContainerHigh = OneUiGray.G20,
    onSurface = OneUiGray.G100,
    onSurfaceVariant = OneUiGray.G60,
    onSurfaceTertiary = OneUiGray.G50,
    divider = Color(0x14000000),
    glass = Color(0xCCFCFCFF),
    glassTint = Color.Transparent,
    glassRim = Color(0x0D000000),
    pressed = Color(0x1A000000),
    selectedCapsule = Color(0x21000000),
    scrim = Color(0x0D000000),
    searchPill = OneUiGray.G01,
    toast = Color(0xF23A3A3D),
    onToast = OneUiGray.G01,
    accent = Color(0xFF387AFF),
    positive = Color(0xFF25B871),
    negative = Color(0xFFE8453C),
    warning = Color(0xFFF59E1B),
    warningSurface = Color(0x1AF59E1B),
)

val OneUiDarkColors = OneUiColors(
    isDark = true,
    background = OneUiGray.G100,
    surface = OneUiGray.G95,
    surfaceContainer = OneUiGray.G90,
    surfaceContainerHigh = OneUiGray.G80,
    onSurface = OneUiGray.G01,
    onSurfaceVariant = OneUiGray.G40,
    onSurfaceTertiary = OneUiGray.G50,
    divider = Color(0x1AFFFFFF),
    glass = Color(0xCC3A3A3D),
    glassTint = Color(0x1AFFFFFF),
    glassRim = Color(0x1FFFFFFF),
    pressed = Color(0x33FFFFFF),
    selectedCapsule = Color(0x3DFFFFFF),
    scrim = Color(0x0D000000),
    searchPill = Color(0xFF313131),
    toast = Color(0xF24D4D52),
    onToast = OneUiGray.G01,
    accent = Color(0xFF528BFF),
    positive = Color(0xFF197E70),
    negative = Color(0xFFFF6B61),
    warning = Color(0xFFFFB547),
    warningSurface = Color(0x26FFB547),
)

/** Radii [DECODED]: capsule = CircleShape (999dp), card 26, panel 28. */
object OneUiShapes {
    val Capsule = CircleShape
    val Card = RoundedCornerShape(26.dp)
    val CardTop = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    val CardBottom = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp)
    val Panel = RoundedCornerShape(28.dp)
    val TileSmall = RoundedCornerShape(16.dp)
    val Thumb = RoundedCornerShape(12.dp)
    val Mini = RoundedCornerShape(8.dp)
}

/** Layout constants [DECODED/MEASURED]. */
object OneUiDimens {
    val PageMargin = 10.dp
    val ToolbarHeight = 64.dp
    const val HeroFraction = 0.348f
    val BottomNavHeight = 56.dp
    val BottomNavOffset = 8.dp
    val BottomNavPadding = 4.dp
    val BottomNavItemMin = 56.dp
    val BottomNavItemMax = 96.dp
    val BottomNavItemTypical = 75.dp
    val BottomNavItemIconOnly = 58.dp
    val BottomNavMaxWidth = 430.dp
    val SelectedInset = 4.dp
    val TopPillHeight = 48.dp
    val TopPillTopOffset = 10.dp
    val TopPillStartMargin = 12.dp
    val TopPillEndMargin = 12.dp
    val ActionSlot = 40.dp
    val InputPillHeight = 46.dp
    const val InputPillWidthFraction = 0.64f
    val Fab = 56.dp
    val FabSmall = 52.dp
    val GoToTop = 40.dp
    val EdgeVeilBottom = 117.dp
    val EdgeVeilTopExtra = 35.dp
    val ElevationSm = 2.dp
    val ElevationMd = 4.dp
    val ElevationLg = 8.dp
    val ElevationXl = 16.dp
    val IconSize = 24.dp
    val ListRowSingle = 56.dp
    val ListRowDouble = 68.dp
}

@Immutable
data class OneUiType(
    val hero: TextStyle,
    val heroSubtitle: TextStyle,
    val toolbarTitle: TextStyle,
    val subpageTitle: TextStyle,
    val sectionHeader: TextStyle,
    val sectionLabel: TextStyle,
    val listPrimary: TextStyle,
    val listSecondary: TextStyle,
    val body: TextStyle,
    val button: TextStyle,
    val chip: TextStyle,
    val navLabel: TextStyle,
    val caption: TextStyle,
    val displayLight: TextStyle,
    val displayBold: TextStyle,
)

@OptIn(ExperimentalTextApi::class)
private val SamsungOneUiSansFontFamily: FontFamily by lazy {
    val vfFile = File("/system/fonts/OneUISans-VF.ttf")
    if (vfFile.exists() && vfFile.canRead()) {
        runCatching {
            FontFamily(
                Font(vfFile, FontWeight.Light, variationSettings = FontVariation.Settings(FontVariation.weight(300))),
                Font(vfFile, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
                Font(vfFile, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
                Font(vfFile, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
                Font(vfFile, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
            )
        }.getOrElse {
            runCatching { FontFamily(Typeface.create("sec", Typeface.NORMAL)) }.getOrDefault(FontFamily.Default)
        }
    } else {
        runCatching { FontFamily(Typeface.create("sec", Typeface.NORMAL)) }.getOrDefault(FontFamily.Default)
    }
}

private fun ts(size: Int, weight: FontWeight, line: Int) =
    TextStyle(fontFamily = SamsungOneUiSansFontFamily, fontSize = size.sp, fontWeight = weight, lineHeight = line.sp)

val OneUiTypography = OneUiType(
    hero = ts(32, FontWeight.Bold, 38),
    heroSubtitle = ts(14, FontWeight.Normal, 20),
    toolbarTitle = ts(20, FontWeight.Bold, 26),
    subpageTitle = ts(20, FontWeight.Bold, 26),
    sectionHeader = ts(18, FontWeight.Bold, 24),
    sectionLabel = ts(13, FontWeight.SemiBold, 18),
    listPrimary = ts(17, FontWeight.Normal, 23),
    listSecondary = ts(13, FontWeight.Normal, 18),
    body = ts(15, FontWeight.Normal, 22),
    button = ts(15, FontWeight.SemiBold, 20),
    chip = ts(14, FontWeight.Medium, 18),
    navLabel = ts(10, FontWeight.Normal, 13),
    caption = ts(12, FontWeight.Normal, 16),
    displayLight = ts(44, FontWeight.Light, 48),
    displayBold = ts(40, FontWeight.Bold, 44),
)

val LocalOneUiColors = staticCompositionLocalOf { OneUiLightColors }
val LocalOneUiType = staticCompositionLocalOf { OneUiTypography }
val LocalOneUiHapticsEnabled = staticCompositionLocalOf { true }

object OneUi {
    val colors: OneUiColors
        @Composable @ReadOnlyComposable get() = LocalOneUiColors.current
    val type: OneUiType
        @Composable @ReadOnlyComposable get() = LocalOneUiType.current
}

@Composable
fun OneUiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val c = if (darkTheme) OneUiDarkColors else OneUiLightColors
    val m3 = if (darkTheme) {
        darkColorScheme(
            primary = c.accent,
            background = c.background,
            surface = c.surface,
            surfaceContainer = c.surfaceContainer,
            onBackground = c.onSurface,
            onSurface = c.onSurface,
            onSurfaceVariant = c.onSurfaceVariant,
            outlineVariant = c.divider,
        )
    } else {
        lightColorScheme(
            primary = c.accent,
            background = c.background,
            surface = c.surface,
            surfaceContainer = c.surfaceContainer,
            onBackground = c.onSurface,
            onSurface = c.onSurface,
            onSurfaceVariant = c.onSurfaceVariant,
            outlineVariant = c.divider,
        )
    }
    CompositionLocalProvider(
        LocalOneUiColors provides c,
        LocalOneUiType provides OneUiTypography,
        LocalOneUiHapticsEnabled provides hapticsEnabled,
    ) {
        MaterialTheme(colorScheme = m3, content = content)
    }
}
