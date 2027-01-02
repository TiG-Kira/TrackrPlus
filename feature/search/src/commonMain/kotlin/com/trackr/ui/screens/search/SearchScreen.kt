package com.trackr.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trackr.core.designsystem.component.EmptyStateView
import com.trackr.core.designsystem.resources.Res
import com.trackr.core.designsystem.resources.action_cancel
import com.trackr.core.designsystem.resources.action_clear
import com.trackr.core.designsystem.resources.ic_back
import com.trackr.core.designsystem.resources.ic_bus
import com.trackr.core.designsystem.resources.ic_chevron_right
import com.trackr.core.designsystem.resources.ic_close
import com.trackr.core.designsystem.resources.ic_place
import com.trackr.core.designsystem.resources.ic_search
import com.trackr.core.designsystem.theme.item
import com.trackr.core.designsystem.theme.monoLabel
import com.trackr.core.designsystem.ui.AlertDialog
import com.trackr.core.designsystem.ui.HorizontalDivider
import com.trackr.core.designsystem.ui.Icon
import com.trackr.core.designsystem.ui.LinearProgressIndicator
import com.trackr.core.designsystem.ui.SegmentedButton
import com.trackr.core.designsystem.ui.SegmentedButtonDefaults
import com.trackr.core.designsystem.ui.SingleChoiceSegmentedButtonRow
import com.trackr.core.designsystem.ui.Text
import com.trackr.core.designsystem.ui.TextButton
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.domain.math.RouteProjectionMath
import com.trackr.core.model.BusLineDirection
import com.trackr.core.model.NearbyStop
import com.trackr.core.model.TransitSearchResult
import com.trackr.feature.search.resources.Res as SearchRes
import com.trackr.feature.search.resources.search_clear_history_title
import com.trackr.feature.search.resources.search_direct_back
import com.trackr.feature.search.resources.search_direct_badge
import com.trackr.feature.search.resources.search_direct_empty
import com.trackr.feature.search.resources.search_direct_empty_hint
import com.trackr.feature.search.resources.search_direct_loading
import com.trackr.feature.search.resources.search_direct_note
import com.trackr.feature.search.resources.search_direct_open
import com.trackr.feature.search.resources.search_direct_ride
import com.trackr.feature.search.resources.search_direct_title
import com.trackr.feature.search.resources.search_direct_walk_alight
import com.trackr.feature.search.resources.search_direct_walk_board
import com.trackr.feature.search.resources.search_empty
import com.trackr.feature.search.resources.search_empty_hint
import com.trackr.feature.search.resources.search_hint
import com.trackr.feature.search.resources.search_mode_lines
import com.trackr.feature.search.resources.search_mode_places
import com.trackr.feature.search.resources.search_place_kind_poi
import com.trackr.feature.search.resources.search_place_kind_stop
import com.trackr.feature.search.resources.search_places_empty
import com.trackr.feature.search.resources.search_places_empty_hint
import com.trackr.feature.search.resources.search_places_hint
import com.trackr.feature.search.resources.search_places_section_lines
import com.trackr.feature.search.resources.search_places_section_pois
import com.trackr.feature.search.resources.search_places_section_stops
import com.trackr.feature.search.resources.search_recent
import com.trackr.ui.components.arrival.LineBadge
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults

/** 搜索页发给 Route 的事件（重构计划阶段 D：无状态 `XxxScreen(state, onEvent)`） */
sealed interface SearchEvent {
    data class QueryChanged(val query: String) : SearchEvent
    /** 离开搜索页时词非空：把当前词记进最近搜过 */
    data object Submit : SearchEvent
    /** 点了一个最近搜过的词：直接搜这个词 */
    data class HistoryClicked(val query: String) : SearchEvent
    data class RemoveHistory(val query: String) : SearchEvent
    data object ClearHistory : SearchEvent
    data class LineClicked(val direction: BusLineDirection) : SearchEvent
    data class StopClicked(val stop: NearbyStop) : SearchEvent
    /** 切换「线路 / 地点」搜索模式 */
    data class ModeChanged(val mode: SearchMode) : SearchEvent
    /** 点了地点搜索结果：相关线路直接进线路页，地点 / 公交站按当前位置推荐直达 */
    data class PlaceClicked(val place: PlaceSearchResult) : SearchEvent
    /** 点了直达推荐里的一条方案：进线路详情并高亮上 / 下车站 */
    data class DirectPlanClicked(val option: DirectRouteOption) : SearchEvent
    /** 关掉直达推荐面板，回到地点搜索结果 */
    data object DismissDirect : SearchEvent
    data object Back : SearchEvent
}

