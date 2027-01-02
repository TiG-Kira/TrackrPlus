package com.trackr.ui.screens.me

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.ui.AlertDialog
import com.trackr.core.designsystem.ui.HorizontalDivider
import com.trackr.core.designsystem.ui.RadioButton
import com.trackr.core.designsystem.ui.Text
import com.trackr.core.designsystem.ui.TextButton
import com.trackr.core.designsystem.resources.Res
import com.trackr.core.designsystem.resources.action_cancel
import com.trackr.core.designsystem.resources.transit_code
import com.trackr.core.model.EngineMode
import com.trackr.core.model.FontScale
import com.trackr.core.model.NearbyDirectionMode
import com.trackr.core.model.RailMode
import com.trackr.core.model.RefreshInterval
import com.trackr.core.model.TransitCodeProvider
import com.trackr.feature.me.resources.Res as MeRes
import com.trackr.feature.me.resources.me_about_app
import com.trackr.feature.me.resources.me_about_title
import com.trackr.feature.me.resources.me_amap_title
import com.trackr.feature.me.resources.me_arrival_alert
import com.trackr.feature.me.resources.me_arrival_history
import com.trackr.feature.me.resources.me_arrival_history_clear
import com.trackr.feature.me.resources.me_arrival_history_clear_action
import com.trackr.feature.me.resources.me_arrival_history_clear_desc
import com.trackr.feature.me.resources.me_arrival_history_count
import com.trackr.feature.me.resources.me_arrival_history_desc
import com.trackr.feature.me.resources.me_auto_stop_after_boarding
import com.trackr.feature.me.resources.me_auto_stop_after_boarding_desc
import com.trackr.feature.me.resources.me_background_location
import com.trackr.feature.me.resources.me_background_location_desc_off
import com.trackr.feature.me.resources.me_data_source
import com.trackr.feature.me.resources.me_elder_mode
import com.trackr.feature.me.resources.me_export_boarding_trace
import com.trackr.feature.me.resources.me_export_boarding_trace_desc
import com.trackr.feature.me.resources.me_font_scale
import com.trackr.feature.me.resources.me_font_scale_extralarge
import com.trackr.feature.me.resources.me_font_scale_huge
import com.trackr.feature.me.resources.me_font_scale_large
import com.trackr.feature.me.resources.me_font_scale_standard
import com.trackr.feature.me.resources.me_accessibility_settings
import com.trackr.feature.me.resources.me_accessibility_settings_desc
import com.trackr.feature.me.resources.me_group_display
import com.trackr.feature.me.resources.me_group_map
import com.trackr.feature.me.resources.me_high_contrast
import com.trackr.feature.me.resources.me_high_contrast_desc
import com.trackr.feature.me.resources.me_system_settings
import com.trackr.feature.me.resources.me_group_notify
import com.trackr.feature.me.resources.me_group_travel
import com.trackr.feature.me.resources.me_live_notify
import com.trackr.feature.me.resources.me_live_update_name
import com.trackr.feature.me.resources.me_lockscreen
import com.trackr.feature.me.resources.me_notify_broken
import com.trackr.feature.me.resources.me_notify_broken_channel
import com.trackr.feature.me.resources.me_notify_broken_live
import com.trackr.feature.me.resources.me_notify_broken_permission
import com.trackr.feature.me.resources.me_nearby_direction
import com.trackr.feature.me.resources.me_nearby_direction_merged
import com.trackr.feature.me.resources.me_nearby_direction_separate
import com.trackr.feature.me.resources.me_nearby_direction_single
import com.trackr.feature.me.resources.me_notify_fix
import com.trackr.feature.me.resources.me_rail_mode
import com.trackr.feature.me.resources.me_refresh_interval
import com.trackr.feature.me.resources.me_refresh_interval_value
import com.trackr.feature.me.resources.me_status_chip_off
import com.trackr.feature.me.resources.me_status_chip_on
import com.trackr.feature.me.resources.me_status_chip_settings
import com.trackr.feature.me.resources.me_status_chip_unsupported
import com.trackr.feature.me.resources.me_title
import com.trackr.feature.me.resources.me_transit_code_button
import com.trackr.feature.me.resources.me_version
import com.trackr.feature.me.resources.me_voice_alerts
import com.trackr.ui.bottombar.LocalBottomBarHeight
import com.trackr.ui.components.common.TrackrMiuixTopBar
import com.trackr.core.designsystem.ui.TopAppBarDefaults
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import com.trackr.core.designsystem.ui.Scaffold
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 「我的」设置页：严格使用 miuix 的 [Scaffold] + [TopAppBar]（大标题随滚动收起/展开）
 * 与 [ArrowPreference] / [SwitchPreference]，分组容器使用 miuix [Card]。
 *
 * 无状态，只有哪个对话框 / 引导弹窗开着是本地状态。
 */
