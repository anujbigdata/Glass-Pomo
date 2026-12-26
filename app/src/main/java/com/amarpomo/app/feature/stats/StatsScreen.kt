package com.amarpomo.app.feature.stats

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amarpomo.app.core.design.LocalGlassPalette
import com.amarpomo.app.core.glass.GlassDefaults
import com.amarpomo.app.core.glass.GlassShapes
import com.amarpomo.app.core.glass.GlassStyle
import com.amarpomo.app.core.glass.components.GlassCard
import com.amarpomo.app.core.glass.components.GlassIconButton
import com.amarpomo.app.core.glass.components.GlassSegmentedControl
import com.amarpomo.app.core.glass.components.GlassSnackbar
import com.amarpomo.app.core.glass.liquidGlass
import com.amarpomo.app.core.ui.AmarTopBar
import com.amarpomo.app.core.ui.AppIcons
import com.amarpomo.app.core.ui.formatDuration
import com.amarpomo.app.core.ui.formatSessionTimeRange
import com.amarpomo.app.core.ui.formatShortDate
import com.amarpomo.app.domain.model.StatsPeriod
import com.amarpomo.app.domain.model.StatsSnapshot
import com.amarpomo.app.domain.model.StopwatchSession
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun StatsRoute(
    viewModel: StatsViewModel,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    bottomContentPadding: Dp,
    modifier: Modifier = Modifier,
) {
    StatsScreen(
        viewModel = viewModel,
        darkTheme = darkTheme,
        onToggleTheme = onToggleTheme,
        bottomContentPadding = bottomContentPadding,
        modifier = modifier,
    )
}

