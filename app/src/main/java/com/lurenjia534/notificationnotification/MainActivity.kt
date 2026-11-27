package com.lurenjia534.notificationnotification

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lurenjia534.notificationnotification.ui.theme.NotificationNotificationTheme
import kotlinx.coroutines.launch

const val PREF_KEY = "NotificationPrefs"
const val TITLE_KEY = "title"
const val CONTENT_KEY = "content"

class MainActivity : ComponentActivity() {
    private var needsExactAlarmPermission by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        HistoryCleanupJob.updateSchedule(this, NotificationHistory(this).cleanupSettings().enabled)
        scheduleNotificationRefresh(this)
        setContent {
            NotificationNotificationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppUI(
                        onEnableDailyRefresh = if (needsExactAlarmPermission) {
                            { openExactAlarmSettings() }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        needsExactAlarmPermission = !canScheduleNotificationRefresh(this)
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val appUri = Uri.fromParts("package", packageName, null)
            startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, appUri))
        }
    }
}

@Composable
fun AppUI(onEnableDailyRefresh: (() -> Unit)? = null) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val historyStore = remember(context) { NotificationHistory(context) }
    var history by remember(historyStore) { mutableStateOf(historyStore.read()) }
    var cleanupSettings by remember(historyStore) { mutableStateOf(historyStore.cleanupSettings()) }
    var showNotificationLog by rememberSaveable { mutableStateOf(false) }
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
        Box(modifier = Modifier.fillMaxSize()) {
            NotificationForm(onEnableDailyRefresh) { title, content ->
                historyStore.add(title, content)
                sendNotification(context, title, content)
            }
            Row(
                modifier = Modifier
                    .align(AbsoluteAlignment.TopRight)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.Absolute.Right,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = {
                    focusManager.clearFocus()
                    showNotificationLog = true
                }) {
                    Icon(painterResource(R.drawable.ic_notification_log), contentDescription = "日志")
                }
                IconButton(onClick = {
                    focusManager.clearFocus()
                    history = historyStore.read()
                    scope.launch { drawerState.open() }
                }) {
                    Icon(painterResource(R.drawable.ic_history), contentDescription = "历史")
                }
            }
        }
    }

    if (showNotificationLog) {
        NotificationLogDialog(onDismiss = { showNotificationLog = false })
    }
}

@Composable
@Preview
private fun AppUIPreview() {
    AppUI()
}

@Composable
private fun NotificationForm(onEnableDailyRefresh: (() -> Unit)?, onSubmit: (String, String) -> Unit) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .height(42.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Noti Noci",
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontSize = 30.sp),
                fontFamily = FontFamily.SansSerif
            )
        }
        Spacer(modifier = Modifier.height(60.dp))
        Column {
            var title by remember { mutableStateOf(TextFieldValue(read(context, TITLE_KEY))) }
            var content by remember { mutableStateOf(TextFieldValue(read(context, CONTENT_KEY))) }
            OutlinedCard(
                modifier = Modifier
                    .fillMaxHeight(0.8f)
                    .fillMaxWidth(0.9f)
            ) {
                Spacer(modifier = Modifier.height(30.dp))
                Row(
                    Modifier
                        .padding(start = 30.dp, end = 30.dp)
                        .fillMaxWidth()
                ) {
                    OutlinedTextField(
                        modifier = Modifier.fillMaxWidth(),
                        value = title, onValueChange = { newText -> title = newText },
                        label = { Text("标题") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = null
                            )
                        },
                    )
                }
                Spacer(modifier = Modifier.height(15.dp))
                Row(
                    Modifier
                        .padding(start = 30.dp, end = 30.dp)
                        .fillMaxWidth()
                ) {
                    OutlinedTextField(
                        modifier = Modifier.fillMaxWidth(),
                        value = content, onValueChange = { newText -> content = newText },
                        label = { Text("内容") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Create,
                                contentDescription = null
                            )
                        },
                    )
                }
                Spacer(modifier = Modifier.height(15.dp))
                Row(
                    modifier = Modifier
                        .padding(start = 30.dp, end = 30.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            title = TextFieldValue("")
                            content = TextFieldValue("")
                            clearNotification(context)
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Clear,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "清除", fontWeight = FontWeight.Bold)
                        }
                    }
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            onSubmit(title.text, content.text)
                        },
                        enabled = title.text.isNotEmpty() || content.text.isNotEmpty()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "确定", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (onEnableDailyRefresh != null) {
                    TextButton(
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        onClick = onEnableDailyRefresh,
                    ) {
                        Text("授权精确闹钟，开启早上 8 点刷新")
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}
