package com.trackr.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import com.trackr.core.designsystem.ui.*
import com.trackr.core.designsystem.theme.TrackrTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackr.core.designsystem.component.dashboard.*
import com.trackr.core.designsystem.resources.*
import com.trackr.core.model.*

@Composable
internal fun DashboardStation(
    stop: BusStop, selected: Boolean, buses: List<LiveBus>, last: Boolean,
    onSelectStop: ((BusStop) -> Unit)?, onSelectBus: (LiveBus) -> Unit,
    /** 站行右侧的附加内容（地铁详情放预测胶囊） */
    stationTrailing: @Composable (BusStop) -> Unit = {},
    /** 下车站高亮（路线规划 / 直达推荐进来时） */
    alight: Boolean = false
) {
    val colors = TrackrTheme.colorScheme
    val accent = TrackrTheme.colors.warn
    val ink = if (selected || alight || buses.isNotEmpty()) colors.onSurface else colors.onSurfaceVariant
    Column(Modifier.padding(horizontal = 18.dp)) {
        DashRow(
            Modifier
                .fillMaxWidth()
                .then(if (onSelectStop != null) Modifier.clickable { onSelectStop(stop) } else Modifier)
                .heightIn(min = 34.dp), 12
        ) {
            Box(Modifier.width(22.dp), contentAlignment = Alignment.Center) {
                if (selected) Box(Modifier.size(18.dp).background(colors.secondary.copy(alpha = .2f), CircleShape))
                if (alight && !selected) {
                    Box(
                        Modifier
                            .size(18.dp)
                            .background(TrackrTheme.colors.warnContainer, CircleShape)
                            .border(2.dp, accent, CircleShape)
                    )
                }
                Box(
                    Modifier.size(9.dp).background(
                        when {
                            selected -> colors.secondary
                            alight -> accent
                            else -> ink
                        },
                        CircleShape
                    )
                )
            }
            InstrumentLabel(stop.order.toString(), Modifier.widthIn(min = 22.dp), if (alight && !selected) accent else ink, 12)
            Column(Modifier.weight(1f)) {
                Text(
                    stop.name,
                    color = if (alight && !selected) accent else ink,
                    fontSize = if (selected || alight) 16.sp else 14.sp,
                    fontWeight = if (selected || alight) FontWeight.Bold else FontWeight.Normal
                )
                val info = (listOfNotNull(stop.statusNote) + stop.metroTransfers.map { it.name }).joinToString("，")
                if (info.isNotBlank()) InstrumentLabel(info)
            }
            stationTrailing(stop)
            if (selected) DashChip("候车站", size = 10)
            if (alight) DashChip("下车站", size = 10, background = TrackrTheme.colors.warnContainer, ink = accent)
        }
        if (!last || buses.isNotEmpty()) DashRow(Modifier.heightIn(min = 22.dp), 12) {
            Column(Modifier.width(22.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(3) { Box(Modifier.size(4.dp).background(if (buses.isEmpty()) colors.surfaceVariant else ink, CircleShape)) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                buses.forEach { bus ->
                    val distance = bus.distanceToTargetMeters?.let { "，${it} 米" }.orEmpty()
                    val label = if (distance.isBlank()) formatBusChipShortText(bus.plateOrFleetNo) else "${bus.friendlyPlate}$distance"
                    DashChip(label, selected = true) { onSelectBus(bus) }
                }
            }
        }
    }
}
