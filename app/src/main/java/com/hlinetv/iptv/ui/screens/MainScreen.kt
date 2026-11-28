package com.hlinetv.iptv.ui.screens

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.hlinetv.iptv.AppViewModel
import com.hlinetv.iptv.R
import com.hlinetv.iptv.data.Channel
import com.hlinetv.iptv.ui.theme.AppColors
import com.hlinetv.iptv.ui.theme.FocusShape

internal const val CATEGORY_ALL = "__all__"
private const val CATEGORY_FAVORITES = "__fav__"
private const val CATEGORY_RECENT = "__recent__"
private const val CATEGORY_SEARCH = "__search__"

@Composable
fun MainScreen(
    vm: AppViewModel,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    didInitialFocus: Boolean,
    onInitialFocusDone: () -> Unit,
    restoreFocusUrl: String?,
    onPlay: (Channel) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val channels by vm.channels.collectAsState()
    val epg by vm.epg.collectAsState()
    val favorites by vm.favorites.collectAsState()

    var focusedChannel by remember { mutableStateOf<Channel?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    val initialFocusRequester = remember { FocusRequester() }
    val restoreFocusRequester = remember { FocusRequester() }
    val categoryFocusRequester = remember { FocusRequester() }

    val groups = remember(channels) {
        channels.map { it.group.ifBlank { "" } }.distinctBy { it }.sortedBy { it }
    }

    val displayList = remember(channels, selectedCategory, favorites, searchQuery) {
        when (selectedCategory) {
            CATEGORY_ALL -> channels
            CATEGORY_FAVORITES -> channels.filter { favorites.contains(it.url) }
            CATEGORY_RECENT -> channels.filter { c -> vm.recentUrls.value.contains(c.url) }
            CATEGORY_SEARCH -> if (searchQuery.isBlank()) emptyList() else channels.filter {
                it.name.contains(searchQuery.trim(), ignoreCase = true)
            }
            else -> channels.filter { (it.group.ifBlank { "" }) == selectedCategory }
        }
    }

    // Auto-focus the first channel row exactly once, when the list first loads.
    // Never re-trigger on category changes (that used to steal focus).
    LaunchedEffect(channels.isNotEmpty(), didInitialFocus) {
        if (channels.isNotEmpty() && !didInitialFocus) {
            initialFocusRequester.requestFocus()
            onInitialFocusDone()
        }
    }

    // Returning from the player / settings: put focus back on the channel
    // the user was on, in the group they were in. The requester stays attached
    // to that row (detaching it would drop focus); it simply moves to the next
    // restore target later.
    LaunchedEffect(restoreFocusUrl) {
        if (restoreFocusUrl != null) {
            withFrameNanos { }
            withFrameNanos { }
            try {
                restoreFocusRequester.requestFocus()
            } catch (_: IllegalStateException) {
                // Target row not composed (should not happen); keep current focus.
            }
        }
    }

    LaunchedEffect(channels) {
        if (focusedChannel == null) focusedChannel = displayList.firstOrNull()
    }

    val firstChannel = displayList.firstOrNull()

    Row(modifier = Modifier.fillMaxSize().background(AppColors.Bg)) {

        // ---- Left: categories (scrollable — playlists can have many groups) ----
        LazyColumn(
            modifier = Modifier
                .width(250.dp)
                .fillMaxHeight()
                .background(AppColors.Surface)
                .padding(vertical = 8.dp),
        ) {
            item(key = "header") {
                Text(
                    "HLINE LIVE",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    color = AppColors.Accent,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            item(key = "all") {
                CategoryItem(
                    title = stringResource(R.string.all),
                    selected = selectedCategory == CATEGORY_ALL,
                    onClick = { onSelectCategory(CATEGORY_ALL) },
                    focusRequester = if (selectedCategory == CATEGORY_ALL) categoryFocusRequester else null,
                )
            }
            item(key = "fav") {
                CategoryItem(
                    title = stringResource(R.string.favorites),
                    selected = selectedCategory == CATEGORY_FAVORITES,
                    onClick = { onSelectCategory(CATEGORY_FAVORITES) },
                    focusRequester = if (selectedCategory == CATEGORY_FAVORITES) categoryFocusRequester else null,
                )
            }
            item(key = "recent") {
                CategoryItem(
                    title = stringResource(R.string.recent),
                    selected = selectedCategory == CATEGORY_RECENT,
                    onClick = { onSelectCategory(CATEGORY_RECENT) },
                    focusRequester = if (selectedCategory == CATEGORY_RECENT) categoryFocusRequester else null,
                )
            }
            item(key = "search") {
                CategoryItem(
                    title = stringResource(R.string.search),
                    selected = selectedCategory == CATEGORY_SEARCH,
                    onClick = { onSelectCategory(CATEGORY_SEARCH) },
                    focusRequester = if (selectedCategory == CATEGORY_SEARCH) categoryFocusRequester else null,
                )
            }
            itemsIndexed(groups, key = { _, g -> "g:$g" }) { _, g ->
                CategoryItem(
                    title = g.ifBlank { stringResource(R.string.other_group) },
                    selected = selectedCategory == g,
                    onClick = { onSelectCategory(g) },
                    focusRequester = if (selectedCategory == g) categoryFocusRequester else null,
                )
            }
            item(key = "settings") {
                Column {
                    Spacer(Modifier.height(12.dp))
                    CategoryItem(
                        title = stringResource(R.string.settings),
                        selected = false,
                        onClick = onOpenSettings,
                    )
                }
            }
        }

        // ---- Middle: channels ----
        Column(
            modifier = Modifier
                .width(520.dp)
                .fillMaxHeight()
                .padding(8.dp),
        ) {
            if (selectedCategory == CATEGORY_SEARCH) {
                var query by remember { mutableStateOf(searchQuery) }
                androidx.compose.material3.OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        searchQuery = it
                    },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    placeholder = { Text(stringResource(R.string.search_hint), color = AppColors.TextSecondary) },
                    singleLine = true,
                )
            }
            if (displayList.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.no_channels),
                        color = AppColors.TextSecondary,
                        fontSize = 18.sp,
                    )
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(displayList, key = { _, c -> "${c.sourceId}:${c.index}" }) { _, channel ->
                        ChannelRow(
                            channel = channel,
                            isFavorite = favorites.contains(channel.url),
                            epg = epg,
                            isFirst = channel == firstChannel,
                            initialFocusRequester = initialFocusRequester,
                            isRestoreTarget = channel.url == restoreFocusUrl,
                            restoreFocusRequester = restoreFocusRequester,
                            onFocus = { focusedChannel = channel },
                            onLeft = { runCatching { categoryFocusRequester.requestFocus() } },
                            onClick = { onPlay(channel) },
                        )
                    }
                }
            }
        }

        // ---- Right: preview ----
        val preview = focusedChannel
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(AppColors.Surface)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (preview == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.no_channels), color = AppColors.TextSecondary)
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(260.dp, 160.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppColors.SurfaceHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    if (preview.logo != null) {
                        AsyncImage(
                            model = preview.logo,
                            contentDescription = preview.name,
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            contentScale = ContentScale.Fit,
                        )
                    } else {
                        Text(preview.name.take(1), color = AppColors.Accent, fontSize = 64.sp)
                    }
                }
                Text(
                    "${preview.number}. ${preview.name}",
                    color = AppColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val nowNext = epg?.nowNext(preview, System.currentTimeMillis())
                EpgBlock(
                    label = stringResource(R.string.now),
                    programme = nowNext?.first,
                    nowMs = System.currentTimeMillis(),
                )
                EpgBlock(
                    label = stringResource(R.string.next),
                    programme = nowNext?.second,
                    nowMs = null,
                )
                if (favorites.contains(preview.url)) {
                    Text("★", color = AppColors.Favorite, fontSize = 26.sp)
                }
            }
        }
    }
}

