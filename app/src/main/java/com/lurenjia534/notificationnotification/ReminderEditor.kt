package com.lurenjia534.notificationnotification

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val previewDate = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
private val previewYear = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)
private val clockTime = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)

@Composable
internal fun ReminderEditor(
    original: PeriodicReminder?,
    onBack: () -> Unit,
    onSave: (PeriodicReminder) -> Unit,
    onDelete: (PeriodicReminder) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(original?.title.orEmpty()) }
    var content by rememberSaveable { mutableStateOf(original?.content.orEmpty()) }
    var count by rememberSaveable { mutableStateOf((original?.interval ?: 1).toString()) }
    var unit by rememberSaveable { mutableStateOf(original?.unit ?: RepeatUnit.DAY) }
    var at by rememberSaveable {
        mutableStateOf(original?.at ?: LocalDateTime.now().plusMinutes(5).truncatedTo(ChronoUnit.MINUTES))
    }
    var fromCompletion by rememberSaveable { mutableStateOf(original?.fromCompletion ?: false) }
    var more by rememberSaveable { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    val interval = count.toIntOrNull()?.takeIf { it in 1..999 }
    val draft = remember(original, at, interval, unit, fromCompletion) {
        val anchor = if (original?.unit == unit && original.at.toLocalDate() == at.toLocalDate())
            original.anchorDay else at.dayOfMonth
        val base = PeriodicReminder(
            title = "", interval = interval ?: 1, unit = unit, at = at, anchorDay = anchor,
            fromCompletion = fromCompletion, enabled = original?.enabled ?: true,
            refreshAt = original?.refreshAt?.takeIf { original.at == at },
        )
        if (original == null) base else base.copy(id = original.id)
    }

    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        PageHeader(if (original == null) "新建提醒" else "编辑提醒", onBack) {
            HeaderAction("保存") {
                error = when {
                    title.isBlank() -> "请填写提醒事项"
                    interval == null -> "重复间隔应为 1 至 999 的整数"
                    at != original?.at && at < LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES) ->
                        "请选择当前或之后的提醒时间"
                    else -> null
                }
                if (error == null) onSave(draft.copy(title = title.trim(), content = content.trim()))
            }
        }
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Panel {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                    NoteField(title, { title = it.take(100); error = null }, "提醒我做什么？", title = true)
                    NoteField(content, { content = it.take(1000) }, "添加备注（选填）")
                }
            }
            Panel {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    RepeatRow(count, { count = it; error = null }, unit, { unit = it })
                    HorizontalDivider(color = colors.outlineVariant)
                    val label = when {
                        original == null -> "首次提醒"
                        original.active && at == original.at -> "本次提醒"
                        else -> "下次提醒"
                    }
                    DateTimeRow(label, at) { at = it; error = null }
                }
            }
            if (interval != null) {
                val format = if (draft.scheduled(2).year != at.year || at.year != LocalDate.now().year) previewYear else previewDate
                val preview = if (fromCompletion) "完成当天起，${draft.frequency}提醒一次"
                else (0L..2L).joinToString("  ›  ") { draft.scheduled(it).format(format) }
                Text(preview, Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            error?.let { Text(it, color = colors.error) }
            TextButton(onClick = { more = !more }) {
                Text("更多设置")
                Icon(if (more) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null)
            }
            if (more) {
                Panel {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).selectableGroup()) {
                        ModeOption("按计划日期重复", "晚完成也不改变原定日期", !fromCompletion) { fromCompletion = false }
                        HorizontalDivider(color = colors.outlineVariant)
                        ModeOption("从完成当天重新计算", "保留原来的提醒时间", fromCompletion) { fromCompletion = true }
                    }
                }
                if (original != null) {
                    TextButton(onClick = { confirm = true }) { Text("删除提醒", color = colors.error) }
                }
            }
        }
    }
    if (confirm && original != null) {
        ConfirmRemoval("删除「${original.title}」？", "将撤下当前通知并停止后续提醒。", "删除",
            dismiss = { confirm = false }, confirm = { onDelete(original) })
    }
}

@Composable
private fun ScheduleRow(label: String, icon: @Composable () -> Unit, control: @Composable RowScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stack = maxWidth < 304.dp || LocalDensity.current.fontScale > 1.15f
        val caption: @Composable () -> Unit = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                icon()
                Text(label, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (stack) {
            Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                caption()
                Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically, content = control)
            }
        } else {
            Row(Modifier.fillMaxWidth().heightIn(min = 70.dp), verticalAlignment = Alignment.CenterVertically) {
                caption()
                Spacer(Modifier.weight(1f))
                control()
            }
        }
    }
}

@Composable
private fun RepeatRow(count: String, change: (String) -> Unit, unit: RepeatUnit, select: (RepeatUnit) -> Unit) {
    val colors = MaterialTheme.colorScheme
    ScheduleRow("重复", { Icon(painterResource(R.drawable.ic_repeat), null, Modifier.size(19.dp), tint = colors.primary) }) {
        Text("每")
        Spacer(Modifier.width(6.dp))
        BasicTextField(
            value = count,
            onValueChange = { if (it.length <= 3 && it.all { c -> c in '0'..'9' }) change(it) },
            modifier = Modifier.width(50.dp).semantics { contentDescription = "重复间隔" },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center, color = colors.onPrimaryContainer),
            cursorBrush = SolidColor(colors.primary),
            decorationBox = { field ->
                Box(
                    Modifier.height(48.dp).background(colors.primaryContainer, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) { field() }
            },
        )
        Spacer(Modifier.width(6.dp))
        Row(Modifier.selectableGroup().background(colors.surfaceVariant, RoundedCornerShape(12.dp))) {
            for (option in RepeatUnit.values()) {
                val chosen = unit == option
                Surface(
                    color = if (chosen) colors.primary else colors.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Box(
                        Modifier.size(48.dp).selectable(chosen, role = Role.RadioButton) { select(option) },
                        contentAlignment = Alignment.Center,
                    ) { Text(option.label) }
                }
            }
        }
    }
}

@Composable
private fun DateTimeRow(label: String, at: LocalDateTime, change: (LocalDateTime) -> Unit) {
    val context = LocalContext.current
    val dateFormat = if (at.year == LocalDate.now().year) "M月d日 E" else "yyyy年M月d日"
    ScheduleRow(label, { Icon(Icons.Default.DateRange, null, Modifier.size(19.dp), tint = MaterialTheme.colorScheme.primary) }) {
        PickerButton(at.format(DateTimeFormatter.ofPattern(dateFormat, Locale.CHINA))) {
            DatePickerDialog(context, { _, year, month, day ->
                change(LocalDateTime.of(LocalDate.of(year, month + 1, day), at.toLocalTime()))
            }, at.year, at.monthValue - 1, at.dayOfMonth).show()
        }
        Spacer(Modifier.width(6.dp))
        PickerButton(at.format(clockTime)) {
            TimePickerDialog(context, { _, hour, minute ->
                change(LocalDateTime.of(at.toLocalDate(), LocalTime.of(hour, minute)))
            }, at.hour, at.minute, true).show()
        }
    }
}

@Composable
private fun PickerButton(text: String, pick: () -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Box(
            Modifier.clickable(role = Role.Button, onClick = pick).heightIn(min = 48.dp).padding(horizontal = 9.dp),
            contentAlignment = Alignment.Center,
        ) { Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun ModeOption(title: String, note: String, selected: Boolean, select: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = select).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RadioButton(selected, onClick = null)
    }
}
