package com.mguuschedule.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationItemIconPosition
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarArrangement
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mguuschedule.ui.navigation.Screen
import com.mguuschedule.util.rememberHapticFeedback
import kotlinx.coroutines.launch

/**
 * Нижний отступ для скроллируемых списков главных вкладок под `ShortNavigationBar`
 * (на планшетах с `WideNavigationRail` равен `0.dp`).
 */
val LocalBottomNavContentPadding = compositionLocalOf { 0.dp }

/**
 * Официальный Material 3 Expressive `ShortNavigationBar` для компактных (<600dp)
 * и средних (600..839dp) окон.
 */
@Composable
fun ExpressiveBottomNavigationBar(
    items: List<Screen>,
    currentRoute: String?,
    isMediumWidth: Boolean,
    onItemClick: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val arrangement = if (isMediumWidth) {
        ShortNavigationBarArrangement.Centered
    } else {
        ShortNavigationBarArrangement.EqualWeight
    }
    val iconPosition = if (isMediumWidth) {
        NavigationItemIconPosition.Start
    } else {
        NavigationItemIconPosition.Top
    }

    ShortNavigationBar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        windowInsets = ShortNavigationBarDefaults.windowInsets,
        arrangement = arrangement
    ) {
        items.forEach { screen ->
            val isSelected = currentRoute == screen.route
            ShortNavigationBarItem(
                selected = isSelected,
                onClick = {
                    if (isSelected) haptic.lightTick() else haptic.selection()
                    onItemClick(screen)
                },
                iconPosition = iconPosition,
                icon = {
                    Icon(
                        imageVector = if (isSelected) screen.icon else screen.unselectedIcon,
                        contentDescription = null
                    )
                },
                label = {
                    Text(
                        text = screen.title,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }
    }
}

/**
 * Официальный Material 3 Expressive `WideNavigationRail` для широких окон (>=840dp).
 */
@Composable
fun ExpressiveSideNavigationRail(
    items: List<Screen>,
    currentRoute: String?,
    onItemClick: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val railState = rememberWideNavigationRailState(initialValue = WideNavigationRailValue.Collapsed)
    val scope = rememberCoroutineScope()
    val haptic = rememberHapticFeedback()
    val isExpanded = railState.targetValue == WideNavigationRailValue.Expanded

    WideNavigationRail(
        modifier = modifier,
        state = railState,
        header = {
            IconButton(
                onClick = {
                    haptic.lightTick()
                    scope.launch { railState.toggle() }
                }
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.AutoMirrored.Rounded.MenuOpen else Icons.Rounded.Menu,
                    contentDescription = if (isExpanded) "Свернуть меню" else "Развернуть меню"
                )
            }
        }
    ) {
        items.forEach { screen ->
            val isSelected = currentRoute == screen.route
            WideNavigationRailItem(
                railExpanded = isExpanded,
                selected = isSelected,
                onClick = {
                    if (isSelected) haptic.lightTick() else haptic.selection()
                    onItemClick(screen)
                },
                icon = {
                    Icon(
                        imageVector = if (isSelected) screen.icon else screen.unselectedIcon,
                        contentDescription = null
                    )
                },
                label = {
                    Text(
                        text = screen.title,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }
    }
}
