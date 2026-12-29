package com.trackr.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * 数据源标识。
 *
 * Trackr 不内置任何第三方实时公交数据源，只有「用户自行接入」这一种（见 [CustomSourceConfig]）。
 * 旧版本存下来的其他数据源名读出来一律当作 [CUSTOM]。
 */
@Serializable(with = DataSourceTypeSerializer::class)
enum class DataSourceType(val displayName: String) {
    CUSTOM("自定义数据源"),
    CHELAILE("车来了"),
    MYGOLBS("掌公数据"),
    LENZ("灵致数据");

    companion object {
        /** 按名字解析；认不出的（含旧版本的数据源名）都当 [CUSTOM] */
        fun fromName(name: String?): DataSourceType = entries.firstOrNull { it.name == name } ?: CUSTOM
    }
}

/**
 * 引擎运行模式。只剩用户自行接入的数据源一种；保留这个类型是为了不动存储格式和调用方签名。
 */
@Serializable(with = EngineModeSerializer::class)
enum class EngineMode(val displayName: String, val shortLabel: String) {
    CUSTOM("自定义数据源", "自定义"),
    CHELAILE("车来了", "车来了"),
    MYGOLBS("掌公数据", "掌公"),
    LENZ("灵致数据", "灵致");

    companion object {
        /** 按名字解析；认不出的（含旧版本的数据源名）都当 [CUSTOM] */
        fun fromName(name: String?): EngineMode = entries.firstOrNull { it.name == name } ?: CUSTOM
    }
}

internal object DataSourceTypeSerializer : KSerializer<DataSourceType> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("com.trackr.core.model.DataSourceType", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: DataSourceType) = encoder.encodeString(value.name)

    override fun deserialize(decoder: Decoder): DataSourceType = DataSourceType.fromName(decoder.decodeString())
}

internal object EngineModeSerializer : KSerializer<EngineMode> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("com.trackr.core.model.EngineMode", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: EngineMode) = encoder.encodeString(value.name)

    override fun deserialize(decoder: Decoder): EngineMode = EngineMode.fromName(decoder.decodeString())
}

/**
 * 用户自行接入数据源的工作模式：
 * - [PROTOCOL_V1]：连接用户自己部署的、实现了 Trackr 数据源协议 v1（docs/provider-api.md）的服务
 * - [LOCAL_RULE]：导入本地声明式 JSON 规则（docs/rule-schema-v1.md），由客户端直接解释请求与字段映射
 */
@Serializable(with = CustomSourceModeSerializer::class)
enum class CustomSourceMode {
    PROTOCOL_V1,
    LOCAL_RULE;

    companion object {
        fun fromName(name: String?): CustomSourceMode =
            entries.firstOrNull { it.name == name } ?: PROTOCOL_V1
    }
}

internal object CustomSourceModeSerializer : KSerializer<CustomSourceMode> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("com.trackr.core.model.CustomSourceMode", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: CustomSourceMode) = encoder.encodeString(value.name)

    override fun deserialize(decoder: Decoder): CustomSourceMode =
        CustomSourceMode.fromName(decoder.decodeString())
}

/**
 * 用户自行接入的数据源配置（「我的 → 数据源」）。
 *
 * @param mode 数据源模式（默认 [CustomSourceMode.PROTOCOL_V1]，向后兼容旧配置）
 * @param baseUrl 标准协议 v1：用户自己部署的服务地址
 * @param token 可选访问令牌：v1 作为 `Authorization: Bearer <token>`；规则模式作为 `{{token}}` 模板变量
 * @param ruleJson 本地规则模式：导入的声明式 JSON 规则原文（≤ 256 KB）
 * @param ruleName 本地规则模式：规则展示名（来自 JSON 的 `name` 字段）
 * @param ruleDigest 本地规则模式：规则内容稳定摘要，用于缓存失效与重确认判定
 * @param approvedHostsCsv 本地规则模式：导入时静态提取并经用户二次确认的 HTTPS 域名白名单（逗号分隔）
 * @param privacyConfirmed 本地规则模式：用户是否已确认当前规则的域名列表与定位发送提示
 * @param savedRules 导入过的全部本地规则（含当前在用的那份），「我的 → 数据源」里可以切换；
 *   上面几个 rule 字段是当前在用那份的副本，Provider 只读它们。旧版本存的配置没有这个字段，读的时候用 [ruleLibrary]
 */
