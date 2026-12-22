package com.lurenjia534.notificationnotification

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp

@Composable
internal fun NotificationLogScreen(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val log = remember(context) { NotificationLog(context) }
    var entries by remember { mutableStateOf(emptyList<NotificationLogEntry>()) }
    var copied by remember(entries) { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(log) {
        val stopObserving = log.observe { entries = it }
        onDispose { stopObserving() }
    }

    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        PageHeader("通知日志", onDismiss) {
            if (entries.isNotEmpty()) {
                IconButton(onClick = { confirmClear = true }) {
                    Icon(Icons.Default.Delete, "清空日志", tint = Color.White)
                }
                HeaderAction(if (copied) "已复制" else "复制日志") {
                    val text = entries.joinToString("\n") { "${it.time}  ${it.message}" }
                    clipboard.setText(AnnotatedString(text))
                    copied = true
                }
            }
        }
        if (entries.isEmpty()) {
            EmptyListMessage("暂无通知日志") { Icon(painterResource(R.drawable.ic_notification_log), null) }
        } else {
            LazyColumn(
                Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(entries) { index, entry ->
                    val date = entry.time.substringBefore(' ')
                    if (index == 0 || date != entries[index - 1].time.substringBefore(' ')) {
                        Text(
                            date, Modifier.padding(start = 4.dp, top = 4.dp, bottom = 10.dp),
                            style = MaterialTheme.typography.titleSmall, color = colors.onSurfaceVariant,
                        )
                    }
                    Panel {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(entry.time.substringAfter(' '), style = MaterialTheme.typography.labelMedium, color = colors.primary)
                            Text(entry.message, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
    if (confirmClear) {
        ConfirmRemoval("清空通知日志？", "将删除本机已保存的全部通知日志。", "清空",
            dismiss = { confirmClear = false },
            confirm = {
                log.clear()
                confirmClear = false
            },
        )
    }
}
