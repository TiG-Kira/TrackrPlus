package com.trackr.ui.screens.metro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackr.core.model.MetroCityLines
import com.trackr.core.model.MetroLine
import com.trackr.core.model.MetroLineSchedule
import com.trackr.core.model.MetroPrediction
import com.trackr.core.model.MetroStaticSchedule
import com.trackr.core.model.matchesLineName
import com.trackr.core.model.predictMetroService
import com.trackr.core.network.remote.amap.MetroApi
import com.trackr.core.network.remote.amap.AmapMetroCityCatalog
import com.trackr.core.network.remote.openmetro.OpenMetroApiClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/**
 * 地铁线路页的 ViewModel。
 * 线路/站点数据来自高德地铁图（免 key，静态，按城市内存缓存）；
 * 运营时刻表来自 Open Metro（可刷新，1.1.7），失败回落静态近似并标注来源。
 */
class MetroViewModel(
    private val metroApi: MetroApi,
    private val openMetroApi: OpenMetroApiClient? = null
) : ViewModel() {

    /** 全部有地铁数据的城市中文名（43 城，已实测接口可用） */
    val cities: List<String> = AmapMetroCityCatalog.supportedCities.sorted()

    private val _lines = MutableStateFlow<UiState>(UiState.Idle)
    val lines: StateFlow<UiState> = _lines.asStateFlow()

    /** 城市 -> 线路缓存（进程内；地铁静态数据变化极少） */
    private val cache = mutableMapOf<String, MetroCityLines>()

    /** 线路 id -> 运营时刻表（含来源）；详情页加载后填充 */
    private val _schedules = MutableStateFlow<Map<String, MetroLineSchedule>>(emptyMap())
    val schedules: StateFlow<Map<String, MetroLineSchedule>> = _schedules.asStateFlow()

    /** 下拉刷新 / 失败重试进行中（详情页的刷新指示器） */
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    sealed interface UiState {
        data object Idle : UiState
        data object Loading : UiState
        data class Success(val data: MetroCityLines) : UiState
        data class Error(val message: String) : UiState
    }

    fun load(cityName: String, force: Boolean = false) {
        if (!force) cache[cityName]?.let { _lines.value = UiState.Success(it); return }
        _lines.value = UiState.Loading
        viewModelScope.launch {
            val result = metroApi.getMetroLines(cityName)
            result.onSuccess { data ->
                if (data.lines.isNotEmpty()) cache[cityName] = data
                _lines.value = UiState.Success(data)
            }.onFailure { e ->
                _lines.value = UiState.Error(e.message ?: "地铁数据加载失败")
            }
        }
    }

    /**
     * 找一条线路：先按 id（地铁列表页点进来时 id 是真的），再按名字——
     * 路线规划 / 路线详情点高德地铁段时只有线路名（如「地铁1号线」），候选线上的 id 是高德公交线路 id，
     * 对不上高德地铁图的 id，只能按名字匹配。
     */
    fun findLine(state: UiState, cityName: String, lineId: String, lineName: String): MetroLine? {
        val lines = (state as? UiState.Success)?.takeIf { it.data.cityName == cityName }?.data?.lines
            ?: cache[cityName]?.lines
            ?: return null
        if (lineId.isNotBlank()) lines.firstOrNull { it.id == lineId }?.let { return it }
        if (lineName.isBlank()) return null
        return lines.firstOrNull { it.matchesLineName(lineName) }
    }

    /**
     * 按城市补一次地铁图：只在还没加载过、也没在加载时才发请求。
     * 从路线规划 / 路线详情点进地铁线路详情时用（没走过地铁列表页，本城数据还没拉过）。
     */
    fun ensureLoaded(cityName: String) {
        if (cityName.isBlank() || cache.containsKey(cityName)) return
        if (_lines.value is UiState.Loading) return
        load(cityName)
    }

    /**
     * 加载某条线路的运营时刻表（1.1.7）：动态优先，失败回落静态近似。
     * 结果按线路 id 存入 [schedules]，详情页据此推算并标注来源。
     */
    fun loadSchedule(cityName: String, line: MetroLine) {
        viewModelScope.launch {
            _schedules.value = _schedules.value + (line.id to fetchSchedule(cityName, line))
        }
    }

    /**
     * 下拉刷新 / 整屏错误页的重试：重拉本城地铁图，并顺带重取当前线路的时刻表。
     * 地铁图是静态数据，拉失败时保留旧数据继续展示，不把页面打回加载态。
     */
    fun refresh(cityName: String, line: MetroLine? = null) {
        if (cityName.isBlank() || _isRefreshing.value) return
        _isRefreshing.value = true
        viewModelScope.launch {
            try {
                val cached = cache[cityName]
                metroApi.getMetroLines(cityName).onSuccess { data ->
                    if (data.lines.isNotEmpty()) {
                        cache[cityName] = data
                        _lines.value = UiState.Success(data)
                    } else if (cached == null) {
                        _lines.value = UiState.Error("地铁数据加载失败")
                    }
                }.onFailure { e ->
                    // 只有从没加载成功过才报错；有旧数据就接着用
                    if (cached == null) _lines.value = UiState.Error(e.message ?: "地铁数据加载失败")
                }
                // 刷新后线路对象可能换新，按 id 重新对上再取时刻表
                val target = line?.let { stale ->
                    (_lines.value as? UiState.Success)?.data?.lines?.firstOrNull { it.id == stale.id } ?: stale
                }
                target?.let { _schedules.value = _schedules.value + (it.id to fetchSchedule(cityName, it)) }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    /** 时刻表：动态接口优先，失败回落静态近似 */
    private suspend fun fetchSchedule(cityName: String, line: MetroLine): MetroLineSchedule {
        val dynamic = if (openMetroApi != null) {
            openMetroApi.getLineSchedule(cityName, line.name).getOrNull()
        } else null
        return dynamic ?: MetroStaticSchedule.fallback(
            networkId = OpenMetroApiClient.networkIdOf(cityName).orEmpty(),
            lineId = line.id,
            lineName = line.name
        )
    }

    /** 按当前时刻推算某站在某线路上的运营情况；无时刻表数据时返回 null（UI 提示暂无法追踪） */
    fun predictionFor(lineId: String, stopIndex: Int): MetroPrediction? {
        val schedule = _schedules.value[lineId] ?: return null
        if (!schedule.hasSchedule) return null
        val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
        return predictMetroService(
            schedule = schedule,
            dayOfWeek = (now.dayOfWeek.ordinal + 1),
            nowMinutes = now.hour * 60 + now.minute,
            stopIndex = stopIndex
        )
    }
}
