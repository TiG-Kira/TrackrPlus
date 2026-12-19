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
