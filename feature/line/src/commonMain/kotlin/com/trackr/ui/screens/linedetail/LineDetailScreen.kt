package com.trackr.ui.screens.linedetail

import com.trackr.core.designsystem.component.TrackrPanelTransition
import com.trackr.core.designsystem.component.dashboard.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.trackr.core.designsystem.ui.AlertDialog
import com.trackr.core.designsystem.ui.Button
import com.trackr.core.designsystem.ui.ButtonDefaults
import com.trackr.core.designsystem.ui.CircularProgressIndicator
import com.trackr.core.designsystem.ui.GlassBar
import com.trackr.core.designsystem.ui.GlassCircleIconButton
import com.trackr.core.designsystem.ui.Icon
import com.trackr.core.designsystem.ui.IconButton
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.ui.OutlinedButton
import com.trackr.core.designsystem.ui.Scaffold
import com.trackr.core.designsystem.ui.SnackbarDuration
import com.trackr.core.designsystem.ui.Surface
import com.trackr.core.designsystem.ui.Text
import com.trackr.core.designsystem.ui.TextButton
import com.trackr.ui.components.common.TrackrMiuixTopBar as TopAppBar
import com.trackr.core.designsystem.ui.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.trackr.core.designsystem.component.FullscreenErrorView
import com.trackr.core.designsystem.component.FullscreenLoadingView
import com.trackr.core.designsystem.component.TrackrSurfaceCard
import com.trackr.core.designsystem.resources.ic_clock
import com.trackr.core.designsystem.resources.Res
import com.trackr.core.designsystem.resources.action_back
import com.trackr.core.designsystem.resources.action_cancel
import com.trackr.core.designsystem.resources.action_end_tracking
import com.trackr.core.designsystem.resources.action_favorite
import com.trackr.core.designsystem.resources.action_retry
import com.trackr.core.designsystem.resources.action_unfavorite

import com.trackr.core.designsystem.resources.ic_check
import com.trackr.core.designsystem.resources.ic_play
import com.trackr.core.designsystem.resources.ic_swap
import com.trackr.core.designsystem.resources.transit_code
import com.trackr.core.model.BusLineDetail
import com.trackr.core.model.BusStop
import com.trackr.core.model.LineOperatingState
import com.trackr.core.model.LiveBus
import com.trackr.core.model.RailMode
import com.trackr.core.model.TransitCodeProvider
import com.trackr.core.model.displayLineName
import com.trackr.core.model.displayLineNameWithoutDiversion
import com.trackr.core.model.diversionNote
import com.trackr.feature.line.resources.Res as LineRes
import com.trackr.feature.line.resources.line_detail_error
import com.trackr.feature.line.resources.line_detail_fare
import com.trackr.feature.line.resources.line_detail_diversion_body
import com.trackr.feature.line.resources.line_detail_hours
import com.trackr.feature.line.resources.line_detail_loading
import com.trackr.feature.line.resources.line_detail_reminder
import com.trackr.feature.line.resources.line_detail_reverse
import com.trackr.feature.line.resources.line_detail_stop_count
import com.trackr.feature.line.resources.line_detail_switching
import com.trackr.feature.line.resources.line_detail_timetable
import com.trackr.feature.line.resources.line_detail_track_this
import com.trackr.feature.line.resources.line_follow_next_none
import com.trackr.feature.line.resources.line_follow_next_picker_desc
import com.trackr.feature.line.resources.line_follow_next_picker_title
import com.trackr.ui.components.common.FavoriteStarIcon
import com.trackr.ui.components.common.TrackrPullToRefreshBox
import com.trackr.ui.motion.BusSharedOriginState
import com.trackr.ui.motion.TrackrSharedKey
import com.trackr.ui.motion.rememberBusSharedOriginState
import com.trackr.ui.motion.rememberOnDemandSharedLauncher
import com.trackr.ui.motion.trackrSharedBounds
import com.trackr.ui.perf.trackrLayoutTrace
import com.trackr.ui.components.message.HostMessage
import com.trackr.ui.components.message.UserMessageHost
import com.trackr.ui.components.horizontalRailOffsetPx
import com.trackr.ui.components.HorizontalRouteRail
import com.trackr.ui.components.ScheduledReminderDialog
import com.trackr.ui.components.TransitCodeBottomSheet
import com.trackr.ui.components.routeRailItemIndex
import com.trackr.ui.components.routeRailItems
import com.trackr.ui.components.timetable.TimetableBottomSheet
import com.trackr.ui.screens.linedetail.components.BusFollowContent
import com.trackr.ui.screens.linedetail.components.FollowTrackAction
import com.trackr.ui.screens.linedetail.components.BusListContent
import com.trackr.ui.screens.linedetail.components.FavoriteGroupPickerSheet
import com.trackr.ui.screens.linedetail.components.StationArrivalContent
import com.trackr.ui.screens.linedetail.components.overflowMarquee
import kotlin.math.roundToInt
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.glass.MiuixGlassIcons
import top.yukonga.miuix.kmp.icon.glass.*
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.trackr.core.designsystem.ui.TopAppBarScrollBehavior
import androidx.compose.ui.graphics.graphicsLayer
import com.trackr.core.designsystem.ui.TrackrSymbolIcons





/** 页面统一左右留白：对齐标准 miuix 详情页 16dp 内容边距（横向走向条全宽，内部自带 16dp 侧距） */
private val LinePageGutter = 16.dp

