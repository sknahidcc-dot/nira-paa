package com.nira.assistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val NiraBlack = Color(0xFF0A0D0C)
val NiraSurface = Color(0xFF121715)
val NiraSurfaceElevated = Color(0xFF19201D)
val NiraBorder = Color(0xFF25302B)
val NiraEmerald = Color(0xFF22C55E)
val NiraEmeraldSoft = Color(0xFF16A34A)
val NiraTextPrimary = Color(0xFFE8EFEA)
val NiraTextMuted = Color(0xFF96A59D)
val NiraAmber = Color(0xFFF59E0B)
val NiraRed = Color(0xFFEF4444)

private val NiraDarkScheme = darkColorScheme(
    primary = NiraEmerald,
    onPrimary = NiraBlack,
    secondary = NiraEmeraldSoft,
    onSecondary = NiraBlack,
    background = NiraBlack,
    onBackground = NiraTextPrimary,
    surface = NiraSurface,
    onSurface = NiraTextPrimary,
    surfaceVariant = NiraSurfaceElevated,
    onSurfaceVariant = NiraTextMuted,
    outline = NiraBorder,
    error = NiraRed,
    onError = Color.White
)

private val NiraTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
        color = NiraTextPrimary
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
        color = NiraTextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Medium,
        color = NiraTextPrimary
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Normal,
        color = NiraTextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal,
        color = NiraTextMuted
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        color = NiraTextMuted
    )
)

@Composable
fun NiraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NiraDarkScheme,
        typography = NiraTypography,
        content = content
    )
}
