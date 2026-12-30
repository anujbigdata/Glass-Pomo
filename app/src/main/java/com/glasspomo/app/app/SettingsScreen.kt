package com.glasspomo.app.app

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glasspomo.app.R
import com.glasspomo.core.designsystem.components.LiquidSnackbarBanner
import com.glasspomo.core.designsystem.theme.AmbientBackground
import com.glasspomo.core.designsystem.theme.GlassPomoTheme
import com.glasspomo.core.designsystem.theme.GlassPomoThemeStyle
import com.glasspomo.core.designsystem.theme.SfProTextFontFamily
import com.glasspomo.core.designsystem.theme.paletteFor
import com.glasspomo.core.domain.model.AppThemeStyle
import com.glasspomo.core.domain.model.GlassPreferences
import com.glasspomo.core.presentation.ObserveAsEvents
import com.glasspomo.feature.stats.presentation.StatsAction
import com.glasspomo.feature.stats.presentation.StatsEvent
import com.glasspomo.feature.stats.presentation.StatsUndo
import com.glasspomo.feature.stats.presentation.StatsViewModel
import com.glasspomo.feature.stats.presentation.R as StatsR
import dev.liquiddroid.compose.GlassAlertButton
import dev.liquiddroid.compose.GlassAlertRole
import dev.liquiddroid.compose.GlassButtonSize
import dev.liquiddroid.compose.GlassSettings
import dev.liquiddroid.compose.GlassSymbol
import dev.liquiddroid.compose.LiquidAlert
import dev.liquiddroid.compose.LiquidButton
import dev.liquiddroid.compose.LiquidGlassTheme
import dev.liquiddroid.compose.LiquidIcon
import dev.liquiddroid.compose.LiquidMenu
import dev.liquiddroid.compose.LiquidMenuItem
import dev.liquiddroid.compose.LiquidSlider
import dev.liquiddroid.compose.LiquidWallpaperLayer
import dev.liquiddroid.liquid.GlassAppearance
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.glassBackdropSource
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.trackBackdropPosition
import io.github.neoruaa.glasmio.ui.GlasmioAlertFieldGroup
import io.github.neoruaa.glasmio.ui.GlasmioAlertTextField
import io.github.neoruaa.glasmio.ui.GlasmioSliderTrackConfiguration
import org.koin.androidx.compose.koinViewModel
import kotlin.math.roundToInt

private enum class SettingsPopup {
    THEME,
    BACKUP,
}

/** Neutral, flat colours for the minimal Settings page. They ignore the glass theme. */
private data class SettingsColors(
    val background: Color,
    val card: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val separator: Color,
    val switchOn: Color,
    val switchOff: Color,
    val switchThumb: Color,
    val destructive: Color,
)

internal val SettingsBackgroundLight = Color(0xFFF2F2F7)
internal val SettingsBackgroundDark = Color(0xFF000000)

private val LightSettingsColors = SettingsColors(
    background = SettingsBackgroundLight,
    card = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF1C1C1E),
    textSecondary = Color(0xFF8A8A8E),
    separator = Color(0xFF3C3C43).copy(alpha = 0.22f),
    switchOn = Color(0xFF34C759),
    switchOff = Color(0xFFC7C7CC),
    switchThumb = Color(0xFFFFFFFF),
    destructive = Color(0xFFD70015),
)

private val DarkSettingsColors = SettingsColors(
    background = SettingsBackgroundDark,
    card = Color(0xFF1C1C1E),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF98989F),
    separator = Color.White.copy(alpha = 0.14f),
    switchOn = Color(0xFF34C759),
    switchOff = Color(0xFF48484A),
    switchThumb = Color(0xFFFFFFFF),
    destructive = Color(0xFFFF453A),
)

private val SettingsRowTextStyle = TextStyle(
    fontFamily = SfProTextFontFamily,
    fontSize = 17.sp,
    lineHeight = 22.sp,
    fontWeight = FontWeight.Normal,
    letterSpacing = (-0.2).sp,
)

