package com.mguuschedule.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mguuschedule.model.Lesson
import com.mguuschedule.model.toLesson
import com.mguuschedule.repository.AppDatabase
import com.mguuschedule.repository.ScheduleRepository
import com.mguuschedule.util.AppLogger
import com.mguuschedule.util.NotificationHelper
import com.mguuschedule.widget.NextLessonWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

class ScheduleUpdateWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
    private val cachePrefs = context.getSharedPreferences("schedule_cache", Context.MODE_PRIVATE)

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val groupId = prefs.getString("selected_group_id", null) ?: return@withContext Result.success()
        val changesEnabled = prefs.getBoolean("changes_enabled", true)
        val remindersEnabled = prefs.getBoolean("reminders_enabled", true)
        val reminderMinutes = prefs.getInt("reminder_time", 15)

        AppLogger.d("WORKER", "Запуск фонового обновления для $groupId")

        try {
            val db = AppDatabase.getDatabase(applicationContext)
            val repository = ScheduleRepository(applicationContext, db)
            val newLessons = repository.fetchRemoteLessons(groupId = groupId)
            AppLogger.d("WORKER", "Спарсено ${newLessons.size} пар с schedule.mguu.ru")

            // Защита от неполных/некорректных ответов сервера
            if (newLessons.isEmpty()) {
                AppLogger.w("WORKER", "Получен пустой ответ от сервера, пропускаем обновление и уведомления")
                return@withContext Result.success()
            }

            val cachedGroupId = repository.getCachedGroupId()
            val oldLessonsMapped = if (cachedGroupId == null || cachedGroupId == groupId) {
                db.scheduleDao().getAllLessons().mapNotNull { it.toLesson() }
            } else {
                emptyList()
            }
            val newLessonsMapped = newLessons.mapNotNull { it.toLesson() }

            // Защита от резко усеченного ответа сервера (например, сбой парсинга половины страницы)
            if (oldLessonsMapped.size >= 10 && newLessonsMapped.size < oldLessonsMapped.size / 3) {
                AppLogger.w("WORKER", "Подозрительно малое количество пар (${newLessonsMapped.size} vs ${oldLessonsMapped.size}), отменяем сравнение")
                return@withContext Result.success()
            }

            // Отправка уведомлений об изменениях (только если был сохранен ранее непустой кэш)
            if (changesEnabled && oldLessonsMapped.isNotEmpty()) {
                val diffsByDate = findDetailedChanges(oldLessonsMapped, newLessonsMapped)

                val today = LocalDate.now()
                val tomorrow = today.plusDays(1)
                @Suppress("DEPRECATION")
                val locale = Locale("ru")

                fun formatDate(date: LocalDate): String {
                    return when (date) {
                        today -> "Сегодня"
                        tomorrow -> "Завтра"
                        else -> {
                            val dayName = date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
                                .replaceFirstChar { it.uppercase() }
                            val monthName = date.month.getDisplayName(TextStyle.SHORT, locale)
                            "$dayName, ${date.dayOfMonth} $monthName"
                        }
                    }
                }

                var index = 0
                diffsByDate.forEach { (date, messages) ->
                    val dateStr = formatDate(date)
                    val title = "Изменения в расписании: $dateStr"
                    val combinedMessage = messages.joinToString("\n")

                    NotificationHelper.showNotification(
                        applicationContext,
                        NotificationHelper.CHANNEL_SCHEDULE_CHANGES,
                        title,
                        combinedMessage,
                        2000 + index
                    )
                    index++
                }
            }

            // Автоматически обновляем напоминания только на ближайшие 3 дня
            if (remindersEnabled) {
                NotificationHelper.scheduleRemindersForWindow(
                    context = applicationContext,
                    lessons = newLessonsMapped,
                    minutesBefore = reminderMinutes,
                    groupId = groupId
                )
            }

            // Синхронизируем базу данных (единый источник истины) и чистим устаревшие JSON-блобы
            db.scheduleDao().replaceAll(newLessons)
            val nowMs = System.currentTimeMillis()
            val nowStr = java.time.LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
            prefs.edit().putString("last_sync_time", nowStr).apply()
            cachePrefs.edit().apply {
                cachePrefs.all.keys.filter { it.startsWith("cache_") }.forEach { remove(it) }
                putString("cached_schedule_group_id", groupId)
                putLong("last_update_time", nowMs)
            }.apply()

            NextLessonWidget.updateAllWidgets(applicationContext)

            AppLogger.d("WORKER", "Расписание успешно обновлено в БД и виджете")
            Result.success()
        } catch (e: Exception) {
            AppLogger.e("WORKER", "Ошибка в Worker: ${e.message}", e)
            Result.retry()
        }
    }

    private fun findDetailedChanges(old: List<Lesson>, new: List<Lesson>): Map<LocalDate, List<String>> {
        val changes = mutableMapOf<LocalDate, MutableList<String>>()

        fun String.normalize(): String = this.replace("\u00A0", " ").replace(Regex("\\s+"), " ").trim()

        val oldMap = old.associateBy { it.lessonKey }
        val newMap = new.associateBy { it.lessonKey }
        
        val today = LocalDate.now()

        // Множество дат, присутствующих в новом расписании (для проверки отмены пар только в те дни, данные по которым загружены)
        val newDates = new.map { it.date }.toSet()

        // 1. Проверяем изменения и отмены пар
        old.forEach { oldLesson ->
            if (oldLesson.date >= today) {
                val key = oldLesson.lessonKey
                val newLesson = newMap[key]
                
                if (newLesson == null) {
                    // Если день есть в загруженных данных, но конкретная пара исчезла — она отменена
                    if (newDates.contains(oldLesson.date)) {
                        changes.getOrPut(oldLesson.date) { mutableListOf() }.add("Отменена: ${oldLesson.title.normalize()}")
                    }
                } else {
                    // Пара существует, проверяем реальные изменения аудитории или преподавателя
                    val oldRoom = oldLesson.room.normalize()
                    val newRoom = newLesson.room.normalize()
                    if (oldRoom != newRoom && oldRoom.isNotEmpty() && newRoom.isNotEmpty()) {
                        val newRoomFormatted = com.mguuschedule.util.formatRoomBadge(newRoom, compact = false)
                        val oldRoomFormatted = com.mguuschedule.util.formatRoomBadge(oldRoom, compact = false)
                        changes.getOrPut(oldLesson.date) { mutableListOf() }.add("${oldLesson.title.normalize()} перенесен в $newRoomFormatted (было $oldRoomFormatted)")
                    }

                    val oldTeacher = oldLesson.teacher.normalize()
                    val newTeacher = newLesson.teacher.normalize()
                    if (oldTeacher != newTeacher && oldTeacher.isNotEmpty() && newTeacher.isNotEmpty()) {
                        changes.getOrPut(oldLesson.date) { mutableListOf() }.add("${oldLesson.title.normalize()}: замена преподавателя на $newTeacher")
                    }
                }
            }
        }

        // 2. Проверяем новые добавленные пары
        new.forEach { newLesson ->
            if (newLesson.date >= today) {
                val key = newLesson.lessonKey
                if (!oldMap.containsKey(key)) {
                    changes.getOrPut(newLesson.date) { mutableListOf() }.add("Новая пара ${newLesson.title.normalize()} в ${newLesson.startTime}")
                }
            }
        }
        
        return changes
    }
}
