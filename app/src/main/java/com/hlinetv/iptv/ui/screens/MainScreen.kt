package com.hlinetv.iptv.ui.screens

import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlinetv.iptv.AppViewModel
import com.hlinetv.iptv.R
import com.hlinetv.iptv.data.Channel
import com.hlinetv.iptv.data.ChannelFilterOption
import com.hlinetv.iptv.data.ChannelFilters
import com.hlinetv.iptv.data.EpgData
import com.hlinetv.iptv.data.NoticeManager
import com.hlinetv.iptv.data.SystemNotice
import com.hlinetv.iptv.player.ActiveEngine
import com.hlinetv.iptv.player.PlaybackState
import com.hlinetv.iptv.player.ProgramReminderManager
import com.hlinetv.iptv.ui.components.ChannelLogo
import com.hlinetv.iptv.ui.components.LiveBadge
import com.hlinetv.iptv.ui.components.QrPanel
import com.hlinetv.iptv.ui.components.QualityBadge
import com.hlinetv.iptv.ui.components.TvActionButton
import com.hlinetv.iptv.ui.components.tvClickable
import com.hlinetv.iptv.ui.theme.AppColors
import com.hlinetv.iptv.ui.theme.AppMotion
import com.hlinetv.iptv.ui.theme.CardShape
import com.hlinetv.iptv.ui.theme.EpgRowShape
import com.hlinetv.iptv.ui.theme.FocusShape
import com.hlinetv.iptv.ui.theme.PillShape
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Kept for PlayerScreen quick drawer compatibility
internal const val CATEGORY_ALL = "__all__"
internal const val CATEGORY_FAVORITES = "__fav__"
internal const val CATEGORY_RECENT = "__recent__"
internal const val CATEGORY_SEARCH = "__search__"

enum class BrowseSection {
    SEARCH,
    GROUPS,
    GUIDE,
    ALL,
    FAVORITES,
    RECENT,
}

enum class BrowseFocusTarget {
    AUTO,
    GROUPS,
    CHANNELS,
    SEARCH,
}

/** Shared geometry constants so the persistent PiP video aligns pixel-for-pixel in BOTH layouts. */
internal const val RAIL_COLLAPSED_DP = 58
internal const val RAIL_EXPANDED_DP = 186
internal const val CONTENT_H_PAD_DP = 14

// EPG Timeline ON geometry
internal const val PREVIEW_TOP_DP = 8
internal const val PREVIEW_WIDTH_DP = 208
internal const val PREVIEW_HEIGHT_DP = 117
internal const val PREVIEW_HEADER_HEIGHT_DP = 133

// EPG Timeline OFF (Theatre Clean Mode) geometry
internal const val THEATRE_RIGHT_PAD_DP = 14
internal const val THEATRE_TOP_PAD_DP = 14
internal const val THEATRE_TOP_BAR_DP = 28
internal const val THEATRE_TOP_GAP_DP = 10
internal const val THEATRE_VIDEO_Y_DP = THEATRE_TOP_PAD_DP + THEATRE_TOP_BAR_DP + THEATRE_TOP_GAP_DP // 52dp

internal fun theatrePreviewWidth(fullWidth: Dp): Dp = (fullWidth * 0.385f).coerceIn(280.dp, 396.dp)
internal fun theatrePreviewHeight(previewWidth: Dp): Dp = previewWidth * 9f / 16f

private const val GROUP_COL_CLEAN_DP = 152
private const val GROUP_COL_EPG_DP = 164
private const val COL_GAP_DP = 10
private const val ROW_H_PAD_DP = 10
private const val CHANNEL_COL_EPG_DP = 308
private const val EPG_GAP_DP = 10

internal const val EPG_WINDOW_MIN = 180
internal const val EPG_STEP_MIN = 30
internal const val EPG_MAX_OFFSET_MIN = 720

private data class GroupEntry(
    val key: String,
    val title: String,
    val count: Int,
)

/**
 * Dual-mode Browse Screen with Apple TV obsidian glass polish:
 * - [showEpgTimeline] == false (default): Clean Theatre layout with full-height lists + large 16:9 preview
 * - [showEpgTimeline] == true: Classic compact EPG timeline grid
 * - Smart unobtrusive filter bar auto-appears ONLY when a group/region has >= 16 channels and useful subsets
 */