@Serializable
data class CustomSourceConfig(
    val mode: CustomSourceMode = CustomSourceMode.PROTOCOL_V1,
    val baseUrl: String = "",
    val token: String = "",
    val ruleJson: String = "",
    val ruleName: String = "",
    val ruleDigest: String = "",
    val approvedHostsCsv: String = "",
    val privacyConfirmed: Boolean = false,
    val savedRules: List<SavedRule> = emptyList()
) {
    /**
     * 导入过的规则列表：[savedRules] 里没有当前在用的规则（旧版本只存了一份）时补在最前面。
     * 规则 token 只跟着规则走：在用的是规则时取当前 [token]，否则那份规则没有 token。
     */
    val ruleLibrary: List<SavedRule>
        get() {
            if (ruleJson.isBlank() || ruleDigest.isBlank() || !privacyConfirmed) return savedRules
            if (savedRules.any { it.ruleDigest == ruleDigest }) return savedRules
            val active = SavedRule(
                ruleJson = ruleJson,
                ruleName = ruleName,
                ruleDigest = ruleDigest,
                approvedHostsCsv = approvedHostsCsv,
                token = if (mode == CustomSourceMode.LOCAL_RULE) token else ""
            )
            return listOf(active) + savedRules
        }

    /** 当前在用的是不是这份规则 */
    fun isActiveRule(rule: SavedRule): Boolean =
        mode == CustomSourceMode.LOCAL_RULE && isConfigured && ruleDigest == rule.ruleDigest

    companion object {
        /** 最多存几份规则（每份最大 256 KB，都写在设置文件里） */
        const val MAX_SAVED_RULES = 10
    }

    /** 去掉首尾空白和末尾斜杠后的地址 */
    val normalizedBaseUrl: String
        get() = baseUrl.trim().trimEnd('/')

    /** 本地规则模式经用户确认的 HTTPS 主机白名单（小写、去重） */
    val approvedHosts: Set<String>
        get() = approvedHostsCsv
            .split(',')
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

    /** 是否已完成有效接入配置 */
    val isConfigured: Boolean
        get() = when (mode) {
            CustomSourceMode.PROTOCOL_V1 ->
                normalizedBaseUrl.length > "https://".length &&
                    normalizedBaseUrl.startsWith("https://", ignoreCase = true)
            CustomSourceMode.LOCAL_RULE ->
                ruleJson.isNotBlank() && privacyConfirmed && approvedHosts.isNotEmpty()
        }
}

/**
 * 一份导入过、并经用户确认过访问域名的本地规则。
 *
 * @param ruleDigest 规则内容摘要，用作这份规则的 id（同一份规则重复导入只留一条）
 * @param token 这份规则的 `{{token}}`；每份规则各存各的，切换规则不会把 A 的令牌发给 B 的域名
 */
@Serializable
data class SavedRule(
    val ruleJson: String,
    val ruleName: String = "",
    val ruleDigest: String,
    val approvedHostsCsv: String,
    val token: String = ""
) {
    /** 确认过的域名（小写、去重） */
    val approvedHosts: List<String>
        get() = approvedHostsCsv.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
}

/**
 * 城市实体
 *
 * @param cityId 数据源自己的城市 ID（由用户接入的数据源定义）
 * @param mygolbsCityCode 6 位国标行政区划码。字段名沿用旧版本，保证已存的城市、收藏数据能照常读出
 * @param parentCity 上级地级市（如「北流」→「玉林」），用于县级城市的层级展示与定位校验
 */
