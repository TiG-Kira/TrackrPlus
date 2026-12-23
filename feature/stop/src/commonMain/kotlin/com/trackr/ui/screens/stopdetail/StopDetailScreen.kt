package com.trackr.ui.screens.stopdetail

import com.trackr.core.designsystem.component.dashboard.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.trackr.core.designsystem.ui.Button
import com.trackr.core.designsystem.ui.Checkbox
import com.trackr.core.designsystem.ui.CircularProgressIndicator
import com.trackr.core.designsystem.ui.GlassBar
import com.trackr.core.designsystem.ui.GlassCircleIconButton
import com.trackr.core.designsystem.ui.FilterChip
import com.trackr.core.designsystem.ui.Icon
import com.trackr.core.designsystem.ui.LocalContentColor
import com.trackr.core.designsystem.ui.IconButton
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.ui.OutlinedButton
import com.trackr.core.designsystem.ui.Scaffold
import com.trackr.core.designsystem.ui.Surface
import com.trackr.core.designsystem.ui.Text
import com.trackr.core.designsystem.ui.TextButton
import com.trackr.ui.components.common.TrackrMiuixTopBar as TopAppBar
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.trackr.core.designsystem.component.TrackrSurfaceCard
import com.trackr.core.designsystem.resources.Res
import com.trackr.core.designsystem.resources.action_back
import com.trackr.core.designsystem.resources.action_boarded
import com.trackr.core.designsystem.resources.action_end
import com.trackr.core.designsystem.resources.action_favorite
import com.trackr.core.designsystem.resources.action_retry
import com.trackr.core.designsystem.resources.action_unfavorite
import com.trackr.core.designsystem.resources.transit_code
import com.trackr.core.designsystem.theme.eta
import com.trackr.core.designsystem.theme.monoLabel
import com.trackr.core.domain.arrival.ArrivalDisplay
import com.trackr.core.domain.arrival.ArrivalTone
import com.trackr.feature.stop.resources.Res as StopRes
import com.trackr.feature.stop.resources.stop_add_line
import com.trackr.feature.stop.resources.stop_boarded_kicker
import com.trackr.feature.stop.resources.stop_exit_select
import com.trackr.feature.stop.resources.stop_favorite_station
import com.trackr.feature.stop.resources.stop_unfavorite_station
import com.trackr.feature.stop.resources.stop_first_arrives
import com.trackr.feature.stop.resources.stop_loading
import com.trackr.feature.stop.resources.stop_navigate_to_station
import com.trackr.feature.stop.resources.stop_no_lines
import com.trackr.feature.stop.resources.stop_pick_lines
import com.trackr.feature.stop.resources.stop_selected_count
import com.trackr.feature.stop.resources.stop_selected_platforms
import com.trackr.feature.stop.resources.stop_watch_count
import com.trackr.feature.stop.resources.stop_watch_these
import com.trackr.ui.components.common.FavoriteStarIcon
import com.trackr.ui.components.common.TrackrPullToRefreshBox
import com.trackr.ui.components.sort.LineSortToggle
import com.trackr.ui.components.transitcode.TransitCodeChooserSheet
import com.trackr.ui.icons.TrackrIcons
import com.trackr.ui.layout.trackrAnimateItemPlacement
import com.trackr.ui.motion.LocalSharedOriginRegistry
import com.trackr.ui.motion.SharedOrigin
import com.trackr.ui.motion.TrackrSharedKey
import com.trackr.ui.motion.trackrLineOriginSharedBounds
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import top.yukonga.miuix.kmp.glass.GlassIconButton
import com.trackr.core.designsystem.ui.TopAppBarScrollBehavior
import com.trackr.core.designsystem.ui.TopAppBarDefaults
import top.yukonga.miuix.kmp.icon.glass.MiuixGlassIcons
import top.yukonga.miuix.kmp.icon.glass.*
import com.trackr.core.designsystem.ui.TrackrSymbolIcons