@Composable
internal fun SettingsScreen(
    themeStyle: AppThemeStyle,
    effectiveDark: Boolean,
    glassPreferences: GlassPreferences,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    onAction: (AppShellAction) -> Unit,
    userName: String?,
    backupViewModel: StatsViewModel = koinViewModel(),
) {
    val colors = if (effectiveDark) DarkSettingsColors else LightSettingsColors
    var expandedPopup by remember { mutableStateOf<SettingsPopup?>(null) }
    var showNameDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    val needsPopupBackdrop = expandedPopup != null || showClearDialog
    val settingsPageBackdrop = rememberLayerBackdrop()
    val snackbarHostState = remember { SnackbarHostState() }
    val backupState by backupViewModel.state.collectAsStateWithLifecycle()
    val historyUndo = backupState.undo as? StatsUndo.HistoryCleared
    val context = LocalContext.current
    val exportLauncher = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        uri?.let { backupViewModel.onAction(StatsAction.OnExportToUri(it.toString())) }
    }
    val importLauncher = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        uri?.let { backupViewModel.onAction(StatsAction.OnImportFromUri(it.toString())) }
    }

    ObserveAsEvents(backupViewModel.events) { event ->
        when (event) {
            is StatsEvent.Exported -> {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = context.getString(StatsR.string.backup_export_success, event.sessionCount),
                    duration = SnackbarDuration.Short,
                )
            }
            is StatsEvent.Imported -> {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = context.getString(StatsR.string.backup_import_success, event.sessionCount),
                    duration = SnackbarDuration.Short,
                )
            }
            is StatsEvent.ShowError -> {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = event.message.asString(context),
                    duration = SnackbarDuration.Long,
                )
            }
        }
    }

    CompositionLocalProvider(LocalBlurBackdrop provides settingsPageBackdrop) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (needsPopupBackdrop) {
                            Modifier
                                .glassBackdropSource(settingsPageBackdrop)
                                .trackBackdropPosition(settingsPageBackdrop)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                SettingsPage(
                    themeStyle = themeStyle,
                    effectiveDark = effectiveDark,
                    glassPreferences = glassPreferences,
                    userName = userName,
                    topContentPadding = topContentPadding,
                    bottomContentPadding = bottomContentPadding,
                    expandedPopup = expandedPopup,
                    onExpandedChange = { expandedPopup = it },
                    onAction = onAction,
                    onEditProfile = { showNameDialog = true },
                    onExport = { exportLauncher.launch("glasspomo-backup.json") },
                    onImport = { importLauncher.launch(arrayOf("application/json", "text/*")) },
                    onClearHistory = { showClearDialog = true },
                    colors = colors,
                    popupBackdrop = settingsPageBackdrop,
                )
            }
            EditNameDialog(
                visible = showNameDialog,
                currentName = userName,
                onDismiss = { showNameDialog = false },
                onSave = { name ->
                    onAction(AppShellAction.OnSaveUserName(name))
                    showNameDialog = false
                },
            )
            LiquidAlert(
                visible = showClearDialog,
                onDismissRequest = { showClearDialog = false },
                title = stringResource(R.string.settings_clear_history_confirm_title),
                message = stringResource(R.string.settings_clear_history_confirm_message),
                buttons = listOf(
                    GlassAlertButton(
                        label = stringResource(R.string.settings_clear_history_cancel),
                        onClick = { showClearDialog = false },
                        role = GlassAlertRole.Cancel,
                    ),
                    GlassAlertButton(
                        label = stringResource(R.string.settings_clear_history_confirm_action),
                        onClick = {
                            showClearDialog = false
                            backupViewModel.onAction(StatsAction.OnClearAllHistory)
                        },
                        role = GlassAlertRole.Destructive,
                    ),
                ),
            )
            if (historyUndo != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = bottomContentPadding + 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.card)
                            .clickable { backupViewModel.onAction(StatsAction.OnUndoLastAction) }
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_clear_history_done),
                            color = colors.textPrimary,
                            style = SettingsRowTextStyle,
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = stringResource(R.string.settings_undo),
                            color = colors.destructive,
                            style = SettingsRowTextStyle.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }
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
        }
    }
}

