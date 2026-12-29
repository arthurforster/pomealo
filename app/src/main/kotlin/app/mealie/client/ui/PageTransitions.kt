package app.mealie.client.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.navigation3.ui.NavDisplay
import app.mealie.client.ui.motion.Springs
import app.mealie.client.ui.motion.ahead

/** Default when a page is opened: the new one fades in, the old one sinks back a little. */
internal fun defaultIn(): ContentTransform =
    fadeIn(Springs.calm()) togetherWith
        (fadeOut(Springs.calm(), 0.4f) + scaleOut(Springs.smooth(), 0.95f))

/** The way back for [defaultIn]. */
internal fun defaultOut(): ContentTransform =
    (fadeIn(Springs.calm(), 0.4f) + scaleIn(Springs.smooth(), 0.95f)) togetherWith
        fadeOut(Springs.calm())

/**
 * The recipe page itself grows out of its card and shrinks back into it, while the page underneath
 * stands still.
 */
internal val dish =
    NavDisplay.transitionSpec {
        EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
    } +
        NavDisplay.popTransitionSpec {
            EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
        } +
        NavDisplay.predictivePopTransitionSpec {
            EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
        }

private fun pushIn(): ContentTransform =
    (slideInHorizontally(Springs.offset) { ahead * it / 3 } + fadeIn(Springs.fade())) togetherWith
        (slideOutHorizontally(Springs.offset) { -ahead * it / 6 } + fadeOut(Springs.fade()))

private fun pushOut(): ContentTransform =
    (slideInHorizontally(Springs.offset) { -ahead * it / 6 } + fadeIn(Springs.fade())) togetherWith
        (slideOutHorizontally(Springs.offset) { ahead * it / 3 } + fadeOut(Springs.fade()))

private fun riseIn(): ContentTransform =
    (slideInVertically(Springs.offset) { it } + fadeIn(Springs.fade())) togetherWith
        (scaleOut(Springs.smooth(), 0.92f) + fadeOut(Springs.calm(), 0.3f))

private fun riseOut(): ContentTransform =
    (scaleIn(Springs.smooth(), 0.92f) + fadeIn(Springs.calm(), 0.3f)) togetherWith
        (slideOutVertically(Springs.offset) { it } + fadeOut(Springs.calm()))

/** Slides in from the side, for pages one level deeper. */
internal val push =
    NavDisplay.transitionSpec { pushIn() } +
        NavDisplay.popTransitionSpec { pushOut() } +
        NavDisplay.predictivePopTransitionSpec { pushOut() }

/** Rises from the bottom, for pages with a task of their own such as cooking and editing. */
internal val rise =
    NavDisplay.transitionSpec { riseIn() } +
        NavDisplay.popTransitionSpec { riseOut() } +
        NavDisplay.predictivePopTransitionSpec { riseOut() }
