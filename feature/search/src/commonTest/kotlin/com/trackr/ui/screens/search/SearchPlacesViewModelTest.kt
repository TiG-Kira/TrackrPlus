package com.trackr.ui.screens.search

import com.trackr.core.data.repository.RoutePlanRepository
import com.trackr.core.model.AmapTipItem
import com.trackr.core.model.BusLineDetail
import com.trackr.core.model.BusLineDirection
import com.trackr.core.model.BusLineSummary
import com.trackr.core.model.BusStop
import com.trackr.core.model.NearbyStop
import com.trackr.core.model.NearbyStopLineStatus
import com.trackr.core.model.TransitCity
import com.trackr.core.model.TransitSearchResult
import com.trackr.core.testing.FakeRealtimeRepository
import com.trackr.core.testing.FakeSearchHistoryRepository
import com.trackr.core.testing.FakeSettingsRepository
import com.trackr.core.testing.FakeUserLocationStore
import com.trackr.core.testing.MainDispatcherHolder
import com.trackr.core.testing.RecordingSearchRealtimeRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SearchPlacesViewModelTest {

    private val main = MainDispatcherHolder()

    private val shanghai = TransitCity(cityId = "034", cityName = "上海", pinyin = "shanghai", province = "直辖市")
    private val originLat = 31.2304
    private val originLng = 121.4737
    private val destLat = 31.2350
    private val destLng = 121.4800

    private lateinit var settings: FakeSettingsRepository
    private lateinit var delegate: FakeRealtimeRepository
    private lateinit var realtime: RecordingSearchRealtimeRepository
    private lateinit var history: FakeSearchHistoryRepository
    private lateinit var userLocation: FakeUserLocationStore

    @BeforeTest
    fun setup() {
        main.install()
        settings = FakeSettingsRepository(initialCity = shanghai)
        delegate = FakeRealtimeRepository()
        realtime = RecordingSearchRealtimeRepository(delegate)
        history = FakeSearchHistoryRepository()
        userLocation = FakeUserLocationStore()
        userLocation.updateUserLocation(originLat, originLng)
    }

    @AfterTest
    fun tearDown() {
        main.reset()
    }

    private fun TestScope.createViewModel(
        routePlan: RoutePlanRepository? = null
    ): SearchViewModel {
        val vm = SearchViewModel(
            settings = settings,
            realtime = realtime,
            searchHistoryRepository = history,
            userLocationStore = userLocation,
            routePlan = routePlan
        )
        testScheduler.runCurrent()
        return vm
    }

    private fun lineDir(id: String, name: String) = BusLineDirection(
        lineId = id,
        name = name,
        startStop = "起点站",
        endStop = "终点站"
    )

    private fun stop(id: String, name: String, order: Int, lat: Double, lng: Double) =
        BusStop(stopId = id, name = name, order = order, wgsLat = lat, wgsLng = lng)

    private fun nearbyStopWithLine(line: BusLineDirection, name: String = "起点站", lat: Double = originLat, lng: Double = originLng) =
        NearbyStop(
            stopId = "nearby_${line.lineId}",
            name = name,
            wgsLat = lat,
            wgsLng = lng,
            lines = listOf(
                NearbyStopLineStatus(
                    line = line,
                    targetOrder = 1,
                    targetStopId = "s1",
                    targetStopName = name
                )
            )
        )

    @Test
    fun switchToPlaces_searchesPlaces_andClearsLineResults() = runTest(main.dispatcher) {
        val line49 = BusLineSummary(name = "49路", lineNo = "49", directions = listOf(lineDir("49-0", "49路")))
        val stop = NearbyStop(
            stopId = "s1",
            name = "人民广场",
            wgsLat = originLat,
            wgsLng = originLng,
            lines = listOf(
                NearbyStopLineStatus(
                    line = lineDir("49-0", "49路"),
                    targetOrder = 3,
                    targetStopId = "s1",
                    targetStopName = "人民广场"
                )
            )
        )
        realtime.searchResultFor = { _, keyword ->
            Result.success(TransitSearchResult(keyword = keyword, lines = listOf(line49), stops = listOf(stop)))
        }
        val viewModel = createViewModel()

        viewModel.setSearchMode(SearchMode.Places)
        assertEquals(SearchMode.Places, viewModel.uiState.value.searchMode)

        viewModel.updateSearchQuery("人民")
        testScheduler.advanceTimeBy(SearchViewModel.SEARCH_DEBOUNCE_MS)
        testScheduler.runCurrent()

        val state = viewModel.uiState.value
        assertFalse(state.isSearchingPlaces)
        assertEquals("人民", state.placeSearchKeyword)
        assertEquals(1, state.places.count { it.kind == PlaceKind.Stop })
        assertEquals(1, state.places.count { it.kind == PlaceKind.Line })
        val place = state.places.first { it.kind == PlaceKind.Stop }
        assertEquals("人民广场", place.name)
        assertTrue(place.hasCoordinates)
        assertTrue(place.distanceMeters != null && place.distanceMeters!! < 50)

        // 切回线路模式：地点结果清掉，按同一关键词重新查线路
        viewModel.setSearchMode(SearchMode.Lines)
        testScheduler.advanceTimeBy(SearchViewModel.SEARCH_DEBOUNCE_MS)
        testScheduler.runCurrent()
        val lineState = viewModel.uiState.value
        assertTrue(lineState.places.isEmpty())
        assertEquals("人民", lineState.searchResult?.keyword)
        assertEquals(1, lineState.searchResult?.lines?.size)
    }

    @Test
    fun placeSearch_includesPoiTipsFromRoutePlan() = runTest(main.dispatcher) {
        realtime.searchResultFor = { _, keyword -> Result.success(TransitSearchResult(keyword = keyword)) }
        val tipLocation = wgsToGcjLocationString(destLat, destLng)!!
        val routePlan = FakeRoutePlan().apply {
            tips = listOf(AmapTipItem(name = "人民广场地铁站", district = "黄浦区", address = "人民大道", location = tipLocation))
        }
        val viewModel = createViewModel(routePlan = routePlan)

        viewModel.setSearchMode(SearchMode.Places)
        viewModel.updateSearchQuery("人民广场")
        testScheduler.advanceTimeBy(SearchViewModel.SEARCH_DEBOUNCE_MS)
        testScheduler.runCurrent()

        val poi = viewModel.uiState.value.places.single()
        assertEquals(PlaceKind.Poi, poi.kind)
        assertEquals("人民广场地铁站", poi.name)
        assertTrue(poi.detail.contains("人民大道"))
        assertTrue(abs(poi.wgsLat - destLat) < 0.0003)
        assertTrue(abs(poi.wgsLng - destLng) < 0.0003)
        assertEquals(listOf("人民广场"), routePlan.searchTipsKeywords)
        assertTrue(routePlan.lastLocation?.contains(",") == true)
    }

    @Test
    fun recommendDirect_picksBestNearbyLine_andSkipsReverseAndTooFar() = runTest(main.dispatcher) {
        val line49 = lineDir("49-0", "49路")
        val lineReverse = lineDir("71-0", "71路")
        val lineFar = lineDir("88-0", "88路")

        delegate.nearbyStopsResultProvider = { _, _, _ ->
            Result.success(
                listOf(
                    nearbyStopWithLine(line49, name = "起点站"),
                    nearbyStopWithLine(lineReverse, name = "终点站"),
                    nearbyStopWithLine(lineFar, name = "起点站")
                )
            )
        }
        delegate.lineDetailsMap["49-0"] = BusLineDetail(
            line = line49,
            stops = listOf(
                stop("s1", "起点站", 1, originLat, originLng),
                stop("s2", "中途站", 2, 31.2327, 121.4768),
                stop("s3", "终点站", 3, destLat, destLng)
            ),
            buses = emptyList()
        )
        // 反向线路：离起点最近的站排在最后，无法坐过去
        delegate.lineDetailsMap["71-0"] = BusLineDetail(
            line = lineReverse,
            stops = listOf(
                stop("r1", "终点站", 1, destLat, destLng),
                stop("r2", "起点站", 2, originLat, originLng)
            ),
            buses = emptyList()
        )
        // 离起点最近的站在 2 公里外，超出步行范围
        delegate.lineDetailsMap["88-0"] = BusLineDetail(
            line = lineFar,
            stops = listOf(
                stop("f1", "远站", 1, 31.2500, 121.4737),
                stop("f2", "终点站", 2, destLat, destLng)
            ),
            buses = emptyList()
        )

        val viewModel = createViewModel()
        viewModel.setSearchMode(SearchMode.Places)
        viewModel.recommendDirect(
            PlaceSearchResult(
                name = "目的地",
                kind = PlaceKind.Poi,
                wgsLat = destLat,
                wgsLng = destLng
            )
        )
        testScheduler.runCurrent()

        val state = viewModel.uiState.value
        assertEquals("目的地", state.directTargetName)
        assertFalse(state.isRecommending)
        assertTrue(state.directSearched)
        val option = state.directOptions.single()
        assertEquals("49-0", option.lineId)
        assertEquals("49路", option.lineName)
        assertEquals("起点站", option.boardStopName)
        assertEquals("终点站", option.alightStopName)
        assertEquals(2, option.stopCount)
        assertTrue(option.walkBoardMeters < 50)
        assertTrue(option.walkAlightMeters < 50)
        assertEquals(option.walkBoardMeters + option.walkAlightMeters + option.stopCount * 120, option.score)
        assertEquals(listOf(12), delegate.nearbyStopsLimits)

        viewModel.dismissDirect()
        assertTrue(viewModel.uiState.value.directTargetName == null)
        assertTrue(viewModel.uiState.value.directOptions.isEmpty())
    }

    @Test
    fun recommendDirect_withoutCoordinates_doesNothing() = runTest(main.dispatcher) {
        val viewModel = createViewModel()
        viewModel.setSearchMode(SearchMode.Places)
        viewModel.recommendDirect(PlaceSearchResult(name = "某线路", kind = PlaceKind.Line))
        testScheduler.runCurrent()

        val state = viewModel.uiState.value
        assertTrue(state.directTargetName == null)
        assertFalse(state.isRecommending)
        assertTrue(delegate.nearbyStopsCalls.isEmpty())
    }

    @Test
    fun findDirectRoutes_dedupesLineSeenAtMultipleNearbyStops() = runTest(main.dispatcher) {
        val line49 = lineDir("49-0", "49路")
        delegate.nearbyStopsResultProvider = { _, _, _ ->
            Result.success(
                listOf(
                    nearbyStopWithLine(line49, name = "起点站"),
                    nearbyStopWithLine(line49, name = "起点东站")
                )
            )
        }
        delegate.lineDetailsMap["49-0"] = BusLineDetail(
            line = line49,
            stops = listOf(
                stop("s1", "起点站", 1, originLat, originLng),
                stop("s2", "终点站", 2, destLat, destLng)
            ),
            buses = emptyList()
        )

        val options = findDirectRoutes(
            realtime = delegate,
            city = shanghai,
            originLat = originLat,
            originLng = originLng,
            destLat = destLat,
            destLng = destLng
        )
        assertEquals(1, options.size)
        assertEquals("49-0", options.single().lineId)
    }

    private class FakeRoutePlan : RoutePlanRepository {
        var tips: List<AmapTipItem> = emptyList()
        val searchTipsKeywords: MutableList<String> = mutableListOf()
        var lastLocation: String? = null

        override fun isConfigured(): Boolean = false

        override suspend fun searchTips(keyword: String, city: TransitCity, location: String?): List<AmapTipItem> {
            searchTipsKeywords += keyword
            lastLocation = location
            return tips
        }

        override suspend fun resolveLocation(
            tip: AmapTipItem,
            city: TransitCity,
            location: String?,
            useAmap: Boolean,
            onSignatureMismatch: () -> Unit
        ): AmapTipItem = tip

        override suspend fun planTransit(
            origin: AmapTipItem,
            destination: AmapTipItem,
            city: TransitCity,
            useAmap: Boolean,
            onSignatureMismatch: () -> Unit
        ) = emptyList<com.trackr.core.model.AmapTransitSchemeResult>()
    }
}