@Composable
private fun SettingsPage(
    themeStyle: AppThemeStyle,
    effectiveDark: Boolean,
    glassPreferences: GlassPreferences,
    userName: String?,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    expandedPopup: SettingsPopup?,
    onExpandedChange: (SettingsPopup?) -> Unit,
    onAction: (AppShellAction) -> Unit,
    onEditProfile: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onClearHistory: () -> Unit,
    colors: SettingsColors,
    popupBackdrop: LayerBackdrop,
) {
    val overscrollEffect = rememberOverscrollEffect()
    val themeValue = themeStyleLabel(themeStyle)
    val themeLabels = AppThemeStyle.entries.map { style -> themeStyleLabel(style) }
    val themeChoices = remember(themeLabels) {
        AppThemeStyle.entries.zip(themeLabels)
    }
    val popupGlassSettings = remember(
        effectiveDark,
        glassPreferences.liquidGlassEnabled,
        glassPreferences.betterPerformanceForGlass,
        glassPreferences.glassDiffusion,
    ) {
        GlassSettings(
            appearance = if (effectiveDark) GlassAppearance.Dark else GlassAppearance.Light,
            reducedTransparency = !glassPreferences.liquidGlassEnabled,
            refraction = glassPreferences.liquidGlassEnabled &&
                !glassPreferences.betterPerformanceForGlass,
            adaptiveColor = false,
            diffusion = glassPreferences.glassDiffusion.coerceIn(0f, 1f),
            haptics = true,
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState(), overscrollEffect = overscrollEffect)
                .padding(horizontal = 20.dp)
                .padding(
                    top = topContentPadding + 18.dp,
                    bottom = bottomContentPadding + 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                text = stringResource(R.string.tab_settings),
                color = colors.textPrimary,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 34.sp,
                    lineHeight = 40.sp,
                    letterSpacing = (-0.5).sp,
                ),
                modifier = Modifier.padding(start = 4.dp, top = 2.dp),
            )

            SettingsCard(colors) {
                SettingsValueRow(
                    title = stringResource(R.string.settings_profile_title),
                    value = userName?.takeIf(String::isNotBlank)
                        ?: stringResource(R.string.settings_profile_missing),
                    colors = colors,
                    onClick = onEditProfile,
                )
                SettingsDivider(colors)
                FlatPopupRow(
                    title = stringResource(R.string.settings_theme_title),
                    value = themeValue,
                    selectedValue = themeStyle,
                    choices = themeChoices,
                    expanded = expandedPopup == SettingsPopup.THEME,
                    onExpandedChange = { open ->
                        onExpandedChange(if (open) SettingsPopup.THEME else null)
                    },
                    onSelect = { style -> onAction(AppShellAction.OnSelectThemeStyle(style)) },
                    colors = colors,
                    glassSettings = popupGlassSettings,
                    popupBackdrop = popupBackdrop,
                )
                SettingsDivider(colors)
                SettingsToggleRow(
                    title = stringResource(R.string.settings_dark_mode),
                    checked = effectiveDark,
                    colors = colors,
                    onCheckedChange = {
                        onAction(AppShellAction.OnToggleDarkLightMode(currentlyDark = effectiveDark))
                    },
                )
            }

            SettingsCard(colors) {
                SettingsToggleRow(
                    title = stringResource(R.string.glass_liquid_glass),
                    checked = glassPreferences.liquidGlassEnabled,
                    colors = colors,
                    onCheckedChange = { onAction(AppShellAction.OnToggleLiquidGlass(it)) },
                )
                SettingsDivider(colors)
                SettingsToggleRow(
                    title = stringResource(R.string.glass_better_performance),
                    checked = glassPreferences.betterPerformanceForGlass,
                    enabled = glassPreferences.liquidGlassEnabled,
                    colors = colors,
                    onCheckedChange = { onAction(AppShellAction.OnToggleBetterPerformance(it)) },
                )
                SettingsDivider(colors)
                SettingsToggleRow(
                    title = stringResource(R.string.glass_progressive_blur),
                    checked = glassPreferences.progressiveBlurEnabled,
                    enabled = glassPreferences.liquidGlassEnabled,
                    colors = colors,
                    onCheckedChange = { onAction(AppShellAction.OnToggleProgressiveBlur(it)) },
                )
            }

            DiffusionSettingsCard(
                themeStyle = themeStyle,
                effectiveDark = effectiveDark,
                glassPreferences = glassPreferences,
                colors = colors,
                onAction = onAction,
            )

            SettingsCard(colors) {
                BackupPopupRow(
                    title = stringResource(R.string.settings_backup_title),
                    summary = stringResource(R.string.settings_backup_summary),
                    expanded = expandedPopup == SettingsPopup.BACKUP,
                    onExpandedChange = { open ->
                        onExpandedChange(if (open) SettingsPopup.BACKUP else null)
                    },
                    onExport = onExport,
                    onImport = onImport,
                    colors = colors,
                    glassSettings = popupGlassSettings,
                    popupBackdrop = popupBackdrop,
                )
                SettingsDivider(colors)
                SettingsActionRow(
                    title = stringResource(R.string.settings_clear_history_title),
                    summary = stringResource(R.string.settings_clear_history_summary),
                    titleColor = colors.destructive,
                    colors = colors,
                    onClick = onClearHistory,
                )
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    summary: String?,
    titleColor: Color,
    colors: SettingsColors,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 18.dp, top = 14.dp, bottom = 14.dp),
    ) {
        Text(
            text = title,
            color = titleColor,
            style = SettingsRowTextStyle,
        )
        if (summary != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = summary,
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            )
        }
    }
}

