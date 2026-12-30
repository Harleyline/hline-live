package com.hlinetv.iptv.ui.screens

import android.graphics.Bitmap
import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlinetv.iptv.AppViewModel
import com.hlinetv.iptv.BuildConfig
import com.hlinetv.iptv.R
import com.hlinetv.iptv.data.AppUpdater
import com.hlinetv.iptv.data.PlaylistSource
import com.hlinetv.iptv.data.UpdateState
import com.hlinetv.iptv.push.QrUtils
import com.hlinetv.iptv.ui.components.HLineLoadingIndicator
import com.hlinetv.iptv.ui.components.TvActionButton
import com.hlinetv.iptv.ui.components.TvConfirmOverlay
import com.hlinetv.iptv.ui.components.tvClickable
import com.hlinetv.iptv.ui.theme.AppColors
import com.hlinetv.iptv.ui.theme.AppMotion
import com.hlinetv.iptv.ui.theme.FocusShape
import com.hlinetv.iptv.ui.theme.PillShape

private enum class SettingsTab(val label: String) {
    SOURCES("直播源管理"),
    EPG("节目单 EPG"),
    PLAYBACK("播放与界面"),
    ABOUT("关于与更新"),
}

/**
 * 方案 A · 三栏电视原生紧凑设置中心：
 * 左栏（分类导航） + 中栏（紧凑设置卡片组） + 右栏（常驻手机扫码推源 + 一键检查更新）
 */
