package com.trackr.core.network.provider.chelaile

import com.trackr.core.model.BusLineDetail
import com.trackr.core.model.BusLineDirection
import com.trackr.core.model.BusLineSummary
import com.trackr.core.model.BusStop
import com.trackr.core.model.DataSourceType
import com.trackr.core.model.LineOperatingState
import com.trackr.core.model.LineTimetable
import com.trackr.core.model.LiveBus
import com.trackr.core.model.NearbyStop
import com.trackr.core.model.NearbyStopLineStatus
import com.trackr.core.model.TransitCity
import com.trackr.core.model.TransitSearchResult
import com.trackr.core.network.provider.ITransitProvider
import com.trackr.core.network.provider.model.LineDetailRequest
import com.trackr.core.network.provider.model.StopDetailRequest
import com.trackr.core.network.provider.rule.RuleCodec
import com.trackr.core.network.provider.rule.platformAesDecrypt
import com.trackr.core.network.remote.common.BaseTransitApiClient
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.url
import io.ktor.http.HttpMethod
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 内置「车来了」实时公交数据源。
 *
 * 接口协议、签名与响应解密方式来自反编译安装包中内置的 Chelaile 客户端：
 * - 所有 `/api/` 请求带微信小程序默认参数，并用 `md5(参数串 + 盐)` 生成 `cryptoSign`；
 * - 响应外层是 `jsonr.data`，其中的 `encryptResult` 为 AES-256-ECB + PKCS7 加密的 Base64；
 * - 城市列表 `/wwd/ncitylist` 与逆地理接口直接返回明文 JSON。
 */
