package com.glasspomo.app.app

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/** A small rubber-band pull with a spring return, shared by every Compose scroller. */
@Composable
internal fun rememberLiquidOverscrollFactory(): OverscrollFactory = remember { LiquidOverscrollFactory }

private object LiquidOverscrollFactory : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = LiquidOverscrollEffect()

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = System.identityHashCode(this)
}

private class LiquidOverscrollEffect : OverscrollEffect {
    private val pullX = mutableFloatStateOf(0f)
    private val pullY = mutableFloatStateOf(0f)
    private var viewportWidth = 0f
    private var viewportHeight = 0f

    override val isInProgress: Boolean
        get() = pullX.floatValue != 0f || pullY.floatValue != 0f

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        val releasedX = releasePull(pullX, delta.x)
        val releasedY = releasePull(pullY, delta.y)
        val scrollDelta = Offset(delta.x - releasedX, delta.y - releasedY)
        val consumed = performScroll(scrollDelta)
        val leftover = scrollDelta - consumed

        if (source == NestedScrollSource.UserInput) {
            pullX.floatValue += leftover.x
            pullY.floatValue += leftover.y
            return consumed + Offset(releasedX + leftover.x, releasedY + leftover.y)
        }

        return consumed + Offset(releasedX, releasedY)
    }

    override suspend fun applyToFling(
        velocity: Velocity,
        performFling: suspend (Velocity) -> Velocity,
    ) {
        val consumed = performFling(velocity)
        if (!isInProgress) return

        val remainingVelocity = velocity - consumed
        coroutineScope {
            val x = launch { returnPull(pullX, remainingVelocity.x) }
            val y = launch { returnPull(pullY, remainingVelocity.y) }
            x.join()
            y.join()
        }
    }

    private fun releasePull(pull: androidx.compose.runtime.MutableFloatState, delta: Float): Float {
        val before = pull.floatValue
        if (before == 0f || delta == 0f || sign(before) == sign(delta)) return 0f

        val after = before + delta
        pull.floatValue = if (sign(after) != sign(before)) 0f else after
        return pull.floatValue - before
    }

    private suspend fun returnPull(
        pull: androidx.compose.runtime.MutableFloatState,
        initialVelocity: Float,
    ) {
        val boundedVelocity = initialVelocity.coerceIn(-9_000f, 9_000f)
        animate(
            initialValue = pull.floatValue,
            targetValue = 0f,
            initialVelocity = boundedVelocity,
            animationSpec = spring(
                dampingRatio = 0.84f,
                stiffness = Spring.StiffnessMediumLow,
            ),
        ) { value, _ -> pull.floatValue = value }
    }

    override val node: DelegatableNode = LiquidOverscrollNode(
        offsetX = { rubberBand(pullX.floatValue, viewportWidth) },
        offsetY = { rubberBand(pullY.floatValue, viewportHeight) },
        onMeasured = { width, height ->
            viewportWidth = width
            viewportHeight = height
        },
    )
}

private class LiquidOverscrollNode(
    private val offsetX: () -> Float,
    private val offsetY: () -> Float,
    private val onMeasured: (Float, Float) -> Unit,
) : Modifier.Node(), LayoutModifierNode {
    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        onMeasured(
            (if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width).toFloat(),
            (if (constraints.hasBoundedHeight) constraints.maxHeight else placeable.height).toFloat(),
        )
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                translationX = offsetX()
                translationY = offsetY()
            }
        }
    }
}

private fun rubberBand(rawPull: Float, viewport: Float): Float {
    if (rawPull == 0f) return 0f
    val maxTravel = (viewport * 0.18f).coerceAtLeast(40f)
    return rawPull / (1f + abs(rawPull) / maxTravel)
}
