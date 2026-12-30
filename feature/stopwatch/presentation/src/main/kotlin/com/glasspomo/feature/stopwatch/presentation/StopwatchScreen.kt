package com.glasspomo.feature.stopwatch.presentation

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glasspomo.core.designsystem.components.LiquidSnackbarBanner
import com.glasspomo.core.designsystem.theme.GlassPomoTheme
import com.glasspomo.core.designsystem.theme.GlassPomoThemeStyle
import com.glasspomo.core.designsystem.theme.LocalGlassPalette
import com.glasspomo.core.designsystem.theme.SfProDisplayFontFamily
import com.glasspomo.core.presentation.ObserveAsEvents
import com.glasspomo.feature.stopwatch.domain.model.StopwatchStatus
import com.kyant.capsule.ContinuousRoundedRectangle
import dev.liquiddroid.compose.GlassRecipe
import dev.liquiddroid.compose.GlassSheetValue
import dev.liquiddroid.compose.GlassSymbol
import dev.liquiddroid.compose.LiquidIcon
import dev.liquiddroid.compose.LiquidIconButton
import dev.liquiddroid.compose.LiquidPane
import dev.liquiddroid.compose.LiquidSheet
import dev.liquiddroid.compose.LocalLiquidSheetContentPadding
import dev.liquiddroid.compose.rememberLiquidSheetState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun StopwatchRoot(
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    isActive: Boolean = true,
    isActiveProvider: (() -> Boolean)? = null,
    modifier: Modifier = Modifier,
    viewModel: StopwatchViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentActive by rememberUpdatedState(isActive)
    val currentProvider by rememberUpdatedState(isActiveProvider)
    LaunchedEffect(isActive, isActiveProvider, lifecycleOwner, viewModel) {
        if (isActiveProvider != null) {
            snapshotFlow { currentProvider?.invoke() ?: currentActive }
                .collect { active ->
                    val started = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                    viewModel.setUiVisible(active && started)
                }
        } else {
            val started = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            viewModel.setUiVisible(isActive && started)
        }
    }
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, _ ->
            val started = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            val active = currentProvider?.invoke() ?: currentActive
            viewModel.setUiVisible(active && started)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.setUiVisible(false)
        }
    }

    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is StopwatchEvent.SessionSaved -> {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = context.getString(R.string.session_saved_snackbar, event.durationFormatted),
                    duration = SnackbarDuration.Short,
                )
            }
            is StopwatchEvent.ShowError -> {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = event.message.asString(context),
                    duration = SnackbarDuration.Long,
                )
            }
        }
    }

    StopwatchScreen(
        state = state,
        onAction = viewModel::onAction,
        snackbarHostState = snackbarHostState,
        topContentPadding = topContentPadding,
        bottomContentPadding = bottomContentPadding,
        modifier = modifier,
    )
}

@Composable
fun StopwatchScreen(
    state: StopwatchState,
    onAction: (StopwatchAction) -> Unit,
    snackbarHostState: SnackbarHostState,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        StopwatchContent(
            state = state,
            onAction = onAction,
            topContentPadding = topContentPadding,
            bottomContentPadding = bottomContentPadding,
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = (bottomContentPadding + 8.dp).coerceAtLeast(0.dp)),
        ) { data ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                LiquidSnackbarBanner(message = data.visuals.message)
            }
        }

        SessionsSheet(
            visible = state.isSessionSheetVisible,
            sessions = state.sessions,
            onDismiss = { onAction(StopwatchAction.OnDismissSessions) },
        )
    }
}

