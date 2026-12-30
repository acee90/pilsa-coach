package com.pilsacoach.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.pilsacoach.app.R

private val PilsaLightColorScheme = lightColorScheme(
    primary = PrintGreen,
    onPrimary = Color.White,
    primaryContainer = PrintLineFaint,
    onPrimaryContainer = PrintGreen,
    secondary = PrintGreen,
    onSecondary = Color.White,
    secondaryContainer = SurfaceTint,
    onSecondaryContainer = InkPrimary,
    tertiary = CoachRed,
    onTertiary = Color.White,
    error = CoachRed,
    background = CanvasPaper,
    onBackground = InkPrimary,
    surface = SurfaceTint,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextMuted,
    surfaceContainerLowest = SurfaceElevated,
    surfaceContainerLow = CanvasPaper,
    surfaceContainer = CanvasPaper,
    surfaceContainerHigh = CanvasPaper,
    surfaceContainerHighest = PrintLineFaint,
    outline = PrintLine,
    outlineVariant = PrintLineFaint,
)

/** 인쇄물처럼 거의 각진 모서리. 버튼, 칸, 카드가 모두 같은 값을 쓴다. */
val PilsaShape = RoundedCornerShape(4.dp)

private val PilsaShapes = Shapes(
    extraSmall = PilsaShape,
    small = PilsaShape,
    medium = PilsaShape,
    large = PilsaShape,
    extraLarge = PilsaShape,
)

private val GothicA1 = FontFamily(
    Font(R.font.gothic_a1_regular, FontWeight.Normal),
    Font(R.font.gothic_a1_semibold, FontWeight.SemiBold),
    Font(R.font.gothic_a1_bold, FontWeight.Bold),
)

private fun style(size: Int, line: Int, weight: FontWeight) = TextStyle(
    fontFamily = GothicA1,
    fontWeight = weight,
    fontSize = size.sp,
    // 화면에서 글자 크기만 바꿔 쓰는 곳에서도 줄이 겹치지 않게 비율로 둔다.
    lineHeight = (line / size.toFloat()).em,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

private val PilsaTypography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = GothicA1),
        displayMedium = base.displayMedium.copy(fontFamily = GothicA1),
        displaySmall = base.displaySmall.copy(fontFamily = GothicA1),
        headlineLarge = base.headlineLarge.copy(fontFamily = GothicA1),
        headlineMedium = base.headlineMedium.copy(fontFamily = GothicA1),
        headlineSmall = style(24, 32, FontWeight.Bold),
        titleLarge = style(20, 28, FontWeight.Bold),
        titleMedium = style(16, 23, FontWeight.SemiBold),
        titleSmall = style(15, 21, FontWeight.SemiBold),
        bodyLarge = style(16, 24, FontWeight.Normal),
        bodyMedium = style(14, 21, FontWeight.Normal),
        bodySmall = style(13, 18, FontWeight.Normal),
        labelLarge = style(15, 21, FontWeight.SemiBold),
        labelMedium = style(13, 18, FontWeight.Normal),
        labelSmall = style(13, 16, FontWeight.Normal),
    )
}

@Composable
fun PilsaCoachTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PilsaLightColorScheme,
        typography = PilsaTypography,
        shapes = PilsaShapes,
        content = content,
    )
}
