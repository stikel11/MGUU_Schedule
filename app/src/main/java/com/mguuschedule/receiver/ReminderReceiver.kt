package com.mguuschedule.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mguuschedule.repository.AppDatabase
import com.mguuschedule.util.AppLogger
import com.mguuschedule.util.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: "Скоро пара"
        val rawSubject = intent.getStringExtra("rawSubject") ?: title
        val time = intent.getStringExtra("time") ?: ""
        val room = intent.getStringExtra("room") ?: ""
        val id = intent.getIntExtra("id", 0)
        val date = intent.getStringExtra("date")
        val groupId = intent.getStringExtra("groupId") ?: ""

        val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val currentGroupId = prefs.getString("selected_group_id", "") ?: ""
        if (groupId.isNotEmpty() && groupId != currentGroupId) {
            AppLogger.d("REMINDER_TRIGGER", "Группа изменилась (в интенте: $groupId, текущая: $currentGroupId). Игнорируем напоминание.")
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (date != null) {
                    val db = AppDatabase.getDatabase(context)
                    // ПРОВЕРКА 1: Проверяем, существует ли еще эта пара в расписании (не отменена/перенесена ли)
                    val lessonExists = db.scheduleDao().getLessonsInRange(date, date).any {
                        it.startTime == time && (it.subject == rawSubject || title.startsWith(it.subject))
                    }

                    if (!lessonExists) {
                        AppLogger.d("REMINDER_TRIGGER", "Пара отменена или перенесена, пропускаем уведомление: $title ($time, $date)")
                        return@launch
                    }
                }

                val message = "Начало в $time, ауд. $room"
                
                AppLogger.d("REMINDER_TRIGGER", "Показ уведомления: $title ($time)")
                NotificationHelper.showNotification(
                    context,
                    NotificationHelper.CHANNEL_CLASS_REMINDERS,
                    title,
                    message,
                    id
                )
            } catch (e: Exception) {
                AppLogger.e("REMINDER_TRIGGER", "Ошибка проверки пары: ${e.message}", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
