package com.hlinetv.iptv.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hlinetv.iptv.ui.theme.AppColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * HLine LIVE 专属 60fps 小电视加载动画：
 * 基于品牌 45° 等距小电视矢量造型，结合悬浮呼吸、眨眼巡视与下巴信号条流光效果，
 * 以原生刷新率连续插值渲染（零卡顿、零位图内存开销）。
 */
@Composable
fun HLineLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    bodyColor: Color = Color.White,
    screenColor: Color = AppColors.Bg,
    accentColor: Color = AppColors.AccentBright,
) {
    val transition = rememberInfiniteTransition(label = "hline-tv-loader")
    // 主循环相位 0..1（2.2 秒完整呼吸 + 眨眼 + 信号扫描周期，原生 60fps 连续渲染）
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    Canvas(modifier = modifier.size(size)) {
        val rad = phase * 2f * PI.toFloat()
        // 1. 轻柔上下悬浮 + 微微摇摆
        val floatY = sin(rad) * 3.2f
        val tiltDeg = sin(rad * 0.5f) * 2.6f

        // 2. 双眼左右巡视（平滑正弦曲线，像小电视在找信号）
        val glanceX = sin(rad) * 2.8f

        // 3. 自然眨眼（在周期 0.72..0.82 之间快速闭合再弹开）
        val blinkFactor = when {
            phase in 0.72f..0.77f -> {
                val t = (phase - 0.72f) / 0.05f
                1f - 0.86f * sin(t * PI.toFloat() * 0.5f)
            }
            phase in 0.77f..0.82f -> {
                val t = (phase - 0.77f) / 0.05f
                0.14f + 0.86f * sin(t * PI.toFloat() * 0.5f)
            }
            else -> 1f
        }

        // 4. 下巴横线信号流光位置（-1..1）
        val pulsePos = (0.5f - 0.5f * cos(rad * 2f))

        // 映射到 100×108 品牌原始坐标系（留出 10% 上下悬浮边距）
        val scale = minOf(this.size.width / 116f, this.size.height / 124f)
        val ox = (this.size.width - 100f * scale) * 0.5f
        val oy = (this.size.height - 108f * scale) * 0.5f + floatY * scale

        withTransform({
            translate(left = ox, top = oy)
            rotate(degrees = tiltDeg, pivot = Offset(50f * scale, 54f * scale))
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
        }) {
            // 品牌 45° 等距圆角六边形机身（1:1 复刻 SVG 曲线）
            val bodyPath = Path().apply {
                moveTo(38.0f, 5.5f)
                cubicTo(45.5f, 1.5f, 55.0f, 1.8f, 62.5f, 5.8f)
                lineTo(86.0f, 18.8f)
                cubicTo(93.8f, 23.2f, 97.5f, 30.8f, 97.5f, 40.0f)
                lineTo(97.5f, 67.5f)
                cubicTo(97.5f, 76.5f, 93.2f, 84.2f, 85.2f, 88.8f)
                lineTo(61.5f, 102.2f)
                cubicTo(54.0f, 106.4f, 45.0f, 106.2f, 37.5f, 101.8f)
                lineTo(14.2f, 88.2f)
                cubicTo(6.5f, 83.6f, 2.5f, 75.8f, 2.5f, 66.8f)
                lineTo(2.5f, 39.8f)
                cubicTo(2.5f, 30.5f, 6.8f, 22.8f, 14.8f, 18.2f)
                close()
            }
            drawPath(path = bodyPath, color = bodyColor)

            // 右侧面等距屏幕 + 双眼 + 下巴信号线（精确匹配 SVG skewY(-28.5°) scale(0.84, 1.0)）
            val nc = drawContext.canvas.nativeCanvas
            nc.save()
            nc.translate(50.5f, 49.2f)
            nc.skew(0f, tan(-28.5 * PI / 180.0).toFloat())
            nc.scale(0.84f, 1.0f)

            // 深色圆角屏幕
            drawRoundRect(
                color = screenColor,
                topLeft = Offset(5.2f, 5.2f),
                size = Size(40.6f, 37.2f),
                cornerRadius = CornerRadius(9.2f, 9.2f),
            )

            // 两只胶囊眼睛（眨眼 + 左右巡视）
            val eyeH = 15.2f * blinkFactor
            val eyeTop = 16.2f + (15.2f - eyeH) * 0.5f
            val eyeRadius = minOf(3.2f, eyeH * 0.5f)
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(15.0f + glanceX, eyeTop),
                size = Size(6.4f, eyeH),
                cornerRadius = CornerRadius(eyeRadius, eyeRadius),
            )
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(29.6f + glanceX, eyeTop),
                size = Size(6.4f, eyeH),
                cornerRadius = CornerRadius(eyeRadius, eyeRadius),
            )

            // 下巴信号槽底色 + 动态流光点
            drawRoundRect(
                color = screenColor,
                topLeft = Offset(15.0f, 46.2f),
                size = Size(21.0f, 3.0f),
                cornerRadius = CornerRadius(1.5f, 1.5f),
            )
            val shimmerW = 7.5f
            val shimmerX = 15.0f + (21.0f - shimmerW) * pulsePos
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(shimmerX, 46.2f),
                size = Size(shimmerW, 3.0f),
                cornerRadius = CornerRadius(1.5f, 1.5f),
            )

            nc.restore()
        }
    }
}
