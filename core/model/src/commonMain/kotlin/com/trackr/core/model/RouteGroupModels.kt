package com.trackr.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 路线所属分类
 */
@Serializable
enum class GroupCategory(val displayName: String) {
    COMMUTE("上班通勤"),
    LEISURE("休闲出行"),
    CUSTOM("自定义"),
    TEMPORARY("地图临时方案")
}

/**
 * 收藏分组的颜色（issue #38）：首页「全部」里按颜色分辨收藏属于哪个分组。
 *
 * 两种：色板里的一个（[Preset]，具体色值由设计系统按深浅色给），或用户在选色面板里自己调的（[Custom]，0xRRGGBB，深浅色都用这一个）。
 * 存储里只存一个字符串 [key]：色板的名字（`BLUE`）或 `#RRGGBB`；读到不认识的按没设颜色处理，见 [fromKey]。
 */
sealed interface GroupColor {
    /** 存储用的字符串 */
    val key: String

    enum class Preset : GroupColor {
        RED, ORANGE, YELLOW, GREEN, TEAL, BLUE, PURPLE, PINK;

        override val key: String get() = name
    }

    /** 自定义颜色，[rgb] = 0xRRGGBB（不带透明度） */
    data class Custom(val rgb: Int) : GroupColor {
        init {
            require(rgb in 0..0xFFFFFF) { "rgb 必须是 0xRRGGBB：$rgb" }
        }

        override val key: String get() = "#" + rgb.toString(16).padStart(6, '0').uppercase()
    }