/** 线路详情页发出的事件（无状态页面只发事件，见 [LineDetailRoute]） */
sealed interface LineDetailEvent {
    data object Back : LineDetailEvent
    /** @param fromPull 下拉触发（画下拉圈）；false = 错误条「重试」 */
    data class Refresh(val fromPull: Boolean) : LineDetailEvent
    data class SelectStop(val stop: BusStop) : LineDetailEvent
    data class FollowBus(val bus: LiveBus) : LineDetailEvent
    data object OpenBusList : LineDetailEvent
    /** 卡片内的返回：退一级（跟随 → 车辆列表 / 站点卡，车辆列表 → 站点卡）；顶栏返回也先走它 */
    data object BackFromPanel : LineDetailEvent
    data object SwitchDirection : LineDetailEvent
    data object ToggleFavorite : LineDetailEvent
    data object OpenGroupPicker : LineDetailEvent
    data object DismissGroupPicker : LineDetailEvent
    data class MoveToGroup(val groupId: String?) : LineDetailEvent
    data object OpenTimetable : LineDetailEvent
    data object DismissTimetable : LineDetailEvent
    data object OpenReminder : LineDetailEvent
    data object DismissReminder : LineDetailEvent
    data class SaveReminder(
        val hour: Int,
        val minute: Int,
        val daysOfWeek: Set<Int>,
        val autoStartTracking: Boolean,
        val endHour: Int? = null,
        val endMinute: Int? = null
    ) : LineDetailEvent
    /** 底栏主按钮：追踪这班车 / 结束追踪 */
    data object ToggleTracking : LineDetailEvent
    /** 单车跟随里的「追这辆车」/「结束」（issue #52 下车提醒：只追这一辆到当前候车站） */
    data object ToggleTrackFollowedBus : LineDetailEvent
    /** 单车跟随里的「下车后自动追踪」选择（issue #79） */
    data object OpenFollowUpPicker : LineDetailEvent
    data object DismissFollowUpPicker : LineDetailEvent
    data class SelectFollowUpRoute(val routeId: String?) : LineDetailEvent
    /** 底栏乘车码：一点就开默认渠道，「每次询问」才弹选择 */
    data object OpenTransitCode : LineDetailEvent
    data object DismissTransitCodeSheet : LineDetailEvent
    data class PickTransitCode(val provider: TransitCodeProvider, val saveAsDefault: Boolean) : LineDetailEvent
    data class MessageShown(val id: Long) : LineDetailEvent
    /** 长辈版「读给我听」：朗读主卡上的到站 */
    data object ReadAloud : LineDetailEvent
}

/**
 * 线路详情（v3）：顶栏「返回 · 线路名 · 时钟 · ☆」；方向「始发 → 终点」+「换向」、运营信息 +「时刻表 ›」；
 * 主卡固定在顶部；竖向走向条单独滚动；底栏「主按钮 + 乘车码」；下拉刷新；收藏等一次性提示走提示条。
 *
 * 底栏自己让开系统导航栏，列表底部留白 = Scaffold 的 innerPadding（含底栏和导航栏），三键导航下不重叠（issue #2）。
 */