@Serializable
data class TransitCity(
    val cityId: String,
    val cityName: String,
    val pinyin: String = "",
    val supportSubway: Boolean = false,
    val isHot: Boolean = false,
    val mygolbsCityCode: String? = null,
    val province: String = "",
    val lenzServerIp: String? = null,
    val lenzServerPort: Int? = null,
    val lenzAreaCode: String? = null,
    /** 朗斯县级公交的上级地级市（如「范县」→「濮阳」），用于同城县级服务器联查 */
    val lenzRegion: String? = null,
    val parentCity: String? = null
) {
    /** 上级地级市（优先通用字段，兼容旧数据的 [lenzRegion]） */
    val effectivePrefecture: String?
        get() = parentCity?.trim()?.takeIf { it.isNotBlank() }
            ?: lenzRegion?.trim()?.takeIf { it.isNotBlank() }

    /** 是否为县级城市（有上级地级市且与自身不同名） */
    val isCountyLevel: Boolean
        get() {
            val pref = effectivePrefecture ?: return false
            val cleanPref = ProvinceCityCatalog.cleanCityName(pref)
            val cleanSelf = ProvinceCityCatalog.cleanCityName(cityName)
            return cleanPref.isNotBlank() && cleanPref != cleanSelf
        }

    /**
     * 城市全局唯一标识（用于 Compose 列表 key，防止 cityId 为空导致 key 重复崩溃）
     */
    val uniqueKey: String
        get() = when {
            cityId.isNotBlank() -> "id_${cityId}_$cityName"
            !mygolbsCityCode.isNullOrBlank() -> "code_${mygolbsCityCode}_$cityName"
            !lenzServerIp.isNullOrBlank() -> "lz_${cityName}_$lenzServerIp"
            else -> "name_$cityName"
        }

    /**
     * 判断是否为同一个城市
     */
    fun matchesCity(other: TransitCity?): Boolean {
        if (other == null) return false
        if (this === other) return true

        // 1. 双方都有 cityId 时按 cityId 严格对比
        if (cityId.isNotBlank() && other.cityId.isNotBlank()) {
            return cityId == other.cityId
        }

        // 2. 至少一方缺 cityId（如 GPS 逆地理推断出的城市对象）：名称归一化后必须一致（"莆田" 与 "莆田市"）
        val selfClean = ProvinceCityCatalog.cleanCityName(cityName)
        val otherClean = ProvinceCityCatalog.cleanCityName(other.cityName)
        if (selfClean.isBlank() || selfClean != otherClean) {
            return false
        }

        // 3. 名称一致且双方都有省份时，省份不能冲突（防止跨省同名县区误匹配）
        val selfProv = province.ifBlank { ProvinceCityCatalog.inferProvince(cityName, mygolbsCityCode ?: lenzAreaCode) }
        val otherProv = other.province.ifBlank { ProvinceCityCatalog.inferProvince(other.cityName, other.mygolbsCityCode ?: other.lenzAreaCode) }
        if (selfProv.isNotBlank() && otherProv.isNotBlank() && selfProv != "其他" && otherProv != "其他") {
            return selfProv == otherProv
        }

        return true
    }
}

/**
 * 只由朗斯「掌上出行」支撑的县级城市（车来了与掌上公交都没有这个城市）
 */
val TransitCity.isLenzOnlyCity: Boolean
    get() = cityId.isBlank() &&
        mygolbsCityCode.isNullOrBlank() &&
        !lenzServerIp.isNullOrBlank()

/**
 * 这个城市能被哪些数据源查到，顺序即优先顺位：车来了 > 掌公数据 > 灵致数据。
 */
fun TransitCity.supportedEngineModes(): List<EngineMode> = buildList {
    if (cityId.isNotBlank()) add(EngineMode.CHELAILE)
    if (!mygolbsCityCode.isNullOrBlank()) add(EngineMode.MYGOLBS)
    if (!lenzServerIp.isNullOrBlank()) add(EngineMode.LENZ)
}

/**
 * 这个城市**这一次**该用哪个数据源。
 *
 * [preferred] 是用户在「我的」里选的默认数据源，支持这个城市就用它；不支持就临时借这个城市
 * 能用的第一顺位源，不回写设置。
 */
fun TransitCity.effectiveEngineMode(preferred: EngineMode): EngineMode {
    val supported = supportedEngineModes()
    return if (preferred in supported) preferred else supported.firstOrNull() ?: preferred
}

/**
 * 线路运营状态
 */
@Serializable
enum class LineOperatingState(val code: Int, val defaultLabel: String) {
    RUNNING(0, "运营中"),
    WAITING(-1, "等待发车"),
    SUSPENDED(-2, "临时停运"),
    ENDED(-3, "末班已过"),
    NO_REALTIME(1, "未开通实时")
}

/**
 * 公交线路方向摘要
 */
@Serializable
data class BusLineDirection(
    val lineId: String,
    val name: String,
    val lineNo: String = "",
    val direction: Int = 0,
    val startStop: String,
    val endStop: String,
    val firstTime: String = "",
    val lastTime: String = "",
    val price: String = "",
    val source: DataSourceType = DataSourceType.CUSTOM,
    val mygolbsCityCode: String = "",
    val mygolbsCityName: String = ""
)

/**
 * 聚合了正反两个方向的公交线路（用于搜索结果或列表展示）
 */
@Serializable
data class BusLineSummary(
    val name: String,
    val lineNo: String,
    val isSubway: Boolean = false,
    val directions: List<BusLineDirection>,
    val source: DataSourceType = DataSourceType.CUSTOM
) {
    val primaryDirection: BusLineDirection?
        get() = directions.firstOrNull { it.direction == 0 } ?: directions.firstOrNull()
}

/**
 * 公交站可换乘的一条地铁线路。
 *
 * 两个数据源给的字段名和颜色写法都不一样，解析时已经统一到这里：
 * - 车来了 `metros[]`：`fullName`「地铁1号线」、`color`「230,0,42」(R,G,B)
 * - 掌上公交 `StationRelatedRouteName[]`：`routename`「1号线」、`route_color`「cc0000」(hex)
 */
