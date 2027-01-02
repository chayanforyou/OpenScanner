package io.github.chayanforyou.scanner.core.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Every colour of the app, light and dark. */
object Palette {
    val Brand = Color(0xFF00B796)
    val BrandSoft = Color(0xFF19BC9C)
    val Danger = Color(0xFFFE501E)
    val Remove = Color(0xFFFF6161)

    val ToolTeal = Color(0xFF19BCAA)
    val ToolRed = Color(0xFFFF6748)
    val ToolAmber = Color(0xFFFFB02E)
    val ToolBlue = Color(0xFF4580F2)
    val FileTile = BrandSoft
    val FileTileScreen = Color(0xFF0D977C)
    val PhotoTile = Color(0xFF007BEA)
    val ToolBlueDark = Color(0xFF3C60A6)
    val ToolCyan = Color(0xFF26B1D9)
    val ToolGreen = Color(0xFF45B96B)
    val CameraMark = Color(0xFF1FE1CC)

    val Desk = Color(0xFFD9C3A3)
    val CardPaper = Color(0xFFDDEFEA)
    val Navy = Color(0xFF16203F)
    val GuideTeal = Color(0xFF2CAEA0)
    val SheetLine = Color(0xFF2F565C)
    val SheetBand = Color(0xFFE1E8E8)
    val SheetFrame = Color(0x99E18D76)
    val RowMark = Color(0x1A3FBCA0)
    val StarGold = Color(0xFFFFC65C)
    val WordBlue = Color(0xFF0088FF)

    val InkOrange = Color(0xFFFF9312)
    /** Offered for drawing on a page. */
    val MarkColors = listOf(
        Color(0xFF000000), Color(0xFFFFFFFF), BrandSoft, InkOrange, Remove, Color(0xFF0C84F1),
        Color(0xFFFFF79B), Color(0xFFFFF314), Color(0xFF7FDC13),
    )

    val Black = Color(0xFF000000)
    val White = Color(0xFFFFFFFF)
    val Grey1 = Color(0xFFF7F7F7)
    val Grey2 = Color(0xFFF1F1F1)
    val Grey3 = Color(0xFFDCDCDC)
    val Grey4 = Color(0xFFCCCCCC)
    val Ink = Color(0xFF212121)
    val InkMid = Color(0xFF5A5A5A)
    val InkSoft = Color(0xFF9C9C9C)

    val Night0 = Color(0xFF2C2C2E)
    val Night1 = Color(0xFF1C1C1E)
    val Night2 = Color(0xFF3A3A3C)
    val Night3 = Color(0xFF48484A)
    val Night4 = Color(0xFF525254)
    val Chalk = Color(0xFFF4F4F4)
    val ChalkMid = Color(0xFFCECECE)
    val ChalkSoft = Color(0xFF8E8E93)
}

object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

private val Light = lightColorScheme(
    primary = Palette.Brand,
    onPrimary = Palette.White,
    primaryContainer = Palette.Brand,
    onPrimaryContainer = Palette.White,
    secondaryContainer = Palette.Grey2,
    onSecondaryContainer = Palette.Ink,
    tertiary = Palette.Brand,
    onTertiary = Palette.White,
    tertiaryContainer = Palette.Grey3,
    onTertiaryContainer = Palette.InkMid,
    surfaceDim = Palette.Grey4,
    surfaceBright = Palette.Grey1,
    background = Palette.Grey1,
    onBackground = Palette.Ink,
    surface = Palette.Grey1,
    onSurface = Palette.Ink,
    onSurfaceVariant = Palette.InkSoft,
    surfaceContainerLowest = Palette.Grey1,
    surfaceContainerLow = Palette.White,
    surfaceContainer = Palette.White,
    surfaceContainerHigh = Palette.White,
    surfaceContainerHighest = Palette.Grey2,
    outline = Palette.InkSoft,
    outlineVariant = Palette.Grey2,
    inverseSurface = Palette.Ink,
    inverseOnSurface = Palette.White,
    error = Palette.Danger,
)

private val Dark = darkColorScheme(
    primary = Palette.Brand,
    onPrimary = Palette.White,
    primaryContainer = Palette.Brand,
    onPrimaryContainer = Palette.White,
    secondaryContainer = Palette.Night3,
    onSecondaryContainer = Palette.Chalk,
    tertiary = Palette.Brand,
    onTertiary = Palette.White,
    tertiaryContainer = Palette.Night3,
    onTertiaryContainer = Palette.ChalkMid,
    surfaceDim = Palette.Night3,
    surfaceBright = Palette.Night3,
    background = Palette.Night1,
    onBackground = Palette.Chalk,
    surface = Palette.Night1,
    onSurface = Palette.Chalk,
    onSurfaceVariant = Palette.ChalkSoft,
    surfaceContainerLowest = Palette.Night1,
    surfaceContainerLow = Palette.Night0,
    surfaceContainer = Palette.Night0,
    surfaceContainerHigh = Palette.Night0,
    surfaceContainerHighest = Palette.Night2,
    outline = Palette.ChalkSoft,
    outlineVariant = Palette.Night2,
    inverseSurface = Palette.Chalk,
    inverseOnSurface = Palette.Night1,
    error = Palette.Danger,
)

