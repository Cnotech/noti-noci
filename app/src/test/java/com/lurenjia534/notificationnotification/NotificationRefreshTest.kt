package com.lurenjia534.notificationnotification

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.TimeUnit

class NotificationRefreshTest {
    private val now = 1_800_000_000_000L
    private val elapsedNow = TimeUnit.HOURS.toMillis(10)

    @Test
    fun changingTheWallClockKeepsTheRemainingElapsedTime() {
        val scheduledElapsed = elapsedNow + TimeUnit.HOURS.toMillis(1)
        val adjustedNow = now - TimeUnit.HOURS.toMillis(3)

        assertEquals(
            adjustedNow + TimeUnit.MINUTES.toMillis(45),
            notificationRefreshWallDeadline(scheduledElapsed, adjustedNow, elapsedNow + TimeUnit.MINUTES.toMillis(15)),
        )
    }

    @Test
    fun schedulesOneHourAfterSubmissionOrRefresh() {
        val nextRefresh = nextNotificationRefreshAt(now)

        assertEquals(now + TimeUnit.HOURS.toMillis(1), nextRefresh)
        assertEquals(
            elapsedNow + TimeUnit.HOURS.toMillis(1),
            notificationRefreshElapsedDeadline(nextRefresh, now, elapsedNow),
        )
    }

    @Test
    fun restoringAnAlarmKeepsTheTimeRemaining() {
        val remaining = TimeUnit.MINUTES.toMillis(27)

        assertEquals(
            elapsedNow + remaining,
            notificationRefreshElapsedDeadline(now + remaining, now, elapsedNow),
        )
    }

    @Test
    fun restoringAnAlarmHoursLatePreservesItsOverdueDeadline() {
        val lateness = TimeUnit.HOURS.toMillis(4)

        assertEquals(
            elapsedNow - lateness,
            notificationRefreshElapsedDeadline(now - lateness, now, elapsedNow),
        )
    }
}
