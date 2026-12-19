package com.trackr.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 地铁运营时刻表推算纯函数测试（1.1.7） */
class MetroScheduleTest {

    private fun schedule(
        first: List<String> = List(7) { "06:00" },
        last: List<String> = List(7) { "23:00" },
        ride: List<Int> = listOf(0, 120, 300, 480)
    ) = MetroLineSchedule(
        networkId = "cn-shenzhen", lineId = "L1", lineName = "1号线",
        firstTrain = first, lastTrain = last, rideSecondsByStop = ride,
        source = MetroTimeSource.DYNAMIC
    )

    @Test
    fun predict_inService_hoursAndRideMinutes() {
        val p = predictMetroService(schedule(), dayOfWeek = 1, nowMinutes = 8 * 60 + 30, stopIndex = 2)
        assertEquals("06:00", p.firstTrain)
        assertEquals("23:00", p.lastTrain)
        assertEquals(5, p.rideMinutes) // 300 秒 → 5 分钟
        assertEquals(true, p.inService)
        assertTrue(p.predictionText.contains("首班"))
        assertTrue(p.predictionText.contains("到此约 5 分钟"))
    }

    @Test
    fun predict_outOfService_beforeFirst() {
        val p = predictMetroService(schedule(), dayOfWeek = 1, nowMinutes = 5 * 60, stopIndex = 1)
        assertEquals(false, p.inService)
    }

    @Test
    fun predict_weekendUsesWeekendEntry() {
        val s = schedule(
            first = listOf("06:00", "06:00", "06:00", "06:00", "06:00", "06:30", "06:30"),
            last = List(7) { "23:00" }
        )
        val weekday = predictMetroService(s, 1, 8 * 60, 0)
        val weekend = predictMetroService(s, 7, 8 * 60, 0)
        assertEquals("06:00", weekday.firstTrain)
        assertEquals("06:30", weekend.firstTrain)
    }

    @Test
    fun predict_noSchedule_untrackable() {
        val s = schedule(first = List(7) { "" }, last = List(7) { "" })
        assertFalse(s.hasSchedule)
        val p = predictMetroService(s, 1, 8 * 60, 0)
        assertNull(p.inService)
        assertEquals("暂无法追踪", p.predictionText)
    }

    @Test
    fun staticFallback_isMarkedStatic() {
        val s = MetroStaticSchedule.fallback("cn-shenzhen", "L1", "1号线")
        assertEquals(MetroTimeSource.STATIC, s.source)
        assertTrue(s.hasSchedule)
        assertTrue(s.source.disclosure.contains("静态"))
    }
}