internal const val SEARCH_RESULT_LIST_TAG = "search_result_list"

/** 搜索模式切换条高度（内容顶部留白按它往下让） */
private val SearchModeBarHeight = 40.dp
private val SearchModeBarTopGap = 4.dp

/**
 * 搜索页：整页用 miuix 玻璃搜索浮层 [GlassSearchOverlay] 承载。
 * - 搜索框、取消按钮、顶部渐进模糊带都由浮层组件提供（进场展开动画、返回键关闭、键盘处理内置）。
 * - 搜索框下方是「线路 / 地点」模式切换。
 * - 线路模式：没输入时只显示最近搜过的词；有结果分「线路」「车站」段；没结果说清楚未找到什么。
 * - 地点模式：相关线路、公交站与地点；点地点后按当前位置推荐直达方案，点方案进线路详情。
 *
 * 浮层的输入框文字在组件内部维护，这里通过 [LaunchedEffect] 同步给 ViewModel；
 * 页面渲染仍以 ViewModel 下发的 [queryText]（[SearchUiState.searchQuery]）为准，两处一致才不出鬼影。
 */
@Composable
fun SearchScreen(
    state: SearchUiState,
    /**
     * ViewModel 当前生效的搜索词（Compose 快照状态）。渲染判定用它；
     * 浮层输入框的实时文字由组件自己维护、经 [SearchEvent.QueryChanged] 回流到这里。
     */
    queryText: String,
    onEvent: (SearchEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    // 搜索框胶囊底下与第一条结果之间留的缝：结果滚过这条缝时，搜索框从纯色切玻璃材质
    val resultTopGap = 12.dp
    val density = LocalDensity.current
    // 搜索框胶囊的底边（状态栏 + 胶囊高度 + 上下留白）
    val statusInsets = WindowInsets.statusBars
    val pillBottomPadding = remember(density, statusInsets) {
        with(density) { statusInsets.getTop(this).toDp() } +
            GlassSearchOverlayDefaults.BarHeight +
            GlassSearchOverlayDefaults.VerticalPadding * 2
    }
    // 搜索浮层顶部渐进模糊带会从胶囊下方再向下探出一段（ProgressiveBlurOverhang），
    // 模式切换条必须放在整条模糊带之下，否则滚动后会被顶部模糊效果盖住。
    val blurBandBottom = pillBottomPadding + GlassSearchOverlayDefaults.ProgressiveBlurOverhang
    val contentTopPadding = blurBandBottom + SearchModeBarTopGap + SearchModeBarHeight + resultTopGap
    val hintRes = if (state.searchMode == SearchMode.Places) SearchRes.string.search_places_hint else SearchRes.string.search_hint

    GlassSearchOverlay(
        expanded = true,
        onDismissRequest = {
            if (state.directTargetName != null) {
                // 直达推荐面板打开时，返回 / 取消先退回地点搜索结果
                onEvent(SearchEvent.DismissDirect)
            } else {
                // 带词离开时记进最近搜过
                if (queryText.isNotBlank()) onEvent(SearchEvent.Submit)
                onEvent(SearchEvent.Back)
            }
        },
        label = stringResource(hintRes, state.currentCity.cityName),
        scrollMaterialThreshold = resultTopGap,
        scrollOffset = {
            if (listState.firstVisibleItemIndex > 0) Float.MAX_VALUE
            else listState.firstVisibleItemScrollOffset.toFloat()
        },
        modifier = modifier,
    ) { query ->
        // 浮层输入框的实时文字 → ViewModel（组字期间 ViewModel 端不会回写覆盖）
        LaunchedEffect(query) { onEvent(SearchEvent.QueryChanged(query)) }

        val result = state.searchResult
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.directTargetName != null -> DirectRoutesView(
                    targetName = state.directTargetName,
                    options = state.directOptions,
                    isLoading = state.isRecommending,
                    searched = state.directSearched,
                    contentTopPadding = contentTopPadding,
                    onBack = { onEvent(SearchEvent.DismissDirect) },
                    onEvent = onEvent
                )

                queryText.isBlank() -> SearchHistoryView(
                    history = state.searchHistory,
                    onEvent = onEvent,
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(top = contentTopPadding, start = 16.dp, end = 16.dp, bottom = 16.dp)
                )

                state.searchMode == SearchMode.Places -> {
                    val places = state.places
                    val searchedCurrent = state.placeSearchKeyword == queryText.trim()
                    when {
                        !state.isSearchingPlaces && searchedCurrent && places.isEmpty() -> EmptyStateView(
                            message = stringResource(SearchRes.string.search_places_empty, queryText.trim()),
                            subMessage = stringResource(SearchRes.string.search_places_empty_hint),
                            icon = vectorResource(Res.drawable.ic_place),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = contentTopPadding)
                        )

                        else -> {
                            PlaceResultList(
                                places = places,
                                contentTopPadding = contentTopPadding,
                                listState = listState,
                                onEvent = onEvent
                            )
                            if (state.isSearchingPlaces) {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = contentTopPadding - resultTopGap)
                                )
                            }
                        }
                    }
                }

                !state.isSearching && result != null && result.lines.isEmpty() && result.stops.isEmpty() -> EmptyStateView(
                    message = stringResource(SearchRes.string.search_empty, queryText.trim()),
                    subMessage = stringResource(SearchRes.string.search_empty_hint),
                    icon = vectorResource(Res.drawable.ic_search),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = contentTopPadding)
                )

                else -> {
                    SearchResultList(
                        result = result,
                        contentTopPadding = contentTopPadding,
                        listState = listState,
                        onEvent = onEvent
                    )
                    if (state.isSearching) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = contentTopPadding - resultTopGap)
                        )
                    }
                }
            }

            SearchModeBar(
                selected = state.searchMode,
                onSelect = { mode -> onEvent(SearchEvent.ModeChanged(mode)) },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(
                        top = blurBandBottom + SearchModeBarTopGap,
                        start = 16.dp,
                        end = 16.dp
                    )
            )
        }
    }
}

