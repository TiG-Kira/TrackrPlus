package com.trackr.ui.screens.metro

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.trackr.core.designsystem.resources.Res
import com.trackr.core.designsystem.resources.action_back
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.ui.Icon
import com.trackr.core.designsystem.ui.TrackrSymbolIcons
import com.trackr.core.designsystem.ui.Scaffold
import com.trackr.core.designsystem.ui.Surface
import com.trackr.core.designsystem.ui.Text
import com.trackr.core.designsystem.ui.TopAppBarDefaults
import com.trackr.ui.components.common.TrackrMiuixTopBar as TopAppBar
import com.trackr.core.model.MetroLine
import com.trackr.core.model.MetroStation
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import top.yukonga.miuix.kmp.glass.GlassIconButton

/**
 * 单条地铁线路详情：顶部自绘线路走向图（按站点经纬度画折线 + 站点圆点 + 换乘站双环），
 * 下面是站点序列条，换乘站列出可换乘线路 tag。静态数据，无列车实时位置。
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
    val line = when (val s = state) {
        is MetroViewModel.UiState.Success -> s.data.lines.firstOrNull { it.id == lineId }
        else -> null
        // 缓存兜底：从列表页点进来时列表状态就是 Success；这里再取一次缓存防状态重建丢失
    } ?: viewModel.cachedLine(cityName, lineId)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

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
                Text(
                    text = "${line.fromStopName} → ${line.toStopName}",
                    style = TrackrTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "共 ${line.stations.size} 站 · 静态站点数据，无列车实时位置",
                    style = TrackrTheme.typography.bodySmall,
                    color = TrackrTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = TrackrTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MetroRouteMap(line = line, color = lineColor)
                }
            }
            item {
                Text(text = "站点序列", style = TrackrTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            itemsIndexed(line.stations) { index, station ->
                MetroStationRow(
                    station = station,
                    lineColor = lineColor,
                    isFirst = index == 0,
                    isLast = index == line.stations.lastIndex
                )
            }
        }
    }
}

/** 按站点经纬度归一化画线路走向图 */
@Composable
private fun MetroRouteMap(line: MetroLine, color: Color) {
    val points = line.stations.mapNotNull { it.point }
    val bg = TrackrTheme.colorScheme.surfaceVariant
    val dotColor = TrackrTheme.colorScheme.onSurfaceVariant
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .padding(16.dp)
    ) {
        if (points.size < 2) return@Canvas
        val lats = points.map { it.lat }
        val lngs = points.map { it.lng }
        val minLat = lats.minOrNull()!!; val maxLat = lats.maxOrNull()!!
        val minLng = lngs.minOrNull()!!; val maxLng = lngs.maxOrNull()!!
        val latSpan = (maxLat - minLat).coerceAtLeast(0.0001)
        val lngSpan = (maxLng - minLng).coerceAtLeast(0.0001)
        val pad = 32f
        fun toOffset(lat: Double, lng: Double): Offset = Offset(
            x = pad + ((lng - minLng) / lngSpan).toFloat() * (size.width - 2 * pad),
            // 纬度越大越靠上
            y = pad + (1f - ((lat - minLat) / latSpan).toFloat()) * (size.height - 2 * pad)
        )
        val offsets = points.map { toOffset(it.lat, it.lng) }
        val path = Path().apply {
            moveTo(offsets.first().x, offsets.first().y)
            for (i in 1 until offsets.size) lineTo(offsets[i].x, offsets[i].y)
        }
        drawPath(path, color = color, style = Stroke(width = 8f))
        // 站点圆点；换乘站画双环
        line.stations.forEachIndexed { idx, station ->
            val p = station.point?.let { toOffset(it.lat, it.lng) } ?: return@forEachIndexed
            if (station.isTransfer) {
                drawCircle(color = bg, radius = 11f, center = p)
                drawCircle(color = color, radius = 11f, center = p, style = Stroke(width = 3f))
                drawCircle(color = color, radius = 4f, center = p)
            } else {
                drawCircle(color = bg, radius = 8f, center = p)
                drawCircle(color = color, radius = 8f, center = p, style = Stroke(width = 3f))
            }
            // 首末站实心强调
            if (idx == 0 || idx == line.stations.lastIndex) {
                drawCircle(color = color, radius = 5f, center = p)
            }
        }
    }
}

@Composable
private fun MetroStationRow(station: MetroStation, lineColor: Color, isFirst: Boolean, isLast: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 站点圆点：换乘站用双环，普通站用线路色实心
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(20.dp)) {
            if (station.isTransfer) {
                Surface(shape = androidx.compose.foundation.shape.CircleShape, color = TrackrTheme.colorScheme.surface, modifier = Modifier.size(18.dp)) {
                    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                        Surface(shape = androidx.compose.foundation.shape.CircleShape, color = lineColor, modifier = Modifier.size(8.dp)) {}
                    }
                }
            } else {
                Surface(shape = androidx.compose.foundation.shape.CircleShape, color = lineColor, modifier = Modifier.size(if (isFirst || isLast) 14.dp else 10.dp)) {}
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = station.name,
                    fontWeight = if (station.isTransfer) FontWeight.Bold else FontWeight.Normal,
                    style = TrackrTheme.typography.bodyLarge
                )
                // 地铁站 tag：与公交站区分
                Surface(shape = RoundedCornerShape(4.dp), color = lineColor) {
                    Text(
                        text = "地铁",
                        color = Color.White,
                        style = TrackrTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                if (station.isTransfer) {
                    Text(
                        text = "换乘站",
                        style = TrackrTheme.typography.bodySmall,
                        color = TrackrTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (station.transfers.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    station.transfers.forEach { t ->
                        val c = parseHexColor(t.colorHex) ?: lineColor
                        Surface(shape = RoundedCornerShape(4.dp), color = c) {
                            Text(
                                text = t.name.replace("地铁", "").replace(" ", ""),
                                color = Color.White,
                                style = TrackrTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