@Serializable
data class MetroTransfer(
    /** 上游原样给的名字，如「地铁1号线」「1号线」 */
    val name: String,
    /** 线路色，统一成 `RRGGBB`（不带 `#`）；上游没给就是空串 */
    val colorHex: String = "",
    /** 上游的地铁线路 id（只有车来了给） */
    val lineId: String = "",
    /** 换乘方向（只有车来了附近站给，如「富锦路」） */
    val destName: String = "",
    /** 换乘的地铁站名（只有掌上公交给，如「人民广场（地铁站）」） */
    val stationName: String = "",
) {
    /**
     * 界面用的短名：去掉「地铁」前缀和空格，「地铁1号线」→「1号线」。
     */
    val shortName: String
        get() = name.replace("地铁", "").replace(" ", "").trim().ifBlank { name }
}

/**
 * 把上游各种写法的线路色归一成 `RRGGBB`（不带 `#`）。解析不出来返回空串。
 */
fun normalizeMetroColor(raw: String): String {
    val text = raw.trim().removePrefix("#")
    if (text.isEmpty()) return ""
    if (text.contains(',')) {
        val parts = text.split(',').map { it.trim().toIntOrNull() }
        if (parts.size < 3 || parts.any { it == null }) return ""
        val (r, g, b) = parts
        if (r == null || g == null || b == null) return ""
        if (r !in 0..255 || g !in 0..255 || b !in 0..255) return ""
        return hex2(r) + hex2(g) + hex2(b)
    }
    // 纯 hex：可能是 RRGGBB / AARRGGBB / RGB
    return when (text.length) {
        6 -> if (text.all { it.isHexDigit() }) text.uppercase() else ""
        8 -> if (text.all { it.isHexDigit() }) text.takeLast(6).uppercase() else ""
        3 -> if (text.all { it.isHexDigit() }) text.map { "$it$it" }.joinToString("").uppercase() else ""
        else -> ""
    }
}

private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

private fun hex2(value: Int): String = value.toString(16).padStart(2, '0').uppercase()

/**
 * 判断线路名是否为纯地铁线路（仅用于剔除第三方数据源无法提供实时在途数据的地铁线）。
 * 只认「地铁/轨道交通 + 编号 + 号线」或「编号 + 号线」，并排除接驳、专线等公交特征词。
 */
fun isSubwayLineName(name: String): Boolean {
    val normalized = name
        .replace(" ", "")
        .replace("\u3000", "")
        .substringBefore('(')
        .substringBefore('（')
        .trim()
    if (normalized.isBlank()) return false
    if (SUBWAY_EXCLUDE_KEYWORDS.any { normalized.contains(it) }) return false
    return SUBWAY_LINE_NAME_REGEX.matches(normalized) || BARE_NUMBER_LINE_NAME_REGEX.matches(normalized)
}

private val SUBWAY_EXCLUDE_KEYWORDS = listOf("接驳", "专线", "公交", "巴士", "快线", "环线", "班车", "社区", "高峰")

private val SUBWAY_LINE_NAME_REGEX = Regex("""^(?:地铁|轨道交通)[A-Za-z]?\d+号线$""")

private val BARE_NUMBER_LINE_NAME_REGEX = Regex("""^[A-Za-z]?\d+号线$""")

/**
 * 线路上的站点实体
 */
@Serializable
data class BusStop(
    val stopId: String,
    val name: String,
    val order: Int, // 1-based 站序
    val wgsLat: Double = 0.0,
    val wgsLng: Double = 0.0,
    val physicalStId: String? = null,
    val namesakeStId: String? = null,
    val statusNote: String? = null, // 如掌上公交“响应式停靠”、“临时不停靠”
    /**
     * 该站本轮**暂时不停靠**（车来了「该站不停靠」、掌上公交 stationsStatus=0）。
     */
    val isSuspended: Boolean = false,
    val metroTransfers: List<MetroTransfer> = emptyList()
) {
    companion object {
        /** 「暂时不停靠」的说明文字 */
        const val SUSPENDED_NOTE: String = "该站不停靠"
    }
}

/**
 * 实时在途公交车实体
 * @param order 正在接近（或已停靠）的目标站点 1-based 站序
 * @param segmentProgress 车辆在 (order-1) -> order 之间的插值比例 [0.0, 1.0]；已到站时恒为 1.0
 * @param isArrived true = 已到站停靠 (state == 1)，false = 在途行驶 (state == 0)
 * @param etaSeconds 距离当前查询目标站（或终点站）的剩余秒数，<=0 表示无预测或已过站
 */
