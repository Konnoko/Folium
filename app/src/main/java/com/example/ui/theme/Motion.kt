package com.example.ui.theme

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith

/**
 * Unified botanical bloom transition language shared across every screen, modal overlay,
 * theme color transition, and content switch so nothing snaps abruptly.
 */
object FoliumMotion {
    const val ENTER_DURATION_MS = 320
    const val EXIT_DURATION_MS = 240

    val screenEnter: EnterTransition =
        fadeIn(tween(ENTER_DURATION_MS, easing = FastOutSlowInEasing)) +
            scaleIn(initialScale = 0.965f, animationSpec = tween(ENTER_DURATION_MS, easing = FastOutSlowInEasing))

    val screenExit: ExitTransition =
        fadeOut(tween(EXIT_DURATION_MS, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 1.02f, animationSpec = tween(EXIT_DURATION_MS, easing = FastOutSlowInEasing))

    val screenPopEnter: EnterTransition =
        fadeIn(tween(ENTER_DURATION_MS, easing = FastOutSlowInEasing)) +
            scaleIn(initialScale = 1.02f, animationSpec = tween(ENTER_DURATION_MS, easing = FastOutSlowInEasing))

    val screenPopExit: ExitTransition =
        fadeOut(tween(EXIT_DURATION_MS, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 0.965f, animationSpec = tween(EXIT_DURATION_MS, easing = FastOutSlowInEasing))

    val panelEnter: EnterTransition =
        fadeIn(tween(280, easing = FastOutSlowInEasing)) +
            scaleIn(initialScale = 0.97f, animationSpec = tween(280, easing = FastOutSlowInEasing))

    val panelExit: ExitTransition =
        fadeOut(tween(220, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 0.97f, animationSpec = tween(220, easing = FastOutSlowInEasing))

    fun <S> contentTransition(): AnimatedContentTransitionScope<S>.() -> ContentTransform = {
        (fadeIn(tween(300, easing = FastOutSlowInEasing)) +
            scaleIn(initialScale = 0.975f, animationSpec = tween(300, easing = FastOutSlowInEasing)))
            .togetherWith(
                fadeOut(tween(220, easing = FastOutSlowInEasing)) +
                    scaleOut(targetScale = 0.975f, animationSpec = tween(220, easing = FastOutSlowInEasing))
            )
    }

    val colorSpec = tween<androidx.compose.ui.graphics.Color>(
        durationMillis = 320,
        easing = FastOutSlowInEasing
    )

    val layoutSpring = spring<androidx.compose.ui.unit.IntSize>(
        dampingRatio = 0.82f,
        stiffness = Spring.StiffnessMediumLow
    )
}
