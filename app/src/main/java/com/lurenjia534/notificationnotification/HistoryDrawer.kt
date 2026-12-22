package com.lurenjia534.notificationnotification

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.DrawerState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

@Composable
internal fun HistoryDrawer(
    drawerState: DrawerState,
    history: List<HistoryEntry>,
    cleanupSettings: HistoryCleanupSettings,
    onSaveCleanupSettings: (HistoryCleanupSettings) -> Unit,
    onClear: () -> Unit,
    onDelete: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    val contentDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()
    var showCleanupSettings by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    // The Material drawer opens from the start edge. Mirror the drawer placement and gesture.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = drawerState.isOpen,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.background,
                    drawerTonalElevation = 0.dp,
                    modifier = Modifier
                        .widthIn(max = DrawerDefaults.MaximumDrawerWidth)
                        .fillMaxWidth(0.9f),
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides contentDirection) {
                        HistoryList(
                            history = history,
                            drawerOpen = drawerState.isOpen,
                            onBack = { scope.launch { drawerState.close() } },
                            onClear = onClear,
                            onDelete = onDelete,
                            onOpenCleanupSettings = { showCleanupSettings = true },
                        )
                    }
                }
            },
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides contentDirection, content = content)
        }
    }

    if (showCleanupSettings) {
        HistoryCleanupDialog(
            settings = cleanupSettings,
            onDismiss = { showCleanupSettings = false },
            onSave = { settings ->
                onSaveCleanupSettings(settings)
                showCleanupSettings = false
            },
        )
    }
}

@Composable
private fun HistoryList(
    history: List<HistoryEntry>,
    drawerOpen: Boolean,
    onBack: () -> Unit,
    onClear: () -> Unit,
    onDelete: (String) -> Unit,
    onOpenCleanupSettings: () -> Unit,
) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    PageHeader("历史记录", onBack) {
        IconButton(onClick = onOpenCleanupSettings) {
            Icon(Icons.Default.Settings, "历史自动清理设置", tint = Color.White)
        }
        if (history.isNotEmpty()) {
            IconButton(onClick = { confirm = true }) {
                Icon(Icons.Default.Delete, "清空历史记录", tint = Color.White)
            }
        }
    }
    if (confirm) {
        ConfirmRemoval("清空历史记录？", "已发送的通知和周期提醒会保留。", "清空",
            dismiss = { confirm = false },
            confirm = {
                onClear()
                confirm = false
            },
        )
    }
    if (history.isEmpty()) {
        EmptyListMessage("暂无历史记录") { Icon(painterResource(R.drawable.ic_history), null) }
    } else {
        val now = produceState(ZonedDateTime.now(), drawerOpen) {
            value = ZonedDateTime.now()
            while (drawerOpen) {
                delay(1_000)
                value = ZonedDateTime.now()
            }
        }
        val today by remember(now) { derivedStateOf { now.value.toLocalDate() } }
        val zone by remember(now) { derivedStateOf { now.value.zone } }
        val historyByDay = remember(history, zone) { groupHistoryByDay(history, zone) }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            for ((date, entries) in historyByDay) {
                item(key = "day-$date") {
                    Text(
                        text = formatHistoryDay(date, today),
                        modifier = Modifier
                            .padding(start = 4.dp, top = 14.dp)
                            .semantics { heading() },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(entries, key = { it.id }) { entry ->
                    HistoryCard(entry = entry, now = now, onDelete = { onDelete(entry.id) })
                }
            }
        }
    }
}

@Composable
private fun HistoryCleanupDialog(
    settings: HistoryCleanupSettings,
    onDismiss: () -> Unit,
    onSave: (HistoryCleanupSettings) -> Unit,
) {
    var enabled by rememberSaveable { mutableStateOf(settings.enabled) }
    var daysText by rememberSaveable { mutableStateOf(settings.retentionDays.toString()) }
    val retentionDays = daysText.toIntOrNull()?.takeIf { it > 0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("历史自动清理", style = MaterialTheme.typography.titleLarge) },
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(value = enabled, role = Role.Switch, onValueChange = { enabled = it }),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("自动清理过期历史", Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = null)
                }
                if (enabled) {
                    OutlinedTextField(
                        modifier = Modifier.fillMaxWidth(),
                        value = daysText,
                        onValueChange = { value ->
                            if (value.all(Char::isDigit)) daysText = value
                        },
                        label = { Text("保留天数") },
                        shape = MaterialTheme.shapes.small,
                        singleLine = true,
                        isError = daysText.isNotEmpty() && retentionDays == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                shape = MaterialTheme.shapes.small,
                onClick = { onSave(HistoryCleanupSettings(enabled, retentionDays ?: settings.retentionDays)) },
                enabled = !enabled || retentionDays != null,
            ) {
                Text("保存")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