@Composable
fun MainScreen(
    vm: AppViewModel,
    selectedSection: BrowseSection,
    selectedGroup: String,
    onSelectGroup: (String) -> Unit,
    showEpgTimeline: Boolean,
    fullWidth: Dp,
    focusedChannelUrl: String?,
    onFocusChannel: (Channel) -> Unit,
    activeChannel: Channel?,
    playbackState: PlaybackState,
    videoQuality: String?,
    clockMs: Long,
    groupListState: LazyListState,
    channelListState: LazyListState,
    focusSignal: Int,
    focusSignalTarget: BrowseFocusTarget,
    onEnterRail: () -> Unit,
    onPlay: (Channel, List<Channel>) -> Unit,
) {
    val channels by vm.channels.collectAsState()
    val groups by vm.groups.collectAsState()
    val epg by vm.epg.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val recentUrls by vm.recentUrls.collectAsState()
    val lastChannelUrl by vm.lastChannelUrl.collectAsState()
    val context = LocalContext.current
    val notices by NoticeManager.notices.collectAsState()
    val noticeRotateSec by NoticeManager.rotateSeconds.collectAsState()
    val reminders by ProgramReminderManager.reminders.collectAsState()
    var noticeIndex by remember { mutableIntStateOf(0) }
    var noticeFocused by remember { mutableStateOf(false) }
    var adQrCard by remember { mutableStateOf<SystemNotice?>(null) }
    val noticeFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { NoticeManager.fetchIfNeeded(context) }
    LaunchedEffect(notices, noticeRotateSec, noticeFocused) {
        if (notices.size <= 1) {
            noticeIndex = 0
            return@LaunchedEffect
        }
        if (noticeFocused) return@LaunchedEffect // 遥控器聚焦在资讯卡片上时暂停自动轮播，方便仔细阅读与操作
        while (true) {
            delay(noticeRotateSec * 1000L)
            noticeIndex = (noticeIndex + 1) % notices.size
        }
    }
    val systemNotice = notices.getOrNull(noticeIndex.coerceIn(0, (notices.size - 1).coerceAtLeast(0)))

    fun findChannelByName(target: String): Channel? {
        val norm = target.trim().lowercase().replace(Regex("[\\s\\-_]+"), "")
        return channels.firstOrNull {
            it.name.trim().lowercase().replace(Regex("[\\s\\-_]+"), "") == norm
        } ?: channels.firstOrNull {
            val cn = it.name.trim().lowercase().replace(Regex("[\\s\\-_]+"), "")
            cn.contains(norm) || norm.contains(cn)
        }
    }

    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var viewOffsetMin by remember { mutableIntStateOf(0) }
    var activeFilterId by remember { mutableStateOf(ChannelFilters.ID_ALL) }

    var channelsFocused by remember { mutableStateOf(false) }
    var groupsFocused by remember { mutableStateOf(false) }
    var filterBarFocused by remember { mutableStateOf(false) }
    var searchInputFocused by remember { mutableStateOf(false) }
    var focusedChannelIndex by remember { mutableIntStateOf(0) }
    var focusedFilterIndex by remember { mutableIntStateOf(0) }

    var focusReady by remember { mutableStateOf(false) }
    var focusMoveJob by remember { mutableStateOf<Job?>(null) }
    var previewFocusJob by remember { mutableStateOf<Job?>(null) }

    val groupFocusRequester = remember { FocusRequester() }
    val channelFocusRequester = remember { FocusRequester() }
    val searchFocusRequester = remember { FocusRequester() }
    val filterFocusRequester = remember { FocusRequester() }
    val filterListState = rememberLazyListState()

    val otherTitle = stringResource(R.string.other_group)
    val noEpgText = stringResource(R.string.no_epg)

    val groupCounts = remember(channels) {
        channels.groupingBy { it.group.ifBlank { "" } }.eachCount()
    }
    val groupEntries = remember(groups, groupCounts, otherTitle) {
        groups.map { g -> GroupEntry(g, g.ifBlank { otherTitle }, groupCounts[g] ?: 0) }
    }

    val effectiveGroup = remember(selectedGroup, groups) {
        if (groups.contains(selectedGroup)) selectedGroup else groups.firstOrNull().orEmpty()
    }
    LaunchedEffect(effectiveGroup) {
        if (effectiveGroup != selectedGroup && groups.isNotEmpty()) {
            onSelectGroup(effectiveGroup)
        }
    }

    val recentOrdered = remember(channels, recentUrls) {
        if (recentUrls.isEmpty()) emptyList()
        else {
            val map = channels.associateBy { it.url }
            recentUrls.mapNotNull { map[it] }
        }
    }

    val baseList = remember(channels, selectedSection, effectiveGroup, favorites, recentOrdered, searchQuery) {
        when (selectedSection) {
            BrowseSection.GROUPS, BrowseSection.GUIDE -> channels.filter { it.group.ifBlank { "" } == effectiveGroup }
            BrowseSection.ALL -> channels
            BrowseSection.FAVORITES -> channels.filter { favorites.contains(it.url) }
            BrowseSection.RECENT -> recentOrdered
            BrowseSection.SEARCH -> {
                val q = searchQuery.trim()
                if (q.isEmpty()) channels.take(50)
                else channels.filter { it.name.contains(q, ignoreCase = true) || it.group.contains(q, ignoreCase = true) }
            }
        }
    }

    // Context-aware smart filters: adapts to USA / Multi-Country ("其他国家") / Greater China / Single Foreign
    val activeGroupForFilter = if (selectedSection == BrowseSection.GROUPS) effectiveGroup else null
    val filterOptions = remember(baseList, selectedSection, activeGroupForFilter) {
        if (selectedSection == BrowseSection.SEARCH) emptyList()
        else ChannelFilters.buildOptions(activeGroupForFilter, baseList)
    }

    val effectiveFilterId = remember(filterOptions, activeFilterId) {
        if (filterOptions.any { it.id == activeFilterId }) activeFilterId else ChannelFilters.ID_ALL
    }

    val displayList = remember(baseList, effectiveFilterId, filterOptions) {
        ChannelFilters.apply(baseList, effectiveFilterId, filterOptions)
    }

    val hasGroupColumn = (selectedSection == BrowseSection.GROUPS || selectedSection == BrowseSection.GUIDE) && groupEntries.isNotEmpty()
    val hasFilterBar = filterOptions.isNotEmpty()

    // 仅在切出列表或初始进入时决定焦点锚点，列表内上下移动时绝不反复拆装 FocusRequester，避免光标闪烁与卡顿
    val focusTargetChannel = remember(displayList, activeChannel, lastChannelUrl) {
        displayList.firstOrNull { it.url == activeChannel?.url }
            ?: displayList.firstOrNull { it.url == lastChannelUrl }
            ?: displayList.firstOrNull()
    }

    val previewChannel = remember(focusedChannelUrl, activeChannel, focusTargetChannel, channels) {
        channels.firstOrNull { it.url == focusedChannelUrl }
            ?: activeChannel
            ?: focusTargetChannel
    }

    fun focusChannels(list: List<Channel> = displayList, target: Channel? = focusTargetChannel) {
        if (list.isEmpty()) {
            if (selectedSection == BrowseSection.SEARCH) {
                focusMoveJob?.cancel()
                focusMoveJob = scope.launch {
                    runCatching { channelListState.scrollToItem(0) }
                    repeat(8) {
                        withFrameNanos { }
                        if (runCatching { searchFocusRequester.requestFocus(); true }.getOrDefault(false)) return@launch
                        delay(20)
                    }
                }
            } else if (hasGroupColumn) {
                focusMoveJob?.cancel()
                focusMoveJob = scope.launch {
                    repeat(6) {
                        withFrameNanos { }
                        if (runCatching { groupFocusRequester.requestFocus(); true }.getOrDefault(false)) return@launch
                        delay(20)
                    }
                }
            } else {
                onEnterRail()
            }
            return
        }
        val ch = target ?: list.firstOrNull() ?: return
        val idx = list.indexOfFirst { it.stableKey == ch.stableKey }.coerceAtLeast(0)
        val extra = if (selectedSection == BrowseSection.SEARCH) 1 else 0
        val scrollIdx = idx + extra

        focusMoveJob?.cancel()
        focusMoveJob = scope.launch {
            val visible = channelListState.layoutInfo.visibleItemsInfo.any { it.index == scrollIdx }
            if (!visible) {
                runCatching { channelListState.scrollToItem((scrollIdx - 1).coerceAtLeast(0)) }
            }
            repeat(10) { attempt ->
                withFrameNanos { }
                if (runCatching { channelFocusRequester.requestFocus(); true }.getOrDefault(false)) {
                    return@launch
                }
                if (attempt == 2) {
                    runCatching { channelListState.scrollToItem(scrollIdx) }
                }
                delay(20)
            }
        }
    }

    fun focusFilterBar() {
        if (!hasFilterBar) return
        val idx = filterOptions.indexOfFirst { it.id == effectiveFilterId }.coerceAtLeast(0)
        focusMoveJob?.cancel()
        focusMoveJob = scope.launch {
            runCatching { filterListState.scrollToItem((idx - 1).coerceAtLeast(0)) }
            repeat(8) {
                withFrameNanos { }
                if (runCatching { filterFocusRequester.requestFocus(); true }.getOrDefault(false)) return@launch
                delay(20)
            }
        }
    }

    fun focusSearchInput() {
        focusMoveJob?.cancel()
        focusMoveJob = scope.launch {
            runCatching { channelListState.scrollToItem(0) }
            repeat(10) {
                withFrameNanos { }
                if (runCatching { searchFocusRequester.requestFocus(); true }.getOrDefault(false)) return@launch
                delay(20)
            }
        }
    }

    fun focusGroups() {
        if (!hasGroupColumn) {
            onEnterRail()
            return
        }
        val grpIdx = groupEntries.indexOfFirst { it.key == effectiveGroup }.coerceAtLeast(0)
        focusMoveJob?.cancel()
        focusMoveJob = scope.launch {
            val visible = groupListState.layoutInfo.visibleItemsInfo.any { it.index == grpIdx }
            if (!visible) {
                runCatching { groupListState.scrollToItem((grpIdx - 1).coerceAtLeast(0)) }
            }
            repeat(10) { attempt ->
                withFrameNanos { }
                if (runCatching { groupFocusRequester.requestFocus(); true }.getOrDefault(false)) {
                    return@launch
                }
                if (attempt == 2) {
                    runCatching { groupListState.scrollToItem(grpIdx) }
                }
                delay(20)
            }
        }
    }

    // Reset filter and sync viewport whenever section or group changes
    LaunchedEffect(selectedSection, effectiveGroup) {
        viewOffsetMin = 0
        activeFilterId = ChannelFilters.ID_ALL
        runCatching { filterListState.scrollToItem(0) }
        if (selectedSection == BrowseSection.SEARCH) {
            runCatching { channelListState.scrollToItem(0) }
        } else {
            val targetIdx = baseList.indexOfFirst { it.stableKey == focusTargetChannel?.stableKey }
            if (targetIdx >= 0) {
                runCatching { channelListState.scrollToItem((targetIdx - 1).coerceAtLeast(0)) }
            } else {
                runCatching { channelListState.scrollToItem(0) }
            }
        }
    }

    // Initial focus on entering Browse
    LaunchedEffect(Unit) {
        if (hasGroupColumn) {
            val grpIdx = groupEntries.indexOfFirst { it.key == effectiveGroup }.coerceAtLeast(0)
            runCatching { groupListState.scrollToItem((grpIdx - 1).coerceAtLeast(0)) }
        }
        when {
            selectedSection == BrowseSection.SEARCH -> focusSearchInput()
            focusTargetChannel != null -> {
                val idx = displayList.indexOfFirst { it.stableKey == focusTargetChannel.stableKey }.coerceAtLeast(0)
                runCatching { channelListState.scrollToItem((idx - 1).coerceAtLeast(0)) }
                repeat(10) {
                    withFrameNanos { }
                    if (runCatching { channelFocusRequester.requestFocus(); true }.getOrDefault(false)) return@repeat
                    delay(25)
                }
            }
            hasGroupColumn -> focusGroups()
            else -> onEnterRail()
        }
        delay(80)
        focusReady = true
    }

    // Focus handoff signals from BrowseNavRail
    LaunchedEffect(focusSignal) {
        if (focusSignal > 0) {
            when (focusSignalTarget) {
                BrowseFocusTarget.GROUPS -> if (hasGroupColumn) focusGroups() else focusChannels()
                BrowseFocusTarget.CHANNELS -> focusChannels()
                BrowseFocusTarget.SEARCH -> focusSearchInput()
                BrowseFocusTarget.AUTO -> {
                    when (selectedSection) {
                        BrowseSection.SEARCH -> focusSearchInput()
                        BrowseSection.GROUPS -> if (hasGroupColumn) focusGroups() else focusChannels()
                        else -> focusChannels()
                    }
                }
            }
        }
    }

    val baseStartMs = remember(clockMs) { (clockMs / 1_800_000L) * 1_800_000L }
    val viewStartMs = baseStartMs + viewOffsetMin * 60_000L
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("M月d日 E  HH:mm", Locale.CHINA) }

    val sectionTitle = when (selectedSection) {
        BrowseSection.GROUPS -> groupEntries.firstOrNull { it.key == effectiveGroup }?.title
            ?: stringResource(R.string.rail_groups)
        BrowseSection.GUIDE -> stringResource(R.string.rail_guide)
        BrowseSection.ALL -> stringResource(R.string.rail_all)
        BrowseSection.FAVORITES -> stringResource(R.string.rail_fav)
        BrowseSection.RECENT -> stringResource(R.string.rail_recent)
        BrowseSection.SEARCH -> stringResource(R.string.rail_search)
    }

    val keyModifier = Modifier.onPreviewKeyEvent { e ->
        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (e.nativeKeyEvent.keyCode) {
            AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                when {
                    filterBarFocused -> true // Stay neatly on filter bar at top edge
                    channelsFocused && hasFilterBar && focusedChannelIndex == 0 -> {
                        focusFilterBar()
                        true
                    }
                    else -> false
                }
            }
            AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                if (filterBarFocused) {
                    focusChannels()
                    true
                } else false
            }
            AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                when {
                    filterBarFocused -> false // Let LazyRow advance right smoothly
                    groupsFocused -> {
                        if (displayList.isNotEmpty()) focusChannels()
                        true
                    }
                    channelsFocused -> {
                        if (showEpgTimeline) {
                            viewOffsetMin = (viewOffsetMin + EPG_STEP_MIN).coerceAtMost(EPG_MAX_OFFSET_MIN)
                        } else if (notices.isNotEmpty()) {
                            runCatching { noticeFocusRequester.requestFocus() }
                        }
                        true
                    }
                    else -> false
                }
            }
            AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                when {
                    filterBarFocused -> {
                        if (focusedFilterIndex == 0) {
                            if (hasGroupColumn) focusGroups() else onEnterRail()
                            true
                        } else false
                    }
                    searchInputFocused -> {
                        if (searchQuery.isEmpty()) {
                            onEnterRail()
                            true
                        } else false
                    }
                    channelsFocused -> {
                        if (showEpgTimeline && viewOffsetMin > 0) {
                            viewOffsetMin = (viewOffsetMin - EPG_STEP_MIN).coerceAtLeast(0)
                        } else if (hasGroupColumn) {
                            focusGroups()
                        } else {
                            onEnterRail()
                        }
                        true
                    }
                    groupsFocused -> {
                        onEnterRail()
                        true
                    }
                    else -> false
                }
            }
            AndroidKeyEvent.KEYCODE_MENU -> {
                if (channelsFocused) {
                    previewChannel?.let { vm.toggleFavorite(it) }
                    true
                } else false
            }
            else -> false
        }
    }

    val onSelectFilterChip: (ChannelFilterOption) -> Unit = { option ->
        if (effectiveFilterId == option.id) {
            // Pressing OK on the already-active filter jumps straight into the filtered channels
            focusChannels()
        } else {
            activeFilterId = option.id
            scope.launch { runCatching { channelListState.scrollToItem(0) } }
        }
    }

    val effectiveShowEpg = showEpgTimeline || selectedSection == BrowseSection.GUIDE
    if (!effectiveShowEpg) {
        // =========================================================================
        // MODE B (DEFAULT): CLEAN APPLE TV THEATRE LAYOUT (NO EPG TIMELINE)
        // =========================================================================
        val pipW = theatrePreviewWidth(fullWidth)
        val pipH = theatrePreviewHeight(pipW)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(AppColors.BgTop, AppColors.Bg)))
                .padding(start = RAIL_COLLAPSED_DP.dp)
                .then(keyModifier),
        ) {
            // Subtle Apple TV ambient radial glow behind the right theatre pane
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(width = pipW + 140.dp, height = pipH + 180.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                if (activeChannel != null) AppColors.AmbientGlow else Color(0x163D9BE9),
                                Color.Transparent,
                            )
                        )
                    )
            )

            Row(modifier = Modifier.fillMaxSize()) {
                // ========== 第一阶（最底层）：全高分组大平面（#12161E） ==========
                if (hasGroupColumn) {
                    Box(
                        modifier = Modifier
                            .width((GROUP_COL_CLEAN_DP + 20).dp)
                            .fillMaxHeight()
                            .background(AppColors.GroupBg),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    start = 12.dp,
                                    end = 10.dp,
                                    top = THEATRE_TOP_PAD_DP.dp,
                                    bottom = 12.dp,
                                ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(THEATRE_TOP_BAR_DP.dp)
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = sectionTitle,
                                    color = AppColors.TextPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(PillShape)
                                        .background(AppColors.Surface)
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = if (effectiveFilterId == ChannelFilters.ID_ALL) {
                                            "${displayList.size}"
                                        } else {
                                            "${displayList.size}/${baseList.size}"
                                        },
                                        color = AppColors.TextSecondary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                            Spacer(Modifier.height(THEATRE_TOP_GAP_DP.dp))
                            LazyColumn(
                                state = groupListState,
                                contentPadding = PaddingValues(vertical = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .onFocusChanged { groupsFocused = it.hasFocus },
                            ) {
                                items(groupEntries, key = { it.key }) { entry ->
                                    CategoryRowItem(
                                        title = entry.title,
                                        count = entry.count,
                                        selected = effectiveGroup == entry.key,
                                        focusRequester = if (effectiveGroup == entry.key) groupFocusRequester else null,
                                        onFocused = {
                                            if (focusReady && effectiveGroup != entry.key) {
                                                onSelectGroup(entry.key)
                                            }
                                        },
                                        onClick = {
                                            onSelectGroup(entry.key)
                                            val nextList = channels.filter { it.group.ifBlank { "" } == entry.key }
                                            if (nextList.isNotEmpty()) {
                                                val nextTarget = nextList.firstOrNull { it.url == focusedChannelUrl }
                                                    ?: nextList.firstOrNull { it.url == activeChannel?.url }
                                                    ?: nextList.firstOrNull()
                                                focusChannels(nextList, nextTarget)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                        // 第二阶（频道平面）向左投射的轻柔阴影（细腻区分层级，不过度压暗）
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .width(16.dp)
                                .fillMaxHeight()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color.Transparent, Color(0x36000000))
                                    )
                                ),
                        )
                    }
                }

                // ========== 第二阶（中层抬升）：全高频道大平面（#1C2332） ==========
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(AppColors.ListPanelBg),
                ) {
                    // 抬升面左边缘 1dp 极轻受光棱线
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(Color(0x12FFFFFF)),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                start = 16.dp,
                                end = 22.dp,
                                top = THEATRE_TOP_PAD_DP.dp,
                                bottom = 12.dp,
                            ),
                    ) {
                        if (!hasGroupColumn) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(THEATRE_TOP_BAR_DP.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = sectionTitle,
                                    color = AppColors.TextPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(PillShape)
                                        .background(AppColors.Surface)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "${displayList.size}",
                                        color = AppColors.TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                            Spacer(Modifier.height(THEATRE_TOP_GAP_DP.dp))
                        }
                            // Smart Filter Chip Bar — auto-hides completely for small/clean groups
                            AnimatedVisibility(
                                visible = hasFilterBar,
                                enter = fadeIn(AppMotion.fastTween()),
                                exit = fadeOut(AppMotion.fastTween()),
                            ) {
                                SmartFilterBar(
                                    options = filterOptions,
                                    selectedId = effectiveFilterId,
                                    listState = filterListState,
                                    activeFocusRequester = filterFocusRequester,
                                    onFocusStateChanged = { filterBarFocused = it },
                                    onChipFocused = { focusedFilterIndex = it },
                                    onSelect = onSelectFilterChip,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                            }

                            // Clean Channel List（紧凑 TiviMate 间距，一屏展示更多频道）
                            LazyColumn(
                                state = channelListState,
                                contentPadding = PaddingValues(vertical = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .onFocusChanged { channelsFocused = it.hasFocus },
                            ) {
                                if (selectedSection == BrowseSection.SEARCH) {
                                    item(key = "__search_input__") {
                                        OutlinedTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 6.dp)
                                                .focusRequester(searchFocusRequester)
                                                .onFocusChanged { searchInputFocused = it.isFocused },
                                            placeholder = {
                                                Text(stringResource(R.string.search_hint), color = AppColors.TextMuted, fontSize = 14.sp)
                                            },
                                            textStyle = TextStyle(color = AppColors.TextPrimary, fontSize = 15.sp),
                                            singleLine = true,
                                            shape = FocusShape,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = AppColors.Accent,
                                                unfocusedBorderColor = AppColors.BorderSubtle,
                                                focusedContainerColor = AppColors.SurfaceElevated,
                                                unfocusedContainerColor = AppColors.Surface,
                                                cursorColor = AppColors.Accent,
                                            ),
                                        )
                                    }
                                }

                                if (displayList.isEmpty()) {
                                    item(key = "__empty__") {
                                        EmptySectionCard(selectedSection)
                                    }
                                } else {
                                    val showGroupTag = selectedSection != BrowseSection.GROUPS
                                    itemsIndexed(displayList, key = { _, ch -> ch.stableKey }) { idx, channel ->
                                        val isTarget = focusTargetChannel?.stableKey == channel.stableKey
                                        CleanChannelRow(
                                            channel = channel,
                                            showGroupTag = showGroupTag,
                                            isPlaying = activeChannel?.url == channel.url,
                                            isFavorite = favorites.contains(channel.url),
                                            focusRequester = if (isTarget) channelFocusRequester else null,
                                            onFocused = {
                                                focusedChannelIndex = idx
                                                previewFocusJob?.cancel()
                                                previewFocusJob = scope.launch {
                                                    delay(85)
                                                    onFocusChannel(channel)
                                                }
                                            },
                                            onClick = { onPlay(channel, displayList) },
                                            onLongClick = { vm.toggleFavorite(channel) },
                                        )
                                    }
                                }
                            }
                        }
                    // 第三阶（影院平面）向左投射的轻柔方向阴影（克制层次感）
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(20.dp)
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, Color(0x48000000))
                                )
                            ),
                    )
                }

                // ========== 第三阶（最顶层抬升）：右侧全高影院大平面（#263044） ==========
                Box(
                    modifier = Modifier
                        .width(pipW + (THEATRE_RIGHT_PAD_DP * 2).dp)
                        .fillMaxHeight()
                        .background(AppColors.RightDeckBg),
                ) {
                    // 顶层左边缘 1dp 轻受光棱线
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(Color(0x18FFFFFF)),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = THEATRE_TOP_PAD_DP.dp,
                                start = THEATRE_RIGHT_PAD_DP.dp,
                                end = THEATRE_RIGHT_PAD_DP.dp,
                                bottom = 14.dp,
                            ),
                    ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(THEATRE_TOP_BAR_DP.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (activeChannel != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(AppColors.LiveRed)
                                )
                                Text(
                                    text = stringResource(R.string.now_playing_label),
                                    color = AppColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }
                        Text(
                            text = dateFmt.format(Date(clockMs)),
                            color = AppColors.AccentBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }

                    Spacer(Modifier.height(THEATRE_TOP_GAP_DP.dp))

                    // 16:9 Live Preview Frame（与下方卡片左右严格对齐，柔和投影）
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(pipH)
                            .shadow(elevation = 10.dp, shape = RoundedCornerShape(12.dp), ambientColor = Color.Black, spotColor = Color.Black)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF131720), Color(0xFF0A0C12))
                                )
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (activeChannel == null && previewChannel != null) {
                            AnimatedContent(
                                targetState = previewChannel,
                                transitionSpec = {
                                    fadeIn(AppMotion.fastTween()) togetherWith fadeOut(AppMotion.fastTween())
                                },
                                label = "previewPlaceholder",
                            ) { ch ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(horizontal = 24.dp),
                                ) {
                                    ChannelLogo(
                                        logoUrl = ch.logo,
                                        channelName = ch.name,
                                        width = 104.dp,
                                        height = 60.dp,
                                    )
                                    Text(
                                        text = ch.name,
                                        color = AppColors.TextPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(PillShape)
                                            .background(AppColors.AccentSurface)
                                            .border(1.dp, AppColors.Accent.copy(alpha = 0.35f), PillShape)
                                            .padding(horizontal = 12.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.ready_to_play),
                                            color = AppColors.AccentBright,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // 电视节目信息区（无边框轻色块，与下方系统公告 1:1 均分高度）
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AppColors.SurfaceGlass)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        if (previewChannel != null) {
                            AnimatedContent(
                                targetState = previewChannel,
                                transitionSpec = {
                                    (fadeIn(AppMotion.fastTween()) +
                                        slideInVertically(AppMotion.fastTween()) { 10 }) togetherWith
                                        (fadeOut(AppMotion.fastTween()) +
                                            slideOutVertically(AppMotion.fastTween()) { -6 })
                                },
                                label = "spotlightChannel",
                            ) { ch ->
                                val isPlayingFocused = activeChannel?.url == ch.url
                                val nowNext = remember(epg, ch, clockMs) {
                                    epg?.nowNext(ch, clockMs)
                                }
                                val nowProg = nowNext?.first
                                val nextProg = nowNext?.second

                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        ChannelLogo(
                                            logoUrl = ch.logo,
                                            channelName = ch.name,
                                            width = 46.dp,
                                            height = 28.dp,
                                        )
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = "${ch.number}",
                                                    color = AppColors.AccentBright,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = ch.name,
                                                    color = AppColors.TextPrimary,
                                                    fontSize = 18.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                if (favorites.contains(ch.url)) {
                                                    Text("★", color = AppColors.Favorite, fontSize = 14.sp)
                                                }
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                if (ch.group.isNotBlank()) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(5.dp))
                                                            .background(AppColors.SurfaceElevated)
                                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                                    ) {
                                                        Text(
                                                            text = ch.group,
                                                            color = AppColors.TextSecondary,
                                                            fontSize = 10.sp,
                                                            maxLines = 1,
                                                        )
                                                    }
                                                }
                                                if (isPlayingFocused && playbackState == PlaybackState.PLAYING) {
                                                    LiveBadge()
                                                    if (!videoQuality.isNullOrBlank()) {
                                                        QualityBadge(videoQuality)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (nowProg != null) {
                                        Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.Divider))
                                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Text(
                                                text = nowProg.title,
                                                color = AppColors.TextPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(
                                                    text = "${timeFmt.format(Date(nowProg.startMs))} – ${timeFmt.format(Date(nowProg.endMs))}",
                                                    color = AppColors.TextSecondary,
                                                    fontSize = 11.sp,
                                                )
                                                val frac = if (nowProg.endMs > nowProg.startMs) {
                                                    ((clockMs - nowProg.startMs).toFloat() / (nowProg.endMs - nowProg.startMs)).coerceIn(0f, 1f)
                                                } else 0f
                                                Box(
                                                    Modifier
                                                        .weight(1f)
                                                        .height(3.dp)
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
                                            if (nextProg != null) {
                                                Text(
                                                    text = "${stringResource(R.string.next)}: ${timeFmt.format(Date(nextProg.startMs))} ${nextProg.title}",
                                                    color = AppColors.TextMuted,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    } else if (isPlayingFocused) {
                                        Box(
                                            modifier = Modifier
                                                .clip(PillShape)
                                                .background(AppColors.AccentSurface)
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.press_ok_fullscreen),
                                                color = AppColors.AccentBright,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // 底部互动资讯 / 预约 / 公告 / 推广轮播区（频道列表按右键可聚焦，上下翻卡，OK 隐藏/预约/直达/扫码）
                    if (systemNotice != null) {
                        val isUpcoming = ProgramReminderManager.upcomingTriggerMs(systemNotice.startTime, clockMs) != null
                        val isReserved = reminders.containsKey(systemNotice.id)
                        val cardBorderColor by animateColorAsState(
                            if (noticeFocused) AppColors.FocusPill else Color.Transparent,
                            AppMotion.fastTween(),
                            label = "noticeBorder",
                        )
                        val cardBgColor by animateColorAsState(
                            if (noticeFocused) Color(0xFF2E4361) else AppColors.SurfaceGlass,
                            AppMotion.fastTween(),
                            label = "noticeBg",
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(cardBgColor)
                                .border(1.5.dp, cardBorderColor, RoundedCornerShape(12.dp))
                                .focusRequester(noticeFocusRequester)
                                .onFocusChanged { noticeFocused = it.isFocused }
                                .onPreviewKeyEvent { e ->
                                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    when (e.nativeKeyEvent.keyCode) {
                                        AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                                            focusChannels()
                                            true
                                        }
                                        AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                                            if (notices.size > 1) {
                                                noticeIndex = (noticeIndex - 1 + notices.size) % notices.size
                                            }
                                            true
                                        }
                                        AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                                            if (notices.size > 1) {
                                                noticeIndex = (noticeIndex + 1) % notices.size
                                            }
                                            true
                                        }
                                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> true
                                        AndroidKeyEvent.KEYCODE_MENU -> {
                                            if (systemNotice.dismissible) {
                                                NoticeManager.dismiss(context, systemNotice.id)
                                            }
                                            true
                                        }
                                        else -> false
                                    }
                                }
                                .tvClickable(
                                    onClick = {
                                        val card = systemNotice
                                        when {
                                            card.tone == "notice" && card.dismissible && card.channel == null && card.qrUrl == null -> {
                                                NoticeManager.dismiss(context, card.id)
                                                if (notices.size <= 1) focusChannels()
                                            }
                                            !card.qrUrl.isNullOrBlank() -> {
                                                adQrCard = card
                                            }
                                            !card.channel.isNullOrBlank() -> {
                                                if (isUpcoming) {
                                                    ProgramReminderManager.toggle(card)
                                                } else {
                                                    val targetCh = findChannelByName(card.channel)
                                                    if (targetCh != null) {
                                                        onPlay(targetCh, channels)
                                                    }
                                                }
                                            }
                                            card.dismissible -> {
                                                NoticeManager.dismiss(context, card.id)
                                                if (notices.size <= 1) focusChannels()
                                            }
                                        }
                                    },
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            AnimatedContent(
                                targetState = systemNotice,
                                transitionSpec = {
                                    (fadeIn(AppMotion.fastTween()) + slideInVertically(AppMotion.fastTween()) { 6 }) togetherWith
                                        (fadeOut(AppMotion.fastTween()) + slideOutVertically(AppMotion.fastTween()) { -4 })
                                },
                                label = "noticeCarousel",
                            ) { card ->
                                val (badgeBg, badgeBorder, badgeFg) = when (card.tone) {
                                    "movie" -> Triple(Color(0x2EF59E0B), Color(0x70F59E0B), Color(0xFFFCD34D))
                                    "news" -> Triple(Color(0x2E06B6D4), Color(0x7022D3EE), Color(0xFF67E8F9))
                                    "sport" -> Triple(Color(0x2E10B981), Color(0x7034D399), Color(0xFF6EE7B7))
                                    "ad" -> Triple(Color(0x2EA855F7), Color(0x70C084FC), Color(0xFFE9D5FF))
                                    else -> Triple(AppColors.AccentSurface, AppColors.Accent.copy(alpha = 0.45f), AppColors.AccentBright)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(PillShape)
                                                .background(badgeBg)
                                                .border(1.dp, badgeBorder, PillShape)
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = card.badge,
                                                color = badgeFg,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Text(
                                            text = card.title,
                                            color = AppColors.TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (notices.size > 1) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                val curIdx = noticeIndex % notices.size
                                                notices.indices.forEach { dotIdx ->
                                                    val active = dotIdx == curIdx
                                                    Box(
                                                        modifier = Modifier
                                                            .height(4.dp)
                                                            .width(if (active) 12.dp else 4.dp)
                                                            .clip(PillShape)
                                                            .background(if (active) badgeFg else Color(0x38FFFFFF)),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = card.body,
                                        color = AppColors.TextSecondary,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            val actionHint = when {
                                noticeFocused && systemNotice.tone == "notice" && systemNotice.dismissible && systemNotice.channel == null && systemNotice.qrUrl == null ->
                                    "OK 隐藏本条公告 · ▲▼ 切换卡片 · ◀ 返回列表"
                                noticeFocused && !systemNotice.qrUrl.isNullOrBlank() ->
                                    "OK 扫码查看详情 · ▲▼ 切换卡片 · ◀ 返回列表"
                                noticeFocused && !systemNotice.channel.isNullOrBlank() && isUpcoming ->
                                    if (isReserved) "✓ 已预约 ${systemNotice.startTime} 换台提醒 · OK 取消 · ◀ 返回"
                                    else "OK 预约 ${systemNotice.startTime} 开播换台 · ▲▼ 换卡 · ◀ 返回"
                                noticeFocused && !systemNotice.channel.isNullOrBlank() ->
                                    "OK 一键观看 ${systemNotice.channel} · ▲▼ 切换卡片 · ◀ 返回"
                                isReserved -> "✓ 已预约 ${systemNotice.startTime}《${systemNotice.programTitle ?: systemNotice.channel}》开播换台"
                                else -> "▶ 互动卡片 · " + stringResource(
                                    if (hasFilterBar) R.string.hint_clean_filter_keys else R.string.hint_clean_keys
                                )
                            }
                            Text(
                                text = actionHint,
                                color = if (noticeFocused || isReserved) AppColors.AccentBright else AppColors.TextMuted,
                                fontSize = 10.sp,
                                fontWeight = if (noticeFocused || isReserved) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(AppColors.SurfaceGlass)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.BottomStart,
                        ) {
                            Text(
                                text = stringResource(
                                    if (hasFilterBar) R.string.hint_clean_filter_keys else R.string.hint_clean_keys
                                ),
                                color = AppColors.TextMuted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    }
                }
            }
            // 推广/合作卡片扫码详情毛玻璃弹窗（焦点锁死，按返回或 OK 关闭）
            val qrItem = adQrCard
            if (qrItem != null) {
                BackHandler { adQrCard = null }
                val closeFocus = remember { FocusRequester() }
                LaunchedEffect(qrItem.id) {
                    withFrameNanos { }
                    runCatching { closeFocus.requestFocus() }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xA807090E)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        QrPanel(
                            url = qrItem.qrUrl,
                            hint = "${qrItem.title}\n${qrItem.body}",
                            modifier = Modifier.width(380.dp),
                        )
                        TvActionButton(
                            text = stringResource(R.string.back),
                            primary = true,
                            focusRequester = closeFocus,
                            onClick = { adQrCard = null },
                        )
                    }
                }
            }
        }
    } else {
        // =========================================================================
        // MODE A: CLASSIC COMPACT EPG TIMELINE LAYOUT (TOGGLED ON IN SETTINGS)
        // =========================================================================
        val timeHeaderLeftDp = if (hasGroupColumn) {
            GROUP_COL_EPG_DP + COL_GAP_DP + ROW_H_PAD_DP + CHANNEL_COL_EPG_DP + EPG_GAP_DP
        } else {
            ROW_H_PAD_DP + CHANNEL_COL_EPG_DP + EPG_GAP_DP
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(AppColors.BgTop, AppColors.Bg)))
                .padding(start = RAIL_COLLAPSED_DP.dp)
                .then(keyModifier),
        ) {
            // 1. Compact Top Preview Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PREVIEW_HEADER_HEIGHT_DP.dp)
                    .padding(
                        start = CONTENT_H_PAD_DP.dp,
                        end = CONTENT_H_PAD_DP.dp,
                        top = PREVIEW_TOP_DP.dp,
                        bottom = 8.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(PREVIEW_WIDTH_DP.dp, PREVIEW_HEIGHT_DP.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFF0A0C10))
                        .border(1.dp, AppColors.CardBorderBrush, RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (activeChannel == null && previewChannel != null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ChannelLogo(
                                logoUrl = previewChannel.logo,
                                channelName = previewChannel.name,
                                width = 64.dp,
                                height = 40.dp,
                            )
                            Text(
                                text = previewChannel.name,
                                color = AppColors.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.width(16.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (previewChannel != null) {
                        val nowNext = remember(epg, previewChannel, clockMs) {
                            epg?.nowNext(previewChannel, clockMs)
                        }
                        val nowProg = nowNext?.first
                        val nextProg = nowNext?.second
                        val isPlayingFocused = activeChannel?.url == previewChannel.url

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "${previewChannel.number}",
                                    color = AppColors.AccentBright,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = previewChannel.name,
                                    color = AppColors.TextPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (favorites.contains(previewChannel.url)) {
                                    Text("★", color = AppColors.Favorite, fontSize = 14.sp)
                                }
                                if (isPlayingFocused && playbackState == PlaybackState.PLAYING) {
                                    LiveBadge()
                                    if (!videoQuality.isNullOrBlank()) {
                                        QualityBadge(videoQuality)
                                    }
                                }
                            }

                            Text(
                                text = nowProg?.title ?: noEpgText,
                                color = if (nowProg != null) AppColors.TextPrimary else AppColors.TextMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            if (nowProg != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "${timeFmt.format(Date(nowProg.startMs))} – ${timeFmt.format(Date(nowProg.endMs))}",
                                        color = AppColors.TextSecondary,
                                        fontSize = 11.sp,
                                    )
                                    val frac = if (nowProg.endMs > nowProg.startMs) {
                                        ((clockMs - nowProg.startMs).toFloat() / (nowProg.endMs - nowProg.startMs)).coerceIn(0f, 1f)
                                    } else 0f
                                    Box(
                                        Modifier
                                            .width(84.dp)
                                            .height(3.dp)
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
                                    val remainMin = ((nowProg.endMs - clockMs).coerceAtLeast(0L) / 60_000L).toInt()
                                    Text(
                                        text = stringResource(R.string.remaining_min, remainMin),
                                        color = AppColors.TextSecondary,
                                        fontSize = 11.sp,
                                    )
                                }
                            }

                            if (nextProg != null) {
                                Text(
                                    text = "${stringResource(R.string.next)}: ${timeFmt.format(Date(nextProg.startMs))} ${nextProg.title}",
                                    color = AppColors.TextMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.hint_browse_keys),
                                color = AppColors.TextMuted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (isPlayingFocused) {
                                Text(
                                    text = stringResource(R.string.press_ok_fullscreen),
                                    color = AppColors.AccentBright,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }

            Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.Divider))

            // 2. Compact Time Tick Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .padding(horizontal = CONTENT_H_PAD_DP.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.width(timeHeaderLeftDp.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${dateFmt.format(Date(clockMs))}  ·  $sectionTitle",
                        color = AppColors.AccentBright,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (viewOffsetMin > 0) {
                        Text(
                            text = "+${viewOffsetMin / 60}h${if (viewOffsetMin % 60 > 0) "${viewOffsetMin % 60}m" else ""}",
                            color = AppColors.TextSecondary,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(start = 6.dp, end = 10.dp),
                        )
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = ROW_H_PAD_DP.dp)
                        .fillMaxHeight()
                        .clipToBounds(),
                ) {
                    val dpPerMin = maxWidth / EPG_WINDOW_MIN.toFloat()
                    val tickStepMin = 60
                    val slotCount = EPG_WINDOW_MIN / tickStepMin
                    for (k in 0 until slotCount) {
                        val tickX = dpPerMin * (k * tickStepMin)
                        val tickMs = viewStartMs + k * tickStepMin * 60_000L
                        val isNowSlot = clockMs >= tickMs && clockMs < tickMs + tickStepMin * 60_000L
                        Text(
                            text = timeFmt.format(Date(tickMs)),
                            color = if (isNowSlot) AppColors.AccentBright else AppColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (isNowSlot) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .offset(x = tickX),
                        )
                    }
                    val viewEndMs = viewStartMs + EPG_WINDOW_MIN * 60_000L
                    if (clockMs in viewStartMs..viewEndMs) {
                        val dotX = dpPerMin * ((clockMs - viewStartMs) / 60_000f)
                        Box(
                            Modifier
                                .align(Alignment.BottomStart)
                                .offset(x = (dotX - 2.5.dp).coerceAtLeast(0.dp))
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(AppColors.NowLine)
                        )
                    }
                }
            }

            // 3. Groups (optional) + Optional Smart Filter Bar + Channels & EPG Grid
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = CONTENT_H_PAD_DP.dp),
            ) {
                if (hasGroupColumn) {
                    LazyColumn(
                        state = groupListState,
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .width(GROUP_COL_EPG_DP.dp)
                            .fillMaxHeight()
                            .onFocusChanged { groupsFocused = it.hasFocus },
                    ) {
                        items(groupEntries, key = { it.key }) { entry ->
                            CategoryRowItem(
                                title = entry.title,
                                count = entry.count,
                                selected = effectiveGroup == entry.key,
                                focusRequester = if (effectiveGroup == entry.key) groupFocusRequester else null,
                                onFocused = {
                                    if (focusReady && effectiveGroup != entry.key) {
                                        onSelectGroup(entry.key)
                                    }
                                },
                                onClick = {
                                    onSelectGroup(entry.key)
                                    val nextList = channels.filter { it.group.ifBlank { "" } == entry.key }
                                    if (nextList.isNotEmpty()) {
                                        val nextTarget = nextList.firstOrNull { it.url == focusedChannelUrl }
                                            ?: nextList.firstOrNull { it.url == activeChannel?.url }
                                            ?: nextList.firstOrNull()
                                        focusChannels(nextList, nextTarget)
                                    }
                                },
                            )
                        }
                    }

                    Spacer(Modifier.width(COL_GAP_DP.dp))
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    AnimatedVisibility(
                        visible = hasFilterBar,
                        enter = fadeIn(AppMotion.fastTween()),
                        exit = fadeOut(AppMotion.fastTween()),
                    ) {
                        SmartFilterBar(
                            options = filterOptions,
                            selectedId = effectiveFilterId,
                            listState = filterListState,
                            activeFocusRequester = filterFocusRequester,
                            onFocusStateChanged = { filterBarFocused = it },
                            onChipFocused = { focusedFilterIndex = it },
                            onSelect = onSelectFilterChip,
                            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                        )
                    }

                    LazyColumn(
                        state = channelListState,
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .onFocusChanged { channelsFocused = it.hasFocus },
                    ) {
                        if (selectedSection == BrowseSection.SEARCH) {
                            item(key = "__search_input__") {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp)
                                        .focusRequester(searchFocusRequester)
                                        .onFocusChanged { searchInputFocused = it.isFocused },
                                    placeholder = {
                                        Text(stringResource(R.string.search_hint), color = AppColors.TextMuted, fontSize = 14.sp)
                                    },
                                    textStyle = TextStyle(color = AppColors.TextPrimary, fontSize = 15.sp),
                                    singleLine = true,
                                    shape = FocusShape,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = AppColors.Accent,
                                        unfocusedBorderColor = AppColors.BorderSubtle,
                                        focusedContainerColor = AppColors.SurfaceElevated,
                                        unfocusedContainerColor = AppColors.Surface,
                                        cursorColor = AppColors.Accent,
                                    ),
                                )
                            }
                        }

                        if (displayList.isEmpty()) {
                            item(key = "__empty__") {
                                EmptySectionCard(selectedSection)
                            }
                        } else {
                            itemsIndexed(displayList, key = { _, ch -> ch.stableKey }) { idx, channel ->
                                val isTarget = focusTargetChannel?.stableKey == channel.stableKey
                                EpgChannelRow(
                                    channel = channel,
                                    isPlaying = activeChannel?.url == channel.url,
                                    isFavorite = favorites.contains(channel.url),
                                    epg = epg,
                                    viewStartMs = viewStartMs,
                                    clockMs = clockMs,
                                    noEpgText = noEpgText,
                                    focusRequester = if (isTarget) channelFocusRequester else null,
                                    onFocused = {
                                        focusedChannelIndex = idx
                                        previewFocusJob?.cancel()
                                        previewFocusJob = scope.launch {
                                            delay(85)
                                            onFocusChannel(channel)
                                        }
                                    },
                                    onClick = { onPlay(channel, displayList) },
                                    onLongClick = { vm.toggleFavorite(channel) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Compact horizontal glass pill filter strip shown only for large channel groups. */
@Composable
private fun SmartFilterBar(
    options: List<ChannelFilterOption>,
    selectedId: String,
    listState: LazyListState,
    activeFocusRequester: FocusRequester,
    onFocusStateChanged: (Boolean) -> Unit,
    onChipFocused: (Int) -> Unit,
    onSelect: (ChannelFilterOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(30.dp),
    ) {
        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(start = 2.dp, end = 28.dp),
            modifier = Modifier
                .fillMaxSize()
                .onFocusChanged { onFocusStateChanged(it.hasFocus) },
        ) {
            itemsIndexed(options, key = { _, opt -> opt.id }) { idx, option ->
                val selected = option.id == selectedId
                val label = option.labelRes?.let { stringResource(it) } ?: option.rawLabel.orEmpty()
                FilterChipPill(
                    label = label,
                    count = option.count,
                    selected = selected,
                    focusRequester = if (selected) activeFocusRequester else null,
                    onFocused = { onChipFocused(idx) },
                    onClick = { onSelect(option) },
                )
            }
        }
        // 右侧柔和渐隐遮罩，消除最右侧胶囊生硬截断感
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(34.dp)
                .fillMaxHeight()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, AppColors.ListPanelBg)
                    )
                ),
        )
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    count: Int,
    selected: Boolean,
    focusRequester: FocusRequester?,
    onFocused: () -> Unit,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = AppMotion.FloatSpring,
        label = "chipScale",
    )
    val bg by animateColorAsState(
        targetValue = when {
            focused -> AppColors.FocusPill
            selected -> AppColors.AccentSurface
            else -> AppColors.Surface.copy(alpha = 0.72f)
        },
        animationSpec = AppMotion.fastTween(),
        label = "chipBg",
    )
    val fg by animateColorAsState(
        targetValue = when {
            focused -> AppColors.FocusText
            selected -> AppColors.AccentBright
            else -> AppColors.TextSecondary
        },
        animationSpec = AppMotion.fastTween(),
        label = "chipFg",
    )
    val borderColor = when {
        focused -> Color.White
        selected -> AppColors.Accent.copy(alpha = 0.5f)
        else -> AppColors.Divider
    }

    Row(
        modifier = Modifier
            .height(28.dp)
            .scale(scale)
            .clip(PillShape)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .background(bg)
            .border(1.dp, borderColor, PillShape)
            .tvClickable(onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = if (focused || selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
        Text(
            text = "$count",
            color = if (focused) AppColors.FocusText.copy(alpha = 0.65f) else AppColors.TextMuted,
            fontSize = 10.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun EmptySectionCard(section: BrowseSection) {
    val emptyText = when (section) {
        BrowseSection.FAVORITES -> stringResource(R.string.no_favorites)
        BrowseSection.RECENT -> stringResource(R.string.no_recent)
        else -> stringResource(R.string.no_channels)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 44.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = emptyText,
            color = AppColors.TextSecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
    }
}

/** Clean Apple TV channel row used when EPG timeline is turned off. */
@Composable
private fun CleanChannelRow(
    channel: Channel,
    showGroupTag: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    focusRequester: FocusRequester?,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    // TiviMate 手感：颜色 0ms 即时切换（零双光标拖影）+ 90ms 轻弹 GPU 微抬升
    val focusScale by animateFloatAsState(
        targetValue = if (focused) 1.012f else 1f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 90, easing = AppMotion.EaseOut),
        label = "tmRowScale",
    )
    val rowBg = when {
        focused -> AppColors.FocusPill
        isPlaying -> AppColors.AccentDim.copy(alpha = 0.85f)
        else -> AppColors.Surface.copy(alpha = 0.62f)
    }
    val titleColor = when {
        focused -> AppColors.FocusText
        isPlaying -> AppColors.AccentBright
        else -> AppColors.TextPrimary
    }
    val numColor = when {
        focused -> AppColors.FocusText.copy(alpha = 0.65f)
        isPlaying -> AppColors.AccentBright
        else -> AppColors.TextMuted
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .graphicsLayer {
                scaleX = focusScale
                scaleY = focusScale
            }
            .then(
                if (focused) Modifier.shadow(elevation = 8.dp, shape = FocusShape, ambientColor = Color.Black, spotColor = Color.Black)
                else Modifier
            )
            .clip(FocusShape)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { state ->
                focused = state.isFocused
                if (state.isFocused) onFocused()
            }
            .background(rowBg)
            .tvClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${channel.number}",
            color = numColor,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(30.dp),
            maxLines = 1,
        )
        ChannelLogo(
            logoUrl = channel.logo,
            channelName = channel.name,
            width = 36.dp,
            height = 21.dp,
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = channel.name,
            color = titleColor,
            fontSize = 13.5.sp,
            fontWeight = if (focused || isPlaying) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (showGroupTag && channel.group.isNotBlank()) {
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(
                        if (focused) AppColors.FocusText.copy(alpha = 0.1f)
                        else AppColors.SurfaceElevated
                    )
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    text = channel.group,
                    color = if (focused) AppColors.FocusText.copy(alpha = 0.72f) else AppColors.TextMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                )
            }
        }
        if (isFavorite) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = "★",
                color = if (focused) Color(0xFFB8860B) else AppColors.Favorite,
                fontSize = 13.sp,
            )
        }
        if (isPlaying) {
            Spacer(Modifier.width(7.dp))
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(AppColors.LiveRed)
            )
        }
    }
}

/**
 * Floating left icon rail with silky spring width expansion & smooth label fade-in.
 */
@Composable
fun BrowseNavRail(
    selectedSection: BrowseSection,
    favoritesCount: Int,
    recentCount: Int,
    sleepRemainingMinutes: Int,
    railFocusSignal: Int,
    onSelectSection: (BrowseSection, enterContent: Boolean) -> Unit,
    onOpenMultiView: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenSettings: () -> Unit,
    onExitRight: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var railFocused by remember { mutableStateOf(false) }
    var focusedIdx by remember { mutableIntStateOf(1) }
    val requesters = remember { List(9) { FocusRequester() } }

    fun sectionToIndex(sec: BrowseSection): Int = when (sec) {
        BrowseSection.SEARCH -> 0
        BrowseSection.GROUPS -> 1
        BrowseSection.GUIDE -> 2
        BrowseSection.ALL -> 4
        BrowseSection.FAVORITES -> 5
        BrowseSection.RECENT -> 6
    }

    LaunchedEffect(railFocusSignal) {
        if (railFocusSignal > 0) {
            val idx = sectionToIndex(selectedSection)
            focusedIdx = idx
            withFrameNanos { }
            runCatching { requesters[idx].requestFocus() }
        }
    }

    val railWidth by animateDpAsState(
        targetValue = if (railFocused) RAIL_EXPANDED_DP.dp else RAIL_COLLAPSED_DP.dp,
        animationSpec = AppMotion.RailSpring,
        label = "railWidth",
    )
    val labelAlpha by animateFloatAsState(
        targetValue = if (railFocused) 1f else 0f,
        animationSpec = AppMotion.fastTween(),
        label = "railLabelAlpha",
    )

    BackHandler(enabled = railFocused) {
        onExitRight()
    }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = railFocused,
            enter = fadeIn(AppMotion.medTween()),
            exit = fadeOut(AppMotion.fastTween()),
        ) {
            Box(Modifier.fillMaxSize().background(Color(0x73000000)))
        }

        Column(
            modifier = Modifier
                .width(railWidth)
                .fillMaxHeight()
                .background(if (railFocused) AppColors.RailBg else AppColors.BgTop)
                .border(
                    width = 1.dp,
                    color = if (railFocused) AppColors.BorderSubtle else AppColors.Divider,
                )
                .onFocusChanged { railFocused = it.hasFocus }
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.nativeKeyEvent.keyCode) {
                        AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                            val next = (focusedIdx + 1).coerceAtMost(8)
                            if (next != focusedIdx) {
                                runCatching { requesters[next].requestFocus() }
                            }
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                            val prev = (focusedIdx - 1).coerceAtLeast(0)
                            if (prev != focusedIdx) {
                                runCatching { requesters[prev].requestFocus() }
                            }
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                            onExitRight()
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT -> true
                        else -> false
                    }
                }
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = if (railFocused) Alignment.Start else Alignment.CenterHorizontally,
        ) {
            // Standalone H-mark when collapsed; full HLINE LIVE wordmark when expanded
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .padding(horizontal = if (railFocused) 10.dp else 0.dp),
                contentAlignment = if (railFocused) Alignment.CenterStart else Alignment.Center,
            ) {
                if (railFocused) {
                    Image(
                        painter = painterResource(R.drawable.ic_hline_live_logo),
                        contentDescription = "HLINE LIVE",
                        modifier = Modifier.height(32.dp).alpha(labelAlpha),
                        contentScale = ContentScale.Fit,
                    )
                } else {
                    Image(
                        painter = painterResource(R.drawable.ic_hline_h_mark),
                        contentDescription = "HLINE LIVE",
                        modifier = Modifier.height(26.dp),
                        contentScale = ContentScale.Fit,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            RailNavItem(
                label = stringResource(R.string.rail_search),
                iconRes = R.drawable.ic_rail_search,
                selected = selectedSection == BrowseSection.SEARCH,
                expanded = railFocused,
                labelAlpha = labelAlpha,
                badgeCount = -1,
                focusRequester = requesters[0],
                upFocus = requesters[0],
                downFocus = requesters[1],
                onFocused = {
                    focusedIdx = 0
                    if (railFocused && selectedSection != BrowseSection.SEARCH) {
                        onSelectSection(BrowseSection.SEARCH, false)
                    }
                },
                onClick = { onSelectSection(BrowseSection.SEARCH, true) },
            )
            Spacer(Modifier.height(5.dp))
            RailNavItem(
                label = stringResource(R.string.rail_groups),
                iconRes = R.drawable.ic_rail_tv,
                selected = selectedSection == BrowseSection.GROUPS,
                expanded = railFocused,
                labelAlpha = labelAlpha,
                badgeCount = -1,
                focusRequester = requesters[1],
                upFocus = requesters[0],
                downFocus = requesters[2],
                onFocused = {
                    focusedIdx = 1
                    if (railFocused && selectedSection != BrowseSection.GROUPS) {
                        onSelectSection(BrowseSection.GROUPS, false)
                    }
                },
                onClick = { onSelectSection(BrowseSection.GROUPS, true) },
            )
            Spacer(Modifier.height(3.dp))
            RailNavItem(
                label = stringResource(R.string.rail_guide),
                iconRes = R.drawable.ic_rail_guide,
                selected = selectedSection == BrowseSection.GUIDE,
                expanded = railFocused,
                labelAlpha = labelAlpha,
                badgeCount = -1,
                focusRequester = requesters[2],
                upFocus = requesters[1],
                downFocus = requesters[3],
                onFocused = {
                    focusedIdx = 2
                    if (railFocused && selectedSection != BrowseSection.GUIDE) {
                        onSelectSection(BrowseSection.GUIDE, false)
                    }
                },
                onClick = { onSelectSection(BrowseSection.GUIDE, true) },
            )
            Spacer(Modifier.height(3.dp))
            RailNavItem(
                label = stringResource(R.string.rail_multiview),
                iconRes = R.drawable.ic_rail_multiview,
                selected = false,
                expanded = railFocused,
                labelAlpha = labelAlpha,
                badgeCount = -1,
                focusRequester = requesters[3],
                upFocus = requesters[2],
                downFocus = requesters[4],
                onFocused = { focusedIdx = 3 },
                onClick = onOpenMultiView,
            )
            Spacer(Modifier.height(3.dp))
            RailNavItem(
                label = stringResource(R.string.rail_all),
                iconRes = R.drawable.ic_rail_all,
                selected = selectedSection == BrowseSection.ALL,
                expanded = railFocused,
                labelAlpha = labelAlpha,
                badgeCount = -1,
                focusRequester = requesters[4],
                upFocus = requesters[3],
                downFocus = requesters[5],
                onFocused = {
                    focusedIdx = 4
                    if (railFocused && selectedSection != BrowseSection.ALL) {
                        onSelectSection(BrowseSection.ALL, false)
                    }
                },
                onClick = { onSelectSection(BrowseSection.ALL, true) },
            )
            Spacer(Modifier.height(3.dp))
            RailNavItem(
                label = stringResource(R.string.rail_fav),
                iconRes = R.drawable.ic_rail_fav,
                selected = selectedSection == BrowseSection.FAVORITES,
                expanded = railFocused,
                labelAlpha = labelAlpha,
                badgeCount = favoritesCount,
                focusRequester = requesters[5],
                upFocus = requesters[4],
                downFocus = requesters[6],
                onFocused = {
                    focusedIdx = 5
                    if (railFocused && selectedSection != BrowseSection.FAVORITES) {
                        onSelectSection(BrowseSection.FAVORITES, false)
                    }
                },
                onClick = { onSelectSection(BrowseSection.FAVORITES, true) },
            )
            Spacer(Modifier.height(3.dp))
            RailNavItem(
                label = stringResource(R.string.rail_recent),
                iconRes = R.drawable.ic_rail_recent,
                selected = selectedSection == BrowseSection.RECENT,
                expanded = railFocused,
                labelAlpha = labelAlpha,
                badgeCount = recentCount,
                focusRequester = requesters[6],
                upFocus = requesters[5],
                downFocus = requesters[7],
                onFocused = {
                    focusedIdx = 6
                    if (railFocused && selectedSection != BrowseSection.RECENT) {
                        onSelectSection(BrowseSection.RECENT, false)
                    }
                },
                onClick = { onSelectSection(BrowseSection.RECENT, true) },
            )

            Spacer(Modifier.weight(1f))

            RailNavItem(
                label = stringResource(R.string.rail_sleep),
                iconRes = R.drawable.ic_rail_sleep,
                selected = sleepRemainingMinutes > 0,
                expanded = railFocused,
                labelAlpha = labelAlpha,
                badgeCount = if (sleepRemainingMinutes > 0) sleepRemainingMinutes else -1,
                focusRequester = requesters[7],
                upFocus = requesters[6],
                downFocus = requesters[8],
                onFocused = { focusedIdx = 7 },
                onClick = onOpenSleepTimer,
            )
            Spacer(Modifier.height(3.dp))
            RailNavItem(
                label = stringResource(R.string.rail_settings),
                iconRes = R.drawable.ic_rail_settings,
                selected = false,
                expanded = railFocused,
                labelAlpha = labelAlpha,
                badgeCount = -1,
                focusRequester = requesters[8],
                upFocus = requesters[7],
                downFocus = requesters[8],
                onFocused = { focusedIdx = 8 },
                onClick = onOpenSettings,
            )
        }
    }
}

@Composable
private fun RailNavItem(
    label: String,
    iconRes: Int,
    selected: Boolean,
    expanded: Boolean,
    labelAlpha: Float,
    badgeCount: Int,
    focusRequester: FocusRequester,
    upFocus: FocusRequester,
    downFocus: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val bgColor by animateColorAsState(
        targetValue = when {
            focused -> AppColors.FocusPill
            selected -> AppColors.SurfaceElevated
            else -> Color.Transparent
        },
        animationSpec = AppMotion.fastTween(),
        label = "railItemBg",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            focused -> AppColors.FocusText
            selected -> AppColors.AccentBright
            else -> AppColors.TextSecondary
        },
        animationSpec = AppMotion.fastTween(),
        label = "railItemTint",
    )
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.03f else 1f,
        animationSpec = AppMotion.FloatSpring,
        label = "railItemScale",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .scale(scale)
            .clip(FocusShape)
            .focusRequester(focusRequester)
            .focusProperties {
                up = upFocus
                down = downFocus
            }
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .background(bgColor)
            .tvClickable(onClick = onClick)
            .padding(horizontal = if (expanded) 11.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center,
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = label,
            colorFilter = ColorFilter.tint(contentColor),
            modifier = Modifier.size(18.dp),
        )
        if (expanded) {
            Spacer(Modifier.width(11.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = 13.sp,
                fontWeight = if (focused || selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).alpha(labelAlpha),
            )
            if (badgeCount > 0) {
                Text(
                    text = "$badgeCount",
                    color = if (focused) AppColors.FocusText.copy(alpha = 0.65f) else AppColors.TextMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.alpha(labelAlpha),
                )
            }
        }
    }
}

@Composable
internal fun CategoryRowItem(
    title: String,
    count: Int,
    selected: Boolean,
    focusRequester: FocusRequester?,
    onFocused: () -> Unit,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val bgColor by animateColorAsState(
        targetValue = when {
            focused -> AppColors.FocusPill
            selected -> AppColors.SurfaceElevated
            else -> Color.Transparent
        },
        animationSpec = AppMotion.fastTween(),
        label = "catBg",
    )
    val textColor by animateColorAsState(
        targetValue = when {
            focused -> AppColors.FocusText
            selected -> AppColors.TextPrimary
            else -> AppColors.TextSecondary
        },
        animationSpec = AppMotion.fastTween(),
        label = "catText",
    )
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.02f else 1f,
        animationSpec = AppMotion.FloatSpring,
        label = "catScale",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .scale(scale)
            .clip(FocusShape)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { state ->
                focused = state.isFocused
                if (state.isFocused) onFocused()
            }
            .background(bgColor)
            .tvClickable(onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected && !focused) {
            Box(
                Modifier
                    .width(3.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(AppColors.Accent)
            )
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = title,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = if (focused || selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (count >= 0) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = "$count",
                color = if (focused) AppColors.FocusText.copy(alpha = 0.7f) else AppColors.TextMuted,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun EpgChannelRow(
    channel: Channel,
    isPlaying: Boolean,
    isFavorite: Boolean,
    epg: EpgData?,
    viewStartMs: Long,
    clockMs: Long,
    noEpgText: String,
    focusRequester: FocusRequester?,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val viewEndMs = viewStartMs + EPG_WINDOW_MIN * 60_000L

    val programmes = remember(epg, channel, viewStartMs) {
        epg?.forWindow(channel, viewStartMs, viewEndMs).orEmpty()
    }

    val rowBg by animateColorAsState(
        targetValue = when {
            focused -> AppColors.SurfaceHigh
            isPlaying -> AppColors.AccentDim.copy(alpha = 0.7f)
            else -> AppColors.Surface.copy(alpha = 0.55f)
        },
        animationSpec = AppMotion.fastTween(),
        label = "rowBg",
    )
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.008f else 1f,
        animationSpec = AppMotion.FloatSpring,
        label = "rowScale",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .scale(scale)
            .clip(FocusShape)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { state ->
                focused = state.isFocused
                if (state.isFocused) onFocused()
            }
            .background(rowBg)
            .then(
                if (focused) Modifier.border(1.5.dp, AppColors.BorderFocus, FocusShape)
                else Modifier
            )
            .tvClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = ROW_H_PAD_DP.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.width(CHANNEL_COL_EPG_DP.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${channel.number}",
                color = if (focused || isPlaying) AppColors.AccentBright else AppColors.TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.width(34.dp),
                maxLines = 1,
            )
            ChannelLogo(
                logoUrl = channel.logo,
                channelName = channel.name,
                width = 38.dp,
                height = 24.dp,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = channel.name,
                color = if (isPlaying) AppColors.AccentBright else AppColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = if (focused || isPlaying) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (isFavorite) {
                Spacer(Modifier.width(4.dp))
                Text("★", color = AppColors.Favorite, fontSize = 12.sp)
            }
            if (isPlaying) {
                Spacer(Modifier.width(5.dp))
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(AppColors.LiveRed)
                )
            }
        }

        Spacer(Modifier.width(EPG_GAP_DP.dp))

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clipToBounds(),
        ) {
            val dpPerMin = maxWidth / EPG_WINDOW_MIN.toFloat()

            if (programmes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(EpgRowShape)
                        .background(if (focused) AppColors.CellFocused.copy(alpha = 0.55f) else AppColors.EpgBar.copy(alpha = 0.65f))
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = noEpgText,
                        color = AppColors.TextMuted.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            } else {
                programmes.forEach { p ->
                    val start = maxOf(p.startMs, viewStartMs)
                    val end = minOf(p.endMs, viewEndMs)
                    if (end <= start) return@forEach
                    val offsetDp = dpPerMin * ((start - viewStartMs) / 60_000f)
                    val widthDp = (dpPerMin * ((end - start) / 60_000f) - 3.dp).coerceAtLeast(10.dp)
                    val isNow = p.startMs <= clockMs && clockMs < p.endMs
                    val cellBg = when {
                        focused && isNow -> AppColors.CellFocused
                        isNow -> AppColors.EpgBarNow
                        else -> AppColors.EpgBar
                    }
                    Box(
                        modifier = Modifier
                            .offset(x = offsetDp)
                            .width(widthDp)
                            .fillMaxHeight()
                            .clip(EpgRowShape)
                            .background(cellBg)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = p.title,
                                color = if (isNow || focused) AppColors.TextPrimary else AppColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (isNow) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (isNow) {
                                val prog = if (p.endMs > p.startMs) {
                                    ((clockMs - p.startMs).toFloat() / (p.endMs - p.startMs)).coerceIn(0f, 1f)
                                } else 0f
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(2.5.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(AppColors.Bg.copy(alpha = 0.55f))
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth(prog)
                                            .fillMaxHeight()
                                            .background(AppColors.EpgProgress)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (clockMs in viewStartMs..viewEndMs) {
                val lineX = dpPerMin * ((clockMs - viewStartMs) / 60_000f)
                Box(
                    Modifier
                        .offset(x = lineX)
                        .width(1.5.dp)
                        .fillMaxHeight()
                        .background(AppColors.NowLine)
                )
            }
        }
    }
}
