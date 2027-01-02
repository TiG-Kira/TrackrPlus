package com.trackr.ui.screens.search

import com.trackr.core.data.repository.RealtimeRepository
import com.trackr.core.domain.math.CoordTransform
import com.trackr.core.domain.math.RouteProjectionMath
import com.trackr.core.model.BusLineDirection
import com.trackr.core.model.BusStop
import com.trackr.core.model.DataSourceType
import com.trackr.core.model.NearbyStop
import com.trackr.core.model.TransitCity
import com.trackr.core.model.withRouteNumberSuffix

/** 搜索页两种模式：按线路号 / 线路名搜，或按地点、地标、公交站搜并推荐直达。 */
enum class SearchMode { Lines, Places }

/** 地点搜索命中的类型（决定点击后的动作和副标题）。 */
enum class PlaceKind { Poi, Stop, Line }

/**
 * 地点搜索的一条结果。
 *
 * - [PlaceKind.Line] 是线路搜索顺带找到的相关线路，点击直接进线路详情（[direction]）；
 * - [PlaceKind.Stop] / [PlaceKind.Poi] 有坐标（[wgsLat] / [wgsLng]，WGS-84）时点击按当前位置推荐直达。
 */
data class PlaceSearchResult(
    val name: String,
    val detail: String = "",
    val kind: PlaceKind = PlaceKind.Poi,
    val wgsLat: Double = 0.0,
    val wgsLng: Double = 0.0,
    val distanceMeters: Int? = null,
    val stop: NearbyStop? = null,
    val direction: BusLineDirection? = null
) {
    val hasCoordinates: Boolean get() = wgsLat > 0.0 && wgsLng > 0.0
    val key: String get() = "${kind.name}:$name:${direction?.lineId.orEmpty()}"
}

/**
 * 从当前位置到某个地点的一条直达方案：步行到上车站 → 乘若干站 → 下车步行到目标。
 *
 * UI 展示名用 [lineName]（已补「路」），跳线路详情时用 [rawLineName]（数据层的真实线路名）。
 */
data class DirectRouteOption(
    val lineId: String,
    val lineName: String,
    val rawLineName: String,
    val source: DataSourceType,
    val boardStopName: String,
    val alightStopName: String,
    val boardOrder: Int,
    val alightOrder: Int,
    val stopCount: Int,
    val walkBoardMeters: Int,
    val walkAlightMeters: Int
) {
    /** 按步行距离和乘坐站数排序（站数权重更高，少换乘、少坐站优先）。 */
    val score: Int get() = walkBoardMeters + walkAlightMeters + stopCount * PER_STOP_SCORE

    companion object {
        const val PER_STOP_SCORE = 120
    }
}

internal const val DIRECT_RECOMMEND_NEARBY_LIMIT = 12
internal const val DIRECT_RECOMMEND_MAX_RESULTS = 6
internal const val DIRECT_RECOMMEND_MAX_LOOKUPS = 16
internal const val DIRECT_RECOMMEND_MAX_WALK_METERS = 1500

/**
 * 从当前位置推荐直达目的地的公交方案（参考 chelaile-open 的「地点搜索 → 直达推荐」）：
 *
 * 1. 取当前位置附近站点（数量比首页默认的 4 个多一些），收集经过的线路候选；
 * 2. 逐条拉线路详情，在站表里找离起点最近和离目的地最近的站；
 * 3. 两段步行都不超过 [DIRECT_RECOMMEND_MAX_WALK_METERS]，且上车站要在下车站前面；
 * 4. 同一条线路只留评分最好的一条，按评分取前 [maxResults] 条。
 */
