package com.hlinetv.iptv.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlinetv.iptv.AppViewModel
import com.hlinetv.iptv.R
import com.hlinetv.iptv.data.Channel
import com.hlinetv.iptv.data.Programme
import com.hlinetv.iptv.player.ActiveEngine
import com.hlinetv.iptv.player.AspectMode
import com.hlinetv.iptv.player.AudioTrackOption
import com.hlinetv.iptv.player.PlaybackState
import com.hlinetv.iptv.player.PlayerManager
import com.hlinetv.iptv.ui.components.ChannelLogo
import com.hlinetv.iptv.ui.components.HLineLoadingIndicator
import com.hlinetv.iptv.ui.components.LiveBadge
import com.hlinetv.iptv.ui.components.QualityBadge
import com.hlinetv.iptv.ui.components.TvActionButton
import com.hlinetv.iptv.ui.components.tvClickable
import com.hlinetv.iptv.ui.theme.AppColors
import com.hlinetv.iptv.ui.theme.AppMotion
import com.hlinetv.iptv.ui.theme.CardShape
import com.hlinetv.iptv.ui.theme.FocusShape
import com.hlinetv.iptv.ui.theme.PillShape
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PlayerOverlay(
    vm: AppViewModel,
    current: Channel,
    zapPool: List<Channel>,
    playbackState: PlaybackState,
    activeEngine: ActiveEngine,
    videoQuality: String?,
    statusHint: String?,
    errorCode: String?,
    errorDetail: String?,
    clockMs: Long,
    refocusSignal: Int = 0,
    onSelectChannel: (Channel) -> Unit,
    onRetry: () -> Unit,
    onBackToGuide: () -> Unit,
    onRequestExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val epg by vm.epg.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val scope = rememberCoroutineScope()

    var showInfo by remember { mutableStateOf(true) }
    var osdVersion by remember { mutableIntStateOf(0) }
    var showDrawer by remember { mutableStateOf(false) }
    var showQuickMenu by remember { mutableStateOf(false) }
    var numberBuffer by remember { mutableStateOf("") }

    val activeLineIndex by PlayerManager.activeLineIndex.collectAsState()
    val totalLines by PlayerManager.totalLines.collectAsState()
    val aspectMode by PlayerManager.aspectMode.collectAsState()
    val preferSoftwareDecode by PlayerManager.preferSoftwareDecode.collectAsState()
    val audioTracks by PlayerManager.audioTracks.collectAsState()

    var okLongPressJob by remember { mutableStateOf<Job?>(null) }
    var okLongPressFired by remember { mutableStateOf(false) }
    var okDownSeen by remember { mutableStateOf(false) }
    var numberJob by remember { mutableStateOf<Job?>(null) }

    val playerFocus = remember { FocusRequester() }
    val retryFocus = remember { FocusRequester() }
    val guideFocus = remember { FocusRequester() }

    DisposableEffect(Unit) {
        onDispose {
            okLongPressJob?.cancel()
            numberJob?.cancel()
        }
    }

    LaunchedEffect(current.url) {
        showInfo = true
        osdVersion++
    }
    LaunchedEffect(showInfo, osdVersion, showDrawer, showQuickMenu) {
        if (showInfo && !showDrawer && !showQuickMenu) {
            delay(5_000)
            showInfo = false
        }
    }

    LaunchedEffect(showDrawer, showQuickMenu, playbackState, refocusSignal) {
        withFrameNanos { }
        if (!showDrawer && !showQuickMenu) {
            if (playbackState == PlaybackState.ERROR) {
                runCatching { retryFocus.requestFocus() }
            } else {
                runCatching { playerFocus.requestFocus() }
            }
        }
    }

    fun commitNumberZap() {
        numberJob?.cancel()
        val num = numberBuffer.toIntOrNull()
        numberBuffer = ""
        if (num != null) {
            vm.channelByNumber(num)?.let { ch -> onSelectChannel(ch) }
        }
    }

    BackHandler {
        when {
            showQuickMenu -> showQuickMenu = false
            showDrawer -> showDrawer = false
            playbackState == PlaybackState.ERROR -> onBackToGuide()
            else -> onRequestExit()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .focusRequester(playerFocus)
            .focusable()
            .onPreviewKeyEvent { e ->
                if (showDrawer || showQuickMenu || playbackState == PlaybackState.ERROR) {
                    return@onPreviewKeyEvent false
                }
                val code = e.nativeKeyEvent.keyCode

                if (code == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
                    code == AndroidKeyEvent.KEYCODE_ENTER ||
                    code == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
                ) {
                    return@onPreviewKeyEvent when (e.type) {
                        KeyEventType.KeyDown -> {
                            if (numberBuffer.isNotEmpty()) {
                                okDownSeen = false
                                commitNumberZap()
                            } else if (e.nativeKeyEvent.repeatCount == 0) {
                                okDownSeen = true
                                okLongPressFired = false
                                okLongPressJob?.cancel()
                                okLongPressJob = scope.launch {
                                    delay(480)
                                    okLongPressFired = true
                                    vm.toggleFavorite(current)
                                }
                            }
                            true
                        }
                        KeyEventType.KeyUp -> {
                            okLongPressJob?.cancel()
                            okLongPressJob = null
                            val openDrawer = okDownSeen && !okLongPressFired && numberBuffer.isEmpty()
                            okDownSeen = false
                            okLongPressFired = false
                            if (openDrawer) {
                                showDrawer = true
                            }
                            true
                        }
                        else -> false
                    }
                }

                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                when {
                    code == AndroidKeyEvent.KEYCODE_DPAD_UP || code == AndroidKeyEvent.KEYCODE_CHANNEL_UP -> {
                        vm.zap(current, -1, zapPool)?.let { onSelectChannel(it) }
                        true
                    }
                    code == AndroidKeyEvent.KEYCODE_DPAD_DOWN || code == AndroidKeyEvent.KEYCODE_CHANNEL_DOWN -> {
                        vm.zap(current, 1, zapPool)?.let { onSelectChannel(it) }
                        true
                    }
                    code == AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                        showDrawer = true
                        true
                    }
                    code == AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                        // 全屏播放页按右键，呼出方案 2 悬浮毛玻璃电视列表页
                        onBackToGuide()
                        true
                    }
                    code == AndroidKeyEvent.KEYCODE_INFO -> {
                        showInfo = !showInfo
                        if (showInfo) osdVersion++
                        true
                    }
                    code == AndroidKeyEvent.KEYCODE_MENU -> {
                        showQuickMenu = true
                        true
                    }
                    code in AndroidKeyEvent.KEYCODE_0..AndroidKeyEvent.KEYCODE_9 -> {
                        val digit = ('0' + (code - AndroidKeyEvent.KEYCODE_0)).toString()
                        numberBuffer = if (numberBuffer.length < 4) numberBuffer + digit else digit
                        numberJob?.cancel()
                        numberJob = scope.launch {
                            delay(1_600)
                            commitNumberZap()
                        }
                        true
                    }
                    else -> false
                }
            },
    ) {
        // Numeric zap pill
        AnimatedVisibility(
            visible = numberBuffer.isNotEmpty(),
            enter = fadeIn(AppMotion.fastTween()) + scaleIn(AppMotion.fastTween(), initialScale = 0.92f),
            exit = fadeOut(AppMotion.fastTween()) + scaleOut(AppMotion.fastTween(), targetScale = 0.94f),
            modifier = Modifier.align(Alignment.TopEnd),
        ) {
            Box(
                modifier = Modifier
                    .padding(28.dp)
                    .clip(CardShape)
                    .background(AppColors.OsdBg)
                    .border(1.dp, AppColors.CardBorderBrush, CardShape)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Text(
                    text = numberBuffer,
                    color = AppColors.TextPrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                )
            }
        }

        // 后台切源/微缓冲静默化：仅当持续缓冲或重连超过 700ms 时才浮现精致的 60fps 小电视加载动画
        val isLoadingState = playbackState == PlaybackState.BUFFERING ||
            playbackState == PlaybackState.RECONNECTING ||
            playbackState == PlaybackState.RESOLVING
        var showLoadingPill by remember { mutableStateOf(false) }
        LaunchedEffect(isLoadingState) {
            if (isLoadingState) {
                delay(700)
                showLoadingPill = true
            } else {
                showLoadingPill = false
            }
        }
        val statusText = when (playbackState) {
            PlaybackState.BUFFERING -> stringResource(R.string.buffering)
            PlaybackState.RECONNECTING -> stringResource(R.string.reconnecting)
            PlaybackState.RESOLVING -> stringResource(R.string.loading)
            else -> null
        }
        AnimatedVisibility(
            visible = showLoadingPill && statusText != null && !showDrawer,
            enter = fadeIn(AppMotion.medTween()) + slideInVertically(AppMotion.medTween()) { -it / 2 },
            exit = fadeOut(AppMotion.fastTween()),
            modifier = Modifier.align(Alignment.TopEnd),
        ) {
            if (statusText != null) {
                Row(
                    modifier = Modifier
                        .padding(top = if (numberBuffer.isNotEmpty()) 96.dp else 24.dp, end = 24.dp)
                        .clip(PillShape)
                        .background(AppColors.OsdBg)
                        .border(1.dp, AppColors.CardBorderBrush, PillShape)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HLineLoadingIndicator(size = 24.dp)
                    Text(
                        text = statusText,
                        color = AppColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        // Bottom OSD
        AnimatedVisibility(
            visible = showInfo && !showDrawer && playbackState != PlaybackState.ERROR,
            enter = slideInVertically(AppMotion.medTween()) { it / 2 } + fadeIn(AppMotion.medTween()),
            exit = slideOutVertically(AppMotion.fastTween()) { it / 2 } + fadeOut(AppMotion.fastTween()),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            PlayerBottomOsd(
                channel = current,
                isFavorite = favorites.contains(current.url),
                activeEngine = activeEngine,
                videoQuality = videoQuality,
                isLivePlaying = playbackState == PlaybackState.PLAYING,
                nowNext = remember(epg, current, clockMs) { epg?.nowNext(current, clockMs) },
                clockMs = clockMs,
            )
        }

        // Translucent left channel drawer
        AnimatedVisibility(
            visible = showDrawer,
            enter = slideInHorizontally(AppMotion.medTween()) { -it } + fadeIn(AppMotion.fastTween()),
            exit = slideOutHorizontally(AppMotion.fastTween()) { -it } + fadeOut(AppMotion.fastTween()),
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            ChannelDrawerOverlay(
                vm = vm,
                current = current,
                clockMs = clockMs,
                onSelect = { ch ->
                    showDrawer = false
                    onSelectChannel(ch)
                },
                onDismiss = { showDrawer = false },
            )
        }

        // Playback Error Card
        AnimatedVisibility(
            visible = playbackState == PlaybackState.ERROR && !showDrawer,
            enter = fadeIn(AppMotion.medTween()) + scaleIn(AppMotion.medTween(), initialScale = 0.94f),
            exit = fadeOut(AppMotion.fastTween()) + scaleOut(AppMotion.fastTween(), targetScale = 0.96f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 440.dp, max = 660.dp)
                    .clip(CardShape)
                    .background(AppColors.OsdBg)
                    .border(1.dp, AppColors.CardBorderBrush, CardShape)
                    .padding(horizontal = 30.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "${current.number}. ${current.name}",
                        color = AppColors.AccentBright,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!errorCode.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(AppColors.Danger.copy(alpha = 0.22f))
                                .border(1.dp, AppColors.Danger.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.error_code_label, errorCode),
                                color = Color(0xFFFF8A80),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.connection_failed),
                    color = AppColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (!errorDetail.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x99080A0E))
                            .border(1.dp, AppColors.Divider, RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = errorDetail,
                            color = AppColors.TextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            maxLines = 9,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TvActionButton(
                        text = stringResource(R.string.retry),
                        onClick = onRetry,
                        primary = true,
                        focusRequester = retryFocus,
                        modifier = Modifier.focusProperties {
                            up = retryFocus
                            down = retryFocus
                            left = retryFocus
                            right = guideFocus
                        },
                    )
                    TvActionButton(
                        text = stringResource(R.string.back_to_guide),
                        onClick = onBackToGuide,
                        focusRequester = guideFocus,
                        modifier = Modifier.focusProperties {
                            up = guideFocus
                            down = guideFocus
                            left = retryFocus
                            right = guideFocus
                        },
                    )
                }
            }
        }

        // 右侧「播放设置」快捷面板（线路切换 / 画面比例 / 软硬解 / 音轨 / 收藏）
        AnimatedVisibility(
            visible = showQuickMenu,
            enter = fadeIn(AppMotion.fastTween()) + slideInHorizontally(AppMotion.medTween()) { it / 2 },
            exit = fadeOut(AppMotion.fastTween()) + slideOutHorizontally(AppMotion.fastTween()) { it / 2 },
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            PlayerQuickMenu(
                channel = current,
                isFavorite = favorites.contains(current.url),
                activeLineIndex = activeLineIndex,
                totalLines = totalLines,
                aspectMode = aspectMode,
                preferSoftwareDecode = preferSoftwareDecode,
                audioTracks = audioTracks,
                onSelectLine = { idx ->
                    PlayerManager.switchLine(context, idx)
                    showQuickMenu = false
                },
                onSelectAspect = { mode -> PlayerManager.setAspectMode(mode) },
                onSelectSoftwareDecode = { soft ->
                    PlayerManager.setSoftwareDecode(context, soft)
                    showQuickMenu = false
                },
                onSelectAudio = { opt -> PlayerManager.selectAudioTrack(opt) },
                onToggleFavorite = { vm.toggleFavorite(current) },
                onDismiss = { showQuickMenu = false },
            )
        }
    }
}

@Composable
private fun PlayerQuickMenu(
    channel: Channel,
    isFavorite: Boolean,
    activeLineIndex: Int,
    totalLines: Int,
    aspectMode: AspectMode,
    preferSoftwareDecode: Boolean,
    audioTracks: List<AudioTrackOption>,
    onSelectLine: (Int) -> Unit,
    onSelectAspect: (AspectMode) -> Unit,
    onSelectSoftwareDecode: (Boolean) -> Unit,
    onSelectAudio: (AudioTrackOption) -> Unit,
    onToggleFavorite: () -> Unit,
    onDismiss: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    val isZh = Locale.getDefault().language == "zh"

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { firstFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(340.dp)
            .padding(20.dp)
            .clip(CardShape)
            .background(AppColors.OsdBg)
            .border(1.dp, AppColors.CardBorderBrush, CardShape)
            .onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown &&
                    (e.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_LEFT ||
                        e.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_MENU)
                ) {
                    onDismiss()
                    true
                } else false
            },
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(
                    text = if (isZh) "播放设置" else "Playback Options",
                    color = AppColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = channel.name,
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
            }

            if (totalLines > 1) {
                item {
                    QuickMenuHeader(if (isZh) "切换线路 ($totalLines 条可用)" else "Lines ($totalLines)")
                }
                items(totalLines) { idx ->
                    QuickMenuOption(
                        label = if (isZh) "线路 ${idx + 1}" else "Line ${idx + 1}",
                        selected = idx == activeLineIndex,
                        focusRequester = if (idx == 0) firstFocus else null,
                        onClick = { onSelectLine(idx) },
                    )
                }
            }

            item {
                QuickMenuHeader(if (isZh) "画面比例" else "Aspect Ratio")
            }
            items(AspectMode.entries.size) { i ->
                val mode = AspectMode.entries[i]
                QuickMenuOption(
                    label = if (isZh) mode.labelZh else mode.labelEn,
                    selected = aspectMode == mode,
                    focusRequester = if (totalLines <= 1 && i == 0) firstFocus else null,
                    onClick = { onSelectAspect(mode) },
                )
            }

            item {
                QuickMenuHeader(if (isZh) "解码模式" else "Decoder")
            }
            item {
                QuickMenuOption(
                    label = if (isZh) "自动（优先硬解）" else "Auto (Hardware)",
                    selected = !preferSoftwareDecode,
                    onClick = { onSelectSoftwareDecode(false) },
                )
            }
            item {
                QuickMenuOption(
                    label = if (isZh) "兼容软解（防花屏/无声）" else "Software Fallback",
                    selected = preferSoftwareDecode,
                    onClick = { onSelectSoftwareDecode(true) },
                )
            }

            if (audioTracks.size > 1) {
                item {
                    QuickMenuHeader(if (isZh) "音轨选择" else "Audio Track")
                }
                items(audioTracks, key = { it.id }) { opt ->
                    QuickMenuOption(
                        label = opt.label,
                        selected = opt.selected,
                        onClick = { onSelectAudio(opt) },
                    )
                }
            }

            item {
                QuickMenuHeader(if (isZh) "频道操作" else "Channel")
            }
            item {
                QuickMenuOption(
                    label = if (isFavorite) {
                        if (isZh) "★ 已收藏（点击取消）" else "★ Favorited (Remove)"
                    } else {
                        if (isZh) "☆ 收藏当前频道" else "☆ Add to Favorites"
                    },
                    selected = isFavorite,
                    onClick = onToggleFavorite,
                )
            }
        }
    }
}

