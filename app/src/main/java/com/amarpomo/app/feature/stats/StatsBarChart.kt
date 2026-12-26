package com.amarpomo.app.feature.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.amarpomo.app.core.design.LocalGlassPalette
import com.amarpomo.app.core.ui.rememberAmarHaptics
import com.amarpomo.app.domain.model.StatsBucket
import kotlin.math.ceil

/**
 * Tappable bar chart of [buckets]. Bars grow from zero whenever the bucket data
 * changes (staggered left → right), the selected slot gets a soft column highlight,
 * and the best bucket carries a dot marker above its bar.
 */
@Composable
fun StatsBarChart(
    buckets: List<StatsBucket>,
    bestBucketIndex: Int?,
    selectedBucketIndex: Int?,
    onSelectBucket: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = buckets.size
    if (count == 0) return

    val palette = LocalGlassPalette.current
    val haptics = rememberAmarHaptics()
    val latestOnSelect by rememberUpdatedState(onSelectBucket)

    val maxTotal = remember(buckets) {
        buckets.maxOfOrNull { it.totalMs }?.coerceAtLeast(1L) ?: 1L
    }
    val dataSignature = remember(buckets) { buckets.map { it.totalMs } }
    val progress = remember(dataSignature) { Animatable(0f) }
    LaunchedEffect(progress) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing),
        )
    }
    val labelEvery = remember(count) { if (count <= 12) 1 else ceil(count / 8.0).toInt() }

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(188.dp)
                .semantics {
                    contentDescription = "Activity bar chart with $count bars"
                }
                .pointerInput(count, haptics) {
                    detectTapGestures { offset ->
                        if (size.width <= 0) return@detectTapGestures
                        val slot = size.width / count.toFloat()
                        val index = (offset.x / slot).toInt().coerceIn(0, count - 1)
                        haptics.tick()
                        latestOnSelect(index)
                    }
                }
        ) {
            val n = count
            val slotWidth = size.width / n
            val markerArea = 18.dp.toPx()
            val baseline = size.height - 2.dp.toPx()
            val usableHeight = (baseline - markerArea).coerceAtLeast(1f)
            val gap = if (n > 16) 3.dp.toPx() else 8.dp.toPx()
            val barWidth = (slotWidth - gap).coerceIn(2.dp.toPx(), minOf(slotWidth * 0.8f, 30.dp.toPx()).coerceAtLeast(2.dp.toPx()))
            val stubHeight = 3.dp.toPx()
            val progressValue = progress.value

            // 1) Selected slot column highlight behind the bars.
            if (selectedBucketIndex != null && selectedBucketIndex in 0 until n) {
                val slotLeft = selectedBucketIndex * slotWidth
                val hlWidth = slotWidth * 0.86f
                val hlLeft = slotLeft + (slotWidth - hlWidth) / 2f
                drawRoundRect(
                    color = palette.content.copy(alpha = if (palette.isDark) 0.065f else 0.05f),
                    topLeft = Offset(hlLeft, markerArea * 0.45f),
                    size = Size(hlWidth, size.height - markerArea * 0.45f),
                    cornerRadius = CornerRadius(minOf(hlWidth / 2f, 12.dp.toPx())),
                )
            }

            // 2) Bars, stubs and best marker.
            for (i in 0 until n) {
                val bucket = buckets[i]
                val slotLeft = i * slotWidth
                val barLeft = slotLeft + (slotWidth - barWidth) / 2f
                val selected = i == selectedBucketIndex
                val total = bucket.totalMs.coerceAtLeast(0L)

                if (total <= 0L) {
                    drawRoundRect(
                        color = if (selected) palette.accent.copy(alpha = 0.75f) else palette.divider,
                        topLeft = Offset(barLeft, baseline - stubHeight),
                        size = Size(barWidth, stubHeight),
                        cornerRadius = CornerRadius(stubHeight / 2f),
                    )
                    continue
                }

                val rawFraction = total.toFloat() / maxTotal.toFloat()
                val delayFraction = (i.toFloat() / n) * 0.28f
                val local = ((progressValue - delayFraction) / (1f - delayFraction)).coerceIn(0f, 1f)
                val eased = 1f - (1f - local) * (1f - local)
                val fullHeight = usableHeight * rawFraction
                val barHeight = maxOf(fullHeight * eased, stubHeight * eased)
                val top = baseline - barHeight

                val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = barLeft,
                            top = top,
                            right = barLeft + barWidth,
                            bottom = baseline,
                            topLeftCornerRadius = corner,
                            topRightCornerRadius = corner,
                            bottomRightCornerRadius = CornerRadius.Zero,
                            bottomLeftCornerRadius = CornerRadius.Zero,
                        )
                    )
                }
                val isBest = i == bestBucketIndex
                val brush = if (selected) {
                    Brush.verticalGradient(
                        colors = listOf(palette.accent, palette.accentSecondary.copy(alpha = 0.85f)),
                        startY = top,
                        endY = baseline,
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.accent.copy(alpha = if (isBest) 0.95f else 0.82f),
                            palette.accent.copy(alpha = if (isBest) 0.5f else 0.3f),
                        ),
                        startY = top,
                        endY = baseline,
                    )
                }
                drawPath(path = path, brush = brush)

                if (isBest) {
                    val centerX = barLeft + barWidth / 2f
                    val markerY = (top - 9.dp.toPx()).coerceAtLeast(6.dp.toPx())
                    drawCircle(
                        color = palette.accentTertiary.copy(alpha = 0.22f),
                        radius = 6.5.dp.toPx(),
                        center = Offset(centerX, markerY),
                    )
                    drawCircle(
                        color = palette.accentTertiary,
                        radius = 3.dp.toPx(),
                        center = Offset(centerX, markerY),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            buckets.forEachIndexed { index, bucket ->
                val visible = labelEvery == 1 || index % labelEvery == 0 || index == count - 1
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    if (visible) {
                        val emphasized = index == selectedBucketIndex || index == bestBucketIndex
                        Text(
                            text = bucket.label,
                            color = when {
                                index == selectedBucketIndex -> palette.content
                                index == bestBucketIndex -> palette.accent
                                else -> palette.contentFaint
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}
