package com.hlinetv.iptv.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlinetv.iptv.push.QrUtils
import com.hlinetv.iptv.ui.theme.AppColors

@Composable
fun QrPanel(url: String?, hint: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(AppColors.Surface, RoundedCornerShape(16.dp))
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val bitmap: Bitmap? = remember(url) {
            url?.let { runCatching { QrUtils.generate(it, 480) }.getOrNull() }
        }
        Box(
            modifier = Modifier.size(280.dp).background(androidx.compose.ui.graphics.Color.White, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "QR code",
                    modifier = Modifier.size(260.dp),
                )
            }
        }
        Text(hint, color = AppColors.TextSecondary, fontSize = 15.sp, textAlign = TextAlign.Center)
        Text(url ?: "", color = AppColors.TextSecondary, fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

/** Full-width row base used across screens. */
@Composable
fun PanelTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        color = AppColors.TextPrimary,
        fontSize = 20.sp,
    )
}
