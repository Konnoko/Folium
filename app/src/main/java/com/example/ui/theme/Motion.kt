package com.example.ui.theme

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize

/**
 * Unified, immediate-response editorial motion language tuned for 60Hz–120Hz displays.
 * All transitions favor fast initial velocity + silky exponential deceleration so taps
 * never feel sluggish or delayed.
 */
object FoliumMotion {
    const val ENTER_DURATION_MS = 250
    const val EXIT_DURATION_MS = 180

    val EditorialDecelEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val EditorialExitEasing = CubicBezierEasing(0.18f, 0.9f, 0.25f, 1f)

    val SheetEnterSpring = spring<Float>(
        dampingRatio = 0.92f,
        stiffness = 540f
    )

    val SheetExitTween = tween<Float>(
        durationMillis = 190,
        easing = EditorialExitEasing
    )

    val PagerSpring = spring<Float>(
        dampingRatio = 0.92f,
        stiffness = 540f
    )

    val CollapseSpring = spring<Float>(
        dampingRatio = 0.94f,
        stiffness = 520f
    )

    // Calm, unhurried Notion-style tab transition (400ms total) tuned for relaxing reading.
    val NotionGlideEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val NotionExitEasing = CubicBezierEasing(0.4f, 0f, 1f, 1f)
    const val NOTION_TAB_INDICATOR_MS = 400
    const val NOTION_TAB_OUT_MS = 130
    const val NOTION_TAB_IN_MS = 270

    val screenEnter: EnterTransition =
        fadeIn(tween(ENTER_DURATION_MS, easing = EditorialDecelEasing)) +
            scaleIn(initialScale = 0.985f, animationSpec = tween(ENTER_DURATION_MS, easing = EditorialDecelEasing))

    val screenExit: ExitTransition =
        fadeOut(tween(EXIT_DURATION_MS, easing = EditorialExitEasing))

    val screenPopEnter: EnterTransition =
        fadeIn(tween(ENTER_DURATION_MS, easing = EditorialDecelEasing))

    val screenPopExit: ExitTransition =
        fadeOut(tween(EXIT_DURATION_MS, easing = EditorialExitEasing)) +
            scaleOut(targetScale = 0.985f, animationSpec = tween(EXIT_DURATION_MS, easing = EditorialExitEasing))

    val panelEnter: EnterTransition =
        fadeIn(tween(180, easing = EditorialDecelEasing)) +
            scaleIn(initialScale = 0.985f, animationSpec = tween(180, easing = EditorialDecelEasing))

    val panelExit: ExitTransition =
        fadeOut(tween(130, easing = EditorialExitEasing))

    fun <S> contentTransition(): AnimatedContentTransitionScope<S>.() -> ContentTransform = {
        fadeIn(tween(170, easing = EditorialDecelEasing))
            .togetherWith(fadeOut(tween(120, easing = EditorialExitEasing)))
            .using(SizeTransform(clip = false))
    }

    /**
     * Minimalist directional tab & view switch: subtle horizontal drift + crisp fade,
     * zero scaling so large grids and covers never blur or clip mid-transition.
     */
    fun <S> editorialTabTransition(
        orderOf: (S) -> Int
    ): AnimatedContentTransitionScope<S>.() -> ContentTransform = {
        val targetOrder = orderOf(targetState)
        val initialOrder = orderOf(initialState)
        val forward = targetOrder >= initialOrder
        val driftPx = 24

        val enter = fadeIn(tween(180, easing = EditorialDecelEasing)) +
            slideInHorizontally(tween(200, easing = EditorialDecelEasing)) {
                if (forward) driftPx else -driftPx
            }
        val exit = fadeOut(tween(120, easing = EditorialExitEasing)) +
            slideOutHorizontally(tween(140, easing = EditorialExitEasing)) {
                if (forward) -driftPx / 2 else driftPx / 2
            }
        enter.togetherWith(exit).using(SizeTransform(clip = false))
    }

    val colorSpec = tween<Color>(
        durationMillis = 150,
        easing = FastOutSlowInEasing
    )

    val layoutSpring = spring<IntSize>(
        dampingRatio = 0.90f,
        stiffness = 540f
    )
}
