package com.hlinetv.iptv.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.ui.composed
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlinetv.iptv.AppViewModel
import com.hlinetv.iptv.R
import com.hlinetv.iptv.ui.components.QrPanel
import com.hlinetv.iptv.ui.theme.AppColors
import com.hlinetv.iptv.ui.theme.FocusShape

@Composable
fun SettingsScreen(vm: AppViewModel, qrUrl: String?, onBack: () -> Unit) {
    val sources by vm.sources.collectAsState()
    val epgUrl by vm.epgUrl.collectAsState()
    val autoplay by vm.autoplayLast.collectAsState()
    val refreshing by vm.refreshing.collectAsState()

    var showQr by remember { mutableStateOf(false) }
    var editingEpg by remember { mutableStateOf(false) }
    var epgInput by remember { mutableStateOf(epgUrl) }
    val focusRequester = remember { FocusRequester() }
    val settingsFocus = remember { FocusRequester() }

    // Take focus so remote keys are handled here, not by the main screen below.
    LaunchedEffect(Unit) { settingsFocus.requestFocus() }

    BackHandler(onBack = onBack)

    Box(
        Modifier
            .fillMaxSize()
            .focusRequester(settingsFocus)
            .focusable()
            .background(AppColors.Bg)
    ) {
        if (showQr) {
            BackHandler(onBack = { showQr = false })
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                QrPanel(
                    url = qrUrl,
                    hint = stringResource(R.string.scan_hint) + "\n" + stringResource(R.string.qr_server_hint),
                    modifier = Modifier.width(420.dp),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(40.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        stringResource(R.string.settings),
                        color = AppColors.TextPrimary,
                        fontSize = 30.sp,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                }

                item {
                    SectionTitle(stringResource(R.string.scan_qr))
                    SettingsRow(stringResource(R.string.scan_qr), stringResource(R.string.qr_server_hint)) {
                        showQr = true
                    }
                }

                item {
                    SectionTitle(stringResource(R.string.sources))
                }
                items(sources, key = { it.id }) { src ->
                    SettingsRow(
                        title = src.name,
                        subtitle = src.url,
                        onClick = { vm.removeSource(src.id) },
                        trailing = {
                            Text(
                                stringResource(R.string.remove),
                                color = AppColors.Accent,
                                fontSize = 15.sp,
                            )
                        },
                    )
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
                        Button(
                            onClick = { vm.refreshAll() },
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.AccentDim),
                            shape = FocusShape,
                        ) {
                            Text(
                                if (refreshing) stringResource(R.string.loading)
                                else stringResource(R.string.refresh),
                                fontSize = 15.sp,
                            )
                        }
                    }
                }

                item {
                    SectionTitle(stringResource(R.string.epg_url))
                    SettingsRow(
                        title = if (epgUrl.isBlank()) stringResource(R.string.epg_url) else epgUrl,
                        subtitle = null,
                    ) {
                        epgInput = epgUrl
                        editingEpg = true
                    }
                }

                item {
                    SettingsRow(
                        title = stringResource(R.string.autoplay_last),
                        subtitle = null,
                        onClick = { vm.setAutoplayLast(!autoplay) },
                        trailing = {
                            Switch(
                                checked = autoplay,
                                onCheckedChange = { vm.setAutoplayLast(it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = AppColors.Accent),
                            )
                        },
                    )
                }
            }
        }

        if (editingEpg) {
            Box(
                Modifier.fillMaxSize().background(AppColors.Bg.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(AppColors.Surface).padding(32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(stringResource(R.string.epg_url), color = AppColors.TextPrimary, fontSize = 20.sp)
                    OutlinedTextField(
                        value = epgInput,
                        onValueChange = { epgInput = it },
                        modifier = Modifier.width(560.dp).focusRequester(focusRequester),
                        textStyle = TextStyle(color = AppColors.TextPrimary, fontSize = 15.sp),
                        singleLine = true,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = {
                                editingEpg = false
                                vm.setEpgUrl(epgInput.trim())
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Accent),
                            shape = FocusShape,
                        ) { Text(stringResource(R.string.confirm)) }
                        Button(
                            onClick = { editingEpg = false },
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.AccentDim),
                            shape = FocusShape,
                        ) { Text(stringResource(R.string.cancel)) }
                    }
                }
            }
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        color = AppColors.TextSecondary,
        fontSize = 15.sp,
        modifier = Modifier.padding(top = 20.dp, bottom = 6.dp, start = 4.dp),
    )
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String?,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FocusShape)
            .background(AppColors.Surface)
            .clickableNoRipple(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = AppColors.TextPrimary,
                fontSize = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            subtitle?.let {
                Text(
                    it,
                    color = AppColors.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = composed {
    clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick,
    )
}
