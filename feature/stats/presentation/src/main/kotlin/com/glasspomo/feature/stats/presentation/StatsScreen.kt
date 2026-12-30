package com.glasspomo.feature.stats.presentation

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glasspomo.core.designsystem.theme.GlassPomoTheme
import com.glasspomo.core.designsystem.theme.GlassPomoThemeStyle
import com.glasspomo.core.designsystem.theme.LocalGlassPalette
import com.glasspomo.core.domain.model.StatsPeriod
import com.glasspomo.core.presentation.formatDuration
import com.kyant.capsule.ContinuousRoundedRectangle
import com.kyant.shapes.Capsule
import dev.liquiddroid.compose.GlassRecipe
import dev.liquiddroid.compose.GlassSymbol
import dev.liquiddroid.compose.LiquidIcon
import dev.liquiddroid.compose.LiquidIconButton
import dev.liquiddroid.compose.LiquidPane
import dev.liquiddroid.compose.LiquidSegments
import org.koin.androidx.compose.koinViewModel
import java.time.LocalDate

@Composable
fun StatsRoot(
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    modifier: Modifier = Modifier,
    viewModel: StatsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    StatsScreen(
        state = state,
        onAction = viewModel::onAction,
        topContentPadding = topContentPadding,
        bottomContentPadding = bottomContentPadding,
        modifier = modifier,
    )
}

/**
 * Stats dashboard rebuilt with true LiquidDroid glass and a minimalist layout:
 * the period control sits above the one headline total, then two labelled tiles,
 * the activity chart, the yearly heatmap, and the session list.
 */
@Composable
fun StatsScreen(
    state: StatsState,
    onAction: (StatsAction) -> Unit,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val periodItems = remember {
        StatsPeriod.entries.map { it to it.shortLabel }
    }
    var showAllSessions by rememberSaveable(state.period, state.anchor) { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = topContentPadding + 10.dp,
                bottom = bottomContentPadding + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "title") {
                Text(
                    text = stringResource(R.string.stats_title),
                    color = palette.content,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 34.sp,
                        lineHeight = 40.sp,
                        letterSpacing = (-0.5).sp,
                    ),
                    modifier = Modifier.padding(start = 4.dp),
                )
            }

            item(key = "period") {
                LiquidSegments(
                    items = periodItems,
                    selected = state.period,
                    onSelected = { onAction(StatsAction.OnSelectPeriod(it)) },
                    height = 40.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (state.period != StatsPeriod.ALL_TIME) {
                item(key = "navigator") {
                    RangeNavigator(
                        state = state,
                        onAction = onAction,
                    )
                }
            }

            val snapshot = state.snapshot
            if (snapshot == null) {
                item(key = "loading") {
                    LoadingCard()
                }
            } else {
                item(key = "hero") {
                    TotalHeroCard(snapshot = snapshot)
                }
                item(key = "tiles") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        StatTile(
                            label = stringResource(R.string.stat_avg_session),
                            value = snapshot.averageFormatted,
                            modifier = Modifier.weight(1f),
                        )
                        StatTile(
                            label = stringResource(R.string.stat_longest),
                            value = snapshot.longestFormatted,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item(key = "chart") {
                    ActivityCard(
                        snapshot = snapshot,
                        selectedBucketIndex = state.selectedBucketIndex,
                        onSelectBucket = { onAction(StatsAction.OnSelectBucket(it)) },
                    )
                }
                val heatmap = snapshot.yearlyHeatmap
                if (heatmap != null) {
                    item(key = "year-heatmap") {
                        YearlyHeatmapCard(heatmap = heatmap)
                    }
                }
                if (snapshot.sessions.isNotEmpty()) {
                    val sessions = snapshot.sessions
                    val visibleSessions = if (showAllSessions) {
                        sessions
                    } else {
                        sessions.take(COLLAPSED_SESSION_COUNT)
                    }
                    item(key = "sessions-header") {
                        SessionsHeader(
                            count = snapshot.sessionCount,
                            modifier = Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp),
                        )
                    }
                    itemsIndexed(
                        items = visibleSessions,
                        key = { index, session ->
                            session.id.takeIf { it != 0L } ?: -(index + 1).toLong()
                        },
                    ) { _, session ->
                        SessionRow(
                            session = session,
                            onLongClick = { onAction(StatsAction.OnSessionLongPress(session.id)) },
                        )
                    }
                    if (sessions.size > COLLAPSED_SESSION_COUNT) {
                        item(key = "sessions-toggle") {
                            SessionListToggle(
                                expanded = showAllSessions,
                                totalCount = sessions.size,
                                onClick = { showAllSessions = !showAllSessions },
                            )
                        }
                    }
                }
            }
        }

        val undo = state.undo
        if (undo != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = bottomContentPadding + 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                UndoBanner(
                    message = undoMessage(undo),
                    onUndo = { onAction(StatsAction.OnUndoLastAction) },
                )
            }
        }

        val editing = state.editingSession
        if (editing != null) {
            SessionEditorDialog(
                session = editing,
                editDurationMs = state.editDurationMs,
                onAction = onAction,
            )
        }
    }
}

