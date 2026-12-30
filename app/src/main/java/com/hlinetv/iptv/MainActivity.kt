package com.hlinetv.iptv

import android.app.Activity
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.hlinetv.iptv.data.Channel
import com.hlinetv.iptv.player.ActiveEngine
import com.hlinetv.iptv.player.PlayerManager
import com.hlinetv.iptv.player.ProgramReminderManager
import com.hlinetv.iptv.player.SleepTimerManager
import com.hlinetv.iptv.push.PushServer
import com.hlinetv.iptv.push.QrUtils
import com.hlinetv.iptv.ui.components.HLineLoadingIndicator
import com.hlinetv.iptv.ui.components.SleepTimerOverlay
import com.hlinetv.iptv.ui.components.TopToastHost
import com.hlinetv.iptv.ui.components.TvActionButton
import com.hlinetv.iptv.ui.components.TvConfirmOverlay
import com.hlinetv.iptv.ui.screens.BrowseFocusTarget
import com.hlinetv.iptv.ui.screens.BrowseNavRail
import com.hlinetv.iptv.ui.screens.BrowseSection
import com.hlinetv.iptv.ui.screens.CONTENT_H_PAD_DP
import com.hlinetv.iptv.ui.screens.MainScreen
import com.hlinetv.iptv.ui.screens.MultiViewScreen
import com.hlinetv.iptv.ui.screens.PREVIEW_HEIGHT_DP
import com.hlinetv.iptv.ui.screens.PREVIEW_TOP_DP
import com.hlinetv.iptv.ui.screens.PREVIEW_WIDTH_DP
import com.hlinetv.iptv.ui.screens.PlayerOverlay
import com.hlinetv.iptv.ui.screens.RAIL_COLLAPSED_DP
import com.hlinetv.iptv.ui.screens.SettingsScreen
import com.hlinetv.iptv.ui.screens.SetupScreen
import com.hlinetv.iptv.ui.screens.THEATRE_RIGHT_PAD_DP
import com.hlinetv.iptv.ui.screens.THEATRE_VIDEO_Y_DP
import com.hlinetv.iptv.ui.screens.theatrePreviewHeight
import com.hlinetv.iptv.ui.screens.theatrePreviewWidth
import com.hlinetv.iptv.ui.theme.AppColors
import com.hlinetv.iptv.ui.theme.AppMotion
import com.hlinetv.iptv.ui.theme.CardShape
import com.hlinetv.iptv.ui.theme.HLineTheme
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay

private enum class AppRoute {
    BROWSE,
    FULLSCREEN,
    MULTIVIEW,
    SETTINGS,
}

class MainActivity : ComponentActivity() {

    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var pushServer: PushServer? = null
    private var wasPlayingBeforeStop = false

