package com.trackr.ui.screens.metro

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import com.trackr.core.designsystem.resources.Res
import com.trackr.core.designsystem.resources.action_back
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.ui.Icon
import com.trackr.core.designsystem.ui.Surface
import com.trackr.core.designsystem.ui.Text
import com.trackr.core.designsystem.ui.TopAppBarDefaults
import com.trackr.core.designsystem.ui.Scaffold
import com.trackr.core.designsystem.ui.TrackrSymbolIcons
import com.trackr.ui.components.common.TrackrMiuixTopBar as TopAppBar
import com.trackr.core.model.MetroLine
import com.trackr.core.model.MetroLineSchedule
import com.trackr.core.model.MetroPrediction
import com.trackr.core.model.MetroTimeSource
import com.trackr.feature.route.resources.Res as RouteRes
import com.trackr.feature.route.resources.metro_dynamic_hint
import com.trackr.feature.route.resources.metro_in_service
import com.trackr.feature.route.resources.metro_out_of_service
import com.trackr.feature.route.resources.metro_prediction_tag
import com.trackr.feature.route.resources.metro_prediction_title
import com.trackr.feature.route.resources.metro_schedule_loading
import com.trackr.feature.route.resources.metro_static_hint
import com.trackr.feature.route.resources.metro_untrackable
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import top.yukonga.miuix.kmp.glass.GlassIconButton

