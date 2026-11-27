package com.hlinetv.iptv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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

private const val CAT_ALL = "__all__"
private const val CAT_FAVORITES = "__fav__"
private const val CAT_RECENT = "__recent__"
private const val CAT_SEARCH = "__search__"

@Composable
fun MainScreen(vm: AppViewModel, onPlay: (Channel) -> Unit, onOpenSettings: () -> Unit) {
    val channels by vm.channels.collectAsState()
    val epg by vm.epg.collectAsState()
    val favorites by vm.favorites.collectAsState()

    var selectedCategory by remember { mutableStateOf(CAT_ALL) }
    var focusedChannel by remember { mutableStateOf<Channel?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    val channelFocus = remember { FocusRequester() }

    val groups = remember(channels) {
        channels.map { it.group.ifBlank { "" } }.distinctBy { it }.sortedBy { it }
    }

    val displayList = remember(channels, selectedCategory, favorites, searchQuery) {
        when (selectedCategory) {
            CAT_ALL -> channels
            CAT_FAVORITES -> channels.filter { favorites.contains(it.url) }
            CAT_RECENT -> channels.filter { c ->
                vm.recentUrls.value.contains(c.url)
            }
            CAT_SEARCH -> if (searchQuery.isBlank()) emptyList() else channels.filter {
                it.name.contains(searchQuery.trim(), ignoreCase = true)
            }
            else -> channels.filter { (it.group.ifBlank { "" }) == selectedCategory }
        }
    }

    // Focus the first channel row once the list has loaded.
    LaunchedEffect(displayList.isNotEmpty()) {
        if (displayList.isNotEmpty()) {
            channelFocus.requestFocus()
        }
    }

    LaunchedEffect(channels) {
        if (channels.isNotEmpty() && focusedChannel == null) {
            focusedChannel = displayList.firstOrNull()
        }
    }

    val nowMs = remember { System.currentTimeMillis() }

    Row(modifier = Modifier.fillMaxSize().background(AppColors.Bg)) {

        // ---- Left: categories ----
        Column(
            modifier = Modifier
                .width(250.dp)
                .fillMaxHeight()
                .background(AppColors.Surface)
                .padding(vertical = 8.dp),
        ) {
            Text(
                "HLine IPTV",
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                color = AppColors.Accent,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            CategoryItem(
                title = stringResource(R.string.all),
                selected = selectedCategory == CAT_ALL,
                onClick = { selectedCategory = CAT_ALL },
            )
            CategoryItem(
                title = stringResource(R.string.favorites),
                selected = selectedCategory == CAT_FAVORITES,
                onClick = { selectedCategory = CAT_FAVORITES },
            )
            CategoryItem(
                title = stringResource(R.string.recent),
                selected = selectedCategory == CAT_RECENT,
                onClick = { selectedCategory = CAT_RECENT },
            )
            CategoryItem(
                title = stringResource(R.string.search),
                selected = selectedCategory == CAT_SEARCH,
                onClick = { selectedCategory = CAT_SEARCH },
            )
            Spacer(Modifier.height(8.dp))
            groups.forEach { g ->
                CategoryItem(
                    title = g.ifBlank { stringResource(R.string.other_group) },
                    selected = selectedCategory == g,
                    onClick = { selectedCategory = g },
                )
            }
            Spacer(Modifier.weight(1f))
            CategoryItem(
                title = stringResource(R.string.settings),
                selected = false,
                onClick = onOpenSettings,
            )
        }

        // ---- Middle: channels ----
        Column(
            modifier = Modifier
                .width(520.dp)
                .fillMaxHeight()
                .padding(8.dp),
        ) {
            if (selectedCategory == CAT_SEARCH) {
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
                            nowMs = nowMs,
                            isFirst = channel.url == displayList.firstOrNull()?.url,
                            focusRequester = channelFocus,
                            onFocus = { focusedChannel = channel },
                            onClick = { onPlay(channel) },
                            onToggleFavorite = { vm.toggleFavorite(channel) },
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
private fun CategoryItem(title: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .clip(FocusShape)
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
    nowMs: Long,
    isFirst: Boolean,
    focusRequester: FocusRequester,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .clip(FocusShape)
            .then(if (isFirst) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { state ->
                focused = state.isFocused
                if (state.isFocused) onFocus()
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
            val now = epg?.nowNext(channel, nowMs)?.first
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