val ColorScheme.boxEdge: Color get() = tertiaryContainer
val ColorScheme.tagEdge: Color get() = surfaceDim
val ColorScheme.toolCircle: Color get() = surfaceBright
val ColorScheme.tagInk: Color get() = onTertiaryContainer

/** Keeps the full line height for a single line, as Android's own text views do. */
private val FullLine = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

private fun textStyle(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontSize = size.sp, lineHeight = lineHeight.sp, fontWeight = weight, lineHeightStyle = FullLine)

private val Type = Typography(
    headlineMedium = textStyle(24, 32, FontWeight.Bold),
    titleLarge = textStyle(18, 24, FontWeight.Medium),
    titleMedium = textStyle(16, 22),
    titleSmall = textStyle(14, 19, FontWeight.Medium),
    bodyLarge = textStyle(16, 22),
    bodyMedium = textStyle(14, 19),
    bodySmall = textStyle(12, 16),
    labelLarge = textStyle(14, 19, FontWeight.Medium),
    labelMedium = textStyle(12, 16, FontWeight.Medium),
    labelSmall = textStyle(10, 14),
)

val Typography.toolLabel: TextStyle get() = bodySmall.copy(lineHeight = 14.sp)
val Typography.sheetTitle: TextStyle get() = titleMedium.copy(fontWeight = FontWeight.Medium)
val Typography.screenSheetTitle: TextStyle get() = titleLarge.copy(fontSize = 20.sp, lineHeight = 27.sp)
val Typography.tagLabel: TextStyle get() = labelSmall.copy(fontSize = 11.sp)
val Typography.barTitle: TextStyle get() = titleLarge.copy(fontWeight = FontWeight.Normal)
val Typography.tallButton: TextStyle get() = titleMedium.copy(fontWeight = FontWeight.Medium)
/** Black on the white paper of a Word page, in either theme. */
val Typography.wordText: TextStyle get() = TextStyle(color = Palette.Black, fontSize = 11.sp, textDirection = TextDirection.Content)
val Typography.guideLetter: TextStyle get() = TextStyle(fontSize = 120.sp, lineHeight = 120.sp)
val Typography.brandName: TextStyle get() = TextStyle(fontSize = 36.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold)
val Typography.cameraHint: TextStyle get() = bodyLarge.copy(color = Palette.Ink, lineHeight = 24.sp, textAlign = TextAlign.End)
val Typography.guideTitle: TextStyle get() = brandName.copy(fontSize = 28.sp, lineHeight = 33.sp, textAlign = TextAlign.Center)
/** For the small page of a guide, whose density is the one it was drawn for. */
val Typography.samplePage: TextStyle get() = TextStyle(color = Palette.Ink, fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium)
val Typography.photoSizeName: TextStyle get() = bodyMedium.copy(letterSpacing = 0.3.sp)
val Typography.photoSizeSides: TextStyle get() = labelSmall.copy(letterSpacing = 0.3.sp)
val Typography.stepHint: TextStyle get() = bodyMedium.copy(lineHeight = 22.sp)
val Typography.stepButton: TextStyle get() = bodyLarge.copy(fontSize = 16.sp)
val Typography.pillButton: TextStyle get() = bodyLarge.copy(fontSize = 18.sp)
val Typography.readingText: TextStyle get() = bodyLarge.copy(lineHeight = 31.sp, textDirection = TextDirection.Content)
val Typography.importTitle: TextStyle get() = barTitle.copy(letterSpacing = 0.2.sp)
val Typography.importButton: TextStyle get() = bodyMedium.copy(letterSpacing = 0.2.sp)
val Typography.sourceName: TextStyle get() = titleSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.15.sp)

private val Corners = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

/** For what rises from the bottom of the screen. */
fun topCorners(radius: Dp = 12.dp) = RoundedCornerShape(topStart = radius, topEnd = radius)

@Composable
fun AppTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, shapes = Corners) {
        LightStatusBarIcons(dark)
        LimitTextScale(content)
    }
}

/** The largest text at which labels still fit their places. */
private const val MAX_TEXT_SCALE = 1.1f

/** Dialogs, sheets and menus are windows of their own, which start from the text size of the phone again. */
@Composable
fun LimitTextScale(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MAX_TEXT_SCALE)), content)
}