@Composable
private fun DiffusionSettingsCard(
    themeStyle: AppThemeStyle,
    effectiveDark: Boolean,
    glassPreferences: GlassPreferences,
    colors: SettingsColors,
    onAction: (AppShellAction) -> Unit,
) {
    val enabled = glassPreferences.liquidGlassEnabled
    val persisted = glassPreferences.glassDiffusion.coerceIn(0f, 1f)
    // Only the preview banner and its controls follow the drag; preferences are written once on release.
    var preview by remember(persisted) { mutableFloatStateOf(persisted) }
    val clearLabel = stringResource(R.string.settings_diffusion_clear)
    val defaultLabel = stringResource(R.string.settings_diffusion_default)
    val tintedLabel = stringResource(R.string.settings_diffusion_tinted)
    val diffusionTitle = stringResource(R.string.settings_diffusion_title)
    val track = remember(clearLabel, defaultLabel, tintedLabel) {
        GlasmioSliderTrackConfiguration(
            ticks = listOf(
                GlasmioSliderTrackConfiguration.Tick(0f, clearLabel),
                GlasmioSliderTrackConfiguration.Tick(0.5f, defaultLabel),
                GlasmioSliderTrackConfiguration.Tick(1f, tintedLabel),
            ),
            allowsTickValuesOnly = false,
        )
    }
    val commit: (Float) -> Unit = { raw ->
        val clamped = raw.coerceIn(0f, 1f)
        preview = clamped
        onAction(AppShellAction.OnChangeGlassDiffusion(clamped))
    }
    val previewGlassSettings = remember(effectiveDark, glassPreferences, themeStyle, preview) {
        GlassSettings(
            appearance = if (effectiveDark) GlassAppearance.Dark else GlassAppearance.Light,
            reducedTransparency = !glassPreferences.liquidGlassEnabled,
            refraction = glassPreferences.liquidGlassEnabled &&
                !glassPreferences.betterPerformanceForGlass,
            adaptiveColor = themeStyle != AppThemeStyle.OBSIDIAN,
            diffusion = preview,
            haptics = true,
        )
    }
    val cardBackdrop = rememberCanvasBackdrop(colors.card)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SettingsCard(colors) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp)
                    .height(108.dp)
                    .clip(RoundedCornerShape(18.dp)),
            ) {
                key(themeStyle, effectiveDark) {
                    LiquidWallpaperLayer(
                        modifier = Modifier.fillMaxSize(),
                        wallpaper = {
                            AmbientBackground(
                                modifier = Modifier.fillMaxSize(),
                                animated = false,
                            )
                        },
                    ) {
                        LiquidGlassTheme(settings = previewGlassSettings) {
                            LiquidButton(
                                title = defaultLabel,
                                onClick = { commit(GlassPreferences.DEFAULT_GLASS_DIFFUSION) },
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .width(130.dp),
                                enabled = enabled,
                                size = GlassButtonSize.Medium,
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = diffusionTitle,
                    color = colors.textPrimary,
                    style = SettingsRowTextStyle,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(
                        R.string.settings_diffusion_percent,
                        (preview * 100f).roundToInt(),
                    ),
                    color = colors.textSecondary,
                    style = SettingsRowTextStyle.copy(fontSize = 16.sp),
                )
            }
            CompositionLocalProvider(LocalGlassBackdrop provides cardBackdrop) {
                LiquidSlider(
                    value = preview,
                    onValueChange = { preview = it.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 8.dp)
                        .height(52.dp)
                        .semantics { contentDescription = diffusionTitle },
                    track = track,
                    enabled = enabled,
                    onValueChangeFinished = { commit(preview) },
                    minimumValueContent = {
                        SliderEndpoint(
                            label = clearLabel,
                            enabled = enabled,
                            colors = colors,
                            onClick = { commit(0f) },
                        )
                    },
                    maximumValueContent = {
                        SliderEndpoint(
                            label = tintedLabel,
                            enabled = enabled,
                            colors = colors,
                            onClick = { commit(1f) },
                        )
                    },
                )
            }
        }
        Text(
            text = stringResource(
                if (enabled) R.string.settings_diffusion_hint else R.string.settings_diffusion_disabled_hint,
            ),
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            modifier = Modifier.padding(horizontal = 14.dp),
        )
    }
}

