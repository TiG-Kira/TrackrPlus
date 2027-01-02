package com.trackr.ui.screens.linedetail

import com.trackr.core.model.BusStop
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EntryStopResolverTest {

    private val stops = listOf(
        BusStop(stopId = "s1", name = "汉口路", order = 1),
        BusStop(stopId = "s2", name = "人民广场(西藏中路)", order = 2),
        BusStop(stopId = "s3", name = "上海体育馆", order = 3),
        BusStop(stopId = "s4", name = "人民广场", order = 4)
    )

    @Test
    fun matchesCoreName_ignoringBrackets() {
        assertEquals("s2", resolveEntryStop(stops, "人民广场(西藏中路)")?.stopId)
        assertEquals("s3", resolveEntryStop(stops, "上海体育馆(公交站)")?.stopId)
    }

    @Test
    fun prefersExactName_thenPreferredOrder() {
        assertEquals("s4", resolveEntryStop(stops, "人民广场")?.stopId)
        assertEquals("s2", resolveEntryStop(stops, "人民广场站", preferredOrder = 2)?.stopId)
    }

    @Test
    fun boardMustBeBeforeAlight() {
        // 下车站在 3：只有 2 号「人民广场」在它前面
        assertEquals("s2", resolveEntryStop(stops, "人民广场", alightStopName = "上海体育馆")?.stopId)
        // 下车站在上车站前面：方向反了
        assertNull(resolveEntryStop(stops, "上海体育馆", alightStopName = "汉口路"))
    }

    @Test
    fun alightNotOnLine_ignoresIt() {
        assertEquals("s3", resolveEntryStop(stops, "上海体育馆", alightStopName = "外滩")?.stopId)
    }

    @Test
    fun blankOrMissingBoard_returnsNull() {
        assertNull(resolveEntryStop(stops, ""))
        assertNull(resolveEntryStop(stops, "外滩"))
    }

    @Test
    fun resolveAlight_prefersMatchingStopAfterBoard() {
        // 上车站 2（人民广场）：下车站取 3 上海体育馆
        assertEquals(3, resolveAlightStopOrder(stops, "上海体育馆", boardOrder = 2))
        // 同名「人民广场」有 2 和 4，取在上车站之后的 4
        assertEquals(4, resolveAlightStopOrder(stops, "人民广场", boardOrder = 2))
        // 下车站全在上车站前面：方向不对，不高亮
        assertNull(resolveAlightStopOrder(stops, "汉口路", boardOrder = 2))
    }

    @Test
    fun resolveAlight_canResolveBoardFromName_andMatchCoreName() {
        assertEquals(3, resolveAlightStopOrder(stops, "上海体育馆(公交站)", boardStopName = "人民广场"))
        assertEquals(4, resolveAlightStopOrder(stops, "人民广场", boardStopName = "汉口路"))
        assertNull(resolveAlightStopOrder(stops, "外滩", boardStopName = "汉口路"))
        assertNull(resolveAlightStopOrder(stops, "上海体育馆"))
    }
}
