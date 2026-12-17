@file:OptIn(ExperimentalMaterial3Api::class)

package am.schoolwidget.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import am.schoolwidget.app.L
import am.schoolwidget.app.data.*
import am.schoolwidget.app.domain.Engine
import java.time.LocalDate

@Composable
fun ScheduleScreen(data: AppData, today: LocalDate, change: Change) {
    val l = L(data.settings)
    val schedule = data.active
    val first = data.settings.firstDay
    val days = (0..6).map { (first - 1 + it) % 7 + 1 }
    var day by remember { mutableIntStateOf(today.dayOfWeek.value) }
    var pickedWeek by remember(schedule.id) { mutableIntStateOf(Engine.weekIndex(schedule, today)) }
    val week = pickedWeek.coerceIn(0, schedule.weekCount - 1)
    var editing by remember { mutableStateOf<Lesson?>(null) }
    var copying by remember { mutableStateOf(false) }
    var manage by remember { mutableStateOf(false) }

    val lessons = schedule.lessons.filter { it.day == day && it.week == week }.sortedBy { it.start }

    Column(Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = days.indexOf(day), edgePadding = 12.dp) {
            days.forEach { d -> Tab(selected = d == day, onClick = { day = d }, text = { Text(l.short(d)) }) }
        }
        LazyColumn(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { manage = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(schedule.name + " · " + l.t("настроить", "manage"))
                }
                if (schedule.weekCount > 1) Chips(
                    (0 until schedule.weekCount).map { it to l.t("Неделя ", "Week ") + (it + 1) }, week
                ) { pickedWeek = it }
                Header(l.day(day))
            }
            if (lessons.isEmpty()) item { Panel { Text(l.t("Пока нет уроков", "No lessons yet")) } }
            items(lessons, key = { it.id }) { lesson ->
                val index = lessons.indexOf(lesson)
                Column(Modifier.animateItem()) {
                    if (index > 0) {
                        val gap = lesson.start - lessons[index - 1].end
                        if (gap > 0) Text(l.t("Перемена ", "Break ") + l.duration(gap), style = MaterialTheme.typography.labelMedium)
                    }
                    LessonCard(l, lesson, onClick = { editing = lesson }, trailing = {
                        IconButton(onClick = {
                            change { d -> d.withActive(d.active.copy(lessons = d.active.lessons.filterNot { it.id == lesson.id })) }
                        }) { Icon(Icons.Default.Delete, l.t("Удалить", "Delete")) }
                    })
                }
            }
            item {
                Button(onClick = {
                    val (slotStart, slotEnd) = Engine.slot(data.settings, lessons.size)
                    val lastEnd = lessons.maxOfOrNull { it.end } ?: 0
                    val start = if (slotStart >= lastEnd) slotStart else (lastEnd + 10).coerceAtMost(1438)
                    val end = if (slotStart >= lastEnd) slotEnd else (start + data.settings.lessonLength).coerceAtMost(1439)
                    editing = Lesson(day = day, week = week, subject = "", start = start, end = end)
                }, modifier = Modifier.fillMaxWidth()) { Text(l.t("＋ Добавить урок", "＋ Add lesson")) }
                if (lessons.size >= data.settings.lessonsPerDay) Text(
                    l.t("Уроков не меньше обычного числа за день", "The usual number of lessons is reached"),
                    style = MaterialTheme.typography.bodySmall
                )
                if (lessons.isNotEmpty()) OutlinedButton(onClick = { copying = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(l.t("Копировать день…", "Copy this day…"))
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    editing?.let { lesson ->
        LessonDialog(data, lesson, { editing = null }) { saved ->
            change { d ->
                val s = d.active
                val others = s.lessons.filterNot { it.id == saved.id }
                    // Один предмет — один цвет во всём расписании
                    .map { if (it.subject.equals(saved.subject, true)) it.copy(color = saved.color) else it }
                d.withActive(s.copy(lessons = others + saved))
            }
            editing = null
        }
    }

    if (copying) {
        var toDay by remember { mutableIntStateOf(day % 7 + 1) }
        var toWeek by remember { mutableIntStateOf(week) }
        Dialog(l, l.t("Копировать в…", "Copy to…"), { copying = false }, {
            change { d -> d.withActive(Engine.copyDay(d.active, day, week, toDay, toWeek)) }
            copying = false
        }, enabled = toDay != day || toWeek != week) {
            Chips(days.map { it to l.short(it) }, toDay) { toDay = it }
            if (schedule.weekCount > 1) Chips((0 until schedule.weekCount).map { it to l.t("Неделя ", "Week ") + (it + 1) }, toWeek) { toWeek = it }
            Text(l.t("Уроки выбранного дня будут заменены.", "Lessons on that day will be replaced."))
        }
    }

    if (manage) {
        var name by remember(schedule.id) { mutableStateOf(schedule.name) }
        Dialog(l, l.t("Расписания", "Schedules"), { manage = false }, {
            change { d -> d.withActive(d.active.copy(name = name.ifBlank { d.active.name })) }
            manage = false
        }) {
            Chips(data.schedules.map { it.id to it.name }, schedule.id) { id -> change { it.copy(activeId = id) } }
            Field(l.t("Название", "Name"), name, { name = it })
            Text(l.t("Чередование недель", "Week rotation"))
            Chips((1..4).map { it to "$it" }, schedule.weekCount) { n -> change { it.withActive(it.active.copy(weekCount = n)) } }
            if (schedule.weekCount > 1) {
                Text(l.t("Эта неделя по счёту:", "This week is number:"))
                Chips((0 until schedule.weekCount).map { it to "${it + 1}" }, Engine.weekIndex(schedule, today)) { n ->
                    change { it.withActive(it.active.copy(anchor = today.minusWeeks(n.toLong()).toString())) }
                    pickedWeek = n
                }
            }
            OutlinedButton(onClick = {
                change { it.withActive(Schedule(name = l.t("Расписание ", "Schedule ") + (it.schedules.size + 1), anchor = today.toString())) }
                manage = false
            }) { Text(l.t("＋ Новое расписание", "＋ New schedule")) }
            OutlinedButton(onClick = { change { it.withActive(Engine.applyBells(it.active, it.settings)) } }) {
                Text(l.t("Расставить время по звонкам", "Apply bell times"))
            }
            if (data.schedules.size > 1) TextButton(onClick = {
                change { d ->
                    val rest = d.schedules.filterNot { it.id == d.activeId }
                    d.copy(schedules = rest, activeId = rest.first().id)
                }
                manage = false
            }) { Text(l.t("Удалить это расписание", "Delete this schedule"), color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun LessonDialog(data: AppData, lesson: Lesson, onDismiss: () -> Unit, onSave: (Lesson) -> Unit) {
    val l = L(data.settings)
    var subject by remember { mutableStateOf(lesson.subject) }
    var room by remember { mutableStateOf(lesson.room) }
    var teacher by remember { mutableStateOf(lesson.teacher) }
    var color by remember { mutableStateOf(lesson.color) }
    var start by remember { mutableIntStateOf(lesson.start) }
    var end by remember { mutableIntStateOf(lesson.end) }
    val known = data.active.lessons.distinctBy { it.subject.lowercase() }

    Dialog(l, l.t("Урок", "Lesson"), onDismiss, {
        onSave(lesson.copy(subject = subject.trim(), room = room.trim(), teacher = teacher.trim(), color = color, start = start, end = end))
    }, enabled = subject.isNotBlank() && end > start) {
        Field(l.t("Предмет", "Subject"), subject, { subject = it })
        if (known.isNotEmpty()) Chips(known.map { it.subject to it.subject }, subject) { name ->
            val k = known.first { it.subject == name }
            subject = k.subject; room = k.room; teacher = k.teacher; color = k.color
        }
        Field(l.t("Кабинет", "Room"), room, { room = it })
        Field(l.t("Учитель", "Teacher"), teacher, { teacher = it })
        TimeButton(l, l.t("Начало", "Start"), start, Modifier.fillMaxWidth()) {
            val length = end - start
            start = it
            end = (it + length).coerceAtMost(1439)
        }
        TimeButton(l, l.t("Конец", "End"), end, Modifier.fillMaxWidth()) { end = it }
        if (end <= start) Text(l.t("Конец должен быть позже начала", "End must be after start"), color = MaterialTheme.colorScheme.error)
        Colors(color) { color = it }
    }
}