@Serializable
data class LiveBus(
    val busId: String,
    val plateOrFleetNo: String,
    val order: Int,
    val segmentProgress: Float = 1.0f,
    val isArrived: Boolean = false,
    val wgsLat: Double = 0.0,
    val wgsLng: Double = 0.0,
    val speedKmh: Double = 0.0,
    val capacityLevel: Int = 0, // 0=舒适, 1=适中, 2=拥挤, -1=未知
    val distanceToTargetMeters: Int? = null,
    val etaSeconds: Int = -1,
    val expectedArrivalTimeText: String? = null, // 如 "21:03"
    val nextStopName: String? = null
) {
    /**
     * 过滤系统内部机器哈希（如 40 位 SHA-1）后的友好展示名称
     */
    val friendlyPlate: String
        get() = sanitizePlateOrFleetNo(plateOrFleetNo).ifBlank {
            if (isArrived) "已进站车辆" else "在途车辆"
        }

    /**
     * [segmentProgress] 是否可信：上游已到站，或车辆坐标有效。
     * 车辆坐标缺失时上游投影默认返回 1.0，只能用于 UI 展示，不能作为到站判定依据。
     */
    val hasValidProgress: Boolean
        get() = isArrived || (wgsLat != 0.0 && wgsLng != 0.0)
}

/**
 * 车牌/自编号有效性过滤与清洗：
 * 过滤掉系统内部生成的机器标识（如 32 位 MD5、40 位 SHA-1 内部 busId、UUID 等），
 * 仅保留人类可读的真实车牌（如“沪A·D8866”）或车辆自编号（如“417”、“K102”）。
 */
fun sanitizePlateOrFleetNo(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    val trimmed = raw.trim()
    val hasChinese = trimmed.any { it in '\u4e00'..'\u9fa5' }
    if (hasChinese) {
        return if (trimmed.length <= 12) trimmed else ""
    }
    // 无汉字时：判定是否为长机器标识（如 40 位 SHA-1、32 位 MD5、UUID、或长数字串）
    val isMachineId = trimmed.length >= 10 || (trimmed.contains('-') && trimmed.length >= 8)
    if (isMachineId) {
        return ""
    }
    // 纯英文/数字/常见符号的自编号，控制在合理长度内
    return if (trimmed.all { it.isLetterOrDigit() || it in "·- " }) trimmed else ""
}

/**
 * 完整线路详情（含站点序列、全线车辆、反向线路信息、运营状态）
 */
@Serializable
data class BusLineDetail(
    val line: BusLineDirection,
    val reverseDirection: BusLineDirection? = null,
    val stops: List<BusStop>,
    val buses: List<LiveBus>,
    val operatingState: LineOperatingState = LineOperatingState.RUNNING,
    val statusDescription: String = "",
    val nextDepartureFromStart: String? = null,
    val targetOrder: Int = 0,
    val updatedAtMillis: Long = defaultNowMillis()
)

/**
 * 附近站点卡片中的单条途经线路实时状态
 */
@Serializable
data class NearbyStopLineStatus(
    val line: BusLineDirection,
    val targetOrder: Int,
    val targetStopId: String,
    val targetStopName: String,
    val statusText: String = "",
    val preArrivalTime: String? = null,
    val approachingBuses: List<LiveBus> = emptyList()
)

/**
 * 附近公交站实体
 */
@Serializable
data class NearbyStop(
    val stopId: String,
    val name: String,
    val distanceMeters: Int? = null,
    val wgsLat: Double = 0.0,
    val wgsLng: Double = 0.0,
    val physicalStId: String? = null,
    val namesakeStId: String? = null,
    val isSubway: Boolean = false,
    val lines: List<NearbyStopLineStatus> = emptyList(),
    val subwayLineNames: List<String> = emptyList(),
    /** 这一站经过的地铁线（含线路标志色）。 */
    val metroTransfers: List<MetroTransfer> = emptyList(),
    val source: DataSourceType = DataSourceType.CUSTOM,
    /**
     * 同名站台数：这个站名下一共有几个站台。
     */
    val platformCount: Int = 1,
    /** 混合站点按线路方向拆出的逻辑分组，实际站台留空。 */
    val directionGroup: Int? = null
)

/**
 * 判断是否为纯地铁站点（仅用于剔除无法提供地面实时公交追踪的独立地铁站，绝不误伤同名地面公交站）。
 *
 * 识别规则：
 * 1. 结构化标记：[NearbyStop.isSubway] 为 true。
 * 2. 常见地铁站后缀标记：站点名称以 "（M）" 或 "(M)" 结尾（如 "湖滨中路站（M）"）。
 * 3. 常见地铁站括号标记：站点名称包含 "（地铁站）" 或 "(地铁站)"（如 "湖滨中路（地铁站）"）。
 *
 * 注意：不使用模糊的 "地铁" 匹配或 "endsWith(\"地铁站\")"，以防误伤名称以地铁站命名的普通地面公交站（如 "高新园地铁站" 公交停靠站）。
 */
