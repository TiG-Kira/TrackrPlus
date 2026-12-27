package com.trackr.ui.screens.metro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import com.trackr.core.designsystem.component.FullscreenErrorView
import com.trackr.core.designsystem.component.FullscreenLoadingView
import com.trackr.core.designsystem.component.TrackrSurfaceCard
import com.trackr.core.designsystem.component.dashboard.DashTop
import com.trackr.core.designsystem.resources.Res
import com.trackr.core.designsystem.resources.action_back
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.theme.busColors
import com.trackr.core.designsystem.ui.Icon
import com.trackr.core.designsystem.ui.Scaffold
import com.trackr.core.designsystem.ui.Surface
import com.trackr.core.designsystem.ui.Text
import com.trackr.core.designsystem.ui.TopAppBarDefaults
import com.trackr.core.designsystem.ui.TrackrSymbolIcons
import com.trackr.core.model.BusStop
import com.trackr.core.model.MetroLine
import com.trackr.core.model.MetroLineSchedule
import com.trackr.core.model.MetroPrediction
import com.trackr.core.model.MetroTimeSource
import com.trackr.ui.components.common.TrackrMiuixTopBar as TopAppBar
import com.trackr.ui.components.common.TrackrPullToRefreshBox
import com.trackr.feature.route.resources.Res as RouteRes
import com.trackr.feature.route.resources.metro_dynamic_hint
import com.trackr.feature.route.resources.metro_in_service
import com.trackr.feature.route.resources.metro_line_missing
import com.trackr.feature.route.resources.metro_loading
import com.trackr.feature.route.resources.metro_out_of_service
import com.trackr.feature.route.resources.metro_prediction_tag
import com.trackr.feature.route.resources.metro_prediction_title
import com.trackr.feature.route.resources.metro_ride_minutes
import com.trackr.feature.route.resources.metro_schedule_loading
import com.trackr.feature.route.resources.metro_static_hint
import com.trackr.feature.route.resources.metro_stop_count
import com.trackr.feature.route.resources.metro_towards
import com.trackr.feature.route.resources.metro_untrackable
import com.trackr.feature.route.resources.metro_hours
import com.trackr.ui.components.routeRailItems
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.glass.GlassIconButton

/**
 * 单条地铁线路详情：整页对齐公交线路详情（`LineDetailScreen`）——
 * 顶栏大标题 + 方向行（起终点 · 运营时间 · 站数）+ 主卡（运营时刻预测）+ 竖排走向条
 * （与公交页共用 `:core:ui` 的 [routeRailItems]），站行右侧放「从首站到本站约 N 分钟」胶囊；
 * 下拉刷新重拉地铁图与时刻表。不画地理轨迹图（非轨迹）。时刻表动态优先，失败回落静态并标注。
 */