@Composable
private fun SliderEndpoint(
    label: String,
    enabled: Boolean,
    colors: SettingsColors,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (enabled) colors.textPrimary else colors.textSecondary,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
        )
    }
}

@Composable
private fun EditNameDialog(
    visible: Boolean,
    currentName: String?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var draft by remember(visible, currentName) {
        mutableStateOf(TextFieldValue(currentName.orEmpty()))
    }
    val normalized = draft.text.trim()
    LiquidAlert(
        visible = visible,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.settings_profile_edit_title),
        buttons = listOf(
            GlassAlertButton(
                label = stringResource(R.string.settings_profile_edit_cancel),
                onClick = onDismiss,
                role = GlassAlertRole.Cancel,
            ),
            GlassAlertButton(
                label = stringResource(R.string.settings_profile_edit_save),
                onClick = { if (normalized.isNotEmpty()) onSave(normalized) },
                role = GlassAlertRole.Default,
                enabled = normalized.isNotEmpty(),
            ),
        ),
        content = {
            GlasmioAlertFieldGroup(modifier = Modifier.fillMaxWidth()) {
                GlasmioAlertTextField(
                    value = draft,
                    onValueChange = { value ->
                        draft = if (value.text.length <= 48) {
                            value
                        } else {
                            value.copy(text = value.text.take(48))
                        }
                    },
                    placeholder = stringResource(R.string.settings_profile_edit_placeholder),
                    singleLine = true,
                    maxLines = 1,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (normalized.isNotEmpty()) onSave(normalized)
                    }),
                )
            }
        },
    )
}

@Composable
private fun SettingsCard(
    colors: SettingsColors,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(colors.card),
        content = content,
    )
}

@Composable
private fun SettingsValueRow(
    title: String,
    value: String,
    colors: SettingsColors,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 20.dp, end = 20.dp, top = 15.dp, bottom = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = colors.textPrimary,
            style = SettingsRowTextStyle,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            color = colors.textSecondary,
            style = SettingsRowTextStyle.copy(fontSize = 16.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    colors: SettingsColors,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 18.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = if (enabled) colors.textPrimary else colors.textSecondary,
            style = SettingsRowTextStyle,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(16.dp))
        MinimalSwitch(
            checked = checked,
            enabled = enabled,
            colors = colors,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun MinimalSwitch(
    checked: Boolean,
    enabled: Boolean,
    colors: SettingsColors,
    onCheckedChange: (Boolean) -> Unit,
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.switchOn else colors.switchOff,
        animationSpec = tween(durationMillis = 180),
        label = "switchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = tween(durationMillis = 180),
        label = "switchThumb",
    )

    Box(
        modifier = Modifier
            .size(width = 52.dp, height = 32.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset, y = 2.dp)
                .size(28.dp)
                .shadow(elevation = 2.dp, shape = CircleShape, clip = false)
                .background(colors.switchThumb, CircleShape),
        )
    }
}

@Composable
private fun themeStyleLabel(style: AppThemeStyle): String = stringResource(
    when (style) {
        AppThemeStyle.AURORA -> R.string.theme_aurora
        AppThemeStyle.OBSIDIAN -> R.string.theme_obsidian
        AppThemeStyle.MOONWALKER -> R.string.theme_moonwalker
        AppThemeStyle.TERMINAL -> R.string.theme_terminal
        AppThemeStyle.EMBER -> R.string.theme_ember
        AppThemeStyle.VOLT -> R.string.theme_volt
        AppThemeStyle.CITRUS -> R.string.theme_citrus
        AppThemeStyle.SUNSET -> R.string.theme_sunset
        AppThemeStyle.LAGOON -> R.string.theme_lagoon
        AppThemeStyle.IRIS -> R.string.theme_iris
        AppThemeStyle.COBALT -> R.string.theme_cobalt
    },
)

