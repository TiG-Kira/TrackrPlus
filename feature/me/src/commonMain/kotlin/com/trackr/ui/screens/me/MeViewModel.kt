package com.trackr.ui.screens.me

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackr.core.data.repository.AmapKeyRepository
import com.trackr.core.data.repository.ArrivalHistoryRepository
import com.trackr.core.data.repository.SettingsRepository
import com.trackr.core.domain.platform.BoardingTraceLog
import com.trackr.core.domain.platform.LocationSource
import com.trackr.core.domain.platform.NoSystemSettingsLauncher
import com.trackr.core.domain.platform.SystemSettingsLauncher
import com.trackr.core.model.CustomSourceConfig
import com.trackr.core.model.EngineMode
import com.trackr.core.model.FontScale
import com.trackr.core.model.NearbyDirectionMode
import com.trackr.core.model.RefreshInterval
import com.trackr.core.model.TransitCodeProvider
import com.trackr.core.model.RailMode
import com.trackr.core.model.UiMode
import com.trackr.ui.platform.LiveUpdateAccess
import com.trackr.ui.platform.LiveUpdateStatus
import com.trackr.ui.platform.NotificationHealth
import com.trackr.ui.platform.NotificationHealthAccess
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 「我的」页状态（v3 分组：出行、通知、地图、关于）。
 *
 * @param alertThresholdStops 到站前提醒：车离上车站还有几站时提醒（1–3）
 * @param remindersSubtitle 「定时提醒」那一行的副标题（最早一条开着的提醒）；没有提醒为 null
 * @param liveUpdate 实时活动通知支持没支持、开没开；平台没有这项（iOS）或实时通知关着时为 null，不显示那一行
 * @param notificationHealth 通知可靠性体检；全正常或平台没有这项（iOS）时为 null，不显示那一行
 * @param amapKeyStatus 「高德 Key」那一行的状态文字
 * @param versionName 「关于」那一行显示的版本号；读不到为 null
 * @param showTransitCodeButton 「乘车码」按钮显不显示：首页悬浮按钮和线路页、站点页底栏的圆钮都听它（`SettingsRepository.showTransitCodeButton`）
 * @param autoStopAfterBoarding 上车后自动结束追踪（issue #32）：单线路和一起等判出已上车就结束，路线不受影响
 * @param canExportBoardingTrace 有没有「导出上车判定记录」那一行（issue #49）：平台没有判定记录（iOS）时不显示
 * @param voiceAlerts 语音播报提醒（issue #52）：追踪提醒同时朗读出来
 * @param elderMode 长辈版开关（`SettingsRepository.uiMode` 是不是 Elder）
 */
data class MeUiState(
    /** 用户自行接入的数据源；Trackr 不内置任何数据源 */
    val customSource: CustomSourceConfig = CustomSourceConfig(),
    val preferredTransitCode: TransitCodeProvider = TransitCodeProvider.ASK_ALWAYS,
    val showTransitCodeButton: Boolean = true,
    val autoStopAfterBoarding: Boolean = true,
    /** 后台定位（「始终允许」）：true = 已开启，false = 未开启，null = 不需要显示（未开自动结束或平台不需要） */
    val backgroundLocationGranted: Boolean? = null,
    val canExportBoardingTrace: Boolean = false,
    val voiceAlerts: Boolean = false,
    val alertThresholdStops: Int = 2,
    val isLiveNotificationEnabled: Boolean = true,
    val showOnLockScreen: Boolean = true,
    val liveUpdate: LiveUpdateStatus? = null,
    /** 只在系统那边确实断了（没权限 / 渠道被降级）时才有值，正常时 null */
    val notificationHealth: NotificationHealth? = null,
    val amapKeyStatus: String = amapKeyStatusText(hasMapKey = false, canShowMap = false),
    val versionName: String? = null,
    val elderMode: Boolean = false,
    val highContrast: Boolean = false,
    val railMode: RailMode = RailMode.Horizontal,
    /** 应用内字号缩放（在系统字体倍率上再乘一次） */
    val fontScale: FontScale = FontScale.Standard,
    /** 首页 / 站点 / 线路页自动刷新间隔 */
    val refreshInterval: RefreshInterval = RefreshInterval.Three,
    /** 首页附近站同线路上下行的显示方式 */
    val nearbyDirectionMode: NearbyDirectionMode = NearbyDirectionMode.Separate,
    /** 本机历史到站存了多少条记录（0 = 还没记过 / 已清空） */
    val arrivalHistoryCount: Int = 0,
    /** 当前生效的数据源模式（内置车来了 / 掌公数据 / 灵致数据 / 自定义） */
    val engineMode: EngineMode = EngineMode.CHELAILE,
    val userMessages: List<UserMessage> = emptyList()
)

