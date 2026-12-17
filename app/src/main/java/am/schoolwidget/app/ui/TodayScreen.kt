package am.schoolwidget.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import am.schoolwidget.app.L
import am.schoolwidget.app.data.AppData
import am.schoolwidget.app.domain.DayKind
import am.schoolwidget.app.domain.Engine
import java.time.Duration
import java.time.LocalDateTime

fun kindName(l: L, k: DayKind) = when (k) {
    DayKind.SCHOOL -> l.t("Учебный день", "School day")
    DayKind.REMOTE -> l.t("Дистанционное обучение", "Remote learning")
    DayKind.WEEKEND -> l.t("Выходной", "Weekend")
    DayKind.DAY_OFF -> l.t("Дополнительный выходной", "Extra day off")
    DayKind.HOLIDAY -> l.t("Праздник", "Holiday")
    DayKind.VACATION -> l.t("Каникулы", "Vacation")
}

@Composable
fun TodayScreen(data: AppData, now: LocalDateTime, change: Change, open: (Int) -> Unit) {
    val l = L(data.settings)
    val today = now.toLocalDate()
    val status = Engine.status(data, now)
    val pair = Palettes.all[data.settings.palette.coerceIn(0, Palettes.all.lastIndex)]
    val homework = Engine.upcomingHomework(data).take(3)

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(pair.first, pair.second)))
                    .padding(20.dp).animateContentSize()
            ) {
                Text(l.weekday(today), color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(l.date(today) + " · " + kindName(l, Engine.kind(data, today)), color = Color.White)
                Spacer(Modifier.height(16.dp))
                val current = status.current
                val next = status.next
                if (current != null) {
                    val end = today.atStartOfDay().plusMinutes(current.end.toLong())
                    Text(l.t("Сейчас: ", "Now: ") + current.subject, color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Text(l.t("до конца урока ", "lesson ends in ") + clock(now, end), color = Color.White)
                }
                if (next != null) {
                    val start = next.date.atStartOfDay().plusMinutes(next.lesson.start.toLong())
                    val days = next.date.toEpochDay() - today.toEpochDay()
                    Spacer(Modifier.height(8.dp))
                    Text(l.t("Следующий: ", "Next: ") + next.lesson.subject, color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (days == 0L) l.t("начнётся через ", "starts in ") + clock(now, start)
                        else l.inDays(days) + ", " + l.time(next.lesson.start),
                        color = Color.White
                    )
                } else if (current == null) {
                    Text(l.t("Добавьте первый урок во вкладке «Уроки»", "Add your first lesson in the Lessons tab"), color = Color.White)
                }
                val end = status.dayEnd
                if (status.remaining > 0 && end != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        l.t("Осталось уроков: ", "Lessons left: ") + status.remaining + " · " +
                            l.t("до конца дня ", "day ends in ") +
                            l.duration((end - now.hour * 60 - now.minute).coerceAtLeast(0)),
                        color = Color.White, fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val off = Engine.nextDayOff(data, today)
                Panel(Modifier.weight(1f), { open(2) }) {
                    Text(l.t("Выходной", "Day off"), style = MaterialTheme.typography.labelLarge)
                    Text(off?.let { l.inDays(it.toEpochDay() - today.toEpochDay()) } ?: "—", style = MaterialTheme.typography.titleLarge)
                }
                val vacation = Engine.nextVacation(data, today)
                val active = Engine.currentVacation(data, today)
                Panel(Modifier.weight(1f), { open(2) }) {
                    Text(l.t("Каникулы", "Vacation"), style = MaterialTheme.typography.labelLarge)
                    Text(
                        when {
                            active != null -> l.t("идут!", "now!")
                            vacation != null -> l.inDays(Engine.date(vacation.start).toEpochDay() - today.toEpochDay())
                            else -> l.t("указать", "set dates")
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (active == null && vacation != null) Text(
                        l.t("учебных дней: ", "school days: ") + Engine.schoolDays(data, today, Engine.date(vacation.start)),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        item { Header(l.t("Расписание на сегодня", "Today's lessons")) }
        if (status.today.isEmpty()) item { Panel { Text(l.t("Сегодня уроков нет", "No lessons today")) } }
        items(status.today, key = { it.id }) { lesson ->
            val key = "$today|${lesson.id}"
            val missed = key in data.missed
            LessonCard(l, lesson, Modifier.animateItem(), active = status.current?.id == lesson.id, missed = missed, trailing = {
                TextButton(onClick = {
                    change { it.copy(missed = if (key in it.missed) it.missed - key else it.missed + key) }
                }) { Text(if (missed) l.t("Был", "Undo") else l.t("Пропуск", "Missed")) }
            })
        }
        item { Header(l.t("Домашние задания", "Homework")) }
        if (homework.isEmpty()) item { Panel(onClick = { open(3) }) { Text(l.t("Заданий нет", "No homework")) } }
        items(homework, key = { it.id }) { h ->
            Panel(onClick = { open(3) }) {
                Text(h.subject + " · " + l.date(Engine.date(h.due)), fontWeight = FontWeight.SemiBold)
                Text(h.text)
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

private fun clock(from: LocalDateTime, to: LocalDateTime): String {
    val s = Duration.between(from, to).seconds.coerceAtLeast(0)
    return "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60)
}
