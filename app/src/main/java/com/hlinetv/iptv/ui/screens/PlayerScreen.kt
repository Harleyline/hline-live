package com.hlinetv.iptv.ui.screens

import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import com.hlinetv.iptv.AppViewModel
import com.hlinetv.iptv.R
import com.hlinetv.iptv.data.Channel
import com.hlinetv.iptv.player.PlayerManager
import com.hlinetv.iptv.ui.theme.AppColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PlayerScreen(vm: AppViewModel, startChannel: Channel, onExit: (String) -> Unit) {
    val context = LocalContext.current
    val channels by vm.channels.collectAsState()
    val epg by vm.epg.collectAsState()
    val scope = rememberCoroutineScope()

    var current by remember { mutableStateOf(startChannel) }
    var showInfo by remember { mutableStateOf(true) }
    var numberBuffer by remember { mutableStateOf("") }
    var playError by remember { mutableStateOf(false) }
    val playerFocus = remember { FocusRequester() }

    // Take focus so remote keys are handled here, not by the list underneath.
    LaunchedEffect(Unit) { playerFocus.requestFocus() }

    fun playChannel(ch: Channel) {
        current = ch
        playError = false
        showInfo = true
    }

    // Playback follows [current]; remember it as last channel / recent.
    LaunchedEffect(current) {
        vm.recordPlayback(current)
        playError = false
        val ok = PlayerManager.play(current) { }
        if (!ok) playError = true
    }

    // Auto-hide the info bar after a few seconds.
    LaunchedEffect(showInfo, current) {
        if (showInfo) {
            delay(5000)
            showInfo = false
        }
    }

    BackHandler(onBack = { onExit(current.url) })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(playerFocus)
            .focusable()
            .background(Color.Black)
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
                val code = e.nativeKeyEvent.keyCode
                when {
                    code == AndroidKeyEvent.KEYCODE_DPAD_UP || code == AndroidKeyEvent.KEYCODE_CHANNEL_UP -> {
                        vm.zap(current, -1)?.let { playChannel(it) }
                        true
                    }
                    code == AndroidKeyEvent.KEYCODE_DPAD_DOWN || code == AndroidKeyEvent.KEYCODE_CHANNEL_DOWN -> {
                        vm.zap(current, 1)?.let { playChannel(it) }
                        true
                    }
                    code == AndroidKeyEvent.KEYCODE_DPAD_CENTER || code == AndroidKeyEvent.KEYCODE_ENTER -> {
                        showInfo = !showInfo
                        true
                    }
                    code == AndroidKeyEvent.KEYCODE_BACK -> false
                    code in AndroidKeyEvent.KEYCODE_0..AndroidKeyEvent.KEYCODE_9 -> {
                        val digit = ('0' + (code - AndroidKeyEvent.KEYCODE_0)).toString()
                        numberBuffer += digit
                        val pending = numberBuffer
                        scope.launch {
                            delay(2500)
                            if (numberBuffer == pending && pending.isNotEmpty()) {
                                pending.toIntOrNull()?.let { n ->
                                    vm.channelByNumber(n)?.let { playChannel(it) }
                                }
                                numberBuffer = ""
                            }
                        }
                        true
                    }
                    else -> false
                }
            },
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = PlayerManager.ensure(ctx)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Digit buffer indicator
        if (numberBuffer.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(28.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppColors.Surface)
                    .padding(horizontal = 24.dp, vertical = 14.dp),
            ) {
                Text(numberBuffer, color = AppColors.TextPrimary, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Info bar
        AnimatedVisibility(
            visible = showInfo,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopStart),
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xCC1A1D24))
                    .padding(horizontal = 24.dp, vertical = 18.dp)
                    .width(560.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "${current.number}. ${current.name}",
                    color = AppColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
                val nowNext = epg?.nowNext(current, System.currentTimeMillis())
                Text(
                    stringResource(R.string.now) + ": " + (nowNext?.first?.title ?: stringResource(R.string.no_epg)),
                    color = AppColors.TextSecondary,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                nowNext?.second?.let { next ->
                    Text(
                        stringResource(R.string.next) + ": " + next.title,
                        color = AppColors.TextSecondary,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Channel quick list on the right side while the info bar is visible
        AnimatedVisibility(
            visible = showInfo,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            val groupChannels = remember(channels, current) {
                channels.filter { it.group == current.group }
                    .ifEmpty { channels }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(340.dp)
                    .background(Color(0xB30F1115))
                    .padding(vertical = 12.dp),
            ) {
                items(groupChannels.size) { i ->
                    val ch = groupChannels[i]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (ch.url == current.url) AppColors.AccentDim else Color.Transparent)
                            .clickableNoRipple { playChannel(ch) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${ch.number}",
                            color = AppColors.TextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.size(width = 44.dp, height = 20.dp),
                        )
                        Text(
                            ch.name,
                            color = AppColors.TextPrimary,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (playError) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(16.dp))
                    .background(AppColors.Surface)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    if (current.isYoutube) stringResource(R.string.yt_failed) else stringResource(R.string.connection_failed),
                    color = AppColors.TextPrimary,
                    fontSize = 17.sp,
                )
                if (current.isYoutube) {
                    Text(
                        stringResource(R.string.open_youtube),
                        color = AppColors.Accent,
                        fontSize = 16.sp,
                        modifier = Modifier.clickableNoRipple {
                            runCatching {
                                val intent = android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(current.url),
                                )
                                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            }
                        },
                    )
                }
            }
        }
    }
}

/** Clickable without the material ripple. */
private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = composed {
    clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick,
    )
}
