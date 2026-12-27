package com.trackr.core.data.route

import com.trackr.core.model.BusLineDetail
import com.trackr.core.model.BusLineDirection
import com.trackr.core.model.BusLineSummary
import com.trackr.core.model.BusStop
import com.trackr.core.model.TransitCity
import com.trackr.core.model.TransitSearchResult
import com.trackr.core.testing.FakeRealtimeRepository
import com.trackr.core.testing.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * 线路名对齐（issue：数据源线路名和高德对不上导致搜不到）：
 * 高德候选线名带别名（「S2路/商务公交2路」）时按关键字逐个降级重搜，直到数据源里有同名线；
 * 地铁名不进数据源搜索（数据源搜索本就剔除地铁）。
 */
class RouteAlignmentServiceTest {

    private val city = TransitCity(cityId = "034", cityName = "上海")

    private fun service(realtime: FakeRealtimeRepository) = RouteAlignmentService(
        settings = FakeSettingsRepository(city),
        realtime = realtime,
        coordinator = null,
        ioDispatcher = Dispatchers.Unconfined
    )

    /** 数据源里的一条线：两个方向，站序 甲(1) → 乙(2) → 丙(3) */
    private fun sourceLine(lineId: String, name: String): BusLineSummary = BusLineSummary(
        name = name,
        lineNo = name,
        directions = listOf(
            BusLineDirection(
                lineId = lineId,
                name = name,
                startStop = "甲站",
                endStop = "丙站",
                direction = 0
            )
        )
    )

    private fun detailOf(lineId: String, name: String): BusLineDetail = BusLineDetail(
        line = BusLineDirection(lineId = lineId, name = name, startStop = "甲站", endStop = "丙站"),
        stops = listOf(
            BusStop(stopId = "s1", name = "甲站", order = 1),
            BusStop(stopId = "s2", name = "乙站", order = 2),
            BusStop(stopId = "s3", name = "丙站", order = 3)
        ),
        buses = emptyList()
    )

    @Test
    fun findRealtimeLineMatch_aliasNameFallsBackToCoreKeyword_matches() = runTest {
        val realtime = FakeRealtimeRepository().apply {
            // 原名和第一个别名都搜不到，剥掉后缀的「S2」才命中数据源里的「S2」
            searchProvider = { keyword ->
                if (keyword == "S2") {
                    Result.success(TransitSearchResult(keyword, listOf(sourceLine("s2", "S2"))))
                } else {
                    Result.success(TransitSearchResult(keyword))
                }
            }
            lineDetailsMap["s2"] = detailOf("s2", "S2")
        }

        val match = assertNotNull(
            service(realtime).findRealtimeLineMatch(
                city = city,
                lineName = "S2路/商务公交2路",
                fromStopName = "甲站",
                toStopName = "乙站"
            ),
            "别名线路名应能对齐到数据源里的同名线"
        )
        assertEquals("s2", match.lineId)
        assertEquals("S2", match.lineName)
        assertEquals(1, match.fromStopOrder)
        assertEquals(2, match.toStopOrder)
        assertEquals("甲站", match.startStopName)
        assertEquals("乙站", match.endStopName)
        // 按「原名 → 别名 → 短名」依次搜，命中「S2」就停
        assertEquals(listOf("S2路/商务公交2路", "S2路", "S2"), realtime.searchKeywords)
    }

    @Test
    fun findRealtimeLineMatch_nameNeverMatches_returnsNull() = runTest {
        val realtime = FakeRealtimeRepository().apply {
            // 上游只有一条不相干的线：换几个关键字也对不上，不能张冠李戴
            searchProvider = { keyword ->
                Result.success(TransitSearchResult(keyword, listOf(sourceLine("other", "10路"))))
            }
            lineDetailsMap["other"] = detailOf("other", "10路")
        }

        val match = service(realtime).findRealtimeLineMatch(
            city = city,
            lineName = "49路",
            fromStopName = "甲站",
            toStopName = "乙站"
        )

        assertNull(match)
        // 「49路」只有两个关键字，都试过且都被同名过滤挡掉
        assertEquals(listOf("49路", "49"), realtime.searchKeywords)
    }

    @Test
    fun findRealtimeLineMatch_subwayName_skipsSearchEntirely() = runTest {
        val realtime = FakeRealtimeRepository().apply {
            searchProvider = { keyword ->
                Result.success(TransitSearchResult(keyword, listOf(sourceLine("s1", "地铁1号线"))))
            }
        }

        val match = service(realtime).findRealtimeLineMatch(
            city = city,
            lineName = "地铁1号线",
            fromStopName = "甲站",
            toStopName = "乙站"
        )

        assertNull(match)
        // 数据源搜索本就剔除地铁，连一次搜索都不该发
        assertEquals(emptyList(), realtime.searchKeywords)
    }
}
