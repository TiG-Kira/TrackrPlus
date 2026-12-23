package com.trackr.core.data.repository

import com.trackr.core.domain.tracking.LinePoll
import com.trackr.core.domain.tracking.WatchPoll
import com.trackr.core.domain.tracking.WatchPollPlan
import com.trackr.core.model.NearbyStop
import com.trackr.core.model.NearbyStopLineStatus
import com.trackr.core.model.TrackingTarget
import com.trackr.core.model.TransitCity
import com.trackr.core.model.WatchLine
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * 一起等的取数（重构计划 §2.5、第 15 步）：按 [WatchPollPlan] 请求，省着用服务器。
 *
 * - 等车：只请求 1 次上车站的站点接口（支持 `stopDetailIncludesBuses` 时已带该站每条线的来车），条数不影响请求数（Q8）。
 *   站点结果里缺的线才对那条线单独请求线路接口：结果里没有这条线；有这条线但既没来车也没状态文字；
 *   或数据源的站点接口不带来车。单独请求最多同时 [maxConcurrent] 个，用户看不到这个限制。
 * - 待确认 / 「上了哪辆？」：只请求计划里那几条线的线路接口（Q16）。
 *
 * Provider 接口不变；线路详情照样走 [RealtimeRepository] 的 6 秒合并缓存。
 *
 * 每轮最多补查 [MAX_LINES_PER_POLL] 条线（[maxConcurrent] 条同时）；超过这个数的线按轮转取，
 * 见 [takeRotating]：列表顺序稳定不变，若每轮都取前几条，第 5 条起的线永远拿不到数据。
 */
