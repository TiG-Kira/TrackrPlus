package com.trackr.core.domain.tracking

import com.trackr.core.model.LegPhase
import com.trackr.core.model.LiveBus
import com.trackr.core.model.TrackingSessionState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 上车后的 GPS 辅助追踪（在途页「GPS 追踪」）：[OnBoardGpsTracker] 定位投影、
 * [GroupLegTracker] 虚拟「当前车辆」（信号丢失 / 剩 -1 站 / 车队外调无数据）、
 * [TrackingEngine.rejectLockedBus]「不是本车」两次点击语义。
 */
class OnBoardGpsTrackerTest {

    private companion object {
        const val STOP_LAT = 31.2300
        const val STOP_LNG = 121.4700
        const val NOW_MILLIS = 1_000_000L

        /** 纬度每 111_320 m 一度（与 OnBoardGpsTracker 的平面近似一致） */
        fun northOf(meters: Double): Double = STOP_LAT + meters / 111_320.0

        /** 正北走向的直线站表：order 从 1 开始，每站 1000 米 */
        fun straightLineStops(count: Int = 5) = (1..count).map { order ->
            OnBoardGpsTracker.StopPoint(order = order, name = "站$order", lat = northOf((order - 1) * 1000.0), lng = STOP_LNG)
        }

        fun input(
            fixAlongMeters: Double,
            targetOrder: Int = 4,
            boardOrder: Int = 1,
            lastAlongMeters: Double = 0.0,
            accuracy: Float = 10f,
            stops: List<OnBoardGpsTracker.StopPoint> = straightLineStops()
        ) = OnBoardGpsTracker.GpsAssistInput(
            stops = stops,
            fix = BoardingDetector.UserPosition(northOf(fixAlongMeters), STOP_LNG, accuracy, elapsedMillis = NOW_MILLIS),
            boardOrder = boardOrder,
            targetOrder = targetOrder,
            lastAlongMeters = lastAlongMeters
        )
    }

    // ================================================================ OnBoardGpsTracker.locate

    @Test
    fun locate_projectsBetweenStops() {
        // 用户在站2→站3（沿线 1200m，段内进度 0.2）：等效「正开往站3」
        val ride = OnBoardGpsTracker.locate(input(fixAlongMeters = 1200.0))
        assertNotNull(ride)
        assertEquals(3, ride.order)
        assertEquals(0.2f, ride.segmentProgress)
        assertEquals("站3", ride.nextStopName)
        assertEquals(TrackingSessionState.NEXT_STOP_ON_WAY, ride.phase)
        assertEquals(1, ride.stopsRemaining) // 到下车站（order 4）还差站3、站4 → 差 1 站
    }

    @Test
    fun locate_remainingDistanceAndEta() {
        // 沿线 1200m，下车站 order 4 在沿线 3000m：剩 1800m，按 5.5 m/s 折算
        val ride = assertNotNull(OnBoardGpsTracker.locate(input(fixAlongMeters = 1200.0, targetOrder = 4)))
        assertEquals(1800, ride.remainingMeters)
        assertEquals((1800 / OnBoardGpsTracker.ASSUMED_SPEED_MPS).toInt(), ride.etaSeconds)
        assertFalse(ride.reachedTarget)
    }

    @Test
    fun locate_imminentAndStoppedPhases() {
        // 距下一站 60m：即将到达
        val imminent = assertNotNull(OnBoardGpsTracker.locate(input(fixAlongMeters = 1940.0, targetOrder = 4)))
        assertEquals(TrackingSessionState.NEXT_STOP_IMMINENT, imminent.phase)
        // 距下一站 10m：停在站台
        val stopped = assertNotNull(OnBoardGpsTracker.locate(input(fixAlongMeters = 1990.0, targetOrder = 4)))
        assertEquals(TrackingSessionState.NEXT_STOP_STOPPED, stopped.phase)
    }

    @Test
    fun locate_backtrackKeepsLastAlong() {
        // 上轮沿线 1500m，本轮定位漂回 1200m：保持 1500 不回跳
        val ride = assertNotNull(OnBoardGpsTracker.locate(input(fixAlongMeters = 1200.0, lastAlongMeters = 1500.0)))
        assertEquals(1500.0, ride.alongMeters)
    }

    @Test
    fun locate_forwardJumpCapped() {
        // 单轮跳 2000m（>1500 上限）：按坏定位丢弃，保持上轮里程
        val ride = assertNotNull(OnBoardGpsTracker.locate(input(fixAlongMeters = 3500.0, lastAlongMeters = 1500.0)))
        assertEquals(1500.0, ride.alongMeters)
    }

    @Test
    fun locate_reachedTarget() {
        // 沿线 3200m 已过下车站（3000m）
        val ride = assertNotNull(OnBoardGpsTracker.locate(input(fixAlongMeters = 3200.0, targetOrder = 4)))
        assertTrue(ride.reachedTarget)
        assertEquals(0, ride.stopsRemaining)
    }

    @Test
    fun locate_offRouteReturnsNull() {
        // 用户在线路以东 500m：远超容忍（150m），视为不在车上
        val off = OnBoardGpsTracker.GpsAssistInput(
            stops = straightLineStops(),
            fix = BoardingDetector.UserPosition(
                northOf(1200.0),
                STOP_LNG + 500.0 / (111_320.0 * kotlin.math.cos(STOP_LAT * kotlin.math.PI / 180.0)),
                10f,
                elapsedMillis = NOW_MILLIS
            ),
            boardOrder = 1,
            targetOrder = 4,
            lastAlongMeters = 0.0
        )
        assertNull(OnBoardGpsTracker.locate(off))
    }

    // ================================================================ GroupLegTracker 虚拟车辆