/** 「我的」页的事件。`Open*` 由 Route 处理（导航），其余交给 [MeViewModel.onEvent] */
sealed interface MeEvent {
    data class SetTransitCode(val provider: TransitCodeProvider) : MeEvent
    data class SetShowTransitCodeButton(val visible: Boolean) : MeEvent
    data class SetAutoStopAfterBoarding(val enabled: Boolean) : MeEvent
    /** 申请「始终允许」后台定位权限（issue #49） */
    data object RequestBackgroundLocation : MeEvent
    /** 把判上车的判定记录交给系统分享面板（issue #49） */
    data object ExportBoardingTrace : MeEvent
    data class SetVoiceAlerts(val enabled: Boolean) : MeEvent
    data class SetAlertThresholdStops(val stops: Int) : MeEvent
    data class SetLiveNotificationEnabled(val enabled: Boolean) : MeEvent
    data class SetShowOnLockScreen(val enabled: Boolean) : MeEvent
    data object OpenLiveUpdateSettings : MeEvent

    /** 到站强提醒被系统降级 / 关掉时，那一行的「去开启」 */
    data object OpenAlertChannelSettings : MeEvent
    data class SetElderMode(val enabled: Boolean) : MeEvent
    data class SetHighContrast(val enabled: Boolean) : MeEvent
    /** 打开系统「无障碍」设置页 */
    data object OpenAccessibilitySettings : MeEvent
    data class SetRailMode(val mode: RailMode) : MeEvent
    data class SetFontScale(val scale: FontScale) : MeEvent
    data class SetRefreshInterval(val interval: RefreshInterval) : MeEvent
    data class SetNearbyDirectionMode(val mode: NearbyDirectionMode) : MeEvent
    /** 清空本机历史到站记录 */
    data object ClearArrivalHistory : MeEvent
    data class MessageShown(val id: Long) : MeEvent

    data object OpenAmapKey : MeEvent
    data object OpenDataSource : MeEvent
    data object OpenAbout : MeEvent
}

/** 点了「导出上车判定记录」但暂无记录（或分享面板打不开）时的提示 */
const val NO_BOARDING_TRACE_MESSAGE = "暂无判定记录：开着「上车后自动结束追踪」追一次车之后再导出"

/** 点了「清空本机历史到站」之后的提示 */
const val ARRIVAL_HISTORY_CLEARED_MESSAGE = "已清空本机历史到站"

/** 系统没有可打开的无障碍设置页时的提示 */
const val ACCESSIBILITY_SETTINGS_UNAVAILABLE_MESSAGE = "这台设备没有可打开的无障碍设置页"

/** 到站前提醒能选的站数（和通知上「切换」按钮的 1 → 2 → 3 一致） */
val ALERT_THRESHOLD_CHOICES: List<Int> = listOf(1, 2, 3)

