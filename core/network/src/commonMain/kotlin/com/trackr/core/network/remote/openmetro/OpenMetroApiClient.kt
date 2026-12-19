package com.trackr.core.network.remote.openmetro

import com.trackr.core.model.MetroLineSchedule
import com.trackr.core.model.MetroTimeSource
import com.trackr.core.network.json.JSONArray
import com.trackr.core.network.json.JSONObject
import com.trackr.core.network.remote.common.BaseTransitApiClient
import com.trackr.core.network.remote.common.suspendRunCatching
import io.ktor.client.HttpClient
import io.ktor.client.request.url
import io.ktor.http.HttpMethod
import kotlinx.io.IOException
import kotlin.time.Clock

/**
 * Open Metro 开放地铁数据客户端（1.1.7）。
 *
 * `https://openmetro.vercel.app` 提供全国 37 城地铁的只读开放 API（CORS 全开、免鉴权、每周同步），
 * 含站点级首末班时刻表（按星期）和分段乘车时长。用于按运营时刻表推算地铁到站、打「预测」标签。
 *
 * 动态数据不可用时由上层回落静态内置时刻表（见 MetroLineSchedule.source）。
 */
class OpenMetroApiClient(
    httpClient: HttpClient
) : BaseTransitApiClient(httpClient) {

    companion object {
        const val BASE_URL = "https://openmetro.vercel.app/api"
        const val NETWORK_PREFIX = "cn-"

        /** 项目地铁城市中文名 → Open Metro network id；未覆盖的城市返回 null */
        fun networkIdOf(cityName: String): String? {
            val key = cityName.trim()
                .removeSuffix("市").removeSuffix("地铁")
                .replace("特别行政区", "")
            val byName = CITY_TO_NETWORK[key]
            if (byName != null) return byName
            // 容错：传入的已经是 network id
            return if (key.startsWith(NETWORK_PREFIX)) key else null
        }

        /**
         * 从线路名提取可匹配的编号键，如「地铁1号线(罗宝线)」「1号线/罗宝线」→「1号线」；
         * 提取不到（如「ApM线」「广惠城际」）返回清洗后的短名，供 Open Metro 线路名做包含匹配。
         */
        fun lineKeyOf(name: String): String {
            val cleaned = name.substringBefore('(').substringBefore('（').substringBefore('/').trim()
            val number = Regex("""(\d+)\s*号线""").find(cleaned)?.groupValues?.get(1)
            return if (number != null) "${number}号线" else cleaned
        }

        /** Open Metro 线路名是否匹配高德线路名（按编号或短名相等；不做模糊包含，避免 1 号线误匹配 11 号线） */
        fun lineMatches(amapName: String, openName: String): Boolean {
            val aKey = lineKeyOf(amapName)
            val oKey = lineKeyOf(openName)
            if (aKey == oKey) return true
            // 去掉「地铁」前缀后再比一次（高德「地铁1号线」 vs Open「1号线」已由 lineKeyOf 覆盖，这里兜底其它命名）
            return aKey.removePrefix("地铁") == oKey.removePrefix("地铁")
        }

        private val CITY_TO_NETWORK = mapOf(
            "北京" to "cn-beijing", "长春" to "cn-changchun", "长沙" to "cn-changsha",
            "成都" to "cn-chengdu", "重庆" to "cn-chongqing", "大连" to "cn-dalian",
            "福州" to "cn-fuzhou", "广州" to "cn-guangzhou", "贵阳" to "cn-guiyang",
            "杭州" to "cn-hangzhou", "哈尔滨" to "cn-harbin", "合肥" to "cn-hefei",
            "呼和浩特" to "cn-hohhot", "中国香港" to "cn-hongkong", "香港" to "cn-hongkong",
            "济南" to "cn-jinan", "昆明" to "cn-kunming", "兰州" to "cn-lanzhou",
            "中国澳门" to "cn-macau", "澳门" to "cn-macau", "南昌" to "cn-nanchang",
            "南京" to "cn-nanjing", "南宁" to "cn-nanning", "宁波" to "cn-ningbo",
            "青岛" to "cn-qingdao", "上海" to "cn-shanghai", "沈阳" to "cn-shenyang",
            "深圳" to "cn-shenzhen", "石家庄" to "cn-shijiazhuang", "苏州" to "cn-suzhou",
            "太原" to "cn-taiyuan", "天津" to "cn-tianjin", "乌鲁木齐" to "cn-urumqi",
            "武汉" to "cn-wuhan", "无锡" to "cn-wuxi", "厦门" to "cn-xiamen",
            "西安" to "cn-xian", "徐州" to "cn-xuzhou", "郑州" to "cn-zhengzhou"
        )
    }

    /** 拉取原始 JSON 数组（Open Metro 顶层是数组，不是对象） */
    private suspend fun executeJsonArray(path: String): JSONArray {
        val response = executeHttpCall { url("$BASE_URL$path") }
        if (!response.isSuccessful) throw IOException("HTTP ${response.code} from $path")
        val body = response.body.ifBlank { throw IOException("Empty response from $path") }
        return JSONArray(body)
    }

    /**
     * 取某城市某条线路的首末班时刻表（动态）。
     *
     * @param cityName 项目城市名（如「深圳」）
     * @param amapLineName 高德线路名（如「地铁1号线(罗宝线)」），用于匹配 Open Metro 线路
     * @return 匹配到线路且有时刻数据时返回 [MetroLineSchedule]（source=DYNAMIC）；否则 null
     */
    suspend fun getLineSchedule(
        cityName: String,
        amapLineName: String
    ): Result<MetroLineSchedule?> = suspendRunCatching {
        val networkId = networkIdOf(cityName) ?: return@suspendRunCatching null

        // 1. 找线路 id
        val lines = executeJsonArray("/networks/$networkId/lines")
        val matchedLine = (0 until lines.length()).mapNotNull { lines.optJSONObject(it) }
            .firstOrNull { lineMatches(amapLineName, it.optString("name")) }
            ?: return@suspendRunCatching null
        val lineId = matchedLine.optString("id")

        // 2. 首末班时刻表（站点级，按星期）；取该线路方向一组的首条，拿到 7 天首末班
        val timetables = executeJsonArray("/networks/$networkId/timetables")
        val timetable = (0 until timetables.length()).mapNotNull { timetables.optJSONObject(it) }
            .firstOrNull { it.optString("line_id") == lineId }
            ?: return@suspendRunCatching null

        fun optWeekArray(key: String): List<String> {
            val arr = timetable.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).map { arr.optString(it) }
        }
        val firstTrain = optWeekArray("first_train")
        val lastTrain = optWeekArray("last_train")
        if (firstTrain.isEmpty() && lastTrain.isEmpty()) return@suspendRunCatching null

        // 3. 分段乘车时长：按站点序累加，构造「到第 i 站累计秒数」
        val segments = executeJsonArray("/networks/$networkId/segments")
        val rideSecondsByStop = mutableListOf(0)
        (0 until segments.length()).mapNotNull { segments.optJSONObject(it) }
            .filter { it.optString("line_id") == lineId }
            .forEach { seg ->
                val seconds = seg.optInt("travel_time_seconds", 0)
                if (seconds > 0) rideSecondsByStop.add((rideSecondsByStop.lastOrNull() ?: 0) + seconds)
            }

        MetroLineSchedule(
            networkId = networkId,
            lineId = lineId,
            lineName = matchedLine.optString("name").ifBlank { amapLineName },
            directionLabel = timetable.optString("direction_label"),
            firstTrain = firstTrain,
            lastTrain = lastTrain,
            rideSecondsByStop = rideSecondsByStop,
            source = MetroTimeSource.DYNAMIC,
            syncedAtMillis = Clock.System.now().toEpochMilliseconds()
        )
    }
}
