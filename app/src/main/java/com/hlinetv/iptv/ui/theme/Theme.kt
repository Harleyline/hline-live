package com.hlinetv.iptv.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object AppColors {
    val Bg = Color(0xFF0F1115)
    val Surface = Color(0xFF1A1D24)
    val SurfaceHigh = Color(0xFF232732)
    val Accent = Color(0xFF4C8DFF)
    val AccentDim = Color(0xFF2B4A80)
    val TextPrimary = Color(0xFFF2F4F8)
    val TextSecondary = Color(0xFF9AA3B2)
    val EpgBar = Color(0xFF3A4150)
    val EpgProgress = Color(0xFF4C8DFF)
    val Favorite = Color(0xFFFFC046)
}

@Composable
fun HLineTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = AppColors.Accent,
            background = AppColors.Bg,
            surface = AppColors.Surface,
            onPrimary = Color.White,
            onBackground = AppColors.TextPrimary,
            onSurface = AppColors.TextPrimary,
        ),
        content = content,
    )
}

val FocusShape = RoundedCornerShape(10.dp)
