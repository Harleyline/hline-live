package com.hlinetv.iptv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlinetv.iptv.AppViewModel
import com.hlinetv.iptv.ui.components.QrPanel
import com.hlinetv.iptv.ui.theme.AppColors
import com.hlinetv.iptv.ui.theme.FocusShape

@Composable
fun SetupScreen(vm: AppViewModel, qrUrl: String?, onAdded: () -> Unit) {
    var url by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Bg)
            .padding(48.dp),
        horizontalArrangement = Arrangement.spacedBy(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text("HLine IPTV", color = AppColors.Accent, fontSize = 44.sp)
            Text(
                androidx.compose.ui.res.stringResource(com.hlinetv.iptv.R.string.setup_title),
                color = AppColors.TextPrimary,
                fontSize = 24.sp,
            )
            Text(
                androidx.compose.ui.res.stringResource(com.hlinetv.iptv.R.string.setup_hint),
                color = AppColors.TextSecondary,
                fontSize = 17.sp,
            )

            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onPreviewKeyEvent { e ->
                        if (e.type == KeyEventType.KeyUp && e.key == Key.Enter && url.isNotBlank() && !adding) {
                            adding = true
                            vm.addSource(url.trim()) { ok ->
                                adding = false
                                if (ok) onAdded()
                            }
                            true
                        } else false
                    },
                placeholder = { Text("http://.../playlist.m3u", color = AppColors.TextSecondary) },
                textStyle = TextStyle(color = AppColors.TextPrimary, fontSize = 16.sp),
                singleLine = true,
            )

            Button(
                onClick = {
                    if (url.isNotBlank() && !adding) {
                        adding = true
                        vm.addSource(url.trim()) { ok ->
                            adding = false
                            if (ok) onAdded()
                        }
                    }
                },
                enabled = url.isNotBlank() && !adding,
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Accent),
                modifier = Modifier.height(52.dp),
                shape = FocusShape,
            ) {
                Text(if (adding) "…" else androidx.compose.ui.res.stringResource(com.hlinetv.iptv.R.string.add), fontSize = 18.sp)
            }
        }

        QrPanel(
            url = qrUrl,
            hint = androidx.compose.ui.res.stringResource(com.hlinetv.iptv.R.string.scan_hint) +
                "\n" + androidx.compose.ui.res.stringResource(com.hlinetv.iptv.R.string.qr_server_hint),
            modifier = Modifier.width(380.dp),
        )
    }

    androidx.compose.runtime.LaunchedEffect(Unit) { focusRequester.requestFocus() }
}
