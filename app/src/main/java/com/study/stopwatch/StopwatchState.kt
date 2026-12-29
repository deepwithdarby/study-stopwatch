package com.study.stopwatch

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArraySet

object StopwatchState {

    private const val PREFS_NAME = "study_stopwatch_prefs"
    private const val KEY_TODAY_DATE = "today_date"
    private const val KEY_DAILY_MS = "daily_ms"

    private var prefs: SharedPreferences? = null
    private val listeners = CopyOnWriteArraySet<() -> Unit>()

    var isRunning: Boolean = false
        private set

    var isOverlayShowing: Boolean = false

    private var elapsedBeforeRunMs: Long = 0L
    private var runStartRealtimeMs: Long = 0L

    private var dailyDate: String = ""
    private var dailyAccumulatedMs: Long = 0L

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            loadDailyTotal()
        }
    }

    fun addListener(listener: () -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: () -> Unit) {
        listeners.remove(listener)
    }

    private fun notifyListeners() {
        for (listener in listeners) {
            listener()
        }
    }

    fun getElapsedMs(): Long {
        return if (isRunning) {
            elapsedBeforeRunMs + (SystemClock.elapsedRealtime() - runStartRealtimeMs)
        } else {
            elapsedBeforeRunMs
        }
    }

    fun getDailyTotalMs(): Long {
        ensureCurrentDate()
        return if (isRunning) {
            dailyAccumulatedMs + (SystemClock.elapsedRealtime() - runStartRealtimeMs)
        } else {
            dailyAccumulatedMs
        }
    }

    fun start() {
        if (isRunning) return
        ensureCurrentDate()
        runStartRealtimeMs = SystemClock.elapsedRealtime()
        isRunning = true
        notifyListeners()
    }

    fun pause() {
        if (!isRunning) return
        ensureCurrentDate()
        val delta = (SystemClock.elapsedRealtime() - runStartRealtimeMs).coerceAtLeast(0L)
        elapsedBeforeRunMs += delta
        dailyAccumulatedMs += delta
        isRunning = false
        saveDailyTotal()
        notifyListeners()
    }

    fun toggle() {
        if (isRunning) pause() else start()
    }

    fun reset() {
        ensureCurrentDate()
        if (isRunning) {
            val delta = (SystemClock.elapsedRealtime() - runStartRealtimeMs).coerceAtLeast(0L)
            dailyAccumulatedMs += delta
            saveDailyTotal()
        }
        isRunning = false
        elapsedBeforeRunMs = 0L
        runStartRealtimeMs = 0L
        notifyListeners()
    }

    fun setOverlayVisible(visible: Boolean) {
        if (isOverlayShowing != visible) {
            isOverlayShowing = visible
            notifyListeners()
        }
    }

    private fun todayString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    private fun loadDailyTotal() {
        val today = todayString()
        val storedDate = prefs?.getString(KEY_TODAY_DATE, "") ?: ""
        if (storedDate == today) {
            dailyDate = today
            dailyAccumulatedMs = prefs?.getLong(KEY_DAILY_MS, 0L) ?: 0L
        } else {
            dailyDate = today
            dailyAccumulatedMs = 0L
            saveDailyTotal()
        }
    }

    private fun ensureCurrentDate() {
        val today = todayString()
        if (dailyDate != today) {
            dailyDate = today
            dailyAccumulatedMs = 0L
            if (isRunning) {
                runStartRealtimeMs = SystemClock.elapsedRealtime()
            }
            saveDailyTotal()
        }
    }

    private fun saveDailyTotal() {
        prefs?.edit()
            ?.putString(KEY_TODAY_DATE, dailyDate)
            ?.putLong(KEY_DAILY_MS, dailyAccumulatedMs)
            ?.apply()
    }

    fun formatCompact(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatFull(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun formatDailySummary(ms: Long): String {
        val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        val seconds = ((ms / 1000L) % 60L).coerceAtLeast(0L)
        return when {
            hours > 0L -> "${hours}h ${minutes}m"
            minutes > 0L -> "${minutes}m ${seconds}s"
            else -> "${seconds}s"
        }
    }
}