@Composable
private fun SessionsSheet(
    visible: Boolean,
    sessions: List<StopwatchSessionItem>,
    onDismiss: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    val sheetTitle = stringResource(R.string.sessions_sheet_title)
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val containerSize = LocalWindowInfo.current.containerSize
    val screenWidthDp = with(density) {
        if (containerSize.width > 0) containerSize.width.toDp() else configuration.screenWidthDp.dp
    }
    val screenHeightDp = with(density) {
        if (containerSize.height > 0) containerSize.height.toDp() else configuration.screenHeightDp.dp
    }
    val navBarBottomDp = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val horizontalEdgePadding = screenWidthDp * 0.05f
    // Offset by safe bottom inset so the visible sheet top lands cleanly at ~60% screen height.
    val mediumSheetHeight = (screenHeightDp * 0.60f - navBarBottomDp).coerceAtLeast(180.dp)
    val sheetState = rememberLiquidSheetState(
        skipPartiallyExpanded = false,
        initialValue = GlassSheetValue.Medium,
        mediumHeight = mediumSheetHeight,
    )

    LiquidSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = horizontalEdgePadding),
        title = sheetTitle,
        sheetState = sheetState,
        prefersScrollingExpandsWhenScrolledToEdge = false,
    ) {
        val insets = LocalLiquidSheetContentPadding.current
        if (sessions.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(insets)
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = sheetTitle,
                    color = palette.content,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.sessions_empty_title),
                    color = palette.content,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.sessions_empty_subtitle),
                    color = palette.contentMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
            }
        } else {
            val layoutDirection = LocalLayoutDirection.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = insets.calculateTopPadding()),
            ) {
                Text(
                    text = sheetTitle,
                    color = palette.content,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        start = insets.calculateStartPadding(layoutDirection) + 16.dp,
                        end = insets.calculateEndPadding(layoutDirection) + 16.dp,
                        top = 4.dp,
                        bottom = insets.calculateBottomPadding() + 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(sessions, key = { it.id }) { session ->
                        SessionSheetRow(session)
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionSheetRow(session: StopwatchSessionItem) {
    val palette = LocalGlassPalette.current
    LiquidPane(
        modifier = Modifier.fillMaxWidth(),
        recipe = GlassRecipe.RegularMedium,
        shape = ContinuousRoundedRectangle(20.dp),
        alignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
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
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = session.formattedDate,
                color = palette.contentMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun StopwatchContent(
    state: StopwatchState,
    onAction: (StopwatchAction) -> Unit,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
) {
    val palette = LocalGlassPalette.current
    val primaryLabel = when (state.status) {
        StopwatchStatus.IDLE -> stringResource(R.string.action_start)
        StopwatchStatus.RUNNING -> stringResource(R.string.action_end)
        StopwatchStatus.PAUSED -> stringResource(R.string.action_resume)
    }
    val primaryContentColor = when (state.status) {
        StopwatchStatus.RUNNING -> palette.destructive
        StopwatchStatus.IDLE, StopwatchStatus.PAUSED -> palette.accent
    }
    val resetLabel = stringResource(R.string.action_reset)
    val resetEnabled = state.isLoaded && !state.isIdle
    val sessionsText = when (state.todaySessionCount) {
        0 -> stringResource(R.string.today_no_sessions)
        1 -> stringResource(R.string.today_one_session)
        else -> stringResource(R.string.today_many_sessions, state.todaySessionCount)
    }

    LiquidBounceContainer(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .padding(top = topContentPadding + 8.dp, bottom = bottomContentPadding + 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(0.98f))

            Text(
                text = state.formattedElapsed,
                color = palette.content,
                style = TimerDisplayStyle,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(28.dp))

            TodayChip(
                total = state.todayTotalFormatted,
                sessionsText = sessionsText,
                onClick = { onAction(StopwatchAction.OnSessionsClick) },
            )

            Spacer(Modifier.weight(1.04f))

            BoxWithConstraints(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            ) {
                val buttonDiameter = minOf(
                    maxWidth / 2 - 8.dp,
                    88.dp * LocalDensity.current.fontScale.coerceAtLeast(1f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidIconButton(
                        onClick = { onAction(StopwatchAction.OnResetClick) },
                        enabled = resetEnabled,
                        size = buttonDiameter,
                    ) {
                        Text(
                            text = resetLabel,
                            color = if (resetEnabled) palette.content else palette.contentFaint,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            maxLines = 1,
                        )
                    }

                    LiquidIconButton(
                        onClick = {
                            when (state.status) {
                                StopwatchStatus.RUNNING -> onAction(StopwatchAction.OnEndClick)
                                StopwatchStatus.IDLE, StopwatchStatus.PAUSED ->
                                    onAction(StopwatchAction.OnStartClick)
                            }
                        },
                        enabled = state.isLoaded,
                        size = buttonDiameter,
                    ) {
                        Text(
                            text = primaryLabel,
                            color = if (state.isLoaded) primaryContentColor else palette.contentFaint,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(Modifier.weight(0.16f))
        }
    }
}

@Composable
private fun TodayChip(
    total: String,
    sessionsText: String,
    onClick: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    LiquidPane(
        recipe = GlassRecipe.RegularMedium,
        shape = ContinuousRoundedRectangle(100.dp),
        alignment = Alignment.Center,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.today_label),
                color = palette.accent,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.4.sp,
                ),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = total,
                color = palette.content,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = sessionsText,
                color = palette.contentMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
            )
            Spacer(Modifier.width(4.dp))
            LiquidIcon(
                symbol = GlassSymbol.Named("chevron.up"),
                contentDescription = null,
                size = 12.dp,
                tint = palette.contentMuted,
            )
        }
    }
}

/**
 * Rubber-band pull with a spring release for the fixed stopwatch layout.
 * The content follows the finger with resistance and bounces back on release.
 */
@Composable
private fun LiquidBounceContainer(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val bounce = remember { BouncePull() }
    val dragState = rememberDraggableState { delta -> bounce.onDrag(delta) }
    Box(
        modifier = modifier
            .graphicsLayer { translationY = bounce.offset.floatValue }
            .draggable(
                state = dragState,
                orientation = Orientation.Vertical,
                onDragStopped = { velocity -> bounce.release(scope, velocity) },
            ),
        content = content,
    )
}

private class BouncePull {
    val offset = mutableFloatStateOf(0f)
    private var raw = 0f
    private var settleJob: Job? = null

    fun onDrag(delta: Float) {
        settleJob?.cancel()
        settleJob = null
        raw += delta
        offset.floatValue = rubberBand(raw)
    }

    fun release(scope: CoroutineScope, velocity: Float) {
        raw = 0f
        val start = offset.floatValue
        val initialVelocity = (velocity * 0.3f).coerceIn(-6_000f, 6_000f)
        if (start == 0f && initialVelocity == 0f) return
        settleJob?.cancel()
        settleJob = scope.launch {
            animate(
                initialValue = start,
                targetValue = 0f,
                initialVelocity = initialVelocity,
                animationSpec = spring(
                    dampingRatio = 0.8f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) { value, _ -> offset.floatValue = value }
        }
    }

    private fun rubberBand(rawPull: Float): Float {
        if (rawPull == 0f) return 0f
        val maxTravel = 150f
        return rawPull / (1f + kotlin.math.abs(rawPull) / maxTravel)
    }
}

private val TimerDisplayStyle = TextStyle(
    fontFamily = SfProDisplayFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 64.sp,
    lineHeight = 70.sp,
    letterSpacing = (-1.2).sp,
    fontFeatureSettings = "tnum, case",
)

@Preview(name = "Aurora Light Idle")
@Preview(name = "Aurora Dark Idle", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun StopwatchAuroraIdlePreview() {
    GlassPomoTheme(themeStyle = GlassPomoThemeStyle.AURORA) {
        StopwatchScreen(
            state = StopwatchState(isLoaded = true, status = StopwatchStatus.IDLE),
            onAction = {},
            snackbarHostState = remember { SnackbarHostState() },
            topContentPadding = 8.dp,
            bottomContentPadding = 96.dp,
        )
    }
}

@Preview(name = "Aurora Dark Running", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun StopwatchAuroraRunningPreview() {
    GlassPomoTheme(darkTheme = true, themeStyle = GlassPomoThemeStyle.AURORA) {
        StopwatchScreen(
            state = StopwatchState(
                isLoaded = true,
                status = StopwatchStatus.RUNNING,
                elapsedMs = 74_000L,
                todayTotalMs = 180_000L,
                todaySessionCount = 2,
            ),
            onAction = {},
            snackbarHostState = remember { SnackbarHostState() },
            topContentPadding = 8.dp,
            bottomContentPadding = 96.dp,
        )
    }
}

@Preview(name = "Obsidian Idle", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun StopwatchObsidianIdlePreview() {
    GlassPomoTheme(darkTheme = true, themeStyle = GlassPomoThemeStyle.OBSIDIAN) {
        StopwatchScreen(
            state = StopwatchState(isLoaded = true, status = StopwatchStatus.IDLE),
            onAction = {},
            snackbarHostState = remember { SnackbarHostState() },
            topContentPadding = 8.dp,
            bottomContentPadding = 96.dp,
        )
    }
}

@Preview(name = "Obsidian Running", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun StopwatchObsidianRunningPreview() {
    GlassPomoTheme(darkTheme = true, themeStyle = GlassPomoThemeStyle.OBSIDIAN) {
        StopwatchScreen(
            state = StopwatchState(
                isLoaded = true,
                status = StopwatchStatus.RUNNING,
                elapsedMs = 125_000L,
                todayTotalMs = 600_000L,
                todaySessionCount = 3,
            ),
            onAction = {},
            snackbarHostState = remember { SnackbarHostState() },
            topContentPadding = 8.dp,
            bottomContentPadding = 96.dp,
        )
    }
}

@Preview(name = "Aurora Paused", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun StopwatchAuroraPausedPreview() {
    GlassPomoTheme(darkTheme = true, themeStyle = GlassPomoThemeStyle.AURORA) {
        StopwatchScreen(
            state = StopwatchState(
                isLoaded = true,
                status = StopwatchStatus.PAUSED,
                elapsedMs = 42_000L,
                todayTotalMs = 300_000L,
                todaySessionCount = 1,
            ),
            onAction = {},
            snackbarHostState = remember { SnackbarHostState() },
            topContentPadding = 8.dp,
            bottomContentPadding = 96.dp,
        )
    }
}

@Preview(name = "Sessions Sheet Populated", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun StopwatchSessionsPopulatedPreview() {
    GlassPomoTheme(darkTheme = true, themeStyle = GlassPomoThemeStyle.AURORA) {
        StopwatchScreen(
            state = StopwatchState(
                isLoaded = true,
                status = StopwatchStatus.IDLE,
                todayTotalMs = 1_800_000L,
                todaySessionCount = 2,
                isSessionSheetVisible = true,
                sessions = listOf(
                    StopwatchSessionItem(1L, "18m", "10:12 AM – 10:30 AM", "Dec 29"),
                    StopwatchSessionItem(2L, "12m", "09:40 AM – 09:52 AM", "Dec 29"),
                ),
            ),
            onAction = {},
            snackbarHostState = remember { SnackbarHostState() },
            topContentPadding = 8.dp,
            bottomContentPadding = 96.dp,
        )
    }
}
