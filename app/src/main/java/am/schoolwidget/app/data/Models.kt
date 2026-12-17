package am.schoolwidget.app.data

import kotlinx.serialization.Serializable
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

/** day: 1 = понедельник ... 7 = воскресенье; week: 0..weekCount-1; start/end: минуты от полуночи */
@Serializable
data class Lesson(
    val id: String = newId(),
    val day: Int,
    val week: Int = 0,
    val subject: String,
    val color: Long = 0xFF5B6CFF,
    val room: String = "",
    val teacher: String = "",
    val start: Int,
    val end: Int
)

@Serializable
data class Schedule(
    val id: String = newId(),
    val name: String = "Моё расписание",
    val weekCount: Int = 1,
    /** Любая дата недели №1 (ISO) */
    val anchor: String = "2026-09-01",
    val lessons: List<Lesson> = emptyList()
)

@Serializable
enum class MarkType { VACATION, HOLIDAY, DAY_OFF, REMOTE, EVENT, EXTRA_SCHOOL }

@Serializable
data class DayMark(
    val id: String = newId(),
    val type: MarkType,
    val start: String,
    val end: String,
    val title: String = ""
)

@Serializable
data class Homework(
    val id: String = newId(),
    val subject: String,
    val text: String,
    val due: String,
    val done: Boolean = false
)

@Serializable
data class Settings(
    val language: String = "ru",
    val theme: String = "system",
    val amoled: Boolean = false,
    val dynamicColor: Boolean = false,
    val palette: Int = 0,
    val background: Int = 1,
    val backgroundImage: String = "",
    val textScale: Float = 1f,
    val widgetOpacity: Float = 0.92f,
    val widgetTheme: String = "dark",
    val firstDay: Int = 1,
    val use24h: Boolean = true,
    val weekend: List<Int> = listOf(6, 7),
    val firstLessonStart: Int = 8 * 60 + 30,
    val lessonLength: Int = 45,
    val breaks: List<Int> = listOf(10, 20, 20, 10, 10, 10, 10),
    val lessonsPerDay: Int = 7,
    val notifications: Boolean = true,
    val notifyLesson: Boolean = true,
    val notifyBeforeMin: Int = 5,
    val notifyHomework: Boolean = true,
    val notifyPrepare: Boolean = true,
    val notifyVacation: Boolean = true,
    val eveningTime: Int = 19 * 60
)

@Serializable
data class AppData(
    val version: Int = 1,
    val schedules: List<Schedule> = listOf(Schedule(id = "main")),
    val activeId: String = "main",
    val marks: List<DayMark> = emptyList(),
    val homework: List<Homework> = emptyList(),
    /** ключи вида "2026-12-17|lessonId" */
    val missed: Set<String> = emptySet(),
    val settings: Settings = Settings()
) {
    val active: Schedule get() = schedules.firstOrNull { it.id == activeId } ?: schedules.firstOrNull() ?: Schedule(id = "main")
    fun withActive(s: Schedule) = copy(
        schedules = if (schedules.any { it.id == s.id }) schedules.map { if (it.id == s.id) s else it } else schedules + s,
        activeId = s.id
    )
}
