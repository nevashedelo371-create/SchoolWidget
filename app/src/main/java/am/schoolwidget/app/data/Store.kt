package am.schoolwidget.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStore
import am.schoolwidget.app.notify.Notifications
import am.schoolwidget.app.widget.Widgets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate

val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

/** Проверяет даты и числа, чтобы повреждённый файл не ломал приложение */
fun validate(d: AppData): AppData {
    d.marks.forEach { LocalDate.parse(it.start); LocalDate.parse(it.end) }
    d.homework.forEach { LocalDate.parse(it.due) }
    d.schedules.forEach { s ->
        LocalDate.parse(s.anchor)
        require(s.weekCount in 1..4)
        s.lessons.forEach { require(it.day in 1..7 && it.start in 0..1439 && it.end in 0..1439) }
    }
    require(d.schedules.isNotEmpty())
    return d
}

private object AppSerializer : Serializer<AppData> {
    override val defaultValue = AppData()
    override suspend fun readFrom(input: InputStream): AppData =
        try {
            validate(json.decodeFromString<AppData>(input.readBytes().decodeToString()))
        } catch (e: Exception) {
            throw androidx.datastore.core.CorruptionException("bad data", e)
        }

    override suspend fun writeTo(t: AppData, output: OutputStream) {
        output.write(json.encodeToString(t).encodeToByteArray())
    }
}

private val Context.dataStore: DataStore<AppData> by dataStore(
    fileName = "schoolwidget.json",
    serializer = AppSerializer,
    corruptionHandler = ReplaceFileCorruptionHandler { AppData() }
)

object Store {
    fun flow(context: Context): Flow<AppData> = context.applicationContext.dataStore.data

    suspend fun read(context: Context): AppData = flow(context).first()

    /** Сохраняет изменения, затем обновляет виджеты и напоминания */
    suspend fun update(context: Context, change: (AppData) -> AppData) {
        val app = context.applicationContext
        app.dataStore.updateData { change(it) }
        Widgets.refresh(app)
        Notifications.reschedule(app)
    }
}
