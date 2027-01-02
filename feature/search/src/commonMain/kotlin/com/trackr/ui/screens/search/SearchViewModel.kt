package com.trackr.ui.screens.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.trackr.core.data.repository.HomeCoordinates
import com.trackr.core.data.repository.RealtimeRepository
import com.trackr.core.data.repository.RoutePlanRepository
import com.trackr.core.data.repository.SearchHistoryRepository
import com.trackr.core.data.repository.SettingsRepository
import com.trackr.core.data.repository.UserLocationStore
import com.trackr.core.domain.math.RouteProjectionMath
import com.trackr.core.model.ProvinceCityCatalog
import com.trackr.core.model.TransitCity
import com.trackr.core.model.TransitSearchResult
import com.trackr.core.model.withRouteNumberSuffix
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    /** 已选城市（搜索框提示文字、结果里的城市 id） */
    val currentCity: TransitCity = TransitCity(cityId = "", cityName = "上海", pinyin = "shanghai", supportSubway = true, isHot = true, mygolbsCityCode = "310100", province = "直辖市"),
    /**
     * 最近一次 [SearchViewModel.updateSearchQuery] 收到的词，供「记进最近搜过」「切换数据源后重搜」用。
     *
     * 不要拿它当输入框的文字：它是 StateFlow 的快照，回写晚一拍，中文输入法组字期间会把正在组的字覆盖掉。
     * 输入框读 [SearchViewModel.queryText]（Compose 快照状态），由 `SearchScreen(queryText = …)` 传进去。
     */
    val searchQuery: String = "",
    val searchResult: TransitSearchResult? = null,
    val isSearching: Boolean = false,
    val searchHistory: List<String> = emptyList(),
    /** 搜索模式：线路（默认）或地点（找地点/公交站并推荐直达） */
    val searchMode: SearchMode = SearchMode.Lines,
    /** 地点模式下的搜索结果（相关线路、公交站、地点） */
    val places: List<PlaceSearchResult> = emptyList(),
    val isSearchingPlaces: Boolean = false,
    /** 最近一次完成地点搜索的关键字（判断「搜过了但没结果」用，避免防抖期间就显示空态） */
    val placeSearchKeyword: String = "",
    /** 点击地点后，正在查看的是去哪个地点的直达推荐；null = 没打开直达推荐面板 */
    val directTargetName: String? = null,
    val directOptions: List<DirectRouteOption> = emptyList(),
    val isRecommending: Boolean = false,
    /** 直达推荐请求是否已结束（区分「正在找」和「真没有」） */
    val directSearched: Boolean = false
)

/**
 * 线路 / 站点搜索（第 17 步从 HomeViewModel 拆出来，逻辑照搬）。
 *
 * 第 23 步起是 entry 级（重构计划 §3.4）：离开搜索页就清掉，再进来是空的。
 * 输入框文字存 [SavedStateHandle]，进程被杀后回到搜索页，词还在，并按它重搜一次。
 *
 * 1.3.0 起搜索页有「线路 / 地点」双模式：地点模式先查地点、周边公交站与相关线路，
 * 点具体地点再按当前位置推荐直达方案（附近线路 + 线路站表匹配，不依赖高德 Key）。
 */
