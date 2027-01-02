package com.trackr.feature.bus.home

import com.trackr.core.model.BusLineDirection
import com.trackr.core.model.LiveBus
import com.trackr.core.model.NearbyDirectionMode
import com.trackr.core.model.NearbyStop
import com.trackr.core.model.NearbyStopLineStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 附近站同线路上下行显示方式（1.2.20）：分开 / 只看最近方向 / 合并上下行 */
class NearbyDirectionTest {

    private fun status(
        lineId: String,
        name: String,
        direction: Int,
        start: String,
        end: String,
        etaSeconds: Int? = null,
        lineNo: String = name
    ) = NearbyStopLineStatus(
        line = BusLineDirection(
            lineId = lineId,
            name = name,
            lineNo = lineNo,
            direction = direction,
            startStop = start,
            endStop = end,
        ),
        targetOrder = 5,
        targetStopId = "s1",
        targetStopName = "科技园",
        approachingBuses = etaSeconds?.let {
            listOf(LiveBus(busId = "b_${lineId}_$direction", plateOrFleetNo = "", order = 3, etaSeconds = it))
        }.orEmpty()
    )

    private val forward = status("L1_0", "325", 0, "科技园", "西丽", etaSeconds = 600)
    private val reverse = status("L1_1", "325", 1, "西丽", "科技园", etaSeconds = 120)
    private val other = status("L2_0", "M194", 0, "科技园", "深圳湾", etaSeconds = 300)

    private fun stateWith(mode: NearbyDirectionMode) = BusHomeUiState(
        nearbyStops = listOf(NearbyStop(stopId = "s1", name = "科技园", lines = listOf(forward, reverse, other))),
        nearbyDirectionMode = mode
    )

    @Test
    fun separate_keepsEveryDirectionInSourceOrder() {
        val lines = BusHomeMapper.nearbyCards(stateWith(NearbyDirectionMode.Separate)).single().lines
        assertEquals(listOf("→ 西丽", "→ 科技园", "→ 深圳湾"), lines.map { it.direction })
        // 分开模式不合并，副方向为空
        assertEquals(listOf(null, null, null), lines.map { it.secondary })
    }

    @Test
    fun singleDirection_keepsOnlyFastestDirectionPerLine() {
        val lines = BusHomeMapper.nearbyCards(stateWith(NearbyDirectionMode.SingleDirection)).single().lines
        // 325 的上下行只留更快到的反向（2 分钟），M194 单方向原样保留
        assertEquals(listOf("→ 科技园", "→ 深圳湾"), lines.map { it.direction })
        assertEquals(listOf("325路", "M194路"), lines.map { it.lineName })
    }

    @Test
    fun merged_keepsFastestAsPrimary_andOtherDirectionAsSecondary() {
        val lines = BusHomeMapper.nearbyCards(stateWith(NearbyDirectionMode.Merged)).single().lines
        assertEquals(listOf("→ 科技园", "→ 深圳湾"), lines.map { it.direction })
        val merged = lines.first()
        assertEquals("→ 西丽", merged.secondary?.direction)
        assertEquals("L1_0", merged.secondary?.open?.lineId)
        // 单方向线路的那一行没有副方向
        assertNull(lines[1].secondary)
    }

    @Test
    fun nonReciprocalEndpoints_areNotMergedEvenWithSameNameAndDirection() {
        val a = status("A1", "51", 0, "甲站", "乙站", etaSeconds = 600)
        val b = status("A2", "51", 1, "丙站", "丁站", etaSeconds = 120)
        val state = BusHomeUiState(
            nearbyStops = listOf(NearbyStop(stopId = "s1", name = "科技园", lines = listOf(a, b))),
            nearbyDirectionMode = NearbyDirectionMode.Merged
        )
        val lines = BusHomeMapper.nearbyCards(state).single().lines
        // 起终点不互逆：不合并成一行，各自独立显示
        assertEquals(listOf("→ 乙站", "→ 丁站"), lines.map { it.direction })
        assertNull(lines.first().secondary)
        assertNull(lines[1].secondary)
    }

    @Test
    fun derive_recomputesNearbyWhenDirectionModeChanges() {
        val old = BusHomeUiState(
            currentCity = com.trackr.core.model.TransitCity(cityId = "034", cityName = "上海"),
            nearbyStops = listOf(NearbyStop(stopId = "s1", name = "科技园", lines = listOf(forward, reverse))),
            nearbyDirectionMode = NearbyDirectionMode.Separate
        )
        val separate = BusHomeMapper.derive(old.copy(nearbyCards = emptyList()), old)
        assertEquals(2, separate.nearbyCards.single().lines.size)

        val merged = BusHomeMapper.derive(separate, separate.copy(nearbyDirectionMode = NearbyDirectionMode.Merged))
        assertEquals(1, merged.nearbyCards.single().lines.size)
        assertEquals("→ 科技园", merged.nearbyCards.single().lines.single().direction)
        assertEquals("→ 西丽", merged.nearbyCards.single().lines.single().secondary?.direction)
    }
}
