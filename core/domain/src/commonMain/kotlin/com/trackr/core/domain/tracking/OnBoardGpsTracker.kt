package com.trackr.core.domain.tracking

import com.trackr.core.model.TrackingSessionState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max

/**
 * 上车后的 GPS 辅助追踪（纯函数，不依赖 Android）。
 *
 * 「我已上车」（ON_BOARD）后，把用户定位沿线路站表（按站序连成的折线）正交投影：
 * - 得到「当前车辆」的等效站序与站间进度（人在 i→i+1 段上时等效为正开往第 i+1 站）；
 * - 相对实时下一站的阶段（在途「下一站」/ 逼近「即将到达」/ 停靠「本站」），口径与 [ArrivalRules] 一致；
 * - 沿线里程：到上车站 → 下车站区间内还剩多少米、按市区均速折算剩余时间；
 * - 防回跳：只接受沿线里程向前走（容忍小幅抖动、单轮跳跃设上限），定位漂到上游不会被当成倒车。
 *
 * 用途（均以「用户上车站 → 用户设定的下车站」为默认区间）：
 * - 公交数据正常时：与车辆数据融合，定位超前（车载数据滞后）时修正站序与剩余距离；
 * - 锁定车辆从数据消失（信号丢失 / 剩 -1 站 / 车队外调车辆压根没有数据）时：
 *   用定位虚拟出一辆继续前进的「当前车辆」，报站不中断。
 *
 * 定位精度按「人在车里」放宽到 100 米（车内定位常常只有 60–100 米精度，见 [BoardingDetector] 粗定位）。
 */
internal object OnBoardGpsTracker {

    /** 投影到线路上的横向偏移容忍（米）：站台离道路 10–30 米 + 车内定位误差，比 [ArrivalRules] 等车口径再放宽 */
    const val ON_ROUTE_TOLERANCE_METERS = 150.0

    /** 单轮沿线前进上限（米）：公交 3 秒一轮也开不出这么远，超过按坏定位丢弃（首次投影无此限制） */
    const val MAX_FORWARD_JUMP_METERS = 1500.0

    /** 防回跳容忍（米）：向后 20 米以内视为 GPS 抖动，里程保持原值 */
    private const val BACKTRACK_TOLERANCE_METERS = 20.0

    /** 市区公交均速估计（米/秒，约 20 km/h）：GPS 给不出速度时折算剩余时间用 */
    const val ASSUMED_SPEED_MPS = 5.5

    /** 距站台多近算「停在站台」（米，有符号沿线：负 = 还没到） */
    private const val AT_PLATFORM_METERS = 25.0

    /** 距下一站多近算「即将到达」（米） */
    private const val IMMINENT_METERS = 80.0

    private const val METERS_PER_DEGREE = 111_320.0

    /** 线路站点（WGS-84，含站名）：投影与报站都用它 */
    data class StopPoint(val order: Int, val name: String, val lat: Double, val lng: Double)

    /**
     * 一轮 GPS 辅助的输入。
     * @param stops 全线站表（WGS-84 坐标有效者），调用方保证 ≥2 个点且按站序升序
     * @param fix 用户定位（车内口径 ≤100 米）
     * @param boardOrder 用户上车站站序（沿线里程起点；0 = 未知，从第一站算）
     * @param targetOrder 用户设定的下车站站序
     * @param lastAlongMeters 上轮投影的沿线里程（[TrackingSessionState.gpsAlongMeters]），首次为 0
     */
    data class GpsAssistInput(
        val stops: List<StopPoint>,
        val fix: BoardingDetector.UserPosition,
        val boardOrder: Int,
        val targetOrder: Int,
        val lastAlongMeters: Double
    )

    /**
     * 投影结果（「当前车辆」的等效实时状态）。
     * @param order 等效站序：正开往的站（人在 i→i+1 段上时为 i+1 的站序）
     * @param segmentProgress 段内进度 0..1
     * @param nextStopName 实时下一站站名（[order] 对应的站）
     * @param phase 相对实时下一站的阶段（[TrackingSessionState.NEXT_STOP_ON_WAY]/IMMINENT/STOPPED）
     * @param alongMeters 沿线里程（防回跳后的）
     * @param stopsRemaining 到下车站还剩几站；已到（或开过）为 0
     * @param remainingMeters 到下车站的沿线剩余距离（米）；下车站不在站表里时为 null
     * @param etaSeconds 按均速折算的剩余时间（秒）；[remainingMeters] 为 null 时为 -1
     * @param reachedTarget 已到（或沿线开过）下车站
     */
    data class GpsRide(
        val order: Int,
        val segmentProgress: Float,
        val nextStopName: String,
        val phase: Int,
        val alongMeters: Double,
        val stopsRemaining: Int,
        val remainingMeters: Int?,
        val etaSeconds: Int,
        val reachedTarget: Boolean
    )

