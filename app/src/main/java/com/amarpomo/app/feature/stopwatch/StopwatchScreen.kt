package com.amarpomo.app.feature.stopwatch

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amarpomo.app.core.design.LocalGlassPalette
import com.amarpomo.app.core.glass.GlassShapes
import com.amarpomo.app.core.glass.GlassStyle
import com.amarpomo.app.core.glass.backdrop.highlight.Highlight
import com.amarpomo.app.core.glass.backdrop.shadow.Shadow
import com.amarpomo.app.core.glass.components.GlassButton
import com.amarpomo.app.core.glass.components.GlassCard
import com.amarpomo.app.core.glass.components.GlassIconButton
import com.amarpomo.app.core.glass.components.GlassSnackbar
import com.amarpomo.app.core.glass.liquidGlass
import com.amarpomo.app.core.glass.components.GlassIconButton
import com.amarpomo.app.core.glass.components.GlassSnackbar
import com.amarpomo.app.core.ui.AmarTopBar
import com.amarpomo.app.core.ui.AppIcons
import com.amarpomo.app.core.ui.formatDuration
import com.amarpomo.app.core.ui.formatStopwatch
import com.amarpomo.app.domain.model.StopwatchStatus
import kotlin.math.PI
import kotlin.math.cos

@Composable
fun StopwatchRoute(
    viewModel: StopwatchViewModel,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    bottomContentPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel, snackbarHostState) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is StopwatchEffect.SessionSaved -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = "Session saved · ${formatDuration(effect.durationMs)}",
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    }

    StopwatchScreen(
        state = state,
        onIntent = viewModel::onIntent,
        darkTheme = darkTheme,
        onToggleTheme = onToggleTheme,
        snackbarHostState = snackbarHostState,
        bottomContentPadding = bottomContentPadding,
        modifier = modifier,
    )
}

@Composable
fun StopwatchScreen(
    state: StopwatchUiState,
    onIntent: (StopwatchIntent) -> Unit,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    snackbarHostState: SnackbarHostState,
    bottomContentPadding: Dp,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            AmarTopBar(
                subtitle = "Stopwatch",
                darkTheme = darkTheme,
                onToggleTheme = onToggleTheme,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 6.dp, bottom = bottomContentPadding + 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(6.dp))
                TimerDisc(
                    state = state,
                    modifier = Modifier
                        .widthIn(max = 332.dp)
                        .fillMaxWidth()
                        .aspectRatio(1f),
                )
                Spacer(Modifier.height(24.dp))
                StopwatchControls(
                    state = state,
                    onIntent = onIntent,
                )
                Spacer(Modifier.height(26.dp))
                TodayCard(
                    state = state,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp),
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = (bottomContentPadding - 6.dp).coerceAtLeast(0.dp)),
        ) { data ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                GlassSnackbar(message = data.visuals.message)
            }
        }
    }
}

