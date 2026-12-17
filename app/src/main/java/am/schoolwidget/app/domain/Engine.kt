package am.schoolwidget.app.domain

import am.schoolwidget.app.data.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

enum class DayKind { SCHOOL, REMOTE, WEEKEND, DAY_OFF, HOLIDAY, VACATION }

data class Next(val date: LocalDate, val lesson: Lesson)

data class Status(
    val today: List<Lesson>,
    val current: Lesson?,
    val next: Next?,
    val remaining: Int,
    val dayEnd: Int?
)

object Engine {
    fun date(s: String): LocalDate = LocalDate.parse(s)

    fun covers(m: DayMark, d: LocalDate) = !d.isBefore(date(m.start)) && !d.isAfter(date(m.end))

    fun marksOn(data: AppData, d: LocalDate) = data.marks.filter { covers(it, d) }

    /** Приоритет: каникулы, праздник, выходной вручную, рабочий выходной, выходные, дистант */
    fun kind(data: AppData, d: LocalDate): DayKind {
        val types = marksOn(data, d).map { it.type }.toSet()
        return when {
            MarkType.VACATION in types -> DayKind.VACATION
            MarkType.HOLIDAY in types -> DayKind.HOLIDAY
            MarkType.DAY_OFF in types -> DayKind.DAY_OFF
            MarkType.EXTRA_SCHOOL !in types && d.dayOfWeek.value in data.settings.weekend ->
                if (MarkType.REMOTE in types) DayKind.REMOTE else DayKind.WEEKEND
            MarkType.REMOTE in types -> DayKind.REMOTE
            else -> DayKind.SCHOOL
        }
    }

    fun isSchool(k: DayKind) = k == DayKind.SCHOOL || k == DayKind.REMOTE

    private fun monday(d: LocalDate) = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun weekIndex(s: Schedule, d: LocalDate): Int {
        if (s.weekCount <= 1) return 0
        val weeks = ChronoUnit.WEEKS.between(monday(date(s.anchor)), monday(d))
        return Math.floorMod(weeks, s.weekCount.toLong()).toInt()
    }

    fun lessons(data: AppData, d: LocalDate): List<Lesson> {
        if (!isSchool(kind(data, d))) return emptyList()
        val s = data.active
        val w = weekIndex(s, d)
        return s.lessons.filter { it.day == d.dayOfWeek.value && it.week == w }.sortedBy { it.start }
    }

    fun status(data: AppData, now: LocalDateTime): Status {
        val d = now.toLocalDate()
        val t = now.hour * 60 + now.minute
        val today = lessons(data, d)
        val current = today.firstOrNull { t >= it.start && t < it.end }
        var next = today.firstOrNull { it.start > t }?.let { Next(d, it) }
        var i = 1L
        while (next == null && i <= 180) {
            val day = d.plusDays(i)
            next = lessons(data, day).firstOrNull()?.let { Next(day, it) }
            i++
        }
        return Status(today, current, next, today.count { it.end > t }, today.maxOfOrNull { it.end })
    }

    /** Ближайший неучебный день начиная с сегодня (без каникул это выходной или праздник) */
    fun nextDayOff(data: AppData, from: LocalDate): LocalDate? =
        (0L..60L).map { from.plusDays(it) }.firstOrNull { !isSchool(kind(data, it)) }

    fun currentVacation(data: AppData, d: LocalDate): DayMark? =
        data.marks.filter { it.type == MarkType.VACATION && covers(it, d) }.maxByOrNull { it.end }

    fun nextVacation(data: AppData, d: LocalDate): DayMark? =
        data.marks.filter { it.type == MarkType.VACATION && date(it.start).isAfter(d) }.minByOrNull { it.start }

    /** Учебные дни в промежутке [from, until) */
    fun schoolDays(data: AppData, from: LocalDate, until: LocalDate): Int {
        var d = from
        var n = 0
        var guard = 0
        while (d.isBefore(until) && guard < 800) {
            if (isSchool(kind(data, d))) n++
            d = d.plusDays(1)
            guard++
        }
        return n
    }

    fun upcomingHomework(data: AppData): List<Homework> =
        data.homework.filter { !it.done }.sortedBy { it.due }

    /** Время урока с номером index (с нуля) по настройкам звонков */
    fun slot(s: Settings, index: Int): Pair<Int, Int> {
        var start = s.firstLessonStart
        for (i in 0 until index) start += s.lessonLength + (s.breaks.getOrNull(i) ?: s.breaks.lastOrNull() ?: 10)
        return start.coerceAtMost(1438) to (start + s.lessonLength).coerceAtMost(1439)
    }

    /** Переставляет все уроки по настройкам звонков */
    fun applyBells(schedule: Schedule, s: Settings): Schedule = schedule.copy(
        lessons = schedule.lessons.groupBy { it.day to it.week }.values.flatMap { day ->
            day.sortedBy { it.start }.mapIndexed { i, l ->
                val (a, b) = slot(s, i)
                l.copy(start = a, end = b)
            }
        }
    )

    fun copyDay(schedule: Schedule, fromDay: Int, fromWeek: Int, toDay: Int, toWeek: Int): Schedule {
        if (fromDay == toDay && fromWeek == toWeek) return schedule
        val copies = schedule.lessons.filter { it.day == fromDay && it.week == fromWeek }
            .map { it.copy(id = newId(), day = toDay, week = toWeek) }
        return schedule.copy(lessons = schedule.lessons.filterNot { it.day == toDay && it.week == toWeek } + copies)
    }
}
