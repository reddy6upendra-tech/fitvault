package com.fitvault.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Crinkle Editorial Design System (Light Editorial Linen & Dark Luxury Obsidian).
 * Mutable-state palette allows instant live theme switching across all screens.
 */
object BrutalColors {
    var Cream by mutableStateOf(Color(0xFFFAF7F2))
    var White by mutableStateOf(Color(0xFFFFFFFF))
    var Black by mutableStateOf(Color(0xFF181512))
    var Lime by mutableStateOf(Color(0xFFDDE5D7))
    var Yellow by mutableStateOf(Color(0xFFEDE2CE))
    var Coral by mutableStateOf(Color(0xFFEED3C8))
    var Blue by mutableStateOf(Color(0xFF2D4356))
    var Lilac by mutableStateOf(Color(0xFFEAE3EE))
    var SoftGrey by mutableStateOf(Color(0xFFF2ECE1))
    var Hairline by mutableStateOf(Color(0xFFDAD1C3))
    var MutedText by mutableStateOf(Color(0xFF6B6257))
    var Mint by mutableStateOf(Color(0xFFE1EAE0))
    var GoldStar by mutableStateOf(Color(0xFFD49A35))
    var IsDark by mutableStateOf(false)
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
    primary = Color(0xFF181512),
    onPrimary = Color(0xFFFAF7F2),
    secondary = Color(0xFFEDE2CE),
    onSecondary = Color(0xFF181512),
    tertiary = Color(0xFFEED3C8),
    onTertiary = Color(0xFF181512),
    background = Color(0xFFFAF7F2),
    onBackground = Color(0xFF181512),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF181512),
    surfaceVariant = Color(0xFFF2ECE1),
    onSurfaceVariant = Color(0xFF6B6257),
    outline = Color(0xFFDAD1C3)
)

private val EditorialDarkColorScheme = darkColorScheme(
    primary = Color(0xFFF5EFE6),
    onPrimary = Color(0xFF111010),
    secondary = Color(0xFF352D24),
    onSecondary = Color(0xFFF5EFE6),
    tertiary = Color(0xFF3C2926),
    onTertiary = Color(0xFFF5EFE6),
    background = Color(0xFF111010),
    onBackground = Color(0xFFF5EFE6),
    surface = Color(0xFF1D1B1A),
    onSurface = Color(0xFFF5EFE6),
    surfaceVariant = Color(0xFF262321),
    onSurfaceVariant = Color(0xFFAFA598),
    outline = Color(0xFF8C7756)
)

fun buildCrinkleTypography(ink: Color): Typography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp,
        color = ink
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
        color = ink
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
        color = ink
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp,
        color = ink
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.3.sp,
        color = ink
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = ink
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = ink
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.6.sp,
        color = ink
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.7.sp,
        color = ink
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.5.sp,
        color = ink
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
fun FitVaultTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    if (BrutalColors.IsDark != darkTheme) {
        BrutalColors.IsDark = darkTheme
        if (darkTheme) {
            BrutalColors.Cream = Color(0xFF111010)
            BrutalColors.White = Color(0xFF1D1B1A)
            BrutalColors.Black = Color(0xFFF5EFE6)
            BrutalColors.Lime = Color(0xFF2B3B2E)
            BrutalColors.Yellow = Color(0xFF352D24)
            BrutalColors.Coral = Color(0xFF3C2926)
            BrutalColors.Blue = Color(0xFF2B3A4A)
            BrutalColors.Lilac = Color(0xFF2D2634)
            BrutalColors.SoftGrey = Color(0xFF262321)
            BrutalColors.Hairline = Color(0xFF8C7756)
            BrutalColors.MutedText = Color(0xFFAFA598)
            BrutalColors.Mint = Color(0xFF223026)
            BrutalColors.GoldStar = Color(0xFFE5B34A)
        } else {
            BrutalColors.Cream = Color(0xFFFAF7F2)
            BrutalColors.White = Color(0xFFFFFFFF)
            BrutalColors.Black = Color(0xFF181512)
            BrutalColors.Lime = Color(0xFFDDE5D7)
            BrutalColors.Yellow = Color(0xFFEDE2CE)
            BrutalColors.Coral = Color(0xFFEED3C8)
            BrutalColors.Blue = Color(0xFF2D4356)
            BrutalColors.Lilac = Color(0xFFEAE3EE)
            BrutalColors.SoftGrey = Color(0xFFF2ECE1)
            BrutalColors.Hairline = Color(0xFFDAD1C3)
            BrutalColors.MutedText = Color(0xFF6B6257)
            BrutalColors.Mint = Color(0xFFE1EAE0)
            BrutalColors.GoldStar = Color(0xFFD49A35)
        }
    }

    val ink = BrutalColors.Black
    MaterialTheme(
        colorScheme = if (darkTheme) EditorialDarkColorScheme else EditorialLightColorScheme,
        typography = buildCrinkleTypography(ink),
        shapes = BrutalShapes,
        content = content
    )
}