@Composable
fun SettingsScreen(
    vm: AppViewModel,
    qrUrl: String?,
    onBack: () -> Unit,
) {
    val sources by vm.sources.collectAsState()
    val counts by vm.sourceChannelCounts.collectAsState()
    val totalChannels by vm.channels.collectAsState()
    val epgUrl by vm.epgUrl.collectAsState()
    val epg by vm.epg.collectAsState()
    val autoplay by vm.autoplayLast.collectAsState()
    val showEpgTimeline by vm.showEpgTimeline.collectAsState()
    val refreshing by vm.refreshing.collectAsState()
    val epgRefreshing by vm.epgRefreshing.collectAsState()
    val updateState by AppUpdater.state.collectAsState()
    val context = LocalContext.current

    var activeTab by remember { mutableStateOf(SettingsTab.SOURCES) }
    var editingEpg by remember { mutableStateOf(false) }
    var epgInput by remember { mutableStateOf(epgUrl) }
    var addingUrl by remember { mutableStateOf(false) }
    var newSourceUrl by remember { mutableStateOf("") }
    var newSourceName by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<PlaylistSource?>(null) }

    val tabRequesters = remember { SettingsTab.entries.associateWith { FocusRequester() } }
    val contentFirstFocus = remember { FocusRequester() }
    val updateCardFocus = remember { FocusRequester() }
    val modalInputFocus = remember { FocusRequester() }

    val hasModal = editingEpg || addingUrl || pendingDelete != null

    LaunchedEffect(hasModal) {
        if (!hasModal) {
            withFrameNanos { }
            runCatching { tabRequesters.getValue(activeTab).requestFocus() }
        }
    }

    BackHandler(enabled = !hasModal, onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Bg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ==================== 左栏：分类导航（底层 #0C131D） ====================
            Column(
                modifier = Modifier
                    .width(188.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppColors.RailBg)
                    .padding(horizontal = 12.dp, vertical = 16.dp)
                    .onPreviewKeyEvent { e ->
                        if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_RIGHT) {
                            runCatching { contentFirstFocus.requestFocus() }
                            true
                        } else false
                    },
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "设置中心 · v${BuildConfig.VERSION_NAME}",
                        color = AppColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 8.dp, bottom = 12.dp),
                    )

                    SettingsTab.entries.forEach { tab ->
                        SettingsTabRow(
                            label = tab.label,
                            selected = activeTab == tab,
                            focusRequester = tabRequesters.getValue(tab),
                            onFocused = { activeTab = tab },
                            onClick = {
                                activeTab = tab
                                runCatching { contentFirstFocus.requestFocus() }
                            },
                        )
                    }
                }

                Text(
                    text = "按返回键回到直播",
                    color = AppColors.TextMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }

            // ==================== 中栏：紧凑设置组（中层 #192536） ====================
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppColors.ListPanelBg)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .onPreviewKeyEvent { e ->
                        if (e.type == KeyEventType.KeyDown) {
                            when (e.nativeKeyEvent.keyCode) {
                                AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                                    runCatching { tabRequesters.getValue(activeTab).requestFocus() }
                                    true
                                }
                                AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                                    runCatching { updateCardFocus.requestFocus() }
                                    true
                                }
                                else -> false
                            }
                        } else false
                    },
            ) {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        fadeIn(AppMotion.fastTween()) togetherWith fadeOut(AppMotion.fastTween())
                    },
                    label = "settingsTabContent",
                ) { tab ->
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        when (tab) {
                            SettingsTab.SOURCES -> {
                                item(key = "hdr_src") {
                                    PanelHeader(
                                        title = "直播源管理",
                                        badge = "共 ${totalChannels.size} 频道",
                                    )
                                }
                                items(sources, key = { "src:${it.id}" }) { src ->
                                    val count = counts[src.id] ?: 0
                                    val isFirst = sources.firstOrNull()?.id == src.id
                                    CompactSettingRow(
                                        title = src.name,
                                        subtitle = src.url,
                                        focusRequester = if (isFirst) contentFirstFocus else null,
                                        onClick = { pendingDelete = src },
                                        trailing = { focused ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(PillShape)
                                                        .background(
                                                            if (focused) Color(0x2EFFFFFF) else AppColors.SurfaceHigh
                                                        )
                                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                                ) {
                                                    Text(
                                                        text = "${count} 台",
                                                        color = if (focused) Color.White else AppColors.TextSecondary,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Medium,
                                                    )
                                                }
                                                Text(
                                                    text = stringResource(R.string.remove),
                                                    color = if (focused) Color(0xFFFFD0D2) else Color(0xFFFF7B7F),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        },
                                    )
                                }
                                item(key = "add_manual") {
                                    CompactSettingRow(
                                        title = stringResource(R.string.manual_add),
                                        subtitle = stringResource(R.string.manual_add_desc),
                                        focusRequester = if (sources.isEmpty()) contentFirstFocus else null,
                                        onClick = {
                                            newSourceUrl = ""
                                            newSourceName = ""
                                            addingUrl = true
                                        },
                                        trailing = { focused ->
                                            Text(
                                                text = "添加 ›",
                                                color = if (focused) Color.White else AppColors.AccentBright,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        },
                                    )
                                }
                                if (sources.isNotEmpty()) {
                                    item(key = "refresh_all") {
                                        CompactSettingRow(
                                            title = if (refreshing) "正在同步最新直播源…" else "立即刷新全部订阅源",
                                            subtitle = "后台同步最新频道列表与高清台标",
                                            onClick = { if (!refreshing) vm.refreshAll() },
                                            trailing = { focused ->
                                                if (refreshing) {
                                                    HLineLoadingIndicator(
                                                        size = 20.dp,
                                                        bodyColor = Color.White,
                                                        screenColor = if (focused) AppColors.FocusPill else AppColors.Bg,
                                                        accentColor = AppColors.AccentBright,
                                                    )
                                                } else {
                                                    Text(
                                                        text = "刷新",
                                                        color = if (focused) Color.White else AppColors.AccentBright,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                }
                                            },
                                        )
                                    }
                                }
                            }

                            SettingsTab.EPG -> {
                                item(key = "hdr_epg") {
                                    PanelHeader(
                                        title = "节目单 EPG",
                                        badge = if (epg != null) "${epg!!.channelCount} 频道已载入" else "未配置",
                                    )
                                }
                                item(key = "epg_url") {
                                    val epgStat = when {
                                        epgRefreshing -> stringResource(R.string.loading)
                                        epg != null -> stringResource(R.string.epg_loaded_stat, epg!!.channelCount)
                                        epgUrl.isBlank() -> stringResource(R.string.epg_not_set)
                                        else -> epgUrl
                                    }
                                    CompactSettingRow(
                                        title = if (epgUrl.isBlank()) "配置 EPG 节目单地址" else epgUrl,
                                        subtitle = epgStat,
                                        focusRequester = contentFirstFocus,
                                        onClick = {
                                            epgInput = epgUrl
                                            editingEpg = true
                                        },
                                        trailing = { focused ->
                                            Text(
                                                text = "编辑 ›",
                                                color = if (focused) Color.White else AppColors.AccentBright,
                                                fontSize = 12.sp,
                                            )
                                        },
                                    )
                                }
                                if (epgUrl.isNotBlank()) {
                                    item(key = "epg_refresh") {
                                        CompactSettingRow(
                                            title = if (epgRefreshing) "正在刷新节目单…" else stringResource(R.string.refresh_epg),
                                            subtitle = "重新拉取最新 XMLTV 节目预告",
                                            onClick = { if (!epgRefreshing) vm.loadEpg(epgUrl, silent = false) },
                                            trailing = { focused ->
                                                Text(
                                                    text = "刷新",
                                                    color = if (focused) Color.White else AppColors.AccentBright,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            },
                                        )
                                    }
                                }
                            }

                            SettingsTab.PLAYBACK -> {
                                item(key = "hdr_play") {
                                    PanelHeader(title = "播放与界面", badge = "电视端优化")
                                }
                                item(key = "play_epg_view") {
                                    CompactToggleRow(
                                        title = stringResource(R.string.show_epg_timeline),
                                        subtitle = if (showEpgTimeline) stringResource(R.string.epg_timeline_on_desc)
                                        else stringResource(R.string.epg_timeline_off_desc),
                                        checked = showEpgTimeline,
                                        focusRequester = contentFirstFocus,
                                        onToggle = { vm.setShowEpgTimeline(!showEpgTimeline) },
                                    )
                                }
                                item(key = "play_auto") {
                                    CompactToggleRow(
                                        title = stringResource(R.string.autoplay_last),
                                        subtitle = "打开 HLine LIVE 时自动全屏播放上次观看的频道",
                                        checked = autoplay,
                                        onToggle = { vm.setAutoplayLast(!autoplay) },
                                    )
                                }
                            }

                            SettingsTab.ABOUT -> {
                                item(key = "hdr_about") {
                                    PanelHeader(title = "关于与更新", badge = "v${BuildConfig.VERSION_NAME}")
                                }
                                item(key = "about_update") {
                                    val uState = updateState
                                    val updateSubtitle = when (uState) {
                                        is UpdateState.Idle -> stringResource(R.string.update_current_ver, BuildConfig.VERSION_NAME)
                                        is UpdateState.Checking -> stringResource(R.string.update_checking)
                                        is UpdateState.UpToDate -> stringResource(R.string.update_up_to_date, uState.current)
                                        is UpdateState.Available -> stringResource(R.string.update_available, uState.latestVersion)
                                        is UpdateState.Downloading -> stringResource(R.string.update_downloading, uState.progress)
                                        is UpdateState.Error -> stringResource(R.string.update_failed)
                                    }
                                    CompactSettingRow(
                                        title = stringResource(R.string.check_update),
                                        subtitle = updateSubtitle,
                                        focusRequester = contentFirstFocus,
                                        onClick = {
                                            when (uState) {
                                                is UpdateState.Available -> AppUpdater.downloadAndInstall(context, uState)
                                                is UpdateState.Checking, is UpdateState.Downloading -> Unit
                                                else -> AppUpdater.checkForUpdate()
                                            }
                                        },
                                        trailing = { focused ->
                                            when (uState) {
                                                is UpdateState.Checking, is UpdateState.Downloading -> {
                                                    HLineLoadingIndicator(
                                                        size = 20.dp,
                                                        bodyColor = Color.White,
                                                        screenColor = if (focused) AppColors.FocusPill else AppColors.Bg,
                                                        accentColor = AppColors.AccentBright,
                                                    )
                                                }
                                                is UpdateState.Available -> {
                                                    Text(
                                                        text = stringResource(R.string.update_install_now),
                                                        color = Color.White,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                }
                                                else -> {
                                                    Text(
                                                        text = "v${BuildConfig.VERSION_NAME}",
                                                        color = if (focused) Color(0xCCFFFFFF) else AppColors.TextMuted,
                                                        fontSize = 12.sp,
                                                    )
                                                }
                                            }
                                        },
                                    )
                                }
                                item(key = "about_info") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(AppColors.Surface)
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = "HLine LIVE · 极简电视直播",
                                                color = AppColors.TextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = "全屏播放时按菜单键可快速切换画面比例、软硬解、多音轨与备选线路；默认官方源已接入国内直连 CDN。",
                                                color = AppColors.TextSecondary,
                                                fontSize = 11.sp,
                                                lineHeight = 16.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ==================== 右栏：常驻扫码推源 + 快捷检查更新（顶层 #213045） ====================
            Column(
                modifier = Modifier
                    .width(238.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppColors.RightDeckBg)
                    .padding(14.dp)
                    .onPreviewKeyEvent { e ->
                        if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_LEFT) {
                            runCatching { contentFirstFocus.requestFocus() }
                            true
                        } else false
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "手机扫码推源",
                        color = AppColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val qrBitmap: Bitmap? = remember(qrUrl) {
                        qrUrl?.let { runCatching { QrUtils.generate(it, 360) }.getOrNull() }
                    }
                    Box(
                        modifier = Modifier
                            .size(144.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "QR",
                                modifier = Modifier.size(130.dp),
                            )
                        }
                    }
                    Text(
                        text = "手机与电视连同一 Wi-Fi\n扫码即可发送 M3U / TXT 源",
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        textAlign = TextAlign.Center,
                    )
                    if (!qrUrl.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(AppColors.Bg)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = qrUrl,
                                color = AppColors.AccentBright,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // 底部快捷检查更新卡
                val uState = updateState
                var updFocused by remember { mutableStateOf(false) }
                val updBg by animateColorAsState(
                    if (updFocused) AppColors.FocusPill else AppColors.ListPanelBg,
                    AppMotion.fastTween(),
                    label = "updCardBg",
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(updBg)
                        .focusRequester(updateCardFocus)
                        .onFocusChanged { updFocused = it.isFocused }
                        .tvClickable(
                            onClick = {
                                when (uState) {
                                    is UpdateState.Available -> AppUpdater.downloadAndInstall(context, uState)
                                    is UpdateState.Checking, is UpdateState.Downloading -> Unit
                                    else -> AppUpdater.checkForUpdate()
                                }
                            },
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.check_update),
                            color = if (updFocused) Color.White else AppColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (uState is UpdateState.Checking || uState is UpdateState.Downloading) {
                            HLineLoadingIndicator(
                                size = 18.dp,
                                bodyColor = Color.White,
                                screenColor = if (updFocused) AppColors.FocusPill else AppColors.ListPanelBg,
                                accentColor = AppColors.AccentBright,
                            )
                        } else {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                color = if (updFocused) Color(0xCCFFFFFF) else AppColors.AccentBright,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    val statusLine = when (uState) {
                        is UpdateState.Idle -> "按 OK 检查最新版本"
                        is UpdateState.Checking -> "正在检查更新…"
                        is UpdateState.UpToDate -> "已是最新版本"
                        is UpdateState.Available -> "发现新版本 v${uState.latestVersion}，按 OK 更新"
                        is UpdateState.Downloading -> "正在下载 ${uState.progress}%"
                        is UpdateState.Error -> "检查失败，按 OK 重试"
                    }
                    Text(
                        text = statusLine,
                        color = if (updFocused) Color(0xDDFFFFFF) else AppColors.TextMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // ==================== EPG 输入毛玻璃弹窗 ====================
        if (editingEpg) BackHandler { editingEpg = false }
        AnimatedVisibility(
            visible = editingEpg,
            enter = fadeIn(AppMotion.fastTween()),
            exit = fadeOut(AppMotion.fastTween()),
        ) {
            LaunchedEffect(Unit) {
                withFrameNanos { }
                runCatching { modalInputFocus.requestFocus() }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xA807090E)),
                contentAlignment = Alignment.Center,
            ) {
                val glassShape = RoundedCornerShape(12.dp)
                val glassBg = Brush.verticalGradient(listOf(Color(0xE8232B3A), Color(0xE0151A24)))
                val glassBorder = Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x1CFFFFFF)))
                Column(
                    modifier = Modifier
                        .width(560.dp)
                        .clip(glassShape)
                        .background(glassBg)
                        .border(1.dp, glassBorder, glassShape)
                        .padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.epg_url),
                        color = AppColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    val epgConfirmFocus = remember { FocusRequester() }
                    val epgCancelFocus = remember { FocusRequester() }
                    OutlinedTextField(
                        value = epgInput,
                        onValueChange = { epgInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(modalInputFocus)
                            .focusProperties {
                                up = modalInputFocus
                                down = epgConfirmFocus
                            },
                        placeholder = { Text("http://.../epg.xml.gz", color = AppColors.TextMuted) },
                        textStyle = TextStyle(color = AppColors.TextPrimary, fontSize = 14.sp),
                        singleLine = true,
                        shape = FocusShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AppColors.Accent,
                            unfocusedBorderColor = AppColors.BorderSubtle,
                            focusedContainerColor = AppColors.Bg,
                            unfocusedContainerColor = AppColors.Bg,
                            cursorColor = AppColors.Accent,
                        ),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvActionButton(
                            text = stringResource(R.string.confirm),
                            primary = true,
                            focusRequester = epgConfirmFocus,
                            modifier = Modifier.focusProperties {
                                up = modalInputFocus
                                down = epgConfirmFocus
                                left = epgConfirmFocus
                                right = epgCancelFocus
                            },
                            onClick = {
                                editingEpg = false
                                vm.setEpgUrl(epgInput.trim())
                            },
                        )
                        TvActionButton(
                            text = stringResource(R.string.cancel),
                            focusRequester = epgCancelFocus,
                            modifier = Modifier.focusProperties {
                                up = modalInputFocus
                                down = epgCancelFocus
                                left = epgConfirmFocus
                                right = epgCancelFocus
                            },
                            onClick = { editingEpg = false },
                        )
                    }
                }
            }
        }

        // ==================== 手动添加订阅源弹窗 ====================
        if (addingUrl) BackHandler { addingUrl = false }
        AnimatedVisibility(
            visible = addingUrl,
            enter = fadeIn(AppMotion.fastTween()),
            exit = fadeOut(AppMotion.fastTween()),
        ) {
            val addUrlFocus = remember { FocusRequester() }
            val addNameFocus = remember { FocusRequester() }
            val addConfirmFocus = remember { FocusRequester() }
            val addCancelFocus = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                withFrameNanos { }
                runCatching { addUrlFocus.requestFocus() }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xA807090E)),
                contentAlignment = Alignment.Center,
            ) {
                val glassShape = RoundedCornerShape(12.dp)
                val glassBg = Brush.verticalGradient(listOf(Color(0xE8232B3A), Color(0xE0151A24)))
                val glassBorder = Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x1CFFFFFF)))
                Column(
                    modifier = Modifier
                        .width(560.dp)
                        .clip(glassShape)
                        .background(glassBg)
                        .border(1.dp, glassBorder, glassShape)
                        .padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.manual_add),
                        color = AppColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    OutlinedTextField(
                        value = newSourceUrl,
                        onValueChange = { newSourceUrl = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(addUrlFocus)
                            .focusProperties {
                                up = addUrlFocus
                                down = addNameFocus
                            },
                        placeholder = { Text("http://.../playlist.m3u8", color = AppColors.TextMuted) },
                        textStyle = TextStyle(color = AppColors.TextPrimary, fontSize = 14.sp),
                        singleLine = true,
                        shape = FocusShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AppColors.Accent,
                            unfocusedBorderColor = AppColors.BorderSubtle,
                            focusedContainerColor = AppColors.Bg,
                            unfocusedContainerColor = AppColors.Bg,
                            cursorColor = AppColors.Accent,
                        ),
                    )
                    OutlinedTextField(
                        value = newSourceName,
                        onValueChange = { newSourceName = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(addNameFocus)
                            .focusProperties {
                                up = addUrlFocus
                                down = addConfirmFocus
                            },
                        placeholder = { Text("直播源名称（选填）", color = AppColors.TextMuted) },
                        textStyle = TextStyle(color = AppColors.TextPrimary, fontSize = 14.sp),
                        singleLine = true,
                        shape = FocusShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AppColors.Accent,
                            unfocusedBorderColor = AppColors.BorderSubtle,
                            focusedContainerColor = AppColors.Bg,
                            unfocusedContainerColor = AppColors.Bg,
                            cursorColor = AppColors.Accent,
                        ),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvActionButton(
                            text = stringResource(R.string.add),
                            primary = true,
                            focusRequester = addConfirmFocus,
                            modifier = Modifier.focusProperties {
                                up = addNameFocus
                                down = addConfirmFocus
                                left = addConfirmFocus
                                right = addCancelFocus
                            },
                            onClick = {
                                val u = newSourceUrl.trim()
                                if (u.isNotBlank()) {
                                    addingUrl = false
                                    vm.addSource(u, newSourceName.trim().ifBlank { null })
                                }
                            },
                        )
                        TvActionButton(
                            text = stringResource(R.string.cancel),
                            focusRequester = addCancelFocus,
                            modifier = Modifier.focusProperties {
                                up = addNameFocus
                                down = addCancelFocus
                                left = addConfirmFocus
                                right = addCancelFocus
                            },
                            onClick = { addingUrl = false },
                        )
                    }
                }
            }
        }

        // ==================== 删除订阅源确认弹窗 ====================
        val del = pendingDelete
        TvConfirmOverlay(
            visible = del != null,
            title = "确定移除该直播源？",
            description = del?.name,
            confirmText = stringResource(R.string.remove),
            cancelText = stringResource(R.string.cancel),
            danger = true,
            onConfirm = {
                if (del != null) vm.removeSource(del.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun SettingsTabRow(
    label: String,
    selected: Boolean,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        when {
            focused -> AppColors.FocusPill
            selected -> AppColors.SurfaceGlass
            else -> Color.Transparent
        },
        AppMotion.fastTween(),
        label = "tabBg",
    )
    val fg = when {
        focused -> AppColors.FocusText
        selected -> AppColors.TextPrimary
        else -> AppColors.TextSecondary
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .focusRequester(focusRequester)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .tvClickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 13.sp,
            fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

@Composable
private fun PanelHeader(title: String, badge: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = AppColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = badge,
            color = AppColors.AccentBright,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun CompactSettingRow(
    title: String,
    subtitle: String? = null,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit,
    trailing: (@Composable (focused: Boolean) -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        if (focused) AppColors.FocusPill else AppColors.Surface,
        AppMotion.fastTween(),
        label = "cRowBg",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (subtitle != null) 48.dp else 40.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = title,
                color = if (focused) AppColors.FocusText else AppColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = if (focused) Color(0xCCFFFFFF) else AppColors.TextMuted,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            trailing(focused)
        }
    }
}

@Composable
private fun CompactToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    focusRequester: FocusRequester? = null,
    onToggle: () -> Unit,
) {
    CompactSettingRow(
        title = title,
        subtitle = subtitle,
        focusRequester = focusRequester,
        onClick = onToggle,
        trailing = { focused ->
            val trackColor by animateColorAsState(
                when {
                    focused && checked -> Color.White
                    checked -> AppColors.Accent
                    focused -> Color(0x45FFFFFF)
                    else -> AppColors.SurfaceHigh
                },
                AppMotion.fastTween(),
                label = "swTrack",
            )
            val thumbColor = if (focused && checked) AppColors.FocusPill else Color.White
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(trackColor)
                    .padding(2.dp),
                contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(thumbColor),
                )
            }
        },
    )
}
