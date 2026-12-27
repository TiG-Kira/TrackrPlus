package com.trackr.ui.screens.metro

import com.trackr.core.model.MetroCityLines
import com.trackr.core.model.MetroLine
import com.trackr.core.model.MetroStation
import com.trackr.core.network.remote.amap.MetroApi
import com.trackr.core.testing.MainDispatcherHolder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * [MetroViewModel]：路线详情 / 路线规划点高德地铁段时按名字找线（id 对不上），
 * 以及详情页下拉刷新「地铁图拉失败保留旧数据」的行为。
 * 取数用 Fake [MetroApi]：不构造 ktor HttpClient、不发真实请求（测试隔离）。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MetroViewModelTest {

    private val main = MainDispatcherHolder()

    /** 脚本化取数结果：换成 Result.failure 即等价于断网 / 解析失败 */
    private var nextResult: Result<MetroCityLines>? = Result.success(shenzhenLines())

    private val metroApi = object : MetroApi {
        override suspend fun getMetroLines(cityName: String, cityCode: String): Result<MetroCityLines> =
            nextResult ?: Result.failure(IllegalStateException("测试没有给这次请求准备响应"))
    }

    @BeforeTest
    fun setup() {
        main.install()
    }

    @AfterTest
    fun tearDown() {
        main.reset()
    }

    private fun viewModel() = MetroViewModel(metroApi = metroApi)

    private fun shenzhenLines() = MetroCityLines(
        cityName = "深圳",
        cityCode = "4403",
        lines = listOf(
            MetroLine(
                id = "L1",
                name = "地铁1号线(罗宝线)",
                shortName = "1号线/罗宝线",
                stations = listOf(MetroStation(id = "S1", name = "罗湖", order = 1))
            ),
            MetroLine(
                id = "L2",
                name = "地铁2号线(8号线)",
                shortName = "2号线/8号线",
                stations = listOf(MetroStation(id = "S4", name = "赤湾", order = 1))
            )
        )
    )

    private fun shenzhenState() = MetroViewModel.UiState.Success(shenzhenLines())

    @Test
    fun findLine_matchedByRealIdFromMetroList() = runTest(main.dispatcher) {
        val line = viewModel().findLine(shenzhenState(), "深圳", lineId = "L1", lineName = "")
        assertEquals("地铁1号线(罗宝线)", line?.name)
    }

    @Test
    fun findLine_candidateIdIsAmapBusId_fallsBackToName() = runTest(main.dispatcher) {
        val vm = viewModel()
        // 路线规划 / 路线详情里的高德地铁段：lineId 是高德公交线路 id，对不上地铁图，只能按名字
        val line = vm.findLine(shenzhenState(), "深圳", lineId = "amap_bus_9", lineName = "地铁1号线")
        assertEquals("L1", line?.id)
        // 名字也对不上时不能张冠李戴
        assertNull(vm.findLine(shenzhenState(), "深圳", lineId = "amap_bus_9", lineName = "地铁3号线"))
    }

    @Test
    fun findLine_wrongCityOrNotLoaded_returnsNull() = runTest(main.dispatcher) {
        val vm = viewModel()
        assertNull(vm.findLine(shenzhenState(), "上海", lineId = "L1", lineName = "地铁1号线"))
        assertNull(vm.findLine(MetroViewModel.UiState.Idle, "深圳", lineId = "L1", lineName = "地铁1号线"))
    }

    @Test
    fun refresh_keepsCachedMapWhenReloadFails() = runTest(main.dispatcher) {
        val vm = viewModel()
        vm.load("深圳")
        testScheduler.advanceUntilIdle()
        val loaded = assertIs<MetroViewModel.UiState.Success>(vm.lines.value)
        assertEquals("地铁1号线(罗宝线)", loaded.data.lines.first().name)

        nextResult = Result.failure(IllegalStateException("模拟断网"))
        vm.refresh("深圳")
        // 刷新中与刷新后都不能把已有数据打回加载态 / 错误页
        assertTrue(vm.isRefreshing.value)
        testScheduler.advanceUntilIdle()
        val after = assertIs<MetroViewModel.UiState.Success>(vm.lines.value)
        assertEquals(loaded.data.lines, after.data.lines)
        assertFalse(vm.isRefreshing.value)
    }

    @Test
    fun refresh_reportsErrorOnlyWhenNothingLoadedYet() = runTest(main.dispatcher) {
        val vm = viewModel()
        nextResult = Result.failure(IllegalStateException("模拟断网"))
        vm.refresh("深圳")
        testScheduler.advanceUntilIdle()
        assertIs<MetroViewModel.UiState.Error>(vm.lines.value)
        assertFalse(vm.isRefreshing.value)
    }
}
