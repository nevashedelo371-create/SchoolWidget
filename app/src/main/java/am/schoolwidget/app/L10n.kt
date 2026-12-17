package am.schoolwidget.app

import am.schoolwidget.app.data.Settings
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Две локали приложения: русская и английская */
class L(private val s: Settings) {
    private val en = s.language == "en"
    private val locale: Locale = if (en) Locale.ENGLISH else Locale("ru")

    fun t(ru: String, eng: String) = if (en) eng else ru

    fun time(min: Int): String {
        val h = min / 60
        val m = (min % 60).toString().padStart(2, '0')
        if (s.use24h) return "${h.toString().padStart(2, '0')}:$m"
        val h12 = if (h % 12 == 0) 12 else h % 12
        return "$h12:$m ${if (h < 12) "AM" else "PM"}"
    }

    fun range(a: Int, b: Int) = "${time(a)} – ${time(b)}"

    fun date(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("d MMMM", locale))
    fun month(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)).replaceFirstChar { it.uppercase() }
    fun weekday(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("EEEE", locale)).replaceFirstChar { it.uppercase() }

    fun day(n: Int) = (if (en) listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    else listOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье"))[n - 1]

    fun short(n: Int) = (if (en) listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
    else listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"))[n - 1]

    fun days(n: Long): String {
        if (en) return if (n == 1L) "1 day" else "$n days"
        val word = when {
            n % 100 in 11L..14L -> "дней"
            n % 10 == 1L -> "день"
            n % 10 in 2L..4L -> "дня"
            else -> "дней"
        }
        return "$n $word"
    }

    fun inDays(n: Long) = when (n) {
        0L -> t("сегодня", "today")
        1L -> t("завтра", "tomorrow")
        else -> t("через ", "in ") + days(n)
    }

    fun duration(min: Int): String {
        val h = min / 60
        val m = min % 60
        return if (h > 0) "$h ${t("ч", "h")} $m ${t("мин", "min")}" else "$m ${t("мин", "min")}"
    }
}