@Composable
private fun CategoryItem(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .clip(FocusShape)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { state ->
                focused = state.isFocused
                // TiviMate-style: moving focus onto a category switches to it.
                if (state.isFocused) onClick()
            }
            .background(
                when {
                    focused -> AppColors.SurfaceHigh
                    selected -> AppColors.AccentDim
                    else -> Color.Transparent
                }
            )
            .then(if (focused) Modifier.border(2.dp, AppColors.Accent, FocusShape) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(title, color = AppColors.TextPrimary, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ChannelRow(
    channel: Channel,
    isFavorite: Boolean,
    epg: com.hlinetv.iptv.data.EpgData?,
    isFirst: Boolean,
    initialFocusRequester: FocusRequester,
    isRestoreTarget: Boolean,
    restoreFocusRequester: FocusRequester,
    onFocus: () -> Unit,
    onLeft: () -> Unit,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .clip(FocusShape)
            .then(if (isFirst) Modifier.focusRequester(initialFocusRequester) else Modifier)
            .then(if (isRestoreTarget) Modifier.focusRequester(restoreFocusRequester) else Modifier)
            .onFocusChanged { state ->
                focused = state.isFocused
                if (state.isFocused) onFocus()
            }
            .onPreviewKeyEvent { e ->
                // LEFT always returns to the category the user came from.
                // Must intercept on KeyDown: the default focus search happens
                // on KeyDown and would move focus to a neighbouring category.
                if (e.type == KeyEventType.KeyDown &&
                    e.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_LEFT
                ) {
                    onLeft()
                    true
                } else {
                    false
                }
            }
            .background(if (focused) AppColors.SurfaceHigh else Color.Transparent)
            .then(
                if (focused) Modifier.border(2.dp, AppColors.Accent, FocusShape) else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${channel.number}",
            color = AppColors.TextSecondary,
            fontSize = 14.sp,
            modifier = Modifier.width(44.dp),
        )
        if (channel.logo != null) {
            AsyncImage(
                model = channel.logo,
                contentDescription = null,
                modifier = Modifier.size(width = 56.dp, height = 28.dp),
                contentScale = ContentScale.Fit,
            )
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                channel.name,
                color = AppColors.TextPrimary,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val now = epg?.nowNext(channel, System.currentTimeMillis())?.first
            if (now != null) {
                Text(
                    now.title,
                    color = AppColors.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (isFavorite) {
            Text("★", color = AppColors.Favorite, fontSize = 15.sp)
            Spacer(Modifier.width(8.dp))
        }
    }
}

@Composable
private fun EpgBlock(label: String, programme: com.hlinetv.iptv.data.Programme?, nowMs: Long?) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        Text(label, color = AppColors.TextSecondary, fontSize = 14.sp)
        Text(
            programme?.title ?: stringResource(R.string.no_epg),
            color = AppColors.TextPrimary,
            fontSize = 17.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (programme != null && nowMs != null && programme.endMs > programme.startMs) {
            val progress = ((nowMs - programme.startMs).toFloat() / (programme.endMs - programme.startMs))
                .coerceIn(0f, 1f)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(AppColors.EpgBar)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(AppColors.EpgProgress)
                )
            }
            val fmt = remember { java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()) }
            Text(
                "${fmt.format(java.util.Date(programme.startMs))} - ${fmt.format(java.util.Date(programme.endMs))}",
                color = AppColors.TextSecondary,
                fontSize = 13.sp,
            )
        }
    }
}