class WatchTogetherPoller(
    private val realtime: RealtimeRepository,
    private val maxConcurrent: Int = MAX_CONCURRENT_LINE_REQUESTS
) {

    /** 轮转起点游标。poll() 可能并发调用，读写都在 [cursorLock] 里（见 [takeRotating]） */
    private val cursorLock = SynchronizedObject()
    private var cursorOffset: Int = 0

    /**
     * @param city 请求用的城市（服务按会话里的 cityId 拼）
     * @return 站点请求失败时失败；单条线失败只是这条线没数据。计划里只请求线路且全部失败时也算失败（服务按失败退避）
     */
    suspend fun poll(target: TrackingTarget.WatchTogether, plan: WatchPollPlan, city: TransitCity): Result<WatchPoll> =
        when (plan) {
            is WatchPollPlan.Stop -> pollStop(target, plan.lines, city)
            is WatchPollPlan.Lines -> {
                val requestedLines = takeRotating(plan.lines)
                val lines = fetchLines(target, requestedLines, city)
                if (lines.isEmpty() && requestedLines.isNotEmpty()) {
                    Result.failure(IllegalStateException("一起等：在站车辆所在线路的实时数据都没拿到"))
                } else {
                    Result.success(WatchPoll(requested = requestedLines.map { it.lineId }.toSet(), lines = lines))
                }
            }
        }

    private suspend fun pollStop(
        target: TrackingTarget.WatchTogether,
        lines: List<WatchLine>,
        city: TransitCity
    ): Result<WatchPoll> {
        // 跨同名站台一起等：车来了只对当次查询的 physicalStId 返回完整线路与实时数据，
        // 所以按每条线所属站台分组、各请求一次站点详情（最多 [MAX_STOP_REQUESTS_PER_POLL] 个站台）。
        val primaryKey = primaryPlatformKey(target)
        val groups = lines.groupBy { platformKeyOf(it, target) }.toList()
            // 主站台排在最前，确保超出上限时它一定被请求到
            .sortedByDescending { it.first == primaryKey }
            .take(MAX_STOP_REQUESTS_PER_POLL)
        val covered = LinkedHashMap<String, LinePoll>()
        val missing = ArrayList<WatchLine>()
        var primaryLat = 0.0
        var primaryLng = 0.0

        platforms@ for ((key, groupLines) in groups) {
            val request = platformRequestOf(target, primaryKey, key, groupLines)
            val stops = realtime.getStopDetail(
                city = city,
                stopId = request.stopId,
                physicalStId = request.physicalStId,
                namesakeStId = request.namesakeStId,
                stationLat = request.stationLat,
                stationLng = request.stationLng
            ).getOrElse { err ->
                // 主站台失败按以前口径直接失败（不拿别的站台兜底）；其他站台失败只让那组线走缺线补查。
                if (request.isPrimary) return Result.failure(err)
                missing += groupLines
                continue@platforms
            }
            val stop = pickStop(stops, request.physicalStId, request.stopId.orEmpty())
            if (request.isPrimary && stop != null) {
                primaryLat = stop.wgsLat
                primaryLng = stop.wgsLng
            }
            for (line in groupLines) {
                val status = stop?.lines?.filter { it.line.lineId == line.lineId }
                    ?.let { candidates ->
                        candidates.firstOrNull { it.targetOrder == line.stopOrder } ?: candidates.firstOrNull()
                    }
                if (stop != null && status != null && carriesBuses(stop, status)) {
                    covered[line.lineId] = linePollOf(status, line).copy(
                        stopLat = stop.wgsLat,
                        stopLng = stop.wgsLng
                    )
                } else {
                    missing += line
                }
            }
        }
        // 站点接口通常已覆盖大部分线路；对缺线的线路补查设上限，避免
        // 一起等十几条线时每轮同时打满线路详情请求。缺线按轮转取，否则排在后面的线永远补不到。
        val fetchedLines = takeRotating(missing)
        val fetched = if (fetchedLines.isEmpty()) emptyMap() else fetchLines(target, fetchedLines, city)
        val requested = (covered.keys + fetched.keys).toSet()
        return Result.success(
            WatchPoll(
                // 未补查的缺线不标记为 requested，让状态机保留上一轮数据。
                requested = requested,
                lines = covered + fetched,
                stopLat = primaryLat,
                stopLng = primaryLng
            )
        )
    }

    private data class PlatformRequest(
        val stopId: String?,
        val physicalStId: String?,
        val namesakeStId: String?,
        val stationLat: Double?,
        val stationLng: Double?,
        val isPrimary: Boolean
    )

    private fun primaryPlatformKey(target: TrackingTarget.WatchTogether): String =
        target.physicalStId?.takeIf { it.isNotBlank() } ?: target.stopId

    /** 一条线归属的候车物理站台键；没有逐线站台信息时落在目标的主站台上 */
    private fun platformKeyOf(line: WatchLine, target: TrackingTarget.WatchTogether): String =
        line.boardPhysicalStId?.takeIf { it.isNotBlank() }
            ?: line.boardStopId.takeIf { it.isNotBlank() }
            ?: primaryPlatformKey(target)

    private fun platformRequestOf(
        target: TrackingTarget.WatchTogether,
        primaryKey: String,
        key: String,
        lines: List<WatchLine>
    ): PlatformRequest {
        if (key == primaryKey) {
            return PlatformRequest(
                stopId = target.stopId.ifBlank { null },
                physicalStId = target.physicalStId,
                namesakeStId = target.namesakeStId,
                stationLat = target.stopLat.takeIf { it > 0.0 },
                stationLng = target.stopLng.takeIf { it > 0.0 },
                isPrimary = true
            )
        }
        return PlatformRequest(
            stopId = lines.firstNotNullOfOrNull { it.boardStopId.takeIf(String::isNotBlank) }
                ?: target.stopId.ifBlank { null },
            physicalStId = lines.firstNotNullOfOrNull { it.boardPhysicalStId?.takeIf(String::isNotBlank) },
            namesakeStId = target.namesakeStId,
            stationLat = lines.firstNotNullOfOrNull { it.boardStopLat.takeIf { lat -> lat > 0.0 } },
            stationLng = lines.firstNotNullOfOrNull { it.boardStopLng.takeIf { lng -> lng > 0.0 } },
            isPrimary = false
        )
    }

    /**
     * 从轮转游标处开始取至多 [MAX_LINES_PER_POLL] 条，并把游标推进这么多（取模）。
     *
     * 一起等的 lines 顺序来自会话、稳定不变，每轮都取前 N 条会让第 N+1 条起的线永远不刷新
     * （状态机对没请求过的线保留旧数据，待确认的车也永远清不掉）。轮转保证连续 ⌈len / N⌉ 轮后
     * 每条线都至少被请求过一次。
     *
     * 并发：offset 的「读 -> 算下一轮起点」必须在同一把锁里完成（check-then-act），
     * 否则两个并发的 poll() 会读到同一个 offset、请求同一批线。锁只包住这几次整数运算，
     * 不包网络请求。
     */
    private fun takeRotating(lines: List<WatchLine>): List<WatchLine> {
        if (lines.size <= MAX_LINES_PER_POLL) return lines
        val offset = synchronized(cursorLock) {
            val current = cursorOffset % lines.size
            cursorOffset = (current + MAX_LINES_PER_POLL) % lines.size
            current
        }
        // 从 offset 起绕一圈再取前 N 条，保持会话里的相对顺序
        return List(lines.size) { lines[(offset + it) % lines.size] }.take(MAX_LINES_PER_POLL)
    }

    /**
     * 站点接口可能返回同名的几个站台：找和请求同一个站台的；只有一个站台时就是它。
     * 有好几个站台却对不上时返回 null（不拿对向站台的数据，几条线都按缺线单独请求）。
     */
    private fun pickStop(stops: List<NearbyStop>, physical: String?, stopId: String): NearbyStop? {
        if (stops.size == 1) return stops.single()
        val physicalId = physical?.takeIf { it.isNotBlank() }
        return physicalId?.let { id -> stops.firstOrNull { it.physicalStId == id } }
            ?: stops.firstOrNull { stopId.isNotBlank() && it.stopId == stopId }
            ?: stops.firstOrNull().takeIf { physicalId == null && stopId.isBlank() }
    }

    /** 站点接口给的这条线能不能直接用：有来车；或没来车但有状态文字（如「等待发车」）。能不能用由数据源自己说 */
    private fun carriesBuses(stop: NearbyStop, status: NearbyStopLineStatus): Boolean {
        if (!realtime.stopDetailIncludesBuses(stop.source)) return false
        if (status.approachingBuses.isNotEmpty()) return true
        return status.statusText.isNotBlank() || !status.preArrivalTime.isNullOrBlank()
    }

    /** 站点接口的来车 `order` 按接口里这条线的站序算；和会话里记的站序不同时平移过去 */
    private fun linePollOf(status: NearbyStopLineStatus, line: WatchLine): LinePoll {
        val shift = if (status.targetOrder > 0) line.stopOrder - status.targetOrder else 0
        val buses = if (shift == 0) {
            status.approachingBuses
        } else {
            status.approachingBuses.map { it.copy(order = (it.order + shift).coerceAtLeast(1)) }
        }
        return LinePoll(buses = buses, fromLineDetail = false, statusText = status.statusText)
    }

    /** 逐条请求线路接口，最多同时 [maxConcurrent] 个；失败的线不放进结果 */
    private suspend fun fetchLines(
        target: TrackingTarget.WatchTogether,
        lines: List<WatchLine>,
        city: TransitCity
    ): Map<String, LinePoll> = coroutineScope {
        val semaphore = Semaphore(maxConcurrent.coerceAtLeast(1))
        lines.map { line ->
            async {
                semaphore.withPermit {
                    realtime.getLineDetail(
                        city = city,
                        lineId = line.lineId,
                        targetOrder = line.stopOrder,
                        stationId = line.stopIdOnLine.ifBlank { target.stopId }.ifBlank { null },
                        source = line.source,
                        lineNameHint = line.lineName,
                        directionHint = line.direction
                    ).getOrNull()?.let { detail ->
                        line.lineId to LinePoll(
                            buses = detail.buses,
                            fromLineDetail = true,
                            statusText = detail.statusDescription,
                            stops = detail.stops,
                            stopLat = line.boardStopLat,
                            stopLng = line.boardStopLng
                        )
                    }
                }
            }
        }.awaitAll().filterNotNull().toMap()
    }

    companion object {
        /** 缺线时单独请求线路接口的并发上限 */
        const val MAX_CONCURRENT_LINE_REQUESTS = 4

        /** 每轮最多补查的缺线数量；单站台等车时站点请求仍只有 1 次 */
        const val MAX_LINES_PER_POLL = 4

        /** 跨同名站台一起等时，每轮最多请求的候车站台数（每个站台 1 次站点接口） */
        const val MAX_STOP_REQUESTS_PER_POLL = 4
    }
}
