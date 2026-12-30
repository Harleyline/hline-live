package com.hlinetv.iptv.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.hlinetv.iptv.AppViewModel
import com.hlinetv.iptv.BuildConfig
import com.hlinetv.iptv.R
import com.hlinetv.iptv.data.AppUpdater
import com.hlinetv.iptv.data.PlaylistSource
import com.hlinetv.iptv.data.UpdateState
import com.hlinetv.iptv.ui.components.HLineLoadingIndicator
import com.hlinetv.iptv.ui.components.QrPanel
import com.hlinetv.iptv.ui.components.TvActionButton
import com.hlinetv.iptv.ui.components.TvConfirmOverlay
import com.hlinetv.iptv.ui.components.tvClickable
import com.hlinetv.iptv.ui.theme.AppColors
import com.hlinetv.iptv.ui.theme.AppMotion
import com.hlinetv.iptv.ui.theme.CardShape
import com.hlinetv.iptv.ui.theme.FocusShape
import com.hlinetv.iptv.ui.theme.PillShape

@Composable
fun SettingsScreen(
    vm: AppViewModel,
    qrUrl: String?,
    onBack: () -> Unit,
) {
    val sources by vm.sources.collectAsState()
    val counts by vm.sourceChannelCounts.collectAsState()
    val epgUrl by vm.epgUrl.collectAsState()
    val epg by vm.epg.collectAsState()
    val autoplay by vm.autoplayLast.collectAsState()
    val showEpgTimeline by vm.showEpgTimeline.collectAsState()
    val refreshing by vm.refreshing.collectAsState()
    val epgRefreshing by vm.epgRefreshing.collectAsState()
    val updateState by AppUpdater.state.collectAsState()
    val context = LocalContext.current

    var showQr by remember { mutableStateOf(false) }
    var editingEpg by remember { mutableStateOf(false) }
    var epgInput by remember { mutableStateOf(epgUrl) }
    var addingUrl by remember { mutableStateOf(false) }
    var newSourceUrl by remember { mutableStateOf("") }
    var newSourceName by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<PlaylistSource?>(null) }

    val firstFocus = remember { FocusRequester() }
    val modalInputFocus = remember { FocusRequester() }

    LaunchedEffect(showQr, editingEpg, addingUrl, pendingDelete) {
        if (!showQr && !editingEpg && !addingUrl && pendingDelete == null) {
            withFrameNanos { }
            runCatching { firstFocus.requestFocus() }
        }
    }

    BackHandler(enabled = !showQr && !editingEpg && !addingUrl && pendingDelete == null, onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AppColors.BgTop, AppColors.Bg))),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 660.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.settings),
                        color = AppColors.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "HLine LIVE v${BuildConfig.VERSION_NAME}",
                        color = AppColors.TextMuted,
                        fontSize = 13.sp,
                    )
                }
            }

            item(key = "sec_add") {
                SectionHeader(stringResource(R.string.sources))
            }
            item(key = "row_qr") {
                SettingsRow(
                    title = stringResource(R.string.scan_qr),
                    subtitle = stringResource(R.string.qr_server_hint),
                    focusRequester = firstFocus,
                    onClick = { showQr = true },
                )
            }
            item(key = "row_manual") {
                SettingsRow(
                    title = stringResource(R.string.manual_add),
                    subtitle = stringResource(R.string.manual_add_desc),
                    onClick = {
                        newSourceUrl = ""
                        newSourceName = ""
                        addingUrl = true
                    },
                )
            }

            items(sources, key = { "src:${it.id}" }) { src ->
                val count = counts[src.id] ?: 0
                SettingsRow(
                    title = src.name,
                    subtitle = src.url,
                    onClick = { pendingDelete = src },
                    trailing = { focused ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(PillShape)
                                    .background(
                                        if (focused) AppColors.FocusText.copy(alpha = 0.12f)
                                        else AppColors.SurfaceHigh
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.channels_count, count),
                                    color = if (focused) AppColors.FocusText else AppColors.TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            Text(
                                text = stringResource(R.string.remove),
                                color = if (focused) AppColors.Danger else Color(0xFFFF7B7F),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    },
                )
            }

            if (sources.isNotEmpty()) {
                item(key = "row_refresh") {
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TvActionButton(
                            text = if (refreshing) stringResource(R.string.loading)
                            else stringResource(R.string.refresh),
                            onClick = { vm.refreshAll() },
                            enabled = !refreshing,
                            primary = true,
                        )
                    }
                }
            }

            item(key = "sec_epg") {
                SectionHeader(stringResource(R.string.epg_url))
            }
            item(key = "row_epg") {
                val epgStat = when {
                    epgRefreshing -> stringResource(R.string.loading)
                    epg != null -> stringResource(R.string.epg_loaded_stat, epg!!.channelCount)
                    epgUrl.isBlank() -> stringResource(R.string.epg_not_set)
                    else -> epgUrl
                }
                SettingsRow(
                    title = if (epgUrl.isBlank()) stringResource(R.string.epg_url) else epgUrl,
                    subtitle = epgStat,
                    onClick = {
                        epgInput = epgUrl
                        editingEpg = true
                    },
                )
            }
            if (epgUrl.isNotBlank()) {
                item(key = "row_epg_refresh") {
                    Row(modifier = Modifier.padding(top = 6.dp)) {
                        TvActionButton(
                            text = if (epgRefreshing) stringResource(R.string.loading)
                            else stringResource(R.string.refresh_epg),
                            onClick = { vm.loadEpg(epgUrl, silent = false) },
                            enabled = !epgRefreshing,
                        )
                    }
                }
            }

            item(key = "sec_prefs") {
                SectionHeader(stringResource(R.string.preferences))
            }
            item(key = "row_epg_timeline") {
                SettingsRow(
                    title = stringResource(R.string.show_epg_timeline),
                    subtitle = if (showEpgTimeline) stringResource(R.string.epg_timeline_on_desc)
                    else stringResource(R.string.epg_timeline_off_desc),
                    onClick = { vm.setShowEpgTimeline(!showEpgTimeline) },
                    trailing = {
                        Switch(
                            checked = showEpgTimeline,
                            onCheckedChange = null,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AppColors.Accent,
                                uncheckedThumbColor = AppColors.TextSecondary,
                                uncheckedTrackColor = AppColors.SurfaceHigh,
                            ),
                        )
                    },
                )
            }
            item(key = "row_autoplay") {
                SettingsRow(
                    title = stringResource(R.string.autoplay_last),
                    subtitle = null,
                    onClick = { vm.setAutoplayLast(!autoplay) },
                    trailing = {
                        Switch(
                            checked = autoplay,
                            onCheckedChange = null,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AppColors.Accent,
                                uncheckedThumbColor = AppColors.TextSecondary,
                                uncheckedTrackColor = AppColors.SurfaceHigh,
                            ),
                        )
                    },
                )
            }

            item(key = "sec_about") {
                SectionHeader(stringResource(R.string.about))
            }
            item(key = "row_update") {
                val uState = updateState
                val updateSubtitle = when (uState) {
                    is UpdateState.Idle -> stringResource(R.string.update_current_ver, BuildConfig.VERSION_NAME)
                    is UpdateState.Checking -> stringResource(R.string.update_checking)
                    is UpdateState.UpToDate -> stringResource(R.string.update_up_to_date, uState.current)
                    is UpdateState.Available -> stringResource(R.string.update_available, uState.latestVersion)
                    is UpdateState.Downloading -> stringResource(R.string.update_downloading, uState.progress)
                    is UpdateState.Error -> stringResource(R.string.update_failed)
                }
                SettingsRow(
                    title = stringResource(R.string.check_update),
                    subtitle = updateSubtitle,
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
                                    size = 24.dp,
                                    bodyColor = if (focused) AppColors.FocusText else Color.White,
                                    screenColor = if (focused) AppColors.FocusPill else AppColors.Bg,
                                    accentColor = if (focused) AppColors.Accent else AppColors.AccentBright,
                                )
                            }
                            is UpdateState.Available -> {
                                Text(
                                    text = stringResource(R.string.update_install_now),
                                    color = if (focused) AppColors.FocusText else AppColors.AccentBright,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            else -> {
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    color = if (focused) AppColors.FocusText.copy(alpha = 0.7f) else AppColors.TextMuted,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    },
                )
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(24.dp))
            }
        }

        if (showQr) {
            BackHandler { showQr = false }
        }
        AnimatedVisibility(
            visible = showQr,
            enter = fadeIn(AppMotion.fastTween()),
            exit = fadeOut(AppMotion.fastTween()),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppColors.Scrim),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    QrPanel(
                        url = qrUrl,
                        hint = stringResource(R.string.scan_hint) + "\n" + stringResource(R.string.qr_server_hint),
                        modifier = Modifier.width(390.dp),
                    )
                    val closeFocus = remember { FocusRequester() }
                    LaunchedEffect(Unit) {
                        withFrameNanos { }
                        runCatching { closeFocus.requestFocus() }
                    }
                    TvActionButton(
                        text = stringResource(R.string.back),
                        onClick = { showQr = false },
                        focusRequester = closeFocus,
                    )
                }
            }
        }

        if (editingEpg) {
            BackHandler { editingEpg = false }
        }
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
                val glassShape = RoundedCornerShape(24.dp)
                val glassBg = androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color(0xE0232B3A), Color(0xD8151A24))
                )
                val glassBorder = androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color(0x66FFFFFF), Color(0x1CFFFFFF), Color(0x30FFFFFF))
                )
                Column(
                    modifier = Modifier
                        .width(600.dp)
                        .clip(glassShape)
                        .background(glassBg)
                        .border(1.2.dp, glassBorder, glassShape)
                        .padding(32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.epg_url),
                        color = AppColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    OutlinedTextField(
                        value = epgInput,
                        onValueChange = { epgInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(modalInputFocus),
                        placeholder = { Text("http://.../epg.xml.gz", color = AppColors.TextMuted) },
                        textStyle = TextStyle(color = AppColors.TextPrimary, fontSize = 15.sp),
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
                            onClick = {
                                editingEpg = false
                                vm.setEpgUrl(epgInput.trim())
                            },
                        )
                        TvActionButton(
                            text = stringResource(R.string.cancel),
                            onClick = { editingEpg = false },
                        )
                    }
                }
            }
        }

        if (addingUrl) {
            BackHandler { addingUrl = false }
        }
        AnimatedVisibility(
            visible = addingUrl,
            enter = fadeIn(AppMotion.fastTween()),
            exit = fadeOut(AppMotion.fastTween()),
        ) {
            val addUrlFocus = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                withFrameNanos { }
                runCatching { addUrlFocus.requestFocus() }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppColors.Scrim),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .width(600.dp)
                        .clip(CardShape)
                        .background(AppColors.SurfaceElevated)
                        .border(1.dp, AppColors.BorderSubtle, CardShape)
                        .padding(32.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.manual_add),
                        color = AppColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    OutlinedTextField(
                        value = newSourceUrl,
                        onValueChange = { newSourceUrl = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(addUrlFocus),
                        placeholder = { Text("http://.../playlist.m3u8", color = AppColors.TextMuted) },
                        textStyle = TextStyle(color = AppColors.TextPrimary, fontSize = 15.sp),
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
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.phone_playlist_name), color = AppColors.TextMuted) },
                        textStyle = TextStyle(color = AppColors.TextPrimary, fontSize = 15.sp),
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
                    Row(
                        modifier = Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TvActionButton(
                            text = stringResource(R.string.add),
                            primary = true,
                            enabled = newSourceUrl.isNotBlank() && !refreshing,
                            onClick = {
                                val u = newSourceUrl.trim()
                                val n = newSourceName.trim().ifBlank { null }
                                addingUrl = false
                                if (u.isNotBlank()) vm.addSource(u, n)
                            },
                        )
                        TvActionButton(
                            text = stringResource(R.string.cancel),
                            onClick = { addingUrl = false },
                        )
                    }
                }
            }
        }

        val targetDel = pendingDelete
        TvConfirmOverlay(
            visible = targetDel != null,
            title = stringResource(R.string.remove_source_title),
            description = targetDel?.let { stringResource(R.string.remove_source_desc, it.name) },
            confirmText = stringResource(R.string.remove),
            cancelText = stringResource(R.string.cancel),
            danger = true,
            onConfirm = {
                targetDel?.let { vm.removeSource(it.id) }
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        color = AppColors.AccentBright,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp, start = 4.dp),
    )
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String?,
    focusRequester: FocusRequester? = null,
    trailing: (@Composable (focused: Boolean) -> Unit)? = null,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.012f else 1f,
        animationSpec = AppMotion.FloatSpring,
        label = "setRowScale",
    )
    val bgColor by animateColorAsState(
        targetValue = if (focused) AppColors.FocusPill else AppColors.Surface,
        animationSpec = AppMotion.fastTween(),
        label = "setRowBg",
    )
    val titleColor by animateColorAsState(
        targetValue = if (focused) AppColors.FocusText else AppColors.TextPrimary,
        animationSpec = AppMotion.fastTween(),
        label = "setRowTitle",
    )
    val subColor = if (focused) AppColors.FocusText.copy(alpha = 0.72f) else AppColors.TextSecondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FocusShape)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .background(bgColor)
            .tvClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                color = titleColor,
                fontSize = 14.sp,
                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = subColor,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke(focused)
    }
}