    var appViewModel: AppViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installCrashLogger()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            HLineTheme {
                App()
            }
        }
    }

    private fun installCrashLogger() {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        val crashFile = File(filesDir, "last_crash.txt")
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sb = StringBuilder()
                sb.append(throwable.javaClass.name).append(": ").append(throwable.message ?: "").append("\n")
                throwable.stackTrace.take(8).forEach { el ->
                    sb.append("  at ").append(el.className.substringAfterLast('.'))
                        .append('.').append(el.methodName)
                        .append('(').append(el.fileName ?: "?").append(':').append(el.lineNumber).append(")\n")
                }
                throwable.cause?.let { c ->
                    sb.append("Caused by: ").append(c.javaClass.name).append(": ").append(c.message ?: "").append("\n")
                    c.stackTrace.take(5).forEach { el ->
                        sb.append("  at ").append(el.className.substringAfterLast('.'))
                            .append('.').append(el.methodName)
                            .append('(').append(el.fileName ?: "?").append(':').append(el.lineNumber).append(")\n")
                    }
                }
                crashFile.writeText(sb.toString())
            }
            prev?.uncaughtException(thread, throwable)
        }
    }

    override fun onStart() {
        super.onStart()
        if (wasPlayingBeforeStop) {
            wasPlayingBeforeStop = false
            PlayerManager.resumeFromBackground(this)
        }
    }

    override fun onResume() {
        super.onResume()
        if (wasPlayingBeforeStop) {
            wasPlayingBeforeStop = false
            PlayerManager.resumeFromBackground(this)
        }
        startPushServer()
    }

    override fun onPause() {
        pushServer?.stop()
        pushServer = null
        // 退后台或关闭页面时在 onPause 第一时间静音并停播，避免按 Home 或退出后仍有声音残留
        if (isFinishing) {
            wasPlayingBeforeStop = false
            PlayerManager.release()
        } else if (PlayerManager.currentChannel != null) {
            wasPlayingBeforeStop = true
            PlayerManager.pause()
        }
        super.onPause()
    }

    override fun onStop() {
        if (isFinishing) {
            wasPlayingBeforeStop = false
            PlayerManager.release()
        } else if (PlayerManager.currentChannel != null) {
            wasPlayingBeforeStop = true
            // 按 Home 退到后台时彻底释放硬解码器，防止抢占 HLine Home 航拍壁纸解码器
            PlayerManager.suspendToBackground()
        }
        super.onStop()
    }

    private fun startPushServer() {
        if (pushServer != null) return
        runCatching {
            pushServer = PushServer.start(
                context = this,
                scope = activityScope,
                pageStrings = PushServer.PhonePageStrings(
                    title = getString(R.string.phone_page_title),
                    playlistUrl = getString(R.string.phone_playlist_url),
                    epgUrl = getString(R.string.phone_epg_url),
                    name = getString(R.string.phone_playlist_name),
                    send = getString(R.string.phone_send),
                    sent = getString(R.string.phone_sent),
                ),
                onSubmitted = { playlistUrl, epgUrl, name ->
                    appViewModel?.addSource(playlistUrl, name, epgUrl)
                },
            )
        }
    }

    override fun onDestroy() {
        activityScope.cancel()
        PlayerManager.release()
        super.onDestroy()
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun App() {
    val vm: AppViewModel = viewModel()
    val context = LocalContext.current

    LaunchedEffect(vm) {
        (context as? MainActivity)?.appViewModel = vm
    }

    val isInitialized by vm.isInitialized.collectAsState()
    val channels by vm.channels.collectAsState()
    val sources by vm.sources.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val recentUrls by vm.recentUrls.collectAsState()
    val lastChannelUrl by vm.lastChannelUrl.collectAsState()
    val autoplay by vm.autoplayLast.collectAsState()
    val showEpgTimeline by vm.showEpgTimeline.collectAsState()
    val toast by vm.toast.collectAsState()
    val pushEvents by vm.pushEvents.collectAsState()

    val activeChannel by PlayerManager.playingChannel.collectAsState()
    val playbackState by PlayerManager.playbackState.collectAsState()
    val activeEngine by PlayerManager.activeEngine.collectAsState()
    val videoQuality by PlayerManager.videoQuality.collectAsState()
    val statusHint by PlayerManager.statusHint.collectAsState()
    val errorCode by PlayerManager.errorCode.collectAsState()
    val errorDetail by PlayerManager.errorDetail.collectAsState()

    var route by remember { mutableStateOf(AppRoute.BROWSE) }
    var selectedSection by remember { mutableStateOf(BrowseSection.GROUPS) }
    var selectedGroup by remember { mutableStateOf("") }
    var focusedChannelUrl by remember { mutableStateOf<String?>(null) }
    var zapPool by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var resumedOnce by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    val sleepRemainingSec by SleepTimerManager.remainingSeconds.collectAsState()
    val sleepExpiredEvents by SleepTimerManager.expiredEvents.collectAsState()
    val dueReminder by ProgramReminderManager.dueReminder.collectAsState()

    LaunchedEffect(sleepExpiredEvents) {
        if (sleepExpiredEvents > 0) {
            PlayerManager.release()
            (context as? Activity)?.finishAndRemoveTask()
        }
    }
    var lastCrashLog by remember {
        mutableStateOf(
            runCatching {
                val f = File(context.filesDir, "last_crash.txt")
                if (f.exists()) f.readText().also { f.delete() }.takeIf { it.isNotBlank() } else null
            }.getOrNull()
        )
    }

    val groupListState = rememberLazyListState()
    val channelListState = rememberLazyListState()

    var clockMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            clockMs = System.currentTimeMillis()
        }
    }

    fun startChannel(ch: Channel, enterFullscreen: Boolean, pool: List<Channel>? = null) {
        focusedChannelUrl = ch.url
        if (selectedSection == BrowseSection.GROUPS && ch.group.isNotBlank() && pool == null) {
            selectedGroup = ch.group
        }
        if (pool != null) zapPool = pool
        vm.recordPlayback(ch)
        if (PlayerManager.currentChannel?.url != ch.url) {
            PlayerManager.play(context, ch)
        } else {
            PlayerManager.resume()
        }
        if (enterFullscreen) {
            route = AppRoute.FULLSCREEN
        }
    }

    LaunchedEffect(pushEvents) {
        if (pushEvents > 0 && channels.isNotEmpty()) {
            route = AppRoute.BROWSE
        }
    }

    LaunchedEffect(isInitialized, channels, autoplay, lastChannelUrl) {
        if (isInitialized && !resumedOnce && channels.isNotEmpty()) {
            resumedOnce = true
            val ch = vm.channelByUrl(lastChannelUrl)
            if (autoplay && ch != null) {
                if (ch.group.isNotBlank()) selectedGroup = ch.group
                startChannel(ch, enterFullscreen = true, pool = channels)
            } else {
                val initial = ch ?: channels.firstOrNull()
                if (initial != null) {
                    focusedChannelUrl = initial.url
                    if (initial.group.isNotBlank()) selectedGroup = initial.group
                }
            }
        }
    }

    val qrUrl = remember {
        QrUtils.lanAddress()?.let { ip -> "http://$ip:${PushServer.PORT}/" }
    }

    val needsSetup = isInitialized && channels.isEmpty() && sources.isEmpty()
    val showVideoSurface = isInitialized && !needsSetup && activeChannel != null &&
        (route == AppRoute.FULLSCREEN || route == AppRoute.BROWSE)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Bg),
    ) {
        val fullW = maxWidth
        val fullH = maxHeight
        val isFull = route == AppRoute.FULLSCREEN

        val theatreW = theatrePreviewWidth(fullW)
        val theatreH = theatrePreviewHeight(theatreW)

        val effectiveShowEpg = showEpgTimeline || selectedSection == BrowseSection.GUIDE
        // 方案 2（默认浏览模式）与全屏模式共享全屏底图，OK/返回切换零跳动、零重排
        val isFullOrBackdrop = isFull || !effectiveShowEpg
        val targetX = when {
            isFullOrBackdrop -> 0.dp
            else -> (RAIL_COLLAPSED_DP + CONTENT_H_PAD_DP).dp
        }
        val targetY = when {
            isFullOrBackdrop -> 0.dp
            else -> PREVIEW_TOP_DP.dp
        }
        val targetW = when {
            isFullOrBackdrop -> fullW
            else -> PREVIEW_WIDTH_DP.dp
        }
        val targetH = when {
            isFullOrBackdrop -> fullH
            else -> PREVIEW_HEIGHT_DP.dp
        }
        val targetCorner = when {
            isFullOrBackdrop -> 0.dp
            else -> 9.dp
        }

        val videoX by animateDpAsState(targetX, AppMotion.DpSpring, label = "videoX")
        val videoY by animateDpAsState(targetY, AppMotion.DpSpring, label = "videoY")
        val videoW by animateDpAsState(targetW, AppMotion.DpSpring, label = "videoW")
        val videoH by animateDpAsState(targetH, AppMotion.DpSpring, label = "videoH")
        val videoCorner by animateDpAsState(targetCorner, AppMotion.DpSpring, label = "videoCorner")

        val safeCorner = videoCorner.coerceAtLeast(0.dp)
        val safeW = videoW.coerceAtLeast(1.dp)
        val safeH = videoH.coerceAtLeast(1.dp)

        // ==================== LAYER A: PERSISTENT EXOPLAYER VIDEO STAGE ====================
        val stageModifier = when {
            !showVideoSurface -> Modifier
                .zIndex(-1f)
                .size(1.dp)
                .alpha(0f)
            else -> Modifier
                .zIndex(if (isFullOrBackdrop) 0f else 2f)
                .offset(x = videoX.coerceAtLeast(0.dp), y = videoY.coerceAtLeast(0.dp))
                .size(width = safeW, height = safeH)
                .then(if (safeCorner > 0.dp) Modifier.clip(RoundedCornerShape(safeCorner)) else Modifier)
                .background(Color.Black)
                .then(
                    if (!isFullOrBackdrop && safeCorner > 0.dp) {
                        Modifier.border(1.dp, AppColors.CardBorderBrush, RoundedCornerShape(safeCorner))
                    } else Modifier
                )
        }

        val aspectMode by PlayerManager.aspectMode.collectAsState()
        val playerVersion by PlayerManager.playerVersion.collectAsState()

        Box(modifier = stageModifier) {
            AndroidView(
                factory = { ctx ->
                    val view = LayoutInflater.from(ctx).inflate(R.layout.view_player, null) as PlayerView
                    view.apply {
                        useController = false
                        resizeMode = aspectMode.resizeMode
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                        isFocusable = false
                        isFocusableInTouchMode = false
                        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                        player = PlayerManager.ensure(ctx)
                    }
                },
                update = { view ->
                    // 软硬解切换重建 ExoPlayer 后同步重新绑定，并即时响应画面比例切换
                    val currentExo = PlayerManager.ensure(view.context)
                    if (view.player !== currentExo) view.player = currentExo
                    if (view.resizeMode != aspectMode.resizeMode) view.resizeMode = aspectMode.resizeMode
                    @Suppress("UNUSED_EXPRESSION")
                    playerVersion
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // ==================== LAYER B: ROUTE SCREENS ====================
        when {
            !isInitialized -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(5f)
                        .background(AppColors.Bg),
                    contentAlignment = Alignment.Center,
                ) {
                    HLineLoadingIndicator(size = 56.dp)
                }
            }

            needsSetup -> {
                Box(Modifier.fillMaxSize().zIndex(5f)) {
                    SetupScreen(vm = vm, qrUrl = qrUrl, onAdded = { route = AppRoute.BROWSE })
                }
            }

            route == AppRoute.BROWSE -> {
                var railFocusSignal by remember { mutableIntStateOf(0) }
                var contentFocusSignal by remember { mutableIntStateOf(0) }
                var contentFocusTarget by remember { mutableStateOf(BrowseFocusTarget.AUTO) }

                // 全局弹窗（退出确认 / 睡眠定时 / 预约提醒）关闭后，自动把焦点平稳交还给当前内容列表，防止光标丢失
                val anyGlobalModal = showExitConfirm || showSleepTimer || dueReminder != null
                var prevGlobalModal by remember { mutableStateOf(false) }
                LaunchedEffect(anyGlobalModal) {
                    if (prevGlobalModal && !anyGlobalModal) {
                        contentFocusTarget = BrowseFocusTarget.CHANNELS
                        contentFocusSignal++
                    }
                    prevGlobalModal = anyGlobalModal
                }

                BackHandler(enabled = !showExitConfirm) {
                    if (activeChannel != null) {
                        // 正在播放时，按返回键收起悬浮电视列表页，回到纯净全屏播放
                        route = AppRoute.FULLSCREEN
                    } else {
                        // 尚未播放任何频道时，按返回键弹出退出挽留弹窗
                        showExitConfirm = true
                    }
                }

                Box(Modifier.fillMaxSize().zIndex(1f)) {
                    MainScreen(
                        vm = vm,
                        selectedSection = selectedSection,
                        selectedGroup = selectedGroup,
                        onSelectGroup = { selectedGroup = it },
                        showEpgTimeline = showEpgTimeline,
                        fullWidth = fullW,
                        focusedChannelUrl = focusedChannelUrl,
                        onFocusChannel = { focusedChannelUrl = it.url },
                        activeChannel = activeChannel,
                        playbackState = playbackState,
                        videoQuality = videoQuality,
                        clockMs = clockMs,
                        groupListState = groupListState,
                        channelListState = channelListState,
                        focusSignal = contentFocusSignal,
                        focusSignalTarget = contentFocusTarget,
                        onEnterRail = { railFocusSignal++ },
                        onPlay = { ch, pool ->
                            startChannel(ch, enterFullscreen = true, pool = pool)
                        },
                    )
                }

                BrowseNavRail(
                    selectedSection = selectedSection,
                    favoritesCount = favorites.size,
                    recentCount = recentUrls.size,
                    sleepRemainingMinutes = if (sleepRemainingSec > 0) ((sleepRemainingSec + 59) / 60) else 0,
                    railFocusSignal = railFocusSignal,
                    onSelectSection = { section, enterContent ->
                        selectedSection = section
                        if (enterContent) {
                            contentFocusTarget = when (section) {
                                BrowseSection.SEARCH -> BrowseFocusTarget.SEARCH
                                BrowseSection.GROUPS, BrowseSection.GUIDE -> BrowseFocusTarget.GROUPS
                                else -> BrowseFocusTarget.CHANNELS
                            }
                            contentFocusSignal++
                        }
                    },
                    onOpenMultiView = {
                        PlayerManager.pause()
                        route = AppRoute.MULTIVIEW
                    },
                    onOpenSleepTimer = {
                        showSleepTimer = true
                    },
                    onOpenSettings = {
                        PlayerManager.pause()
                        route = AppRoute.SETTINGS
                    },
                    onExitRight = {
                        contentFocusTarget = BrowseFocusTarget.AUTO
                        contentFocusSignal++
                    },
                    modifier = Modifier.zIndex(4f),
                )
            }

            route == AppRoute.FULLSCREEN -> {
                val playing = activeChannel
                if (playing != null) {
                    var playerRefocusSignal by remember { mutableIntStateOf(0) }
                    val anyGlobalModal = showExitConfirm || showSleepTimer || dueReminder != null
                    var prevGlobalModal by remember { mutableStateOf(false) }
                    LaunchedEffect(anyGlobalModal) {
                        if (prevGlobalModal && !anyGlobalModal) {
                            playerRefocusSignal++
                        }
                        prevGlobalModal = anyGlobalModal
                    }
                    PlayerOverlay(
                        vm = vm,
                        current = playing,
                        zapPool = zapPool.ifEmpty { channels },
                        playbackState = playbackState,
                        activeEngine = activeEngine,
                        videoQuality = videoQuality,
                        statusHint = statusHint,
                        errorCode = errorCode,
                        errorDetail = errorDetail,
                        clockMs = clockMs,
                        refocusSignal = playerRefocusSignal,
                        onSelectChannel = { ch ->
                            startChannel(ch, enterFullscreen = true)
                        },
                        onRetry = {
                            PlayerManager.retry(context)
                        },
                        onBackToGuide = {
                            focusedChannelUrl = playing.url
                            if (selectedSection == BrowseSection.GROUPS && playing.group.isNotBlank()) {
                                selectedGroup = playing.group
                            }
                            route = AppRoute.BROWSE
                        },
                        onRequestExit = {
                            showExitConfirm = true
                        },
                        modifier = Modifier.zIndex(5f),
                    )
                } else {
                    LaunchedEffect(Unit) { route = AppRoute.BROWSE }
                }
            }

            route == AppRoute.MULTIVIEW -> {
                Box(Modifier.fillMaxSize().zIndex(6f)) {
                    MultiViewScreen(
                        channels = channels,
                        initialChannel = activeChannel ?: channels.firstOrNull(),
                        onOpenFullscreen = { ch ->
                            startChannel(ch, enterFullscreen = true)
                        },
                        onBack = {
                            if (activeChannel != null) PlayerManager.resume()
                            route = AppRoute.BROWSE
                        },
                    )
                }
            }

            route == AppRoute.SETTINGS -> {
                Box(Modifier.fillMaxSize().zIndex(5f)) {
                    SettingsScreen(
                        vm = vm,
                        qrUrl = qrUrl,
                        onBack = {
                            if (activeChannel != null) PlayerManager.resume()
                            route = AppRoute.BROWSE
                        },
                    )
                }
            }
        }

        // ==================== LAYER C: GLOBAL OVERLAYS & TOASTS ====================
        Box(Modifier.fillMaxSize().zIndex(10f)) {
            SleepTimerOverlay(
                visible = showSleepTimer,
                remainingSeconds = sleepRemainingSec,
                onSelectMinutes = { mins ->
                    SleepTimerManager.setMinutes(mins)
                },
                onDismiss = { showSleepTimer = false },
            )

            TvConfirmOverlay(
                visible = showExitConfirm,
                title = stringResource(R.string.exit_live_title),
                description = stringResource(R.string.exit_live_desc),
                confirmText = stringResource(R.string.exit_leave),
                cancelText = stringResource(R.string.exit_stay),
                danger = false,
                defaultFocusCancel = true,
                showLittleTv = true,
                onConfirm = {
                    showExitConfirm = false
                    PlayerManager.release()
                    (context as? Activity)?.finishAndRemoveTask()
                },
                onDismiss = { showExitConfirm = false },
            )

            // 节目预约到点换台提醒弹窗（焦点锁定，一键直达全屏观看）
            val rem = dueReminder
            TvConfirmOverlay(
                visible = rem != null,
                title = if (rem != null) "即将开播 · ${rem.channelName}" else "",
                description = if (rem != null) "${rem.startTime}《${rem.programTitle}》马上开始，是否立即为您切换频道？" else null,
                confirmText = "立即换台",
                cancelText = "稍后再说",
                danger = false,
                defaultFocusCancel = false,
                showLittleTv = true,
                onConfirm = {
                    val target = rem?.channelName
                    ProgramReminderManager.dismissDue()
                    if (!target.isNullOrBlank()) {
                        val norm = target.trim().lowercase().replace(Regex("[\\s\\-_]+"), "")
                        val matched = channels.firstOrNull {
                            val cn = it.name.trim().lowercase().replace(Regex("[\\s\\-_]+"), "")
                            cn == norm || cn.contains(norm) || norm.contains(cn)
                        }
                        if (matched != null) {
                            startChannel(matched, enterFullscreen = true, pool = channels)
                        }
                    }
                },
                onDismiss = { ProgramReminderManager.dismissDue() },
            )

            val crashText = lastCrashLog
            if (crashText != null) {
                val okFocus = remember { FocusRequester() }
                BackHandler { lastCrashLog = null }
                LaunchedEffect(Unit) { runCatching { okFocus.requestFocus() } }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AppColors.Scrim),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(min = 500.dp, max = 760.dp)
                            .clip(CardShape)
                            .background(AppColors.SurfaceElevated)
                            .border(1.dp, AppColors.CardBorderBrush, CardShape)
                            .padding(horizontal = 28.dp, vertical = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.crash_report_title),
                            color = Color(0xFFFF8A80),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.crash_report_hint),
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xCC080A0E))
                                .border(1.dp, AppColors.Divider, RoundedCornerShape(8.dp))
                                .padding(12.dp),
                        ) {
                            Text(
                                text = crashText,
                                color = AppColors.TextPrimary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                            )
                        }
                        TvActionButton(
                            text = stringResource(R.string.ok),
                            primary = true,
                            focusRequester = okFocus,
                            onClick = { lastCrashLog = null },
                        )
                    }
                }
            }

            TopToastHost(
                toast = toast,
                onClear = { vm.clearToast() },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