val NearbyStop.isPureSubwayStation: Boolean
    get() {
        if (isSubway) return true
        val trimmed = name.trim()
        return trimmed.endsWith("（M）", ignoreCase = true) ||
                trimmed.endsWith("(M)", ignoreCase = true) ||
                trimmed.contains("（地铁站）") ||
                trimmed.contains("(地铁站)")
    }

/**
 * 混合搜索结果
 */
@Serializable
data class TransitSearchResult(
    val keyword: String,
    val lines: List<BusLineSummary> = emptyList(),
    val stops: List<NearbyStop> = emptyList()
)

/**
 * 发车时刻表时段分块
 */
@Serializable
data class TimetableSegment(
    val fromTime: String,
    val toTime: String,
    val intervalMinutes: Int = -1,
    val intervalTips: String = "",
    val departures: List<String> = emptyList()
)

/**
 * 始发站发车时刻表（含今日预测与昨日实际班次回落）
 */
@Serializable
data class LineTimetable(
    val lineId: String,
    val lineName: String,
    val nextDeparture: String? = null,
    val nextDepartureSource: String? = null, // "今日发车预测" | "昨日实际班次"
    val todayDepartures: List<String> = emptyList(),
    val yesterdayDepartures: List<String> = emptyList(),
    val segments: List<TimetableSegment> = emptyList(),
    val depDesc: String = ""
)

/**
 * 收藏的「线路 + 候车站」组合（用于首页通勤卡、桌面小组件、一键通知栏追踪）
 */
@Serializable
data class FavoriteStationLine(
    val id: String, // "${cityId}_${lineId}_${targetOrder}"
    val cityId: String,
    val cityName: String,
    val lineId: String,
    val lineName: String,
    val lineNo: String = "",
    val direction: Int = 0,
    val startStop: String,
    val endStop: String,
    val targetStopId: String,
    val targetStopName: String,
    val targetOrder: Int,
    val totalStops: Int = 0,
    val wgsLat: Double = 0.0,
    val wgsLng: Double = 0.0,
    val source: DataSourceType = DataSourceType.CUSTOM,
    val mygolbsCityCode: String = "",
    val addedAtMillis: Long = defaultNowMillis()
)

/**
 * 分组换乘单程的追踪阶段：
 * - [WAITING_BOARD] 等车阶段，目标是上车站（fromStopOrder），只考虑未过上车站的车
 * - [ON_BOARD] 已上车阶段，锁定具体车辆，目标是下车站（toStopOrder）
 * - [SINGLE] 单线路（非分组）追踪，保留原有“车到我所在站”语义
 */
@Serializable
enum class LegPhase {
    SINGLE,
    WAITING_BOARD,
    ON_BOARD
}

/**
 * 实时乘车/候车通知栏追踪会话状态
 */
