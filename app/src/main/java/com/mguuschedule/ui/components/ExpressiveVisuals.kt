package com.mguuschedule.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

val LocalNavAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Декоративный контейнер на основе официальных фигур `MaterialShapes` (`RoundedPolygon`).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveShapeBadge(
    polygon: RoundedPolygon,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconSize: Dp = 24.dp,
    content: (@Composable BoxScope.() -> Unit)? = null
) {
    Surface(
        modifier = modifier,
        shape = polygon.toShape(),
        color = containerColor,
        contentColor = contentColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            when {
                content != null -> content()
                icon != null -> Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                    tint = contentColor
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private class ScaledMorphShape(
    private val morph: Morph,
    private val progress: Float
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path()
        morph.toPath(progress = progress.coerceIn(0f, 1f), path = path)
        val matrix = Matrix().apply {
            scale(x = size.width, y = size.height)
        }
        path.transform(matrix)
        return Outline.Generic(path)
    }
}

/**
 * Контейнер с пружинным морфингом между двумя официальными формами `MaterialShapes`.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MorphingShapeBadge(
    from: RoundedPolygon,
    to: RoundedPolygon,
    morphToSecond: Boolean,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconSize: Dp = 24.dp,
    content: (@Composable BoxScope.() -> Unit)? = null
) {
    val morph = remember(from, to) { Morph(start = from, end = to) }
    val progress by animateFloatAsState(
        targetValue = if (morphToSecond) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "shape_morph_progress"
    )
    val shape = remember(morph, progress) { ScaledMorphShape(morph, progress) }

    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        contentColor = contentColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            when {
                content != null -> content()
                icon != null -> Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                    tint = contentColor
                )
            }
        }
    }
}

/**
 * Выразительное пустое состояние с крупной органической фигурой `MaterialShapes`
 * и `*Emphasized`-типографикой Material 3 Expressive.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveEmptyState(
    title: String,
    subtitle: String,
    polygon: RoundedPolygon,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    emoji: String? = null,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ExpressiveShapeBadge(
            polygon = polygon,
            containerColor = containerColor,
            contentColor = contentColor,
            modifier = Modifier.size(88.dp),
            icon = icon,
            iconSize = 36.dp,
            content = if (emoji != null) {
                {
                    Text(
                        text = emoji,
                        style = MaterialTheme.typography.headlineLarge
                    )
                }
            } else {
                null
            }
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmallEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(18.dp))
            FilledTonalButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLargeEmphasized
                )
            }
        }
    }
}

data class LessonBadgePalette(
    val container: Color,
    val content: Color
)

/**
 * Семантическая палитра бейджа типа занятия по официальным контейнерным ролям M3.
 */
@Composable
fun lessonTypeBadgeColors(lessonType: String, isCurrent: Boolean): LessonBadgePalette {
    val scheme = MaterialTheme.colorScheme
    if (isCurrent) {
        return LessonBadgePalette(
            container = scheme.onPrimaryContainer.copy(alpha = 0.14f),
            content = scheme.onPrimaryContainer
        )
    }
    val lower = lessonType.lowercase()
    return when {
        lower.contains("экз") || lower.contains("зач") || lower.contains("аттест") || lower.contains("контрол") ->
            LessonBadgePalette(scheme.errorContainer, scheme.onErrorContainer)
        lower.contains("лекц") ->
            LessonBadgePalette(scheme.primaryContainer, scheme.onPrimaryContainer)
        lower.contains("практ") || lower.contains("семинар") || lower.contains("лаб") ->
            LessonBadgePalette(scheme.tertiaryContainer, scheme.onTertiaryContainer)
        else ->
            LessonBadgePalette(scheme.secondaryContainer, scheme.onSecondaryContainer)
    }
}
