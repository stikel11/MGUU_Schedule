package com.mguuschedule.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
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
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.mguuschedule.MainActivity
import com.mguuschedule.model.Lesson
import com.mguuschedule.model.toLesson
import com.mguuschedule.repository.AppDatabase
import com.mguuschedule.util.formatRoomBadge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WIDGET_DATE_FORMATTER = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("ru"))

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
        val today = LocalDate.now()
        val now = LocalTime.now()

        provideContent {
            GlanceTheme {
                WidgetContent(nextLesson, today, now)
            }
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
    private fun WidgetContent(lesson: Lesson?, today: LocalDate, now: LocalTime) {
        val colors = GlanceTheme.colors
        val isCurrent = lesson != null &&
            lesson.date.isEqual(today) &&
            !now.isBefore(lesson.startTime) &&
            now.isBefore(lesson.endTime)

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(colors.widgetBackground)
                .cornerRadius(24.dp)
                .clickable(actionStartActivity<MainActivity>())
                .padding(14.dp),
            verticalAlignment = if (lesson != null) Alignment.CenterVertically else Alignment.CenterVertically,
            horizontalAlignment = if (lesson != null) Alignment.Start else Alignment.CenterHorizontally
        ) {
            if (lesson != null) {
                val statusLabel = when {
                    isCurrent -> "Идёт сейчас"
                    lesson.date.isEqual(today) -> "Ближайшая пара"
                    lesson.date.isEqual(today.plusDays(1)) -> "Завтра"
                    else -> lesson.date.format(WIDGET_DATE_FORMATTER)
                }

                // Header row: status pill + bold time pill
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .background(if (isCurrent) colors.primaryContainer else colors.secondaryContainer)
                            .cornerRadius(12.dp)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = statusLabel,
                            style = TextStyle(
                                color = if (isCurrent) colors.onPrimaryContainer else colors.onSecondaryContainer,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.defaultWeight())

                    Box(
                        modifier = GlanceModifier
                            .background(colors.primaryContainer)
                            .cornerRadius(12.dp)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "${lesson.startTime}–${lesson.endTime}",
                            style = TextStyle(
                                color = colors.onPrimaryContainer,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(10.dp))

                Text(
                    text = lesson.title,
                    style = TextStyle(
                        color = colors.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 2
                )

                Spacer(modifier = GlanceModifier.height(8.dp))

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (lesson.room.isNotBlank()) {
                        Box(
                            modifier = GlanceModifier
                                .background(colors.surfaceVariant)
                                .cornerRadius(10.dp)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = formatRoomBadge(lesson.room, compact = true),
                                style = TextStyle(
                                    color = colors.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    }

                    if (lesson.room.isNotBlank() && lesson.type.isNotBlank()) {
                        Spacer(modifier = GlanceModifier.width(6.dp))
                    }

                    if (lesson.type.isNotBlank()) {
                        val typeLabel = lesson.type.lowercase().replaceFirstChar { it.uppercase() }
                        Box(
                            modifier = GlanceModifier
                                .background(colors.tertiaryContainer)
                                .cornerRadius(10.dp)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = typeLabel,
                                style = TextStyle(
                                    color = colors.onTertiaryContainer,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = GlanceModifier
                        .background(colors.primaryContainer)
                        .cornerRadius(16.dp)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "🎉",
                        style = TextStyle(fontSize = 20.sp)
                    )
                }
                Spacer(modifier = GlanceModifier.height(8.dp))
                Text(
                    text = "Пар нет",
                    style = TextStyle(
                        color = colors.primary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = "Можно отдыхать",
                    style = TextStyle(
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

class NextLessonWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextLessonWidget()
}
