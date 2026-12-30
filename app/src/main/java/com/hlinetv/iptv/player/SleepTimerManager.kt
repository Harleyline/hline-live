package com.hlinetv.iptv.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * 全局睡眠定时管理器：
 * 支持 15/30/60/90/120 分钟自动停播退出，跨浏览页、全屏播放器与多画面同屏持续倒计时。
 */
object SleepTimerManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null

    /** 剩余秒数，0 表示未开启。 */
    private val _remainingSeconds = MutableStateFlow(0)
    val remainingSeconds: StateFlow<Int> = _remainingSeconds

    /** 到点后自增，由 MainActivity 监听并执行停播退出。 */
    private val _expiredEvents = MutableStateFlow(0)
    val expiredEvents: StateFlow<Int> = _expiredEvents

    fun setMinutes(minutes: Int) {
        timerJob?.cancel()
        if (minutes <= 0) {
            _remainingSeconds.value = 0
            return
        }
        val total = minutes * 60
        _remainingSeconds.value = total
        timerJob = scope.launch {
            var left = total
            while (left > 0) {
                delay(1000)
                left--
                _remainingSeconds.value = left
            }
            _expiredEvents.value++
        }
    }

    fun cancel() = setMinutes(0)
}
