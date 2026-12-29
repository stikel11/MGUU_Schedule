package com.mguuschedule.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mguuschedule.ui.theme.AppMotionScheme
import com.mguuschedule.util.SemanticHapticFeedback
import com.mguuschedule.util.rememberHapticFeedback
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WeekCalendar(
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    unreadNotificationCount: Int = 0,
    onNotificationHistoryClick: () -> Unit = {},
    onShareDayClick: () -> Unit = {},
    onShareDayWithStyle: ((Int) -> Unit)? = null,
    onShareDayAsText: (() -> Unit)? = null,
    onSettingsClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showMonthPicker by remember { mutableStateOf(false) }
    var showShareMenu by remember { mutableStateOf(false) }
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    val locale = remember { Locale.forLanguageTag("ru") }
    
    val today = remember { LocalDate.now() }
    val baseMonday = remember(today) {
        today.minusDays(today.dayOfWeek.value.toLong() - 1)
    }
    
    val totalWeeks = 10000
    val centerPage = totalWeeks / 2
    
    val initialPage = remember {
        val selectedMonday = selectedDate.minusDays(selectedDate.dayOfWeek.value.toLong() - 1)
        val weekDiff = ChronoUnit.WEEKS.between(baseMonday, selectedMonday).toInt()
        centerPage + weekDiff
    }
    
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { totalWeeks }
    )
    val haptic = rememberHapticFeedback()

    val selectedMondayOfDate = remember(selectedDate) {
        selectedDate.minusDays(selectedDate.dayOfWeek.value.toLong() - 1)
    }

    val displayMonth by remember(selectedMondayOfDate, selectedDate) {
        derivedStateOf {
            val visibleMonday = baseMonday.plusWeeks((pagerState.currentPage - centerPage).toLong())
            val displayDate = if (visibleMonday.isEqual(selectedMondayOfDate)) selectedDate else visibleMonday
            displayDate.month
        }
    }

    val displayMonthName = remember(displayMonth, locale) {
        displayMonth.getDisplayName(TextStyle.FULL_STANDALONE, locale)
            .replaceFirstChar { it.uppercase() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
    ) {
        // Top Row: Month Picker Button and SplitButtonLayout Share action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Month Selector Button - M3 Expressive Pill Badge
            Surface(
                onClick = { 
                    haptic.lightTick()
                    showMonthPicker = true 
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.height(40.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayMonthName,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        Icons.Rounded.ArrowDropDown, 
                        contentDescription = null, 
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Right Action Control: Official M3 Expressive SplitButtonLayout for Share
            val shareChevronRotation by animateFloatAsState(
                targetValue = if (showShareMenu) 180f else 0f,
                animationSpec = tween(durationMillis = 200),
                label = "share_split_chevron"
            )
            Box {
                SplitButtonLayout(
                    leadingButton = {
                        SplitButtonDefaults.TonalLeadingButton(
                            onClick = {
                                haptic.click()
                                onShareDayClick()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize)
                            )
                            Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                            Text(
                                text = "Поделиться",
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                maxLines = 1
                            )
                        }
                    },
                    trailingButton = {
                        SplitButtonDefaults.TonalTrailingButton(
                            checked = showShareMenu,
                            onCheckedChange = {
                                haptic.lightTick()
                                showShareMenu = it
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Варианты отправки расписания",
                                modifier = Modifier
                                    .size(SplitButtonDefaults.TrailingIconSize)
                                    .graphicsLayer { rotationZ = shareChevronRotation }
                            )
                        }
                    }
                )
                DropdownMenu(
                    expanded = showShareMenu,
                    onDismissRequest = { showShareMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Постер (текущая тема)") },
                        leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                        onClick = {
                            showShareMenu = false
                            haptic.click()
                            if (onShareDayWithStyle != null) onShareDayWithStyle(0) else onShareDayClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Тёмный постер") },
                        leadingIcon = { Icon(Icons.Rounded.DarkMode, contentDescription = null) },
                        onClick = {
                            showShareMenu = false
                            haptic.click()
                            if (onShareDayWithStyle != null) onShareDayWithStyle(1) else onShareDayClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Светлый постер") },
                        leadingIcon = { Icon(Icons.Rounded.LightMode, contentDescription = null) },
                        onClick = {
                            showShareMenu = false
                            haptic.click()
                            if (onShareDayWithStyle != null) onShareDayWithStyle(2) else onShareDayClick()
                        }
                    )
                    if (onShareDayAsText != null) {
                        DropdownMenuItem(
                            text = { Text("Отправить текстом") },
                            leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null) },
                            onClick = {
                                showShareMenu = false
                                haptic.click()
                                onShareDayAsText()
                            }
                        )
                    }
                }
            }
        }

        if (showMonthPicker) {
            ModalBottomSheet(
                onDismissRequest = { showMonthPicker = false },
                sheetState = sheetState,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 36.dp, start = 20.dp, end = 20.dp)
                ) {
                    Text(
                        text = "Выберите месяц",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 20.dp)
                    )
                    val months = remember(locale) {
                        Month.entries.map { month ->
                            month to month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
                                .replaceFirstChar { it.uppercase() }
                        }
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = months,
                            key = { it.first.name },
                            contentType = { "month" }
                        ) { (month, name) ->
                            val isSelected = displayMonth == month
                            Surface(
                                onClick = {
                                    haptic.selection()
                                    val newDate = LocalDate.of(selectedDate.year, month.value, 1)
                                    onDateSelected(newDate)
                                    showMonthPicker = false
                                },
                                shape = RoundedCornerShape(20.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                border = if (!isSelected) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)) else null,
                                modifier = Modifier.height(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
            key = { it }
        ) { page ->
            val weekMonday = remember(page) { baseMonday.plusWeeks((page - centerPage).toLong()) }
            val days = remember(weekMonday) { (0..6).map { weekMonday.plusDays(it.toLong()) } }
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                days.forEach { date ->
                    val isSameMonth = date.month == displayMonth
                    DayItem(
                        date = date,
                        isSelected = date.isEqual(selectedDate),
                        isToday = date.isEqual(today),
                        isSameMonth = isSameMonth,
                        onClick = { 
                            haptic.selection()
                            onDateSelected(date) 
                        },
                        modifier = Modifier.weight(1f),
                        locale = locale
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.height(12.dp))
    }
    
    LaunchedEffect(selectedDate) {
        val targetMonday = selectedDate.minusDays(selectedDate.dayOfWeek.value.toLong() - 1)
        val weekDiff = ChronoUnit.WEEKS.between(baseMonday, targetMonday).toInt()
        val targetPage = centerPage + weekDiff
        
        if (targetPage in 0 until totalWeeks && pagerState.currentPage != targetPage) {
            pagerState.animateScrollToPage(targetPage)
        }
    }

    val settledPage by remember { derivedStateOf { pagerState.settledPage } }
    LaunchedEffect(settledPage) {
        val weekMonday = baseMonday.plusWeeks((settledPage - centerPage).toLong())
        val currentSelectedMonday = selectedDate.minusDays(selectedDate.dayOfWeek.value.toLong() - 1)
        
        if (!weekMonday.isEqual(currentSelectedMonday)) {
            onDateSelected(weekMonday)
        }
    }
}

@Composable
fun DayItem(
    date: LocalDate,
    isSelected: Boolean,
    isSameMonth: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    locale: Locale = Locale.forLanguageTag("ru"),
    isToday: Boolean = remember(date) { date.isEqual(LocalDate.now()) }
) {
    val dayName = remember(date, locale) {
        date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
            .replaceFirstChar { it.uppercase() }
    }
    val dayNumber = remember(date) { date.dayOfMonth.toString() }

    val isWeekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY

    val targetTextColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        isToday -> MaterialTheme.colorScheme.onTertiaryContainer
        isWeekend -> MaterialTheme.colorScheme.error.copy(alpha = if (isSameMonth) 1f else 0.55f)
        !isSameMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f)
        else -> MaterialTheme.colorScheme.onSurface
    }
    
    val targetLabelColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.90f)
        isToday -> MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.90f)
        isWeekend -> MaterialTheme.colorScheme.error.copy(alpha = if (isSameMonth) 0.90f else 0.55f)
        !isSameMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    // Effects Motion for color transitions (Standard M3 Effects)
    val textColor by animateColorAsState(
        targetValue = targetTextColor,
        animationSpec = AppMotionScheme.fastEffectsSpec(),
        label = "textColor"
    )
    val labelColor by animateColorAsState(
        targetValue = targetLabelColor,
        animationSpec = AppMotionScheme.fastEffectsSpec(),
        label = "labelColor"
    )
    val backgroundColorState = animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.primary
            isToday -> MaterialTheme.colorScheme.tertiaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = AppMotionScheme.fastEffectsSpec(),
        label = "bgColor"
    )

    // Spatial Motion for scale transition
    val scaleState = animateFloatAsState(
        targetValue = if (isSelected) 1.02f else 0.96f,
        animationSpec = AppMotionScheme.fastSpatialSpec(),
        label = "scale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .height(76.dp)
            .graphicsLayer {
                scaleX = scaleState.value
                scaleY = scaleState.value
            }
            .clip(RoundedCornerShape(22.dp))
            .drawBehind {
                drawRect(backgroundColorState.value)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 10.dp, horizontal = 4.dp)
    ) {
        Text(
            text = dayName, 
            style = MaterialTheme.typography.labelMedium, 
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = labelColor
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = dayNumber, 
            style = MaterialTheme.typography.titleLarge, 
            fontWeight = FontWeight.ExtraBold, 
            color = textColor
        )
    }
}