/**
 * 站点详情（第 21 步，v3）：无状态，只读 [state]、只发 [StopDetailEvent]。三种样子：
 * 普通（线路列表 +「选几条一起等」）、选线（勾线 +「收藏 / 一起等这 N 条」）、本站一起等进行中。
 *
 * 一起等进行中**不替换线路列表**：只是在上方多一张「最先到」的小卡片（第 36 步）。
 * 之前整页换成追踪视图，同时追好几条线时这个站的其他线路就都点不进去了。
 */
@Composable
fun StopDetailScreen(
    state: StopDetailUiState,
    onEvent: (StopDetailEvent) -> Unit,
    modifier: Modifier = Modifier,
    /** 一次性提示（`StopDetailRoute` 传 `UserMessageHost`） */
    messageHost: @Composable () -> Unit = {}
) {
    val watch = state.watch.takeIf { !state.selecting }

    // 选线模式里系统返回 = 退出选线
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.selecting,
        onBackCompleted = { onEvent(StopDetailEvent.CancelSelecting) }
    )

    val stopBoard = TrackrTheme.kit.stopBoard
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = { TrackrTheme.kit.topBar.Render(bento = { StopTop(state, onEvent) }, classic = { StopDetailTopBar(state, watch, onEvent, scrollBehavior) }) },
        bottomBar = { TrackrTheme.kit.actionBar.Render(bento = { StopFooter(state, watch, onEvent) }, classic = { StopDetailBottomBar(state, watch, onEvent) }) },
        snackbarHost = messageHost
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        val contentPadding = PaddingValues(
            start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
            end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
            top = innerPadding.calculateTopPadding() + 8.dp,
            bottom = innerPadding.calculateBottomPadding() + 16.dp
        )
        when {
            state.isLoading && state.stops.isEmpty() -> CenterMessage(contentPadding) {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(StopRes.string.stop_loading),
                    style = TrackrTheme.typography.bodyMedium,
                    color = TrackrTheme.colorScheme.onSurfaceVariant
                )
            }

            state.errorMessage != null && state.stops.isEmpty() -> CenterMessage(contentPadding) {
                Text(state.errorMessage, style = TrackrTheme.typography.bodyLarge)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { onEvent(StopDetailEvent.Retry) }) { Text(stringResource(Res.string.action_retry)) }
            }

            else -> TrackrPullToRefreshBox(
                isRefreshing = state.isPullRefreshing,
                onRefresh = { onEvent(StopDetailEvent.PullRefresh) },
                // 委派顶栏折叠：收起后的顶栏要靠 miuix 链路把向下手势转回去，否则无法再展开
                // （与线路详情页同款修复）
                topAppBarScrollBehavior = scrollBehavior,
                // miuix Scaffold 内容层从窗口顶铺起（顶栏是叠加层），刷新指示器要补顶栏高度，
                // 否则画到状态栏一带（与公交首页同款处理）
                indicatorTopPadding = innerPadding.calculateTopPadding(),
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 一起等只多一张「最先到」的小卡片，下面的线路列表照常显示、照常能点进线路页
                    stopBoard.appendItems(bento = {
                        dashboardStopItems(state, watch, onEvent)
                    }, classic = {
                        if (watch != null) watchHeader(watch, onEvent)
                        lineItems(state, onEvent)
                    })
                }
            }
        }
    }

    // 「上了哪辆？」是导航弹层（ScreenKey.ChooseBoardedBus），由 StopDetailRoute 打开，不在这里画
    if (state.isTransitCodeSheetOpen) {
        TransitCodeChooserSheet(
            onDismiss = { onEvent(StopDetailEvent.DismissTransitCodeSheet) },
            onSelect = { provider, save -> onEvent(StopDetailEvent.PickTransitCode(provider, save)) }
        )
    }

    // 「导航到此站」装了两家以上地图：先选一家再跳
    val mapApps = state.mapChooserApps
    if (mapApps != null) {
        MapChooserSheet(
            apps = mapApps,
            onDismiss = { onEvent(StopDetailEvent.DismissMapChooser) },
            onSelect = { app -> onEvent(StopDetailEvent.PickExternalMap(app)) }
        )
    }
}

