package com.trackr.ui.screens.metro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackr.core.model.MetroCityLines
import com.trackr.core.model.MetroLine
import com.trackr.core.network.remote.amap.AmapMetroApiClient
import com.trackr.core.network.remote.amap.AmapMetroCityCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 地铁静态线路页的 ViewModel。
 * 数据来自高德地铁图（免 key），按城市内存缓存；只做静态展示，无列车实时位置。
 */
class MetroViewModel(
    private val metroApi: AmapMetroApiClient
) : ViewModel() {

    /** 全部有地铁数据的城市中文名（43 城，已实测接口可用） */
    val cities: List<String> = AmapMetroCityCatalog.supportedCities.sorted()

    private val _lines = MutableStateFlow<UiState>(UiState.Idle)
    val lines: StateFlow<UiState> = _lines.asStateFlow()

    /** 城市 -> 线路缓存（进程内；地铁静态数据变化极少） */
    private val cache = mutableMapOf<String, MetroCityLines>()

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
}