/** 搜索框下方的「线路 / 地点」模式切换（沿用 miuix 分段按钮，不另造一套样式） */
@Composable
private fun SearchModeBar(
    selected: SearchMode,
    onSelect: (SearchMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        SearchMode.Lines to stringResource(SearchRes.string.search_mode_lines),
        SearchMode.Places to stringResource(SearchRes.string.search_mode_places)
    )
    SingleChoiceSegmentedButtonRow(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = SearchModeBarHeight),
        space = 8.dp
    ) {
        items.forEachIndexed { index, (mode, label) ->
            SegmentedButton(
                selected = mode == selected,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, items.size),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = SearchModeBarHeight),
                colors = SegmentedButtonDefaults.colors(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                label = {
                    Text(
                        text = label,
                        style = TrackrTheme.typography.labelLarge,
                        maxLines = 1
                    )
                }
            )
        }
    }
}

/** 地点搜索结果：相关线路、地点、公交站三段，点地点 → 直达推荐，点相关线路 → 线路详情 */
@Composable
private fun PlaceResultList(
    places: List<PlaceSearchResult>,
    contentTopPadding: Dp,
    listState: LazyListState,
    onEvent: (SearchEvent) -> Unit
) {
    val lines = remember(places) { places.filter { it.kind == PlaceKind.Line } }
    val pois = remember(places) { places.filter { it.kind == PlaceKind.Poi } }
    val stops = remember(places) { places.filter { it.kind == PlaceKind.Stop } }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag(SEARCH_RESULT_LIST_TAG),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentTopPadding,
            bottom = 24.dp
        )
    ) {
        if (lines.isNotEmpty()) {
            item(key = "places_header_lines", contentType = SearchRow.CONTENT_TYPE_HEADER) {
                SectionHeader(stringResource(SearchRes.string.search_places_section_lines))
            }
            itemsIndexed(
                items = lines,
                key = { index, place -> "place_line_${index}_${place.key}" },
                contentType = { _, _ -> SearchRow.CONTENT_TYPE_LINE }
            ) { index, place ->
                PlaceRow(
                    place = place,
                    position = positionOf(index, lines.size),
                    onClick = { onEvent(SearchEvent.PlaceClicked(place)) }
                )
            }
        }
        if (pois.isNotEmpty()) {
            item(key = "places_header_pois", contentType = SearchRow.CONTENT_TYPE_HEADER) {
                SectionHeader(stringResource(SearchRes.string.search_places_section_pois))
            }
            itemsIndexed(
                items = pois,
                key = { index, place -> "place_poi_${index}_${place.key}" },
                contentType = { _, _ -> SearchRow.CONTENT_TYPE_STOP }
            ) { index, place ->
                PlaceRow(
                    place = place,
                    position = positionOf(index, pois.size),
                    onClick = { onEvent(SearchEvent.PlaceClicked(place)) }
                )
            }
        }
        if (stops.isNotEmpty()) {
            item(key = "places_header_stops", contentType = SearchRow.CONTENT_TYPE_HEADER) {
                SectionHeader(stringResource(SearchRes.string.search_places_section_stops))
            }
            itemsIndexed(
                items = stops,
                key = { index, place -> "place_stop_${index}_${place.key}" },
                contentType = { _, _ -> SearchRow.CONTENT_TYPE_STOP }
            ) { index, place ->
                PlaceRow(
                    place = place,
                    position = positionOf(index, stops.size),
                    onClick = { onEvent(SearchEvent.PlaceClicked(place)) }
                )
            }
        }
    }
}

