package com.trackr.feature.route

import com.trackr.core.model.CandidateLine
import com.trackr.core.navigation.ScreenKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class LineDetailKeysTest {

    @Test
    fun carriesBoardAndAlightStopNames() {
        val key = CandidateLine(
            cityId = "034",
            lineId = "amap_123",
            lineName = "49路",
            fromStopOrder = 1,
            toStopOrder = 6,
            startStopName = "人民广场",
            endStopName = "上海体育馆"
        ).toLineDetailKey()

        assertEquals("amap_123", key.lineId)
        assertEquals(1, key.targetOrder)
        assertEquals("人民广场", key.boardStopName)
        assertEquals("上海体育馆", key.alightStopName)
        assertEquals("49路", key.lineName)
    }

    @Test
    fun subwayCandidate_opensMetroLineDetail() {
        // 高德地铁段的 lineId 是公交线路 id，进线路详情页只会落到失效页：转本 App 的地铁线路图
        val key = assertIs<ScreenKey.MetroLineDetail>(
            CandidateLine(
                cityId = "034",
                cityName = "深圳",
                lineId = "amap_bus_9",
                lineName = "地铁1号线",
                fromStopOrder = 1,
                toStopOrder = 4,
                startStopName = "罗湖",
                endStopName = "世界之窗"
            ).toDetailScreenKey(fallbackCityName = "广州")
        )

        assertEquals("深圳", key.cityName)
        assertEquals("amap_bus_9", key.lineId)
        assertEquals("地铁1号线", key.lineName)
    }

    @Test
    fun subwayCandidate_blankCityName_fallsBackToSelectedCity() {
        val key = assertIs<ScreenKey.MetroLineDetail>(
            CandidateLine(
                cityId = "034",
                lineId = "amap_bus_9",
                lineName = "地铁1号线"
            ).toDetailScreenKey(fallbackCityName = "广州")
        )

        assertEquals("广州", key.cityName)
    }

    @Test
    fun busCandidate_stillOpensLineDetail() {
        val key = assertIs<ScreenKey.LineDetail>(
            CandidateLine(
                cityId = "034",
                cityName = "深圳",
                lineId = "amap_123",
                lineName = "49路",
                fromStopOrder = 1,
                toStopOrder = 6,
                startStopName = "人民广场",
                endStopName = "上海体育馆"
            ).toDetailScreenKey(fallbackCityName = "广州")
        )

        assertEquals("amap_123", key.lineId)
        assertEquals("人民广场", key.boardStopName)
    }
}