// ------------------------------------------------------------------ 顶栏 / 底栏

@Composable
private fun StopDetailTopBar(
    state: StopDetailUiState,
    watch: WatchTogetherUi?,
    onEvent: (StopDetailEvent) -> Unit,
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    val (title, subtitle) = when {
        state.selecting -> stringResource(StopRes.string.stop_selected_count, state.selectedLineKeys.size) to
            listOfNotNull(
                state.stopName.takeIf { it.isNotBlank() },
                if (state.selectedPlatformCount > 1) {
                    stringResource(StopRes.string.stop_selected_platforms, state.selectedPlatformCount)
                } else {
                    state.selectedPlatformLabel.takeIf { it.isNotBlank() }
                }
            ).joinToString(" · ")
        watch != null -> state.stopName to stringResource(StopRes.string.stop_watch_count, watch.lineCount)
        else -> state.stopName to state.subtitle
    }
    TopAppBar(
        title = title,
        subtitle = subtitle,
        navigationIcon = {
            if (state.selecting) {
                GlassIconButton(onClick = { onEvent(StopDetailEvent.CancelSelecting) }) {
                    Icon(TrackrIcons.Close, contentDescription = stringResource(StopRes.string.stop_exit_select))
                }
            } else {
                GlassIconButton(onClick = { onEvent(StopDetailEvent.Back) }) {
                    Icon(TrackrSymbolIcons.Back, contentDescription = stringResource(Res.string.action_back))
                }
            }
        },
        actions = {
            // 顶栏 ☆ = 收藏整个站（issue #47）；每一行的 ☆ 仍是收藏那条线。选线模式里不放，免得和底部「收藏」混
            // 与线路详情顶栏对齐：每个按钮左侧留 6dp，柔光底板/阴影不贴在一起
            if (!state.selecting && state.stops.isNotEmpty()) {
                StationFavoriteButton(
                    isFavorite = state.isStationFavorite,
                    onClick = { onEvent(StopDetailEvent.ToggleStationFavorite) },
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
            // 「导航到此站」：跳外部地图 App；选线模式里不放（和收藏星标同一条规则）
            if (!state.selecting && state.stops.isNotEmpty()) {
                GlassIconButton(
                    onClick = { onEvent(StopDetailEvent.OpenExternalMap) },
                    modifier = Modifier.padding(start = 6.dp).testTag(StopDetailTags.NAVIGATE)
                ) {
                    Icon(TrackrIcons.Navigation, contentDescription = stringResource(StopRes.string.stop_navigate_to_station))
                }
            }
        },
        scrollBehavior = scrollBehavior,
    )
}

/** 顶栏 ☆：收藏 / 取消收藏整个站（长辈版站点页按它的设计不放收藏星标） */
@Composable
internal fun StationFavoriteButton(isFavorite: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GlassIconButton(onClick = onClick, modifier = modifier.testTag(StopDetailTags.STATION_FAVORITE)) {
        FavoriteStarIcon(
            isFavorite = isFavorite,
            contentDescription = stringResource(
                if (isFavorite) StopRes.string.stop_unfavorite_station else StopRes.string.stop_favorite_station
            ),
            inactiveTint = LocalContentColor.current,
        )
    }
}

/** 站点页的测试 tag */
object StopDetailTags {
    const val STATION_FAVORITE = "stop_station_favorite"
    const val NAVIGATE = "stop_navigate"
}

@Composable
private fun StopDetailBottomBar(state: StopDetailUiState, watch: WatchTogetherUi?, onEvent: (StopDetailEvent) -> Unit) {
    // 没有站点数据时不放按钮（选线、一起等都没得选）
    if (state.stops.isEmpty() && watch == null) return
    GlassBar(fallbackColor = TrackrTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when {
                state.selecting -> {
                    val count = state.selectedLineKeys.size
                    OutlinedButton(
                        onClick = { onEvent(StopDetailEvent.SaveSelectionAsRoute) },
                        enabled = count > 0,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(TrackrIcons.Star, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(Res.string.action_favorite))
                    }
                    Button(
                        onClick = { onEvent(StopDetailEvent.StartWatching) },
                        enabled = count > 0,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(TrackrIcons.Play, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(StopRes.string.stop_watch_these, count))
                    }
                }

                watch != null -> {
                    if (!watch.isOnBoard) {
                        Button(
                            onClick = { onEvent(StopDetailEvent.ConfirmBoarded) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(TrackrIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(Res.string.action_boarded))
                        }
                    }
                    TextButton(
                        onClick = { onEvent(StopDetailEvent.StopWatching) },
                        modifier = Modifier
                            .then(if (watch.isOnBoard) Modifier.weight(1f) else Modifier)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(Res.string.action_end), color = TrackrTheme.colorScheme.error)
                    }
                    if (state.showTransitCodeButton) TransitCodeButton(onEvent)
                }

                else -> {
                    OutlinedButton(
                        onClick = { onEvent(StopDetailEvent.StartSelecting) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(TrackrIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(StopRes.string.stop_pick_lines))
                    }
                    if (state.showTransitCodeButton) TransitCodeButton(onEvent)
                }
            }
        }
    }
}

/** 乘车码：一点就开（默认平台直接打开，「每次询问」才弹选择），不藏、不用长按 */
@Composable
private fun TransitCodeButton(onEvent: (StopDetailEvent) -> Unit) {
    GlassCircleIconButton(
        onClick = { onEvent(StopDetailEvent.OpenTransitCode) },
        modifier = Modifier.size(48.dp)
    ) {
        TrackrTheme.icons.Qr(contentDescription = stringResource(Res.string.transit_code))
    }
}

// ------------------------------------------------------------------ 普通 / 选线：线路列表

internal fun LazyListScope.lineItems(state: StopDetailUiState, onEvent: (StopDetailEvent) -> Unit, platforms: Boolean = true) {
    if (platforms && state.stops.size > 1) {
        item(key = "platforms", contentType = "platforms") {
            PlatformChips(
                labels = state.platformLabels,
                selected = state.selectedStopIndex,
                selectedCounts = state.stops.map { stop ->
                    stop.lines.count { rowKeyOf(it, stop) in state.selectedLineKeys }
                },
                onEvent = onEvent
            )
        }
    }
    // 排序切换（issue #56）：两条以上线才有得排
    if (state.rows.size > 1) {
        item(key = "sort", contentType = "sort") {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                LineSortToggle(
                    sortByArrival = state.sortByArrival,
                    onChange = { onEvent(StopDetailEvent.SetSortByArrival(it)) }
                )
            }
        }
    }
    if (state.rows.isEmpty()) {
        item(key = "empty", contentType = "empty") {
            Text(
                stringResource(StopRes.string.stop_no_lines),
                style = TrackrTheme.typography.bodyMedium,
                color = TrackrTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp)
            )
        }
    } else {
        items(items = state.rows, key = { it.key }, contentType = { "line_row" }) { row ->
            StopLineRow(
                row = row,
                selecting = state.selecting,
                checked = row.key in state.selectedLineKeys,
                onEvent = onEvent,
                modifier = trackrAnimateItemPlacement(),
            )
        }
    }
    if (state.selecting) {
    } else {
        state.transferText?.let { text ->
            item(key = "transfer", contentType = "hint") { Hint(text) }
        }
    }
}