@Composable
private fun TimerDisc(
    state: StopwatchUiState,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val running = state.isRunning
    val paused = state.isPaused
    val discStyle = remember {
        GlassStyle(
            blurRadiusDp = 8f,
            refractionHeight = 0.6f,
            refractionAmount = 0.6f,
            lensMaxDp = 60f,
            surfaceOpacity = 0.26f,
            dispersion = 1f,
            vibrancy = 1.1f,
            highlightAlpha = 1f,
            rimWidthDp = 0.9f,
            maxCornerFraction = 0.5f,
            highlight = Highlight.Default,
            shadow = Shadow.Default.copy(
                radius = 40.dp,
                offset = DpOffset(0.dp, 18.dp),
                color = Color.Black.copy(alpha = 0.3f),
            ),
        )
    }

    Box(
        modifier = modifier.liquidGlass(shape = GlassShapes.Circle, style = discStyle),
        contentAlignment = Alignment.Center,
    ) {
        // Animated ring, drawn sharp on top of the refracted disc.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val ringInset = 15.dp.toPx()
            val diameter = (size.minDimension - ringInset * 2f).coerceAtLeast(1f)
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val ringSize = Size(diameter, diameter)
            val ringStroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)

            // Base track ring
            drawArc(
                color = palette.track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = ringSize,
                style = Stroke(width = 3.dp.toPx()),
            )

            when {
                running -> {
                    // Rotating comet: asymmetric sweep gradient driven by elapsed time.
                    val rotation = ((state.elapsedMs % ROTATION_PERIOD_MS) / ROTATION_PERIOD_MS.toFloat()) * 360f
                    val sweep = Brush.sweepGradient(
                        colors = listOf(
                            palette.accent.copy(alpha = 0f),
                            palette.accent.copy(alpha = 0.95f),
                            palette.accentSecondary.copy(alpha = 0.95f),
                            palette.accentTertiary.copy(alpha = 0.92f),
                            palette.accent.copy(alpha = 0f),
                        ),
                        center = center,
                    )
                    rotate(degrees = rotation, pivot = center) {
                        drawArc(
                            brush = sweep,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = ringSize,
                            style = ringStroke,
                        )
                    }
                }
                paused -> {
                    val sweep = Brush.sweepGradient(
                        colors = listOf(
                            palette.accent.copy(alpha = 0f),
                            palette.accent.copy(alpha = 0.75f),
                            palette.accentSecondary.copy(alpha = 0.75f),
                            palette.accent.copy(alpha = 0f),
                        ),
                        center = center,
                    )
                    rotate(degrees = 40f, pivot = center) {
                        drawArc(
                            brush = sweep,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = ringSize,
                            style = ringStroke,
                            alpha = 0.75f,
                        )
                    }
                }
                else -> {
                    drawArc(
                        color = palette.accent.copy(alpha = 0.30f),
                        startAngle = -90f,
                        sweepAngle = 46f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = ringSize,
                        style = ringStroke,
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 26.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (running) {
                    val pulse = (0.45f + 0.55f * ((cos(state.elapsedMs / 650.0 * 2.0 * PI) + 1.0) / 2.0)).toFloat()
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(palette.accentTertiary.copy(alpha = pulse))
                    )
                    Spacer(Modifier.width(7.dp))
                }
                Text(
                    text = when (state.status) {
                        StopwatchStatus.IDLE -> "READY"
                        StopwatchStatus.RUNNING -> "RUNNING"
                        StopwatchStatus.PAUSED -> "PAUSED"
                    },
                    color = if (running || paused) palette.accent else palette.contentMuted,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.sp,
                    ),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = formatStopwatch(state.elapsedMs),
                color = palette.content,
                style = TimerDisplayStyle,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = when (state.status) {
                    StopwatchStatus.IDLE -> "Ready when you are"
                    StopwatchStatus.RUNNING -> "Counting up"
                    StopwatchStatus.PAUSED -> "Tap Resume to continue"
                },
                color = palette.contentMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun StopwatchControls(
    state: StopwatchUiState,
    onIntent: (StopwatchIntent) -> Unit,
) {
    val palette = LocalGlassPalette.current
    val primaryStyle = remember {
        GlassStyle.Primary.copy(
            surfaceOpacity = 0.95f,
            shadow = Shadow.Default.copy(
                radius = 22.dp,
                offset = DpOffset(0.dp, 10.dp),
                color = Color.Black.copy(alpha = 0.28f),
            ),
        )
    }
    // Destructive red-style glass for End.
    val endStyle = remember {
        GlassStyle.Destructive.copy(
            surfaceOpacity = 0.7f,
        )
    }
    val primaryLabel: String
    val primaryIcon = when (state.status) {
        StopwatchStatus.IDLE -> {
            primaryLabel = "Start"
            AppIcons.Play
        }
        StopwatchStatus.RUNNING -> {
            primaryLabel = "Pause"
            AppIcons.Pause
        }
        StopwatchStatus.PAUSED -> {
            primaryLabel = "Resume"
            AppIcons.Play
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlassIconButton(
            icon = AppIcons.Reset,
            contentDescription = "Reset stopwatch",
            onClick = { onIntent(StopwatchIntent.Reset) },
            enabled = state.isLoaded && !state.isIdle,
            size = 52.dp,
            iconSize = 22.dp,
            modifier = Modifier.align(Alignment.CenterStart),
        )
        GlassButton(
            text = primaryLabel,
            icon = primaryIcon,
            onClick = { onIntent(StopwatchIntent.Toggle) },
            enabled = state.isLoaded,
            modifier = Modifier.width(198.dp),
            height = 64.dp,
            style = primaryStyle,
            tint = palette.accent,
            contentColor = palette.onAccent,
            horizontalPadding = 20.dp,
        )
        if (state.isRunning) {
            GlassButton(
                text = "End",
                icon = null,
                onClick = { onIntent(StopwatchIntent.End) },
                enabled = true,
                modifier = Modifier.width(120.dp),
                height = 64.dp,
                style = endStyle,
                tint = Color(0xFFFF6B6B), // red glass tint
                contentColor = Color.Black,
                horizontalPadding = 16.dp,
            )
        }
    }
}

@Composable
private fun TodayCard(
    state: StopwatchUiState,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    GlassCard(
        modifier = modifier,
        shape = GlassShapes.CardSmall,
        style = GlassStyle.Card,
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIcons.Timer,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "TODAY",
                    color = palette.accent,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.4.sp,
                    ),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = formatDuration(state.todayTotalMs),
                    color = palette.content,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = when (state.todaySessionCount) {
                        0 -> "No sessions yet"
                        1 -> "1 session"
                        else -> "${state.todaySessionCount} sessions"
                    },
                    color = if (state.todaySessionCount > 0) palette.content else palette.contentMuted,
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (state.todaySessionCount > 0) "saved today" else "end to save",
                    color = palette.contentFaint,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

private const val ROTATION_PERIOD_MS = 2400L

private val TimerDisplayStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Light,
    fontSize = 36.sp,
    lineHeight = 42.sp,
    letterSpacing = (-0.6).sp,
    fontFeatureSettings = "tnum",
)
