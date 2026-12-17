@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package am.schoolwidget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import am.schoolwidget.app.L
import am.schoolwidget.app.data.AppData
import am.schoolwidget.app.data.Lesson
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

typealias Change = ((AppData) -> AppData) -> Unit

@Composable
fun Header(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(top = 8.dp, bottom = 2.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Card(
        modifier.fillMaxWidth().clip(shape).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape
    ) { Column(Modifier.padding(16.dp), content = content) }
}

@Composable
fun LessonCard(
    l: L, lesson: Lesson, modifier: Modifier = Modifier, active: Boolean = false, missed: Boolean = false,
    onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}
) {
    Panel(modifier, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp, 46.dp).clip(RoundedCornerShape(3.dp)).background(Color(lesson.color)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(lesson.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(l.range(lesson.start, lesson.end), style = MaterialTheme.typography.bodyMedium)
                val extra = listOfNotNull(
                    lesson.room.takeIf { it.isNotBlank() }?.let { l.t("каб. ", "room ") + it },
                    lesson.teacher.takeIf { it.isNotBlank() },
                    l.t("идёт сейчас", "in progress").takeIf { active },
                    l.t("пропущен", "missed").takeIf { missed }
                ).joinToString(" · ")
                if (extra.isNotEmpty()) Text(
                    extra, style = MaterialTheme.typography.bodySmall,
                    color = if (missed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            trailing()
        }
    }
}

@Composable
fun Dialog(l: L, title: String, onDismiss: () -> Unit, onSave: (() -> Unit)?, enabled: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp), content = content) },
        confirmButton = {
            if (onSave != null) TextButton(onClick = onSave, enabled = enabled) { Text(l.t("Сохранить", "Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(l.t("Отмена", "Cancel")) } }
    )
}

@Composable
fun Field(label: String, value: String, onChange: (String) -> Unit, single: Boolean = true) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = single)
}

@Composable
fun <T> Chips(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) })
        }
    }
}

@Composable
fun Colors(selected: Long, onSelect: (Long) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Palettes.subjects.forEach { c ->
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(Color(c)).clickable { onSelect(c) },
                contentAlignment = Alignment.Center
            ) { if (c == selected) Text("✓", color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

@Composable
fun TimeButton(l: L, label: String, minutes: Int, modifier: Modifier = Modifier, onChange: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = modifier) { Text("$label: ${l.time(minutes)}") }
    if (open) {
        val state = rememberTimePickerState(minutes / 60, minutes % 60, true)
        Dialog(l, label, { open = false }, { onChange(state.hour * 60 + state.minute); open = false }) {
            TimeInput(state)
        }
    }
}

@Composable
fun DateButton(l: L, label: String, date: LocalDate, onChange: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text("$label: ${l.date(date)} ${date.year}") }
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    open = false
                }) { Text("OK") }
            }
        ) { DatePicker(state) }
    }
}