@Composable
private fun PlatformChips(
    labels: List<String>,
    selected: Int,
    selectedCounts: List<Int>,
    onEvent: (StopDetailEvent) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val count = selectedCounts.getOrNull(index) ?: 0
            FilterChip(
                selected = index == selected,
                onClick = { onEvent(StopDetailEvent.SelectPlatform(index)) },
                label = { Text(if (count > 0) "$label · $count" else label) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)@Composable
private fun StopLineRow(
    row: StopLineRowUi,
    selecting: Boolean,
    checked: Boolean,
    onEvent: (StopDetailEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val originRegistry = LocalSharedOriginRegistry.current
    val sharedKey = row.lineId.takeIf { originRegistry?.denseListsEnabled == true && it.isNotBlank() }?.let { lineId ->
        TrackrSharedKey.LineBadge(
            origin = SharedOrigin.StopDetail,
            cityId = "",
            lineId = lineId,
            stopId = row.stopId,
            instanceKey = row.key,
        )
    }
    // 能点开线路页只看 lineId（部分数据源的站点行不带站序）；勾进「一起等」仍然要有站序
    val onClick: (() -> Unit)? = when {
        selecting -> if (row.selectable) ({ onEvent(StopDetailEvent.ToggleLine(row.key)) }) else null
        row.lineId.isNotBlank() -> ({
            onEvent(StopDetailEvent.OpenLine(row, sharedKey))
        })
        else -> null
    }
    // 长按一条线 = 快捷进「选几条一起等」，并把这条勾上
    val onLongClick: (() -> Unit)? = if (selecting) {
        null
    } else {
        ({ onEvent(StopDetailEvent.StartSelectingWith(row.key)) })
    }
    TrackrSurfaceCard(
        containerColor = TrackrTheme.colorScheme.surfaceContainerLow,
        contentPadding = PaddingValues(0.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null || onLongClick != null) {
                        Modifier.combinedClickable(
                            onClick = { onClick?.invoke() },
                            onLongClickLabel = stringResource(StopRes.string.stop_pick_lines),
                            onLongClick = onLongClick
                        )
                    } else {
                        Modifier
                    }
                )
                .heightIn(min = 64.dp)
                .padding(start = 12.dp, end = if (selecting) 14.dp else 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selecting) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = if (row.selectable) ({ onEvent(StopDetailEvent.ToggleLine(row.key)) }) else null,
                    enabled = row.selectable
                )
                Spacer(Modifier.width(4.dp))
            }
            /* 上下两行：第一行线路号 + 终点，第二行运营时间 + 到站。
               线路名可能很长（如「盘龙大观园河西旅游专线」），到站也可能是整句状态文字，
               挤在一行里会把中间压成 0 宽、时间竖着排。第一行只放名字和线路，
               名字过长时在自己的格子里省略，不再把终点挤走；文字都限一行。 */
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LineBadge(
                        row.lineName,
                        modifier = Modifier
                            .widthIn(max = 200.dp)
                            .trackrLineOriginSharedBounds(
                                key = sharedKey,
                                originRegistry = originRegistry,
                                clipShape = TrackrTheme.shapes.small,
                            ),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (row.endStop.isNotBlank()) "→ ${row.endStop}" else row.lineName,
                        style = TrackrTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    if (row.hours.isNotBlank() && !selecting) {
                        Text(
                            text = row.hours,
                            style = TrackrTheme.typography.bodySmall,
                            color = TrackrTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.width(8.dp))
                    ArrivalColumn(row.arrival, modifier = Modifier.widthIn(max = 176.dp))
                }
            }
            if (!selecting) {
                IconButton(
                    onClick = { onEvent(StopDetailEvent.ToggleFavorite(row.key)) },
                    enabled = row.lineId.isNotBlank()
                ) {
                    FavoriteStarIcon(
                        isFavorite = row.isFavorite,
                        contentDescription = if (row.isFavorite) stringResource(Res.string.action_unfavorite) else stringResource(Res.string.action_favorite),
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------ 一起等进行中

private fun LazyListScope.watchHeader(watch: WatchTogetherUi, onEvent: (StopDetailEvent) -> Unit) {
    if (watch.isOnBoard) {
        item(key = "watch_boarded", contentType = "watch_hero") {
            HeroCard(
                kicker = stringResource(StopRes.string.stop_boarded_kicker),
                big = watch.boardedTitle,
                unit = null,
                detail = watch.boardedDetail
            )
        }
        return
    }
    val first = watch.orderedLines.firstOrNull()
    if (first != null) {
        item(key = "watch_hero", contentType = "watch_hero") {
            HeroCard(
                kicker = stringResource(StopRes.string.stop_first_arrives, first.lineName),
                big = first.arrival.value,
                unit = first.arrival.unit,
                detail = first.detail.ifBlank { first.arrival.detail }
            )
        }
    }
    item(key = "watch_add", contentType = "watch_add") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onEvent(StopDetailEvent.AddLine) }
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(TrackrIcons.Plus, contentDescription = null, tint = TrackrTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(StopRes.string.stop_add_line),
                color = TrackrTheme.colorScheme.primary,
                style = TrackrTheme.typography.bodyLarge
            )
        }
    }
}

@Composable
private fun HeroCard(kicker: String, big: String, unit: String?, detail: String) {
    val surfaceSpec = TrackrTheme.specs.surface
    val inverted = surfaceSpec.useInvertedHeroSurface
    val containerColor = if (inverted) TrackrTheme.colorScheme.inverseSurface else TrackrTheme.colorScheme.primary
    val contentColor = if (inverted) TrackrTheme.colorScheme.inverseOnSurface else TrackrTheme.colorScheme.onPrimary
    Surface(
        shape = RoundedCornerShape(surfaceSpec.cardCornerRadius),
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = kicker,
                style = if (inverted) TrackrTheme.typography.monoLabel else TrackrTheme.typography.labelLarge
            )
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 4.dp)) {
                Text(
                    text = big,
                    style = if (unit != null) {
                        TrackrTheme.typography.eta
                    } else {
                        TrackrTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold)
                    }
                )
                if (unit != null) {
                    Spacer(Modifier.width(4.dp))
                    Text(unit, style = TrackrTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 6.dp))
                }
            }
            if (detail.isNotBlank()) {
                Text(detail, style = TrackrTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
internal fun LineBadge(name: String, modifier: Modifier = Modifier) {
    if (name.isBlank()) return
    Surface(
        shape = TrackrTheme.shapes.small,
        color = TrackrTheme.colorScheme.primaryContainer,
        contentColor = TrackrTheme.colorScheme.onPrimaryContainer,
        modifier = modifier
    ) {
        Text(
            text = name,
            style = TrackrTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(min = 40.dp).padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

/** 右侧到站大字：数字 + 小单位，下面一行小字；颜色按 [ArrivalTone]。宽度由调用方限制，超了省略 */
@Composable
private fun ArrivalColumn(arrival: ArrivalDisplay, modifier: Modifier = Modifier) {
    val color = toneColor(arrival.tone)
    Column(modifier = modifier, horizontalAlignment = Alignment.End) {
        Row(verticalAlignment = Alignment.Bottom) {
            val numeric = arrival.unit != null
            Text(
                text = arrival.value,
                color = color,
                style = if (numeric) {
                    TrackrTheme.typography.eta.copy(fontSize = 24.sp, lineHeight = 28.sp)
                } else {
                    TrackrTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val unit = arrival.unit
            if (unit != null) {
                Spacer(Modifier.width(2.dp))
                Text(unit, color = color, style = TrackrTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
        if (arrival.detail.isNotBlank()) {
            Text(
                arrival.detail,
                style = TrackrTheme.typography.bodySmall,
                color = if (arrival.detailIsWarning) TrackrTheme.colors.warn else TrackrTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun toneColor(tone: ArrivalTone): Color = when (tone) {
    ArrivalTone.Go -> TrackrTheme.colors.go
    ArrivalTone.Warn -> TrackrTheme.colors.warn
    ArrivalTone.Mute -> TrackrTheme.colorScheme.onSurfaceVariant
    ArrivalTone.Normal -> TrackrTheme.colorScheme.onSurface
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = TrackrTheme.typography.bodySmall,
        color = TrackrTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)
    )
}

@Composable
private fun CenterMessage(padding: PaddingValues, content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) { content() }
    }
}
