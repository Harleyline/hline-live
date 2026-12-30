package com.hlinetv.iptv.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * HLine LIVE v1.5 · TiviMate 经典深海蓝灰三阶梯色系：
 * 底层（导航 #0C131D / 分组 #0F1722）→ 中层（频道大区 #192536）→ 顶层（影院大区 #213045）
 * 配标志性冰蓝强调色 (#38A8F5 / #64C4FF) 与零拖影纯白焦点胶囊 (#F2F6FC)。
 */
object AppColors {
    val Bg = Color(0xFF0F1722)
    val BgTop = Color(0xFF0F1722)
    val AmbientGlow = Color(0x2838A8F5)
    val AmbientLiveGlow = Color(0x18FF453A)

    val RailBg = Color(0xFA0C131D)
    val DrawerBg = Color(0xF5111B29)
    val GroupBg = Color(0xFF0F1722)
    val ListPanelBg = Color(0xFF192536)
    val RightDeckBg = Color(0xFF213045)
    val Surface = Color(0xFF202E42)
    val SurfaceGlass = Color(0xFF293B54)
    val SurfaceElevated = Color(0xFF293B54)
    val SurfaceHigh = Color(0xFF344966)
    val CellFocused = Color(0xFF3D5575)
    val LogoChip = Color(0xFFD9E1EC)

    val Divider = Color(0x20FFFFFF)
    val BorderSubtle = Color(0x2EFFFFFF)
    val BorderSpecular = Color(0x4DFFFFFF)
    val BorderFocus = Color(0xC2FFFFFF)

    val Accent = Color(0xFF38A8F5)
    val AccentBright = Color(0xFF64C4FF)
    val AccentDim = Color(0xFF1E3E66)
    val AccentSurface = Color(0x3038A8F5)

    val TextPrimary = Color(0xFFF3F7FC)
    val TextSecondary = Color(0xFFA4B6CD)
    val TextMuted = Color(0xFF7387A3)

    val EpgBar = Color(0xFF1B283A)
    val EpgBarNow = Color(0xFF263850)
    val EpgProgress = Color(0xFF38A8F5)
    val NowLine = Color(0xFF38A8F5)

    // 高亮电光钴蓝焦点胶囊 + 纯白文字：兼容白色台标（如 CCTV 白色台标）与彩色台标，告别白底吃白标
    val FocusPill = Color(0xFF2374E1)
    val FocusText = Color(0xFFFFFFFF)

    val Favorite = Color(0xFFFFD60A)
    val LiveRed = Color(0xFFFF453A)
    val Danger = Color(0xFFE5484D)
    val Success = Color(0xFF30D158)
    val Scrim = Color(0xA6000000)
    val OsdBg = Color(0xEB1B212D)

    val CardBorderBrush = Brush.verticalGradient(
        listOf(BorderSpecular, Divider)
    )
}

/**
 * Silky Apple-inspired motion system: critically damped springs (zero negative overshoot)
 * paired with smooth quintic ease-out curves for 60fps TV transitions.
 */
object AppMotion {
    const val FAST_MS = 175
    const val MED_MS = 270
    const val SLOW_MS = 360

    val EaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val EaseInOut = CubicBezierEasing(0.42f, 0f, 0.2f, 1f)

    fun <T> fastTween() = tween<T>(durationMillis = FAST_MS, easing = EaseOut)
    fun <T> medTween() = tween<T>(durationMillis = MED_MS, easing = EaseOut)
    fun <T> slowTween() = tween<T>(durationMillis = SLOW_MS, easing = EaseOut)

    val DpSpring = spring<Dp>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 340f,
    )
    val RailSpring = spring<Dp>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 380f,
    )
    val FloatSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 400f,
    )
}

// 统一干练小圆角矩形体系（取消大圆角胶囊，视觉更利落）
val FocusShape = RoundedCornerShape(6.dp)
val CardShape = RoundedCornerShape(10.dp)
val EpgRowShape = RoundedCornerShape(6.dp)
val PillShape = RoundedCornerShape(6.dp)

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