    companion object {
        /** 色板名字或 `#RRGGBB` -> 颜色；null、空、认不出的都给 null */
        fun fromKey(key: String?): GroupColor? {
            if (key.isNullOrBlank()) return null
            Preset.entries.firstOrNull { it.name == key }?.let { return it }
            val hex = key.removePrefix("#")
            if (!key.startsWith("#") || hex.length != 6 || !hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
            return Custom(hex.toInt(16))
        }
    }
}

/**
 * 收藏中心自定义分组实体
 *
 * @param colorKey 分组颜色存的字符串（[GroupColor.key]），null = 不设颜色（老分组、新建的分组默认都是 null）。
 *   JSON 里叫 `color`；存字符串而不是对象，认不出的值（以后加的颜色）读进来也不会让整份分组解析失败。用 [color] 读。
 */
@Serializable
data class FavoriteGroup(
    val id: String,
    val name: String,
    val sortOrder: Int = 0,
    val isDefault: Boolean = false,
    @SerialName("color") val colorKey: String? = null
) {
    constructor(
        id: String,
        name: String,
        sortOrder: Int = 0,
        isDefault: Boolean = false,
        color: GroupColor?
    ) : this(id, name, sortOrder, isDefault, color?.key)

    /** 分组颜色；没设或存的值认不出时为 null */
    val color: GroupColor? get() = GroupColor.fromKey(colorKey)

    fun withColor(color: GroupColor?): FavoriteGroup = copy(colorKey = color?.key)
}

/**
 * 单段行程中可乘坐的候选公交/地铁线路
 */
@Serializable
data class CandidateLine(
    val cityId: String,
    val cityName: String = "",
    val lineId: String,
    val lineName: String,
    val source: DataSourceType = DataSourceType.CUSTOM,
    val direction: Int = 0,
    val fromStopOrder: Int = 1,
    val toStopOrder: Int = 1,
    val startStopName: String = "",
    val endStopName: String = "",
    val mygolbsCityCode: String? = null,
    /** 候车物理站台信息（跨同名站台一起等时每条线可能在不同站台） */
    val boardPhysicalStId: String? = null,
    val boardStopId: String = "",
    val boardStopLat: Double = 0.0,
    val boardStopLng: Double = 0.0
)

/**
 * 候选线路实时状态信息（一程里勾上的几条线一起等时的卡片胶囊与详情）
 */
@Serializable
data class CandidateLineRealtimeInfo(
    val lineId: String,
    val lineName: String,
    val etaText: String = "",          // e.g. "1 站 · 约 2 分钟"
    val shortChipEta: String = "",     // e.g. "1站" or "等待发车"
    val stopsAway: Int = Int.MAX_VALUE,
    val estimatedMinutes: Int = Int.MAX_VALUE,
    val directionText: String = "",    // e.g. "恒丰工业城方向"
    val vehiclePlate: String = "",     // e.g. "粤B·58921"
    val rideStopsCount: Int = 0,
    val isFastest: Boolean = false
)

/**
 * 地理坐标点（GCJ-02 火星坐标系，与高德地图渲染一致）
 */
@Serializable
data class GeoPoint(
    val lat: Double,
    val lng: Double
)

/**
 * 串联行程中的单程段（例如：第一程、换乘第二程）
 *
 * @param ridePath 主线路（第一条候选线路）的实际乘车行驶轨迹点序列（GCJ-02）
 * @param walkPathBefore 上车前（上一段下车点/起点 POI -> 本段上车站）的步行轨迹点序列（GCJ-02）
 * @param isWaypointStop 本程下车站是不是用户设的途经点：到站后追踪暂停，等用户点「继续」再走下一程（途经点功能）
 */
@Serializable
data class TransitLeg(
    val legIndex: Int,
    val fromStopName: String,
    val fromStopId: String = "",
    val toStopName: String,
    val toStopId: String = "",
    val fromStopLat: Double = 0.0,
    val fromStopLng: Double = 0.0,
    val toStopLat: Double = 0.0,
    val toStopLng: Double = 0.0,
    val candidateLines: List<CandidateLine> = emptyList(),
    val walkingDistanceMeters: Int = 0,
    val ridePath: List<GeoPoint> = emptyList(),
    val walkPathBefore: List<GeoPoint> = emptyList(),
    val isWaypointStop: Boolean = false
) {
    val primaryLine: CandidateLine?
        get() = candidateLines.firstOrNull()

    /**
     * 这一程是否地铁段（1.1.7）：地铁线路无法提供实时车辆追踪，需跳过或暂停等待用户继续。
     * 按主线路名识别（如「地铁1号线」「1号线」），见 [isSubwayLineName]。
     */
    val isMetro: Boolean
        get() = primaryLine?.lineName?.let { isSubwayLineName(it) } == true
}

/**
 * 途经点：路线规划时用户在起点和终点之间插入的停留点。
 * [location] 是选提示时记住的 GCJ-02 "lng,lat"，分段算路时作前一段终点 / 后一段起点，保证坐标衔接。
 */
@Serializable
data class Waypoint(
    val name: String,
    val location: String = "",
    val address: String = "",
    val district: String = ""
) {
    /** 是否拿到了可用于分段衔接的坐标 */
    val hasLocation: Boolean get() = location.contains(",")
}

/**
 * 路线（包含多段换乘行程）
 */
@Serializable
data class TransitGroup(
    val id: String,
    val name: String,
    val category: GroupCategory = GroupCategory.CUSTOM,
    val legs: List<TransitLeg> = emptyList(),
    val isTemporary: Boolean = false,
    val sortOrder: Int = 0,
    val customGroupId: String? = null,
    /** 用户设的途经点（按顺序），用于分段衔接与展示；普通路线为空 */
    val waypoints: List<Waypoint> = emptyList(),
    val createdAt: Long = defaultNowMillis(),
    val updatedAt: Long = defaultNowMillis()
) {
    val totalLegs: Int
        get() = legs.size

    val originStopName: String
        get() = legs.firstOrNull()?.fromStopName.orEmpty()

    val destinationStopName: String
        get() = legs.lastOrNull()?.toStopName.orEmpty()
}

/**
 * 整条路线跨站换乘的追踪会话状态
 */
@Serializable
data class GroupTrackingSessionState(
    val groupId: String = "",
    val groupName: String = "",
    val activeLegIndex: Int = 0,
    val totalLegs: Int = 0,
    val currentLeg: TransitLeg? = null,
    val trackingSessionState: TrackingSessionState? = null,
    val isCompleted: Boolean = false,
    val transferPromptMessage: String? = null
)
