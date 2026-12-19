package com.trackr.ui.screens.routeplan

import com.trackr.core.model.AmapTipItem
import com.trackr.core.model.AmapTransitSchemeResult
import com.trackr.core.model.TransitGroup
import com.trackr.core.model.TransitLeg
import com.trackr.core.model.Waypoint

/**
 * 途经点分段算路的纯拼接逻辑（不依赖网络 / Compose，commonTest 直接测）。
 *
 * 每段各自算出的第一个方案（最优）按顺序拼成一条完整路线：
 * 起点 → 途经点1 → … → 途经点N → 终点。
 *
 * - 每一段的 legs 顺序拼接，重新编号 [TransitLeg.legIndex]；
 * - 每个中间段的最后一程打上 [TransitLeg.isWaypointStop]，把它的下车站名写成对应途经点，
 *   追踪到这一站就会暂停等用户点「继续」（见 TrackingEngine.reducePoll）；
 * - 合并元数据：时长 / 步行累加，换乘数累加，起终点坐标取首段的起点和末段的终点。
 */
internal object ViaRoutePlanning {

    /** 一条分段结果：拼接后的方案 + 是否所有段都算出了方案 */
    data class Combined(
        val scheme: AmapTransitSchemeResult?,
        val segmentCount: Int,
        val okSegments: Int
    ) {
        val isComplete: Boolean get() = scheme != null && okSegments == segmentCount && segmentCount > 0
    }

    /**
     * 把逐段方案拼成一条完整路线。
     * @param segmentSchemes 每段的最佳方案（下标与途经点顺序一致）；某段为 null 表示该段没查到方案
     * @param waypoints 途经点（顺序），用于命名途经点站、写入 group
     * @param originName 起点名
     * @param destName 终点名
     */
    fun combine(
        segmentSchemes: List<AmapTransitSchemeResult?>,
        waypoints: List<Waypoint>,
        originName: String,
        destName: String
    ): Combined {
        val nonNull = segmentSchemes.filterNotNull()
        if (nonNull.isEmpty()) return Combined(null, segmentSchemes.size, 0)

        val combinedLegs = mutableListOf<TransitLeg>()
        var duration = 0
        var walking = 0
        var transfers = 0
        var cost = ""
        segmentSchemes.forEachIndexed { segIndex, scheme ->
            if (scheme == null) return@forEachIndexed
            duration += scheme.durationMinutes
            walking += scheme.walkingMeters
            transfers += scheme.transferCount
            if (cost.isBlank() && scheme.costYuan.isNotBlank()) cost = scheme.costYuan

            val legs = scheme.group.legs
            legs.forEachIndexed { legInSeg, leg ->
                val isLastLegOfSegment = legInSeg == legs.lastIndex
                // 中间段（不是最后一段）的最后一程 = 到达一个途经点，打暂停标记
                val isWaypoint = isLastLegOfSegment && segIndex < segmentSchemes.lastIndex
                val waypointName = if (isWaypoint) waypoints.getOrNull(segIndex)?.name.orEmpty() else ""
                combinedLegs += leg.copy(
                    legIndex = combinedLegs.size,
                    isWaypointStop = isWaypoint,
                    toStopName = if (isWaypoint && waypointName.isNotBlank()) waypointName else leg.toStopName
                )
            }
        }

        val firstScheme = segmentSchemes.firstOrNull()
        val lastScheme = segmentSchemes.lastOrNull { it != null }
        val groupId = "via-${originName}-${destName}-${waypoints.joinToString("-") { it.name }}"
        val fullName = (listOf(originName) + waypoints.map { it.name } + listOf(destName)).joinToString(" → ")
        val group = TransitGroup(
            id = groupId,
            name = fullName,
            isTemporary = true,
            legs = combinedLegs,
            waypoints = waypoints
        )
        val scheme = AmapTransitSchemeResult(
            title = fullName,
            durationMinutes = duration,
            walkingMeters = walking,
            costYuan = cost,
            transferCount = transfers,
            group = group,
            originPoint = firstScheme?.originPoint,
            destinationPoint = lastScheme?.destinationPoint,
            finalWalkPath = lastScheme?.finalWalkPath.orEmpty()
        )
        return Combined(scheme, segmentSchemes.size, nonNull.size)
    }

    /** 把一条分段方案的每段最佳方案取出来（当每段只有一个候选时用不上；这里取各段第一个方案） */
    fun bestOfEach(segmentResults: List<List<AmapTransitSchemeResult>>): List<AmapTransitSchemeResult?> =
        segmentResults.map { it.firstOrNull() }

    /**
     * 1.1.7：把各段方案做笛卡尔积，组合成多条完整路线（不再只取每段第一个导致「唯一方案」）。
     *
     * - 每段最多取 [maxPerSegment] 个候选（高德一般给多个；限制避免组合爆炸）；
     * - 某段真的只有一个方案时，组合数自然减少（「除非真的唯一」）；
     * - 每个组合用 [combine] 拼成一条完整路线，只保留每段都成功的完整组合；
     * - 按时长、换乘、步行排序，让「最快 / 少换乘 / 少走路」标签有意义；
     * - 最多返回 [maxCombinations] 条。
     */
    fun combineAll(
        segmentResults: List<List<AmapTransitSchemeResult>>,
        waypoints: List<Waypoint>,
        originName: String,
        destName: String,
        maxPerSegment: Int = 3,
        maxCombinations: Int = MAX_VIA_SCHEME_TABS
    ): List<AmapTransitSchemeResult> {
        if (segmentResults.isEmpty() || segmentResults.any { it.isEmpty() }) return emptyList()

        // 每段取前 maxPerSegment 个（已按高德返回顺序，前面的更优）
        val perSegment = segmentResults.map { it.take(maxPerSegment.coerceAtLeast(1)) }

        // 迭代式笛卡尔积：从每条「已选前缀」扩展出下一段的每个候选
        var combos: List<List<AmapTransitSchemeResult>> = listOf(emptyList())
        for (segment in perSegment) {
            combos = combos.flatMap { prefix -> segment.map { scheme -> prefix + scheme } }
            if (combos.isEmpty()) return emptyList()
        }

        return combos.mapNotNull { combo ->
            combine(combo, waypoints, originName, destName).takeIf { it.isComplete }?.scheme
        }
            .distinctBy { it.group.legs.joinToString("|") { leg -> leg.primaryLine?.lineName.orEmpty() + "@" + leg.fromStopName } }
            .sortedWith(compareBy<AmapTransitSchemeResult> { it.durationMinutes }
                .thenBy { it.transferCount }
                .thenBy { it.walkingMeters })
            .take(maxCombinations)
    }
}
