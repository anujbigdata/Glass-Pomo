package com.glasspomo.app.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

internal const val TELEGRAM_TAB_TRANSITION_MS = 260
internal val TelegramTabEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

@Immutable
internal data class CarouselPair<K : Any>(
    val outgoing: K,
    val incoming: K,
    val direction: Int = 1,
)

internal data class CarouselStep<K : Any>(
    val pair: CarouselPair<K>,
    val startProgress: Float,
)

internal fun <K : Any> resolveNextCarouselTransition(
    current: CarouselPair<K>,
    progress: Float,
    target: K,
    tabs: List<K>,
): CarouselStep<K>? {
    if (target == current.incoming) return null
    val isMoving = current.outgoing != current.incoming && progress < 1f
    if (isMoving && target == current.outgoing) {
        return CarouselStep(
            pair = CarouselPair(
                outgoing = current.incoming,
                incoming = current.outgoing,
                direction = -current.direction,
            ),
            startProgress = (1f - progress).coerceIn(0f, 1f),
        )
    }
    val anchor = if (isMoving && progress < 0.5f) current.outgoing else current.incoming
    val fromIndex = tabs.indexOf(anchor)
    val toIndex = tabs.indexOf(target)
    val direction = if (toIndex >= fromIndex || fromIndex < 0 || toIndex < 0) 1 else -1
    return CarouselStep(
        pair = CarouselPair(
            outgoing = anchor,
            incoming = target,
            direction = direction,
        ),
        startProgress = 0f,
    )
}

/**
 * Directional side-by-side carousel host modeled on Telegram's tab switch transition:
 * - Zero alpha crossover: incoming and outgoing pages stay fully opaque (`alpha = 1f`) and slide
 *   strictly horizontally based on [tabs] order (`outgoing`: `0 -> -dir * W`, `incoming`: `dir * W -> 0`).
 * - Layer-only per-frame updates: `translationX` is read inside `placeWithLayer { ... }` so every
 *   120 Hz frame skips recomposition and relayout.
 * - Quiet GPU/DisplayList prewarming: pages in [prepare] are mounted in order after startup and
 *   placed for one near-zero-alpha (`0.004f`) warmup frame behind the active screen so DisplayLists,
 *   glyphs, and glass shaders are warm before first tap, then unplaced completely until selected.
 */
@Composable
internal fun <K : Any> CarouselTabHost(
    selected: K,
    tabs: List<K>,
    modifier: Modifier = Modifier,
    prepare: List<K> = emptyList(),
    content: @Composable (key: K) -> Unit,
) {
    val mounted = remember { mutableStateListOf(selected) }
    val warmedTabs = remember { mutableSetOf<K>(selected) }
    val warmingTabState = remember { mutableStateOf<K?>(null) }

    val pairState = remember { mutableStateOf(CarouselPair(outgoing = selected, incoming = selected)) }
    val progress = remember { Animatable(1f) }

    if (selected !in mounted) {
        SideEffect {
            if (selected !in mounted) mounted.add(selected)
        }
    }

    LaunchedEffect(selected, tabs) {
        val next = resolveNextCarouselTransition(
            current = pairState.value,
            progress = progress.value,
            target = selected,
            tabs = tabs,
        ) ?: return@LaunchedEffect

        warmingTabState.value = null
        pairState.value = next.pair
        progress.snapTo(next.startProgress)

        val remainingFraction = (1f - next.startProgress).coerceIn(0f, 1f)
        val durationMs = (TELEGRAM_TAB_TRANSITION_MS * remainingFraction)
            .roundToInt()
            .coerceIn(120, TELEGRAM_TAB_TRANSITION_MS)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMs,
                easing = TelegramTabEasing,
            ),
        )
        warmedTabs.add(selected)
        pairState.value = CarouselPair(
            outgoing = selected,
            incoming = selected,
            direction = pairState.value.direction,
        )
    }

    LaunchedEffect(prepare) {
        if (prepare.isEmpty()) return@LaunchedEffect
        delay(220)
        for (item in prepare) {
            if (item !in mounted) {
                mounted.add(item)
            }
            // Wait for subcomposition, then place 1 frame behind at minimal alpha (1/255)
            // so Skia compiles shaders & DisplayLists without any visible flash.
            withFrameNanos { }
            val currentPair = pairState.value
            if (currentPair.outgoing == currentPair.incoming && item != selected && item !in warmedTabs) {
                warmingTabState.value = item
                try {
                    withFrameNanos { }
                    warmedTabs.add(item)
                } finally {
                    if (warmingTabState.value == item) warmingTabState.value = null
                }
            }
            delay(140)
        }
    }

    val isTransitioning by remember {
        derivedStateOf {
            val currentPair = pairState.value
            currentPair.outgoing != currentPair.incoming && progress.value < 1f
        }
    }
    val progressState = progress.asState()
    val visibleKeys = if (selected in mounted) mounted.toList() else mounted + selected

    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            for (item in visibleKeys) {
                key(item) {
                    val isActiveState by rememberUpdatedState(item == selected)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .carouselPageGate { isActiveState },
                    ) {
                        content(item)
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val children = measurables.map { it.measure(constraints) }
        val activePair = pairState.value
        val currentIdx = visibleKeys.indexOf(activePair.incoming).let {
            if (it >= 0) it else visibleKeys.indexOf(selected)
        }
        val outgoingIdx = if (activePair.outgoing != activePair.incoming) {
            visibleKeys.indexOf(activePair.outgoing)
        } else {
            -1
        }
        val warmIdx = warmingTabState.value?.let { visibleKeys.indexOf(it) } ?: -1

        val width = children.getOrNull(currentIdx)?.width ?: constraints.maxWidth
        val height = children.getOrNull(currentIdx)?.height ?: constraints.maxHeight
        val widthPx = width.toFloat()

        layout(width, height) {
            val transitioning = isTransitioning && outgoingIdx >= 0 && outgoingIdx != currentIdx
            if (transitioning) {
                val dir = activePair.direction.toFloat()
                children[outgoingIdx].placeWithLayer(0, 0, zIndex = 0f) {
                    alpha = 1f
                    translationX = -dir * progressState.value * widthPx
                }
                if (currentIdx >= 0) {
                    children[currentIdx].placeWithLayer(0, 0, zIndex = 1f) {
                        alpha = 1f
                        translationX = dir * (1f - progressState.value) * widthPx
                    }
                }
            } else {
                if (warmIdx >= 0 && warmIdx != currentIdx) {
                    children[warmIdx].placeWithLayer(0, 0, zIndex = -1f) {
                        alpha = 0.004f
                        translationX = 0f
                    }
                }
                if (currentIdx >= 0) {
                    children[currentIdx].placeWithLayer(0, 0, zIndex = 1f) {
                        alpha = 1f
                        translationX = 0f
                    }
                }
            }
        }
    }
}

private fun Modifier.carouselPageGate(isActive: () -> Boolean): Modifier =
    focusProperties { canFocus = isActive() }
        .semantics {
            if (!isActive()) disabled()
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (!isActive()) {
                        event.changes.forEach { it.consume() }
                    }
                }
            }
        }