@Composable
fun LineDetailScreen(
    state: LineDetailUiState,
    onEvent: (LineDetailEvent) -> Unit,
    modifier: Modifier = Modifier,
    sharedLineKey: TrackrSharedKey.LineBadge? = null,
) {
    val currentOnEvent by rememberUpdatedState(onEvent)
    val onSelectStop = remember { { stop: BusStop -> currentOnEvent(LineDetailEvent.SelectStop(stop)) } }
    val onFollowBus = remember { { bus: LiveBus -> currentOnEvent(LineDetailEvent.FollowBus(bus)) } }
    val onBackClick = remember { { currentOnEvent(LineDetailEvent.Back) } }
    val onToggleFavorite = remember { { currentOnEvent(LineDetailEvent.ToggleFavorite) } }
    val onOpenReminder = remember { { currentOnEvent(LineDetailEvent.OpenReminder) } }
    val onToggleTracking = remember { { currentOnEvent(LineDetailEvent.ToggleTracking) } }
    val onSwitchDirection = remember { { currentOnEvent(LineDetailEvent.SwitchDirection) } }
    val onOpenTransitCode = remember { { currentOnEvent(LineDetailEvent.OpenTransitCode) } }
    val listState = rememberLazyListState()
    val stripScrollState = rememberScrollState()
    val pageScrollState = rememberScrollState()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val panel = TrackrTheme.kit.linePanel
    val dotted = TrackrTheme.layout.routeRail == com.trackr.core.model.RouteRailStyle.DottedMatrix
    val compactTitle = TrackrTheme.kit.topBar.fixed
    val static = state.static

    // 走向条样式是「我的」里的全局设置，线路页不提供切换入口
    val isHorizontalRail = state.railMode == RailMode.Horizontal
    suspend fun railOffset(index: Int): Int {
        // 首帧尚未完成测量时 viewportSize 为 0，此时计算偏移会把候车站推到最左边。
        val width = if (dotted) snapshotFlow { stripScrollState.viewportSize }.first { it > 0 } else 0
        return horizontalRailOffsetPx(index, dotted, width, density)
    }
    // 从某个站点点进来：走向条直接跳到那一站，只跳一次。主卡固定在顶部，不会跟着跳走。
    // 没带站序（搜索、收藏等）就保持从顶部开始；选站、轮询都不会再跳（换向另有滚动，见下）
    var didJumpToEntryStop by rememberSaveable { mutableStateOf(false) }
    // 主卡可以收起成一行，把高度让给走向条；收起状态跟着页面保存
    var cardCollapsed by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(static?.stops, state.entryStopOrder) {
        val stops = static?.stops ?: return@LaunchedEffect
        val order = state.entryStopOrder ?: return@LaunchedEffect
        if (didJumpToEntryStop || stops.none { it.order == order }) return@LaunchedEffect
        didJumpToEntryStop = true
        val index = routeRailItemIndex(stops, order)
        val target = (index - 2).coerceAtLeast(0)
        if (isHorizontalRail) {
            stripScrollState.scrollTo(railOffset(index))
        } else {
            listState.scrollToItem(target)
        }
    }

    // 在「我的」改了走向条样式再回来：把新视图滚到当前候车站；选站、轮询都不滚
    var previousRailMode by remember { mutableStateOf(state.railMode) }
    LaunchedEffect(state.railMode) {
        if (previousRailMode == state.railMode) return@LaunchedEffect
        previousRailMode = state.railMode
        val stops = static?.stops ?: return@LaunchedEffect
        val order = state.selectedStop?.order ?: return@LaunchedEffect
        val index = routeRailItemIndex(stops, order)
        val target = (index - 2).coerceAtLeast(0)
        if (isHorizontalRail) {
            stripScrollState.animateScrollTo(railOffset(index))
        } else {
            listState.animateScrollToItem(target)
        }
    }

    // 换向后站表整个反过来：把走向条滚到新方向上的候车站（初次加载只记下线路，不滚）
    var lastLineId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(static?.line?.lineId) {
        val lineId = static?.line?.lineId ?: return@LaunchedEffect
        val previous = lastLineId
        lastLineId = lineId
        if (previous == null || previous == lineId) return@LaunchedEffect
        val stops = static.stops
        val order = state.selectedStop?.order ?: return@LaunchedEffect
        if (stops.none { it.order == order }) return@LaunchedEffect
        val index = routeRailItemIndex(stops, order)
        val target = (index - 2).coerceAtLeast(0)
        if (isHorizontalRail) {
            stripScrollState.scrollTo(railOffset(index))
        } else {
            listState.scrollToItem(target)
        }
    }

    // 车辆列表 / 单车跟随里，系统返回 = 退一级，不离开线路详情
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.panelMode != PanelMode.STATION_CARD,
        onBackCompleted = { onEvent(LineDetailEvent.BackFromPanel) }
    )

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        // 页面底色统一用 miuix 主题底色（background）：玻璃取景层需要有值的主题色垫底，
        // 否则柔光（shading）渲染拿不到不透明底，页面显示异常
        containerColor = TrackrTheme.colorScheme.surface,
        topBar = {
            TrackrTheme.kit.topBar.Render(bento = {
                DashTop(
                    title = static?.line?.displayLineNameWithoutDiversion ?: state.lineNameHint,
                    subtitle = static?.line?.endStop?.let { "开往  $it" }.orEmpty(),
                    back = onBackClick,
                    matrix = true,
                    titleModifier = Modifier.trackrSharedBounds(key = sharedLineKey).trackrLayoutTrace("shared_line_title"),
                ) {
                    if (static != null && state.selectedStop != null) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(TrackrTheme.colorScheme.surface)
                                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onToggleFavorite),
                            contentAlignment = Alignment.Center,
                        ) {
                            FavoriteStarIcon(
                                isFavorite = state.isFavorite,
                                contentDescription = if (state.isFavorite) "取消收藏" else "收藏",
                                activeTint = TrackrTheme.colorScheme.primary,
                                inactiveTint = TrackrTheme.colorScheme.onSurface,
                                size = 20.dp,
                            )
                        }
                        DashIcon(Res.drawable.ic_clock, "定时提醒", onClick = onOpenReminder)
                    }
                }
            }, classic = {
                LineTopBar(
                    title = static?.line?.displayLineNameWithoutDiversion?.takeIf { it.isNotBlank() } ?: state.lineNameHint,
                    isFavorite = state.isFavorite,
                    actionsEnabled = static != null && state.selectedStop != null,
                    sharedLineKey = sharedLineKey,
                    onBack = onBackClick,
                    onReminder = onOpenReminder,
                    onToggleFavorite = onToggleFavorite,
                    scrollBehavior = scrollBehavior,
                )
            })
        },
        bottomBar = {
            if (static != null) {
                LineBottomBar(
                    isTracking = state.isTrackingThisStop,
                    canTrack = state.selectedStop != null && state.live != null,
                    // 没有反向线路（单程 / 环线 / 上游缺数据）就不占位；lineId 为空同样当没有
                    canSwitchDirection = static.reverseDirection?.lineId?.isNotBlank() == true,
                    isSwitchingDirection = state.isSwitchingDirection,
                    // 「我的」里关掉「显示乘车码按钮」后，底栏这个圆钮和首页悬浮按钮一起消失
                    showTransitCode = state.showTransitCodeButton,
                    onToggleTracking = onToggleTracking,
                    onSwitchDirection = onSwitchDirection,
                    onOpenTransitCode = onOpenTransitCode
                )
            }
        },
        // 一次性提示：一次显示一条，显示完告诉 ViewModel
        snackbarHost = {
            UserMessageHost(
                message = state.userMessages.firstOrNull()?.let {
                    HostMessage(key = it.id, text = it.text, actionLabel = it.action?.label, duration = SnackbarDuration.Short)
                },
                onResult = { key, actionPerformed ->
                    val message = state.userMessages.firstOrNull { it.id == key }
                    if (actionPerformed && message?.action == LineUserMessage.Action.CHANGE_GROUP) {
                        currentOnEvent(LineDetailEvent.OpenGroupPicker)
                    }
                    currentOnEvent(LineDetailEvent.MessageShown(key as Long))
                }
            )
        }
    ) { innerPadding ->
        when {
            static == null && state.isLoading -> FullscreenLoadingView(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                message = stringResource(LineRes.string.line_detail_loading)
            )

            static == null -> FullscreenErrorView(
                errorMessage = state.errorMessage ?: stringResource(LineRes.string.line_detail_error),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                onRetry = { onEvent(LineDetailEvent.Refresh(fromPull = false)) }
            )

            else -> TrackrPullToRefreshBox(
                isRefreshing = state.isPullRefreshing,
                onRefresh = { onEvent(LineDetailEvent.Refresh(fromPull = true)) },
                // 委派顶栏折叠：下拉刷新容器接管手势后按 miuix 链路转给顶栏，
                // 否则收起后的顶栏再也收不到向下手势（无法再展开）
                topAppBarScrollBehavior = scrollBehavior,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
            ) {
                val windowHeightDp = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
                val viewportHeight = (windowHeightDp - innerPadding.calculateTopPadding()).coerceAtLeast(0.dp)
                Box(modifier = Modifier.fillMaxSize()) {
                    val live = state.live
                    val busesByOrder = remember(live?.buses) { live?.buses.orEmpty().groupBy { it.order } }
                    val hasError = state.errorMessage != null
                    // 竖排：主卡固定在顶部、最多占六成，剩下的给站点列表，内容多在卡内滚。
                    // 横排：整页一起滚，主卡按内容自然高（能完整展开），不再给它限高。
                    val cardMaxHeight = viewportHeight * 0.6f
                    // 横排没有可上下滚的列表；加一层纵向滚动，下拉刷新才收得到手势，
                    // 主卡展开后超过一屏也能滚下去看走向条
                    val contentModifier = if (isHorizontalRail) {
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(pageScrollState)
                            .padding(bottom = innerPadding.calculateBottomPadding())
                    } else {
                        Modifier.fillMaxSize()
                    }
                    val busSharedOrigin = rememberBusSharedOriginState()
                    val launchBusShared = rememberOnDemandSharedLauncher()
                    val latestState by rememberUpdatedState(state)
                    val latestStatic by rememberUpdatedState(static)
                    LaunchedEffect(static.line.lineId) {
                        launchBusShared.cancelPending()
                        busSharedOrigin.clear()
                    }
                    val topBlock: @Composable () -> Unit = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (!compactTitle) DirectionHeader(
                                static = static,
                                onOpenTimetable = { onEvent(LineDetailEvent.OpenTimetable) }
                            )
                            static.line.diversionNote?.let { DiversionBanner(note = it) }
                            if (hasError) {
                                ErrorBanner(
                                    text = state.errorMessage.orEmpty(),
                                    onRetry = { onEvent(LineDetailEvent.Refresh(fromPull = false)) }
                                )
                            }
                            // 主卡：竖排固定在顶部，不跟站点列表一起滚；横排整页一起滚
                            val pickStop: () -> Unit = {
                                state.selectedStop?.let { stop ->
                                    val index = routeRailItemIndex(static.stops, stop.order)
                                    val target = (index - 2).coerceAtLeast(0)
                                    scope.launch {
                                        if (isHorizontalRail) stripScrollState.animateScrollTo(railOffset(index))
                                        else listState.animateScrollToItem(target)
                                    }
                                }
                            }
                            panel.Render(bento = {
                                // Dashboard 顶卡仅在到站卡与全部车辆之间切换；
                                // 进入单车跟随时保持 followBackTo，避免外层退场期间内层同时切回 STATION_CARD。
                                val dashCardMode = when (state.panelMode) {
                                    PanelMode.BUS_FOLLOW -> state.followBackTo
                                    else -> state.panelMode
                                }
                                TrackrPanelTransition(
                                    targetState = dashCardMode,
                                    depthOf = ::linePanelDepth,
                                    provideSharedAnimatedScope = false,
                                    modifier = Modifier.fillMaxWidth(),
                                    label = "dashboard_top_panel",
                                ) { renderedMode ->
                                    when (renderedMode) {
                                        PanelMode.BUS_LIST -> BusListDashboard(
                                            lineDetail = rememberLineDetail(static, state.live),
                                            selectedStop = state.selectedStop,
                                            onBack = {
                                                launchBusShared.cancelPending()
                                                onEvent(LineDetailEvent.BackFromPanel)
                                            },
                                            onSelectBus = { bus ->
                                                val lineId = static.line.lineId
                                                val currentBuses = latestState.live?.buses.orEmpty()
                                                val isUniqueBusId = bus.busId.isNotBlank() &&
                                                    currentBuses.count { it.busId == bus.busId } == 1
                                                val key = if (isUniqueBusId) {
                                                    TrackrSharedKey.BusItem(lineId, bus.busId)
                                                } else null
                                                launchBusShared(
                                                    key != null,
                                                    { busSharedOrigin.activate(key) },
                                                    {
                                                        latestState.panelMode == PanelMode.BUS_LIST &&
                                                            latestStatic.line.lineId == lineId &&
                                                            latestState.live?.buses?.any { it.busId == bus.busId } == true
                                                    },
                                                    { busSharedOrigin.release(key) },
                                                    { onEvent(LineDetailEvent.FollowBus(bus)) },
                                                )
                                            },
                                            modifier = Modifier
                                                .padding(horizontal = LinePageGutter)
                                                .then(
                                                    if (isHorizontalRail) Modifier
                                                    else Modifier.heightIn(max = cardMaxHeight)
                                                ),
                                            useLazyList = !isHorizontalRail,
                                            busSharedOrigin = busSharedOrigin,
                                        )

                                        else -> LineDashboard(
                                            state, static, cardCollapsed, { cardCollapsed = !cardCollapsed }, onEvent,
                                            modifier = Modifier
                                                .padding(horizontal = LinePageGutter)
                                                .then(
                                                    if (isHorizontalRail) Modifier
                                                    else Modifier.heightIn(max = cardMaxHeight).verticalScroll(rememberScrollState())
                                                ),
                                            pick = pickStop
                                        )
                                    }
                                }
                            }, classic = {
                                HeroCard(
                                    state = state,
                                    static = static,
                                    onEvent = onEvent,
                                    onPickStop = pickStop,
                                    modifier = if (isHorizontalRail) Modifier else Modifier.heightIn(max = cardMaxHeight),
                                    // 横排整页一起滚：主卡不限高，卡内也不再滚一层，否则手势被主卡吃掉、页面滚不动
                                    scrollable = !isHorizontalRail,
                                    collapsed = cardCollapsed,
                                    onToggleCollapsed = { cardCollapsed = !cardCollapsed }
                                )
                            })
                        }
                    }

                    panel.Render(bento = {
                        val detail = rememberLineDetail(static, state.live)
                        val activeFollowedBus = detail.buses.find { it.busId == state.followedBusId }
                        val followedBusTransition = rememberFollowedBusTransitionState(
                            activeMode = state.panelMode,
                            activeFollowedBusId = state.followedBusId,
                            activeFollowedBus = activeFollowedBus,
                        )
                        val dashLayerKey = LinePanelKey(
                            mode = if (state.panelMode == PanelMode.BUS_FOLLOW) PanelMode.BUS_FOLLOW else PanelMode.STATION_CARD,
                            followedBusId = if (state.panelMode == PanelMode.BUS_FOLLOW) state.followedBusId else null,
                        )
                        TrackrPanelTransition(
                            targetState = dashLayerKey,
                            depthOf = { linePanelDepth(it.mode) },
                            animateSize = false,
                            modifier = Modifier.fillMaxSize(),
                            label = "dashboard_body_transition",
                        ) { renderedKey ->
                            followedBusTransition.ReleaseExitSnapshotOnDispose(renderedKey) { disposedBusId ->
                                busSharedOrigin.release(TrackrSharedKey.BusItem(static.line.lineId, disposedBusId))
                            }
                            if (renderedKey.mode == PanelMode.BUS_FOLLOW) {
                                val followedBus = followedBusTransition.busFor(renderedKey)
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    static.line.diversionNote?.let { DiversionBanner(note = it) }
                                    if (hasError) {
                                        ErrorBanner(
                                            text = state.errorMessage.orEmpty(),
                                            onRetry = { onEvent(LineDetailEvent.Refresh(fromPull = false)) }
                                        )
                                    }
                                    BusFollowDashboard(
                                        lineDetail = detail,
                                        followedBus = followedBus,
                                        onBack = { onEvent(LineDetailEvent.BackFromPanel) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = LinePageGutter)
                                            .padding(bottom = innerPadding.calculateBottomPadding() + 12.dp),
                                        trackAction = followTrackAction(state, followedBus),
                                        onToggleTrackBus = { onEvent(LineDetailEvent.ToggleTrackFollowedBus) },
                                        followUpRouteName = state.selectedFollowUpRouteName,
                                        hasFollowUpRoutes = state.followUpRoutes.isNotEmpty(),
                                        onOpenFollowUpPicker = { onEvent(LineDetailEvent.OpenFollowUpPicker) },
                                        virtualBusHint = state.trackingSession.takeIf { it.isVirtualBus }?.let {
                                            "当前车辆，定位追踪中" + (state.trackingSession.statusSummary.takeIf { s -> s.isNotBlank() }?.let { s -> "，$s" } ?: "")
                                        }
                                    )
                                }
                            } else {
                                Column(contentModifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    topBlock()
                                    if (isHorizontalRail) {
                                        DashTile(
                                            Modifier.padding(horizontal = LinePageGutter),
                                            padding = 0
                                        ) {
                                            TimelineLabel(true)
                                            HorizontalRouteRail(
                                                static.stops, live?.buses.orEmpty(), state.selectedStop, state.followedBusId,
                                                stripScrollState, onSelectStop,
                                                onFollowBus, Modifier.fillMaxWidth(),
                                                alightStopOrder = state.entryAlightStopOrder
                                            )
                                        }
                                    } else {
                                        DashTile(
                                            Modifier
                                                .weight(1f, fill = false)
                                                .padding(horizontal = LinePageGutter)
                                                .padding(bottom = innerPadding.calculateBottomPadding() + 12.dp),
                                            padding = 0,
                                        ) {
                                            TimelineLabel(false)
                                            LazyColumn(
                                                state = listState,
                                                contentPadding = PaddingValues(bottom = 12.dp),
                                            ) {
                                                routeRailItems(
                                                    static.stops, busesByOrder, state.selectedStop?.order, state.followedBusId,
                                                    onSelectStop,
                                                    onFollowBus,
                                                    alightOrder = state.entryAlightStopOrder
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }, classic = {
                        if (isHorizontalRail) {
                            // 横排只有一条横线，没有竖排站点列表；用自定义 Layout 在单次测量流程中将横条居中于剩余高度，
                            // 消除原先 onGloballyPositioned 回写 topBlockHeightPx 导致的首帧高度跳动与二次布局。
                            val availableViewportHeightPx = with(density) {
                                (viewportHeight - innerPadding.calculateBottomPadding()).coerceAtLeast(0.dp).roundToPx()
                            }
                            Layout(
                                modifier = contentModifier,
                                content = {
                                    topBlock()
                                    HorizontalRouteRail(
                                        stops = static.stops,
                                        buses = live?.buses.orEmpty(),
                                        selectedStop = state.selectedStop,
                                        selectedBusId = state.followedBusId,
                                        scrollState = stripScrollState,
                                        onSelectStop = onSelectStop,
                                        onSelectBus = onFollowBus,
                                        modifier = Modifier.fillMaxWidth(),
                                        alightStopOrder = state.entryAlightStopOrder
                                    )
                                }
                            ) { measurables, constraints ->
                                val childConstraints = constraints.copy(minHeight = 0)
                                val topPlaceable = measurables[0].measure(childConstraints)
                                // 走向条始终使用稳定的 minHeight = 0 约束测量，把剩余空间居中推迟到 Placement 阶段，
                                // 避免主卡高度动画期间每帧改变走向条输入约束导致重复测量。
                                // 站表为空时 HorizontalRouteRail 会提前 return 不产出节点，需用 getOrNull(1) 防越界。
                                val railPlaceable = measurables.getOrNull(1)?.measure(childConstraints)
                                val remainingHeight = (availableViewportHeightPx - topPlaceable.height).coerceAtLeast(0)
                                val railHeight = railPlaceable?.height ?: 0
                                val railOffsetY = topPlaceable.height +
                                    ((remainingHeight - railHeight) / 2).coerceAtLeast(0)
                                val totalHeight = maxOf(
                                    availableViewportHeightPx,
                                    topPlaceable.height + railHeight,
                                )
                                layout(constraints.maxWidth, totalHeight) {
                                    topPlaceable.placeRelative(0, 0)
                                    railPlaceable?.placeRelative(0, railOffsetY)
                                }
                            }
                        } else {
                            Column(modifier = contentModifier) {
                                topBlock()
                                LazyColumn(
                                    state = listState,
                                    // 底部 = 底栏 + 系统导航栏（Scaffold 已算进 innerPadding），不用 consumeWindowInsets，避免被吃成 0（issue #2）
                                    contentPadding = PaddingValues(top = 4.dp, bottom = innerPadding.calculateBottomPadding() + 16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    routeRailItems(
                                        stops = static.stops,
                                        busesByOrder = busesByOrder,
                                        selectedOrder = state.selectedStop?.order,
                                        selectedBusId = state.followedBusId,
                                        onSelectStop = onSelectStop,
                                        onSelectBus = onFollowBus,
                                        alightOrder = state.entryAlightStopOrder
                                    )
                                }
                            }
                        }
                    })
                }
            }
        }
    }

    // 时刻表
    val timetable = state.timetable
    if (state.isTimetableSheetOpen && timetable != null) {
        TimetableBottomSheet(
            timetable = timetable,
            line = static?.line,
            onDismiss = { onEvent(LineDetailEvent.DismissTimetable) }
        )
    }

    // 乘车码选择（只在「每次询问」时出现）
    if (state.isTransitCodeSheetOpen) {
        TransitCodeBottomSheet(
            onDismiss = { onEvent(LineDetailEvent.DismissTransitCodeSheet) },
            onSelectProvider = { provider, saveAsDefault ->
                onEvent(LineDetailEvent.PickTransitCode(provider, saveAsDefault))
            }
        )
    }

    // 定时提醒
    val selectedStop = state.selectedStop
    if (state.isReminderDialogOpen && static != null && selectedStop != null) {
        ScheduledReminderDialog(
            supportsAutoStart = state.supportsAutoStartReminders,
            lineName = static.line.name,
            endStopName = static.line.endStop,
            targetStopName = selectedStop.name,
            onDismissRequest = { onEvent(LineDetailEvent.DismissReminder) },
            onConfirm = { hour, minute, daysOfWeek, autoStartTracking, endHour, endMinute ->
                onEvent(LineDetailEvent.SaveReminder(hour, minute, daysOfWeek, autoStartTracking, endHour, endMinute))
            }
        )
    }

    // 换分组
    if (state.isGroupPickerOpen) {
        FavoriteGroupPickerSheet(
            groups = state.favoriteGroups,
            currentGroupId = state.favoriteGroupId,
            onPick = { onEvent(LineDetailEvent.MoveToGroup(it)) },
            onDismiss = { onEvent(LineDetailEvent.DismissGroupPicker) }
        )
    }

    // 下车后自动追踪选择（issue #79）
    if (state.isFollowUpPickerOpen) {
        FollowUpRoutePickerDialog(
            routes = state.followUpRoutes,
            selectedId = state.selectedFollowUpRouteId,
            onPick = { onEvent(LineDetailEvent.SelectFollowUpRoute(it)) },
            onDismiss = { onEvent(LineDetailEvent.DismissFollowUpPicker) }
        )
    }
}

@Composable
private fun FollowUpRoutePickerDialog(
    routes: List<FollowUpRouteOption>,
    selectedId: String?,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(LineRes.string.line_follow_next_picker_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(LineRes.string.line_follow_next_picker_desc),
                    style = TrackrTheme.typography.bodySmall,
                    color = TrackrTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                    item(key = "none", contentType = "follow_up_row") {
                        FollowUpPickerRow(
                            title = stringResource(LineRes.string.line_follow_next_none),
                            subtitle = null,
                            selected = selectedId == null,
                            onClick = { onPick(null) }
                        )
                    }
                    items(items = routes, key = { it.id }, contentType = { "follow_up_row" }) { route ->
                        FollowUpPickerRow(
                            title = route.name,
                            subtitle = route.subtitle.ifBlank { null },
                            selected = selectedId == route.id,
                            onClick = { onPick(route.id) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        }
    )
}

@Composable
private fun FollowUpPickerRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = TrackrTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) TrackrTheme.colorScheme.primary else TrackrTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = TrackrTheme.typography.bodySmall,
                    color = TrackrTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = vectorResource(Res.drawable.ic_check),
                contentDescription = null,
                tint = TrackrTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun LineTopBar(
    title: String,
    isFavorite: Boolean,
    actionsEnabled: Boolean,
    sharedLineKey: TrackrSharedKey.LineBadge? = null,
    onBack: () -> Unit,
    onReminder: () -> Unit,
    onToggleFavorite: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    TopAppBar(
        largeTitle = title,
        // 展开态大标题：miuix 标准口径（title1 32sp），字重与收缩态（title3 Medium）对齐；
        // 共享元素 morph 目标挂在这里——收藏页路线徽标进入后落位大标题，随滚动上移收进顶栏
        largeTitleContent = {
            Text(
                text = title,
                fontSize = MiuixTheme.textStyles.title1.fontSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.trackrSharedBounds(key = sharedLineKey).trackrLayoutTrace("shared_line_title")
            )
        },
        navigationIcon = {
            GlassIconButton(onClick = onBack) {
                Icon(
                    TrackrSymbolIcons.Back,
                    contentDescription = stringResource(Res.string.action_back),
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
        },
        actions = {
            // GlassIconButton 无 enabled 参数：禁用时点击置空 + 图标降透明
            val noop: () -> Unit = {}
            val dim = if (actionsEnabled) 1f else 0.38f
            // 相邻玻璃按钮留 6dp 侧距（Kiba ButtonPadding）：rc06 的 actions Row 无间距，
            // 两个按钮的柔光底板/阴影会贴在一起
            GlassIconButton(onClick = if (actionsEnabled) onReminder else noop, modifier = Modifier.padding(start = 6.dp)) {
                Box(Modifier.graphicsLayer { this.alpha = dim }) {
                    Icon(
                        MiuixGlassIcons.Regular.Timer,
                        contentDescription = stringResource(LineRes.string.line_detail_reminder),
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }
            }
            GlassIconButton(onClick = if (actionsEnabled) onToggleFavorite else noop, modifier = Modifier.padding(start = 6.dp)) {
                Box(Modifier.graphicsLayer { this.alpha = dim }) {
                    Icon(
                        // miuix-glass 图标命名与形状相反：Starred 空心星，Unstar 实心星
                        if (isFavorite) MiuixGlassIcons.Regular.Unstar else MiuixGlassIcons.Regular.Starred,
                        contentDescription = if (isFavorite) stringResource(Res.string.action_unfavorite) else stringResource(Res.string.action_favorite),
                        tint = if (isFavorite) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        scrollBehavior = scrollBehavior,
        // 折叠后的顶栏 band「透明化」：只保留 miuix 的渐进模糊（progressive blur），
        // 去掉那层 surface 实色 scrim。miuix 把两者焊在同一个 alpha 上、公开参数拆不开，
        // 所以由 TrackrMiuixTopBar 自绘一条只含渐进模糊的 band（高度口径与 miuix 对齐），
        // 正文标题不再被实体栏「切」掉半截。
        transparentBand = true,
    )
}

/** 「始发 → 终点」+「运营 05:30–23:30，票价 2元，共 24 站」+「时刻表」。只读静态部分，轮询时不重组 */
@Composable
private fun DirectionHeader(
    static: LineStatic,
    onOpenTimetable: () -> Unit
) {
    val line = static.line
    val primary = TrackrTheme.colorScheme.primary
    val directionText = remember(line.startStop, line.endStop, primary) {
        buildAnnotatedString {
            append(line.startStop)
            withStyle(SpanStyle(color = primary)) { append(" → ") }
            append(line.endStop)
        }
    }
    val meta = listOfNotNull(
        stringResource(LineRes.string.line_detail_hours, line.firstTime.ifEmpty { "—" }, line.lastTime.ifEmpty { "—" }),
        line.price.takeIf { it.isNotEmpty() }?.let { stringResource(LineRes.string.line_detail_fare, it) },
        stringResource(LineRes.string.line_detail_stop_count, static.stops.size)
    ).joinToString("，")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LinePageGutter),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 起终点竖向路线标记：实心点为始发、描边点为终点，和方向文字一起组成「起点 → 终点」语义
        EndpointGlyph(modifier = Modifier.padding(end = 10.dp))
        Column(modifier = Modifier.weight(1f)) {
            // 换向已经挪到底栏，方向行整行留给站名；站名太长时在行里滚，不打省略号
            Text(
                text = directionText,
                style = TrackrTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = TrackrTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.overflowMarquee()
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = meta,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = TrackrTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        TextButton(onClick = onOpenTimetable) {
            Text(text = stringResource(LineRes.string.line_detail_timetable), fontSize = 13.sp)
        }
    }
}

/** 起终点竖向路线标记：始发实心、终点描边，放在方向行左侧 */
@Composable
private fun EndpointGlyph(modifier: Modifier = Modifier) {
    val primary = TrackrTheme.colorScheme.primary
    val surface = TrackrTheme.colorScheme.surface
    Canvas(modifier = modifier.size(width = 12.dp, height = 36.dp)) {
        val cx = size.width / 2f
        val radius = 3.dp.toPx()
        val topY = radius + 2.dp.toPx()
        val bottomY = size.height - radius - 2.dp.toPx()
        drawLine(
            color = primary.copy(alpha = 0.32f),
            start = Offset(cx, topY),
            end = Offset(cx, bottomY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(color = primary, radius = radius, center = Offset(cx, topY))
        drawCircle(color = surface, radius = radius, center = Offset(cx, bottomY))
        drawCircle(
            color = primary,
            radius = radius,
            center = Offset(cx, bottomY),
            style = Stroke(width = 1.8.dp.toPx())
        )
    }
}

/** 临时改道提示条：线路名里带「（临时改道）」时显示，标题已去掉这截括号 */
@Composable
private fun DiversionBanner(note: String) {
    Surface(
        color = TrackrTheme.colors.warn.copy(alpha = 0.14f),
        shape = RoundedCornerShape(TrackrTheme.specs.surface.cardCornerRadius),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LinePageGutter, vertical = 4.dp)
            .semantics(mergeDescendants = true) {}
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                text = note,
                color = TrackrTheme.colors.warn,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(LineRes.string.line_detail_diversion_body, note),
                color = TrackrTheme.colorScheme.onSurface,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun ErrorBanner(text: String, onRetry: () -> Unit) {
    Surface(
        color = TrackrTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(TrackrTheme.specs.surface.cardCornerRadius),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LinePageGutter, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                color = TrackrTheme.colorScheme.onErrorContainer,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onRetry) {
                Text(text = stringResource(Res.string.action_retry), color = TrackrTheme.colorScheme.onErrorContainer, fontSize = 12.sp)
            }
        }
    }
}

/**
 * 主卡：到站 / 全部车辆 / 单车跟随 三种内容切换；固定在页面顶部。
 *
 * @param scrollable 内容超过限高时卡内自己滚（竖排：主卡限高、页面不滚）；
 *   横排整页一起滚，传 false，不然卡内滚和外层滚抢手势
 */
@Composable
private fun HeroCard(
    state: LineDetailUiState,
    static: LineStatic,
    onEvent: (LineDetailEvent) -> Unit,
    onPickStop: () -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true,
    collapsed: Boolean = false,
    onToggleCollapsed: (() -> Unit)? = null
) {
    val innerScrollState = rememberScrollState()
    val cardCornerRadius = TrackrTheme.specs.surface.cardCornerRadius
    val detail = rememberLineDetail(static, state.live)
    val busSharedOrigin = rememberBusSharedOriginState()
    val launchBusShared = rememberOnDemandSharedLauncher()
    val latestState by rememberUpdatedState(state)
    val latestStatic by rememberUpdatedState(static)
    LaunchedEffect(static.line.lineId) {
        launchBusShared.cancelPending()
        busSharedOrigin.clear()
    }
    val activeFollowedBus = detail.buses.find { it.busId == state.followedBusId }
    val followedBusTransition = rememberFollowedBusTransitionState(
        activeMode = state.panelMode,
        activeFollowedBusId = state.followedBusId,
        activeFollowedBus = activeFollowedBus,
    )
    val panelKey = LinePanelKey(
        mode = state.panelMode,
        collapsed = collapsed,
        followedBusId = if (state.panelMode == PanelMode.BUS_FOLLOW) state.followedBusId else null,
    )
    TrackrSurfaceCard(
        // miuix 默认卡片色（surfaceContainer）；原 stationCardContainer=surface 偏白（用户反馈统一 miuix 默认卡片色）
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LinePageGutter, vertical = 8.dp)
            .then(modifier),
    ) {
        TrackrPanelTransition(
            targetState = panelKey,
            depthOf = { linePanelDepth(it.mode) },
            contentAlignment = Alignment.TopCenter,
            label = "panel_state_transition",
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(cardCornerRadius))
        ) { renderedKey ->
            val innerScrollModifier = if (scrollable) Modifier.verticalScroll(innerScrollState) else Modifier
            followedBusTransition.ReleaseExitSnapshotOnDispose(renderedKey) { disposedBusId ->
                busSharedOrigin.release(TrackrSharedKey.BusItem(static.line.lineId, disposedBusId))
            }
            when (renderedKey.mode) {
                PanelMode.STATION_CARD -> StationArrivalContent(
                    static = static,
                    live = state.live,
                    selectedStop = state.selectedStop,
                    isTrackingActive = state.isTrackingThisStop,
                    onPickStop = onPickStop,
                    onOpenBusList = { onEvent(LineDetailEvent.OpenBusList) },
                    modifier = innerScrollModifier,
                    collapsed = renderedKey.collapsed,
                    onToggleCollapsed = onToggleCollapsed,
                    historyReference = state.historyReference
                )

                PanelMode.BUS_LIST -> BusListContent(
                    lineDetail = detail,
                    selectedStop = state.selectedStop,
                    onBack = {
                        launchBusShared.cancelPending()
                        onEvent(LineDetailEvent.BackFromPanel)
                    },
                    onSelectBus = { bus ->
                        val lineId = static.line.lineId
                        val currentBuses = latestState.live?.buses.orEmpty()
                        val isUniqueBusId = bus.busId.isNotBlank() &&
                            currentBuses.count { it.busId == bus.busId } == 1
                        val key = if (isUniqueBusId) {
                            TrackrSharedKey.BusItem(lineId, bus.busId)
                        } else null
                        launchBusShared(
                            key != null,
                            { busSharedOrigin.activate(key) },
                            {
                                latestState.panelMode == PanelMode.BUS_LIST &&
                                    latestStatic.line.lineId == lineId &&
                                    latestState.live?.buses?.any { it.busId == bus.busId } == true
                            },
                            { busSharedOrigin.release(key) },
                            { onEvent(LineDetailEvent.FollowBus(bus)) },
                        )
                    },
                    useLazyList = scrollable,
                    busSharedOrigin = busSharedOrigin,
                )

                PanelMode.BUS_FOLLOW -> {
                    val followedBus = followedBusTransition.busFor(renderedKey)
                    BusFollowContent(
                        lineDetail = detail,
                        followedBus = followedBus,
                        onBack = { onEvent(LineDetailEvent.BackFromPanel) },
                        modifier = innerScrollModifier,
                        trackAction = followTrackAction(state, followedBus),
                        onToggleTrackBus = { onEvent(LineDetailEvent.ToggleTrackFollowedBus) },
                        followUpRouteName = state.selectedFollowUpRouteName,
                        hasFollowUpRoutes = state.followUpRoutes.isNotEmpty(),
                        onOpenFollowUpPicker = { onEvent(LineDetailEvent.OpenFollowUpPicker) },
                        virtualBusHint = state.trackingSession.takeIf { it.isVirtualBus }?.let { "当前车辆，定位追踪中" }
                    )
                }
            }
        }
    }
}

/** 单车跟随底部「追这辆车」按钮的样子（issue #52）；没选候车站、车已不在线上时不画 */
internal fun followTrackAction(state: LineDetailUiState, followedBus: LiveBus?): FollowTrackAction? {
    val stop = state.selectedStop ?: return null
    val bus = followedBus ?: return null
    return when {
        state.trackedPinnedBusId == bus.busId -> FollowTrackAction.Tracking(stop.name)
        bus.order > stop.order -> FollowTrackAction.Passed(stop.name)
        else -> FollowTrackAction.Available(stop.name)
    }
}

/** 车辆列表 / 单车跟随还吃整份 [BusLineDetail]，由静态 + 实时拼回去 */
@Composable
private fun rememberLineDetail(static: LineStatic, live: LineLive?): BusLineDetail = remember(static, live) {
    BusLineDetail(
        line = static.line,
        reverseDirection = static.reverseDirection,
        stops = static.stops,
        buses = live?.buses.orEmpty(),
        operatingState = live?.operatingState ?: LineOperatingState.RUNNING,
        statusDescription = live?.statusDescription.orEmpty(),
        nextDepartureFromStart = live?.nextDepartureFromStart,
        updatedAtMillis = live?.updatedAtMillis ?: 0L
    )
}

/**
 * 底栏：主按钮 + 换向 + 乘车码（和首页悬浮按钮同一个位置）；自己让开系统导航栏。
 * 换向是高频动作，从方向行挪到这里常驻；反向线路不存在时不渲染，主按钮自动撑满。
 * [showTransitCode] 是「我的」里的开关（关掉后乘车码圆钮不占位，主按钮和换向铺满）。
 */
@Composable
private fun LineBottomBar(
    isTracking: Boolean,
    canTrack: Boolean,
    canSwitchDirection: Boolean,
    isSwitchingDirection: Boolean,
    showTransitCode: Boolean,
    onToggleTracking: () -> Unit,
    onSwitchDirection: () -> Unit,
    onOpenTransitCode: () -> Unit
) {
    TrackrTheme.kit.actionBar.Render(bento = {
        DashFooter {
            DashButton(if (isTracking) "结束追踪" else "追踪",
                Modifier.weight(1f), enabled = isTracking || canTrack, onClick = onToggleTracking)
            if (canSwitchDirection) {
                if (isSwitchingDirection) CircularProgressIndicator(Modifier.size(36.dp))
                else DashIcon(Res.drawable.ic_swap, "换向", size = 56, onClick = onSwitchDirection)
            }
            if (showTransitCode) {
                Surface(onClick = onOpenTransitCode, shape = CircleShape, color = TrackrTheme.colorScheme.surface) {
                    Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                        TrackrTheme.icons.Qr("乘车码", size = 22.dp)
                    }
                }
            }
        }
    }, classic = {
        val switchDirectionLabel = stringResource(LineRes.string.line_detail_reverse)
        val switchingDirectionLabel = stringResource(LineRes.string.line_detail_switching)
        GlassBar(
            // 玻璃底栏：透出页面内容而不是盖一块实体底色；无取景层时退化为半透明实色
            fallbackColor = TrackrTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                // 三钮并排时缝隙收窄，320dp 小屏也放得下「追踪这班车」
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isTracking) {
                    OutlinedButton(
                        onClick = onToggleTracking,
                        shape = TrackrTheme.shapes.medium,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TrackrTheme.colorScheme.error),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.action_end_tracking),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                } else {
                    Button(
                        onClick = onToggleTracking,
                        enabled = canTrack,
                        shape = TrackrTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Icon(
                            imageVector = vectorResource(Res.drawable.ic_play),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(LineRes.string.line_detail_track_this),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
                if (canSwitchDirection) {
                    GlassCircleIconButton(
                        onClick = onSwitchDirection,
                        enabled = !isSwitchingDirection,
                        // 语义挂在按钮上：转圈时图标没了，读屏也还能读出「换向 · 换向中」
                        modifier = Modifier
                            .size(52.dp)
                            .semantics {
                                contentDescription = switchDirectionLabel
                                if (isSwitchingDirection) stateDescription = switchingDirectionLabel
                            }
                    ) {
                        if (isSwitchingDirection) {
                            // 换向要重新拉反向线路：转圈 + 禁用，挡住连点（否则会连改两次线路）
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = TrackrTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clearAndSetSemantics { }
                            )
                        } else {
                            Icon(
                                imageVector = vectorResource(Res.drawable.ic_swap),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
                if (showTransitCode) {
                    GlassCircleIconButton(
                        onClick = onOpenTransitCode,
                        modifier = Modifier.size(52.dp)
                    ) {
                        TrackrTheme.icons.Qr(
                            contentDescription = stringResource(Res.string.transit_code),
                            size = 24.dp,
                        )
                    }
                }
            }
        }
    })
}