internal suspend fun findDirectRoutes(
    realtime: RealtimeRepository,
    city: TransitCity,
    originLat: Double,
    originLng: Double,
    destLat: Double,
    destLng: Double,
    nearbyLimit: Int = DIRECT_RECOMMEND_NEARBY_LIMIT,
    maxResults: Int = DIRECT_RECOMMEND_MAX_RESULTS,
    maxLookups: Int = DIRECT_RECOMMEND_MAX_LOOKUPS
): List<DirectRouteOption> {
    if (originLat <= 0.0 || originLng <= 0.0 || destLat <= 0.0 || destLng <= 0.0) return emptyList()
    val nearby = realtime.getNearbyStops(city, originLat, originLng, nearbyLimit).getOrNull().orEmpty()
    val candidates = LinkedHashMap<String, BusLineDirection>()
    nearby.forEach { stop ->
        stop.lines.forEach { status ->
            val line = status.line
            if (line.lineId.isBlank()) return@forEach
            val key = "${line.source.name}|${line.lineId}|${line.direction}"
            if (key !in candidates) candidates[key] = line
        }
    }
    if (candidates.isEmpty()) return emptyList()

    val bestByLine = LinkedHashMap<String, DirectRouteOption>()
    var lookups = 0
    for (line in candidates.values) {
        if (lookups >= maxLookups) break
        lookups++
        val detail = realtime.getLineDetail(
            city = city,
            lineId = line.lineId,
            targetOrder = null,
            source = line.source,
            lineNameHint = line.name,
            directionHint = line.direction
        ).getOrNull() ?: continue
        val option = bestOptionForLine(
            line = detail.line,
            stops = detail.stops,
            originLat = originLat,
            originLng = originLng,
            destLat = destLat,
            destLng = destLng
        ) ?: continue
        val lineKey = "${option.source.name}|${option.lineId}"
        val existing = bestByLine[lineKey]
        if (existing == null || option.score < existing.score) {
            bestByLine[lineKey] = option
        }
    }
    return bestByLine.values.sortedBy { it.score }.take(maxResults)
}

private fun bestOptionForLine(
    line: BusLineDirection,
    stops: List<BusStop>,
    originLat: Double,
    originLng: Double,
    destLat: Double,
    destLng: Double
): DirectRouteOption? {
    if (stops.isEmpty()) return null
    var boardIndex = -1
    var boardDistance = Int.MAX_VALUE
    var alightIndex = -1
    var alightDistance = Int.MAX_VALUE
    stops.forEachIndexed { index, stop ->
        if (stop.wgsLat <= 0.0 || stop.wgsLng <= 0.0) return@forEachIndexed
        val toBoard = RouteProjectionMath.calculateDistanceMeters(originLat, originLng, stop.wgsLat, stop.wgsLng)
            ?: return@forEachIndexed
        if (toBoard < boardDistance) {
            boardDistance = toBoard
            boardIndex = index
        }
        val toAlight = RouteProjectionMath.calculateDistanceMeters(destLat, destLng, stop.wgsLat, stop.wgsLng)
            ?: return@forEachIndexed
        if (toAlight < alightDistance) {
            alightDistance = toAlight
            alightIndex = index
        }
    }
    if (boardIndex < 0 || alightIndex < 0) return null
    if (boardDistance > DIRECT_RECOMMEND_MAX_WALK_METERS || alightDistance > DIRECT_RECOMMEND_MAX_WALK_METERS) return null
    if (alightIndex <= boardIndex) return null

    val board = stops[boardIndex]
    val alight = stops[alightIndex]
    val rawName = line.name.ifBlank { line.lineNo }.ifBlank { return null }
    return DirectRouteOption(
        lineId = line.lineId,
        lineName = rawName.withRouteNumberSuffix(),
        rawLineName = rawName,
        source = line.source,
        boardStopName = board.name,
        alightStopName = alight.name,
        boardOrder = board.order,
        alightOrder = alight.order,
        stopCount = alightIndex - boardIndex,
        walkBoardMeters = boardDistance,
        walkAlightMeters = alightDistance
    )
}

/** 高德地点提示坐标 "lng,lat"（GCJ-02）→ WGS-84 经纬度；缺失或非法返回 null。 */
internal fun parseAmapLocationToWgs(location: String): Pair<Double, Double>? {
    val parts = location.split(",")
    if (parts.size != 2) return null
    val lng = parts[0].trim().toDoubleOrNull() ?: return null
    val lat = parts[1].trim().toDoubleOrNull() ?: return null
    if (lat <= 0.0 || lng <= 0.0) return null
    return CoordTransform.gcj02ToWgs84(lat, lng)
}

/** WGS-84 经纬度 → 高德提示接口要的 "lng,lat"（GCJ-02）；坐标无效返回 null。 */
internal fun wgsToGcjLocationString(lat: Double, lng: Double): String? {
    if (lat <= 0.0 || lng <= 0.0) return null
    val (gcjLat, gcjLng) = CoordTransform.wgs84ToGcj02(lat, lng)
    return "$gcjLng,$gcjLat"
}
