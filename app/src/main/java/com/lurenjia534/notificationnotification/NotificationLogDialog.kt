package com.lurenjia534.notificationnotification

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp

@Composable
internal fun NotificationLogDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val log = remember(context) { NotificationLog(context) }
    var entries by remember { mutableStateOf(emptyList<NotificationLogEntry>()) }
    var copied by remember(entries) { mutableStateOf(false) }

    DisposableEffect(log) {
        val stopObserving = log.observe { entries = it }
        onDispose { stopObserving() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("通知日志") },
        text = {
            if (entries.isEmpty()) {
                Text("暂无通知日志")
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(entries) { entry ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = entry.time,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(entry.message, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
        dismissButton = {
            TextButton(
                enabled = entries.isNotEmpty(),
                onClick = {
                    val text = entries.joinToString("\n") { "${it.time}  ${it.message}" }
                    clipboard.setText(AnnotatedString(text))
                    copied = true
                },
            ) {
                Text(if (copied) "已复制" else "复制日志")
            }
        },
    )
}