    private fun onBoardSession(lockedBusId: String? = "gone", gpsOnly: Boolean = false) = TrackingSessionState(
        isActive = true,
        legPhase = LegPhase.ON_BOARD,
        lineName = "156路",
        boardStopOrder = 1,
        boardStopName = "上车站A",
        targetOrder = 4,
        targetStopName = "下车站B",
        lockedBusId = lockedBusId,
        gpsOnlyRequested = gpsOnly
    )

    @Test
    fun virtualRide_whenLockedBusDisappears() {
        // 锁定车从数据里消失 + 有定位：虚拟「当前车辆」继续报站
        val update = GroupLegTracker.processPoll(
            onBoardSession(),
            buses = emptyList(),
            nowMillis = NOW_MILLIS,
            gpsAssist = input(fixAlongMeters = 1200.0)
        )
        assertTrue(update.state.isVirtualBus)
        assertTrue(update.state.gpsAssistActive)
        assertTrue(update.state.statusSummary.contains("GPS 追踪"))
        assertEquals(3, update.state.currentBusOrder)
        assertEquals(1, update.state.stopsRemaining)
        assertEquals(1800, update.state.remainingDistanceMeters)
        assertFalse(update.reachedDropStop)
    }

    @Test
    fun gpsOnlyRequested_neverRelocks() {
        // 用户点过两次「不是本车」：即使数据里有别的车也不锁，只按定位虚拟报站
        val buses = listOf(LiveBus(busId = "b1", plateOrFleetNo = "b1", order = 2, etaSeconds = 300))
        val update = GroupLegTracker.processPoll(
            onBoardSession(lockedBusId = null, gpsOnly = true),
            buses = buses,
            nowMillis = NOW_MILLIS,
            gpsAssist = input(fixAlongMeters = 1200.0)
        )
        assertTrue(update.state.isVirtualBus)
        assertNull(update.state.lockedBusId)
        assertEquals(3, update.state.currentBusOrder)
    }

    @Test
    fun gpsOnlyRequested_withoutFix_waitsForLocation() {
        val update = GroupLegTracker.processPoll(
            onBoardSession(lockedBusId = null, gpsOnly = true),
            buses = emptyList(),
            nowMillis = NOW_MILLIS,
            gpsAssist = null
        )
        assertTrue(update.state.isVirtualBus)
        assertTrue(update.state.statusSummary.contains("等待定位"))
        assertNull(update.state.lockedBusId)
    }

    @Test
    fun virtualRide_targetReached() {
        val update = GroupLegTracker.processPoll(
            onBoardSession(),
            buses = emptyList(),
            nowMillis = NOW_MILLIS,
            gpsAssist = input(fixAlongMeters = 3200.0)
        )
        assertTrue(update.state.isVirtualBus)
        assertTrue(update.reachedDropStop)
        assertTrue(update.state.isBusArrivedAtStop)
    }

    // ================================================================ TrackingEngine.rejectLockedBus（不是本车）

    private fun rejectSession() = TrackingSessionState(
        isActive = true,
        legPhase = LegPhase.ON_BOARD,
        lineName = "156路",
        boardStopOrder = 3,
        boardStopName = "上车站A",
        targetOrder = 8,
        targetStopName = "下车站B",
        lockedBusId = "b1",
        currentBusId = "b1",
        currentBusOrder = 5
    )

    private fun sessionOf(state: TrackingSessionState) = com.trackr.core.model.TrackingSession(
        sessionId = "s1",
        generation = 1,
        target = com.trackr.core.model.TrackingTarget.SingleLine(
            cityId = "city", lineId = "L1", lineName = "156路", targetStopName = "下车站B", targetOrder = 8
        ),
        leg = com.trackr.core.model.TrackingLegParams(cityId = "city", lineId = "L1", lineName = "156路", targetOrder = 8),
        state = state
    )

    private fun bus(id: String, order: Int) = LiveBus(busId = id, plateOrFleetNo = id, order = order, etaSeconds = 300)

    @Test
    fun reject_firstPress_switchesToNearestOtherBus() {
        val next = assertNotNull(
            TrackingEngine.rejectLockedBus(
                sessionOf(rejectSession()),
                lastBuses = listOf(bus("b0", order = 2), bus("b2", order = 6), bus("b3", order = 9)),
                nowMillis = NOW_MILLIS
            )
        )
        assertEquals("b2", next.state.lockedBusId) // 离当前（order 5）最近的其他车
        assertFalse(next.state.gpsOnlyRequested)
        assertTrue(next.state.statusSummary.contains("更换车辆"))
    }

    @Test
    fun reject_firstPress_noOtherBus_switchesToGps() {
        val next = assertNotNull(
            TrackingEngine.rejectLockedBus(sessionOf(rejectSession()), lastBuses = emptyList(), nowMillis = NOW_MILLIS)
        )
        assertTrue(next.state.gpsOnlyRequested)
        assertNull(next.state.lockedBusId)
        assertTrue(next.state.statusSummary.contains("GPS 追踪"))
    }

    @Test
    fun reject_secondPress_returnsNull() {
        val gpsOnly = assertNotNull(
            TrackingEngine.rejectLockedBus(sessionOf(rejectSession()), lastBuses = emptyList(), nowMillis = NOW_MILLIS)
        )
        // 已经是 GPS 追踪：再点不动状态
        assertNull(TrackingEngine.rejectLockedBus(gpsOnly, listOf(bus("b2", order = 6)), nowMillis = NOW_MILLIS))
    }

    @Test
    fun reject_ignoresWaitingPhase() {
        val waiting = rejectSession().copy(legPhase = LegPhase.WAITING_BOARD, lockedBusId = null)
        assertNull(TrackingEngine.rejectLockedBus(sessionOf(waiting), emptyList(), nowMillis = NOW_MILLIS))
    }
}