class ChelaileTransitProvider(
    httpClient: HttpClient
) : BaseTransitApiClient(httpClient), ITransitProvider {

    override val sourceType: DataSourceType = DataSourceType.CHELAILE

    override val cacheKey: String = "chelaile:v1"

    override fun supportsLine(lineId: String): Boolean = lineId.isNotBlank()

    override fun supportsStop(request: StopDetailRequest): Boolean =
        !request.physicalStId.isNullOrBlank() || !request.stopId.isNullOrBlank()

    override fun supportsLocationRadar(): Boolean = true

    override fun stopDetailIncludesBuses(): Boolean = true

    // ---------------------------------------------------------------------
    // 请求基础设施
    // ---------------------------------------------------------------------

    private val json = Json { isLenient = true; ignoreUnknownKeys = true }

    /** 参数签名：`"k"="v"&...` + 固定盐，取 MD5 小写十六进制 */
    private fun sign(params: Map<String, String>): String {
        val raw = params.entries.joinToString("&") { "\"${it.key}\"=\"${it.value}\"" } + SIGN_SALT
        return RuleCodec.md5Hex(raw.encodeToByteArray())
    }

    private suspend fun requestText(
        path: String,
        extra: Map<String, String>,
        signed: Boolean
    ): String {
        val params = LinkedHashMap<String, String>(DEFAULT_PARAMS)
        params.putAll(extra)
        val finalParams = if (signed) {
            LinkedHashMap<String, String>(params).apply { put("cryptoSign", sign(params)) }
        } else {
            params
        }
        val response = executeHttpCall {
            method = HttpMethod.Get
            url("$BASE_DOMAIN$path")
            finalParams.forEach { (k, v) -> parameter(k, v) }
            header("User-Agent", USER_AGENT)
            header("Referer", REFERER)
            header("xweb_xhr", "1")
            header("Accept", "*/*")
            header("Content-Type", "text")
            header("Accept-Language", "zh-CN,zh;q=0.9")
            header("Sec-Fetch-Site", "cross-site")
            header("Sec-Fetch-Mode", "cors")
            header("Sec-Fetch-Dest", "empty")
        }
        if (!response.isSuccessful) throw IOException("HTTP ${response.code} error for ${response.safeUrl}")
        return response.body
    }

    /** 微信小程序接口：校验外层信封，必要时 AES 解密 `encryptResult` */
    private suspend fun requestEncrypted(path: String, extra: Map<String, String>): JsonElement {
        val body = requestText(path, extra, signed = true)
        return parseEnvelope(body)
    }

    /** 明文接口：直接从根对象取 `data`（或根对象本身） */
    private suspend fun requestPlainData(path: String, extra: Map<String, String>, signed: Boolean): JsonElement {
        val body = requestText(path, extra, signed = signed)
        val root = parseJsonObject(body)
        return root["data"] ?: root
    }

    private fun parseJsonObject(text: String): JsonObject {
        val start = text.indexOf('{')
        if (start < 0) throw IOException("数据源响应不是 JSON")
        var depth = 0
        var inString = false
        var escaped = false
        var end = text.length
        for (i in start until text.length) {
            val c = text[i]
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
            } else {
                when (c) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            end = i + 1
                            break
                        }
                    }
                }
            }
        }
        return try {
            json.parseToJsonElement(text.substring(start, end)) as? JsonObject
                ?: throw IOException("数据源响应不是 JSON 对象")
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException("数据源响应解析失败：${e.message}", e)
        }
    }

    private fun parseEnvelope(body: String): JsonElement {
        val root = parseJsonObject(body)
        val data = (root["jsonr"] as? JsonObject)?.get("data") as? JsonObject
            ?: (root["data"] as? JsonObject)
            ?: throw IOException("数据源响应缺少 data")
        val encrypted = data.str("encryptResult")
        if (encrypted.isBlank()) return data
        return decryptResult(encrypted)
    }

    private fun decryptResult(encrypted: String): JsonElement {
        val cipherBytes = RuleCodec.decodeBase64(encrypted, "encryptResult")
        val plainBytes = RuleCodec.stripPkcs7(
            platformAesDecrypt(RuleCodec.AesMode.ECB, AES_KEY.encodeToByteArray(), null, cipherBytes)
        ) ?: throw IOException("数据源响应解密失败")
        return try {
            json.parseToJsonElement(plainBytes.decodeToString())
        } catch (e: Exception) {
            throw IOException("数据源响应解密后不是合法 JSON", e)
        }
    }

    // ---------------------------------------------------------------------
    // 城市与逆地理
    // ---------------------------------------------------------------------

    override suspend fun getSupportedCities(): List<TransitCity> {
        val data = requestPlainData("/wwd/ncitylist", emptyMap(), signed = false)
        val list = (data as? JsonObject)?.arr("cityList") ?: emptyList()
        return list.mapNotNull { c ->
            val id = c.str("cityId").trim()
            val name = c.str("cityName").trim()
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            TransitCity(
                cityId = id,
                cityName = name,
                pinyin = c.str("pinyin"),
                supportSubway = c.int("supportSubway", 0) == 1,
                isHot = c.int("isHot", 0) == 1
            )
        }
    }

    private suspend fun reverseGeocode(wgsLat: Double, wgsLng: Double): JsonObject? {
        val lat = coord(wgsLat)
        val lng = coord(wgsLng)
        val data = runCatching {
            requestPlainData(
                "/api/transfer/transit!getLocationByGps.action",
                mapOf(
                    "lat" to lat,
                    "lng" to lng,
                    "geo_lat" to lat,
                    "geo_lng" to lng,
                    "gpsType" to "wgs",
                    "geo_type" to "wgs"
                ),
                signed = true
            )
        }.getOrNull() as? JsonObject ?: return null
        return data.obj("regeocode")
    }

    override suspend fun resolveCityByLocation(wgsLat: Double, wgsLng: Double): String? {
        val comp = reverseGeocode(wgsLat, wgsLng)?.obj("addressComponent") ?: return null
        val province = comp.str("province").trim()
        val cityValue = (comp["city"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        val city = cityValue.ifBlank { province }
        return city.ifBlank { null }
    }

    override suspend fun resolveDistrictByLocation(wgsLat: Double, wgsLng: Double): String? {
        val comp = reverseGeocode(wgsLat, wgsLng)?.obj("addressComponent") ?: return null
        return comp.str("district").trim().ifBlank { null }
    }

    override suspend fun resolveLocationByCoords(wgsLat: Double, wgsLng: Double): Pair<String?, String?> {
        val comp = reverseGeocode(wgsLat, wgsLng)?.obj("addressComponent") ?: return null to null
        val province = comp.str("province").trim()
        val cityValue = (comp["city"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        val city = cityValue.ifBlank { province }.ifBlank { null }
        val district = comp.str("district").trim().ifBlank { null }
        return city to district
    }

    // ---------------------------------------------------------------------
    // 搜索
    // ---------------------------------------------------------------------

    override suspend fun search(
        city: TransitCity,
        keyword: String,
        userLat: Double?,
        userLng: Double?
    ): TransitSearchResult {
        val data = requestEncrypted(
            "/api/bus/query!nSearch.action",
            mapOf(
                "cityId" to city.cityId,
                "localCityId" to city.cityId,
                "key" to keyword,
                "supportPhyStn" to "true"
            )
        )
        val result = (data as? JsonObject)?.let { it.obj("result") ?: it } ?: JsonObject(emptyMap())

        val grouped = LinkedHashMap<String, MutableList<JsonObject>>()
        for (l in result.arr("lines")) {
            val key = l.str("lineNo").ifBlank { l.str("name") + "::" + l.str("lineId") }
            grouped.getOrPut(key) { mutableListOf() }.add(l)
        }
        val lines = grouped.values.mapNotNull { rows ->
            val first = rows.firstOrNull() ?: return@mapNotNull null
            val name = first.str("name").ifBlank { first.str("lineNo") }
            if (name.isBlank()) return@mapNotNull null
            val directions = rows.map { l -> toLineDirection(l, city, name) }
            BusLineSummary(
                name = name,
                lineNo = first.str("lineNo"),
                isSubway = first.int("subwayV2", 0) == 1,
                directions = directions,
                source = DataSourceType.CHELAILE
            )
        }

        val stops = result.arr("stations").mapNotNull { s ->
            val id = s.str("sId")
            val name = s.str("sn")
            if (id.isBlank() && name.isBlank()) return@mapNotNull null
            val lat = s.dblOrNull("wgsLat") ?: s.dbl("lat")
            val lng = s.dblOrNull("wgsLng") ?: s.dbl("lng")
            NearbyStop(
                stopId = id,
                name = name,
                distanceMeters = s.intOrNull("distance"),
                wgsLat = lat,
                wgsLng = lng,
                physicalStId = s.str("physicalStId").ifBlank { null },
                namesakeStId = s.str("namesakeStId").ifBlank { null },
                isSubway = s.int("subwayV2", 0) == 1,
                source = DataSourceType.CHELAILE
            )
        }
        return TransitSearchResult(keyword = keyword, lines = lines, stops = stops)
    }

    // ---------------------------------------------------------------------
    // 附近站点 / 站点详情
    // ---------------------------------------------------------------------

    override suspend fun getNearbyStops(
        city: TransitCity,
        wgsLat: Double,
        wgsLng: Double,
        limit: Int
    ): List<NearbyStop> {
        val lat = coord(wgsLat)
        val lng = coord(wgsLng)
        val data = requestEncrypted(
            "/api/bus/stop!encryptedHomePage.action",
            mapOf(
                "cityId" to city.cityId,
                "localCityId" to "undefined",
                "lat" to lat,
                "lng" to lng,
                "geo_lat" to lat,
                "geo_lng" to lng,
                "type" to "5",
                "permission" to "0"
            )
        )
        val near = (data as? JsonObject)?.arr("nearSts") ?: emptyList()
        return near.take(limit).map { toNearbyStop(it, city) }
    }

    override suspend fun getStopDetail(city: TransitCity, request: StopDetailRequest): List<NearbyStop> {
        val lat = request.stationLat?.let(::coord) ?: request.userLat?.let(::coord) ?: ""
        val lng = request.stationLng?.let(::coord) ?: request.userLng?.let(::coord) ?: ""
        val data = requestEncrypted(
            "/api/bus/stop!encryptedPhyStnDetail.action",
            mapOf(
                "cityId" to city.cityId,
                "localCityId" to city.cityId,
                "physicalStId" to (request.physicalStId ?: request.stopId ?: ""),
                "namesakeStId" to (request.namesakeStId ?: ""),
                "firstLineId" to "",
                "stationId" to "",
                "lat" to lat,
                "lng" to lng,
                "geo_lat" to lat,
                "geo_lng" to lng,
                "actionState" to "1",
                "permission" to "0"
            )
        )
        val stations = (data as? JsonObject)?.arr("stationList") ?: emptyList()
        return stations.mapNotNull { st ->
            val id = st.str("sId")
            val name = st.str("sn")
            if (id.isBlank() && name.isBlank()) return@mapNotNull null
            val lines = st.arr("lines").mapNotNull { li -> toNearbyLine(li, city) }
            val metroNames = st.arr("metros").mapNotNull { m -> m.str("fullName").ifBlank { null } }
            if (lines.isEmpty() && metroNames.isEmpty()) return@mapNotNull null
            NearbyStop(
                stopId = id,
                name = name,
                distanceMeters = st.intOrNull("distance"),
                wgsLat = st.dblOrNull("wgsLat") ?: st.dbl("lat"),
                wgsLng = st.dblOrNull("wgsLng") ?: st.dbl("lng"),
                lines = lines,
                subwayLineNames = metroNames,
                source = DataSourceType.CHELAILE
            )
        }
    }

    private fun toNearbyStop(s: JsonObject, city: TransitCity): NearbyStop {
        val lat = s.dblOrNull("wgsLat") ?: s.dbl("lat")
        val lng = s.dblOrNull("wgsLng") ?: s.dbl("lng")
        val lines = s.arr("lines").mapNotNull { li -> toNearbyLine(li, city) }
        val subwayNames = s.arr("subwayV2Lines").mapNotNull { m ->
            val line = m.obj("line")
            line?.str("lineName")?.ifBlank { null } ?: m.str("lineName").ifBlank { null }
        }
        return NearbyStop(
            stopId = s.str("sId"),
            name = s.str("sn"),
            distanceMeters = s.intOrNull("distance"),
            wgsLat = lat,
            wgsLng = lng,
            physicalStId = s.str("physicalStId").ifBlank { null },
            namesakeStId = s.str("namesakeStId").ifBlank { null },
            isSubway = s.int("isSubway", 0) == 1,
            lines = lines,
            subwayLineNames = subwayNames,
            source = DataSourceType.CHELAILE
        )
    }

    private fun toNearbyLine(li: JsonObject, city: TransitCity): NearbyStopLineStatus? {
        val line = li.obj("line") ?: return null
        val lineId = line.str("lineId")
        val name = line.str("name").ifBlank { line.str("lineNo") }
        if (lineId.isBlank() && name.isBlank()) return null
        val target = li.obj("targetStation")
        val targetOrder = target?.int("order", 0) ?: 0
        val status = line.str("shortDesc").trim().ifBlank { line.str("nextOperationTimeDesc").trim() }
        val buses = li.arr("stnStates").map { b -> toLiveBus(b, targetOrder.takeIf { it > 0 }) }
        return NearbyStopLineStatus(
            line = BusLineDirection(
                lineId = lineId,
                name = name,
                lineNo = line.str("lineNo"),
                direction = line.int("direction", 0),
                startStop = line.str("startSn"),
                endStop = line.str("endSn"),
                firstTime = line.str("firstTime"),
                lastTime = line.str("lastTime"),
                price = line.str("price"),
                source = DataSourceType.CHELAILE,
                mygolbsCityCode = city.cityId,
                mygolbsCityName = city.cityName
            ),
            targetOrder = targetOrder,
            targetStopId = target?.str("sId") ?: "",
            targetStopName = target?.str("sn") ?: "",
            statusText = status,
            preArrivalTime = li.str("preArrivalTime").ifBlank { null },
            approachingBuses = buses
        )
    }

    // ---------------------------------------------------------------------
    // 线路详情 / 时刻表
    // ---------------------------------------------------------------------

    override suspend fun getLineDetail(city: TransitCity, request: LineDetailRequest): BusLineDetail {
        val lat = request.wgsLat?.let(::coord) ?: ""
        val lng = request.wgsLng?.let(::coord) ?: ""
        val data = requestEncrypted(
            "/api/bus/line!encryptedLineDetail.action",
            mapOf(
                "cityId" to city.cityId,
                "localCityId" to city.cityId,
                "lineId" to request.lineId,
                "lat" to lat,
                "lng" to lng,
                "geo_lat" to lat,
                "geo_lng" to lng
            )
        ) as? JsonObject ?: JsonObject(emptyMap())
        val lineObj = data.obj("line").orEmpty()
        val lineName = lineObj.str("name").ifBlank {
            lineObj.str("lineNo").ifBlank { request.lineNameHint }
        }
        val lineId = lineObj.str("lineId").ifBlank { request.lineId }
        val line = BusLineDirection(
            lineId = lineId,
            name = lineName,
            lineNo = lineObj.str("lineNo"),
            direction = lineObj.intOrNull("direction") ?: request.directionHint,
            startStop = lineObj.str("startSn"),
            endStop = lineObj.str("endSn"),
            firstTime = lineObj.str("firstTime"),
            lastTime = lineObj.str("lastTime"),
            price = lineObj.str("price"),
            source = DataSourceType.CHELAILE,
            mygolbsCityCode = city.cityId,
            mygolbsCityName = city.cityName
        )

        val stops = data.arr("stations").mapNotNull { s ->
            val sId = s.str("sId")
            val sn = s.str("sn")
            val order = s.int("order", 0)
            if (sId.isBlank() && sn.isBlank()) return@mapNotNull null
            BusStop(
                stopId = sId,
                name = sn,
                order = order,
                wgsLat = s.dblOrNull("wgsLat") ?: s.dbl("lat"),
                wgsLng = s.dblOrNull("wgsLng") ?: s.dbl("lng"),
                physicalStId = s.str("physicalStId").ifBlank { null },
                namesakeStId = s.str("namesakeStId").ifBlank { null },
                metroTransfers = s.arr("metros").mapNotNull { m -> m.str("fullName").ifBlank { null } }
            )
        }

        val targetOrder = data.intOrNull("targetOrder") ?: request.targetOrder ?: 0
        val buses = data.arr("buses").map { b -> toLiveBus(b, targetOrder.takeIf { it > 0 }) }

        val reverse = data.arr("otherlines").firstOrNull()?.let { rev ->
            BusLineDirection(
                lineId = rev.str("lineId"),
                name = lineName,
                lineNo = line.lineNo,
                direction = if (line.direction == 0) 1 else 0,
                startStop = rev.str("startSn"),
                endStop = rev.str("endSn"),
                firstTime = rev.str("firstTime"),
                lastTime = rev.str("lastTime"),
                price = rev.str("price").ifBlank { line.price },
                source = DataSourceType.CHELAILE,
                mygolbsCityCode = city.cityId,
                mygolbsCityName = city.cityName
            )
        }

        val desc = lineObj.str("shortDesc").trim().ifBlank { lineObj.str("desc").trim() }
        val stateCode = lineObj.intOrNull("state")
        val operatingState = when {
            desc.contains("停运") -> LineOperatingState.SUSPENDED
            desc.contains("末班") || desc.contains("不在运营") || stateCode == -3 -> LineOperatingState.ENDED
            stateCode == -1 -> LineOperatingState.WAITING
            stateCode == 1 -> LineOperatingState.NO_REALTIME
            else -> LineOperatingState.RUNNING
        }

        return BusLineDetail(
            line = line,
            reverseDirection = reverse,
            stops = stops,
            buses = buses,
            operatingState = operatingState,
            statusDescription = data.str("depDesc").ifBlank { lineObj.str("shortDesc") },
            nextDepartureFromStart = data.str("preArrivalTime").ifBlank { null },
            targetOrder = targetOrder
        )
    }

    override suspend fun getTimetable(
        city: TransitCity,
        line: BusLineDirection,
        atTimeHHMM: String?
    ): LineTimetable {
        val fallback = LineTimetable(
            lineId = line.lineId,
            lineName = line.name,
            depDesc = line.firstTime.takeIf { it.isNotBlank() }?.let { "首班 $it" }.orEmpty()
        )
        val data = runCatching {
            requestEncrypted(
                "/api/bus/line!preStartTimetableNew.action",
                mapOf(
                    "cityId" to city.cityId,
                    "lineId" to line.lineId,
                    "lineNo" to line.name.ifBlank { line.lineNo },
                    "direction" to line.direction.toString(),
                    "tabType" to "0"
                )
            ) as? JsonObject
        }.getOrNull() ?: return fallback
        val departures = (data["timetable"] as? JsonArray)?.mapNotNull { el ->
            (el as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: (el as? JsonObject)?.str("departureTime")?.takeIf { it.isNotBlank() }
        } ?: emptyList()
        return LineTimetable(
            lineId = line.lineId,
            lineName = line.name,
            nextDeparture = departures.firstOrNull(),
            todayDepartures = departures,
            depDesc = fallback.depDesc
        )
    }

    // ---------------------------------------------------------------------
    // 字段映射
    // ---------------------------------------------------------------------

    private fun toLineDirection(l: JsonObject, city: TransitCity, fallbackName: String): BusLineDirection =
        BusLineDirection(
            lineId = l.str("lineId"),
            name = l.str("name").ifBlank { fallbackName },
            lineNo = l.str("lineNo"),
            direction = l.int("direction", 0),
            startStop = l.str("startSn"),
            endStop = l.str("endSn"),
            firstTime = l.str("firstTime"),
            lastTime = l.str("lastTime"),
            price = l.str("price"),
            source = DataSourceType.CHELAILE,
            mygolbsCityCode = city.cityId,
            mygolbsCityName = city.cityName
        )

    private fun toLiveBus(b: JsonObject, targetOrder: Int?): LiveBus {
        val travel = b.arr("travels").firstOrNull()
        val travelTime = travel?.intOrNull("travelTime") ?: b.intOrNull("travelTime") ?: -1
        val recommTip = travel?.str("recommTip")?.ifBlank { null }
        val order = b.int("order", 0)
        val state = b.int("state", 0)
        val isArrived = state == 1
        val distanceToWait = b.intOrNull("distanceToWaitStn")
        val distanceToDest = b.intOrNull("distanceToDest") ?: b.intOrNull("distanceToTgt")
        val etaSeconds = if (travelTime > 0) travelTime else -1
        // 车来了只给整数目标站序，不给站间插值；到站贴站，在途默认停在两站中点
        @Suppress("UNUSED_VARIABLE")
        val unusedTargetOrder = targetOrder
        val progress = if (isArrived) 1f else 0.5f
        return LiveBus(
            busId = b.str("busId"),
            plateOrFleetNo = b.str("licence").ifBlank { b.str("busDesc") },
            order = order,
            segmentProgress = progress,
            isArrived = isArrived,
            wgsLat = b.dbl("lat"),
            wgsLng = b.dbl("lng"),
            speedKmh = b.dbl("speed"),
            capacityLevel = b.int("capacity", -1),
            distanceToTargetMeters = distanceToWait ?: distanceToDest,
            etaSeconds = etaSeconds,
            expectedArrivalTimeText = recommTip,
            nextStopName = b.str("nextStationName").ifBlank { null }
        )
    }

    private fun coord(value: Double): String = value.toString()

    // ---------------------------------------------------------------------
    // JSON 取值辅助
    // ---------------------------------------------------------------------

    private fun JsonObject.str(key: String, default: String = ""): String =
        (this[key] as? JsonPrimitive)?.contentOrNull ?: default

    private fun JsonObject.int(key: String, default: Int = 0): Int = intOrNull(key) ?: default

    private fun JsonObject.intOrNull(key: String): Int? {
        val v = (this[key] as? JsonPrimitive)?.contentOrNull ?: return null
        return v.toIntOrNull() ?: v.toDoubleOrNull()?.toInt()
    }

    private fun JsonObject.dbl(key: String, default: Double = 0.0): Double = dblOrNull(key) ?: default

    private fun JsonObject.dblOrNull(key: String): Double? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

    private fun JsonObject.arr(key: String): List<JsonObject> =
        (this[key] as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()

    private fun JsonObject?.orEmpty(): JsonObject = this ?: JsonObject(emptyMap())

    private companion object {
        const val BASE_DOMAIN = "https://web.chelaile.net.cn"
        const val SIGN_SALT = "qwihrnbtmj"
        const val AES_KEY = "FF32AE65FBFD19414EAAFF6291A54B42"
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/132.0.0.0 Safari/537.36 MicroMessenger/7.0.20.1781(0x6700143B) NetType/WIFI " +
                "MiniProgramEnv/Windows WindowsWechat/WMPF WindowsWechat(0x63090a13) " +
                "UnifiedPCWindowsWechat(0xf254160a) XWEB/18055"
        const val REFERER = "https://servicewechat.com/wx71d589ea01ce3321/814/page-frame.html"

        val DEFAULT_PARAMS: Map<String, String> = linkedMapOf(
            "s" to "h5",
            "wxs" to "wx_app",
            "sign" to "1",
            "h5RealData" to "1",
            "v" to "3.11.28",
            "src" to "weixinapp_cx",
            "ctm_mp" to "mp_wx",
            "vc" to "2",
            "favoriteGray" to "1",
            "gpstype" to "wgs",
            "geo_type" to "wgs",
            "scene" to "1256"
        )
    }
}
