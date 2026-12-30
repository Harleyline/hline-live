package com.hlinetv.iptv.ui.components

import android.graphics.Bitmap
import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.hlinetv.iptv.R
import com.hlinetv.iptv.ToastEvent
import com.hlinetv.iptv.push.QrUtils
import com.hlinetv.iptv.ui.theme.AppColors
import com.hlinetv.iptv.ui.theme.AppMotion
import com.hlinetv.iptv.ui.theme.CardShape
import com.hlinetv.iptv.ui.theme.FocusShape
import com.hlinetv.iptv.ui.theme.PillShape
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Clickable without Material ripple. */
fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = composed {
    clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick,
    )
}

/**
 * Deterministic TV remote click + optional long-press handler.
 * Requires KeyDown before KeyUp to prevent stray key-up leaks across route changes.
 */
fun Modifier.tvClickable(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
): Modifier = composed {
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val scope = rememberCoroutineScope()
    var longPressJob by remember { mutableStateOf<Job?>(null) }
    var longPressFired by remember { mutableStateOf(false) }
    var keyDownSeen by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { longPressJob?.cancel() }
    }

    this
        .onPreviewKeyEvent { e ->
            val code = e.nativeKeyEvent.keyCode
            if (code == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
                code == AndroidKeyEvent.KEYCODE_ENTER ||
                code == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
            ) {
                when (e.type) {
                    KeyEventType.KeyDown -> {
                        if (e.nativeKeyEvent.repeatCount == 0) {
                            keyDownSeen = true
                            longPressFired = false
                            if (currentOnLongClick != null) {
                                longPressJob?.cancel()
                                longPressJob = scope.launch {
                                    delay(480)
                                    longPressFired = true
                                    currentOnLongClick?.invoke()
                                }
                            }
                        }
                        true
                    }
                    KeyEventType.KeyUp -> {
                        longPressJob?.cancel()
                        longPressJob = null
                        val shouldClick = keyDownSeen && !longPressFired
                        keyDownSeen = false
                        longPressFired = false
                        if (shouldClick) {
                            currentOnClick()
                        }
                        true
                    }
                    else -> false
                }
            } else {
                false
            }
        }
        .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { currentOnClick() },
        )
}

/**
 * 网络台标直连加载（Coil 自动磁盘缓存，零安装包冗余，纯净无底色与光晕）。
 */