@Composable
private fun SettingsDivider(colors: SettingsColors) {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 20.dp),
        thickness = 0.7.dp,
        color = colors.separator,
    )
}

@Composable
private fun FlatPopupRow(
    title: String,
    value: String,
    selectedValue: AppThemeStyle,
    choices: List<Pair<AppThemeStyle, String>>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (AppThemeStyle) -> Unit,
    colors: SettingsColors,
    glassSettings: GlassSettings,
    popupBackdrop: LayerBackdrop,
) {
    CompositionLocalProvider(LocalGlassBackdrop provides popupBackdrop) {
        LiquidGlassTheme(settings = glassSettings) {
            LiquidMenu(
                expanded = expanded,
                onExpandedChange = onExpandedChange,
                itemCount = choices.size,
                reserveCheckmarkSpace = true,
                anchor = { open ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = open)
                            .padding(start = 20.dp, end = 18.dp, top = 15.dp, bottom = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = title,
                            color = colors.textPrimary,
                            style = SettingsRowTextStyle,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = value,
                            color = colors.textSecondary,
                            style = SettingsRowTextStyle.copy(fontSize = 16.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(6.dp))
                        LiquidIcon(
                            symbol = GlassSymbol.Named("chevron.down"),
                            contentDescription = null,
                            size = 16.dp,
                            tint = colors.textSecondary,
                        )
                    }
                },
            ) { layer, close ->
                choices.forEach { (style, label) ->
                    LiquidMenuItem(
                        title = label,
                        checked = style == selectedValue,
                        backdrop = layer,
                        systemName = null,
                        icon = { ThemeSwatch(style) },
                        onClick = {
                            onSelect(style)
                            close()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatch(style: AppThemeStyle) {
    val palette = GlassPomoThemeStyle.valueOf(style.name).paletteFor(dark = true)
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                Brush.linearGradient(
                    listOf(palette.blobB, palette.blobC, palette.accent),
                ),
            ),
    )
}

@Composable
private fun BackupPopupRow(
    title: String,
    summary: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    colors: SettingsColors,
    glassSettings: GlassSettings,
    popupBackdrop: LayerBackdrop,
) {
    CompositionLocalProvider(LocalGlassBackdrop provides popupBackdrop) {
        LiquidGlassTheme(settings = glassSettings) {
            LiquidMenu(
                expanded = expanded,
                onExpandedChange = onExpandedChange,
                itemCount = 2,
                reserveCheckmarkSpace = false,
                anchor = { open ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = open)
                            .padding(start = 20.dp, end = 18.dp, top = 14.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                color = colors.textPrimary,
                                style = SettingsRowTextStyle,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = summary,
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        LiquidIcon(
                            symbol = GlassSymbol.Named("chevron.right"),
                            contentDescription = null,
                            size = 16.dp,
                            tint = colors.textSecondary,
                        )
                    }
                },
            ) { layer, close ->
                LiquidMenuItem(
                    title = stringResource(StatsR.string.backup_export),
                    checked = false,
                    backdrop = layer,
                    systemName = "square.and.arrow.up",
                    onClick = {
                        close()
                        onExport()
                    },
                )
                LiquidMenuItem(
                    title = stringResource(StatsR.string.backup_import),
                    checked = false,
                    backdrop = layer,
                    systemName = "square.and.arrow.down",
                    onClick = {
                        close()
                        onImport()
                    },
                )
            }
        }
    }
}

@Preview(name = "Settings Light")
@Preview(name = "Settings Dark", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun SettingsPagePreview() {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val colors = if (dark) DarkSettingsColors else LightSettingsColors
    val backdrop = rememberLayerBackdrop()
    GlassPomoTheme(darkTheme = dark) {
        SettingsPage(
            themeStyle = AppThemeStyle.AURORA,
            effectiveDark = dark,
            glassPreferences = GlassPreferences(),
            userName = "Anuj",
            topContentPadding = 24.dp,
            bottomContentPadding = 96.dp,
            expandedPopup = null,
            onExpandedChange = {},
            onAction = {},
            onEditProfile = {},
            onExport = {},
            onImport = {},
            onClearHistory = {},
            colors = colors,
            popupBackdrop = backdrop,
        )
    }
}