@Composable
fun MeScreen(
    state: MeUiState,
    onEvent: (MeEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    var showTransitCodeDialog by rememberSaveable { mutableStateOf(false) }
    var showAlertThresholdDialog by rememberSaveable { mutableStateOf(false) }
    var showRailModeDialog by rememberSaveable { mutableStateOf(false) }
    var showFontScaleDialog by rememberSaveable { mutableStateOf(false) }
    var showRefreshIntervalDialog by rememberSaveable { mutableStateOf(false) }
    var showNearbyDirectionDialog by rememberSaveable { mutableStateOf(false) }
    var showClearHistoryConfirm by rememberSaveable { mutableStateOf(false) }
    // 状态栏胶囊「去开启」的说明弹窗：只有用户自己点进来时才出现，开始追踪时不弹（issue #29）
    var showLiveUpdateGuide by rememberSaveable { mutableStateOf(false) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val layoutDirection = LocalLayoutDirection.current
    val warn = TrackrTheme.colors.warn
    val fontScaleLabels = FontScale.entries.associateWith { stringResource(fontScaleLabelRes(it)) }
    val nearbyDirectionLabels = NearbyDirectionMode.entries.associateWith { stringResource(nearbyDirectionLabelRes(it)) }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        // 主题底色垫底：玻璃层需要有值的主题色，柔光渲染才正常
        containerColor = TrackrTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            MeMessageHost(
                state.userMessages,
                Modifier.padding(bottom = LocalBottomBarHeight.current)
            ) { onEvent(MeEvent.MessageShown(it)) }
        },
        topBar = {
            // 追客+：和其它页面共用 TrackrMiuixTopBar（折叠渐变 + 官方渐进纹理模糊），
            // 不再单独直连 GlassTopAppBar，避免只改一处时这里漏掉折叠模糊与闪退兜底。
            TrackrMiuixTopBar(
                largeTitle = stringResource(MeRes.string.me_title),
                scrollBehavior = scrollBehavior,
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("me_list")
                .consumeWindowInsets(innerPadding),
            contentPadding = PaddingValues(
                start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
                top = innerPadding.calculateTopPadding() + 4.dp,
                end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
                bottom = innerPadding.calculateBottomPadding() + LocalBottomBarHeight.current + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 分组「显示」：长辈版开关 + 线路走向条样式
            item(key = "group_display", contentType = "settings_group") {
                SettingsGroup(title = stringResource(MeRes.string.me_group_display)) {
                    SwitchPreference(
                        title = stringResource(MeRes.string.me_elder_mode),
                        checked = state.elderMode,
                        onCheckedChange = { onEvent(MeEvent.SetElderMode(it)) }
                    )
                    GroupDivider()
                    SwitchPreference(
                        title = stringResource(MeRes.string.me_high_contrast),
                        summary = stringResource(MeRes.string.me_high_contrast_desc),
                        checked = state.highContrast,
                        onCheckedChange = { onEvent(MeEvent.SetHighContrast(it)) }
                    )
                    GroupDivider()
                    ArrowPreference(
                        title = stringResource(MeRes.string.me_accessibility_settings),
                        summary = stringResource(MeRes.string.me_accessibility_settings_desc),
                        endActions = { PreferenceValue(stringResource(MeRes.string.me_system_settings)) },
                        onClick = { onEvent(MeEvent.OpenAccessibilitySettings) }
                    )
                    GroupDivider()
                    ArrowPreference(
                        title = stringResource(MeRes.string.me_font_scale),
                        endActions = {
                            PreferenceValue(
                                stringResource(fontScaleLabelRes(state.fontScale)),
                                modifier = Modifier.testTag("text_font_scale")
                            )
                        },
                        onClick = { showFontScaleDialog = true }
                    )
                    GroupDivider()
                    ArrowPreference(
                        title = stringResource(MeRes.string.me_rail_mode),
                        endActions = { PreferenceValue(railModeLabel(state.railMode)) },
                        onClick = { showRailModeDialog = true }
                    )
                }
            }

            // 分组「出行」
            item(key = "group_trip", contentType = "settings_group") {
                SettingsGroup(title = stringResource(MeRes.string.me_group_travel)) {
                    ArrowPreference(
                        title = stringResource(MeRes.string.me_data_source),
                        summary = "当前生效的数据源，点击查看或切换",
                        endActions = {
                            PreferenceValue(activeSourceLabel(state.engineMode, state.customSource))
                        },
                        onClick = { onEvent(MeEvent.OpenDataSource) },
                        modifier = Modifier.testTag("row_data_source")
                    )
                    GroupDivider()
                    ArrowPreference(
                        title = stringResource(MeRes.string.me_nearby_direction),
                        endActions = {
                            PreferenceValue(
                                stringResource(nearbyDirectionLabelRes(state.nearbyDirectionMode)),
                                modifier = Modifier.testTag("text_nearby_direction")
                            )
                        },
                        onClick = { showNearbyDirectionDialog = true }
                    )
                    GroupDivider()
                    ArrowPreference(
                        title = stringResource(MeRes.string.me_refresh_interval),
                        endActions = {
                            PreferenceValue(
                                stringResource(MeRes.string.me_refresh_interval_value, state.refreshInterval.seconds),
                                modifier = Modifier.testTag("text_refresh_interval")
                            )
                        },
                        onClick = { showRefreshIntervalDialog = true }
                    )
                    GroupDivider()
                    SwitchPreference(
                        title = stringResource(MeRes.string.me_transit_code_button),
                        checked = state.showTransitCodeButton,
                        onCheckedChange = { onEvent(MeEvent.SetShowTransitCodeButton(it)) }
                    )
                    GroupDivider()
                    ArrowPreference(
                        title = stringResource(Res.string.transit_code),
                        endActions = { PreferenceValue(transitCodeLabel(state.preferredTransitCode)) },
                        onClick = { showTransitCodeDialog = true }
                    )
                    GroupDivider()
                    ArrowPreference(
                        title = stringResource(MeRes.string.me_arrival_alert),
                        endActions = { PreferenceValue(alertThresholdLabel(state.alertThresholdStops)) },
                        onClick = { showAlertThresholdDialog = true }
                    )
                    GroupDivider()
                    SwitchPreference(
                        title = stringResource(MeRes.string.me_auto_stop_after_boarding),
                        summary = stringResource(MeRes.string.me_auto_stop_after_boarding_desc),
                        checked = state.autoStopAfterBoarding,
                        onCheckedChange = { onEvent(MeEvent.SetAutoStopAfterBoarding(it)) }
                    )
                    state.backgroundLocationGranted?.let { granted ->
                        GroupDivider()
                        ArrowPreference(
                            title = stringResource(MeRes.string.me_background_location),
                            summary = if (granted) null else stringResource(MeRes.string.me_background_location_desc_off),
                            endActions = {
                                PreferenceValue(
                                    stringResource(
                                        if (granted) MeRes.string.me_status_chip_on else MeRes.string.me_notify_fix
                                    ),
                                    color = if (granted) null else warn
                                )
                            },
                            onClick = { if (!granted) onEvent(MeEvent.RequestBackgroundLocation) }
                        )
                    }
                    if (state.canExportBoardingTrace) {
                        GroupDivider()
                        ArrowPreference(
                            title = stringResource(MeRes.string.me_export_boarding_trace),
                            summary = stringResource(MeRes.string.me_export_boarding_trace_desc),
                            onClick = { onEvent(MeEvent.ExportBoardingTrace) }
                        )
                    }
                    GroupDivider()
                    SwitchPreference(
                        title = stringResource(MeRes.string.me_voice_alerts),
                        checked = state.voiceAlerts,
                        onCheckedChange = { onEvent(MeEvent.SetVoiceAlerts(it)) }
                    )
                    GroupDivider()
                    ArrowPreference(
                        title = stringResource(MeRes.string.me_arrival_history),
                        summary = stringResource(MeRes.string.me_arrival_history_desc),
                        endActions = {
                            PreferenceValue(
                                stringResource(MeRes.string.me_arrival_history_count, state.arrivalHistoryCount),
                                modifier = Modifier.testTag("text_arrival_history_count")
                            )
                        },
                        onClick = { showClearHistoryConfirm = true },
                        modifier = Modifier.testTag("row_arrival_history")
                    )
                }
            }

            // 分组「通知」
            item(key = "group_notification", contentType = "settings_group") {
                SettingsGroup(title = stringResource(MeRes.string.me_group_notify)) {
                    SwitchPreference(
                        title = stringResource(MeRes.string.me_live_notify),
                        checked = state.isLiveNotificationEnabled,
                        onCheckedChange = { onEvent(MeEvent.SetLiveNotificationEnabled(it)) }
                    )
                    GroupDivider()
                    SwitchPreference(
                        title = stringResource(MeRes.string.me_lockscreen),
                        checked = state.showOnLockScreen,
                        onCheckedChange = { onEvent(MeEvent.SetShowOnLockScreen(it)) }
                    )
                    // 系统那边把提醒已关闭 / 降级了：说清楚是哪一项，点击直达对应设置页
                    state.notificationHealth?.let { health ->
                        GroupDivider()
                        ArrowPreference(
                            title = stringResource(MeRes.string.me_notify_broken),
                            summary = when {
                                !health.notificationsEnabled ->
                                    stringResource(MeRes.string.me_notify_broken_permission)
                                !health.alertChannelAudible ->
                                    stringResource(MeRes.string.me_notify_broken_channel)
                                else -> stringResource(MeRes.string.me_notify_broken_live)
                            },
                            endActions = {
                                PreferenceValue(stringResource(MeRes.string.me_notify_fix), color = warn)
                            },
                            onClick = { onEvent(MeEvent.OpenAlertChannelSettings) }
                        )
                    }
                    state.liveUpdate?.let { liveUpdate ->
                        GroupDivider()
                        ArrowPreference(
                            title = stringResource(MeRes.string.me_live_update_name),
                            summary = if (liveUpdate.supported) null else {
                                stringResource(MeRes.string.me_status_chip_unsupported)
                            },
                            endActions = {
                                PreferenceValue(
                                    text = when {
                                        !liveUpdate.supported -> stringResource(MeRes.string.me_status_chip_settings)
                                        liveUpdate.allowed -> stringResource(MeRes.string.me_status_chip_on)
                                        else -> stringResource(MeRes.string.me_status_chip_off)
                                    },
                                    color = if (liveUpdate.supported && !liveUpdate.allowed) warn else null
                                )
                            },
                            // 支持但没开：先说明开了有什么用，再去系统设置；已开 / 不支持直接跳设置
                            onClick = {
                                if (liveUpdate.supported && !liveUpdate.allowed) {
                                    showLiveUpdateGuide = true
                                } else {
                                    onEvent(MeEvent.OpenLiveUpdateSettings)
                                }
                            }
                        )
                    }
                }
            }

            // 分组「地图」
            item(key = "group_map", contentType = "settings_group") {
                SettingsGroup(title = stringResource(MeRes.string.me_group_map)) {
                    ArrowPreference(
                        title = stringResource(MeRes.string.me_amap_title),
                        endActions = {
                            PreferenceValue(state.amapKeyStatus, modifier = Modifier.testTag("text_amap_key_status"))
                        },
                        onClick = { onEvent(MeEvent.OpenAmapKey) },
                        modifier = Modifier.testTag("row_amap_key")
                    )
                }
            }

            // 分组「关于」
            item(key = "group_about", contentType = "settings_group") {
                SettingsGroup(title = stringResource(MeRes.string.me_about_title)) {
                    ArrowPreference(
                        title = stringResource(MeRes.string.me_about_app),
                        endActions = {
                            state.versionName?.let {
                                PreferenceValue(stringResource(MeRes.string.me_version, it))
                            }
                        },
                        onClick = { onEvent(MeEvent.OpenAbout) }
                    )
                }
            }
        }
    }

    val liveUpdateStatus = state.liveUpdate
    if (showLiveUpdateGuide && liveUpdateStatus != null) {
        LiveUpdateGuideDialog(
            onDismissRequest = { showLiveUpdateGuide = false },
            onGoToSettings = {
                showLiveUpdateGuide = false
                onEvent(MeEvent.OpenLiveUpdateSettings)
            }
        )
    }

    if (showTransitCodeDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.transit_code),
            options = TransitCodeProvider.entries,
            selected = state.preferredTransitCode,
            label = ::transitCodeLabel,
            onSelect = {
                onEvent(MeEvent.SetTransitCode(it))
                showTransitCodeDialog = false
            },
            onDismiss = { showTransitCodeDialog = false }
        )
    }

    if (showAlertThresholdDialog) {
        ChoiceDialog(
            title = stringResource(MeRes.string.me_arrival_alert),
            options = ALERT_THRESHOLD_CHOICES,
            selected = state.alertThresholdStops,
            label = ::alertThresholdLabel,
            onSelect = {
                onEvent(MeEvent.SetAlertThresholdStops(it))
                showAlertThresholdDialog = false
            },
            onDismiss = { showAlertThresholdDialog = false }
        )
    }

    if (showRailModeDialog) {
        ChoiceDialog(
            title = stringResource(MeRes.string.me_rail_mode),
            options = RailMode.entries,
            selected = state.railMode,
            label = ::railModeLabel,
            onSelect = {
                onEvent(MeEvent.SetRailMode(it))
                showRailModeDialog = false
            },
            onDismiss = { showRailModeDialog = false }
        )
    }

    if (showFontScaleDialog) {
        ChoiceDialog(
            title = stringResource(MeRes.string.me_font_scale),
            options = FontScale.entries,
            selected = state.fontScale,
            label = { fontScaleLabels.getValue(it) },
            onSelect = {
                onEvent(MeEvent.SetFontScale(it))
                showFontScaleDialog = false
            },
            onDismiss = { showFontScaleDialog = false }
        )
    }

    if (showRefreshIntervalDialog) {
        ChoiceDialog(
            title = stringResource(MeRes.string.me_refresh_interval),
            options = RefreshInterval.entries,
            selected = state.refreshInterval,
            label = { "${it.seconds} 秒" },
            onSelect = {
                onEvent(MeEvent.SetRefreshInterval(it))
                showRefreshIntervalDialog = false
            },
            onDismiss = { showRefreshIntervalDialog = false }
        )
    }

    if (showNearbyDirectionDialog) {
        ChoiceDialog(
            title = stringResource(MeRes.string.me_nearby_direction),
            options = NearbyDirectionMode.entries,
            selected = state.nearbyDirectionMode,
            label = { nearbyDirectionLabels.getValue(it) },
            onSelect = {
                onEvent(MeEvent.SetNearbyDirectionMode(it))
                showNearbyDirectionDialog = false
            },
            onDismiss = { showNearbyDirectionDialog = false }
        )
    }

    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            title = { Text(stringResource(MeRes.string.me_arrival_history_clear)) },
            text = { Text(stringResource(MeRes.string.me_arrival_history_clear_desc)) },
            confirmButton = {
                TextButton(onClick = {
                    showClearHistoryConfirm = false
                    onEvent(MeEvent.ClearArrivalHistory)
                }) {
                    Text(
                        stringResource(MeRes.string.me_arrival_history_clear_action),
                        color = TrackrTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirm = false }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            }
        )
    }
}

