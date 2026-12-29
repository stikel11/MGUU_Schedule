package com.mguuschedule.ui.components

import android.app.Application
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.graphicsLayer
import com.mguuschedule.ui.theme.AppMotionScheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.*
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mguuschedule.model.Lesson
import com.mguuschedule.ui.screens.InteractiveFloorMap
import com.mguuschedule.ui.screens.SearchViewModel
import com.mguuschedule.ui.screens.SearchViewModelFactory
import com.mguuschedule.util.SearchResultItem
import com.mguuschedule.util.formatClassroom
import com.mguuschedule.util.rememberHapticFeedback
import java.time.format.TextStyle
import java.util.Locale

private val localeRu = Locale.forLanguageTag("ru")
private val SEARCH_FILTERS = listOf("Все", "Предмет", "Преподаватель", "Аудитория")
private val SEARCH_FILTER_LABELS = listOf("Все", "Предмет", "Препод", "Ауд.")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchOverlay(
    onDismiss: () -> Unit,
    allLessons: List<Lesson>, // Сохраняем обратную совместимость для параметров
    onLessonClick: (Lesson) -> Unit,
    onTeacherClick: (String) -> Unit = {},
    viewModel: SearchViewModel = viewModel(
        factory = SearchViewModelFactory(LocalContext.current.applicationContext as Application)
    )
) {
    val haptic = rememberHapticFeedback()
    val uiState by viewModel.uiState.collectAsState()
    val query by viewModel.query.collectAsState()
    
    val selectedFilter = uiState.selectedFilter
    val results = uiState.results
    
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val searchBarState = rememberSearchBarState()
    val textFieldState = rememberTextFieldState(initialText = query)

    LaunchedEffect(textFieldState.text) {
        val currentText = textFieldState.text.toString()
        if (currentText != query) {
            viewModel.onQueryChanged(currentText)
        }
    }
    LaunchedEffect(query) {
        if (textFieldState.text.toString() != query) {
            textFieldState.setTextAndPlaceCursorAtEnd(query)
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    val handleBack = {
        focusManager.clearFocus()
        keyboardController?.hide()
        onDismiss()
    }

    val scope = rememberCoroutineScope()
    val clearBackProgress = remember { Animatable(0f) }
    var clearSwipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }

    PredictiveBackHandler(enabled = query.isNotEmpty()) { progressFlow ->
        try {
            progressFlow.collect { event ->
                clearSwipeEdge = event.swipeEdge
                clearBackProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            textFieldState.clearText()
            viewModel.onQueryChanged("")
            clearBackProgress.animateTo(0f, AppMotionScheme.fastSpatialSpec())
        } catch (_: CancellationException) {
            scope.launch {
                clearBackProgress.animateTo(0f, AppMotionScheme.defaultSpatialSpec())
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(top = 8.dp)
                .clipToBounds()
        ) {
            // Официальный Material 3 Expressive SearchBar (contained style)
            SearchBar(
                state = searchBarState,
                colors = SearchBarDefaults.containedColors(state = searchBarState),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .graphicsLayer {
                        val p = AppMotionScheme.StandardDecelerateEasing.transform(clearBackProgress.value.coerceIn(0f, 1f))
                        val dir = if (clearSwipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                        translationX = dir * 16.dp.toPx() * p
                        val s = 1f - (p * 0.03f)
                        scaleX = s
                        scaleY = s
                    },
                inputField = {
                    SearchBarDefaults.InputField(
                        state = textFieldState,
                        onSearch = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        },
                        expanded = false,
                        onExpandedChange = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        placeholder = { Text("Предмет, преподаватель, 425, КТ...") },
                        leadingIcon = {
                            IconButton(onClick = {
                                haptic.lightTick()
                                handleBack()
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
                            }
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = {
                                    haptic.lightTick()
                                    textFieldState.clearText()
                                    viewModel.onQueryChanged("")
                                }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Очистить")
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        colors = SearchBarDefaults.containedColors(state = searchBarState).inputFieldColors
                    )
                }
            )

            // Официальная connected-группа фильтров Material 3 Expressive
            val selectedFilterIndex = SEARCH_FILTERS.indexOf(selectedFilter).coerceAtLeast(0)
            ExpressiveConnectedSingleChoiceGroup(
                options = SEARCH_FILTER_LABELS,
                selectedIndex = selectedFilterIndex,
                onOptionSelected = { index ->
                    viewModel.onFilterSelected(SEARCH_FILTERS[index])
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )

            // Списочный результат по типам
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (query.isEmpty()) {
                    item(key = "empty_state", contentType = "empty") {
                        ExpressiveEmptyState(
                            title = "Найдите занятие",
                            subtitle = "По предмету, преподавателю, аудитории, дате или 'КТ'",
                            polygon = MaterialShapes.Gem,
                            icon = Icons.Rounded.Search,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                } else if (results.isEmpty()) {
                    item(key = "no_results_state", contentType = "no_results") {
                        ExpressiveEmptyState(
                            title = "Ничего не найдено",
                            subtitle = "Проверьте правильность запроса или смените выбранный фильтр",
                            polygon = MaterialShapes.Cookie7Sided,
                            icon = Icons.Rounded.SearchOff,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                } else {
                    items(
                        items = results,
                        key = { item ->
                            when (item) {
                                is SearchResultItem.TeacherCard -> "teacher_${item.teacherName}"
                                is SearchResultItem.RoomCard -> "room_${item.room}"
                                is SearchResultItem.DateHeader -> "date_${item.date}"
                                is SearchResultItem.ControlPointHeader -> "cp_header"
                                is SearchResultItem.ControlPointCard -> "cp_${item.uniqueId}"
                                is SearchResultItem.SectionHeader -> "section_${item.title}"
                                is SearchResultItem.LessonCard -> "lesson_${item.lesson.id}_${item.lesson.date}"
                            }
                        },
                        contentType = { it::class.java }
                    ) { item ->
                        when (item) {
                            is SearchResultItem.TeacherCard -> {
                                SearchTeacherCard(
                                    teacherName = item.teacherName,
                                    rating = item.campusProfile?.rating,
                                    reviewCount = item.campusProfile?.reviewCount,
                                    onClick = {
                                        haptic.click()
                                        onTeacherClick(item.teacherName)
                                    }
                                )
                            }
                            is SearchResultItem.RoomCard -> {
                                SearchRoomCard(
                                    room = item.room,
                                    floorNumber = item.floorNumber,
                                    floorResId = item.floorImageResId
                                )
                            }
                            is SearchResultItem.DateHeader -> {
                                SearchDateHeader(
                                    dateText = item.dateText,
                                    dayOfWeekText = item.dayOfWeekText
                                )
                            }
                            is SearchResultItem.ControlPointHeader -> {
                                SearchSectionTitle(title = item.title)
                            }
                            is SearchResultItem.ControlPointCard -> {
                                SearchControlPointCard(item)
                            }
                            is SearchResultItem.SectionHeader -> {
                                SearchSectionTitle(title = item.title)
                            }
                            is SearchResultItem.LessonCard -> {
                                SearchItemCard(
                                    lesson = item.lesson,
                                    onClick = {
                                        haptic.click()
                                        onLessonClick(item.lesson)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchTeacherCard(
    teacherName: String,
    rating: Float?,
    reviewCount: Int?,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Преподаватель",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = teacherName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (rating != null && rating > 0f) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = String.format(Locale.US, "%.1f", rating),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (reviewCount != null && reviewCount > 0) {
                            Text(
                                text = " · $reviewCount отзывов",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = "Профиль",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SearchRoomCard(
    room: String,
    floorNumber: String,
    floorResId: Int?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Аудитория $room",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (floorNumber.isNotBlank()) {
                Text(
                    text = "$floorNumber этаж",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (floorResId != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    InteractiveFloorMap(
                        imageResId = floorResId,
                        contentDescription = "Схема $floorNumber этажа",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
fun SearchDateHeader(dateText: String, dayOfWeekText: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = dateText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = dayOfWeekText,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SearchSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
    )
}

@Composable
fun SearchControlPointCard(item: SearchResultItem.ControlPointCard) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.subjectName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.pointName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = item.dateText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.scoreText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun SearchItemCard(lesson: Lesson, onClick: () -> Unit) {
    val dateText = remember(lesson.date) {
        val dayName = lesson.date.dayOfWeek.getDisplayName(TextStyle.SHORT, localeRu)
            .replaceFirstChar { it.uppercase() }
        "$dayName, ${lesson.date.dayOfMonth} ${lesson.date.month.getDisplayName(TextStyle.SHORT, localeRu)}"
    }
    val roomFormatted = remember(lesson.room) {
        formatClassroom(lesson.room)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = lesson.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            
            if (lesson.teacher.isNotBlank() && lesson.teacher != "—") {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = lesson.teacher,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SearchChip(text = dateText)
                SearchChip(text = lesson.type)
                SearchChip(text = roomFormatted, isPrimary = true)
            }
        }
    }
}

@Composable
fun SearchChip(text: String, isPrimary: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isPrimary) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            color = if (isPrimary) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Medium
        )
    }
}
