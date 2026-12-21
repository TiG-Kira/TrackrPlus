package com.trackr.core.model

/**
 * 线路类型关键词：名字里带这些词的属于「专线/快线/旅游线」等特殊线路，
 * 即便结尾是数字（如「旅游专线2」「高峰专线12」）也不补「路」字，避免叫成「旅游专线2路」。
 */
private val SPECIAL_LINE_KEYWORDS = listOf(
    "专线", "快线", "快车", "旅游线", "夜班", "夜宵", "夜间", "深夜",
    "环线", "区间", "支线", "临线", "临时", "定制", "摆渡", "通勤"
)

/**
 * 路号显示规范化：路号以纯数字结尾时补一个「路」字。
 *
 * - 纯数字 / 字母+数字 / 地名+数字（如「388」「T388」「阿城2」「呼兰5」）结尾是数字，补「路」；
 * - 结尾不是数字（「388路」「K1-快线」「地铁1号线」「  388 」）不补；
 * - 含 [SPECIAL_LINE_KEYWORDS] 线路类型词（「旅游专线2」「高峰专线12」）即便数字结尾也不补。
 *
 * 幂等：补过一次后结尾是「路」不再是数字，不会重复追加。
 * 持有脏数据（前后空格等）的调用方应先自行 trim（见 `displayLineName`）。
 */
fun String.withRouteNumberSuffix(): String {
    if (isEmpty()) return this
    if (!last().isDigit()) return this
    if (SPECIAL_LINE_KEYWORDS.any { contains(it) }) return this
    return "${this}路"
}

/**
 * 真实线路名（**数据层用**）：`name` 为空时退回线路号 `lineNo`，绝不补「路」字。
 *
 * 导航参数、`lineNameHint`、追踪目标、收藏存储、`LineTarget` 等一切会被拿去和上游真实线路
 * 比对/匹配的地方都必须用这个。数据源里的线路名就是「388」这样的原值，补字后（「388路」）
 * 再拿去匹配就找不到对应线路（地图线路追踪失配）。
 * 只有最终渲染成文本的 UI 才用 [displayLineName]。
 */
val BusLineDirection.rawLineName: String
    get() = name.trim().ifBlank { lineNo.trim() }

/** 收藏卡的真实线路名（**数据层用**），语义见 [BusLineDirection.rawLineName] */
val FavoriteStationLine.rawLineName: String
    get() = lineName.trim().ifBlank { lineNo.trim() }

/**
 * 线路显示名（**仅 UI 文本用**）：真实名 + 纯数字/字母数字路号补「路」字。
 *
 * 数据源偶尔只给线路号不给线路名（部分线路 `name` 是空串，只有 `lineNo`），
 * 按名字画线路号徽标时就会画成一个空白的圆角块（issue #20）。
 * 注意：绝不要把本属性传给数据层（导航/匹配/存储），那里要用 [rawLineName]。
 */
val BusLineDirection.displayLineName: String
    get() = rawLineName.withRouteNumberSuffix()

/**
 * 收藏卡的线路显示名（**仅 UI 文本用**）。
 *
 * 收藏只存了收藏那一刻拿到的名字：数据源给了空名字、或者是更早的版本存的，名字就是空的，
 * 首页「收藏」、编辑收藏页、桌面小组件里都只剩一个空白徽标（issue #20）。
 * 名字和线路号都为空时返回空串，调用方可以再用实时数据里的名字兜底（见 `BusHomeMapper`）。
 * 注意：绝不要把本属性传给数据层（导航/匹配/存储），那里要用 [rawLineName]。
 */
val FavoriteStationLine.displayLineName: String
    get() = rawLineName.withRouteNumberSuffix()

/**
 * 临时改道标记（issue #41 后续）。
 *
 * 部分数据源改道期间不给单独的字段，只把线路名改成「153路（临时改道）」；改道刚开始那阵站序还可能乱（出现第 900 站）。
 * 页面据此提示用户「今天走向和站点可能和平时不同」，标题用去掉标记的名字。
 */
object TemporaryDiversion {

    /** 「（临时改道）」「(临时改道)」「（临时改道至 X）」这类括号标记，全角半角都认 */
    private val MARKER = Regex("""\s*[（(]\s*(临时改道[^）)]*?)\s*[）)]\s*""")

    /** 线路名里的改道说明（如「临时改道」）；没有改道标记时为 null */
    fun noteOf(lineName: String): String? =
        MARKER.find(lineName)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }

    /** 去掉改道标记后的线路名（「153路（临时改道）」→「153路」）；没有标记时原样返回 */
    fun strip(lineName: String): String = MARKER.replace(lineName, "").trim().ifEmpty { lineName.trim() }
}

/** 这个方向正在临时改道时的说明（如「临时改道」）；没有改道时为 null */
val BusLineDirection.diversionNote: String?
    get() = TemporaryDiversion.noteOf(name)

/** 去掉「（临时改道）」标记的显示名：改道另有提示条，标题不用再挂一截括号 */
val BusLineDirection.displayLineNameWithoutDiversion: String
    get() = TemporaryDiversion.strip(displayLineName)
