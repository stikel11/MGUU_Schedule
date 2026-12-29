package com.mguuschedule.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(
    val route: String,
    val title: String,
    val icon: ImageVector,
    val unselectedIcon: ImageVector = icon
) {
    object Schedule : Screen(
        route = "schedule",
        title = "Расписание",
        icon = Icons.Rounded.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth
    )
    object Rating : Screen(
        route = "rating",
        title = "Рейтинг",
        icon = Icons.Rounded.Assessment,
        unselectedIcon = Icons.Outlined.Assessment
    )
    object Sections : Screen(
        route = "sections",
        title = "Разделы",
        icon = Icons.Rounded.GridView,
        unselectedIcon = Icons.Outlined.GridView
    )
    object Settings : Screen("settings", "Настройки", Icons.Rounded.Settings)
    val Profile: Screen get() = Settings
    object Search : Screen(
        route = "search",
        title = "Поиск",
        icon = Icons.Rounded.Search,
        unselectedIcon = Icons.Outlined.Search
    )
    object Debug : Screen("debug", "Отладка", Icons.Rounded.BugReport)
    object LessonDetail : Screen("lesson/{lessonId}", "Информация", Icons.Rounded.Info)
    object TeacherProfile : Screen("teacher/{teacherName}", "Профиль преподавателя", Icons.Rounded.Person)
    object Todo : Screen("todo", "Задачи", Icons.Rounded.CheckCircle)
}