private fun fontScaleLabelRes(scale: FontScale) = when (scale) {
    FontScale.Standard -> MeRes.string.me_font_scale_standard
    FontScale.Large -> MeRes.string.me_font_scale_large
    FontScale.ExtraLarge -> MeRes.string.me_font_scale_extralarge
    FontScale.Huge -> MeRes.string.me_font_scale_huge
}

private fun nearbyDirectionLabelRes(mode: NearbyDirectionMode) = when (mode) {
    NearbyDirectionMode.Separate -> MeRes.string.me_nearby_direction_separate
    NearbyDirectionMode.SingleDirection -> MeRes.string.me_nearby_direction_single
    NearbyDirectionMode.Merged -> MeRes.string.me_nearby_direction_merged
}

private fun transitCodeLabel(provider: TransitCodeProvider): String = when (provider) {
    TransitCodeProvider.ASK_ALWAYS -> "每次询问"
    TransitCodeProvider.ALIPAY -> "支付宝"
    TransitCodeProvider.UNIONPAY -> "云闪付"
    TransitCodeProvider.DIDI -> "滴滴出行"
}

private fun alertThresholdLabel(stops: Int): String = "提前 $stops 站"

private fun railModeLabel(mode: RailMode): String = when (mode) {
    RailMode.Horizontal -> "横排"
    RailMode.Vertical -> "竖排"
}

