package com.mguuschedule.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Official 8-step Material 3 Expressive Shape Scale for MGUU Schedule.
 * - Extra Small (4dp): Compact indicators, subtle menu corners
 * - Small (8dp): Compact tags, inner segmented corners
 * - Medium (12dp): Chips, compact badges
 * - Large (16dp): Text fields, nested Bento tiles, inner cards
 * - Large Increased (20dp): Intermediate elevated containers
 * - Extra Large (28dp): Hero cards, dialogs, bottom sheets
 * - Extra Large Increased (32dp): Prominent hero surfaces
 * - Extra Extra Large (48dp): Full-width showcase panels
 */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    largeIncreased = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
    extraLargeIncreased = RoundedCornerShape(32.dp),
    extraExtraLarge = RoundedCornerShape(48.dp)
)

/**
 * Единые экспрессивные формы MD3E (включая сегментированные списки в стиле Pixel Settings).
 */
object ExpressiveShapes {
    val Card: Shape = RoundedCornerShape(24.dp)
    val HeroCard: Shape = AppShapes.extraLarge
    val ExtraHeroCard: Shape = AppShapes.extraLargeIncreased
    val InnerCard: Shape = AppShapes.large
    val InputField: Shape = AppShapes.large
    val SearchBar: Shape = CircleShape
    val BottomSheet: Shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val Dialog: Shape = AppShapes.extraLarge

    val SegmentedSingle: Shape = RoundedCornerShape(24.dp)
    val SegmentedTop: Shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
    val SegmentedMiddle: Shape = RoundedCornerShape(6.dp)
    val SegmentedBottom: Shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)

    fun segmentedItem(index: Int, total: Int): Shape {
        if (total <= 1) return SegmentedSingle
        return when (index) {
            0 -> SegmentedTop
            total - 1 -> SegmentedBottom
            else -> SegmentedMiddle
        }
    }
}