@Composable
private fun undoMessage(undo: StatsUndo): String = when (undo) {
    is StatsUndo.SessionDeleted -> stringResource(R.string.session_deleted)
    is StatsUndo.SessionEdited -> stringResource(R.string.session_updated)
    is StatsUndo.HistoryCleared -> stringResource(R.string.history_cleared)
}

@Composable
private fun UndoBanner(
    message: String,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    LiquidPane(
        modifier = modifier,
        recipe = GlassRecipe.RegularMedium,
        shape = Capsule(),
        alignment = Alignment.Center,
        onClick = onUndo,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                color = palette.content,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            )
            Spacer(Modifier.width(14.dp))
            Text(
                text = stringResource(R.string.undo),
                color = palette.accent,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
private fun SessionEditorDialog(
    session: SessionUi,
    editDurationMs: Long,
    onAction: (StatsAction) -> Unit,
) {
    val palette = LocalGlassPalette.current
    Dialog(onDismissRequest = { onAction(StatsAction.OnDismissSessionEditor) }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(palette.background.copy(alpha = 0.98f))
                .padding(horizontal = 22.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.session_editor_title),
                color = palette.content,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${session.formattedTimeRange} · ${session.formattedDate}",
                color = palette.contentMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = formatDuration(editDurationMs),
                color = palette.content,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.session_editor_hint),
                color = palette.contentMuted,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DurationChip(stringResource(R.string.session_editor_minus_5), Modifier.weight(1f)) {
                    onAction(StatsAction.OnEditDurationDelta(-5 * 60_000L))
                }
                DurationChip(stringResource(R.string.session_editor_minus_1), Modifier.weight(1f)) {
                    onAction(StatsAction.OnEditDurationDelta(-60_000L))
                }
                DurationChip(stringResource(R.string.session_editor_plus_1), Modifier.weight(1f)) {
                    onAction(StatsAction.OnEditDurationDelta(60_000L))
                }
                DurationChip(stringResource(R.string.session_editor_plus_5), Modifier.weight(1f)) {
                    onAction(StatsAction.OnEditDurationDelta(5 * 60_000L))
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EditorTextAction(
                    label = stringResource(R.string.session_editor_delete),
                    color = palette.destructive,
                    onClick = { onAction(StatsAction.OnDeleteEditingSession) },
                )
                EditorTextAction(
                    label = stringResource(R.string.session_editor_cancel),
                    color = palette.contentMuted,
                    onClick = { onAction(StatsAction.OnDismissSessionEditor) },
                )
                EditorTextAction(
                    label = stringResource(R.string.session_editor_save),
                    color = palette.accent,
                    bold = true,
                    onClick = { onAction(StatsAction.OnSaveSessionEdit) },
                )
            }
        }
    }
}

@Composable
private fun DurationChip(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(Capsule())
            .background(palette.cardSubtle)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = palette.content,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
        )
    }
}