class MeViewModel(
    private val settings: SettingsRepository,
    private val amapKeys: AmapKeyRepository,
    private val notices: MeNotices,
    private val liveUpdateAccess: LiveUpdateAccess? = null,
    private val versionName: String? = null,
    private val notificationHealthAccess: NotificationHealthAccess? = null,
    private val boardingTrace: BoardingTraceLog? = null,
    private val locationSource: LocationSource? = null,
    private val arrivalHistory: ArrivalHistoryRepository? = null,
    private val systemSettings: SystemSettingsLauncher = NoSystemSettingsLauncher
) : ViewModel() {

    private val liveUpdateStatus = MutableStateFlow(liveUpdateAccess?.status())

    private val arrivalHistoryCount = MutableStateFlow(0)

    private val notificationHealthStatus = MutableStateFlow(notificationHealthAccess?.status())

    private val backgroundLocationGranted = MutableStateFlow(locationSource?.hasBackgroundLocationPermission())

    /** 三个平台状态的合流：`combine` 的 5 参数重载已经用满，先把这几个并成一个 */
    private val platformStatus = combine(
        liveUpdateStatus,
        notificationHealthStatus,
        backgroundLocationGranted
    ) { live, health, bgLoc -> PlatformStatus(live, health, bgLoc) }

    private val settingsPart = combine(
        settings.customSource,
        settings.preferredTransitCodeProvider,
        settings.alertThresholdStops,
        settings.isLiveNotificationEnabled,
        settings.showOnLockScreen
    ) { source, code, stops, live, lock -> SettingsPart(source, code, stops, live, lock) }
        .combine(settings.showTransitCodeButton) { part, visible -> part.copy(showTransitCodeButton = visible) }
        .combine(settings.autoStopAfterBoarding) { part, enabled -> part.copy(autoStopAfterBoarding = enabled) }
        .combine(settings.voiceAlerts) { part, enabled -> part.copy(voiceAlerts = enabled) }
        .combine(settings.uiMode) { part, mode -> part.copy(elderMode = mode == UiMode.Elder) }
        .combine(settings.highContrast) { part, enabled -> part.copy(highContrast = enabled) }
        .combine(settings.railMode) { part, mode -> part.copy(railMode = mode) }
        .combine(settings.fontScale) { part, scale -> part.copy(fontScale = scale) }
        .combine(settings.refreshInterval) { part, interval -> part.copy(refreshInterval = interval) }
        .combine(settings.nearbyDirectionMode) { part, mode -> part.copy(nearbyDirectionMode = mode) }
        .combine(settings.engineMode) { part, mode -> part.copy(engineMode = mode) }

    private val mapKeyStatus = combine(amapKeys.hasMapKey, amapKeys.canShowMap) { has, canShow ->
        amapKeyStatusText(has, canShow)
    }

    val uiState: StateFlow<MeUiState> = combine(
        settingsPart,
        platformStatus,
        mapKeyStatus,
        notices.messages,
        arrivalHistoryCount
    ) { part, platform, keyStatus, messages, historyCount ->
        buildState(part, platform, keyStatus, messages, historyCount)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = buildState(
            SettingsPart(
                settings.customSource.value,
                settings.preferredTransitCodeProvider.value,
                settings.alertThresholdStops.value,
                settings.isLiveNotificationEnabled.value,
                settings.showOnLockScreen.value,
                settings.showTransitCodeButton.value,
                settings.uiMode.value == UiMode.Elder,
                settings.highContrast.value,
                settings.railMode.value,
                settings.fontScale.value,
                settings.refreshInterval.value,
                settings.nearbyDirectionMode.value,
                settings.autoStopAfterBoarding.value,
                settings.voiceAlerts.value,
                settings.engineMode.value
            ),
            PlatformStatus(liveUpdateStatus.value, notificationHealthStatus.value, backgroundLocationGranted.value),
            amapKeyStatusText(amapKeys.hasMapKey.value, amapKeys.canShowMap.value),
            notices.messages.value
        )
    )

    init {
        notificationHealthAccess?.changes?.let { changes ->
            viewModelScope.launch { changes.collect { notificationHealthStatus.value = it } }
        }
        // 历史到站条数：只在进「我的」时读一次，清空后归零（线路页后续记录会再累积）
        viewModelScope.launch {
            arrivalHistory?.let { arrivalHistoryCount.value = it.countAll() }
        }
    }

    fun onEvent(event: MeEvent) {
        when (event) {
            is MeEvent.SetTransitCode -> viewModelScope.launch {
                settings.setPreferredTransitCodeProvider(event.provider)
            }
            is MeEvent.SetAlertThresholdStops -> settings.setAlertThresholdStops(event.stops)
            is MeEvent.SetShowTransitCodeButton -> settings.setShowTransitCodeButton(event.visible)
            is MeEvent.SetAutoStopAfterBoarding -> settings.setAutoStopAfterBoarding(event.enabled)
            MeEvent.ExportBoardingTrace -> viewModelScope.launch {
                if (boardingTrace?.share() != true) notices.post(NO_BOARDING_TRACE_MESSAGE)
            }
            is MeEvent.SetVoiceAlerts -> settings.setVoiceAlerts(event.enabled)
            is MeEvent.SetLiveNotificationEnabled -> settings.setLiveNotificationEnabled(event.enabled)
            is MeEvent.SetShowOnLockScreen -> settings.setShowOnLockScreen(event.enabled)
            MeEvent.OpenLiveUpdateSettings -> liveUpdateAccess?.openSettings()
            MeEvent.OpenAlertChannelSettings -> notificationHealthAccess?.openAlertChannelSettings()
            // 第 30 步只换主题；长辈版导航和页面在第 31–34 步
            is MeEvent.SetElderMode -> settings.setUiMode(if (event.enabled) UiMode.Elder else UiMode.Standard)
            is MeEvent.SetHighContrast -> settings.setHighContrast(event.enabled)
            MeEvent.OpenAccessibilitySettings -> {
                if (!systemSettings.openAccessibilitySettings()) {
                    notices.post(ACCESSIBILITY_SETTINGS_UNAVAILABLE_MESSAGE)
                }
            }
            is MeEvent.SetRailMode -> settings.setRailMode(event.mode)
            is MeEvent.SetFontScale -> settings.setFontScale(event.scale)
            is MeEvent.SetRefreshInterval -> settings.setRefreshInterval(event.interval)
            is MeEvent.SetNearbyDirectionMode -> settings.setNearbyDirectionMode(event.mode)
            MeEvent.ClearArrivalHistory -> viewModelScope.launch {
                arrivalHistory?.clear()
                arrivalHistoryCount.value = 0
                notices.post(ARRIVAL_HISTORY_CLEARED_MESSAGE)
            }
            is MeEvent.MessageShown -> notices.consume(event.id)
            // 导航与系统权限申请由 Route 处理
            MeEvent.OpenAmapKey,
            MeEvent.OpenDataSource,
            MeEvent.OpenAbout,
            MeEvent.RequestBackgroundLocation -> Unit
        }
    }

    /** 回到前台时重查实时活动通知的权限、通知体检与后台定位权限（用户可能刚从系统设置回来） */
    fun onScreenResumed() {
        liveUpdateStatus.value = liveUpdateAccess?.status()
        notificationHealthStatus.value = notificationHealthAccess?.status()
        backgroundLocationGranted.value = locationSource?.hasBackgroundLocationPermission()
    }

    private fun buildState(
        part: SettingsPart,
        platform: PlatformStatus,
        keyStatus: String,
        messages: List<UserMessage>,
        historyCount: Int = 0
    ) = MeUiState(
        customSource = part.customSource,
        preferredTransitCode = part.transitCode,
        showTransitCodeButton = part.showTransitCodeButton,
        autoStopAfterBoarding = part.autoStopAfterBoarding,
        backgroundLocationGranted = platform.backgroundLocationGranted.takeIf { part.autoStopAfterBoarding },
        canExportBoardingTrace = boardingTrace != null,
        voiceAlerts = part.voiceAlerts,
        alertThresholdStops = part.alertThresholdStops,
        isLiveNotificationEnabled = part.liveNotification,
        showOnLockScreen = part.showOnLockScreen,
        elderMode = part.elderMode,
        highContrast = part.highContrast,
        railMode = part.railMode,
        fontScale = part.fontScale,
        refreshInterval = part.refreshInterval,
        nearbyDirectionMode = part.nearbyDirectionMode,
        arrivalHistoryCount = historyCount,
        engineMode = part.engineMode,
        // 和原来一样：实时通知关着时不显示胶囊权限
        liveUpdate = platform.liveUpdate?.takeIf { part.liveNotification },
        // 只在真有问题时出现，正常时那一行不该占地方
        notificationHealth = platform.notificationHealth?.takeIf { !it.healthy },
        amapKeyStatus = keyStatus,
        versionName = versionName,
        userMessages = messages
    )

    private data class PlatformStatus(
        val liveUpdate: LiveUpdateStatus?,
        val notificationHealth: NotificationHealth?,
        val backgroundLocationGranted: Boolean?
    )

    private data class SettingsPart(
        val customSource: CustomSourceConfig,
        val transitCode: TransitCodeProvider,
        val alertThresholdStops: Int,
        val liveNotification: Boolean,
        val showOnLockScreen: Boolean,
        val showTransitCodeButton: Boolean = true,
        val elderMode: Boolean = false,
        val highContrast: Boolean = false,
        val railMode: RailMode = RailMode.Horizontal,
        val fontScale: FontScale = FontScale.Standard,
        val refreshInterval: RefreshInterval = RefreshInterval.Three,
        val nearbyDirectionMode: NearbyDirectionMode = NearbyDirectionMode.Separate,
        val autoStopAfterBoarding: Boolean = true,
        val voiceAlerts: Boolean = false,
        val engineMode: EngineMode = EngineMode.CHELAILE
    )
}
