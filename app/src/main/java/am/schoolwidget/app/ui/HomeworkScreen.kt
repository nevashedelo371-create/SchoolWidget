package am.schoolwidget.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import am.schoolwidget.app.L
import am.schoolwidget.app.data.AppData
import am.schoolwidget.app.data.Homework
import am.schoolwidget.app.domain.Engine
import java.time.LocalDate

@Composable
fun HomeworkScreen(data: AppData, today: LocalDate, change: Change) {
    val l = L(data.settings)
    var showDone by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Homework?>(null) }
    val list = data.homework.filter { it.done == showDone }.sortedBy { it.due }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Chips(listOf(false to l.t("Нужно сделать", "To do"), true to l.t("Сделано", "Done")), showDone) { showDone = it }
            Button(
                onClick = { editing = Homework(subject = "", text = "", due = today.plusDays(1).toString()) },
                modifier = Modifier.fillMaxWidth()
            ) { Text(l.t("＋ Добавить задание", "＋ Add homework")) }
        }
        if (list.isEmpty()) item { Panel { Text(l.t("Здесь пусто", "Nothing here")) } }
        items(list, key = { it.id }) { h ->
            Panel(Modifier.animateItem(), { editing = h }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(h.done, { checked ->
                        change { d -> d.copy(homework = d.homework.map { if (it.id == h.id) it.copy(done = checked) else it }) }
                    })
                    Column(Modifier.weight(1f)) {
                        Text(h.subject, fontWeight = FontWeight.Bold)
                        Text(h.text, textDecoration = if (h.done) TextDecoration.LineThrough else null)
                        val due = Engine.date(h.due)
                        val late = !h.done && due.isBefore(today)
                        Text(
                            l.date(due) + if (late) l.t(" · просрочено", " · overdue") else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { change { d -> d.copy(homework = d.homework.filterNot { it.id == h.id }) } }) {
                        Icon(Icons.Default.Delete, l.t("Удалить", "Delete"))
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    editing?.let { h ->
        var subject by remember(h.id) { mutableStateOf(h.subject) }
        var text by remember(h.id) { mutableStateOf(h.text) }
        var due by remember(h.id) { mutableStateOf(Engine.date(h.due)) }
        val subjects = data.active.lessons.map { it.subject }.distinct()
        Dialog(l, l.t("Домашнее задание", "Homework"), { editing = null }, {
            val saved = h.copy(subject = subject.trim(), text = text.trim(), due = due.toString())
            change { d -> d.copy(homework = d.homework.filterNot { it.id == h.id } + saved) }
            editing = null
        }, enabled = subject.isNotBlank() && text.isNotBlank()) {
            if (subjects.isNotEmpty()) Chips(subjects.map { it to it }, subject) { subject = it }
            Field(l.t("Предмет", "Subject"), subject, { subject = it })
            Field(l.t("Что задано", "Task"), text, { text = it }, single = false)
            DateButton(l, l.t("Сдать", "Due"), due) { due = it }
        }
    }
}