@Composable
private fun PlaceRow(
    place: PlaceSearchResult,
    position: RowPosition,
    onClick: () -> Unit
) {
    val dimens = TrackrTheme.dimens
    ResultRow(position = position, onClick = onClick) {
        when (place.kind) {
            PlaceKind.Line -> {
                LineBadge(place.name)
                TwoLineText(title = place.detail, subtitle = "", modifier = Modifier.weight(1f))
            }

            PlaceKind.Stop, PlaceKind.Poi -> {
                Icon(
                    imageVector = vectorResource(
                        if (place.kind == PlaceKind.Stop) Res.drawable.ic_bus else Res.drawable.ic_place
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = TrackrTheme.colorScheme.onSurfaceVariant
                )
                val kindLabel = stringResource(
                    if (place.kind == PlaceKind.Stop) SearchRes.string.search_place_kind_stop
                    else SearchRes.string.search_place_kind_poi
                )
                val subtitle = if (place.detail.isBlank()) kindLabel else "$kindLabel：${place.detail}"
                TwoLineText(title = place.name, subtitle = subtitle, modifier = Modifier.weight(1f))
                val distance = RouteProjectionMath.formatDistanceText(place.distanceMeters)
                if (distance.isNotEmpty()) {
                    Text(
                        text = distance,
                        style = TrackrTheme.typography.monoLabel,
                        color = TrackrTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Chevron()
    }
}

/** 直达推荐面板：从当前位置到目标的直达方案列表 */
@Composable
private fun DirectRoutesView(
    targetName: String,
    options: List<DirectRouteOption>,
    isLoading: Boolean,
    searched: Boolean,
    contentTopPadding: Dp,
    onBack: () -> Unit,
    onEvent: (SearchEvent) -> Unit
) {
    val dimens = TrackrTheme.dimens
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(SEARCH_RESULT_LIST_TAG),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentTopPadding,
            bottom = 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(dimens.spaceM)
    ) {
        item(key = "direct_back", contentType = "direct_back") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onBack,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = vectorResource(Res.drawable.ic_back),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(SearchRes.string.search_direct_back))
                }
            }
        }
        item(key = "direct_title", contentType = "direct_title") {
            Column {
                Text(
                    text = stringResource(SearchRes.string.search_direct_title, targetName),
                    style = TrackrTheme.typography.titleSmall,
                    color = TrackrTheme.colorScheme.onSurface
                )
                if (isLoading) {
                    Text(
                        text = stringResource(SearchRes.string.search_direct_loading),
                        style = TrackrTheme.typography.bodySmall,
                        color = TrackrTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
        if (!isLoading && searched && options.isEmpty()) {
            item(key = "direct_empty", contentType = "direct_empty") {
                Column(verticalArrangement = Arrangement.spacedBy(dimens.spaceS)) {
                    Text(
                        text = stringResource(SearchRes.string.search_direct_empty, targetName),
                        style = TrackrTheme.typography.item,
                        color = TrackrTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(SearchRes.string.search_direct_empty_hint),
                        style = TrackrTheme.typography.bodySmall,
                        color = TrackrTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        items(
            items = options,
            key = { option -> "direct:${option.source.name}:${option.lineId}" },
            contentType = { "direct_option" }
        ) { option ->
            DirectRouteCard(
                option = option,
                targetName = targetName,
                onClick = { onEvent(SearchEvent.DirectPlanClicked(option)) }
            )
        }
        if (!isLoading && options.isNotEmpty()) {
            item(key = "direct_note", contentType = "direct_note") {
                Text(
                    text = stringResource(SearchRes.string.search_direct_note),
                    style = TrackrTheme.typography.bodySmall,
                    color = TrackrTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DirectRouteCard(
    option: DirectRouteOption,
    targetName: String,
    onClick: () -> Unit
) {
    val dimens = TrackrTheme.dimens
    val shape = RoundedCornerShape(TrackrTheme.specs.surface.cardCornerRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(TrackrTheme.colorScheme.surfaceContainer, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = dimens.spaceL, vertical = dimens.spaceM),
        verticalArrangement = Arrangement.spacedBy(dimens.spaceXs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimens.spaceM)
        ) {
            LineBadge(option.lineName)
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(SearchRes.string.search_direct_badge),
                style = TrackrTheme.typography.labelMedium,
                color = TrackrTheme.colorScheme.primary
            )
        }
        Text(
            text = stringResource(
                SearchRes.string.search_direct_walk_board,
                RouteProjectionMath.formatDistanceText(option.walkBoardMeters),
                option.boardStopName
            ),
            style = TrackrTheme.typography.bodyMedium,
            color = TrackrTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(
                SearchRes.string.search_direct_ride,
                option.stopCount,
                option.alightStopName
            ),
            style = TrackrTheme.typography.bodyMedium,
            color = TrackrTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(
                SearchRes.string.search_direct_walk_alight,
                RouteProjectionMath.formatDistanceText(option.walkAlightMeters),
                targetName
            ),
            style = TrackrTheme.typography.bodyMedium,
            color = TrackrTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier.padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = stringResource(SearchRes.string.search_direct_open),
                style = TrackrTheme.typography.labelLarge,
                color = TrackrTheme.colorScheme.primary
            )
            Icon(
                imageVector = vectorResource(Res.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = TrackrTheme.colorScheme.primary
            )
        }
    }
}

/** 没输入时：最近搜过的词 */
@Composable
private fun SearchHistoryView(
    history: List<String>,
    onEvent: (SearchEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    if (history.isEmpty()) return
    val dimens = TrackrTheme.dimens
    var showClearDialog by rememberSaveable { mutableStateOf(false) }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(SearchRes.string.search_clear_history_title)) },
            confirmButton = {
                TextButton(onClick = {
                    showClearDialog = false
                    onEvent(SearchEvent.ClearHistory)
                }) {
                    Text(stringResource(Res.string.action_clear), color = TrackrTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text(stringResource(Res.string.action_cancel)) }
            }
        )
    }

    Column(
        modifier = modifier.padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(SearchRes.string.search_recent),
                style = TrackrTheme.typography.titleSmall,
                color = TrackrTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { showClearDialog = true }) { Text(stringResource(Res.string.action_clear)) }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(dimens.spaceS),
            verticalArrangement = Arrangement.spacedBy(dimens.spaceS)
        ) {
            history.forEach { word ->
                HistoryChip(
                    word = word,
                    onClick = { onEvent(SearchEvent.HistoryClicked(word)) },
                    onRemove = { onEvent(SearchEvent.RemoveHistory(word)) }
                )
            }
        }
    }
}

/**
 * 最近搜过的一个词：点字填进去搜，点 × 删掉这个词。
 * 字和 × 是两个并排的点击区（不用 InputChip 里套可点图标：小图标的点击区会被放大到 48dp，
 * 点在字的右半边也会删掉词）。
 */
@Composable
private fun HistoryChip(word: String, onClick: () -> Unit, onRemove: () -> Unit) {
    val dimens = TrackrTheme.dimens
    val shape = TrackrTheme.shapes.small
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(shape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .clickable(onClick = onClick)
                .padding(start = dimens.spaceM, end = dimens.spaceXs),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = word,
                style = TrackrTheme.typography.labelLarge,
                color = TrackrTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(40.dp)
                .clickable(onClick = onRemove)
                .semantics { contentDescription = "删除 $word" },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = vectorResource(Res.drawable.ic_close),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = TrackrTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SearchResultList(
    result: TransitSearchResult?,
    contentTopPadding: Dp,
    listState: LazyListState,
    onEvent: (SearchEvent) -> Unit
) {
    val rows = remember(result) { searchRows(result) }
    val dimens = TrackrTheme.dimens
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag(SEARCH_RESULT_LIST_TAG),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentTopPadding,
            bottom = 24.dp
        )
    ) {
        items(items = rows, key = { it.key }, contentType = { it.contentType }) { row ->
            when (row) {
                is SearchRow.Header -> SectionHeader(row.title)
                is SearchRow.LineDirection -> LineDirectionRow(row, onClick = { onEvent(SearchEvent.LineClicked(row.direction)) })
                is SearchRow.Stop -> StopRow(row, onClick = { onEvent(SearchEvent.StopClicked(row.stop)) })
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    val dimens = TrackrTheme.dimens
    Text(
        text = title,
        style = TrackrTheme.typography.labelLarge,
        color = TrackrTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = dimens.spaceXs, top = 16.dp, bottom = 8.dp)
    )
}

@Composable
private fun LineDirectionRow(row: SearchRow.LineDirection, onClick: () -> Unit) {
    ResultRow(position = row.position, onClick = onClick) {
        LineBadge(row.lineName)
        TwoLineText(title = row.title, subtitle = row.detail, modifier = Modifier.weight(1f))
        Chevron()
    }
}

@Composable
private fun StopRow(row: SearchRow.Stop, onClick: () -> Unit) {
    ResultRow(position = row.position, onClick = onClick) {
        TwoLineText(title = row.stop.name, subtitle = row.lineNames, modifier = Modifier.weight(1f))
        if (row.distance.isNotEmpty()) {
            Text(
                text = row.distance,
                style = TrackrTheme.typography.monoLabel,
                color = TrackrTheme.colorScheme.onSurfaceVariant
            )
        }
        Chevron()
    }
}

/** 一段里的一行：同一段的行连成一张卡（首行上圆角、末行下圆角，中间分隔线） */
@Composable
private fun ResultRow(
    position: RowPosition,
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit
) {
    val dimens = TrackrTheme.dimens
    val shape = rowShape(RoundedCornerShape(TrackrTheme.specs.surface.cardCornerRadius), position)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(TrackrTheme.colorScheme.surfaceContainer, shape)
    ) {
        if (position == RowPosition.Middle || position == RowPosition.Last) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = dimens.spaceL),
                color = TrackrTheme.colorScheme.surfaceVariant
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = dimens.spaceL, vertical = dimens.spaceM),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimens.spaceM),
            content = content
        )
    }
}

private fun rowShape(card: CornerBasedShape, position: RowPosition): Shape = when (position) {
    RowPosition.Single -> card
    RowPosition.First -> card.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize)
    RowPosition.Last -> card.copy(topStart = ZeroCornerSize, topEnd = ZeroCornerSize)
    RowPosition.Middle -> RectangleShape
}

@Composable
private fun TwoLineText(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = TrackrTheme.typography.item,
            color = TrackrTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle.isNotEmpty()) {
            Text(
                text = subtitle,
                style = TrackrTheme.typography.bodySmall,
                color = TrackrTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun Chevron() {
    Icon(
        imageVector = vectorResource(Res.drawable.ic_chevron_right),
        contentDescription = null,
        tint = TrackrTheme.colorScheme.onSurfaceVariant
    )
}
