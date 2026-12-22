package com.lurenjia534.notificationnotification

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.lurenjia534.notificationnotification.ui.theme.NotificationNotificationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime

class ReminderEditorTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun editIntervalAndCalculationMode() {
        var saved: PeriodicReminder? = null
        rule.setContent {
            NotificationNotificationTheme {
                ReminderEditor(null, {}, { saved = it }, {})
            }
        }
        rule.onNodeWithContentDescription("提醒我做什么？").performTextInput("更换耳塞")
        rule.onNodeWithContentDescription("重复间隔").performTextReplacement("3")
        rule.onNodeWithText("周").performClick().assertIsSelected()
        rule.onNodeWithText("更多设置").performScrollTo().performClick()
        rule.onNodeWithText("从完成当天重新计算").performScrollTo().performClick()
        rule.onNodeWithText("保存").performClick()
        rule.runOnIdle {
            val reminder = requireNotNull(saved)
            assertEquals("更换耳塞", reminder.title)
            assertEquals(3, reminder.interval)
            assertEquals(RepeatUnit.WEEK, reminder.unit)
            assertTrue(reminder.fromCompletion)
        }
    }

    @Test
    fun deletionRequiresConfirmation() {
        val original = PeriodicReminder(
            title = "浇水", interval = 1, unit = RepeatUnit.MONTH, at = LocalDateTime.of(2027, 1, 31, 9, 0),
        )
        var deleted: PeriodicReminder? = null
        rule.setContent {
            NotificationNotificationTheme(darkTheme = true) {
                ReminderEditor(original, {}, {}, { deleted = it })
            }
        }
        rule.onNodeWithText("更多设置").performScrollTo().performClick()
        rule.onNodeWithText("删除提醒").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(null, deleted) }
        rule.onNodeWithText("删除").performClick()
        rule.runOnIdle { assertEquals(original, deleted) }
    }
}
