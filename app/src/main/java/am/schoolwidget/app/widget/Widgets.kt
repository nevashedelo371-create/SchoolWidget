package am.schoolwidget.app.widget

import android.content.Context
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import am.schoolwidget.app.L
import am.schoolwidget.app.R
import am.schoolwidget.app.data.AppData
import am.schoolwidget.app.data.Lesson
import am.schoolwidget.app.data.Store
import am.schoolwidget.app.domain.Engine
import am.schoolwidget.app.ui.MainActivity
import am.schoolwidget.app.ui.Palettes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

internal class W(val data: AppData, val now: LocalDateTime) {
    val l = L(data.settings)
    private val dark = data.settings.widgetTheme != "light"
    val accent = Palettes.all[data.settings.palette.coerceIn(0, Palettes.all.lastIndex)].first
    val bg = when (data.settings.widgetTheme) {
        "light" -> Color.White
        "accent" -> accent
        "amoled" -> Color.Black
        else -> Color(0xFF171A29)
    }.copy(alpha = data.settings.widgetOpacity)
    val fg = if (dark) Color.White else Color(0xFF15172A)
    val dim = fg.copy(alpha = 0.7f)
    val today: LocalDate = now.toLocalDate()

    fun style(size: Int, color: Color = fg, bold: Boolean = false) = TextStyle(
        color = ColorProvider(color),
        fontSize = (size * data.settings.textScale).sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
    )
}

abstract class BaseWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = Store.read(context)
        provideContent {
            val data by Store.flow(context).collectAsState(initial)
            val tick by Widgets.tick.collectAsState()
            Frame(W(data, LocalDateTime.now().plusNanos(tick % 2)), context)
        }
    }

    @Composable
    private fun Frame(w: W, context: Context) {
        Column(
            modifier = GlanceModifier.fillMaxSize().background(w.bg).cornerRadius(22.dp)
                .padding(12.dp).clickable(actionStartActivity<MainActivity>())
        ) { Content(w, context) }
    }

    @Composable
    internal abstract fun Content(w: W, context: Context)
}

@Composable
private fun Title(w: W, text: String) {
    Text(text, style = w.style(13, w.dim, true), maxLines = 1)
    Spacer(GlanceModifier.height(6.dp))
}