/**
 * 单条地铁线路详情（1.1.7）：复用公交展示页的样式——顶部线路信息卡（运营时刻预测 + 预测标签 + 来源提示）+ 横向站点走向条 +
 * 站点序列（每站带预测到站或「暂无法追踪」）。不再画地理轨迹图（非轨迹）。时刻表动态优先，失败回落静态并标注。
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
    val line = when (val s = state) {
        is MetroViewModel.UiState.Success -> s.data.lines.firstOrNull { it.id == lineId }
        else -> null
    } ?: viewModel.cachedLine(cityName, lineId)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    // 进入线路详情即加载运营时刻表（动态优先，失败回落静态）
    LaunchedEffect(lineId, line?.name) {
        line?.let { viewModel.loadSchedule(cityName, it) }
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = line?.name ?: lineNameFromNav.ifBlank { "地铁线路" },
                navigationIcon = {
                    GlassIconButton(onClick = onBack) {
                        Icon(
                            imageVector = TrackrSymbolIcons.Back,
                            contentDescription = stringResource(Res.string.action_back)
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        if (line == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text(text = "线路数据已失效，请返回重试", color = TrackrTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }
        val lineColor = parseHexColor(line.colorHex) ?: TrackrTheme.colorScheme.primary
        val schedule = schedules[line.id]
        val scheduleReady = schedule != null

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                // 线路信息卡（公交展示页风格）：首末站 + 预测标签 + 来源 + 运营状态
                MetroInfoCard(
                    line = line,
                    schedule = schedule,
                    lineColor = lineColor
                )
            }
            item {
                // 横向站点走向条（公交式），替代地理轨迹图
                MetroStationRail(line = line, lineColor = lineColor)
            }
            item {
                Text(text = "站点序列", style = TrackrTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            itemsIndexed(line.stations) { index, station ->
                val prediction = viewModel.predictionFor(line.id, index)
                MetroStationRow(
                    station = station,
                    lineColor = lineColor,
                    isFirst = index == 0,
                    isLast = index == line.stations.lastIndex,
                    prediction = prediction
                )
            }
        }
    }
}

/** 线路信息卡：首末班预测 + 预测标签 + 数据来源标注 + 运营状态 */
@Composable
private fun MetroInfoCard(line: MetroLine, schedule: MetroLineSchedule?, lineColor: Color) {
    Surface(shape = RoundedCornerShape(16.dp), color = TrackrTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "${line.fromStopName} → ${line.toStopName}", style = TrackrTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(text = "共 ${line.stations.size} 站", style = TrackrTheme.typography.bodySmall, color = TrackrTheme.colorScheme.onSurfaceVariant)

            when {
                schedule == null -> {
                    Text(text = stringResource(RouteRes.string.metro_schedule_loading), style = TrackrTheme.typography.bodySmall, color = TrackrTheme.colorScheme.onSurfaceVariant)
                }
                !schedule.hasSchedule -> {
                    Text(text = stringResource(RouteRes.string.metro_untrackable), style = TrackrTheme.typography.bodySmall, color = TrackrTheme.colorScheme.error)
                }
                else -> {
                    val prediction = viewModelPredictionOf(schedule, line)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(shape = RoundedCornerShape(4.dp), color = lineColor) {
                            Text(text = stringResource(RouteRes.string.metro_prediction_tag), color = Color.White,
                                style = TrackrTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                        Text(text = stringResource(RouteRes.string.metro_prediction_title), style = TrackrTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(text = prediction, style = TrackrTheme.typography.bodyMedium)
                    val inService = predictionInService(schedule)
                    if (inService != null) {
                        Text(
                            text = stringResource(if (inService) RouteRes.string.metro_in_service else RouteRes.string.metro_out_of_service),
                            style = TrackrTheme.typography.bodySmall,
                            color = if (inService) lineColor else TrackrTheme.colorScheme.error
                        )
                    }
                    Text(
                        text = stringResource(if (schedule.source == MetroTimeSource.DYNAMIC) RouteRes.string.metro_dynamic_hint else RouteRes.string.metro_static_hint),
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
private fun viewModelPredictionOf(schedule: MetroLineSchedule, line: MetroLine): String {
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

@Composable
private fun predictionInService(schedule: MetroLineSchedule): Boolean? {
    val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    val first = schedule.firstAt((now.dayOfWeek.ordinal + 1))
    val last = schedule.lastAt((now.dayOfWeek.ordinal + 1))
    fun parse(v: String): Int? { val p = v.split(":"); return if (p.size == 2) (p[0].toIntOrNull()?.times(60) ?: 0) + (p[1].toIntOrNull() ?: 0) else null }
    val f = parse(first); val l = parse(last)
    return if (f != null && l != null) (now.hour * 60 + now.minute) in f..l else null
}

/** 横向站点走向条：公交式站点圆点 + 站名，换乘站双环；可横向滚动 */
@Composable
private fun MetroStationRail(line: MetroLine, lineColor: Color) {
    val scroll = rememberScrollState()
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(scroll).height(84.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        line.stations.forEachIndexed { index, station ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 6.dp)) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(22.dp)) {
                    if (station.isTransfer) {
                        Box(Modifier.size(18.dp).clip(CircleShape).background(TrackrTheme.colorScheme.surface))
                        Box(Modifier.size(18.dp).clip(CircleShape).background(lineColor.copy(alpha = 0.25f)))
                        Box(Modifier.size(10.dp).clip(CircleShape).background(lineColor))
                    } else {
                        Box(Modifier.size(if (index == 0 || index == line.stations.lastIndex) 14.dp else 10.dp).clip(CircleShape).background(lineColor))
                    }
                }
                Text(text = station.name, style = TrackrTheme.typography.labelSmall, maxLines = 1)
            }
            if (index < line.stations.lastIndex) {
                Box(Modifier.height(2.dp).weight(1f).background(lineColor.copy(alpha = 0.5f)))
            }
        }
    }
}

@Composable
private fun MetroStationRow(
    station: com.trackr.core.model.MetroStation,
    lineColor: Color,
    isFirst: Boolean,
    isLast: Boolean,
    prediction: MetroPrediction?
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(20.dp)) {
            if (station.isTransfer) {
                Surface(shape = CircleShape, color = TrackrTheme.colorScheme.surface, modifier = Modifier.size(18.dp)) {
                    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                        Surface(shape = CircleShape, color = lineColor, modifier = Modifier.size(8.dp)) {}
                    }
                }
            } else {
                Surface(shape = CircleShape, color = lineColor, modifier = Modifier.size(if (isFirst || isLast) 14.dp else 10.dp)) {}
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = station.name, fontWeight = if (station.isTransfer) FontWeight.Bold else FontWeight.Normal, style = TrackrTheme.typography.bodyLarge)
                Surface(shape = RoundedCornerShape(4.dp), color = lineColor) {
                    Text(text = "地铁", color = Color.White, style = TrackrTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                }
                if (station.isTransfer) {
                    Text(text = "换乘站", style = TrackrTheme.typography.bodySmall, color = TrackrTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (prediction != null) {
                Text(text = prediction.predictionText, style = TrackrTheme.typography.bodySmall, color = TrackrTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(text = stringResource(RouteRes.string.metro_untrackable), style = TrackrTheme.typography.bodySmall, color = TrackrTheme.colorScheme.error)
            }
            if (station.transfers.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    station.transfers.forEach { t ->
                        val c = parseHexColor(t.colorHex) ?: lineColor
                        Surface(shape = RoundedCornerShape(4.dp), color = c) {
                            Text(text = t.name.replace("地铁", "").replace(" ", ""), color = Color.White,
                                style = TrackrTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                }
            }
        }
    }
}
