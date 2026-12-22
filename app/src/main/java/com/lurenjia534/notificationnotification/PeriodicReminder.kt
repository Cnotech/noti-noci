package com.lurenjia534.notificationnotification

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID

internal enum class RepeatUnit(val label: String, val chrono: ChronoUnit) {
    DAY("天", ChronoUnit.DAYS),
    WEEK("周", ChronoUnit.WEEKS),
    MONTH("月", ChronoUnit.MONTHS),
}

internal enum class ReminderAction { DUE, REFRESH, RESTORE, NONE }

internal data class PeriodicReminder(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val content: String = "",
    val interval: Int,
    val unit: RepeatUnit,
    val at: LocalDateTime,
    val anchorDay: Int = at.dayOfMonth,
    val fromCompletion: Boolean = false,
    val enabled: Boolean = true,
    // A posted occurrence stays active until explicitly completed, paused or rescheduled.
    val refreshAt: Long? = null,
    val occurrence: String = UUID.randomUUID().toString(),
) {
    init {
        require(interval in 1..999 && anchorDay in 1..31)
    }

    val active get() = enabled && refreshAt != null
    val frequency get() = if (interval == 1) "每${unit.label}" else
        "每 $interval " + if (unit == RepeatUnit.MONTH) "个月" else unit.label

    fun deadline(zone: ZoneId): Long = refreshAt ?: at.atZone(zone).toInstant().toEpochMilli()

    fun actionAt(now: Long, zone: ZoneId, visible: Boolean): ReminderAction = when {
        !enabled -> ReminderAction.NONE
        refreshAt != null && refreshAt <= now -> ReminderAction.REFRESH
        refreshAt != null && !visible -> ReminderAction.RESTORE
        refreshAt == null && deadline(zone) <= now -> ReminderAction.DUE
        else -> ReminderAction.NONE
    }

    fun scheduled(index: Long): LocalDateTime {
        if (index == 0L) return at
        val date = at.plus(index * interval, unit.chrono)
        // February may shorten one occurrence, but must not change the original day.
        return if (unit == RepeatUnit.MONTH) date.withDayOfMonth(minOf(anchorDay, date.toLocalDate().lengthOfMonth()))
        else date
    }

    private fun advance(now: LocalDateTime): PeriodicReminder {
        val periods = unit.chrono.between(at, now) / interval
        var index = periods.coerceAtLeast(1)
        while (scheduled(index) <= now) index++
        return copy(at = scheduled(index), refreshAt = null, occurrence = UUID.randomUUID().toString())
    }

    fun complete(now: LocalDateTime): PeriodicReminder {
        if (!active) return this
        val base = if (fromCompletion) copy(at = now.toLocalDate().atTime(at.toLocalTime()), anchorDay = now.dayOfMonth)
        else this
        return base.advance(now)
    }

    fun toggle(now: LocalDateTime): PeriodicReminder {
        val changed = copy(enabled = !enabled, refreshAt = null, occurrence = UUID.randomUUID().toString())
        return if (changed.enabled && at <= now) changed.advance(now) else changed
    }
}
