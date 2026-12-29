package com.mguuschedule.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mguuschedule.model.ControlPoint
import com.mguuschedule.model.Lesson
import com.mguuschedule.ui.components.ExpressiveEmptyState
import com.mguuschedule.ui.components.ExpressiveLoadingIndicator
import com.mguuschedule.ui.components.ExpressiveShapeBadge
import com.mguuschedule.ui.components.LocalBottomNavContentPadding
import com.mguuschedule.ui.components.LocalNavAnimatedVisibilityScope
import com.mguuschedule.ui.components.LocalSharedTransitionScope
import com.mguuschedule.ui.components.WeekCalendar
import com.mguuschedule.ui.components.lessonTypeBadgeColors
import com.mguuschedule.ui.theme.AppMotionScheme
import com.mguuschedule.ui.theme.ExpressiveShapes
import com.mguuschedule.ui.theme.LocalIsDarkTheme
import com.mguuschedule.util.ScheduleImageRenderer
import com.mguuschedule.util.formatClassroom
import com.mguuschedule.util.rememberHapticFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val SCHEDULE_SUBTITLE_DATE_FORMATTER = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("ru"))

enum class LessonStatus { PAST, CURRENT, UPCOMING }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScheduleScreen(
    viewModel: ScheduleViewModel,
    groupName: String? = null,
    unreadNotificationCount: Int = 0,
    onNotificationHistoryClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onLessonClick: (Lesson) -> Unit = {}
) {
    val selectedDate by viewModel.selectedDate.collectAsState()
    val uiState = viewModel.uiState
    val isRefreshing = viewModel.isRefreshing
    val isOnline by viewModel.isOnline.collectAsState()
    val activeAddonLessonKeys by viewModel.activeAddonLessonKeys.collectAsState()
    val addonsMap by viewModel.lessonAddonSummaries.collectAsState()
    val lessonControlPointsMap by viewModel.lessonControlPointsFlow.collectAsState()
    val haptic = rememberHapticFeedback()
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    val bottomNavPadding = LocalBottomNavContentPadding.current

    val snackbarHostState = remember { SnackbarHostState() }
    val pullToRefreshState = rememberPullToRefreshState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var wasRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            wasRefreshing = true
        } else if (wasRefreshing) {
            wasRefreshing = false
            val msg = viewModel.refreshStatusText
            if (msg.isNotBlank()) {
                snackbarHostState.showSnackbar(
                    message = msg,
                    duration = SnackbarDuration.Short
                )
            }
        }
    }

    val currentDateTimeState = produceState(LocalDate.now() to LocalTime.now()) {
        while (true) {
            delay(60_000L)
            value = LocalDate.now() to LocalTime.now()
        }
    }
    val currentDate = currentDateTimeState.value.first

    val listState = rememberLazyListState()
    val lessons by viewModel.lessonsForSelectedDay.collectAsState()

    val scrollToTopTrigger by viewModel.scrollToTopTrigger.collectAsState()
    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0 && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)) {
            listState.animateScrollToItem(0)
        }
    }

    val scheduleSubtitle = remember(selectedDate, currentDate, groupName) {
        val dateLabel = selectedDate.format(SCHEDULE_SUBTITLE_DATE_FORMATTER)
        val dayPrefix = if (selectedDate.isEqual(currentDate)) "Сегодня, $dateLabel" else dateLabel
        if (!groupName.isNullOrBlank()) "$dayPrefix • $groupName" else dayPrefix
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                title = {
                    Text(
                        text = "Расписание",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                subtitle = {
                    Text(
                        text = scheduleSubtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    IconButton(onClick = {
                        haptic.lightTick()
                        onNotificationHistoryClick()
                    }) {
                        BadgedBox(
                            badge = {
                                if (unreadNotificationCount > 0) {
                                    Badge()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (unreadNotificationCount > 0) {
                                    Icons.Rounded.NotificationsActive
                                } else {
                                    Icons.Rounded.NotificationsNone
                                },
                                contentDescription = "История уведомлений"
                            )
                        }
                    }
                    IconButton(onClick = {
                        haptic.lightTick()
                        onSettingsClick()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Настройки"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = bottomNavPadding)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                haptic.gestureThreshold()
                viewModel.refreshSchedule()
            },
            state = pullToRefreshState,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = pullToRefreshState,
                    isRefreshing = isRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 4.dp,
                    bottom = innerPadding.calculateBottomPadding() + bottomNavPadding + 20.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Item 0: WeekCalendar
                item(key = "week_calendar", contentType = "calendar") {
                    val sharePosterWithStyle: (Int) -> Unit = { style ->
                        ScheduleImageRenderer.shareDaySchedule(
                            context = context,
                            date = selectedDate,
                            lessons = viewModel.lessonsForSelectedDay.value,
                            isDarkTheme = isDarkTheme,
                            shareStyle = style
                        )
                    }
                    val shareDayAsText: () -> Unit = {
                        val dayLessons = viewModel.lessonsForSelectedDay.value
                        val headerDate = selectedDate.format(SCHEDULE_SUBTITLE_DATE_FORMATTER)
                        val groupSuffix = groupName?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                        val body = if (dayLessons.isEmpty()) {
                            "Расписание на $headerDate$groupSuffix:\nПар нет — выходной!"
                        } else {
                            buildString {
                                appendLine("Расписание на $headerDate$groupSuffix:")
                                dayLessons.forEachIndexed { idx, l ->
                                    val room = com.mguuschedule.util.formatRoomBadge(l.room, compact = true)
                                    val teacherPart = l.teacher.takeIf { it.isNotBlank() && it != "—" }?.let { " • $it" }.orEmpty()
                                    append("${idx + 1}. ${l.startTime}–${l.endTime} ${l.title} (${l.type}, $room)$teacherPart")
                                    if (idx != dayLessons.lastIndex) appendLine()
                                }
                            }
                        }
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, body)
                        }
                        val chooser = Intent.createChooser(sendIntent, "Поделиться расписанием текстом").apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(chooser)
                    }
                    WeekCalendar(
                        selectedDate = selectedDate,
                        onDateSelected = { viewModel.onDateSelected(it) },
                        onShareDayClick = {
                            val appPrefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
                            val shareStyle = appPrefs.getInt("share_card_style", 0)
                            sharePosterWithStyle(shareStyle)
                        },
                        onShareDayWithStyle = sharePosterWithStyle,
                        onShareDayAsText = shareDayAsText
                    )
                }

                // Item 1: Offline banner if offline
                if (!isOnline) {
                    item(key = "offline_banner", contentType = "banner") {
                        OfflineBanner()
                    }
                }

                // Item 2: Schedule lessons or loading/error/empty states wrapped in AnimatedContent
                item(key = "schedule_content", contentType = "day_content") {
                    val daySnapshot = remember(selectedDate, lessons) {
                        selectedDate to lessons
                    }
                    AnimatedContent(
                        targetState = daySnapshot,
                        contentKey = { it.first },
                        transitionSpec = {
                            val isForward = targetState.first.isAfter(initialState.first)
                            val slideDir = if (isForward) 1 else -1
                            (slideInHorizontally(
                                animationSpec = AppMotionScheme.defaultSpatialSpec(),
                                initialOffsetX = { fullWidth -> slideDir * (fullWidth / 5) }
                            ) + fadeIn(animationSpec = AppMotionScheme.fastEffectsSpec()))
                                .togetherWith(
                                    slideOutHorizontally(
                                        animationSpec = AppMotionScheme.fastSpatialSpec(),
                                        targetOffsetX = { fullWidth -> -slideDir * (fullWidth / 5) }
                                    ) + fadeOut(animationSpec = AppMotionScheme.fastEffectsSpec())
                                )
                                .using(SizeTransform(clip = false))
                        },
                        label = "day_spatial_transition"
                    ) { (_, lessonsForTargetDate) ->

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (uiState is ScheduleUiState.Loading && !isRefreshing) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 60.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ExpressiveLoadingIndicator(
                                        modifier = Modifier.size(48.dp),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            } else if (uiState is ScheduleUiState.Error && lessonsForTargetDate.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(24.dp)
                                    ) {
                                        Text(
                                            text = "Ошибка загрузки",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = uiState.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Button(
                                            onClick = {
                                                haptic.click()
                                                viewModel.refreshSchedule()
                                            },
                                            shape = CircleShape,
                                            modifier = Modifier.padding(top = 16.dp)
                                        ) {
                                            Text("Повторить", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            } else if (lessonsForTargetDate.isEmpty()) {
                                EmptySchedule()
                            } else {
                                lessonsForTargetDate.forEachIndexed { index, lesson ->
                                    val linkedCps = lessonControlPointsMap[lesson.lessonKey]
                                        ?: lessonControlPointsMap[lesson.legacyLessonKey]
                                        ?: emptyList()
                                    val summary = addonsMap[lesson.lessonKey]
                                        ?: addonsMap[lesson.legacyLessonKey]
                                    val hasAddon = activeAddonLessonKeys.contains(lesson.lessonKey) ||
                                        activeAddonLessonKeys.contains(lesson.legacyLessonKey)
                                    LessonItemWithBreak(
                                        lesson = lesson,
                                        nextLesson = lessonsForTargetDate.getOrNull(index + 1),
                                        currentTimeProvider = { currentDateTimeState.value.second },
                                        currentDate = currentDate,
                                        hasAddon = hasAddon,
                                        addonSummary = summary,
                                        controlPoints = linkedCps,
                                        onClick = { onLessonClick(lesson) },
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OfflineBanner() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Офлайн-режим • Расписание из кэша",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmptySchedule() {
    ExpressiveEmptyState(
        title = "Пар нет",
        subtitle = "Можно отдыхать и набираться сил",
        polygon = MaterialShapes.Sunny,
        emoji = "🎉",
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.padding(vertical = 44.dp)
    )
}

@Composable
fun LessonItemWithBreak(
    lesson: Lesson,
    nextLesson: Lesson?,
    currentTimeProvider: () -> LocalTime,
    currentDate: LocalDate,
    hasAddon: Boolean = false,
    addonSummary: com.mguuschedule.repository.LessonAddonSummary? = null,
    controlPoints: List<ControlPoint> = emptyList(),
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val breakDuration = remember(lesson.endTime, nextLesson?.startTime) {
        if (nextLesson != null) {
            calculateSafeBreakMinutes(lesson.endTime, nextLesson.startTime)
        } else null
    }
    
    Column(modifier = modifier) {
        LessonRow(
            lesson = lesson, 
            currentTimeProvider = currentTimeProvider, 
            currentDate = currentDate,
            hasAddon = hasAddon,
            addonSummary = addonSummary,
            controlPoints = controlPoints,
            onClick = onClick
        )
        if (breakDuration != null && breakDuration > 0) {
            // Compact timeline break badge between lessons
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Перерыв $breakDuration мин",
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

fun calculateSafeBreakMinutes(endTime: LocalTime, startTime: LocalTime): Int? = runCatching {
    val diff = ChronoUnit.MINUTES.between(endTime, startTime).toInt()
    if (diff in 1..120) diff else null
}.getOrNull()

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun LessonRow(
    lesson: Lesson,
    currentTimeProvider: () -> LocalTime,
    currentDate: LocalDate,
    hasAddon: Boolean = false,
    addonSummary: com.mguuschedule.repository.LessonAddonSummary? = null,
    controlPoints: List<ControlPoint> = emptyList(),
    onClick: () -> Unit
) {
    // Читаем currentTimeProvider() ТОЛЬКО для сегодняшних пар, чтобы пары других дней не подписывались на минутный тикер
    val currentTime = if (lesson.date == currentDate) currentTimeProvider() else null
    val status = when {
        currentDate.isAfter(lesson.date) -> LessonStatus.PAST
        currentDate.isBefore(lesson.date) -> LessonStatus.UPCOMING
        currentTime!!.isAfter(lesson.endTime) -> LessonStatus.PAST
        currentTime.isBefore(lesson.startTime) -> LessonStatus.UPCOMING
        else -> LessonStatus.CURRENT
    }

    val startTimeStr = remember(lesson.startTime) { lesson.startTime.toString() }
    val endTimeStr = remember(lesson.endTime) { lesson.endTime.toString() }
    val typeName = remember(lesson.type) { lesson.type.lowercase().replaceFirstChar { it.uppercase() } }
    val roomFormatted = remember(lesson.room) { com.mguuschedule.util.formatRoomBadge(lesson.room, compact = true) }
    val typeBadgeColors = lessonTypeBadgeColors(lesson.type, isCurrent = status == LessonStatus.CURRENT)

    val containerColor = when (status) {
        LessonStatus.CURRENT -> MaterialTheme.colorScheme.primaryContainer
        LessonStatus.PAST -> MaterialTheme.colorScheme.surfaceContainerLow
        LessonStatus.UPCOMING -> MaterialTheme.colorScheme.surfaceContainer
    }
    
    val contentColor = if (status == LessonStatus.CURRENT) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    val cardShape = if (status == LessonStatus.CURRENT) {
        ExpressiveShapes.ExtraHeroCard
    } else {
        ExpressiveShapes.Card
    }

    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalNavAnimatedVisibilityScope.current
    val sharedModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "lesson-card-${lesson.id}"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> AppMotionScheme.defaultSpatialSpec() }
            )
        }
    } else {
        Modifier
    }

    val hasFirstBlock = addonSummary?.hasTasks == true || addonSummary?.hasNote == true
    val hasSecondBlock = addonSummary?.hasMaterials == true

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Compact 64dp Left Time Column
        Column(
            modifier = Modifier
                .width(64.dp)
                .padding(top = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = startTimeStr, 
                style = if (status == LessonStatus.CURRENT) {
                    MaterialTheme.typography.titleLargeEmphasized
                } else {
                    MaterialTheme.typography.titleMediumEmphasized
                },
                color = if (status == LessonStatus.CURRENT) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = endTimeStr, 
                style = MaterialTheme.typography.bodyMedium, 
                fontWeight = FontWeight.Medium,
                color = if (status == LessonStatus.CURRENT) MaterialTheme.colorScheme.primary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        
        // Dominant Lesson Card
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(sharedModifier)
                .animateContentSize(animationSpec = AppMotionScheme.defaultSpatialSpec()),
            shape = cardShape,
            color = containerColor,
            contentColor = contentColor,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            onClick = onClick
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp)
            ) {
                if (status == LessonStatus.CURRENT) {
                    val totalMinutes = ChronoUnit.MINUTES.between(lesson.startTime, lesson.endTime).coerceAtLeast(1)
                    val passedMinutes = ChronoUnit.MINUTES.between(lesson.startTime, currentTime)
                    val progress = (passedMinutes.toFloat() / totalMinutes.toFloat()).coerceIn(0f, 1f)
                    val remaining = (totalMinutes - passedMinutes).coerceAtLeast(0)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ExpressiveShapeBadge(
                            polygon = MaterialShapes.Sunny,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            icon = Icons.Rounded.PlayArrow,
                            iconSize = 13.dp,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Идет сейчас • Осталось $remaining мин",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(10.dp))
                    
                    LinearWavyProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.24f)
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Top Badges Row: Type (Semantic Role), Control Point (Tertiary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = typeBadgeColors.container,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Text(
                                text = typeName,
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = typeBadgeColors.content,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val hasControlPoint = controlPoints.isNotEmpty()
                        val isPractical = lesson.type.contains("практ", ignoreCase = true) || lesson.type.contains("семинар", ignoreCase = true)
                        
                        if (hasControlPoint && isPractical) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = "КТ",
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    if (status == LessonStatus.PAST) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            Text(
                                text = "Завершилась",
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(10.dp))
                
                // Subject Title
                Text(
                    text = lesson.title, 
                    style = if (status == LessonStatus.CURRENT) {
                        MaterialTheme.typography.titleLargeEmphasized
                    } else {
                        MaterialTheme.typography.titleMediumEmphasized
                    },
                    color = contentColor,
                    lineHeight = 23.sp
                )
                
                Spacer(modifier = Modifier.height(10.dp))
                
                // Bottom Row: Teacher Name & Room Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = lesson.teacher, 
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Normal,
                        color = if (status == LessonStatus.CURRENT) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.84f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    
                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        shape = CircleShape,
                        color = if (status == LessonStatus.CURRENT) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Place, 
                                contentDescription = null, 
                                modifier = Modifier.size(14.dp), 
                                tint = if (status == LessonStatus.CURRENT) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = roomFormatted, 
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = if (status == LessonStatus.CURRENT) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
                
                // --- BENTO ADDONS FOOTER: BLOCK 1 (Tasks & Notes) ---
                AnimatedVisibility(
                    visible = hasFirstBlock,
                    enter = expandVertically(AppMotionScheme.defaultSpatialSpec()) + fadeIn(AppMotionScheme.fastEffectsSpec()),
                    exit = shrinkVertically(AppMotionScheme.defaultSpatialSpec()) + fadeOut(AppMotionScheme.fastEffectsSpec())
                ) {
                    val bentoCardBg = if (status == LessonStatus.CURRENT) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }

                    Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                        if (addonSummary?.hasTasks == true) {
                            val tasks = addonSummary.tasks
                            val firstTask = tasks.firstOrNull { !it.isCompleted } ?: tasks.first()
                            val formattedTaskTitle = firstTask.title.replaceFirstChar { it.uppercase() }
                            val isCompleted = firstTask.isCompleted

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = bentoCardBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = formattedTaskTitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                        color = if (isCompleted) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f) else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        lineHeight = 18.sp,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (tasks.size > 1) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = "+${tasks.size - 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (addonSummary?.hasNote == true) {
                            if (addonSummary.hasTasks) {
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = bentoCardBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Notes,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = addonSummary.noteText ?: "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        lineHeight = 18.sp,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // --- BENTO ADDONS FOOTER: BLOCK 2 (Materials) ---
                AnimatedVisibility(
                    visible = hasSecondBlock,
                    enter = expandVertically(AppMotionScheme.defaultSpatialSpec()) + fadeIn(AppMotionScheme.fastEffectsSpec()),
                    exit = shrinkVertically(AppMotionScheme.defaultSpatialSpec()) + fadeOut(AppMotionScheme.fastEffectsSpec())
                ) {
                    val materials = addonSummary?.materials ?: emptyList()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        materials.take(2).forEach { mat ->
                            val icon = when (mat.type) {
                                "URL", "LINK" -> Icons.Rounded.Link
                                "IMAGE" -> Icons.Rounded.Image
                                else -> Icons.Rounded.AttachFile
                            }
                            val displayName = mat.fileName ?: mat.title

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (materials.size > 2) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "+${materials.size - 2}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
