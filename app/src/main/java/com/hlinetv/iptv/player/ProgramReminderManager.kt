package com.hlinetv.iptv.player

import androidx.compose.runtime.Immutable
import com.hlinetv.iptv.data.SystemNotice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Calendar

@Immutable
data class ProgramReminder(
    val id: String,
    val channelName: String,
    val programTitle: String,
    val startTime: String,
    val triggerAtMs: Long,
)

/**
 * 节目预约与到点换台提醒管理器：
 * - 用户在互动资讯卡片上预约尚未开播的电影/赛事（如 CCTV-6 19:44《谈判专家》）；
 * - 后台每 15 秒轻检一次，到点（提前 30 秒至开播后 10 分钟内）弹出毛玻璃换台提醒弹窗。
 */
object ProgramReminderManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    private val _reminders = MutableStateFlow<Map<String, ProgramReminder>>(emptyMap())
    val reminders: StateFlow<Map<String, ProgramReminder>> = _reminders

    private val _dueReminder = MutableStateFlow<ProgramReminder?>(null)
    val dueReminder: StateFlow<ProgramReminder?> = _dueReminder

    /** 解析今天 "HH:mm" 对应的时间戳；若已过当前时间返回 null（表示已开播可直接观看）。 */
    fun upcomingTriggerMs(startTime: String?, nowMs: Long = System.currentTimeMillis()): Long? {
        if (startTime.isNullOrBlank()) return null
        val parts = startTime.split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val target = cal.timeInMillis
        return if (target > nowMs + 60_000L) target else null
    }

    /** 切换预约状态：返回 true 表示预约成功，false 表示已取消预约。 */
    fun toggle(notice: SystemNotice): Boolean {
        val current = _reminders.value.toMutableMap()
        if (current.containsKey(notice.id)) {
            current.remove(notice.id)
            _reminders.value = current
            return false
        }
        val triggerMs = upcomingTriggerMs(notice.startTime) ?: return false
        val chName = notice.channel ?: return false
        val item = ProgramReminder(
            id = notice.id,
            channelName = chName,
            programTitle = notice.programTitle ?: notice.title,
            startTime = notice.startTime!!,
            triggerAtMs = triggerMs,
        )
        current[notice.id] = item
        _reminders.value = current
        ensureTicker()
        return true
    }

    fun dismissDue() {
        val cur = _dueReminder.value ?: return
        _dueReminder.value = null
        val map = _reminders.value.toMutableMap()
        map.remove(cur.id)
        _reminders.value = map
    }

    private fun ensureTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (_reminders.value.isNotEmpty()) {
                val now = System.currentTimeMillis()
                val due = _reminders.value.values.firstOrNull { now >= it.triggerAtMs - 30_000L }
                if (due != null && _dueReminder.value == null) {
                    _dueReminder.value = due
                }
                delay(15_000L)
            }
        }
    }
}
