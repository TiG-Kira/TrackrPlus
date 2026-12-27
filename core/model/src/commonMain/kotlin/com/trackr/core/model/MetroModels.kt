package com.trackr.core.model

import kotlinx.serialization.Serializable

/**
 * 高德地铁图（map.amap.com/service/subway）静态线路数据模型。
 *
 * 与实时公交不同，地铁列车位置/到站时间不在高德开放 API 里，这里只做静态展示：
 * 线路走向、站点序列、换乘关系、线路标志色、首末班（高德给得出时）。
 * 坐标为高德 GCJ-02，和项目地图一致。
 */

/** 一个地铁站点。经纬度取自高德 `sl` 字段（GCJ-02），可能为 null（极少数站缺坐标）。 */
@Serializable
data class MetroStation(
    val id: String,
    val name: String,
    val order: Int,
    /** 高德站序坐标，GCJ-02 经纬度，null 表示上游没给坐标 */
    val point: GeoPoint? = null,
    /** 高德线路 id（同一站多条线时由 [lineIds] 收集），`|` 分隔 */
    val lineIds: List<String> = emptyList(),
    /** 是否换乘站（高德 `r` 字段含多个线路 id） */
    val isTransfer: Boolean = false,
    /** 该站可换乘的地铁线路名（含标志色），用于站点 tag 展示 */
    val transfers: List<MetroTransfer> = emptyList()
)

/** 一条地铁线路（含双向站点序列）。 */
@Serializable
data class MetroLine(
    val id: String,
    /** 中文全名，如「地铁1号线(罗宝线)」 */
    val name: String,
    /** 短名，如「1号线/罗宝线」 */
    val shortName: String,
    /** 线路标志色 RRGGBB（不带 #），高德 `cl` 字段 */
    val colorHex: String = "",
    /** 首末班文字（如「06:30 - 23:00」），高德无数据时为空 */
    val hours: String = "",
    /** 站点序列（高德 `st` 字段顺序，即单方向） */
    val stations: List<MetroStation> = emptyList()
) {
    /** 去掉括号备注的基础线名，如「地铁1号线(罗宝线)」→「地铁1号线」 */
    val baseName: String
        get() = name.substringBefore('(').substringBefore('（').trim()

    /** 起点站名 */
    val fromStopName: String get() = stations.firstOrNull()?.name.orEmpty()
    /** 终点站名 */
    val toStopName: String get() = stations.lastOrNull()?.name.orEmpty()
}

/**
 * 路线规划 / 路线详情里点到的高德地铁段名（如「地铁1号线」）能不能对上本 App 的这条地铁线路
 * （如「地铁1号线(罗宝线)」/「1号线/罗宝线」）：全名与短名都按 [isSameLineName] 比。
 */
fun MetroLine.matchesLineName(query: String): Boolean =
    query.isNotBlank() && (isSameLineName(query, name) || isSameLineName(query, shortName))

/** 一个城市的地铁线路集合。 */
@Serializable
data class MetroCityLines(
    val cityName: String,
    /** 高德城市码（如 4403） */
    val cityCode: String,
    val lines: List<MetroLine> = emptyList(),
    /** 数据获取时间戳 */
    val updatedAtMillis: Long = defaultNowMillis()
)

// ---------------------------------------------------------------- 运营时刻表（1.1.7）

/** 时刻表数据来源：动态接口（可刷新）/ 静态内置（运营可能有变化）。 */
@Serializable
enum class MetroTimeSource {
    DYNAMIC, STATIC;

    /** 给用户的来源说明 */
    val disclosure: String
        get() = when (this) {
            DYNAMIC -> "时刻表来自开放数据（每周同步）"
            STATIC -> "静态时刻表，运营可能有变化"
        }
}