@Serializable
data class TrackingSessionState(
    val isActive: Boolean = false,
    val cityId: String = "",
    val lineId: String = "",
    val lineName: String = "",
    val endStopName: String = "",
    val targetStopId: String = "",
    val targetStopName: String = "",
    val targetOrder: Int = 0,
    val totalStops: Int = 0,
    val startTrackingOrder: Int = 1,
    val currentBusId: String? = null,
    val currentBusOrder: Int = 0,
    val currentBusProgress: Float = 0f,
    /**
     * 锁定车辆实时正驶向/刚停靠的站名（来自 LiveBus.nextStopName）。
     * AT THE REAL-TIME STOP：通知里「下一站/即将到达/本站: <站名>」用的就是这个，不是 targetStopName（下车站）。
     * 空串表示数据源没给站名，此时通知不追加实时站那部分。
     */
    val currentBusNextStopName: String = "",
    /**
     * 锁定车辆相对 [currentBusNextStopName] 这一站的阶段（按实时站状态判，不是相对下车站）。
     * 取值见 ArrivalRules：ON_WAY=在途（下一站）/ IMMINENT=逼近未停靠（即将到达）/ STOPPED=已停靠（本站）。
     */
    val currentBusNextStopPhase: Int = 0,
    /**
     * 锁定车辆到 [currentBusNextStopName] 这一站的剩余距离（米，来自 LiveBus.distanceToTargetMeters）。
     * 通知里「下一站/即将到达: <站名> · <距离>」用它跟站名一起显示；null 或 <=0 表示数据源没给，不带距离。
     * 不参与「本站」口径（车已停靠时距离一般为 0，无意义）。
     */
    val currentBusNextStopDistanceMeters: Int? = null,
    val isBusArrivedAtStop: Boolean = false,
    val stopsRemaining: Int = -1,
    val etaSeconds: Int = -1,
    val expectedArrivalTime: String? = null,
    val alertThresholdStops: Int = 2,
    val hasTriggeredApproachingAlert: Boolean = false,
    val hasTriggeredArrivedAlert: Boolean = false,
    val groupId: String? = null,
    val groupName: String? = null,
    val currentLegIndex: Int = 0,
    val totalLegs: Int = 1,
    val statusSummary: String = "正在连接实时公交数据…",
    val updatedAtMillis: Long = defaultNowMillis(),
    /** 整次追踪开始时间；用于限制网络异常或停运时的最长追踪时长。 */
    val startedAtMillis: Long = updatedAtMillis,
    /** 定时提醒设定的自动结束时刻（墙钟毫秒，issue #82）；仅在未上车等车阶段生效，null = 不设 */
    val autoStopAtMillis: Long? = null,
    // 分组换乘两阶段追踪字段
    val legPhase: LegPhase = LegPhase.SINGLE,
    /** 上车站站序（WAITING_BOARD 阶段目标；ON_BOARD 阶段锁定车辆的 fromStopOrder） */
    val boardStopOrder: Int = 0,
    /** 上车站名称 */
    val boardStopName: String = "",
    /** 已上车后锁定的车辆 busId */
    val lockedBusId: String? = null,
    /** 锁定车辆当前是否信号丢失（从实时数据中消失） */
    val isSignalLost: Boolean = false,
    /** 单线路模式：正在追踪的车辆连续从数据里消失的轮询次数（短暂消失时保持原车） */
    val missingBusPolls: Int = 0,
    // 定位上车检测（路线、一起等始终使用；单线路只在开着「上车后自动结束追踪」时使用）
    /** 待确认的车：WAITING_BOARD 里车已到上车站，或 SINGLE 里车已停到候车站；null 表示没有待确认的车 */
    val boardingCandidateBusId: String? = null,
    /** 进入待确认的时刻（墙钟毫秒），用于超时兜底 */
    val boardingCandidateSinceMillis: Long = 0L,
    /** 连续满足“已上车”条件的轮询次数 */
    val boardingConfirmStreak: Int = 0,
    /** 连续满足“没赶上”条件的轮询次数 */
    val boardingMissStreak: Int = 0,
    /** 最近一次用于判上车的定位单调时钟时间；同一定位只计一次 */
    val boardingLastFixElapsedMillis: Long = -1L,
    /**
     * 判上车：第一次「看着像上了车」的那个定位的单调时刻（和 [boardingLastFixElapsedMillis] 同一时基）；-1 = 暂无。
     * 要隔一段时间之后的另一个定位也这么说、且人确实往前移动了，才算真上了车
     */
    val boardingPositiveFixElapsedMillis: Long = -1L,
    /** 第一次「看着像上了车」的定位坐标（WGS-84），用来核对两次定位之间人真的在跟着走、不是原地不动 */
    val boardingPositiveLat: Double = 0.0,
    val boardingPositiveLng: Double = 0.0,
    /** 手动确认上车后尚未锁到车的补查次数 */
    val boardingLockAttempts: Int = 0,
    /** ON_BOARD：疑似锁错车时，离用户更近的那辆车 */
    val relockCandidateBusId: String? = null,
    /** 连续满足“应改锁 [relockCandidateBusId]”条件的轮询次数 */
    val relockStreak: Int = 0,
    /** 单线路：刚从候车站开走但当轮尚无可用定位的车辆 busId，供定位随后到达时追回 */
    val recentDepartedBusId: String? = null,
    /** 记录 [recentDepartedBusId] 的墙钟毫秒 */
    val recentDepartedAtMillis: Long = 0L,
    /**
     * 单线路判上车：最近一次定位落在候车站附近的墙钟毫秒（站旁记忆，issue #49）。
     * 车到站 / 过站那一轮恰好没定位时，凭它照样开始确认；0 = 没在站旁出现过
     */
    val nearWaitStopAtMillis: Long = 0L,
    /**
     * 单线路判上车：开始「补判」的墙钟毫秒（issue #49）。人在站旁时有车到站 / 过站就记下，之后一段时间里
     * 待确认放掉了也照样看定位，一旦人沿线过了站就判上车；0 = 没在补判
     */
    val boardWatchSinceMillis: Long = 0L,
    /** 单线路：候车站坐标（WGS-84，线路详情给的），0 = 还不知道；用来区分同名的对向站 */
    val targetStopLat: Double = 0.0,
    val targetStopLng: Double = 0.0,
    /** 单线路「追这辆车」（issue #52）：只追这一辆，不换车；null = 不指定 */
    val pinnedBusId: String? = null,
    /** [pinnedBusId] 的车牌 */
    val pinnedPlate: String = "",
    /**
     * 途经点暂停（途经点功能）：非空 = 已到达这个途经点、追踪暂停（轮询停止，但追踪卡片与常驻通知都保留），
     * 等用户点通知上的「继续」再走下一程；空 = 正常追踪。值是途经点站名，通知/卡片据此写「已到途经点 X」。
     */
    val pausedAtWaypoint: String = "",
    /**
     * 地铁段暂停（1.1.7）：非空 = 前方/当前处于地铁段、追踪暂停等待用户坐完地铁点「继续」。
     * 与 [pausedAtWaypoint] 一样：会话仍 isActive，追踪卡片与常驻通知都保留，poller 停止轮询。
     * 值是地铁线路名，通知/卡片据此写「地铁段 X · 暂无法追踪」。
     */
    val pausedAtMetro: String = "",
    // 上车后 GPS 辅助追踪（在途页「GPS 追踪」）
    /**
     * 本轮是否用了 GPS 辅助（定位投影到线路站表）：配置了高德 Key 且 ON_BOARD 阶段有可用定位时为 true。
     * 用于在途页 / 卡片显示「GPS 追踪中」。
     */
    val gpsAssistActive: Boolean = false,
    /**
     * 当前「车辆」是 GPS 虚拟车：锁定车辆从数据消失（信号丢失 / 剩 -1 站 / 车队外调无数据）时，
     * 用用户定位沿线路站表虚拟出一辆「当前车辆」继续报站。显示端据此标「当前车辆」。
     */
    val isVirtualBus: Boolean = false,
    /**
     * GPS/融合口径到下车站的沿线剩余距离（米）。公交数据给不出距离时由 GPS 沿线里程差得出；
     * null = 没有可用定位或算不出来。
     */
    val remainingDistanceMeters: Int? = null,
    /** 上轮 GPS 投影的沿线里程（米，站表折线）：只前进不后退（容忍小幅抖动），防定位漂移导致站序回跳 */
    val gpsAlongMeters: Double = 0.0,
    /**
     * 用户在通知 / 追踪卡片点过「不是本车」（防车辆识别错误）：第二次点击后只信 GPS，
     * 不再自动锁车（[GroupLegTracker] 跳过 pickBoardedBus，直接用定位虚拟「当前车辆」）。
     */
    val gpsOnlyRequested: Boolean = false
) {
    /** 单线路只追指定的一辆车（issue #52） */
    val isPinnedBus: Boolean
        get() = legPhase == LegPhase.SINGLE && pinnedBusId != null

    /**
     * 路线追踪（路线规划 / 路线详情「开始追踪」的 [TrackingTarget.Route]，含多程换乘）：
     * 到达下车站时全局文案把「目标站」写作「目的站」；站点追踪（站点详情「一起等」）和
     * 线路页追踪（「追踪这班车」「追这辆车」）仍写「目标站」。
     * 路线会话的 state 都带 [groupId]（见 TrackingEngine.routeLegSession /
     * WatchTogetherTracker.beginForRouteLeg），其余会话为空。
     */
    val isRouteTracking: Boolean
        get() = groupId != null

    /** 是否停在途经点等待用户继续 */
    val isPausedAtWaypoint: Boolean get() = pausedAtWaypoint.isNotBlank()

    /** 是否停在地铁段等待用户继续（1.1.7） */
    val isPausedAtMetro: Boolean get() = pausedAtMetro.isNotBlank()

    /** 是否处于任何暂停态（途经点 / 地铁段）——poller 停轮询、通知保留「继续」按钮 */
    val isPaused: Boolean get() = isPausedAtWaypoint || isPausedAtMetro

    /** 车已到上车站，正在用定位确认用户是否上车 */
    val isAwaitingBoardingConfirmation: Boolean
        get() = (legPhase == LegPhase.WAITING_BOARD || legPhase == LegPhase.SINGLE) && boardingCandidateBusId != null

    companion object {
        /** [currentBusNextStopPhase] 在途：车还没贴近实时下一站，文案「下一站」 */
        const val NEXT_STOP_ON_WAY = 0
        /** [currentBusNextStopPhase] 逼近但未停靠：文案「即将到达」 */
        const val NEXT_STOP_IMMINENT = 1
        /** [currentBusNextStopPhase] 已停靠实时站：文案「本站」 */
        const val NEXT_STOP_STOPPED = 2
    }
}
