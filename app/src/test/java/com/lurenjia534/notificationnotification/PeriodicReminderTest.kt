package com.lurenjia534.notificationnotification

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class PeriodicReminderTest {
    private val start = LocalDateTime.of(2026, 12, 22, 21, 0)
    private val active = PeriodicReminder(
        title = "更换床头耳塞", interval = 3, unit = RepeatUnit.DAY, at = start, refreshAt = 123L,
    )

    @Test
    fun fixedScheduleSkipsMissedOccurrencesAndRejectsDuplicateCompletion() {
        val completed = active.complete(start.plusDays(9))
        assertEquals(start.plusDays(12), completed.at)
        assertEquals(active.id, completed.id)
        assertNotEquals(active.occurrence, completed.occurrence)
        assertFalse(completed.active)
        assertNull(completed.refreshAt)
        assertEquals(completed, completed.complete(start.plusDays(10)))
    }

    @Test
    fun completionBasedScheduleUsesCompletionDateAndOriginalTime() {
        val late = start.plusDays(1).withHour(9)
        assertEquals(start.plusDays(3), active.complete(late).at)
        assertEquals(start.plusDays(4), active.copy(fromCompletion = true).complete(late).at)
    }

    @Test
    fun weeksRemainOnTheSameWeekdayAcrossNewYear() {
        val weekly = active.copy(unit = RepeatUnit.WEEK, interval = 2)
        assertEquals(start.plusDays(14), weekly.scheduled(1))
        assertEquals(start.plusDays(28), weekly.complete(start.plusDays(16)).at)
    }

    @Test
    fun monthEndUsesOriginalDayAfterShortMonths() {
        val jan = LocalDateTime.of(2027, 1, 31, 21, 0)
        val monthly = PeriodicReminder(title = "月末", interval = 1, unit = RepeatUnit.MONTH, at = jan, refreshAt = 1)
        val feb = monthly.complete(jan)
        assertEquals(28, feb.at.dayOfMonth)
        assertEquals(jan.plusMonths(2), feb.copy(refreshAt = 2).complete(feb.at).at)
        assertEquals(29, monthly.scheduled(13).dayOfMonth)
        assertEquals(jan.plusMonths(6), monthly.copy(interval = 3).scheduled(2))
        assertEquals(jan.plusMonths(2), monthly.complete(feb.at).at)
    }

    @Test
    fun completionBasedMonthResetsAnchorAndPreservesClock() {
        val late = LocalDateTime.of(2027, 1, 31, 8, 30)
        val monthly = active.copy(unit = RepeatUnit.MONTH, interval = 1, fromCompletion = true)
        val next = monthly.complete(late)
        assertEquals(31, next.anchorDay)
        assertEquals(LocalDateTime.of(2027, 2, 28, 21, 0), next.at)
    }

    @Test
    fun pauseInvalidatesOldActionAndResumeSkipsMissedDates() {
        val paused = active.toggle(start)
        assertFalse(paused.enabled)
        assertFalse(paused.active)
        assertNotEquals(active.occurrence, paused.occurrence)
        val resumed = paused.toggle(start.plusDays(4))
        assertTrue(resumed.enabled)
        assertFalse(resumed.active)
        assertEquals(start.plusDays(6), resumed.at)
        assertEquals(resumed.at, resumed.toggle(start).toggle(start).at)
    }

    @Test
    fun calendarDeadlineUsesLocalZoneAndRefreshUsesAbsoluteTime() {
        val pending = active.copy(refreshAt = null)
        val utc = ZoneId.of("UTC")
        val china = ZoneId.of("Asia/Shanghai")
        assertEquals(8 * 3600000L, pending.deadline(utc) - pending.deadline(china))
        assertEquals(active.deadline(utc), active.deadline(china))
    }

    @Test
    fun dueRefreshRestoreAndCompletionAreDistinct() {
        val zone = ZoneId.of("UTC")
        val pending = active.copy(refreshAt = null)
        val time = pending.deadline(zone)
        assertEquals(ReminderAction.NONE, pending.actionAt(time - 1, zone, false))
        assertEquals(ReminderAction.DUE, pending.actionAt(time, zone, false))
        assertEquals(ReminderAction.DUE, pending.actionAt(time + 20 * 86400000L, zone, false))
        val posted = pending.copy(refreshAt = nextNotificationRefreshAt(time))
        assertEquals(ReminderAction.NONE, posted.actionAt(time + 1, zone, true))
        assertEquals(ReminderAction.RESTORE, posted.actionAt(time + 1, zone, false))
        assertEquals(ReminderAction.REFRESH, posted.actionAt(time + 3600000, zone, true))
        assertEquals(ReminderAction.NONE, posted.complete(start).actionAt(time + 3600000, zone, false))
        assertEquals(ReminderAction.NONE, posted.toggle(start).actionAt(time + 3600000, zone, false))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroInterval() {
        active.copy(interval = 0)
    }
}
