package com.trackr.core.network.provider

import com.trackr.core.model.BusLineDetail
import com.trackr.core.model.BusLineDirection
import com.trackr.core.model.BusLineSummary
import com.trackr.core.model.DataSourceType
import com.trackr.core.model.LineTimetable
import com.trackr.core.model.NearbyStop
import com.trackr.core.model.TransitCity
import com.trackr.core.model.TransitSearchResult
import com.trackr.core.network.provider.model.LineDetailRequest
import com.trackr.core.network.provider.model.StopDetailRequest

/**
 * 默认数据源路由：用户自行接入了数据源（标准协议 / 本地规则）时优先用自定义数据源，
 * 尚未接入时自动回落到内置数据源（车来了）。
 *
 * 对上层伪装成 [DataSourceType.CUSTOM] 数据源，保证 [com.trackr.core.data.provider.TransitProviderCoordinator]
 * 的「按数据源取 Provider」逻辑不需要改动。
 */
class DefaultSourceTransitProvider(
    private val customProvider: ITransitProvider,
    private val builtinProvider: ITransitProvider,
    private val useBuiltin: () -> Boolean
) : ITransitProvider {

    override val sourceType: DataSourceType = DataSourceType.CUSTOM

    private fun active(): ITransitProvider = if (useBuiltin()) builtinProvider else customProvider

    override val cacheKey: String
        get() = if (useBuiltin()) "builtin:${builtinProvider.cacheKey}" else customProvider.cacheKey

    override fun supportsLine(lineId: String): Boolean = active().supportsLine(lineId)

    override fun supportsStop(request: StopDetailRequest): Boolean = active().supportsStop(request)

    override fun supportsLocationRadar(): Boolean = active().supportsLocationRadar()

    override fun stopDetailIncludesBuses(): Boolean = active().stopDetailIncludesBuses()

    override suspend fun isCityReachable(city: TransitCity): Boolean = active().isCityReachable(city)

    override suspend fun listAllLines(city: TransitCity): List<BusLineSummary>? = active().listAllLines(city)

    override suspend fun getSupportedCities(): List<TransitCity> = active().getSupportedCities()

    override suspend fun resolveCityByLocation(wgsLat: Double, wgsLng: Double): String? =
        active().resolveCityByLocation(wgsLat, wgsLng)

    override suspend fun resolveDistrictByLocation(wgsLat: Double, wgsLng: Double): String? =
        active().resolveDistrictByLocation(wgsLat, wgsLng)

    override suspend fun resolveLocationByCoords(wgsLat: Double, wgsLng: Double): Pair<String?, String?> =
        active().resolveLocationByCoords(wgsLat, wgsLng)

    override suspend fun search(
        city: TransitCity,
        keyword: String,
        userLat: Double?,
        userLng: Double?
    ): TransitSearchResult = active().search(city, keyword, userLat, userLng)

    override suspend fun getNearbyStops(
        city: TransitCity,
        wgsLat: Double,
        wgsLng: Double,
        limit: Int
    ): List<NearbyStop> = active().getNearbyStops(city, wgsLat, wgsLng, limit)

    override suspend fun getStopDetail(city: TransitCity, request: StopDetailRequest): List<NearbyStop> =
        active().getStopDetail(city, request)

    override suspend fun getLineDetail(city: TransitCity, request: LineDetailRequest): BusLineDetail =
        active().getLineDetail(city, request)

    override suspend fun getTimetable(
        city: TransitCity,
        line: BusLineDirection,
        atTimeHHMM: String?
    ): LineTimetable = active().getTimetable(city, line, atTimeHHMM)
}
