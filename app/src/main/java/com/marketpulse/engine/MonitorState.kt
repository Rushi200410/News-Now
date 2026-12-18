package com.marketpulse.engine

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

data class LogEntry(val time: Long, val kind: String, val message: String)

/** In-memory live state shared between the foreground service and the UI. */
object MonitorState {

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    private val _lastScan = MutableStateFlow(0L)
    val lastScan: StateFlow<Long> = _lastScan.asStateFlow()

    private val _nextScan = MutableStateFlow(0L)
    val nextScan: StateFlow<Long> = _nextScan.asStateFlow()

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    /** Conflated, so repeated "Scan now" taps collapse into a single extra scan. */
    val scanRequests = Channel<Unit>(Channel.CONFLATED)

    fun log(kind: String, message: String) {
        val entry = LogEntry(System.currentTimeMillis(), kind, message)
        _logs.value = (listOf(entry) + _logs.value).take(150)
    }

    fun setLastScan(millis: Long) { _lastScan.value = millis }
    fun setNextScan(millis: Long) { _nextScan.value = millis }
    fun setRunning(value: Boolean) { _running.value = value }

    fun requestScan() { scanRequests.trySend(Unit) }

    fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
