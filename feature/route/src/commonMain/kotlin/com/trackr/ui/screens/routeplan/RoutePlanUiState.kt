package com.trackr.ui.screens.routeplan

import com.trackr.core.model.AmapTipItem
import com.trackr.core.model.AmapTransitSchemeResult
import com.trackr.core.model.CandidateLine
import com.trackr.core.model.FavoriteGroup
import com.trackr.core.model.GroupTrackingSessionState
import com.trackr.core.model.Waypoint
import com.trackr.ui.screens.routeplan.map.RouteMapState

/** 输入提示列表当前给哪个输入框 */
enum class TipsField { Origin, Dest }

/** 途经点输入框的一个条目（UI 用）：文本 + 选中的提示（有坐标才能做分段衔接） */
data class WaypointInput(
    val text: String = "",
    val tip: AmapTipItem? = null
) {
    fun toWaypoint(): Waypoint = Waypoint(
        name = tip?.name?.takeIf { it.isNotBlank() } ?: text,
        location = tip?.location.orEmpty(),
        address = tip?.address.orEmpty(),
        district = tip?.district.orEmpty()
    )
}

/** 途经点最多几个 */
const val MAX_WAYPOINTS = 4

/** 规划页（无状态 [RoutePlanScreen]）要的全部数据 */
data class RoutePlanUiState(
    val originText: String = "",
    val destText: String = "",
    /** 途经点输入行（最多 [MAX_WAYPOINTS] 个），在起点和终点之间按顺序串联 */
    val waypoints: List<WaypointInput> = emptyList(),
    /** 正在显示哪个输入框的提示；null 表示不显示 */
    val tipsField: TipsField? = null,
    val tips: List<AmapTipItem> = emptyList(),
    /** 正在显示哪个途经点输入框的提示（下标）；null 表示不显示 */
    val waypointTipsIndex: Int? = null,
    /** 途经点输入框的输入提示 */
    val waypointTips: List<AmapTipItem> = emptyList(),
    val isPlanning: Boolean = false,
    val planError: String? = null,
    /** 最多 3 个方案标签（[pickSchemeTabs]） */
    val schemeTabs: List<SchemeTabUi> = emptyList(),
    val selectedTab: Int = 0,
    /** 画不画地图区：有 Android Key 且平台有地图实现（D2、Q18） */
    val canShowMap: Boolean = false,
    val map: RouteMapState = RouteMapState(),
    val favoriteGroups: List<FavoriteGroup> = emptyList(),
    val showSaveDialog: Boolean = false,
    /** 正在追踪的路线（`RouteDetailViewModel` 给的，由 Route 填进来） */
    val trackingSession: GroupTrackingSessionState? = null
) {
    val currentScheme: AmapTransitSchemeResult?
        get() = schemeTabs.getOrNull(selectedTab)?.scheme
}

/** 一次性提示（Snackbar），显示完调 [RoutePlanEvent.MessageShown] */
data class RoutePlanMessage(
    val id: Long,
    val text: String,
    val action: RoutePlanMessageAction? = null
)

enum class RoutePlanMessageAction(val label: String) {
    /** 收藏后「去查看」：打开收藏页 */
    GoToFavorites("去查看")
}

/** 页面发出的事件 */
sealed interface RoutePlanEvent {
    data class OriginChanged(val text: String) : RoutePlanEvent
    data class DestChanged(val text: String) : RoutePlanEvent
    data object ClearOrigin : RoutePlanEvent
    data object ClearDest : RoutePlanEvent
    data object SwapOriginDest : RoutePlanEvent
    /** 添加一个空的途经点输入行（最多 [MAX_WAYPOINTS] 个） */
    data object AddWaypoint : RoutePlanEvent
    /** 删除第 index 个途经点 */
    data class RemoveWaypoint(val index: Int) : RoutePlanEvent
    /** 第 index 个途经点文本变化 */
    data class WaypointChanged(val index: Int, val text: String) : RoutePlanEvent
    /** 第 index 个途经点输入框获得焦点：显示它自己的输入提示（不清掉已选提示的坐标） */
    data class WaypointFocused(val index: Int) : RoutePlanEvent
    /** 选中第 index 个途经点的一条提示 */
    data class PickWaypointTip(val index: Int, val tip: AmapTipItem) : RoutePlanEvent
    /** 清空第 index 个途经点 */
    data class ClearWaypoint(val index: Int) : RoutePlanEvent
    /** 键盘「搜索」或右边的规划按钮 */
    data object Submit : RoutePlanEvent
    /** 出错后「重新规划」 */
    data object Retry : RoutePlanEvent
    data class PickTip(val field: TipsField, val tip: AmapTipItem) : RoutePlanEvent
    /** 空输入框里点「我的位置」选项 */
    data class PickMyLocation(val field: TipsField) : RoutePlanEvent
    /** 返回键先收起提示 */
    data object DismissTips : RoutePlanEvent
    data class SelectScheme(val index: Int) : RoutePlanEvent
    data class OpenLine(val line: CandidateLine) : RoutePlanEvent
    data object OpenSaveDialog : RoutePlanEvent
    data object DismissSaveDialog : RoutePlanEvent
    data class ConfirmSave(val groupId: String?, val name: String) : RoutePlanEvent
    data class CreateGroup(val name: String) : RoutePlanEvent
    /** 只追踪这一次，不收藏（不做「收藏并开始追踪」） */
    data class StartTracking(val scheme: AmapTransitSchemeResult) : RoutePlanEvent
    data object ConfirmBoarded : RoutePlanEvent
    data object StopTracking : RoutePlanEvent
    data class MessageShown(val id: Long) : RoutePlanEvent
}
