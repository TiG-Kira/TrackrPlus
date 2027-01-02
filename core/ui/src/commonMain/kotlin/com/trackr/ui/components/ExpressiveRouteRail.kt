package com.trackr.ui.components

import com.trackr.core.designsystem.component.dashboard.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.ui.Surface
import com.trackr.core.designsystem.ui.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackr.core.designsystem.rail.RouteRailArrowArm
import com.trackr.core.designsystem.rail.RouteRailArrowGap
import com.trackr.core.designsystem.rail.RouteRailArrowSpread
import com.trackr.core.designsystem.rail.RouteRailArrowStrokeWidth
import com.trackr.core.designsystem.rail.RouteRailStrokeWidth
import com.trackr.core.designsystem.theme.BusSemanticColors
import com.trackr.core.designsystem.theme.busColors
import com.trackr.core.designsystem.theme.monoLabel
import com.trackr.core.model.BusStop
import com.trackr.core.model.LiveBus
import com.trackr.core.model.RouteRailStyle
import com.trackr.core.model.sanitizePlateOrFleetNo
import com.trackr.core.ui.resources.Res as UiRes
import com.trackr.core.ui.resources.ui_line_arrived
import com.trackr.core.ui.resources.ui_line_rail_alight
import com.trackr.core.ui.resources.ui_line_rail_bus
import com.trackr.core.ui.resources.ui_line_rail_end
import com.trackr.core.ui.resources.ui_line_rail_start
import com.trackr.core.ui.resources.ui_line_rail_waiting
import org.jetbrains.compose.resources.stringResource

// 第 20 步：挪到 commonMain，只保留纵向时间轴（横向走向条与 RouteRailLayoutMode 已删除）

/**
 * 车牌简写转换函数：
 * 车牌号（如“桂K03853D”）在窄列宽走向条上提取核心号码（如“3853”），自编号（如“430”）保留；
 * 若无有效车牌/自编号则显示“在途”。
 */
fun formatBusChipShortText(plateOrFleetNo: String): String {
    val clean = sanitizePlateOrFleetNo(plateOrFleetNo)
    if (clean.isBlank()) return "在途"
    val hasChinese = clean.any { it in '\u4e00'..'\u9fa5' }
    return if (hasChinese) {
        val alphanum = clean.filter { it.isLetterOrDigit() }
        val suffix = alphanum.dropWhile { it.isLetter() }
        suffix.trimStart('0').ifEmpty { clean }
    } else {
        clean
    }
}

/**
 * 纵向时间轴实时公交走向条（普通 Column 版，站点不多或外层不需要懒加载时用）
 *
 * - 候车站呼吸高亮胶囊与「候车中」标签，条件停靠站空心描边节点
 * - 每站右侧展示停靠/接近本站的车辆小标签
 * - 外层是 LazyColumn 时请改用 [routeRailItems]
 */
@Composable
fun ExpressiveRouteRail(
    stops: List<BusStop>,
    buses: List<LiveBus>,
    selectedStop: BusStop?,
    selectedBusId: String? = null,
    onSelectStop: (BusStop) -> Unit,
    onSelectBus: (LiveBus) -> Unit,
    modifier: Modifier = Modifier,
    /** 下车站站序（路线规划 / 直达推荐进来时有）；走向条据此高亮下车站 */
    alightStopOrder: Int? = null
) {
    if (stops.isEmpty()) return

    // 循环前一次性对车辆按站序分组，实现 O(1) 查找并避免在 50+ 站点循环中重复 filter 与 remember 槽位开销
    val busesByOrder = remember(buses) {
        buses.groupBy { it.order }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            // 行内自身再留 8dp：内容左缘落在标准 16dp 页面留白上，选中行高亮从 8dp 起
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        stops.indices.forEach { index ->
            val stop = stops[index]
            RouteRailStopItem(
                stop = stop,
                prevOrder = if (index > 0) stops[index - 1].order else null,
                nextOrder = if (index < stops.lastIndex) stops[index + 1].order else null,
                isFirst = index == 0,
                isLast = index == stops.lastIndex,
                hasArrow = index % 3 == 0,
                stationBuses = busesByOrder[stop.order].orEmpty(),
                selectedOrder = selectedStop?.order,
                alightOrder = alightStopOrder,
                onSelectStop = onSelectStop,
                onSelectBus = onSelectBus
            )
        }
    }
}

/**
 * 纵向时间轴走向条的 LazyList 版：一站一个 item（站行 + 到下一站的轨道段），
 * 让整页 LazyColumn 只组合可见站点。
 *
 * @param busesByOrder 车辆按 [LiveBus.order] 分组（调用方 remember 好再传）
 * @param selectedOrder 候车站站序，null 视为未选（轨道全绿）
 */
