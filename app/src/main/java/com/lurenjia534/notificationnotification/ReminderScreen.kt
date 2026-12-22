package com.lurenjia534.notificationnotification

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import java.time.format.DateTimeFormatter

private const val LIST = "list"
private const val LOG = "log"
private const val NEW = "new"
private val reminderTime = DateTimeFormatter.ofPattern("M月d日 HH:mm")

@Composable
internal fun ReminderNavigation(
    link: Uri?,
    onHandled: () -> Unit,
    enableExact: (() -> Unit)?,
    home: @Composable (String, () -> Unit, () -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val scheduler = remember(context) { ReminderScheduler(context) }
    var reminders by remember { mutableStateOf(scheduler.store.read()) }
    var route by rememberSaveable { mutableStateOf<String?>(null) }
    val homeState = rememberSaveableStateHolder()
    DisposableEffect(scheduler) {
        val stop = scheduler.store.observe { reminders = it }
        onDispose { stop() }
    }
    LaunchedEffect(link) {
        if (link != null) {
            route = reminders.find { it.uri() == link }?.id ?: LIST
            onHandled()
        }
    }
    val current = reminders.find { it.id == route }
    val back: () -> Unit = { route = if (route == LIST || route == LOG) null else LIST }
    BackHandler(enabled = route != null, onBack = back)
    if (route == null) {
        val enabled = reminders.count { it.enabled }
        val active = reminders.count { it.active }
        val next = reminders.filter { it.enabled }.minByOrNull { it.at }
        val summary = when {
            reminders.isEmpty() -> "添加第一条提醒"
            active > 0 -> "已启用 $enabled 项 · $active 项待完成"
            next != null -> "已启用 $enabled 项 · 下次 ${next.at.format(reminderTime)}"
            else -> "全部已暂停"
        }
        homeState.SaveableStateProvider("home") { home(summary, { route = LIST }, { route = LOG }) }
        return
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (route == LOG) {
            NotificationLogScreen(back)
        } else if (route == NEW || current != null) {
            key(route, current?.occurrence) {
                ReminderEditor(
                    current, back,
                    onSave = { scheduler.save(it); route = LIST },
                    onDelete = { scheduler.delete(it); route = LIST },
                )
            }
        } else {
            ReminderList(
                reminders, enableExact, onBack = { route = null }, onOpen = { route = it ?: NEW },
                onToggle = scheduler::toggle, onComplete = scheduler::complete,
            )
        }
    }
}

@Composable
internal fun ReminderShortcut(summary: String, open: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(), onClick = open,
        shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface,
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile { Icon(painterResource(R.drawable.ic_repeat), null) }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("周期提醒", style = MaterialTheme.typography.titleMedium)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ReminderList(
    reminders: List<PeriodicReminder>,
    enableExact: (() -> Unit)?,
    onBack: () -> Unit,
    onOpen: (String?) -> Unit,
    onToggle: (PeriodicReminder) -> Unit,
    onComplete: (PeriodicReminder) -> Unit,
) {
    val groups = reminders.sortedBy { it.at }.groupBy {
        when {
            it.active -> "待完成"
            it.enabled -> "接下来"
            else -> "已暂停"
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PageHeader("周期提醒", onBack)
        Box(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            LazyColumn(
                contentPadding = PaddingValues(start = 18.dp, top = 8.dp, end = 18.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { ReminderPermissions(enableExact) }
                if (reminders.isEmpty()) item {
                    EmptyListMessage("还没有周期提醒") { Icon(painterResource(R.drawable.ic_repeat), null) }
                }
                for (label in listOf("待完成", "接下来", "已暂停")) {
                    val entries = groups[label] ?: continue
                    item(key = label) {
                        Text(
                            "$label  ${entries.size}", Modifier.padding(start = 4.dp, top = 6.dp),
                            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(entries, key = { it.id }) { r ->
                        ReminderRow(r, { onOpen(r.id) }, { onToggle(r) }, { onComplete(r) })
                    }
                }
            }
            ExtendedFloatingActionButton(
                onClick = { onOpen(null) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("新建提醒") },
            )
        }
    }
}

@Composable
private fun ReminderRow(r: PeriodicReminder, open: () -> Unit, toggle: () -> Unit, complete: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = open, shape = MaterialTheme.shapes.large, color = colors.surface) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        r.title, style = MaterialTheme.typography.titleMedium,
                        color = if (r.enabled) colors.onSurface else colors.onSurfaceVariant,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_repeat), null, Modifier.size(15.dp), tint = colors.onSurfaceVariant)
                        Spacer(Modifier.width(6.dp))
                        val time = if (r.enabled) r.at.format(reminderTime) else r.at.toLocalTime().toString()
                        Text("${r.frequency}  ·  $time", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
                Switch(
                    checked = r.enabled, onCheckedChange = { toggle() },
                    modifier = Modifier.semantics { contentDescription = "启用${r.title}" },
                )
            }
            if (r.active) {
                if (r.content.isNotBlank()) {
                    Text(r.content, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                Button(
                    onClick = complete, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
                    ),
                ) {
                    Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("完成本次")
                }
            }
        }
    }
}

@Composable
private fun ReminderPermissions(enableExact: (() -> Unit)?) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val manager = context.getSystemService(NotificationManager::class.java)
    fun allowed() = manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(NOTE_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    var enabled by remember { mutableStateOf(allowed()) }
    var requested by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        enabled = allowed()
        if (enabled) ReminderScheduler(context).reconcile()
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) enabled = allowed()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    if (!enabled) {
        SettingLink("开启通知权限以接收提醒") {
            if (Build.VERSION.SDK_INT >= 33 && !requested && !manager.areNotificationsEnabled()) {
                requested = true
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }
        }
    } else if (enableExact != null) {
        SettingLink("允许精确提醒，减少延迟", enableExact)
    }
}