@Composable
private fun EditorTextAction(
    label: String,
    color: Color,
    bold: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(Capsule())
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = color,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun YearlyHeatmapCard(
    heatmap: YearlyHeatmapUi,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val weekWidth = 12.dp

    LiquidPane(
        modifier = modifier.fillMaxWidth(),
        recipe = GlassRecipe.RegularLarge,
        shape = ContinuousRoundedRectangle(30.dp),
        alignment = Alignment.TopStart,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.year_activity_title),
                        color = palette.content,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = stringResource(R.string.year_heatmap_hint),
                        color = palette.contentMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.year_active_days, heatmap.activeDays),
                    color = palette.accent,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                )
            }

            Spacer(Modifier.height(14.dp))
            Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                Box(
                    modifier = Modifier
                        .width(weekWidth * (heatmap.weekCount + 3).toFloat())
                        .height(16.dp),
                ) {
                    heatmap.monthLabels.forEach { (week, label) ->
                        Text(
                            text = label,
                            color = palette.contentFaint,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            modifier = Modifier.offset(x = weekWidth * week.toFloat()),
                        )
                    }
                }
                Canvas(
                    modifier = Modifier
                        .width(weekWidth * heatmap.weekCount.toFloat())
                        .height(81.dp),
                ) {
                    val tilePx = 9.dp.toPx()
                    val stepPx = 12.dp.toPx()
                    val corner = CornerRadius(2.dp.toPx())
                    val levelColors = arrayOf(
                        palette.track,
                        palette.accent.copy(alpha = 0.42f),
                        palette.accent.copy(alpha = 0.58f),
                        palette.accent.copy(alpha = 0.76f),
                        palette.accent,
                    )
                    for (week in 0 until heatmap.weekCount) {
                        val x = week * stepPx
                        for (dayOfWeek in 0 until 7) {
                            val dayIndex = week * 7 + dayOfWeek - heatmap.leadingDays
                            if (dayIndex !in 0 until heatmap.totalDays) continue
                            val level = heatmap.levelAt(dayIndex).coerceIn(0, levelColors.lastIndex)
                            drawRoundRect(
                                color = levelColors[level],
                                topLeft = Offset(x, dayOfWeek * stepPx),
                                size = Size(tilePx, tilePx),
                                cornerRadius = corner,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.align(Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(stringResource(R.string.heatmap_less), color = palette.contentFaint, style = MaterialTheme.typography.labelSmall)
                listOf(0.25f, 0.45f, 0.65f, 0.85f).forEach { alpha ->
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(palette.accent.copy(alpha = alpha)),
                    )
                }
                Text(stringResource(R.string.heatmap_more), color = palette.contentFaint, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun RangeNavigator(
    state: StatsState,
    onAction: (StatsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val snapshot = state.snapshot
    val prevCd = stringResource(R.string.cd_previous_range)
    val nextCd = stringResource(R.string.cd_next_range)
    val nowCd = stringResource(R.string.cd_jump_to_current)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LiquidIconButton(
            onClick = { onAction(StatsAction.OnPreviousClick) },
            size = 42.dp,
        ) {
            LiquidIcon(
                symbol = GlassSymbol.Back,
                contentDescription = prevCd,
                size = 20.dp,
                tint = palette.content,
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = snapshot?.rangeTitle ?: pendingRangeTitle(state.period),
                color = palette.content,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    letterSpacing = (-0.3).sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = snapshot?.rangeSubtitle ?: stringResource(R.string.stats_loading),
                color = palette.contentMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        val canGoNext = snapshot?.canGoNext == true
        LiquidIconButton(
            onClick = { onAction(StatsAction.OnNextClick) },
            enabled = canGoNext,
            size = 42.dp,
        ) {
            LiquidIcon(
                symbol = GlassSymbol.Forward,
                contentDescription = nextCd,
                size = 20.dp,
                tint = if (canGoNext) palette.content else palette.contentFaint,
            )
        }
        Spacer(Modifier.width(6.dp))
        val canJumpNow = snapshot != null && !snapshot.isCurrentPeriod
        LiquidIconButton(
            onClick = { onAction(StatsAction.OnJumpToNowClick) },
            enabled = canJumpNow,
            size = 42.dp,
        ) {
            LiquidIcon(
                symbol = GlassSymbol.Named("location"),
                contentDescription = nowCd,
                size = 18.dp,
                tint = if (canJumpNow) palette.content else palette.contentFaint,
            )
        }
    }
}

@Composable
private fun pendingRangeTitle(period: StatsPeriod): String = when (period) {
    StatsPeriod.DAILY -> stringResource(R.string.period_daily_pending)
    StatsPeriod.WEEKLY -> stringResource(R.string.period_weekly_pending)
    StatsPeriod.MONTHLY -> stringResource(R.string.period_monthly_pending)
    StatsPeriod.YEARLY -> stringResource(R.string.period_yearly_pending)
    StatsPeriod.ALL_TIME -> stringResource(R.string.period_all_time_pending)
}

@Composable
private fun LoadingCard(modifier: Modifier = Modifier) {
    val palette = LocalGlassPalette.current
    LiquidPane(
        modifier = modifier.fillMaxWidth(),
        recipe = GlassRecipe.RegularLarge,
        shape = ContinuousRoundedRectangle(30.dp),
        alignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = palette.accent,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.stats_loading_sessions),
                color = palette.contentMuted,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun TotalHeroCard(
    snapshot: StatsSnapshotUi,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    LiquidPane(
        modifier = modifier.fillMaxWidth(),
        recipe = GlassRecipe.RegularLarge,
        shape = ContinuousRoundedRectangle(34.dp),
        alignment = Alignment.TopStart,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.period_total_format, snapshot.periodHeader),
                    color = palette.accent,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.4.sp,
                    ),
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                CountChip(
                    text = when (snapshot.sessionCount) {
                        0 -> stringResource(R.string.sessions_none)
                        1 -> stringResource(R.string.sessions_one)
                        else -> stringResource(R.string.sessions_many, snapshot.sessionCount)
                    },
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = snapshot.totalFormatted,
                color = palette.content,
                style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            val detail = when {
                snapshot.period == StatsPeriod.ALL_TIME -> snapshot.rangeSubtitle
                snapshot.period == StatsPeriod.DAILY -> snapshot.rangeSubtitle
                else -> snapshot.rangeTitle
            }
            Text(
                text = detail,
                color = palette.contentMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CountChip(
    text: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    Box(
        modifier = modifier
            .clip(Capsule())
            .background(palette.cardSubtle)
            .padding(horizontal = 11.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            color = palette.contentMuted,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    LiquidPane(
        modifier = modifier,
        recipe = GlassRecipe.RegularMedium,
        shape = ContinuousRoundedRectangle(24.dp),
        alignment = Alignment.TopStart,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Text(
                text = label,
                color = palette.accent,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp,
                ),
                maxLines = 1,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                color = palette.content,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ActivityCard(
    snapshot: StatsSnapshotUi,
    selectedBucketIndex: Int?,
    onSelectBucket: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val selected = selectedBucketIndex
        ?.takeIf { it in snapshot.buckets.indices }
        ?.let { snapshot.buckets[it] }
    val best = snapshot.bestBucket

    LiquidPane(
        modifier = modifier.fillMaxWidth(),
        recipe = GlassRecipe.RegularLarge,
        shape = ContinuousRoundedRectangle(30.dp),
        alignment = Alignment.TopStart,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selected?.title ?: stringResource(R.string.activity_label),
                        color = palette.accent,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = if (selected != null) 0.6.sp else 1.4.sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    if (selected != null) {
                        Text(
                            text = selected.formattedTotal,
                            color = palette.content,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = when (selected.sessionCount) {
                                0 -> stringResource(R.string.bucket_none)
                                1 -> stringResource(R.string.bucket_one)
                                else -> stringResource(R.string.bucket_many, selected.sessionCount)
                            },
                            color = palette.contentMuted,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text(
                            text = stringResource(
                                if (snapshot.hasSessions) R.string.activity_tap_hint else R.string.activity_no_sessions,
                            ),
                            color = palette.content,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                if (snapshot.period == StatsPeriod.ALL_TIME) {
                                    R.string.activity_monthly_totals
                                } else {
                                    R.string.activity_bar_heights
                                },
                            ),
                            color = palette.contentMuted,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (snapshot.hasSessions && best != null) {
                    Spacer(Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.widthIn(max = 138.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(palette.accentTertiary),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.best_label),
                                color = palette.contentMuted,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.2.sp,
                                ),
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = best.formattedTotal,
                            color = palette.content,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                        )
                        Text(
                            text = best.title,
                            color = palette.contentFaint,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            if (snapshot.hasSessions) {
                StatsBarChart(
                    buckets = snapshot.buckets,
                    bestBucketIndex = snapshot.bestBucketIndex,
                    selectedBucketIndex = selectedBucketIndex,
                    onSelectBucket = onSelectBucket,
                )
            } else {
                EmptyChartState(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyChartState(modifier: Modifier = Modifier) {
    val palette = LocalGlassPalette.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(palette.accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            LiquidIcon(
                symbol = GlassSymbol.Named("clock"),
                contentDescription = null,
                size = 24.dp,
                tint = palette.accent,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.empty_chart_title),
            color = palette.content,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = stringResource(R.string.empty_chart_subtitle),
            color = palette.contentMuted,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SessionsHeader(
    count: Int,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.sessions_header),
            color = palette.contentMuted,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp,
            ),
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(Capsule())
                .background(palette.cardSubtle)
                .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text(
                text = count.toString(),
                color = palette.contentMuted,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = stringResource(R.string.sessions_newest_first),
            color = palette.contentFaint,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun SessionListToggle(
    expanded: Boolean,
    totalCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    LiquidPane(
        modifier = modifier.fillMaxWidth(),
        recipe = GlassRecipe.RegularMedium,
        shape = ContinuousRoundedRectangle(22.dp),
        alignment = Alignment.Center,
        onClick = onClick,
    ) {
        Text(
            text = if (expanded) {
                stringResource(R.string.sessions_show_less)
            } else {
                stringResource(R.string.sessions_show_all, totalCount)
            },
            color = palette.accent,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            maxLines = 1,
        )
    }
}

private const val COLLAPSED_SESSION_COUNT = 3

@Composable
private fun SessionRow(
    session: SessionUi,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    LiquidPane(
        modifier = modifier.fillMaxWidth(),
        recipe = GlassRecipe.RegularMedium,
        shape = ContinuousRoundedRectangle(22.dp),
        alignment = Alignment.CenterStart,
        onLongClick = onLongClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(palette.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                LiquidIcon(
                    symbol = GlassSymbol.Named("clock"),
                    contentDescription = null,
                    size = 18.dp,
                    tint = palette.accent,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.formattedDuration,
                    color = palette.content,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = session.formattedTimeRange,
                    color = palette.contentMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = session.formattedDate,
                color = palette.contentFaint,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
            )
        }
    }
}

@Preview(name = "Stats Populated Light")
@Preview(name = "Stats Populated Dark", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun StatsScreenPopulatedPreview() {
    GlassPomoTheme(themeStyle = GlassPomoThemeStyle.AURORA) {
        StatsScreen(
            state = StatsState(
                period = StatsPeriod.WEEKLY,
                anchor = LocalDate.of(2026, 12, 21),
                snapshot = StatsSnapshotUi(
                    period = StatsPeriod.WEEKLY,
                    periodHeader = "WEEKLY",
                    rangeTitle = "Dec 21 – 27, 2026",
                    rangeSubtitle = "Weekly total",
                    totalFormatted = "58s",
                    averageFormatted = "12s",
                    longestFormatted = "16s",
                    sessionCount = 5,
                    buckets = listOf(
                        StatsBucketUi("Mon", "Mon, Dec 21", 0L, "0s", 0),
                        StatsBucketUi("Tue", "Tue, Dec 22", 0L, "0s", 0),
                        StatsBucketUi("Wed", "Wed, Dec 23", 0L, "0s", 0),
                        StatsBucketUi("Thu", "Thu, Dec 24", 0L, "0s", 0),
                        StatsBucketUi("Fri", "Fri, Dec 25", 0L, "0s", 0),
                        StatsBucketUi("Sat", "Sat, Dec 26", 58_000L, "58s", 5),
                        StatsBucketUi("Sun", "Sun, Dec 27", 0L, "0s", 0),
                    ),
                    bestBucketIndex = 5,
                    bestBucket = StatsBucketUi("Sat", "Sat, Dec 26", 58_000L, "58s", 5),
                    sessions = listOf(
                        SessionUi(1L, "16s", "11:40 AM – 11:40 AM", "Dec 26"),
                        SessionUi(2L, "12s", "11:10 AM – 11:10 AM", "Dec 26"),
                    ),
                    canGoNext = false,
                    isCurrentPeriod = true,
                ),
            ),
            onAction = {},
            topContentPadding = 16.dp,
            bottomContentPadding = 96.dp,
        )
    }
}

@Preview(name = "Stats Loading")
@Composable
private fun StatsScreenLoadingPreview() {
    GlassPomoTheme(darkTheme = true, themeStyle = GlassPomoThemeStyle.AURORA) {
        StatsScreen(
            state = StatsState(period = StatsPeriod.WEEKLY, snapshot = null),
            onAction = {},
            topContentPadding = 16.dp,
            bottomContentPadding = 96.dp,
        )
    }
}

@Preview(name = "Stats Empty Obsidian", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun StatsScreenEmptyObsidianPreview() {
    GlassPomoTheme(darkTheme = true, themeStyle = GlassPomoThemeStyle.OBSIDIAN) {
        StatsScreen(
            state = StatsState(
                period = StatsPeriod.WEEKLY,
                anchor = LocalDate.of(2026, 12, 21),
                snapshot = StatsSnapshotUi(
                    period = StatsPeriod.WEEKLY,
                    periodHeader = "WEEKLY",
                    rangeTitle = "Dec 21 – 27, 2026",
                    rangeSubtitle = "Weekly total",
                    totalFormatted = "0s",
                    averageFormatted = "0s",
                    longestFormatted = "0s",
                    sessionCount = 0,
                    buckets = emptyList(),
                    bestBucketIndex = null,
                    bestBucket = null,
                    sessions = emptyList(),
                    canGoNext = false,
                    isCurrentPeriod = true,
                ),
            ),
            onAction = {},
            topContentPadding = 16.dp,
            bottomContentPadding = 96.dp,
        )
    }
}