fun LazyListScope.routeRailItems(
    stops: List<BusStop>,
    busesByOrder: Map<Int, List<LiveBus>>,
    selectedOrder: Int? = null,
    selectedBusId: String? = null,
    /** 选站回调；null = 这条走向条不接受选站（地铁详情没有候车站概念，行不可点） */
    onSelectStop: ((BusStop) -> Unit)?,
    onSelectBus: (LiveBus) -> Unit,
    /** 站行右侧、车辆标签位置的附加内容（地铁详情放到站预测胶囊）；默认不画 */
    stationTrailing: @Composable (BusStop) -> Unit = {},
    /** 下车站站序（路线规划 / 直达推荐进来时有）；走向条据此高亮下车站 */
    alightOrder: Int? = null
) {
    items(
        count = stops.size,
        // 按下标做 key：个别数据源的站表可能有重复站序，用站序做 key 会让 LazyColumn 崩溃
        key = { index -> "rail_$index" },
        contentType = { "rail_stop" }
    ) { index ->
        val stop = stops[index]
        RouteRailStopItem(
            stop = stop,
            prevOrder = if (index > 0) stops[index - 1].order else null,
            nextOrder = if (index < stops.lastIndex) stops[index + 1].order else null,
            isFirst = index == 0,
            isLast = index == stops.lastIndex,
            hasArrow = index % 3 == 0,
            stationBuses = busesByOrder[stop.order].orEmpty(),
            selectedOrder = selectedOrder,
            alightOrder = alightOrder,
            onSelectStop = onSelectStop,
            onSelectBus = onSelectBus,
            stationTrailing = stationTrailing,
            // 与 [ExpressiveRouteRail] 一致：外层 8dp + 行内 8dp = 标准 16dp 页面留白
            modifier = Modifier.padding(
                start = 8.dp,
                end = 8.dp,
                top = if (index == 0) 8.dp else 0.dp,
                bottom = if (index == stops.size - 1) 8.dp else 0.dp
            )
        )
    }
}

/**
 * 站序 [order] 在 [routeRailItems] 里的 0-based item 下标（不含调用方在前面放的其他 item）。
 * 未找到该站序时按 order - 1 夹到合法范围。
 */
fun routeRailItemIndex(stops: List<BusStop>, order: Int): Int {
    val index = stops.indexOfFirst { it.order == order }
    if (index >= 0) return index
    return (order - 1).coerceIn(0, (stops.size - 1).coerceAtLeast(0))
}

/**
 * 走向条单站 item：站行 + 到下一站的轨道连接段（末站没有）
 */
@Composable
private fun RouteRailStopItem(
    stop: BusStop,
    prevOrder: Int?,
    nextOrder: Int?,
    isFirst: Boolean,
    isLast: Boolean,
    hasArrow: Boolean,
    stationBuses: List<LiveBus>,
    selectedOrder: Int? = null,
    alightOrder: Int? = null,
    onSelectStop: ((BusStop) -> Unit)?,
    onSelectBus: (LiveBus) -> Unit,
    /** 站行右侧的附加内容（地铁详情放预测胶囊） */
    stationTrailing: @Composable (BusStop) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val busColors = TrackrTheme.busColors
    val currentSelectedOrder = selectedOrder ?: 1
    val isSelected = stop.order == selectedOrder
    val isAlight = alightOrder != null && stop.order == alightOrder
    val isPassed = stop.order < currentSelectedOrder

    // 计算该站点上方和下方轨道的连贯颜色，保证相邻站点接缝处颜色严格一致
    val topTrackColor = if (prevOrder != null) {
        getRouteSegmentColor(prevOrder, stop.order, currentSelectedOrder, busColors)
    } else {
        busColors.routeTrackActive
    }
    val bottomTrackColor = if (nextOrder != null) {
        getRouteSegmentColor(stop.order, nextOrder, currentSelectedOrder, busColors)
    } else {
        busColors.routeTrackActive
    }

    if (TrackrTheme.layout.routeRail == com.trackr.core.model.RouteRailStyle.DottedMatrix) {
        DashboardStation(stop, isSelected, stationBuses, isLast, onSelectStop, onSelectBus, stationTrailing, alight = isAlight)
        return
    }
    Column(modifier = modifier.fillMaxWidth()) {
        VerticalTimelineRow(
            stop = stop,
            isSelected = isSelected,
            isAlight = isAlight,
            isPassed = isPassed,
            isFirst = isFirst,
            isLast = isLast,
            topTrackColor = topTrackColor,
            bottomTrackColor = bottomTrackColor,
            stationBuses = stationBuses,
            onSelectStop = onSelectStop?.let { select -> { select(stop) } },
            onSelectBus = onSelectBus,
            stationTrailing = stationTrailing
        )

        // 站点之间的轨道连接段（含精准居中的方向指示箭头），颜色与本站下方轨道一致
        if (!isLast) {
            VerticalTrackSegment(
                segmentColor = bottomTrackColor,
                hasArrow = hasArrow
            )
        }
    }
}

