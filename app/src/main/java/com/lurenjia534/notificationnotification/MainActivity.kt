package com.lurenjia534.notificationnotification

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lurenjia534.notificationnotification.ui.theme.LocalHeaderColor
import com.lurenjia534.notificationnotification.ui.theme.NotificationNotificationTheme
import kotlinx.coroutines.launch

const val PREF_KEY = "NotificationPrefs"
const val TITLE_KEY = "title"
const val CONTENT_KEY = "content"

class MainActivity : ComponentActivity() {
    private var needsExactAlarmPermission by mutableStateOf(false)
    private var reminderLink by mutableStateOf<Uri?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        reminderLink = intent.data.takeIf { intent.action == OPEN_REMINDER }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && intent.action == OPEN_REMINDER) reminderLink = intent.data
        HistoryCleanupJob.updateSchedule(this, NotificationHistory(this).cleanupSettings().enabled)
        setContent {
            NotificationNotificationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppUI(
                        onEnableExactRefresh = if (needsExactAlarmPermission) ::openExactAlarmSettings else null,
                        reminderLink = reminderLink,
                        onLinkHandled = { reminderLink = null },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        needsExactAlarmPermission = !canScheduleExactNotificationRefresh(this)
        restoreNotificationRefresh(this, refreshIfOverdue = true)
        ReminderScheduler(this).reconcile()
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", packageName, null)))
    }
}

@Composable
fun AppUI(
    onEnableExactRefresh: (() -> Unit)? = null,
    reminderLink: Uri? = null,
    onLinkHandled: () -> Unit = {},
) {
    ReminderNavigation(reminderLink, onLinkHandled, onEnableExactRefresh) { summary, openReminders, openLog ->
        Home(onEnableExactRefresh, summary, openReminders, openLog)
    }
}

@Composable
private fun Home(onEnableExactRefresh: (() -> Unit)?, summary: String, openReminders: () -> Unit, openLog: () -> Unit) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val historyStore = remember(context) { NotificationHistory(context) }
    var history by remember(historyStore) { mutableStateOf(historyStore.read()) }
    var cleanupSettings by remember(historyStore) { mutableStateOf(historyStore.cleanupSettings()) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    HistoryDrawer(
        drawerState = drawerState,
        history = history,
        cleanupSettings = cleanupSettings,
        onSaveCleanupSettings = { settings ->
            historyStore.saveCleanupSettings(settings)
            HistoryCleanupJob.updateSchedule(context, settings.enabled)
            cleanupSettings = settings
            history = historyStore.read()
        },
        onClear = {
            historyStore.clear()
            history = emptyList()
        },
        onDelete = { id ->
            historyStore.delete(id)
            history = historyStore.read()
        },
    ) {
        NotificationForm(
            onEnableExactRefresh, summary, openReminders,
            openLog = {
                focusManager.clearFocus()
                openLog()
            },
            openHistory = {
                focusManager.clearFocus()
                history = historyStore.read()
                scope.launch { drawerState.open() }
            },
            onSubmit = { title, content ->
                historyStore.add(title, content)
                sendNotification(context, title, content)
            },
        )
    }

}

@Composable
@Preview
private fun AppUIPreview() {
    NotificationNotificationTheme { AppUI() }
}

@Composable
private fun NotificationForm(
    onEnableExactRefresh: (() -> Unit)?,
    summary: String,
    openReminders: () -> Unit,
    openLog: () -> Unit,
    openHistory: () -> Unit,
    onSubmit: (String, String) -> Unit,
) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    var title by rememberSaveable { mutableStateOf(read(context, TITLE_KEY)) }
    var content by rememberSaveable { mutableStateOf(read(context, CONTENT_KEY)) }
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((-32).dp),
    ) {
        Column(Modifier.fillMaxWidth().background(LocalHeaderColor.current), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.note), null, Modifier.size(34.dp), tint = Color.White)
                Text(
                    "Noti Noci", Modifier.weight(1f).padding(start = 7.dp),
                    style = MaterialTheme.typography.headlineSmall, color = Color.White,
                    letterSpacing = (-0.6).sp, fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = openLog) {
                    Icon(painterResource(R.drawable.ic_notification_log), "通知日志", tint = Color.White)
                }
                IconButton(onClick = openHistory) {
                    Icon(painterResource(R.drawable.ic_history), "历史记录", tint = Color.White)
                }
            }
            NightSky()
        }
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Panel {
                Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 20.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Notifications, null, Modifier.size(19.dp), tint = colors.primary)
                        Text(
                            "常驻通知", Modifier.weight(1f).padding(start = 6.dp),
                            style = MaterialTheme.typography.titleSmall, color = colors.primary,
                        )
                        TextButton(onClick = {
                            focus.clearFocus()
                            title = ""
                            content = ""
                            clearNotification(context)
                        }) { Text("清除", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                    Spacer(Modifier.height(8.dp))
                    NoteField(title, { title = it }, "通知标题", title = true)
                    NoteField(content, { content = it }, "添加通知内容…", minLines = 3)
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            focus.clearFocus()
                            onSubmit(title, content)
                        },
                        enabled = title.isNotBlank() || content.isNotBlank(),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = colors.primaryContainer,
                            disabledContentColor = colors.onPrimaryContainer,
                        ),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(9.dp))
                        Text("发送通知")
                    }
                }
            }
            ReminderShortcut(summary, openReminders)
            if (onEnableExactRefresh != null) {
                SettingLink("允许精确提醒，减少刷新延迟", onEnableExactRefresh)
            }
        }
    }
}