@Composable
fun StatsScreen(
    viewModel: StatsViewModel,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    bottomContentPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val androidContext = androidx.compose.ui.platform.LocalContext.current

    val zone = remember { ZoneId.systemDefault() }

    // --- SAF export launcher ---
    val exportPayloadState = remember { mutableStateOf<String?>(null) }
    val exportLauncher: ActivityResultLauncher<String> =
        rememberLauncherForActivityResult(CreateDocument()) { uri ->
            uri?.let {
                exportPayloadState.value?.let { payload ->
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            androidContext.contentResolver.openOutputStream(it)?.use { output ->
                                BufferedWriter(OutputStreamWriter(output, StandardCharsets.UTF_8)).use {
                                    it.write(payload)
                                }
                            }
                        }
                        exportPayloadState.value = null
                    }
                }
            }
        }

    // --- SAF import launcher ---
    val importLauncher: ActivityResultLauncher<Array<String>> =
        rememberLauncherForActivityResult(OpenDocument()) { uri ->
            uri?.let {
                scope.launch {
                    val text = withContext(Dispatchers.IO) {
                        androidContext.contentResolver.openInputStream(it)?.use { input ->
                            BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).readText()
                        } ?: ""
                    }
                    if (text.isNotBlank()) {
                        viewModel.onIntent(StatsIntent.ImportData(text))
                    }
                }
            }
        }

    val snackbarHostState = remember { SnackbarHostState() }

    // --- Handle ViewModel effects (ExportReady → open SAF; Imported/Failure → snackbar) ---
    LaunchedEffect(viewModel, snackbarHostState, exportLauncher, importLauncher) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is StatsEffect.ExportReady -> {
                    exportPayloadState.value = effect.json
                    exportLauncher.launch("application/json")
                }
                is StatsEffect.Imported -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = "Imported ${effect.sessionCount} sessions",
                        duration = SnackbarDuration.Short,
                    )
                }
                is StatsEffect.Failure -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = effect.message,
                        duration = SnackbarDuration.Long,
                    )
                }
                null -> Unit
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        AmarTopBar(
            subtitle = "Insights & history",
            darkTheme = darkTheme,
            onToggleTheme = onToggleTheme,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomContentPadding + 120.dp),
        ) {
            item(key = "period") {
                GlassSegmentedControl(
                    options = StatsPeriod.entries,
                    selected = state.period,
                    onSelect = { viewModel.onIntent(StatsIntent.SelectPeriod(it)) },
                    label = { it.shortLabel },
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .padding(top = 6.dp),
                )
            }

            if (state.period != StatsPeriod.ALL_TIME) {
                item(key = "navigator") {
                    RangeNavigator(
                        state = state,
                        onIntent = { viewModel.onIntent(it) },
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .padding(top = 14.dp),
                    )
                }
            }

            val snapshot = state.snapshot
            if (snapshot == null) {
                item(key = "loading") {
                    LoadingCard(
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .padding(top = 18.dp),
                    )
                }
            } else {
                item(key = "hero") {
                    TotalHeroCard(
                        snapshot = snapshot,
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .padding(top = 16.dp),
                    )
                }
                item(key = "tiles") {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        StatTile(
                            label = "AVG SESSION",
                            value = formatDuration(snapshot.averageSessionMs),
                            modifier = Modifier.weight(1f),
                        )
                        StatTile(
                            label = "LONGEST",
                            value = formatDuration(snapshot.longestSessionMs),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item(key = "chart") {
                    ActivityCard(
                        snapshot = snapshot,
                        selectedBucketIndex = state.selectedBucketIndex,
                        onSelectBucket = { viewModel.onIntent(StatsIntent.SelectBucket(it)) },
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .padding(top = 14.dp),
                    )
                }
                if (snapshot.sessions.isNotEmpty()) {
                    item(key = "sessions-header") {
                        SessionsHeader(
                            count = snapshot.sessionCount,
                            modifier = Modifier
                                .padding(horizontal = 20.dp)
                                .padding(top = 24.dp, bottom = 2.dp),
                        )
                    }
                    itemsIndexed(
                        items = snapshot.sessions,
                        key = { index, session ->
                            session.id.takeIf { it != 0L } ?: -(index + 1).toLong()
                        },
                    ) { _, session ->
                        SessionRow(
                            session = session,
                            period = snapshot.period,
                            zone = zone,
                            modifier = Modifier
                                .padding(horizontal = 20.dp)
                                .padding(top = 8.dp),
                        )
                    }
                }
            }

            // Backup action card at the bottom of the list.
            item(key = "backup") {
                BackupCard(
                    onExportClick = { viewModel.onIntent(StatsIntent.ExportData) },
                    onImportClick = {
                        importLauncher.launch(arrayOf("application/json", "text/*"))
                    },
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .padding(top = 24.dp, bottom = 8.dp),
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .fillMaxWidth()
                .padding(bottom = bottomContentPadding + 8.dp),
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
private fun RangeNavigator(
    state: StatsUiState,
    onIntent: (StatsIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val snapshot = state.snapshot
    val buttonStyle = remember { GlassStyle.IconButton.copy(surfaceOpacity = 0.36f) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIconButton(
            icon = AppIcons.ChevronLeft,
            contentDescription = "Previous range",
            onClick = { onIntent(StatsIntent.Previous) },
            size = 40.dp,
            iconSize = 22.dp,
            style = buttonStyle,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = snapshot?.rangeTitle ?: pendingRangeTitle(state.period),
                color = palette.content,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = snapshot?.rangeSubtitle ?: "Loading…",
                color = palette.contentMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        GlassIconButton(
            icon = AppIcons.ChevronRight,
            contentDescription = "Next range",
            onClick = { onIntent(StatsIntent.Next) },
            enabled = snapshot?.canGoNext == true,
            size = 40.dp,
            iconSize = 22.dp,
            style = buttonStyle,
        )
        Spacer(Modifier.width(6.dp))
        GlassIconButton(
            icon = AppIcons.MyLocation,
            contentDescription = "Jump to current range",
            onClick = { onIntent(StatsIntent.JumpToNow) },
            enabled = snapshot != null && !snapshot.isCurrentPeriod,
            size = 40.dp,
            iconSize = 19.dp,
            style = buttonStyle,
        )
    }
}

private fun pendingRangeTitle(period: StatsPeriod): String = when (period) {
    StatsPeriod.DAILY -> "Today"
    StatsPeriod.WEEKLY -> "This week"
    StatsPeriod.MONTHLY -> "This month"
    StatsPeriod.YEARLY -> "This year"
    StatsPeriod.ALL_TIME -> "All time"
}

@Composable
private fun LoadingCard(modifier: Modifier = Modifier) {
    val palette = LocalGlassPalette.current
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        style = GlassStyle.Card,
        contentPadding = PaddingValues(28.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                text = "Loading sessions…",
                color = palette.contentMuted,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun TotalHeroCard(
    snapshot: StatsSnapshot,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        style = GlassStyle.Card,
        contentPadding = PaddingValues(20.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${snapshot.period.label.uppercase(Locale.US)} TOTAL",
                        color = palette.accent,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.4.sp,
                        ),
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = snapshot.rangeTitle,
                        color = palette.content,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(10.dp))
                CountChip(
                    text = when (snapshot.sessionCount) {
                        0 -> "No sessions"
                        1 -> "1 session"
                        else -> "${snapshot.sessionCount} sessions"
                    },
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = formatDuration(snapshot.totalMs),
                color = palette.content,
                style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = snapshot.rangeSubtitle,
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
            .clip(GlassShapes.Pill)
            .background(palette.cardSubtle)
            .border(GlassDefaults.EdgeWidth, palette.divider, GlassShapes.Pill)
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
    GlassCard(
        modifier = modifier,
        shape = GlassShapes.CardSmall,
        style = GlassStyle.Card,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column {
            Text(
                text = label,
                color = palette.contentMuted,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                ),
                maxLines = 1,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                color = palette.content,
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ActivityCard(
    snapshot: StatsSnapshot,
    selectedBucketIndex: Int?,
    onSelectBucket: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val selected = selectedBucketIndex
        ?.takeIf { it in snapshot.buckets.indices }
        ?.let { snapshot.buckets[it] }
    val best = snapshot.bestBucketIndex
        ?.takeIf { it in snapshot.buckets.indices }
        ?.let { snapshot.buckets[it] }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        style = GlassStyle.Card,
        contentPadding = PaddingValues(18.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selected?.title ?: "ACTIVITY",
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
                            text = formatDuration(selected.totalMs),
                            color = palette.content,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = when (selected.sessionCount) {
                                0 -> "No sessions · tap again to clear"
                                1 -> "1 session · tap again to clear"
                                else -> "${selected.sessionCount} sessions · tap again to clear"
                            },
                            color = palette.contentMuted,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text(
                            text = if (snapshot.hasSessions) "Tap a bar to inspect" else "No sessions yet",
                            color = palette.content,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (snapshot.period == StatsPeriod.ALL_TIME) {
                                "Monthly totals"
                            } else {
                                "Bar heights show recorded time"
                            },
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
                                    .background(palette.accentTertiary)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "BEST",
                                color = palette.contentMuted,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.2.sp,
                                ),
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = formatDuration(best.totalMs),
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
            Icon(
                imageVector = AppIcons.Timer,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "No sessions in this range",
            color = palette.content,
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "Start the stopwatch and press End to save a run.",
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
            text = "SESSIONS",
            color = palette.contentMuted,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp,
            ),
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(GlassShapes.Pill)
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
            text = "Newest first",
            color = palette.contentFaint,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun BackupCard(
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = GlassShapes.Card,
        style = GlassStyle.Card,
        contentPadding = PaddingValues(20.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Import & export",
                color = palette.accent,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.4.sp,
                ),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Back up all session history to a JSON file, or restore from one.",
                color = palette.contentMuted,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onExportClick,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = "Export data")
                }
                Button(
                    onClick = onImportClick,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = "Import data")
                }
            }
        }
    }
}

@Composable
private fun SessionRow(
    session: StopwatchSession,
    period: StatsPeriod,
    zone: ZoneId,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val rowShape = RoundedCornerShape(18.dp)
    val includeYear = period == StatsPeriod.YEARLY || period == StatsPeriod.ALL_TIME ||
        run {
            val startYear = java.time.Instant.ofEpochMilli(session.startedAtEpochMs).atZone(zone).year
            val endYear = java.time.Instant.ofEpochMilli(session.endedAtEpochMs).atZone(zone).year
            startYear != endYear
        }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(palette.cardSubtle)
            .border(GlassDefaults.EdgeWidth, palette.divider, rowShape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.accent.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = AppIcons.Timer,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = formatDuration(session.durationMs),
                color = palette.content,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = formatSessionTimeRange(session.startedAtEpochMs, session.endedAtEpochMs, zone),
                color = palette.contentMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = formatShortDate(session.startedAtEpochMs, includeYear = includeYear, zone = zone),
            color = palette.contentFaint,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            softWrap = false,
        )
    }
}
