package com.smbbrowser.app.ui.theme

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.smbbrowser.app.data.storage.AppSettings
import com.smbbrowser.app.data.storage.ThemeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Seasonal theme slot reserved for future four-season visual expansions
 * (Spring / Summer / Autumn / Winter) sharing the same diurnal flow engine.
 */
enum class ThemeSeason(val label: String) {
    WINTER_PLUM("冬 · 踏雪寻梅"),
}

/**
 * Current phase inside the diurnal light/dark cycle.
 */
enum class DayPhase(val label: String, val isDark: Boolean) {
    DAY("昼 · 晴雪白玉", isDark = false),
    NIGHT("夜 · 暗夜玄晶", isDark = true),
}

data class ThemeFlowPreset(
    val label: String,
    val dayStartMinute: Int,
    val nightStartMinute: Int,
)

data class DayNightSchedule(
    val dayStartMinute: Int = DEFAULT_DAY_START_MINUTE,
    val nightStartMinute: Int = DEFAULT_NIGHT_START_MINUTE,
) {
    fun normalized(): DayNightSchedule = DayNightSchedule(
        dayStartMinute = dayStartMinute.coerceIn(0, MINUTES_PER_DAY - 1),
        nightStartMinute = nightStartMinute.coerceIn(0, MINUTES_PER_DAY - 1),
    )

    fun resolvePhase(minuteOfDay: Int): DayPhase {
        val m = ((minuteOfDay % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        val norm = normalized()
        val isDay = when {
            norm.dayStartMinute == norm.nightStartMinute -> true
            norm.dayStartMinute < norm.nightStartMinute -> {
                m in norm.dayStartMinute until norm.nightStartMinute
            }
            else -> m >= norm.dayStartMinute || m < norm.nightStartMinute
        }
        return if (isDay) DayPhase.DAY else DayPhase.NIGHT
    }

    fun resolvePhaseAt(
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): DayPhase {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return resolvePhase(minuteOfDay)
    }

    fun millisUntilNextTransition(
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val norm = normalized()
        if (norm.dayStartMinute == norm.nightStartMinute) {
            return ONE_HOUR_MILLIS
        }
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val currentSecondOfDay =
            cal.get(Calendar.HOUR_OF_DAY) * 3600 +
                cal.get(Calendar.MINUTE) * 60 +
                cal.get(Calendar.SECOND)
        val currentMillisPart = cal.get(Calendar.MILLISECOND)
        val targets = listOf(norm.dayStartMinute * 60, norm.nightStartMinute * 60)
        val minDeltaSeconds = targets.minOf { targetSec ->
            val diff = targetSec - currentSecondOfDay
            if (diff > 0) diff else diff + SECONDS_PER_DAY
        }
        return (minDeltaSeconds * 1000L - currentMillisPart).coerceAtLeast(MIN_WAIT_MILLIS)
    }

    companion object {
        const val DEFAULT_DAY_START_MINUTE = 6 * 60 + 30
        const val DEFAULT_NIGHT_START_MINUTE = 18 * 60 + 30
        const val MINUTES_PER_DAY = 24 * 60
        private const val SECONDS_PER_DAY = 24 * 3600
        private const val ONE_HOUR_MILLIS = 3_600_000L
        private const val MIN_WAIT_MILLIS = 1_000L

        val PRESETS = listOf(
            ThemeFlowPreset("晨昏均衡", 6 * 60 + 30, 18 * 60 + 30),
            ThemeFlowPreset("早起模式", 6 * 60, 18 * 60),
            ThemeFlowPreset("晚归模式", 7 * 60, 19 * 60 + 30),
            ThemeFlowPreset("夜读模式", 7 * 60 + 30, 20 * 60 + 30),
        )
    }
}

fun formatMinuteOfDay(minuteOfDay: Int): String {
    val wrapped = ((minuteOfDay % DayNightSchedule.MINUTES_PER_DAY) + DayNightSchedule.MINUTES_PER_DAY) %
        DayNightSchedule.MINUTES_PER_DAY
    val h = wrapped / 60
    val m = wrapped % 60
    return String.format(Locale.US, "%02d:%02d", h, m)
}

fun stepMinuteOfDay(minuteOfDay: Int, deltaMinutes: Int): Int {
    val total = DayNightSchedule.MINUTES_PER_DAY
    return (((minuteOfDay + deltaMinutes) % total) + total) % total
}

/**
 * Resolves the active dark-theme boolean for Qingzhou, including zero-polling
 * exact-boundary transitions when [ThemeMode.AUTO_FLOW] is selected.
 */
@Composable
fun rememberResolvedDarkTheme(settings: AppSettings): Boolean {
    val systemDark = isSystemInDarkTheme()
    val schedule = remember(settings.autoDayStartMinute, settings.autoNightStartMinute) {
        DayNightSchedule(
            dayStartMinute = settings.autoDayStartMinute,
            nightStartMinute = settings.autoNightStartMinute,
        ).normalized()
    }
    val autoFlowActive = settings.themeMode == ThemeMode.AUTO_FLOW
    var autoPhase by remember(schedule) {
        mutableStateOf(schedule.resolvePhaseAt(System.currentTimeMillis()))
    }
    var clockEpoch by remember { mutableIntStateOf(0) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, autoFlowActive) {
        if (!autoFlowActive) return@DisposableEffect onDispose {}
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                clockEpoch++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val context = LocalContext.current
    DisposableEffect(context, autoFlowActive) {
        if (!autoFlowActive) return@DisposableEffect onDispose {}
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                clockEpoch++
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    LaunchedEffect(autoFlowActive, schedule, clockEpoch) {
        if (!autoFlowActive) return@LaunchedEffect
        while (isActive) {
            val now = System.currentTimeMillis()
            autoPhase = schedule.resolvePhaseAt(now)
            val waitMs = schedule.millisUntilNextTransition(now)
            delay(waitMs)
        }
    }

    return when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.AUTO_FLOW -> autoPhase.isDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
}