@Composable
private fun QuickMenuHeader(text: String) {
    Text(
        text = text,
        color = AppColors.TextMuted,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp, start = 4.dp),
    )
}

@Composable
private fun QuickMenuOption(
    label: String,
    selected: Boolean,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = when {
            focused -> AppColors.FocusPill
            selected -> AppColors.Accent.copy(alpha = 0.20f)
            else -> AppColors.SurfaceHigh.copy(alpha = 0.45f)
        },
        label = "qm-bg",
    )
    val fg = when {
        focused -> AppColors.FocusText
        selected -> AppColors.TextPrimary
        else -> AppColors.TextSecondary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clip(FocusShape)
            .background(bg)
            .tvClickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 14.sp,
            fontWeight = if (focused || selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Text(
                text = "✓",
                color = if (focused) AppColors.FocusText else AppColors.Accent,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun PlayerBottomOsd(
    channel: Channel,
    isFavorite: Boolean,
    activeEngine: ActiveEngine,
    videoQuality: String?,
    isLivePlaying: Boolean,
    nowNext: Pair<Programme?, Programme?>?,
    clockMs: Long,
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val nowProg = nowNext?.first
    val nextProg = nowNext?.second

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color(0xBA090B0F), Color(0xEE090B0F))
                )
            )
            .padding(horizontal = 28.dp, vertical = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(AppColors.OsdBg)
                .border(1.dp, AppColors.CardBorderBrush, CardShape)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChannelLogo(
                    logoUrl = channel.logo,
                    channelName = channel.name,
                    width = 56.dp,
                    height = 34.dp,
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "${channel.number}",
                            color = AppColors.AccentBright,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = channel.name,
                            color = AppColors.TextPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isFavorite) {
                            Text("★", color = AppColors.Favorite, fontSize = 15.sp)
                        }
                        if (isLivePlaying) {
                            LiveBadge()
                        }
                        if (!videoQuality.isNullOrBlank()) {
                            QualityBadge(videoQuality)
                        }
                    }
                    if (channel.group.isNotBlank()) {
                        Text(
                            text = channel.group,
                            color = AppColors.TextMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Text(
                    text = timeFmt.format(Date(clockMs)),
                    color = AppColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (nowProg != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${stringResource(R.string.now)} · ${nowProg.title}",
                            color = AppColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "${timeFmt.format(Date(nowProg.startMs))} – ${timeFmt.format(Date(nowProg.endMs))}",
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                    val frac = if (nowProg.endMs > nowProg.startMs) {
                        ((clockMs - nowProg.startMs).toFloat() / (nowProg.endMs - nowProg.startMs)).coerceIn(0f, 1f)
                    } else 0f
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(3.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(AppColors.SurfaceHigh)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(frac)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(AppColors.Accent)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (nextProg != null) {
                        "${stringResource(R.string.next)}: ${timeFmt.format(Date(nextProg.startMs))} ${nextProg.title}"
                    } else "",
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = stringResource(R.string.hint_player_keys),
                    color = AppColors.TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

private data class DrawerCategory(val key: String, val title: String, val count: Int)

@Composable
private fun ChannelDrawerOverlay(
    vm: AppViewModel,
    current: Channel,
    clockMs: Long,
    onSelect: (Channel) -> Unit,
    onDismiss: () -> Unit,
) {
    val channels by vm.channels.collectAsState()
    val groups by vm.groups.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val recentUrls by vm.recentUrls.collectAsState()
    val epg by vm.epg.collectAsState()

    val favTitle = stringResource(R.string.favorites)
    val recentTitle = stringResource(R.string.recent)
    val allTitle = stringResource(R.string.all)
    val otherTitle = stringResource(R.string.other_group)
    val noEpgText = stringResource(R.string.no_epg)

    val groupCounts = remember(channels) {
        channels.groupingBy { it.group.ifBlank { "" } }.eachCount()
    }
    val categories = remember(groups, groupCounts, favorites.size, recentUrls.size, channels.size, favTitle, recentTitle, allTitle, otherTitle) {
        buildList {
            add(DrawerCategory(CATEGORY_FAVORITES, favTitle, favorites.size))
            add(DrawerCategory(CATEGORY_RECENT, recentTitle, recentUrls.size))
            add(DrawerCategory(CATEGORY_ALL, allTitle, channels.size))
            groups.forEach { g ->
                add(DrawerCategory(g, g.ifBlank { otherTitle }, groupCounts[g] ?: 0))
            }
        }
    }

    val recentOrdered = remember(channels, recentUrls) {
        val map = channels.associateBy { it.url }
        recentUrls.mapNotNull { map[it] }
    }

    var selectedCat by remember { mutableStateOf(current.group.ifBlank { CATEGORY_ALL }) }
    var inChannels by remember { mutableStateOf(true) }
    var drawerReady by remember { mutableStateOf(false) }

    val displayList = remember(channels, selectedCat, favorites, recentOrdered) {
        when (selectedCat) {
            CATEGORY_ALL -> channels
            CATEGORY_FAVORITES -> channels.filter { favorites.contains(it.url) }
            CATEGORY_RECENT -> recentOrdered
            else -> channels.filter { it.group.ifBlank { "" } == selectedCat }
        }
    }

    val focusTarget = remember(displayList, current) {
        displayList.firstOrNull { it.url == current.url } ?: displayList.firstOrNull()
    }

    val drawerScope = rememberCoroutineScope()
    var drawerFocusJob by remember { mutableStateOf<Job?>(null) }
    val catListState = rememberLazyListState()
    val chListState = rememberLazyListState()
    val catFocus = remember { FocusRequester() }
    val chFocus = remember { FocusRequester() }

    fun focusDrawerChannels(list: List<Channel> = displayList) {
        val target = list.firstOrNull { it.url == current.url } ?: list.firstOrNull() ?: return
        val idx = list.indexOfFirst { it.stableKey == target.stableKey }.coerceAtLeast(0)
        drawerFocusJob?.cancel()
        drawerFocusJob = drawerScope.launch {
            val visible = chListState.layoutInfo.visibleItemsInfo.any { it.index == idx }
            if (!visible) {
                runCatching { chListState.scrollToItem((idx - 2).coerceAtLeast(0)) }
            }
            repeat(10) { attempt ->
                withFrameNanos { }
                if (runCatching { chFocus.requestFocus(); true }.getOrDefault(false)) return@launch
                if (attempt == 2) runCatching { chListState.scrollToItem(idx) }
                delay(20)
            }
        }
    }

    fun focusDrawerCategories() {
        val catIdx = categories.indexOfFirst { it.key == selectedCat }.coerceAtLeast(0)
        drawerFocusJob?.cancel()
        drawerFocusJob = drawerScope.launch {
            val visible = catListState.layoutInfo.visibleItemsInfo.any { it.index == catIdx }
            if (!visible) {
                runCatching { catListState.scrollToItem((catIdx - 1).coerceAtLeast(0)) }
            }
            repeat(10) { attempt ->
                withFrameNanos { }
                if (runCatching { catFocus.requestFocus(); true }.getOrDefault(false)) return@launch
                if (attempt == 2) runCatching { catListState.scrollToItem(catIdx) }
                delay(20)
            }
        }
    }

    LaunchedEffect(selectedCat) {
        val idx = displayList.indexOfFirst { it.stableKey == focusTarget?.stableKey }
        if (idx >= 0) {
            runCatching { chListState.scrollToItem((idx - 2).coerceAtLeast(0)) }
        } else {
            runCatching { chListState.scrollToItem(0) }
        }
    }

    LaunchedEffect(Unit) {
        val catIdx = categories.indexOfFirst { it.key == selectedCat }.coerceAtLeast(0)
        runCatching { catListState.scrollToItem((catIdx - 1).coerceAtLeast(0)) }
        val chIdx = displayList.indexOfFirst { it.stableKey == focusTarget?.stableKey }
        if (chIdx >= 0) {
            runCatching { chListState.scrollToItem((chIdx - 2).coerceAtLeast(0)) }
        }
        repeat(10) {
            withFrameNanos { }
            if (runCatching { chFocus.requestFocus(); true }.getOrDefault(false)) return@repeat
            delay(25)
        }
        delay(60)
        drawerReady = true
    }

    BackHandler(onBack = onDismiss)

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(540.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xF70E1117), Color(0xEE12161E), Color(0xDC12161E))
                )
            )
            .border(width = 1.dp, color = AppColors.Divider)
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.nativeKeyEvent.keyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (inChannels) {
                            focusDrawerCategories()
                            true
                        } else {
                            onDismiss()
                            true
                        }
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!inChannels && displayList.isNotEmpty()) {
                            focusDrawerChannels()
                        }
                        // 焦点已在抽屉频道列时拦截右键，彻底防止焦点逃逸到全屏背景
                        true
                    }
                    else -> false
                }
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_hline_live_logo),
                contentDescription = "HLINE LIVE",
                modifier = Modifier.height(20.dp),
                contentScale = ContentScale.Fit,
            )
            Text(
                text = categories.firstOrNull { it.key == selectedCat }?.title ?: stringResource(R.string.channel_list),
                color = AppColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.Divider))

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            LazyColumn(
                state = catListState,
                verticalArrangement = Arrangement.spacedBy(3.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                modifier = Modifier
                    .width(164.dp)
                    .fillMaxHeight()
                    .onFocusChanged { if (it.hasFocus) inChannels = false },
            ) {
                items(categories, key = { it.key }) { cat ->
                    CategoryRowItem(
                        title = cat.title,
                        count = cat.count,
                        selected = selectedCat == cat.key,
                        focusRequester = if (selectedCat == cat.key) catFocus else null,
                        onFocused = {
                            if (drawerReady && selectedCat != cat.key) {
                                selectedCat = cat.key
                            }
                        },
                        onClick = {
                            selectedCat = cat.key
                            val nextList = when (cat.key) {
                                CATEGORY_ALL -> channels
                                CATEGORY_FAVORITES -> channels.filter { favorites.contains(it.url) }
                                CATEGORY_RECENT -> recentOrdered
                                else -> channels.filter { it.group.ifBlank { "" } == cat.key }
                            }
                            if (nextList.isNotEmpty()) {
                                focusDrawerChannels(nextList)
                            }
                        },
                    )
                }
            }

            Spacer(Modifier.width(8.dp))
            Box(Modifier.width(1.dp).fillMaxHeight().background(AppColors.Divider))
            Spacer(Modifier.width(8.dp))

            LazyColumn(
                state = chListState,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onFocusChanged { if (it.hasFocus) inChannels = true },
            ) {
                if (displayList.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.no_channels),
                            color = AppColors.TextMuted,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else {
                    items(displayList, key = { it.stableKey }) { ch ->
                        val isPlaying = ch.url == current.url
                        val nowTitle = remember(epg, ch, clockMs) {
                            epg?.nowNext(ch, clockMs)?.first?.title
                        }
                        DrawerChannelItem(
                            channel = ch,
                            nowTitle = nowTitle,
                            isPlaying = isPlaying,
                            isFavorite = favorites.contains(ch.url),
                            focusRequester = if (ch.stableKey == focusTarget?.stableKey) chFocus else null,
                            onClick = { onSelect(ch) },
                            onLongClick = { vm.toggleFavorite(ch) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerChannelItem(
    channel: Channel,
    nowTitle: String?,
    isPlaying: Boolean,
    isFavorite: Boolean,
    focusRequester: FocusRequester?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = when {
            focused -> AppColors.FocusPill
            isPlaying -> AppColors.AccentDim
            else -> Color.Transparent
        },
        animationSpec = AppMotion.fastTween(),
        label = "drawerChBg",
    )
    val titleColor by animateColorAsState(
        targetValue = when {
            focused -> AppColors.FocusText
            isPlaying -> AppColors.AccentBright
            else -> AppColors.TextPrimary
        },
        animationSpec = AppMotion.fastTween(),
        label = "drawerChTitle",
    )
    val subColor = if (focused) AppColors.FocusText.copy(alpha = 0.7f) else AppColors.TextMuted

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FocusShape)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .background(bg)
            .tvClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${channel.number}",
            color = if (focused) AppColors.FocusText.copy(alpha = 0.75f) else AppColors.TextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(32.dp),
            maxLines = 1,
        )
        ChannelLogo(
            logoUrl = channel.logo,
            channelName = channel.name,
            width = 36.dp,
            height = 24.dp,
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = channel.name,
                color = titleColor,
                fontSize = 14.sp,
                fontWeight = if (focused || isPlaying) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!nowTitle.isNullOrBlank()) {
                Text(
                    text = nowTitle,
                    color = subColor,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (isFavorite) {
            Spacer(Modifier.width(4.dp))
            Text("★", color = if (focused) Color(0xFFB8860B) else AppColors.Favorite, fontSize = 12.sp)
        }
        if (isPlaying) {
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(AppColors.LiveRed)
            )
        }
    }
}