class SearchViewModel(
    private val settings: SettingsRepository,
    private val realtime: RealtimeRepository,
    private val searchHistoryRepository: SearchHistoryRepository,
    /** 首页定位写入的最近 GPS 坐标，作为搜索结果的距离 / 排序参考 */
    private val userLocationStore: UserLocationStore,
    /** 首页当前坐标（拆分前搜索读的就是它）；为 null（测试）时按 GPS → 城市中心点 */
    private val homeCoordinates: HomeCoordinates? = null,
    /** 输入提示仓库（地点模式的 POI / 地标提示；为 null 或未配置高德 Key 时只查本地站点与线路） */
    private val routePlan: RoutePlanRepository? = null,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState(currentCity = settings.selectedCity.value))
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    /** 输入框的 Compose 快照状态。单独保存一份，避免中文输入法组字期间 StateFlow 快照回写导致丢字。 */
    var queryText: String by mutableStateOf("")
        private set

    private var searchJob: Job? = null
    private var placeSearchJob: Job? = null
    private var directJob: Job? = null

    init {
        // 进程重建后恢复输入框文字，并按它重搜（结果不存，太大）
        val restoredQuery = savedStateHandle.get<String>(KEY_QUERY).orEmpty()
        if (restoredQuery.isNotEmpty()) updateSearchQuery(restoredQuery)

        // 观察已选城市：城市变了就取消在途 / 等待防抖的旧城市请求，并清掉旧结果与搜索中状态。
        // 和原来一样，换城市本身不自动重搜。
        viewModelScope.launch {
            settings.selectedCity.collect { city ->
                if (_uiState.value.currentCity == city) return@collect
                cancelLookups()
                _uiState.update {
                    it.copy(
                        currentCity = city,
                        searchResult = null,
                        isSearching = false,
                        places = emptyList(),
                        isSearchingPlaces = false,
                        placeSearchKeyword = "",
                        directTargetName = null,
                        directOptions = emptyList(),
                        isRecommending = false,
                        directSearched = false
                    )
                }
            }
        }

        // 观察搜索历史
        viewModelScope.launch {
            searchHistoryRepository.searchHistory.collect { history ->
                _uiState.update { it.copy(searchHistory = history) }
            }
        }

        // 数据源接入配置变了：有关键词就按新数据源重搜。
        // 跳过初值：它不是「变了」（原来建 VM 时词总是空的，初值本来就不搜；恢复的词上面已经搜了）。
        // 和上一次的值比，不用 drop(1)：测试调度器下若在收集开始前就切了，drop(1) 会把新值当初值丢掉
        var lastSource = settings.customSource.value
        viewModelScope.launch {
            settings.customSource.collect { source ->
                if (source == lastSource) return@collect
                lastSource = source
                val currentQuery = _uiState.value.searchQuery
                if (currentQuery.isNotBlank()) {
                    updateSearchQuery(currentQuery)
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        queryText = query
        cancelLookups()
        _uiState.update {
            it.copy(
                searchQuery = query,
                searchResult = null,
                isSearching = false,
                places = emptyList(),
                isSearchingPlaces = false,
                placeSearchKeyword = "",
                directTargetName = null,
                directOptions = emptyList(),
                isRecommending = false,
                directSearched = false
            )
        }
        savedStateHandle[KEY_QUERY] = query
        if (query.isBlank()) return
        when (_uiState.value.searchMode) {
            SearchMode.Lines -> scheduleLineSearch(query)
            SearchMode.Places -> schedulePlaceSearch(query)
        }
    }

    /** 切换「线路 / 地点」模式：清掉上一个模式的结果与直达面板，有词就按新模式重搜。 */
    fun setSearchMode(mode: SearchMode) {
        if (_uiState.value.searchMode == mode) return
        cancelLookups()
        _uiState.update {
            it.copy(
                searchMode = mode,
                searchResult = null,
                isSearching = false,
                places = emptyList(),
                isSearchingPlaces = false,
                placeSearchKeyword = "",
                directTargetName = null,
                directOptions = emptyList(),
                isRecommending = false,
                directSearched = false
            )
        }
        val query = _uiState.value.searchQuery
        if (query.isBlank()) return
        when (mode) {
            SearchMode.Lines -> scheduleLineSearch(query)
            SearchMode.Places -> schedulePlaceSearch(query)
        }
    }

    private fun scheduleLineSearch(query: String) {
        val requestCity = settings.selectedCity.value
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS) // 300ms 防抖
            // 防抖结束和请求返回时都校验归属：城市或关键词已变时丢弃旧结果，避免回填到新城市 / 新词下
            if (!isCurrentLineSearch(query, requestCity)) return@launch
            _uiState.update { it.copy(isSearching = true) }
            val (lat, lng) = searchCoordinates(requestCity)
            val res = realtime.search(
                city = requestCity,
                keyword = query.trim(),
                userLat = lat.takeIf { it > 0.0 },
                userLng = lng.takeIf { it > 0.0 }
            )
            if (!isCurrentLineSearch(query, requestCity)) return@launch
            _uiState.update {
                it.copy(
                    isSearching = false,
                    searchResult = res.getOrNull()
                )
            }
        }
    }

    private fun schedulePlaceSearch(query: String) {
        val requestCity = settings.selectedCity.value
        placeSearchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            if (!isCurrentPlaceSearch(query, requestCity)) return@launch
            _uiState.update { it.copy(isSearchingPlaces = true) }
            val found = searchPlaces(query.trim(), requestCity)
            if (!isCurrentPlaceSearch(query, requestCity)) return@launch
            _uiState.update {
                it.copy(
                    isSearchingPlaces = false,
                    places = found,
                    placeSearchKeyword = query.trim()
                )
            }
        }
    }

    /** 地点搜索：相关线路 + 公交站 + 高德地点提示（无 Key 时自动降级为本地站点搜索）。 */
    private suspend fun searchPlaces(keyword: String, city: TransitCity): List<PlaceSearchResult> {
        val (lat, lng) = searchCoordinates(city)
        val hasOrigin = lat > 0.0 && lng > 0.0
        val search = realtime.search(
            city = city,
            keyword = keyword,
            userLat = lat.takeIf { it > 0.0 },
            userLng = lng.takeIf { it > 0.0 }
        ).getOrNull()
        val results = mutableListOf<PlaceSearchResult>()

        search?.lines.orEmpty().forEach { summary ->
            val direction = summary.primaryDirection ?: return@forEach
            val rawName = summary.name.ifBlank { direction.name }
            if (rawName.isBlank()) return@forEach
            results += PlaceSearchResult(
                name = rawName.withRouteNumberSuffix(),
                detail = directionTitle(direction),
                kind = PlaceKind.Line,
                direction = direction
            )
        }

        val stopNames = mutableSetOf<String>()
        search?.stops.orEmpty().forEach { stop ->
            if (stop.name.isBlank()) return@forEach
            stopNames += stop.name
            val distance = if (hasOrigin) {
                RouteProjectionMath.calculateDistanceMeters(lat, lng, stop.wgsLat, stop.wgsLng)
            } else null
            results += PlaceSearchResult(
                name = stop.name,
                detail = stopLineNames(stop),
                kind = PlaceKind.Stop,
                wgsLat = stop.wgsLat,
                wgsLng = stop.wgsLng,
                distanceMeters = distance ?: stop.distanceMeters,
                stop = stop
            )
        }

        val tips = routePlan?.let { repo ->
            runCatching {
                repo.searchTips(
                    keyword = keyword,
                    city = city,
                    location = wgsToGcjLocationString(lat, lng)
                )
            }.getOrDefault(emptyList())
        }.orEmpty()
        tips.forEach { tip ->
            if (tip.name.isBlank() || tip.name in stopNames) return@forEach
            val wgs = parseAmapLocationToWgs(tip.location) ?: return@forEach
            val isLocalStop = tip.address == tip.name
            val detail = if (isLocalStop) {
                tip.district.takeIf { it.isNotBlank() && it != city.cityName }.orEmpty()
            } else {
                val address = tip.address.takeIf { it.isNotBlank() && it != tip.name }.orEmpty()
                listOf(tip.district.takeIf { it.isNotBlank() && it != city.cityName }, address)
                    .filterNotNull()
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" ")
            }
            results += PlaceSearchResult(
                name = tip.name,
                detail = detail,
                kind = if (isLocalStop) PlaceKind.Stop else PlaceKind.Poi,
                wgsLat = wgs.first,
                wgsLng = wgs.second,
                distanceMeters = if (hasOrigin) {
                    RouteProjectionMath.calculateDistanceMeters(lat, lng, wgs.first, wgs.second)
                } else null
            )
        }
        return results.distinctBy { it.key }
    }

    /** 点了地点结果：按当前位置推荐到该地点的直达方案（附近线路 + 线路站表匹配）。 */
    fun recommendDirect(place: PlaceSearchResult) {
        if (!place.hasCoordinates) return
        placeSearchJob?.cancel()
        directJob?.cancel()
        val requestCity = settings.selectedCity.value
        val query = _uiState.value.searchQuery
        _uiState.update {
            it.copy(
                directTargetName = place.name,
                directOptions = emptyList(),
                isRecommending = true,
                directSearched = false,
                isSearchingPlaces = false
            )
        }
        directJob = viewModelScope.launch {
            val (originLat, originLng) = searchCoordinates(requestCity)
            val options = findDirectRoutes(
                realtime = realtime,
                city = requestCity,
                originLat = originLat,
                originLng = originLng,
                destLat = place.wgsLat,
                destLng = place.wgsLng
            )
            if (!isCurrentDirect(place.name, requestCity, query)) return@launch
            _uiState.update {
                it.copy(
                    isRecommending = false,
                    directSearched = true,
                    directOptions = options
                )
            }
        }
    }

    /** 关掉直达推荐面板，回到地点搜索结果。 */
    fun dismissDirect() {
        directJob?.cancel()
        directJob = null
        _uiState.update {
            it.copy(
                directTargetName = null,
                directOptions = emptyList(),
                isRecommending = false,
                directSearched = false
            )
        }
    }

    private fun cancelLookups() {
        searchJob?.cancel()
        searchJob = null
        placeSearchJob?.cancel()
        placeSearchJob = null
        directJob?.cancel()
        directJob = null
    }

    /** 这次线路请求是否仍属于当前关键词、当前城市与线路模式 */
    private fun isCurrentLineSearch(query: String, city: TransitCity): Boolean =
        _uiState.value.searchMode == SearchMode.Lines &&
            _uiState.value.searchQuery == query &&
            settings.selectedCity.value == city

    /** 这次地点搜索是否仍属于当前关键词、当前城市与地点模式 */
    private fun isCurrentPlaceSearch(query: String, city: TransitCity): Boolean =
        _uiState.value.searchMode == SearchMode.Places &&
            _uiState.value.searchQuery == query &&
            settings.selectedCity.value == city

    private fun isCurrentDirect(targetName: String, city: TransitCity, query: String): Boolean =
        _uiState.value.directTargetName == targetName &&
            _uiState.value.searchQuery == query &&
            settings.selectedCity.value == city

    /**
     * 搜索带的参考坐标：和拆分前一样用首页的 currentLat/currentLng（GPS，人在外地时是已选城市中心点），
     * 由首页写进 [HomeCoordinates]。没有首页坐标时（测试）用 GPS，再没有就用已选城市中心点（未收录的城市回落上海）。
     */
    private fun searchCoordinates(city: TransitCity): Pair<Double, Double> =
        homeCoordinates?.value?.value
            ?: userLocationStore.userLocation.value
            ?: ProvinceCityCatalog.getCityCenterCoordinates(city.cityName)

    fun addSearchHistory(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            searchHistoryRepository.addSearchHistory(query.trim())
        }
    }

    fun removeSearchHistory(query: String) {
        viewModelScope.launch {
            searchHistoryRepository.removeSearchHistory(query)
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            searchHistoryRepository.clearSearchHistory()
        }
    }

    override fun onCleared() {
        super.onCleared()
        cancelLookups()
    }

    companion object {
        const val SEARCH_DEBOUNCE_MS = 300L

        /** [SavedStateHandle] 里输入框文字的 key */
        const val KEY_QUERY = "search_query"
    }
}
