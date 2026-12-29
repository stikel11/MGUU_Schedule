package com.mguuschedule.ui.theme

import androidx.activity.BackEventCompat
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.MotionScheme
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.IntOffset

/**
 * Единая система движения на базе официального Material 3 Expressive `MotionScheme`.
 *
 * - Локальные spring-спецификации делегируются напрямую `MotionScheme.expressive()`.
 * - Полноэкранные переходы вперёд/назад используют мягкую пружину без перелёта за край экрана
 *   (`dampingRatio = 0.92f`), чтобы при переходе не возникали чёрные зазоры.
 * - Интерактивный жест Predictive Back (`predictivePopEnterTransition` / `predictivePopExitTransition`)
 *   остаётся на линейно скраббируемом `tween`, так как Navigation Compose 2.10+ синхронизирует его
 *   с прогрессом жеста `0f..1f`.
 */
object AppMotionScheme {

    private val ExpressiveScheme: MotionScheme = MotionScheme.expressive()

    val StandardEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val StandardDecelerateEasing = CubicBezierEasing(0f, 0f, 0f, 1f)
    val PredictiveBackEasing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)
    val EmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerateEasing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    // --- Официальные MD3 Expressive Spatial & Effects Springs ---
    fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = ExpressiveScheme.fastSpatialSpec()

    fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = ExpressiveScheme.defaultSpatialSpec()

    fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = ExpressiveScheme.slowSpatialSpec()

    fun <T> expressiveSpatialSpec(): FiniteAnimationSpec<T> = ExpressiveScheme.defaultSpatialSpec()

    fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = ExpressiveScheme.fastEffectsSpec()

    fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = ExpressiveScheme.defaultEffectsSpec()

    fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = ExpressiveScheme.slowEffectsSpec()

    // Пружина для полноэкранного сдвига без перелёта за границу экрана
    private val DetailSlideSpring: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.92f,
        stiffness = 380f
    )
    private val DetailScaleSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.92f,
        stiffness = 380f
    )

    // 1. Переключение верхнеуровневых вкладок (spring-based MD3E Fade Through)
    fun tabEnterTransition(): EnterTransition =
        fadeIn(
            animationSpec = ExpressiveScheme.defaultEffectsSpec()
        ) + scaleIn(
            initialScale = 0.96f,
            animationSpec = ExpressiveScheme.defaultSpatialSpec()
        )

    fun tabExitTransition(): ExitTransition =
        fadeOut(
            animationSpec = ExpressiveScheme.fastEffectsSpec()
        )

    // 2. Переход вперёд на детальный экран (spring-interruptible без перелёта за край)
    fun detailEnterTransition(): EnterTransition =
        slideInHorizontally(
            animationSpec = DetailSlideSpring,
            initialOffsetX = { fullWidth -> fullWidth }
        )

    fun detailBackgroundExitTransition(): ExitTransition =
        slideOutHorizontally(
            animationSpec = DetailSlideSpring,
            targetOffsetX = { fullWidth -> -(fullWidth * 0.24f).toInt() }
        ) + scaleOut(
            targetScale = 0.94f,
            transformOrigin = TransformOrigin.Center,
            animationSpec = DetailScaleSpring
        )

    // 3. Возврат по кнопке «Назад» (TopBar / 3-кнопочная навигация)
    fun detailBackgroundPopEnterTransition(): EnterTransition =
        slideInHorizontally(
            animationSpec = DetailSlideSpring,
            initialOffsetX = { fullWidth -> -(fullWidth * 0.24f).toInt() }
        ) + scaleIn(
            initialScale = 0.94f,
            transformOrigin = TransformOrigin.Center,
            animationSpec = DetailScaleSpring
        )

    fun detailPopExitTransition(): ExitTransition =
        slideOutHorizontally(
            animationSpec = DetailSlideSpring,
            targetOffsetX = { fullWidth -> fullWidth }
        ) + scaleOut(
            targetScale = 0.92f,
            transformOrigin = TransformOrigin.Center,
            animationSpec = DetailScaleSpring
        )

    // 4. Нативный Predictive Back жест в NavHost 2.10+ с учётом края свайпа (EDGE_LEFT / EDGE_RIGHT).
    // Остаётся на tween, чтобы прогресс свайпа скраббился строго 1:1.
    fun detailPredictivePopEnterTransition(swipeEdge: Int): EnterTransition {
        val direction = if (swipeEdge == BackEventCompat.EDGE_RIGHT) -1 else 1
        return slideInHorizontally(
            animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
            initialOffsetX = { fullWidth -> -(direction * (fullWidth * 0.24f)).toInt() }
        ) + scaleIn(
            initialScale = 0.94f,
            transformOrigin = TransformOrigin.Center,
            animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing)
        )
    }

    fun detailPredictivePopExitTransition(swipeEdge: Int): ExitTransition {
        val direction = if (swipeEdge == BackEventCompat.EDGE_RIGHT) -1 else 1
        return slideOutHorizontally(
            animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
            targetOffsetX = { fullWidth -> direction * fullWidth }
        ) + scaleOut(
            targetScale = 0.92f,
            transformOrigin = TransformOrigin.Center,
            animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing)
        )
    }
}