@Composable
private fun LessonRow(w: W, lesson: Lesson) {
    Row(GlanceModifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(GlanceModifier.width(4.dp).height(30.dp).background(Color(lesson.color)).cornerRadius(2.dp)) {}
        Spacer(GlanceModifier.width(8.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(lesson.subject, style = w.style(14, bold = true), maxLines = 1)
            val room = if (lesson.room.isBlank()) "" else " · " + lesson.room
            Text(w.l.range(lesson.start, lesson.end) + room, style = w.style(11, w.dim), maxLines = 1)
        }
    }
}

/** Живой обратный отсчёт: тикает сам, не тратя батарею на перерисовку виджета */
@Composable
private fun Countdown(w: W, context: Context, target: LocalDateTime) {
    val millis = Duration.between(LocalDateTime.now(), target).toMillis()
    val views = RemoteViews(context.packageName, R.layout.widget_chronometer)
    views.setChronometer(R.id.chrono, SystemClock.elapsedRealtime() + millis, null, true)
    views.setChronometerCountDown(R.id.chrono, true)
    views.setTextColor(R.id.chrono, w.fg.toArgb())
    AndroidRemoteViews(views)
}

class TodayWidget : BaseWidget() {
    @Composable
    internal override fun Content(w: W, context: Context) {
        val lessons = Engine.lessons(w.data, w.today)
        Title(w, w.l.weekday(w.today) + ", " + w.l.date(w.today))
        if (lessons.isEmpty()) Text(w.l.t("Сегодня уроков нет 🎉", "No lessons today 🎉"), style = w.style(15, bold = true))
        else LazyColumn { items(lessons) { LessonRow(w, it) } }
    }
}

class NextWidget : BaseWidget() {
    @Composable
    internal override fun Content(w: W, context: Context) {
        val st = Engine.status(w.data, w.now)
        val next = st.next
        Title(w, w.l.t("Следующий урок", "Next lesson"))
        if (next == null) {
            Text(w.l.t("Добавьте уроки", "Add lessons"), style = w.style(15, bold = true))
            return
        }
        Text(next.lesson.subject, style = w.style(20, bold = true), maxLines = 2)
        val days = next.date.toEpochDay() - w.today.toEpochDay()
        Text(
            (if (days > 0) w.l.inDays(days) + ", " else "") + w.l.time(next.lesson.start) +
                if (next.lesson.room.isBlank()) "" else " · " + next.lesson.room,
            style = w.style(12, w.dim)
        )
        if (days == 0L) Countdown(w, context, w.today.atStartOfDay().plusMinutes(next.lesson.start.toLong()))
    }
}

class WeekWidget : BaseWidget() {
    @Composable
    internal override fun Content(w: W, context: Context) {
        val first = w.data.settings.firstDay
        val start = w.today.minusDays(((w.today.dayOfWeek.value - first + 7) % 7).toLong())
        val days = (0L..6L).map { start.plusDays(it) }
        Title(w, w.l.t("Неделя", "Week"))
        LazyColumn {
            items(days) { d ->
                val lessons = Engine.lessons(w.data, d)
                Row(GlanceModifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Text(
                        w.l.short(d.dayOfWeek.value),
                        modifier = GlanceModifier.width(30.dp),
                        style = w.style(13, if (d == w.today) w.accent else w.fg, true)
                    )
                    Text(
                        if (lessons.isEmpty()) "—" else lessons.joinToString(" · ") { it.subject },
                        modifier = GlanceModifier.defaultWeight(), style = w.style(12), maxLines = 3
                    )
                }
            }
        }
    }
}

class WeekendWidget : BaseWidget() {
    @Composable
    internal override fun Content(w: W, context: Context) {
        val off = Engine.nextDayOff(w.data, w.today)
        Title(w, w.l.t("Выходные", "Day off"))
        if (off == null) Text("—", style = w.style(24, bold = true))
        else {
            val n = off.toEpochDay() - w.today.toEpochDay()
            Text(if (n == 0L) w.l.t("Отдыхаем!", "Enjoy!") else w.l.days(n), style = w.style(24, bold = true))
            Text(w.l.weekday(off) + ", " + w.l.date(off), style = w.style(12, w.dim))
        }
    }
}

class VacationWidget : BaseWidget() {
    @Composable
    internal override fun Content(w: W, context: Context) {
        val now = Engine.currentVacation(w.data, w.today)
        val next = Engine.nextVacation(w.data, w.today)
        Title(w, w.l.t("Каникулы", "Holidays"))
        when {
            now != null -> {
                Text(w.l.t("Уже идут! 🏖", "Right now! 🏖"), style = w.style(20, bold = true))
                Text(w.l.t("до ", "until ") + w.l.date(Engine.date(now.end)), style = w.style(12, w.dim))
            }
            next != null -> {
                val start = Engine.date(next.start)
                Text(w.l.days(start.toEpochDay() - w.today.toEpochDay()), style = w.style(24, bold = true))
                Text(
                    w.l.t("учебных дней: ", "school days: ") + Engine.schoolDays(w.data, w.today, start),
                    style = w.style(12, w.dim)
                )
                Text(next.title, style = w.style(12, w.dim), maxLines = 1)
            }
            else -> Text(w.l.t("Добавьте даты в календаре", "Add dates in the calendar"), style = w.style(13))
        }
    }
}

class HomeworkWidget : BaseWidget() {
    @Composable
    internal override fun Content(w: W, context: Context) {
        val list = Engine.upcomingHomework(w.data)
        Title(w, w.l.t("Домашка", "Homework"))
        if (list.isEmpty()) Text(w.l.t("Всё сделано ✅", "All done ✅"), style = w.style(15, bold = true))
        else LazyColumn {
            items(list) { h ->
                Column(GlanceModifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    val late = Engine.date(h.due).isBefore(w.today)
                    Text(
                        h.subject + " · " + w.l.date(Engine.date(h.due)),
                        style = w.style(13, if (late) Color(0xFFFF6B6B) else w.fg, true), maxLines = 1
                    )
                    Text(h.text, style = w.style(12, w.dim), maxLines = 2)
                }
            }
        }
    }
}

class MiniWidget : BaseWidget() {
    @Composable
    internal override fun Content(w: W, context: Context) {
        val st = Engine.status(w.data, w.now)
        val lesson = st.current ?: st.next?.lesson
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(GlanceModifier.size(10.dp).cornerRadius(5.dp).background(lesson?.let { Color(it.color) } ?: w.accent)) {}
            Spacer(GlanceModifier.width(8.dp))
            Column {
                Text(lesson?.subject ?: w.l.t("Нет уроков", "No lessons"), style = w.style(14, bold = true), maxLines = 1)
                if (lesson != null) {
                    val date = st.next?.date
                    val prefix = when {
                        st.current != null -> w.l.t("идёт до ", "until ") + w.l.time(lesson.end)
                        date != null && date != w.today -> w.l.short(date.dayOfWeek.value) + " " + w.l.time(lesson.start)
                        else -> w.l.time(lesson.start)
                    }
                    Text(prefix, style = w.style(11, w.dim), maxLines = 1)
                }
            }
        }
    }
}

class TodayReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = TodayWidget() }
class NextReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = NextWidget() }
class WeekReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = WeekWidget() }
class WeekendReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = WeekendWidget() }
class VacationReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = VacationWidget() }
class HomeworkReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = HomeworkWidget() }
class MiniReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = MiniWidget() }

object Widgets {
    val tick = MutableStateFlow(0L)

    suspend fun refresh(context: Context) {
        tick.update { it + 1 }
        listOf(TodayWidget(), NextWidget(), WeekWidget(), WeekendWidget(), VacationWidget(), HomeworkWidget(), MiniWidget())
            .forEach { it.updateAll(context) }
    }
}
