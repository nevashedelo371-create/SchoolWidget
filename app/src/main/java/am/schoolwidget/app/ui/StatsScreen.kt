package am.schoolwidget.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import am.schoolwidget.app.L
import am.schoolwidget.app.data.AppData
import am.schoolwidget.app.data.MarkType
import am.schoolwidget.app.domain.Engine
import java.time.LocalDate

@Composable
private fun Bar(label: String, value: String, part: Float, color: Color) {
    var target by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(part) { target = part }
    val progress by animateFloatAsState(target, tween(700), label = "bar")
    Row { Text(label, Modifier.weight(1f)); Text(value) }
    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(10.dp), color = color)
    Spacer(Modifier.height(10.dp))
}

@Composable
fun StatsScreen(data: AppData, today: LocalDate) {
    val l = L(data.settings)
    val lessons = data.active.lessons
    val bySubject = lessons.groupBy { it.subject }.toList().sortedByDescending { it.second.size }
    val max = bySubject.maxOfOrNull { it.second.size } ?: 1
    val done = data.homework.count { it.done }
    val remote = data.marks.filter { it.type == MarkType.REMOTE }.sumOf {
        (Engine.date(it.end).toEpochDay() - Engine.date(it.start).toEpochDay() + 1).toInt()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel {
            Header(l.t("Уроки по предметам", "Lessons by subject"))
            if (bySubject.isEmpty()) Text(l.t("Добавьте уроки", "Add lessons"))
            bySubject.forEach { (name, list) ->
                Bar(name, "${list.size} · " + l.duration(list.sumOf { it.end - it.start }), list.size.toFloat() / max, Color(list.first().color))
            }
            if (data.active.weekCount > 1) Text(l.t("Сумма за все чередующиеся недели", "Total across all rotating weeks"))
        }
        Panel {
            Header(l.t("Домашка", "Homework"))
            Bar(
                l.t("Выполнено", "Done"), "$done / ${data.homework.size}",
                if (data.homework.isEmpty()) 0f else done.toFloat() / data.homework.size, MaterialTheme.colorScheme.primary
            )
        }
        Panel {
            Header(l.t("Всего", "Totals"))
            Text(l.t("Пропущено уроков: ", "Missed lessons: ") + data.missed.size)
            Text(l.t("Дней дистанционки: ", "Remote days: ") + remote)
            val vacation = Engine.nextVacation(data, today)
            if (vacation != null) Text(
                l.t("Учебных дней до каникул: ", "School days until vacation: ") + Engine.schoolDays(data, today, Engine.date(vacation.start))
            )
        }
    }
}
