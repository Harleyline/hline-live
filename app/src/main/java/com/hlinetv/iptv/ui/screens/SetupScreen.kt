package com.hlinetv.iptv.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlinetv.iptv.AppViewModel
import com.hlinetv.iptv.R
import com.hlinetv.iptv.ui.components.QrPanel
import com.hlinetv.iptv.ui.components.TvActionButton
import com.hlinetv.iptv.ui.theme.AppColors
import com.hlinetv.iptv.ui.theme.FocusShape

@Composable
fun SetupScreen(
    vm: AppViewModel,
    qrUrl: String?,
    onAdded: () -> Unit,
) {
    var url by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    fun submit() {
        val trimmed = url.trim()
        if (trimmed.isNotBlank() && !adding) {
            adding = true
            vm.addSource(trimmed) { ok ->
                adding = false
                if (ok) onAdded()
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AppColors.BgTop, AppColors.Bg)))
            .padding(horizontal = 56.dp, vertical = 40.dp),
        horizontalArrangement = Arrangement.spacedBy(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.ic_hline_live_logo),
                contentDescription = "HLINE LIVE",
                modifier = Modifier.height(48.dp),
                contentScale = ContentScale.Fit,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.setup_title),
                color = AppColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.setup_hint),
                color = AppColors.TextSecondary,
                fontSize = 15.sp,
            )

            Spacer(Modifier.height(6.dp))

            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onPreviewKeyEvent { e ->
                        if (e.type == KeyEventType.KeyUp && e.key == Key.Enter) {
                            submit()
                            true
                        } else false
                    },
                placeholder = { Text("http://.../playlist.m3u8", color = AppColors.TextMuted) },
                textStyle = TextStyle(color = AppColors.TextPrimary, fontSize = 15.sp),
                singleLine = true,
                shape = FocusShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AppColors.Accent,
                    unfocusedBorderColor = AppColors.BorderSubtle,
                    focusedContainerColor = AppColors.Surface,
                    unfocusedContainerColor = AppColors.Surface,
                    cursorColor = AppColors.Accent,
                ),
            )

            Row(modifier = Modifier.padding(top = 6.dp)) {
                TvActionButton(
                    text = if (adding) stringResource(R.string.loading) else stringResource(R.string.add),
                    onClick = { submit() },
                    enabled = url.isNotBlank() && !adding,
                    primary = true,
                )
            }
        }

        QrPanel(
            url = qrUrl,
            hint = stringResource(R.string.scan_hint) + "\n" + stringResource(R.string.qr_server_hint),
            modifier = Modifier.width(340.dp),
        )
    }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { focusRequester.requestFocus() }
    }
}