@Composable
fun MetroLineDetailScreen(
    viewModel: MetroViewModel,
    cityName: String,
    lineId: String,
    lineNameFromNav: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.lines.collectAsState()
    val schedules by viewModel.schedules.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    // 先按 id（列表页点进来），再按名字（路线规划 / 路线详情点高德地铁段时只有线路名）
    val line = viewModel.findLine(state, cityName, lineId, lineNameFromNav)
    val schedule = line?.let { schedules[it.id] }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    // 从路线规划 / 路线详情直接点进来时本城地铁图还没拉过：补一次（每个城市只触发一次）
    LaunchedEffect(cityName) { viewModel.ensureLoaded(cityName) }

    // 进入线路详情即加载运营时刻表（动态优先，失败回落静态）
    LaunchedEffect(lineId, line?.name) { line?.let { viewModel.loadSchedule(cityName, it) } }

    val title = line?.name ?: lineNameFromNav.ifBlank { "地铁线路" }
    val lineColor = line?.let { parseHexColor(it.colorHex) } ?: TrackrTheme.colorScheme.primary

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = TrackrTheme.colorScheme.surface,
        topBar = {
            TrackrTheme.kit.topBar.Render(
                bento = {
                    DashTop(
                        title = title,
                        subtitle = line?.toStopName?.takeIf { it.isNotBlank() }
                            ?.let { stringResource(RouteRes.string.metro_towards, it) }.orEmpty(),
                        back = onBack,
                        matrix = true,
                    )
                },
                classic = {
                    TopAppBar(
                        largeTitle = title,
                        navigationIcon = {
                            GlassIconButton(onClick = onBack) {
                                Icon(
                                    imageVector = TrackrSymbolIcons.Back,
                                    contentDescription = stringResource(Res.string.action_back)
                                )
                            }
                        },
                        scrollBehavior = scrollBehavior,
                        transparentBand = true,
                    )
                }
            )
        }
    ) { innerPadding ->
        val cityLoading = state is MetroViewModel.UiState.Idle || state is MetroViewModel.UiState.Loading
        when {
            // 城市地铁图还没到：整屏加载
            line == null && cityLoading -> FullscreenLoadingView(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                message = stringResource(RouteRes.string.metro_loading)
            )

            // 到了但找不到这条线（数据源里没这条 / 名字对不上）：整屏错误 + 重试
            line == null -> FullscreenErrorView(
                errorMessage = (state as? MetroViewModel.UiState.Error)?.message
                    ?: stringResource(RouteRes.string.metro_line_missing),
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                onRetry = { viewModel.refresh(cityName) }
            )

            else -> TrackrPullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { viewModel.refresh(cityName, line) },
                // 委派顶栏折叠：下拉刷新容器接管手势后按 miuix 链路转给顶栏，
                // 否则收起后的顶栏再也收不到向下手势（无法再展开，与线路详情页同款）
                topAppBarScrollBehavior = scrollBehavior,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
            ) {
                val stops = remember(line) { line.toRailStops() }
                Column(modifier = Modifier.fillMaxSize()) {
                    MetroDirectionHeader(line = line, schedule = schedule)
                    MetroScheduleCard(
                        line = line,
                        schedule = schedule,
                        lineColor = lineColor,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        // 底部 = 系统导航栏（Scaffold 已算进 innerPadding）
                        contentPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding() + 16.dp)
                    ) {
                        routeRailItems(
                            stops = stops,
                            busesByOrder = emptyMap(),
                            // 地铁没有「候车站」和在途车辆：站行不参与选中，也不画点击态
                            selectedOrder = null,
                            selectedBusId = null,
                            onSelectStop = null,
                            onSelectBus = {},
                            stationTrailing = { stop ->
                                MetroRideChip(prediction = viewModel.predictionFor(line.id, stop.order - 1))
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * 高德地铁站 → 走向条用的站模型。站序与高德一致（1-based 连续）；
 * 换乘关系里含本站所属线路自身，映射到 [BusStop.metroTransfers] 时要去掉本线，否则本线会当成换乘线画出来。
 */
private fun MetroLine.toRailStops(): List<BusStop> {
    val ownLineId = id
    return stations.map { station ->
        BusStop(
            stopId = station.id,
            name = station.name,
            order = station.order,
            metroTransfers = station.transfers.filterNot { it.lineId == ownLineId }
        )
    }
}

/** 「起终点 → 」+「运营 06:30–23:00 · 共 24 站」。只读静态与时刻表，轮询时不重组 */
@Composable
private fun MetroDirectionHeader(line: MetroLine, schedule: MetroLineSchedule?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "${line.fromStopName} → ${line.toStopName}",
            style = TrackrTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = TrackrTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        val meta = listOfNotNull(
            metroOperatingHours(line, schedule)?.let { stringResource(RouteRes.string.metro_hours, it) },
            stringResource(RouteRes.string.metro_stop_count, line.stations.size)
        ).joinToString(" · ")
        Text(
            text = meta,
            fontSize = 13.sp,
            color = TrackrTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 方向行的运营时间：高德地铁图没给首末班时，取时刻表当天的首末班
 * （和主卡同源，没数据就不出这一段，不编时间）。
 */
@Composable
private fun metroOperatingHours(line: MetroLine, schedule: MetroLineSchedule?): String? {
    line.hours.takeIf { it.isNotBlank() }?.let { return it }
    val s = schedule ?: return null
    val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    val dayOfWeek = now.dayOfWeek.ordinal + 1
    val first = s.firstAt(dayOfWeek).ifBlank { s.firstTrain.firstOrNull().orEmpty() }
    val last = s.lastAt(dayOfWeek).ifBlank { s.lastTrain.firstOrNull().orEmpty() }
    if (first.isBlank() || last.isBlank()) return null
    return "$first–$last"
}

/** 主卡：运营时刻预测（预测标签 + 首末班 / 全程用时 + 运营状态 + 来源标注），对齐公交页主卡容器 */
@Composable
private fun MetroScheduleCard(
    line: MetroLine,
    schedule: MetroLineSchedule?,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    TrackrSurfaceCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(shape = RoundedCornerShape(4.dp), color = lineColor) {
                    Text(
                        text = stringResource(RouteRes.string.metro_prediction_tag),
                        color = Color.White,
                        style = TrackrTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = stringResource(RouteRes.string.metro_prediction_title),
                    style = TrackrTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            when {
                schedule == null -> Text(
                    text = stringResource(RouteRes.string.metro_schedule_loading),
                    style = TrackrTheme.typography.bodySmall,
                    color = TrackrTheme.colorScheme.onSurfaceVariant
                )

                !schedule.hasSchedule -> Text(
                    text = stringResource(RouteRes.string.metro_untrackable),
                    style = TrackrTheme.typography.bodySmall,
                    color = TrackrTheme.colorScheme.error
                )

                else -> {
                    Text(text = cardPredictionOf(schedule, line), style = TrackrTheme.typography.bodyMedium)
                    predictionInService(schedule)?.let { inService ->
                        Text(
                            text = stringResource(
                                if (inService) RouteRes.string.metro_in_service else RouteRes.string.metro_out_of_service
                            ),
                            style = TrackrTheme.typography.bodySmall,
                            color = if (inService) lineColor else TrackrTheme.colorScheme.error
                        )
                    }
                    Text(
                        text = stringResource(
                            if (schedule.source == MetroTimeSource.DYNAMIC) RouteRes.string.metro_dynamic_hint
                            else RouteRes.string.metro_static_hint
                        ),
                        style = TrackrTheme.typography.bodySmall,
                        color = TrackrTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** 用当前时刻给信息卡生成一句预测（首末班取周一，站间用时取全程） */
@Composable
private fun cardPredictionOf(schedule: MetroLineSchedule, line: MetroLine): String {
    val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    val first = schedule.firstAt((now.dayOfWeek.ordinal + 1)).ifBlank { schedule.firstTrain.firstOrNull().orEmpty() }
    val last = schedule.lastAt((now.dayOfWeek.ordinal + 1)).ifBlank { schedule.lastTrain.firstOrNull().orEmpty() }
    val totalSec = schedule.rideSecondsByStop.lastOrNull() ?: 0
    val mins = if (totalSec > 0) (totalSec + 59) / 60 else null
    return buildString {
        if (first.isNotBlank() && last.isNotBlank()) append("首班 $first · 末班 $last")
        mins?.let { if (isNotEmpty()) append(" · "); append("全程约 $it 分钟") }
    }
}

/** 当前是否在运营时段内（按当天首末班粗判）；无时刻数据返回 null 不显示 */
@Composable
private fun predictionInService(schedule: MetroLineSchedule): Boolean? {
    val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    val first = schedule.firstAt((now.dayOfWeek.ordinal + 1))
    val last = schedule.lastAt((now.dayOfWeek.ordinal + 1))
    fun parse(v: String): Int? {
        val p = v.split(":")
        return if (p.size == 2) (p[0].toIntOrNull()?.times(60) ?: 0) + (p[1].toIntOrNull() ?: 0) else null
    }
    val f = parse(first)
    val l = parse(last)
    return if (f != null && l != null) (now.hour * 60 + now.minute) in f..l else null
}

/** 站行右侧的乘车用时胶囊（与公交页到站车辆标签同一位置）：从首站到本站的静态时长，没有数据就不画 */
@Composable
private fun MetroRideChip(prediction: MetroPrediction?) {
    val minutes = prediction?.rideMinutes ?: return
    val chipColors = TrackrTheme.busColors
    Surface(
        shape = TrackrTheme.shapes.small,
        color = chipColors.busChipContainer,
        modifier = Modifier.padding(start = 4.dp)
    ) {
        Text(
            text = stringResource(RouteRes.string.metro_ride_minutes, minutes),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = chipColors.busChipContent,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        )
    }
}
