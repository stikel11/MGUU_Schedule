package com.mguuschedule.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.mguuschedule.MainActivity
import com.mguuschedule.model.Lesson
import com.mguuschedule.model.toLesson
import com.mguuschedule.repository.AppDatabase
import com.mguuschedule.util.formatClassroom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

class NextLessonWidget : GlanceAppWidget() {

    companion object {
        suspend fun updateAllWidgets(context: Context) {
            runCatching { NextLessonWidget().updateAll(context) }
        }
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val nextLesson = withContext(Dispatchers.IO) {
            fetchNextLesson(context)
        }

        provideContent {
            WidgetContent(nextLesson)
        }
    }

    private suspend fun fetchNextLesson(context: Context): Lesson? {
        val db = AppDatabase.getDatabase(context)
        val today = LocalDate.now()
        val now = LocalTime.now()
        val upcomingEntities = db.scheduleDao().getUpcomingLessons(today.toString())
        val lessons = upcomingEntities.mapNotNull { it.toLesson() }

        // Запрос отсортирован по date ASC, startTime ASC — возвращаем ближайшую пару
        return lessons.find { it.date.isEqual(today) && it.endTime.isAfter(now) }
            ?: lessons.find { it.date.isAfter(today) }
    }

    @Composable
    private fun WidgetContent(lesson: Lesson?) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(actionStartActivity<MainActivity>())
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.Start
        ) {
            if (lesson != null) {
                Text(
                    text = "Ближайшая пара",
                    style = TextStyle(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = GlanceModifier.height(8.dp))
                Text(
                    text = lesson.title,
                    style = TextStyle(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
                val roomText = lesson.room.takeIf { it.isNotBlank() }?.let { " • ${formatClassroom(it)}" }.orEmpty()
                Text(
                    text = "${lesson.startTime} — ${lesson.endTime}$roomText"
                )
                if (lesson.type.isNotBlank()) {
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = lesson.type
                    )
                }
            } else {
                Text(
                    text = "Занятий нет",
                    style = TextStyle(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = "Отдыхайте и набирайтесь сил 🎉"
                )
            }
        }
    }
}

class NextLessonWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextLessonWidget()
}
