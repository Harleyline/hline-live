package com.hlinetv.iptv.ui.screens

import android.view.KeyEvent as AndroidKeyEvent
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.hlinetv.iptv.R
import com.hlinetv.iptv.data.Channel
import com.hlinetv.iptv.player.PlayerManager
import com.hlinetv.iptv.ui.components.ChannelLogo
import com.hlinetv.iptv.ui.components.TvActionButton
import com.hlinetv.iptv.ui.components.tvClickable
import com.hlinetv.iptv.ui.theme.AppColors
import com.hlinetv.iptv.ui.theme.AppMotion
import com.hlinetv.iptv.ui.theme.FocusShape
import com.hlinetv.iptv.ui.theme.PillShape

/**
 * 多画面同屏播放器（对标 TiviMate / APTV Multi-View）：
 * - 支持 2 画面（左右分屏）与 4 画面（2×2 四宫格）实时并发播放
 * - 遥控器方向键切换焦点格并自动切换声音焦点（非焦点格自动静音）
 * - OK 键给当前格换台；菜单键一键切换 2/4 画面或将当前格放大全屏
 */
@OptIn(UnstableApi::class)
@Composable
fun MultiViewScreen(
    channels: List<Channel>,
    initialChannel: Channel?,
    onOpenFullscreen: (Channel) -> Unit,
    onBack: () -> Unit,
) {
    // 默认 2 画面（更流畅省内存），按菜单键可切 4 画面
    var slotCount by remember { mutableIntStateOf(2) }
    var focusedSlot by remember { mutableIntStateOf(0) }
    var pickingForSlot by remember { mutableStateOf<Int?>(null) }
    var showToolbar by remember { mutableStateOf(false) }

    val slotChannels = remember {
        mutableStateListOf<Channel?>().apply {
            val seed = ArrayList<Channel>(4)
            if (initialChannel != null) seed.add(initialChannel)
            for (ch in channels) {
                if (seed.size >= 4) break
                if (seed.none { it.url == ch.url }) seed.add(ch)
            }
            repeat(4) { i -> add(seed.getOrNull(i)) }
        }
    }

    val tileFocusRequesters = remember { List(4) { FocusRequester() } }
    val toolbarFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { tileFocusRequesters[0].requestFocus() }
    }

    BackHandler {
        when {
            pickingForSlot != null -> pickingForSlot = null
            showToolbar -> {
                showToolbar = false
                runCatching { tileFocusRequesters[focusedSlot.coerceIn(0, slotCount - 1)].requestFocus() }
            }
            else -> onBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.nativeKeyEvent.keyCode) {
                    AndroidKeyEvent.KEYCODE_MENU -> {
                        if (pickingForSlot == null) {
                            showToolbar = !showToolbar
                            if (!showToolbar) {
                                runCatching { tileFocusRequesters[focusedSlot.coerceIn(0, slotCount - 1)].requestFocus() }
                            }
                        }
                        true
                    }
                    else -> false
                }
            },
    ) {
        if (slotCount == 2) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(2) { idx ->
                    MultiViewTile(
                        channel = slotChannels[idx],
                        slotIndex = idx,
                        isFocused = focusedSlot == idx,
                        focusRequester = tileFocusRequesters[idx],
                        onFocused = { focusedSlot = idx },
                        onClick = { pickingForSlot = idx },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(2) { rowIdx ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        repeat(2) { colIdx ->
                            val idx = rowIdx * 2 + colIdx
                            MultiViewTile(
                                channel = slotChannels[idx],
                                slotIndex = idx,
                                isFocused = focusedSlot == idx,
                                focusRequester = tileFocusRequesters[idx],
                                onFocused = { focusedSlot = idx },
                                onClick = { pickingForSlot = idx },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        }

        // 底部轻提示条
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
                .clip(PillShape)
                .background(Color(0xBA141822))
                .border(1.dp, AppColors.BorderSubtle, PillShape)
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            Text(
                text = stringResource(R.string.multiview_hint),
                color = AppColors.TextSecondary,
                fontSize = 11.sp,
            )
        }

        // 顶部毛玻璃控制栏（菜单键呼出：切换 2/4 画面、当前格全屏、退出）
        AnimatedVisibility(
            visible = showToolbar && pickingForSlot == null,
            enter = fadeIn(AppMotion.fastTween()),
            exit = fadeOut(AppMotion.fastTween()),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            LaunchedEffect(Unit) {
                withFrameNanos { }
                runCatching { toolbarFocus.requestFocus() }
            }
            val barShape = RoundedCornerShape(18.dp)
            Row(
                modifier = Modifier
                    .padding(top = 20.dp)
                    .clip(barShape)
                    .background(Brush.verticalGradient(listOf(Color(0xE6232B3A), Color(0xDC151A24))))
                    .border(1.2.dp, AppColors.CardBorderBrush, barShape)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvActionButton(
                    text = if (slotCount == 2) stringResource(R.string.multiview_switch_4)
                    else stringResource(R.string.multiview_switch_2),
                    primary = true,
                    focusRequester = toolbarFocus,
                    onClick = {
                        slotCount = if (slotCount == 2) 4 else 2
                        focusedSlot = focusedSlot.coerceIn(0, slotCount - 1)
                        showToolbar = false
                    },
                )
                TvActionButton(
                    text = stringResource(R.string.multiview_fullscreen),
                    onClick = {
                        val ch = slotChannels.getOrNull(focusedSlot)
                        if (ch != null) onOpenFullscreen(ch)
                    },
                )
                TvActionButton(
                    text = stringResource(R.string.back_to_guide),
                    onClick = onBack,
                )
            }
        }

        // 毛玻璃频道选择浮层（点击任意格更换该格频道）
        val targetSlot = pickingForSlot
        AnimatedVisibility(
            visible = targetSlot != null,
            enter = fadeIn(AppMotion.fastTween()),
            exit = fadeOut(AppMotion.fastTween()),
        ) {
            if (targetSlot != null) {
                MultiViewChannelPicker(
                    slotNumber = targetSlot + 1,
                    channels = channels,
                    currentUrl = slotChannels[targetSlot]?.url,
                    onSelect = { ch ->
                        slotChannels[targetSlot] = ch
                        pickingForSlot = null
                        runCatching { tileFocusRequesters[targetSlot].requestFocus() }
                    },
                    onDismiss = {
                        pickingForSlot = null
                        runCatching { tileFocusRequesters[targetSlot].requestFocus() }
                    },
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun MultiViewTile(
    channel: Channel?,
    slotIndex: Int,
    isFocused: Boolean,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember(slotIndex) {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(4_000, 15_000, 600, 1_500)
            .build()
        val dsFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(PlayerManager.DEFAULT_UA)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(12_000)
            .setAllowCrossProtocolRedirects(true)
        ExoPlayer.Builder(context.applicationContext)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dsFactory))
            .setLoadControl(loadControl)
            .build()
    }

    DisposableEffect(player) {
        onDispose {
            player.stop()
            player.release()
        }
    }

    LaunchedEffect(channel?.url) {
        val url = channel?.url?.substringBefore('|')?.trim()
        if (url.isNullOrBlank()) {
            player.stop()
            player.clearMediaItems()
        } else {
            val builder = MediaItem.Builder().setUri(url)
            if (url.contains(".m3u8", ignoreCase = true)) {
                builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            }
            player.setMediaItem(builder.build())
            player.prepare()
            player.playWhenReady = true
        }
    }

    // 焦点格独享声音输出，其余画面自动静音
    LaunchedEffect(isFocused) {
        player.volume = if (isFocused) 1f else 0f
    }

    val tileShape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(tileShape)
            .background(AppColors.Bg)
            .border(
                width = if (isFocused) 2.5.dp else 1.dp,
                color = if (isFocused) AppColors.AccentBright else AppColors.Divider,
                shape = tileShape,
            )
            .focusRequester(focusRequester)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .tvClickable(onClick = onClick)
            .focusable(),
    ) {
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.view_player, null) as PlayerView).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    isFocusable = false
                    isFocusableInTouchMode = false
                    descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    this.player = player
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // 左上角频道与声音焦点标签
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(PillShape)
                .background(if (isFocused) Color(0xDC161D2A) else Color(0x9910141D))
                .border(
                    1.dp,
                    if (isFocused) AppColors.Accent.copy(alpha = 0.7f) else AppColors.Divider,
                    PillShape,
                )
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (isFocused) "🔊" else "🔇",
                fontSize = 11.sp,
            )
            Text(
                text = channel?.name ?: "画面 ${slotIndex + 1}",
                color = if (isFocused) AppColors.TextPrimary else AppColors.TextSecondary,
                fontSize = 12.sp,
                fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MultiViewChannelPicker(
    slotNumber: Int,
    channels: List<Channel>,
    currentUrl: String?,
    onSelect: (Channel) -> Unit,
    onDismiss: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { firstFocus.requestFocus() }
    }

    val glassShape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xA807090E)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(500.dp)
                .fillMaxHeight(0.78f)
                .clip(glassShape)
                .background(Brush.verticalGradient(listOf(Color(0xE6232B3A), Color(0xDC151A24))))
                .border(1.2.dp, AppColors.CardBorderBrush, glassShape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.multiview_pick_title, slotNumber),
                color = AppColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                itemsIndexed(channels, key = { _, ch -> ch.stableKey }) { idx, ch ->
                    var focused by remember { mutableStateOf(false) }
                    val isSelected = ch.url == currentUrl
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(FocusShape)
                            .then(if (idx == 0) Modifier.focusRequester(firstFocus) else Modifier)
                            .onFocusChanged { focused = it.isFocused }
                            .background(
                                when {
                                    focused -> AppColors.FocusPill
                                    isSelected -> AppColors.AccentDim.copy(alpha = 0.78f)
                                    else -> AppColors.Surface.copy(alpha = 0.65f)
                                }
                            )
                            .tvClickable(onClick = { onSelect(ch) })
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ChannelLogo(logoUrl = ch.logo, channelName = ch.name, width = 38.dp, height = 22.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = ch.name,
                            color = if (focused) AppColors.FocusText else AppColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = if (focused || isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (ch.group.isNotBlank()) {
                            Text(
                                text = ch.group,
                                color = if (focused) AppColors.FocusText.copy(alpha = 0.65f) else AppColors.TextMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TvActionButton(text = stringResource(R.string.cancel), onClick = onDismiss)
            }
        }
    }
}