/**
 * 走向条站点节点（按当前主题的 [RouteRailStyle] 分发连续/点阵绘制）
 */
@Composable
fun StationNode(
    isSelected: Boolean,
    isPassed: Boolean,
    isConditionStop: Boolean = false,
    onClick: () -> Unit = {}
) {
    routeRailDrawerFor(TrackrTheme.specs.layout.routeRail).StationNode(
        isSelected = isSelected,
        isPassed = isPassed,
        isConditionStop = isConditionStop,
        onClick = onClick,
    )
}

/**
 * 计算两个连续站点之间的轨道颜色：
 * 保证整段轨道在相邻 Station 之间颜色统一，不会在中间出现截断或突变
 */
fun getRouteSegmentColor(
    fromOrder: Int,
    toOrder: Int,
    currentSelectedOrder: Int,
    busColors: BusSemanticColors
): Color {
    // 初始状态（选中第一站或默认全览），整条轨道均为连续的活跃翡翠绿
    if (currentSelectedOrder <= 1) {
        return busColors.routeTrackActive
    }
    // 候车站之前的区间（发车站到候车站之间的路段）渲染为已过站灰色，候车站出发及后续乘车区间为活跃绿
    return if (fromOrder < currentSelectedOrder) {
        busColors.busPassedGray
    } else {
        busColors.routeTrackActive
    }
}

/**
 * 绘制纵向时间轴单站行轨道连接线（消除浮点接缝，按 [railStyle] 统一轨道宽度与连续/点阵风格）
 */
fun Modifier.drawVerticalTrackLine(
    isFirst: Boolean,
    isLast: Boolean,
    topTrackColor: Color,
    bottomTrackColor: Color,
    centerX: Dp = 14.dp,
    strokeWidth: Dp = 3.dp,
    railStyle: RouteRailStyle = RouteRailStyle.ContinuousLine,
): Modifier = this.drawBehind {
    val drawer = routeRailDrawerFor(railStyle)
    with(drawer) {
        drawVerticalRowTrack(
            isFirst = isFirst,
            isLast = isLast,
            topTrackColor = topTrackColor,
            bottomTrackColor = bottomTrackColor,
            centerXPx = centerX.toPx(),
            strokeWidthPx = strokeWidth.toPx(),
        )
    }
}

/**
 * 纵向时间轴单站行
 */
