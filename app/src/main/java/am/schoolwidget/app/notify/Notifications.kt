package am.schoolwidget.app.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import am.schoolwidget.app.L
import am.schoolwidget.app.R
import am.schoolwidget.app.data.AppData
import am.schoolwidget.app.data.Store
import am.schoolwidget.app.domain.Engine
import am.schoolwidget.app.ui.MainActivity
import am.schoolwidget.app.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** title == null означает тихое обновление виджетов */
private data class Event(val at: LocalDateTime, val title: String?, val text: String = "")

object Notifications {
    private const val CHANNEL = "school"
    private const val SLOTS = 60

    private fun events(data: AppData, now: LocalDateTime): List<Event> {
        val s = data.settings
        val l = L(s)
        val out = mutableListOf<Event>()
        for (offset in 0L..2L) {
            val d: LocalDate = now.toLocalDate().plusDays(offset)
            fun at(min: Int) = d.atStartOfDay().plusMinutes(min.toLong())
            val lessons = Engine.lessons(data, d)
            out += Event(at(1), null)
            lessons.forEach {
                out += Event(at(it.start), null)
                out += Event(at(it.end), null)
                if (s.notifications && s.notifyLesson) out += Event(
                    at(it.start - s.notifyBeforeMin),
                    l.t("Скоро урок: ", "Lesson soon: ") + it.subject,
                    l.time(it.start) + if (it.room.isBlank()) "" else " · " + l.t("каб. ", "room ") + it.room
                )
            }
            if (!s.notifications) continue
            val tomorrow = d.plusDays(1)
            val hw = data.homework.filter { !it.done && it.due == tomorrow.toString() }
            if (s.notifyHomework && hw.isNotEmpty()) out += Event(
                at(s.eveningTime), l.t("Домашка на завтра", "Homework for tomorrow"),
                hw.joinToString("; ") { "${it.subject}: ${it.text}" }
            )
            val next = Engine.lessons(data, tomorrow)
            if (s.notifyPrepare && next.isNotEmpty()) out += Event(
                at(s.eveningTime + 30), l.t("Соберите рюкзак на завтра", "Pack your bag for tomorrow"),
                next.joinToString(", ") { it.subject }
            )
            val vacation = Engine.nextVacation(data, d)
            if (s.notifyVacation && vacation != null) {
                val left = Engine.date(vacation.start).toEpochDay() - d.toEpochDay()
                if (left == 7L || left == 1L) out += Event(
                    at(15 * 60), l.t("Скоро каникулы!", "Holidays are coming!"),
                    vacation.title + " " + l.inDays(left)
                )
            }
        }
        return out.filter { it.at.isAfter(now) }.sortedBy { it.at }.take(SLOTS)
    }

    private fun pending(context: Context, slot: Int, event: Event?): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java)
            .putExtra("title", event?.title)
            .putExtra("text", event?.text)
            .putExtra("slot", slot)
        return PendingIntent.getBroadcast(context, slot, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun canExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    suspend fun reschedule(context: Context) {
        val data = Store.read(context)
        val alarms = context.getSystemService(AlarmManager::class.java)
        repeat(SLOTS) { alarms.cancel(pending(context, it, null)) }
        val exact = canExact(context)
        events(data, LocalDateTime.now()).forEachIndexed { i, e ->
            val millis = e.at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val pi = pending(context, i, e)
            // Тихие обновления не будят телефон, чтобы экономить батарею
            val type = if (e.title == null) AlarmManager.RTC else AlarmManager.RTC_WAKEUP
            if (exact && e.title != null) alarms.setExactAndAllowWhileIdle(type, millis, pi)
            else alarms.setAndAllowWhileIdle(type, millis, pi)
        }
    }

    fun show(context: Context, id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "SchoolWidget", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(
            id, NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
        )
    }
}

private fun BroadcastReceiver.background(block: suspend () -> Unit) {
    val result = goAsync()
    CoroutineScope(Dispatchers.Default).launch {
        try { block() } finally { result.finish() }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title")
        val text = intent.getStringExtra("text").orEmpty()
        background {
            if (title != null) Notifications.show(context, title.hashCode(), title, text)
            Widgets.refresh(context)
            Notifications.reschedule(context)
        }
    }
}

/** Перезагрузка, смена даты/часового пояса, обновление приложения */
class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        background {
            Widgets.refresh(context)
            Notifications.reschedule(context)
        }
    }
}
