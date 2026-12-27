package com.trackr.core.network.remote.amap

import com.trackr.core.model.GeoPoint
import com.trackr.core.model.MetroCityLines
import com.trackr.core.model.MetroLine
import com.trackr.core.model.MetroStation
import com.trackr.core.model.MetroTransfer
import com.trackr.core.model.normalizeMetroColor
import com.trackr.core.network.json.JSONObject
import com.trackr.core.network.remote.common.BaseTransitApiClient
import com.trackr.core.network.remote.common.suspendRunCatching
import io.ktor.client.HttpClient
import io.ktor.client.request.url
import io.ktor.http.HttpMethod

/**
 * 高德地铁图静态数据客户端。
 *
 * 走高德地铁图网页版自用的 `map.amap.com/service/subway` 接口：免 key、不受开放平台每日额度限制、
 * 覆盖全国有地铁的城市，返回线路/站点/坐标/换乘/标志色。只做静态展示——地铁列车实时位置不在高德开放数据里。
 */
class AmapMetroApiClient(
    httpClient: HttpClient
) : BaseTransitApiClient(httpClient), MetroApi {

    companion object {
        private const val SUBWAY_URL = "https://map.amap.com/service/subway?srhdata="

        /** 构造地铁图数据 URL；无该城市映射时返回 null */
        fun buildSubwayUrl(ref: AmapMetroCityCatalog.Ref): String =
            "$SUBWAY_URL${ref.code}_drw_${ref.pinyin}.json"
    }

    /**
     * 拉取一个城市的地铁线路。城市名带「市」也能识别（内部走 [AmapMetroCityCatalog.refOf]）。
     * 无该城市映射 / 接口异常 / 解析失败时返回空列表（由 suspendRunCatching 兜底）。
     */
    override suspend fun getMetroLines(
        cityName: String,
        cityCode: String
    ): Result<MetroCityLines> = suspendRunCatching {
        val ref = AmapMetroCityCatalog.refOf(cityName)
            ?: return@suspendRunCatching MetroCityLines(cityName = cityName, cityCode = cityCode)
        val url = buildSubwayUrl(ref)
        val root = executeJson {
            method = HttpMethod.Get
            url(url)
        }
        val lines = parseSubway(root, cityName, ref.code)
        MetroCityLines(cityName = cityName, cityCode = ref.code, lines = lines)
    }

    /**
     * 解析高德地铁图 JSON。公开给测试直接喂样例串。
     *
     * 数据结构（实测）：
     * ```
     * { "s":"深圳市地铁", "i":"4403",
     *   "l":[ { "kn":"地铁1号线(罗宝线)", "ln":"1号线/罗宝线", "cl":"00AB4F", "li":"...|...",
     *           "st":[ { "n":"罗湖", "sl":"114.118666,22.532083", "r":"...|...", ... } ] } ] }
     * ```
     */
    fun parseSubway(root: JSONObject, cityName: String, cityCode: String): List<MetroLine> {
        val linesArray = root.optJSONArray("l") ?: return emptyList()

        // 先扫一遍建立 线路 id -> (名称, 颜色)，供站点换乘关系反查
        val lineMeta = mutableMapOf<String, Pair<String, String>>()
        for (i in 0 until linesArray.length()) {
            val lineObj = linesArray.optJSONObject(i) ?: continue
            val name = lineObj.optString("kn").ifBlank { lineObj.optString("ln") }
            val color = normalizeMetroColor(lineObj.optString("cl"))
            for (id in lineObj.optString("li").split("|").filter { it.isNotBlank() }) {
                lineMeta.putIfAbsent(id, name to color)
            }
        }

        val result = mutableListOf<MetroLine>()
        for (i in 0 until linesArray.length()) {
            val lineObj = linesArray.optJSONObject(i) ?: continue
            val name = lineObj.optString("kn").ifBlank { lineObj.optString("ln") }
            if (name.isBlank()) continue
            val shortName = lineObj.optString("ln").ifBlank { name }
            val color = normalizeMetroColor(lineObj.optString("cl"))
            val staArray = lineObj.optJSONArray("st") ?: continue

            val stations = mutableListOf<MetroStation>()
            var order = 1
            for (j in 0 until staArray.length()) {
                val s = staArray.optJSONObject(j) ?: continue
                val sName = s.optString("n").trim()
                if (sName.isBlank()) continue
                val point = parseSl(s.optString("sl"))
                val lineIds = s.optString("r").split("|").filter { it.isNotBlank() }.distinct()
                val transfers = lineIds.mapNotNull { id ->
                    lineMeta[id]?.let { (lineName, lineColor) ->
                        MetroTransfer(name = lineName, colorHex = lineColor, lineId = id)
                    }
                }
                stations.add(
                    MetroStation(
                        id = s.optString("sid").ifBlank { s.optString("si") },
                        name = sName,
                        order = order++,
                        point = point,
                        lineIds = lineIds,
                        // 换乘：站点的 r 字段含多个线路 id
                        isTransfer = lineIds.size > 1,
                        transfers = transfers
                    )
                )
            }
            if (stations.isEmpty()) continue
            result.add(
                MetroLine(
                    id = lineObj.optString("li").split("|").firstOrNull { it.isNotBlank() }.orEmpty(),
                    name = name,
                    shortName = shortName,
                    colorHex = color,
                    stations = stations
                )
            )
        }
        return result
    }

    /** 解析高德 `sl` 经纬度 "lng,lat"（GCJ-02） */
    private fun parseSl(raw: String): GeoPoint? {
        if (raw.isBlank()) return null
        val parts = raw.split(",")
        if (parts.size != 2) return null
        val lng = parts[0].trim().toDoubleOrNull() ?: return null
        val lat = parts[1].trim().toDoubleOrNull() ?: return null
        if (lng == 0.0 || lat == 0.0) return null
        return GeoPoint(lat = lat, lng = lng)
    }
}