/** 一组设置：小号主色组标题 + miuix [Card] 圆角卡片容器 */
@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = TrackrTheme.typography.labelLarge,
            color = TrackrTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 16.dp,
            insideMargin = PaddingValues(0.dp),
            colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
            content = content
        )
    }
}

/** miuix 设置行之间的分隔线（左右缩进与标题文字对齐） */
@Composable
private fun GroupDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = TrackrTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

/** 设置行右侧的当前值文字（作为 [ArrowPreference.endActions] 使用） */
@Composable
private fun PreferenceValue(
    text: String,
    modifier: Modifier = Modifier,
    color: Color? = null
) {
    Text(
        text = text,
        modifier = modifier,
        style = TrackrTheme.typography.bodyMedium,
        color = color ?: TrackrTheme.colorScheme.onSurfaceVariant,
        maxLines = 2
    )
}

/** 单选对话框：点选项即选中并关闭；只有「取消」按钮 */
@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.selectableGroup()) {
                options.forEach { option ->
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = option == selected,
                                role = Role.RadioButton,
                                onClick = { onSelect(option) }
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = option == selected, onClick = null)
                        androidx.compose.foundation.layout.Spacer(Modifier.padding(start = 12.dp))
                        Text(text = label(option), style = TrackrTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        }
    )
}
