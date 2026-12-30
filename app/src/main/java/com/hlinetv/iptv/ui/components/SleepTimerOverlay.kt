package com.hlinetv.iptv.ui.components

import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlinetv.iptv.R
import com.hlinetv.iptv.ui.theme.AppColors
import com.hlinetv.iptv.ui.theme.AppMotion

/**
 * 毛玻璃质感睡眠定时弹窗：一键设置 15 / 30 / 60 / 90 / 120 分钟后自动停播退出。
 */
@Composable
fun SleepTimerOverlay(
    visible: Boolean,
    remainingSeconds: Int,
    onSelectMinutes: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    if (visible) {
        BackHandler(onBack = onDismiss)
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(AppMotion.medTween()) + scaleIn(AppMotion.medTween(), initialScale = 0.93f),
        exit = fadeOut(AppMotion.fastTween()) + scaleOut(AppMotion.fastTween(), targetScale = 0.96f),
    ) {
        val presets = remember { listOf(0, 15, 30, 60, 90, 120) }
        val focusRequesters = remember { List(presets.size) { FocusRequester() } }

        LaunchedEffect(Unit) {
            withFrameNanos { }
            // 默认聚焦在 30 分钟（或若已开启定时则聚焦关闭定时）
            val defaultIdx = if (remainingSeconds > 0) 0 else 2
            runCatching { focusRequesters[defaultIdx].requestFocus() }
        }

        val glassShape = RoundedCornerShape(12.dp)
        val glassBg = Brush.verticalGradient(listOf(Color(0xE0232B3A), Color(0xD8151A24)))
        val glassBorder = Brush.verticalGradient(
            listOf(Color(0x66FFFFFF), Color(0x1CFFFFFF), Color(0x30FFFFFF))
        )

        val statusDesc = if (remainingSeconds > 0) {
            val mins = remainingSeconds / 60
            val secs = remainingSeconds % 60
            stringResource(R.string.sleep_timer_remaining, String.format("%02d:%02d", mins, secs))
        } else {
            stringResource(R.string.sleep_timer_desc)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xA807090E))
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (e.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_BACK) {
                        onDismiss()
                        true
                    } else false
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 440.dp, max = 560.dp)
                    .clip(glassShape)
                    .background(glassBg)
                    .border(1.2.dp, glassBorder, glassShape)
                    .padding(horizontal = 34.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.rail_sleep),
                    color = AppColors.TextPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = statusDesc,
                    color = if (remainingSeconds > 0) AppColors.AccentBright else AppColors.TextSecondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                )

                // 两行三列快捷定时按钮
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    presets.chunked(3).forEachIndexed { rowIdx, rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            rowItems.forEachIndexed { colIdx, mins ->
                                val idx = rowIdx * 3 + colIdx
                                val label = if (mins == 0) {
                                    stringResource(R.string.sleep_timer_off)
                                } else {
                                    stringResource(R.string.sleep_timer_mins, mins)
                                }
                                val isCurrent = (mins == 0 && remainingSeconds == 0) ||
                                    (mins > 0 && remainingSeconds > (mins - 1) * 60 && remainingSeconds <= mins * 60)
                                // 锁死 2×3 按钮网格四向边界，彻底防止焦点逃逸到背后频道列表
                                val upTarget = if (rowIdx == 0) focusRequesters[idx] else focusRequesters[idx - 3]
                                val downTarget = if (rowIdx == 1) focusRequesters[idx] else focusRequesters[idx + 3]
                                val leftTarget = if (colIdx == 0) focusRequesters[idx] else focusRequesters[idx - 1]
                                val rightTarget = if (colIdx == 2) focusRequesters[idx] else focusRequesters[idx + 1]
                                TvActionButton(
                                    text = label,
                                    primary = isCurrent,
                                    focusRequester = focusRequesters[idx],
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusProperties {
                                            up = upTarget
                                            down = downTarget
                                            left = leftTarget
                                            right = rightTarget
                                        },
                                    onClick = {
                                        onSelectMinutes(mins)
                                        onDismiss()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