@Composable
private fun VerticalTimelineRow(
    stop: BusStop,
    isSelected: Boolean,
    isAlight: Boolean,
    isPassed: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    topTrackColor: Color,
    bottomTrackColor: Color,
    stationBuses: List<LiveBus>,
    onSelectStop: (() -> Unit)?,
    onSelectBus: (LiveBus) -> Unit,
    stationTrailing: @Composable (BusStop) -> Unit = {}
) {
    val busColors = TrackrTheme.busColors
    val railStyle = TrackrTheme.specs.layout.routeRail
    val selectStop = onSelectStop
    val rowBg = when {
        isSelected -> TrackrTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        isAlight -> TrackrTheme.colors.warnContainer.copy(alpha = 0.55f)
        else -> Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg, shape = TrackrTheme.shapes.small)
            // 没有选站语义时（地铁详情）不画点击态，免得给用户一个点了没反应的假按钮
            .then(if (selectStop != null) Modifier.clickable { selectStop() } else Modifier)
            .padding(horizontal = 8.dp)
            .drawVerticalTrackLine(
                isFirst = isFirst,
                isLast = isLast,
                topTrackColor = topTrackColor,
                bottomTrackColor = bottomTrackColor,
                centerX = 40.dp,
                railStyle = railStyle,
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. 站序号
        Text(
            text = stop.order.toString().padStart(2, '0'),
            style = TrackrTheme.typography.monoLabel,
            color = when {
                isSelected -> TrackrTheme.colorScheme.primary
                isAlight -> TrackrTheme.colors.warn
                else -> busColors.busPassedGray
            },
            modifier = Modifier.width(26.dp)
        )

        // 2. 纵向轴线节点（单次测量，高度由整行撑开，轨道由 drawBehind 绘制）
        Box(
            modifier = Modifier.width(28.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isAlight && !isSelected) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .background(TrackrTheme.colors.warnContainer, CircleShape)
                        .border(2.dp, TrackrTheme.colors.warn, CircleShape)
                )
            }
            StationNode(
                isSelected = isSelected,
                isPassed = isPassed,
                isConditionStop = !stop.statusNote.isNullOrEmpty(),
                onClick = { selectStop?.invoke() }
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        // 3. 站名与备注
        Column(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 44.dp)
                .padding(vertical = 10.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stop.name,
                    fontSize = if (isSelected || isAlight) 15.sp else 14.sp,
                    fontWeight = if (isSelected || isAlight) FontWeight.Bold else FontWeight.Normal,
                    color = when {
                        isSelected -> TrackrTheme.colorScheme.primary
                        isAlight -> TrackrTheme.colors.warn
                        isPassed -> busColors.busPassedGray
                        else -> TrackrTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isFirst || isLast) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = TrackrTheme.shapes.extraSmall,
                        color = TrackrTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = stringResource(
                                if (isFirst) UiRes.string.ui_line_rail_start else UiRes.string.ui_line_rail_end
                            ),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = TrackrTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                if (isSelected) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = TrackrTheme.shapes.extraSmall,
                        color = TrackrTheme.colorScheme.primary
                    ) {
                        Text(
                            text = stringResource(UiRes.string.ui_line_rail_waiting),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = TrackrTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                if (isAlight) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = TrackrTheme.shapes.extraSmall,
                        color = TrackrTheme.colors.warnContainer
                    ) {
                        Text(
                            text = stringResource(UiRes.string.ui_line_rail_alight),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = TrackrTheme.colors.warn,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            // 状态附注（如“响应式停靠”）或地铁换乘
            if (!stop.statusNote.isNullOrEmpty() || stop.metroTransfers.isNotEmpty()) {
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!stop.statusNote.isNullOrEmpty()) {
                        Text(
                            text = stop.statusNote.orEmpty(),
                            fontSize = 11.sp,
                            color = busColors.conditionStopBorder
                        )
                    }
                    stop.metroTransfers.forEach { transfer ->
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = TrackrTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = transfer.shortName,
                                fontSize = 10.sp,
                                color = TrackrTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4. 站行附加内容（地铁详情的到站预测胶囊等），与车辆标签同一位置
        stationTrailing(stop)

        // 5. 到站车辆小标签
        stationBuses.forEach { bus ->
            Surface(
                shape = TrackrTheme.shapes.small,
                color = if (bus.isArrived) busColors.busArrivingAmber else busColors.busChipContainer,
                onClick = { onSelectBus(bus) },
                modifier = Modifier.padding(start = 4.dp)
            ) {
                // 到站 tag 固定白字白图标（彩色底上黑字对比度差，用户口径）
                val arrivedContent = Color.White
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackrTheme.icons.Bus(
                        contentDescription = stringResource(UiRes.string.ui_line_rail_bus),
                        tint = if (bus.isArrived) arrivedContent else busColors.busChipContent,
                        size = 13.dp,
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    val shortPlate = remember(bus.plateOrFleetNo) { formatBusChipShortText(bus.plateOrFleetNo) }
                    Text(
                        text = if (bus.isArrived) stringResource(UiRes.string.ui_line_arrived) else shortPlate,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (bus.isArrived) arrivedContent else busColors.busChipContent
                    )
                }
            }
        }
    }
}

/**
 * 纵向时间轴站点之间的轨道连接段（含精准居中于两站正中间的行车方向箭头）
 */
@Composable
private fun VerticalTrackSegment(
    segmentColor: Color,
    hasArrow: Boolean,
    modifier: Modifier = Modifier
) {
    val drawer = routeRailDrawerFor(TrackrTheme.specs.layout.routeRail)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(16.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 与站序号 26.dp 严格对齐
        Spacer(modifier = Modifier.width(26.dp))

        // 纵向轨道段 (宽度 28.dp，严格对齐上下站点的轨道中心，复用 Path 缓冲区)
        Spacer(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight()
                .drawWithCache {
                    val arrowPath = Path()
                    val arrowStroke = Stroke(
                        width = RouteRailArrowStrokeWidth.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                    val strokeWidthPx = RouteRailStrokeWidth.toPx()
                    val arrowGap = RouteRailArrowGap.toPx()
                    val arrowArm = RouteRailArrowArm.toPx()
                    val arrowSpread = RouteRailArrowSpread.toPx()
                    val overlap = 1.5f

                    onDrawBehind {
                        val centerX = size.width / 2f
                        with(drawer) {
                            drawVerticalSegment(
                                x = centerX,
                                startY = -overlap,
                                endY = size.height + overlap,
                                color = segmentColor,
                                strokeWidthPx = strokeWidthPx,
                                hasArrow = hasArrow,
                                arrowPath = arrowPath,
                                arrowStroke = arrowStroke,
                                arrowGap = arrowGap,
                                arrowArm = arrowArm,
                                arrowSpread = arrowSpread
                            )
                        }
                    }
                }
        )
    }
}
