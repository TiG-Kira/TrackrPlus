package com.trackr.core.model

import kotlin.test.Test
import kotlin.test.assertEquals

class PlatformLabelTest {

    private fun line(id: String, end: String) = BusLineDirection(
        lineId = id,
        name = id,
        startStop = "起点",
        endStop = end
    )

    private fun status(id: String, end: String) = NearbyStopLineStatus(
        line = line(id, end),
        targetOrder = 1,
        targetStopId = "s",
        targetStopName = "站"
    )

    private fun stop(vararg lines: NearbyStopLineStatus) = NearbyStop(
        stopId = "s",
        name = "站",
        lines = lines.toList()
    )

    @Test
    fun listsAllDistinctTerminalsInFirstSeenOrder() {
        val s = stop(
            status("a", "甲"),
            status("b", "乙"),
            status("c", "甲"), // 重复终点去重
            status("d", "丙")
        )
        assertEquals(listOf("站台 1 · 往 甲、乙、丙 方向"), platformLabels(listOf(s)))
    }

    @Test
    fun filtersBlankLineIdAndBlankTerminal() {
        val s = stop(
            status("a", "甲"),
            status("", "忽略-空线路号"),
            status("b", "  "),
            status("c", " 乙 ")
        )
        assertEquals(listOf("站台 1 · 往 甲、乙 方向"), platformLabels(listOf(s)))
    }

    @Test
    fun emptyLines_fallBackToPlainIndex() {
        assertEquals(listOf("站台 1", "站台 2"), platformLabels(listOf(stop(), stop())))
    }

    @Test
    fun numbersEachPlatformIndependently() {
        val a = stop(status("a", "甲"))
        val b = stop(status("b", "甲"))
        assertEquals(
            listOf("站台 1 · 往 甲 方向", "站台 2 · 往 甲 方向"),
            platformLabels(listOf(a, b))
        )
    }

    @Test
    fun emptyInput_returnsEmpty() {
        assertEquals(emptyList(), platformLabels(emptyList()))
    }
}