@Composable
fun ChannelLogo(
    logoUrl: String?,
    channelName: String,
    width: Dp = 40.dp,
    height: Dp = 24.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Box(
        modifier = modifier.size(width = width, height = height),
        contentAlignment = Alignment.Center,
    ) {
        if (!logoUrl.isNullOrBlank()) {
            val request = remember(logoUrl) {
                ImageRequest.Builder(context)
                    .data(logoUrl)
                    .size(120, 72)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        } else {
            Text(
                text = channelName.trim().take(2).uppercase(),
                color = AppColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

/** Breathing live indicator dot + LIVE pill. */
@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    val pulse = rememberInfiniteTransition(label = "livePulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "liveDotAlpha",
    )

    Row(
        modifier = modifier
            .clip(PillShape)
            .background(Color(0x2EFF453A))
            .border(1.dp, Color(0x4DFF453A), PillShape)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier
                .size(6.dp)
                .alpha(dotAlpha)
                .clip(CircleShape)
                .background(AppColors.LiveRed)
        )
        Text(
            text = stringResource(R.string.live_badge),
            color = Color(0xFFFF7A73),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
        )
    }
}

@Composable
fun QualityBadge(quality: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(AppColors.AccentSurface)
            .border(1.dp, AppColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = quality,
            color = AppColors.AccentBright,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** High-contrast Apple TV-style focusable button with silky scale & color animation. */
@Composable
fun TvActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.045f else 1f,
        animationSpec = AppMotion.FloatSpring,
        label = "btnScale",
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            !enabled -> AppColors.Surface
            focused -> AppColors.FocusPill
            danger -> AppColors.Danger.copy(alpha = 0.22f)
            primary -> AppColors.Accent
            else -> AppColors.SurfaceHigh
        },
        animationSpec = AppMotion.fastTween(),
        label = "btnBg",
    )
    val textColor by animateColorAsState(
        targetValue = when {
            !enabled -> AppColors.TextMuted
            focused -> AppColors.FocusText
            danger -> Color(0xFFFF7B7F)
            primary -> Color.White
            else -> AppColors.TextPrimary
        },
        animationSpec = AppMotion.fastTween(),
        label = "btnText",
    )

    Box(
        modifier = modifier
            .scale(scale)
            .clip(FocusShape)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .background(bgColor)
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) Color.White else AppColors.BorderSubtle,
                shape = FocusShape,
            )
            .then(if (enabled) Modifier.tvClickable(onClick = onClick) else Modifier)
            .padding(horizontal = 24.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 15.sp,
            fontWeight = if (focused || primary) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/**
 * 毛玻璃质感确认弹窗（支持退出挽留 60fps 小电视动效，以及默认焦点落在「再看一看」）。
 */
@Composable
fun TvConfirmOverlay(
    visible: Boolean,
    title: String,
    description: String? = null,
    confirmText: String,
    cancelText: String,
    danger: Boolean = false,
    defaultFocusCancel: Boolean = false,
    showLittleTv: Boolean = false,
    onConfirm: () -> Unit,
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
        val leftFocus = remember { FocusRequester() }
        val rightFocus = remember { FocusRequester() }

        LaunchedEffect(Unit) {
            withFrameNanos { }
            runCatching {
                if (defaultFocusCancel) rightFocus.requestFocus() else leftFocus.requestFocus()
            }
        }

        val glassShape = RoundedCornerShape(24.dp)
        val glassBg = Brush.verticalGradient(
            listOf(
                Color(0xE0232B3A),
                Color(0xD8151A24),
            )
        )
        val glassBorder = Brush.verticalGradient(
            listOf(
                Color(0x66FFFFFF),
                Color(0x1CFFFFFF),
                Color(0x30FFFFFF),
            )
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xA807090E))
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.nativeKeyEvent.keyCode) {
                        AndroidKeyEvent.KEYCODE_DPAD_UP,
                        AndroidKeyEvent.KEYCODE_DPAD_DOWN -> true // 锁死上下方向键，防止焦点逃逸到背后频道列表
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                            runCatching { leftFocus.requestFocus() }
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                            runCatching { rightFocus.requestFocus() }
                            true
                        }
                        else -> false
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 400.dp, max = 520.dp)
                    .clip(glassShape)
                    .background(glassBg)
                    .border(1.2.dp, glassBorder, glassShape)
                    .padding(horizontal = 38.dp, vertical = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showLittleTv) {
                    HLineLoadingIndicator(
                        size = 64.dp,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
                Text(
                    text = title,
                    color = AppColors.TextPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                if (!description.isNullOrBlank()) {
                    Text(
                        text = description,
                        color = AppColors.TextSecondary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center,
                    )
                }
                Row(
                    modifier = Modifier.padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    TvActionButton(
                        text = confirmText,
                        onClick = onConfirm,
                        primary = !danger && !defaultFocusCancel,
                        danger = danger && !defaultFocusCancel,
                        focusRequester = leftFocus,
                        modifier = Modifier.focusProperties {
                            up = FocusRequester.Cancel
                            down = FocusRequester.Cancel
                            left = FocusRequester.Cancel
                            right = rightFocus
                        },
                    )
                    TvActionButton(
                        text = cancelText,
                        onClick = onDismiss,
                        primary = defaultFocusCancel,
                        focusRequester = rightFocus,
                        modifier = Modifier.focusProperties {
                            up = FocusRequester.Cancel
                            down = FocusRequester.Cancel
                            left = leftFocus
                            right = FocusRequester.Cancel
                        },
                    )
                }
            }
        }
    }
}

/** Floating Apple TV-style top-center glass pill toast. */
@Composable
fun TopToastHost(
    toast: ToastEvent?,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var visible by remember { mutableStateOf(false) }
    var lastToast by remember { mutableStateOf<ToastEvent?>(null) }

    LaunchedEffect(toast?.id) {
        if (toast != null) {
            lastToast = toast
            visible = true
            delay(2_200)
            visible = false
            delay(260)
            onClear()
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible = visible && lastToast != null,
            enter = slideInVertically(AppMotion.medTween()) { -it } + fadeIn(AppMotion.medTween()),
            exit = slideOutVertically(AppMotion.fastTween()) { -it } + fadeOut(AppMotion.fastTween()),
        ) {
            val item = lastToast
            if (item != null) {
                val msg = stringResource(item.messageRes) + (item.suffix ?: "")
                Box(
                    modifier = Modifier
                        .padding(top = 18.dp)
                        .clip(PillShape)
                        .background(Color(0xF01C212B))
                        .border(1.dp, AppColors.CardBorderBrush, PillShape)
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = msg,
                        color = AppColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun QrPanel(url: String?, hint: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(CardShape)
            .background(AppColors.SurfaceElevated)
            .border(1.dp, AppColors.CardBorderBrush, CardShape)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val bitmap: Bitmap? = remember(url) {
            url?.let { runCatching { QrUtils.generate(it, 440) }.getOrNull() }
        }
        Box(
            modifier = Modifier
                .size(224.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "QR code",
                    modifier = Modifier.size(204.dp),
                )
            }
        }
        Text(
            text = hint,
            color = AppColors.TextSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp,
        )
        if (!url.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(AppColors.Bg)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = url,
                    color = AppColors.AccentBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
