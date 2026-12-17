package am.schoolwidget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import am.schoolwidget.app.L
import am.schoolwidget.app.data.*
import am.schoolwidget.app.domain.DayKind
import am.schoolwidget.app.domain.Engine
import java.time.LocalDate

private fun kindColor(k: DayKind) = when (k) {
    DayKind.SCHOOL -> Color.Transparent
    DayKind.REMOTE -> Color(0xFF00ACC1)
    DayKind.WEEKEND -> Color(0xFF9E9E9E)
    DayKind.DAY_OFF -> Color(0xFF8E7CC3)
    DayKind.HOLIDAY -> Color(0xFFE0457B)
    DayKind.VACATION -> Color(0xFF43A047)
}

private fun markName(l: L, t: MarkType) = when (t) {
    MarkType.VACATION -> l.t("Каникулы", "Vacation")
    MarkType.HOLIDAY -> l.t("Праздник", "Holiday")
    MarkType.DAY_OFF -> l.t("Выходной", "Day off")
    MarkType.REMOTE -> l.t("Дистант", "Remote")
    MarkType.EVENT -> l.t("Контрольная / событие", "Test / event")
    MarkType.EXTRA_SCHOOL -> l.t("Рабочий выходной", "Extra school day")
}

@Composable
fun CalendarScreen(data: AppData, today: LocalDate, change: Change) {
    val l = L(data.settings)
    var monthText by remember { mutableStateOf(today.withDayOfMonth(1).toString()) }
    val month = LocalDate.parse(monthText)
    var selected by remember { mutableStateOf(today) }
    var adding by remember { mutableStateOf(false) }
    val first = data.settings.firstDay
    val lead = (month.dayOfWeek.value - first + 7) % 7
    val cells: List<LocalDate?> = List(lead) { null } + (1..month.lengthOfMonth()).map { month.withDayOfMonth(it) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { monthText = month.minusMonths(1).toString() }) { Icon(Icons.Default.ChevronLeft, "prev") }
                Text(l.month(month), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { monthText = month.plusMonths(1).toString() }) { Icon(Icons.Default.ChevronRight, "next") }
            }
            Row { (0..6).forEach { Text(l.short((first - 1 + it) % 7 + 1), Modifier.weight(1f), textAlign = TextAlign.Center) } }
            cells.chunked(7).forEach { week ->
                Row {
                    (0..6).forEach { i ->
                        val d = week.getOrNull(i)
                        if (d == null) Spacer(Modifier.weight(1f)) else {
                            val event = data.marks.any { it.type == MarkType.EVENT && Engine.covers(it, d) }
                            val homework = data.homework.any { it.due == d.toString() && !it.done }
                            val shape = RoundedCornerShape(12.dp)
                            Column(
                                Modifier.weight(1f).padding(2.dp).height(48.dp).clip(shape)
                                    .background(kindColor(Engine.kind(data, d)).let { if (it == Color.Transparent) it else it.copy(alpha = 0.35f) })
                                    .border(
                                        if (d == selected) 2.dp else 0.dp,
                                        if (d == selected) MaterialTheme.colorScheme.primary else Color.Transparent, shape
                                    )
                                    .clickable { selected = d },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text("${d.dayOfMonth}", fontWeight = if (d == today) FontWeight.ExtraBold else FontWeight.Normal)
                                Text(
                                    (if (event) "❗" else "") + (if (homework) "•" else ""),
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
            Text(
                l.t("Зелёный — каникулы, розовый — праздник, серый — выходной, голубой — дистант, ❗ — событие, • — домашка",
                    "Green: vacation, pink: holiday, grey: weekend, blue: remote, ❗ event, • homework"),
                style = MaterialTheme.typography.bodySmall
            )
        }

        Header(l.date(selected) + " · " + kindName(l, Engine.kind(data, selected)))
        Engine.marksOn(data, selected).forEach { MarkRow(l, it, change) }
        data.homework.filter { it.due == selected.toString() }.forEach {
            Panel { Text((if (it.done) "✅ " else "📘 ") + it.subject + ": " + it.text) }
        }
        Engine.lessons(data, selected).forEach { LessonCard(l, it) }
        Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) { Text(l.t("＋ Отметить даты", "＋ Mark dates")) }

        Header(l.t("Каникулы и праздники", "Vacations and holidays"))
        val coming = data.marks.filter { !Engine.date(it.end).isBefore(today) }.sortedBy { it.start }
        if (coming.isEmpty()) Panel { Text(l.t("Пока ничего не добавлено", "Nothing added yet")) }
        coming.forEach { MarkRow(l, it, change) }
    }

    if (adding) {
        var type by remember { mutableStateOf(MarkType.VACATION) }
        var title by remember { mutableStateOf("") }
        var start by remember { mutableStateOf(selected) }
        var end by remember { mutableStateOf(selected) }
        Dialog(l, l.t("Отметить даты", "Mark dates"), { adding = false }, {
            change { it.copy(marks = it.marks + DayMark(type = type, start = start.toString(), end = end.toString(), title = title.trim())) }
            adding = false
        }, enabled = !end.isBefore(start)) {
            Chips(MarkType.entries.map { it to markName(l, it) }, type) { type = it }
            Field(l.t("Название", "Title"), title, { title = it })
            DateButton(l, l.t("С", "From"), start) { start = it; if (end.isBefore(it)) end = it }
            DateButton(l, l.t("По", "To"), end) { end = it }
        }
    }
}

@Composable
private fun MarkRow(l: L, m: DayMark, change: Change) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(markName(l, m.type) + if (m.title.isBlank()) "" else ": " + m.title, fontWeight = FontWeight.SemiBold)
                val a = Engine.date(m.start)
                val b = Engine.date(m.end)
                Text(if (a == b) l.date(a) else l.date(a) + " – " + l.date(b))
            }
            IconButton(onClick = { change { d -> d.copy(marks = d.marks.filterNot { it.id == m.id }) } }) {
                Icon(Icons.Default.Delete, l.t("Удалить", "Delete"))
            }
        }
    }
}
