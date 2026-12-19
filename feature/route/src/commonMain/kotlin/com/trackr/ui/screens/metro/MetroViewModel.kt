package com.trackr.ui.screens.metro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackr.core.model.MetroCityLines
import com.trackr.core.model.MetroLine
import com.trackr.core.model.MetroLineSchedule
import com.trackr.core.model.MetroPrediction
import com.trackr.core.model.MetroStaticSchedule
import com.trackr.core.model.predictMetroService
import com.trackr.core.network.remote.amap.AmapMetroApiClient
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
    private val metroApi: AmapMetroApiClient,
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

    /** 从缓存里取一条线路详情（列表页点进来时线路已加载好） */
    fun cachedLine(cityName: String, lineId: String): MetroLine? =
        cache[cityName]?.lines?.firstOrNull { it.id == lineId }

    /**
     * 加载某条线路的运营时刻表（1.1.7）：动态优先，失败回落静态近似。
     * 结果按线路 id 存入 [schedules]，详情页据此推算并标注来源。
     */
    fun loadSchedule(cityName: String, line: MetroLine) {
        viewModelScope.launch {
            val dynamic = if (openMetroApi != null) {
                openMetroApi.getLineSchedule(cityName, line.name).getOrNull()
            } else null
            val schedule = dynamic ?: MetroStaticSchedule.fallback(
                networkId = OpenMetroApiClient.networkIdOf(cityName).orEmpty(),
                lineId = line.id,
                lineName = line.name
            )
            _schedules.value = _schedules.value + (line.id to schedule)
        }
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
