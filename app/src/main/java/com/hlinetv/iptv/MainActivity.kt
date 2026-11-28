package com.hlinetv.iptv

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hlinetv.iptv.data.Channel
import com.hlinetv.iptv.player.PlayerManager
import com.hlinetv.iptv.push.PushServer
import com.hlinetv.iptv.ui.screens.MainScreen
import com.hlinetv.iptv.ui.screens.PlayerScreen
import com.hlinetv.iptv.ui.screens.SettingsScreen
import com.hlinetv.iptv.ui.screens.SetupScreen
import com.hlinetv.iptv.ui.theme.HLineTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var pushServer: PushServer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            HLineTheme {
                App()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        startPushServer()
    }

    override fun onPause() {
        pushServer?.stop()
        pushServer = null
        super.onPause()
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
            ) { playlistUrl, epgUrl, name ->
                // Handled on the main thread by the view model below.
                appViewModel?.addSource(playlistUrl, name, epgUrl)
            }
        }
    }

    var appViewModel: AppViewModel? = null

    override fun onDestroy() {
        PlayerManager.release()
        super.onDestroy()
    }
}

@Composable
private fun App() {
    val vm: AppViewModel = viewModel()
    val context = androidx.compose.ui.platform.LocalContext.current

    // Keep a reference so the push server can call into the view model.
    LaunchedEffect(vm) {
        (context as? MainActivity)?.appViewModel = vm
    }

    val channels by vm.channels.collectAsState()
    val sources by vm.sources.collectAsState()
    val lastChannelUrl by vm.lastChannelUrl.collectAsState()
    val autoplay by vm.autoplayLast.collectAsState()

    // screen: 0 main, 1 player, 2 settings
    var screen by remember { mutableStateOf(0) }
    var pendingChannel by remember { mutableStateOf<Channel?>(null) }
    var resumedOnce by remember { mutableStateOf(false) }
    var didInitialFocus by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(com.hlinetv.iptv.ui.screens.CATEGORY_ALL) }
    var focusedChannelUrl by remember { mutableStateOf<String?>(null) }
    var restoreFocusUrl by remember { mutableStateOf<String?>(null) }

    val pushEvents by vm.pushEvents.collectAsState()
    LaunchedEffect(pushEvents) {
        if (pushEvents > 0 && channels.isNotEmpty()) screen = 0
    }

    // Auto-resume the last channel on launch.
    LaunchedEffect(channels, autoplay, lastChannelUrl) {
        android.util.Log.d(
            "HLineIptv",
            "resume-check: resumedOnce=$resumedOnce autoplay=$autoplay channels=${channels.size} last=$lastChannelUrl",
        )
        if (!resumedOnce && autoplay && channels.isNotEmpty() && lastChannelUrl != null) {
            val ch = vm.channelByUrl(lastChannelUrl)
            if (ch != null) {
                resumedOnce = true
                pendingChannel = ch
                screen = 1
            }
        }
    }

    val qrUrl = remember {
        com.hlinetv.iptv.push.QrUtils.lanAddress()?.let { ip -> "http://$ip:${PushServer.PORT}/" }
    }

    // The main screen stays composed underneath the player / settings so the
    // current group, focus and scroll position survive "back".
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (channels.isEmpty() && sources.isEmpty()) {
            SetupScreen(vm, qrUrl, onAdded = { })
        } else {
            MainScreen(
                vm = vm,
                selectedCategory = selectedCategory,
                onSelectCategory = { selectedCategory = it },
                didInitialFocus = didInitialFocus,
                onInitialFocusDone = { didInitialFocus = true },
                restoreFocusUrl = restoreFocusUrl,
                onPlay = { ch ->
                    focusedChannelUrl = ch.url
                    pendingChannel = ch
                    screen = 1
                },
                onOpenSettings = { screen = 2 },
            )
        }
        if (screen == 1) {
            val ch = pendingChannel
            if (ch != null) {
                PlayerScreen(
                    vm = vm,
                    startChannel = ch,
                    onExit = { exitUrl ->
                        PlayerManager.pause()
                        screen = 0
                        // Return focus to the channel that was playing, and
                        // switch back to the group that channel belongs to so
                        // the row is composed and can take focus.
                        restoreFocusUrl = exitUrl
                        focusedChannelUrl = exitUrl
                        vm.channelByUrl(exitUrl)?.let { played ->
                            if (played.group.isNotBlank()) selectedCategory = played.group
                        }
                    },
                )
            }
        }
        if (screen == 2) {
            SettingsScreen(vm, qrUrl, onBack = {
                screen = 0
                restoreFocusUrl = focusedChannelUrl
                focusedChannelUrl?.let { url ->
                    vm.channelByUrl(url)?.let { ch ->
                        if (ch.group.isNotBlank()) selectedCategory = ch.group
                    }
                }
            })
        }
    }
}