/**
 * 一条地铁线路某方向的运营时刻表（1.1.7）。
 *
 * - [firstTrain] / [lastTrain]：按星期 1..7 的首末班（"HH:mm"），下标 0=周一…6=周日；空串表示该日无数据。
 * - [rideSecondsByStop]：从第 0 站到下标站点的累计乘车秒数（来自 Open Metro segments），用于推算站间用时。
 * - [source]：动态 / 静态；[syncedAtMillis]：数据同步时刻（供展示「更新于」）。
 */
@Serializable
data class MetroLineSchedule(
    val networkId: String,
    val lineId: String,
    val lineName: String,
    /** 方向说明（终点站名），如「福保」 */
    val directionLabel: String = "",
    val firstTrain: List<String> = emptyList(),
    val lastTrain: List<String> = emptyList(),
    /** 到每个站点的累计乘车秒数（下标与线路站点序列一致） */
    val rideSecondsByStop: List<Int> = emptyList(),
    val source: MetroTimeSource = MetroTimeSource.DYNAMIC,
    val syncedAtMillis: Long = 0L
) {
    /** 这条线路是否有可用于推算的首末班数据 */
    val hasSchedule: Boolean get() = firstTrain.any { it.isNotBlank() } || lastTrain.any { it.isNotBlank() }

    /** 取某天（dayOfWeek: 1=周一..7=周日）的首末班 */
    fun firstAt(dayOfWeek: Int): String = firstTrain.getOrNull(dayOfWeek - 1).orEmpty()
    fun lastAt(dayOfWeek: Int): String = lastTrain.getOrNull(dayOfWeek - 1).orEmpty()

    /** 到第 [stopIndex] 站的累计乘车秒数；无数据返回 null */
    fun rideSecondsTo(stopIndex: Int): Int? = rideSecondsByStop.getOrNull(stopIndex)
}

/** 某站某方向的时刻推算结果（1.1.7，纯数据，UI 直接展示）。 */
@Serializable
data class MetroPrediction(
    val firstTrain: String,
    val lastTrain: String,
    /** 从首站到本站约需分钟；null = 无乘车时长数据 */
    val rideMinutes: Int?,
    /** 当前是否在这条线的运营时段内（按首末班，粗略；null = 无时刻数据无法判断） */
    val inService: Boolean?,
    val source: MetroTimeSource
) {
    /** 给站卡的一行预测文案 */
    val predictionText: String
        get() = buildString {
            if (firstTrain.isNotBlank() && lastTrain.isNotBlank()) {
                append("首班 $firstTrain · 末班 $lastTrain")
            }
            rideMinutes?.let {
                if (isNotEmpty()) append(" · ")
                append("到此约 $it 分钟")
            }
            if (isEmpty()) append("暂无法追踪")
        }
}

/** 把 "HH:mm" 解析成当天分钟数；非法返回 null */
private fun parseHhMm(value: String): Int? {
    val parts = value.trim().split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}

/**
 * 按运营时刻表推算某站当前情况（1.1.7，纯函数，commonTest 直接测）。
 *
 * [nowMinutes] 为当前时刻的「时*60+分」；[dayOfWeek] 1=周一..7=周日；
 * [stopIndex] 为站点在线路序列中的下标；[hasRideTime] 决定是否带上站间用时。
 * 无首末班数据时 [inService] = null、文案走「暂无法追踪」。
 */
fun predictMetroService(
    schedule: MetroLineSchedule,
    dayOfWeek: Int,
    nowMinutes: Int,
    stopIndex: Int
): MetroPrediction {
    val first = schedule.firstAt(dayOfWeek)
    val last = schedule.lastAt(dayOfWeek)
    val firstMin = parseHhMm(first)
    val lastMin = parseHhMm(last)
    val inService = if (firstMin != null && lastMin != null) nowMinutes in firstMin..lastMin else null
    val rideSec = schedule.rideSecondsTo(stopIndex)
    val rideMinutes = rideSec?.let { (it + 59) / 60 }?.takeIf { it > 0 }
    return MetroPrediction(first, last, rideMinutes, inService, schedule.source)
}
