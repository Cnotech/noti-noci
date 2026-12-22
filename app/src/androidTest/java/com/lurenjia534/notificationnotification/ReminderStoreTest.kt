package com.lurenjia534.notificationnotification

import android.content.Context
import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

@RunWith(AndroidJUnit4::class)
class ReminderStoreTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun independentOccurrencesSurviveReloadAndOnlyCurrentCallbacksMatch() {
        val testName = "ReminderStoreTest"
        val context = object : ContextWrapper(app) {
            override fun getSharedPreferences(name: String, mode: Int) = app.getSharedPreferences(testName, mode)
        }
        val at = LocalDateTime.of(2027, 2, 28, 21, 0)
        val active = PeriodicReminder(
            title = "换耳塞", content = "备用", interval = 1, unit = RepeatUnit.MONTH,
            at = at, anchorDay = 31, refreshAt = 100L,
        )
        val second = PeriodicReminder(
            title = active.title, interval = 3, unit = RepeatUnit.WEEK,
            at = at, fromCompletion = true, enabled = false,
        )
        try {
            val reminders = listOf(active, second)
            ReminderStore(context).write(reminders)
            val saved = ReminderStore(context).read()
            assertEquals(reminders, saved)
            val completed = saved.first().complete(at)
            assertNotEquals(active.uri(), completed.uri())
            assertNotEquals(active.uri(), second.uri())
            ReminderStore(context).write(listOf(completed, second))
            assertEquals(listOf(completed, second), ReminderStore(context).read())
        } finally {
            app.deleteSharedPreferences(testName)
        }
    }
}
