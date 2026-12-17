package am.schoolwidget.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as Android
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import am.schoolwidget.app.L
import am.schoolwidget.app.data.*
import am.schoolwidget.app.notify.Notifications
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.File

@Composable
fun SettingsScreen(data: AppData, change: Change, openStats: () -> Unit) {
    val s = data.settings
    val l = L(s)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun set(f: (Settings) -> Settings) = change { it.copy(settings = f(it.settings)) }
    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    fun write(uri: Uri, text: String) = scope.launch {
        val ok = withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.encodeToByteArray()) } }.isSuccess
        }
        toast(if (ok) l.t("Файл сохранён", "File saved") else l.t("Не удалось сохранить", "Could not save"))
    }

    fun <T> read(uri: Uri, parse: (String) -> T, apply: (T) -> Unit) = scope.launch {
        val result = withContext(Dispatchers.IO) {
            runCatching { parse(context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }) }
        }
        result.onSuccess { apply(it); toast(l.t("Загружено", "Loaded")) }
            .onFailure { toast(l.t("Это не подходящий файл", "Wrong file")) }
    }

    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) write(uri, json.encodeToString(data))
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) read(uri, { validate(json.decodeFromString<AppData>(it)) }) { restored -> change { restored } }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) write(uri, json.encodeToString(data.active))
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) read(uri, {
            val schedule = json.decodeFromString<Schedule>(it)
            validate(AppData(schedules = listOf(schedule)))
            schedule
        }) { schedule -> change { it.withActive(schedule.copy(id = newId())) } }
    }
    val photo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val path = withContext(Dispatchers.IO) {
                runCatching {
                    context.filesDir.listFiles()?.filter { it.name.startsWith("bg_") }?.forEach { it.delete() }
                    val file = File(context.filesDir, "bg_${System.currentTimeMillis()}")
                    context.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
                    file.absolutePath
                }.getOrNull()
            }
            if (path != null) set { it.copy(backgroundImage = path) }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = openStats, modifier = Modifier.fillMaxWidth()) { Text(l.t("📊 Статистика", "📊 Statistics")) }

        Panel {
            Header(l.t("Оформление", "Appearance"))
            Chips(listOf("system" to l.t("Как в системе", "System"), "light" to l.t("Светлая", "Light"), "dark" to l.t("Тёмная", "Dark")), s.theme) { v -> set { it.copy(theme = v) } }
            Toggle("AMOLED Black", s.amoled) { v -> set { it.copy(amoled = v) } }
            if (Build.VERSION.SDK_INT >= 31) Toggle("Material You", s.dynamicColor) { v -> set { it.copy(dynamicColor = v) } }
            Text(l.t("Цветовая схема", "Color scheme"))
            Chips(listOf("Индиго" to "Indigo", "Мята" to "Mint", "Ягода" to "Berry", "Закат" to "Sunset", "Океан" to "Ocean", "Лес" to "Forest")
                .mapIndexed { i, p -> i to l.t(p.first, p.second) }, s.palette) { v -> set { it.copy(palette = v) } }
            Text(l.t("Фон", "Background"))
            Chips(listOf(0 to l.t("Чистый", "Plain"), 1 to l.t("Мягкий", "Soft"), 2 to l.t("Яркий", "Vivid")), s.background) { v -> set { it.copy(background = v, backgroundImage = "") } }
            OutlinedButton(onClick = { photo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Text(l.t("Своё фото на фон", "Use my photo"))
            }
            Text(l.t("Размер текста", "Text size"))
            Chips(listOf(0.9f to "A−", 1f to "A", 1.15f to "A+", 1.3f to "A++"), s.textScale) { v -> set { it.copy(textScale = v) } }
        }

        Panel {
            Header(l.t("Виджеты", "Widgets"))
            Chips(listOf("dark" to l.t("Тёмный", "Dark"), "light" to l.t("Светлый", "Light"), "accent" to l.t("Цветной", "Accent"), "amoled" to "AMOLED"), s.widgetTheme) { v -> set { it.copy(widgetTheme = v) } }
            var opacity by remember(s.widgetOpacity) { mutableFloatStateOf(s.widgetOpacity) }
            Text(l.t("Непрозрачность: ", "Opacity: ") + (opacity * 100).toInt() + "%")
            Slider(opacity, { opacity = it }, valueRange = 0.2f..1f, onValueChangeFinished = { set { it.copy(widgetOpacity = opacity) } })
            Text(l.t("Чтобы добавить виджет: долгое нажатие на пустом месте главного экрана → Виджеты → SchoolWidget.",
                "To add a widget: long-press the home screen → Widgets → SchoolWidget."), style = MaterialTheme.typography.bodySmall)
        }

        Panel {
            Header(l.t("Уроки и звонки", "Lessons and bells"))
            TimeButton(l, l.t("Первый урок", "First lesson"), s.firstLessonStart, Modifier.fillMaxWidth()) { v -> set { it.copy(firstLessonStart = v) } }
            Stepper(l.t("Длительность урока, мин", "Lesson length, min"), s.lessonLength, 20..120, 5) { v -> set { it.copy(lessonLength = v) } }
            Stepper(l.t("Уроков в день", "Lessons per day"), s.lessonsPerDay, 1..15, 1) { v -> set { it.copy(lessonsPerDay = v) } }
            (0 until s.lessonsPerDay - 1).forEach { i ->
                val value = s.breaks.getOrNull(i) ?: 10
                Stepper(l.t("Перемена после ${i + 1}-го", "Break after #${i + 1}"), value, 0..60, 5) { v ->
                    set { old -> old.copy(breaks = List(maxOf(old.breaks.size, i + 1)) { n -> if (n == i) v else old.breaks.getOrNull(n) ?: 10 }) }
                }
            }
        }

        Panel {
            Header(l.t("Общие", "General"))
            Text(l.t("Язык", "Language"))
            Chips(listOf("ru" to "Русский", "en" to "English"), s.language) { v -> set { it.copy(language = v) } }
            Text(l.t("Первый день недели", "First day of week"))
            Chips(listOf(1 to l.day(1), 7 to l.day(7), 6 to l.day(6)), s.firstDay) { v -> set { it.copy(firstDay = v) } }
            Text(l.t("Постоянные выходные", "Weekly days off"))
            Chips(listOf(listOf(6, 7) to l.t("Сб и Вс", "Sat, Sun"), listOf(7) to l.t("Только Вс", "Sunday only")), s.weekend) { v -> set { it.copy(weekend = v) } }
            Toggle(l.t("24-часовой формат", "24-hour clock"), s.use24h) { v -> set { it.copy(use24h = v) } }
        }

        Panel {
            Header(l.t("Уведомления", "Notifications"))
            Toggle(l.t("Включить уведомления", "Enable notifications"), s.notifications) { v -> set { it.copy(notifications = v) } }
            if (s.notifications) {
                Toggle(l.t("Перед уроком", "Before lessons"), s.notifyLesson) { v -> set { it.copy(notifyLesson = v) } }
                Stepper(l.t("За сколько минут", "Minutes before"), s.notifyBeforeMin, 1..60, 1) { v -> set { it.copy(notifyBeforeMin = v) } }
                Toggle(l.t("О домашке", "Homework"), s.notifyHomework) { v -> set { it.copy(notifyHomework = v) } }
                Toggle(l.t("Подготовиться к завтра", "Prepare for tomorrow"), s.notifyPrepare) { v -> set { it.copy(notifyPrepare = v) } }
                Toggle(l.t("Скоро каникулы", "Vacation soon"), s.notifyVacation) { v -> set { it.copy(notifyVacation = v) } }
                TimeButton(l, l.t("Вечернее напоминание", "Evening reminder"), s.eveningTime, Modifier.fillMaxWidth()) { v -> set { it.copy(eveningTime = v.coerceAtMost(23 * 60)) } }
                if (Build.VERSION.SDK_INT >= 31 && !Notifications.canExact(context)) OutlinedButton(onClick = {
                    context.startActivity(Intent(Android.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName)))
                }) { Text(l.t("Разрешить точное время напоминаний", "Allow exact reminder time")) }
                OutlinedButton(onClick = {
                    context.startActivity(Intent(Android.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Android.EXTRA_APP_PACKAGE, context.packageName))
                }) { Text(l.t("Системные настройки уведомлений", "System notification settings")) }
            }
        }

        Panel {
            Header(l.t("Данные", "Data"))
            OutlinedButton(onClick = { backup.launch("schoolwidget-backup.json") }, Modifier.fillMaxWidth()) { Text(l.t("Создать резервную копию", "Back up")) }
            OutlinedButton(onClick = { restore.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth()) { Text(l.t("Восстановить из копии (заменит всё)", "Restore (replaces everything)")) }
            OutlinedButton(onClick = { export.launch("schedule.json") }, Modifier.fillMaxWidth()) { Text(l.t("Экспорт расписания", "Export schedule")) }
            OutlinedButton(onClick = { import.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth()) { Text(l.t("Импорт расписания", "Import schedule")) }
        }
    }
}

@Composable
private fun Stepper(label: String, value: Int, range: IntRange, step: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        TextButton(onClick = { onChange((value - step).coerceIn(range)) }) { Text("−") }
        Text("$value")
        TextButton(onClick = { onChange((value + step).coerceIn(range)) }) { Text("+") }
    }
}
