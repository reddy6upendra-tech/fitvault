package com.fitvault.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Editorial Lookbook Design System (Warm Linen & Espresso Palette).
 * Symbol names kept stable across modules while visually delivering a refined magazine aesthetic.
 */
object BrutalColors {
    val Cream = Color(0xFFFAF7F2)      // Warm Linen Ivory canvas
    val White = Color(0xFFFFFFFF)      // Crisp Lookbook Paper surface
    val Black = Color(0xFF181512)      // Deep Espresso Charcoal ink & hairline borders
    val Lime = Color(0xFFDDE5D7)       // Warm Sage Linen (primary subtle editorial CTA)
    val Yellow = Color(0xFFEDE2CE)     // Champagne Sandstone (selected tags & callouts)
    val Coral = Color(0xFFEED3C8)      // Soft Terracotta Rose (try-on & subtle highlights)
    val Blue = Color(0xFF2D4356)       // Deep Slate Chambray (weather / info button)
    val Lilac = Color(0xFFEAE3EE)      // Muted Mauve Mist (Style DNA & log accent)
    val SoftGrey = Color(0xFFF2ECE1)   // Warm Oat neutral surface
    val Hairline = Color(0xFFDAD1C3)   // Delicate editorial rule & card border
    val MutedText = Color(0xFF6B6257)  // Warm Taupe caption text
    val Mint = Color(0xFFE1EAE0)       // Soft Eucalyptus
    val GoldStar = Color(0xFFD49A35)   // Editorial Champagne Amber for star ratings
}

object BrutalDimens {
    val BorderThick = 1.dp
    val BorderHeavy = 1.5.dp
    val ShadowOffset = 0.dp
    val ShadowPressedOffset = 0.dp
    val CornerSharp = 8.dp
    val CornerTight = 12.dp
    val CornerCard = 16.dp
}

private val EditorialLightColorScheme = lightColorScheme(
    primary = BrutalColors.Black,
    onPrimary = BrutalColors.Cream,
    secondary = BrutalColors.Yellow,
    onSecondary = BrutalColors.Black,
    tertiary = BrutalColors.Coral,
    onTertiary = BrutalColors.Black,
    background = BrutalColors.Cream,
    onBackground = BrutalColors.Black,
    surface = BrutalColors.White,
    onSurface = BrutalColors.Black,
    surfaceVariant = BrutalColors.SoftGrey,
    onSurfaceVariant = BrutalColors.MutedText,
    outline = BrutalColors.Hairline
)

val BrutalTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp,
        color = BrutalColors.Black
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
        color = BrutalColors.Black
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
        color = BrutalColors.Black
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp,
        color = BrutalColors.Black
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.3.sp,
        color = BrutalColors.Black
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = BrutalColors.Black
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = BrutalColors.Black
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.6.sp,
        color = BrutalColors.Black
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.7.sp,
        color = BrutalColors.Black
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.5.sp,
        color = BrutalColors.Black
    )
)

val BrutalShapes = Shapes(
    extraSmall = RoundedCornerShape(BrutalDimens.CornerSharp),
    small = RoundedCornerShape(BrutalDimens.CornerTight),
    medium = RoundedCornerShape(BrutalDimens.CornerCard),
    large = RoundedCornerShape(BrutalDimens.CornerCard),
    extraLarge = RoundedCornerShape(BrutalDimens.CornerCard)
)

@Composable
fun FitVaultTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EditorialLightColorScheme,
        typography = BrutalTypography,
        shapes = BrutalShapes,
        content = content
    )
}