    /**
     * 把定位投影到站表折线上。定位离线路太远（不在车上 / 定位漂了 / 不是这条线）返回 null。
     */
    fun locate(input: GpsAssistInput): GpsRide? {
        val points = input.stops
            .filter { it.lat > 0.0 && it.lng > 0.0 }
            .sortedBy { it.order }
        if (points.size < 2) return null
        if (input.fix.lat <= 0.0 || input.fix.lng <= 0.0) return null

        // 以第一站为原点的平面近似坐标（米）
        val origin = points.first()
        val k = cos(origin.lat * PI / 180.0) * METERS_PER_DEGREE
        fun xy(lat: Double, lng: Double): Pair<Double, Double> = (lng - origin.lng) * k to (lat - origin.lat) * METERS_PER_DEGREE
        val user = xy(input.fix.lat, input.fix.lng)
        val xs = points.map { xy(it.lat, it.lng) }

        // 最近段投影
        var bestDistance = Double.MAX_VALUE
        var bestIndex = -1
        var bestT = 0.0
        for (i in 0 until xs.lastIndex) {
            val (d, t) = projectToSegment(user, xs[i], xs[i + 1])
            if (d < bestDistance) {
                bestDistance = d
                bestIndex = i
                bestT = t
            }
        }
        if (bestIndex < 0) return null
        val accuracy = input.fix.accuracyMeters.toDouble().coerceAtLeast(0.0)
        if (bestDistance > max(ON_ROUTE_TOLERANCE_METERS, accuracy * 2.5)) return null

        // 沿线累计里程
        fun alongOf(index: Int): Double {
            var along = 0.0
            for (j in 0 until index) {
                along += hypot(xs[j + 1].first - xs[j].first, xs[j + 1].second - xs[j].second)
            }
            return along
        }
        val segmentLength = hypot(xs[bestIndex + 1].first - xs[bestIndex].first, xs[bestIndex + 1].second - xs[bestIndex].second)
        val rawAlong = alongOf(bestIndex) + bestT * segmentLength

        // 防回跳：只前进不后退；单轮跳跃超上限按坏定位丢弃（首次投影 lastAlong == 0 不限）
        val along = when {
            input.lastAlongMeters <= 0.0 -> rawAlong
            rawAlong < input.lastAlongMeters - BACKTRACK_TOLERANCE_METERS -> input.lastAlongMeters
            rawAlong - input.lastAlongMeters > MAX_FORWARD_JUMP_METERS -> input.lastAlongMeters
            else -> rawAlong
        }

        // 等效站序：沿线里程落在 i→i+1 段（含起点）内即视为正开往第 i+1 站
        var segment = 0
        var acc = 0.0
        for (j in 0 until xs.lastIndex) {
            val len = hypot(xs[j + 1].first - xs[j].first, xs[j + 1].second - xs[j].second)
            if (along <= acc + len || j == xs.lastIndex - 1) {
                segment = j
                break
            }
            acc += len
        }
        val segLen = hypot(xs[segment + 1].first - xs[segment].first, xs[segment + 1].second - xs[segment].second)
        val segStart = alongOf(segment)
        val progress = if (segLen <= 0.0) 1.0 else ((along - segStart) / segLen).coerceIn(0.0, 1.0)
        val order = points[segment + 1].order

        // 相对实时下一站（第 segment+1 站）的阶段：有符号沿线距离（负 = 还没到，约 0 = 在站台）
        val toNextStop = segLen * (1.0 - progress)
        val phase = when {
            toNextStop <= AT_PLATFORM_METERS -> TrackingSessionState.NEXT_STOP_STOPPED
            toNextStop <= IMMINENT_METERS -> TrackingSessionState.NEXT_STOP_IMMINENT
            else -> TrackingSessionState.NEXT_STOP_ON_WAY
        }

        // 到下车站的沿线剩余
        val targetIndex = points.indexOfFirst { it.order == input.targetOrder }
        val targetAlong = when {
            targetIndex >= 0 -> alongOf(targetIndex)
            // 下车站不在站表（站表被截断等）：用最后一点的里程兜底
            else -> alongOf(xs.lastIndex)
        }
        val remaining = targetAlong - along
        val reachedTarget = remaining <= 0.0
        val stopsRemaining = (input.targetOrder - order).coerceAtLeast(0)
        val remainingMeters = remaining.coerceAtLeast(0.0).toInt()
        val etaSeconds = (remainingMeters / ASSUMED_SPEED_MPS).toInt().coerceAtLeast(0)

        return GpsRide(
            order = order,
            segmentProgress = progress.toFloat(),
            nextStopName = points[segment + 1].name,
            phase = phase,
            alongMeters = along,
            stopsRemaining = stopsRemaining,
            remainingMeters = remainingMeters,
            etaSeconds = etaSeconds,
            reachedTarget = reachedTarget
        )
    }

    /** 点到线段的距离与投影位置（0..1） */
    private fun projectToSegment(
        p: Pair<Double, Double>,
        a: Pair<Double, Double>,
        b: Pair<Double, Double>
    ): Pair<Double, Double> {
        val dx = b.first - a.first
        val dy = b.second - a.second
        val lenSq = dx * dx + dy * dy
        val t = if (lenSq <= 0.0) 0.0 else (((p.first - a.first) * dx + (p.second - a.second) * dy) / lenSq).coerceIn(0.0, 1.0)
        val px = a.first + t * dx
        val py = a.second + t * dy
        return hypot(p.first - px, p.second - py) to t
    }
}
