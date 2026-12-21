package com.trackr.core.model

import kotlin.test.Test
import kotlin.test.assertEquals

class LineDisplayNameTest {

    @Test
    fun pureDigitsAndLetterDigits_getRoadSuffix() {
        assertEquals("388路", "388".withRouteNumberSuffix())
        assertEquals("T388路", "T388".withRouteNumberSuffix())
        assertEquals("B612路", "B612".withRouteNumberSuffix())
        assertEquals("m194路", "m194".withRouteNumberSuffix())
    }

    @Test
    fun namesContainingChinese_keepAsIs() {
        assertEquals("388路", "388路".withRouteNumberSuffix())
        assertEquals("地铁1号线", "地铁1号线".withRouteNumberSuffix())
        assertEquals("高峰专线12", "高峰专线12".withRouteNumberSuffix())
        assertEquals("沪嘉专线", "沪嘉专线".withRouteNumberSuffix())
        assertEquals("153路（临时改道）", "153路（临时改道）".withRouteNumberSuffix())
    }

    @Test
    fun nonAlnumAndBlank_keepAsIs() {
        assertEquals("K1-快线", "K1-快线".withRouteNumberSuffix())
        assertEquals("  388  ", "  388  ".withRouteNumberSuffix())
        assertEquals("", "".withRouteNumberSuffix())
    }

    @Test
    fun pureLettersWithoutDigit_keepAsIs() {
        assertEquals("A", "A".withRouteNumberSuffix())
        assertEquals("B", "B".withRouteNumberSuffix())
        assertEquals("Express", "Express".withRouteNumberSuffix())
    }

    @Test
    fun placeNameEndingWithDigit_getsRoadSuffix() {
        // 车来了部分线路是「地名+数字」，结尾纯数字 → 补「路」
        assertEquals("阿城2路", "阿城2".withRouteNumberSuffix())
        assertEquals("呼兰5路", "呼兰5".withRouteNumberSuffix())
        assertEquals("深圳湾1路", "深圳湾1".withRouteNumberSuffix())
    }

    @Test
    fun specialLineTypes_keepAsIsEvenEndingWithDigit() {
        // 含线路类型词，即便数字结尾也不补「路」
        assertEquals("旅游专线2", "旅游专线2".withRouteNumberSuffix())
        assertEquals("高峰专线12", "高峰专线12".withRouteNumberSuffix())
        assertEquals("夜班1", "夜班1".withRouteNumberSuffix())
        assertEquals("定制公交3", "定制公交3".withRouteNumberSuffix())
    }

    @Test
    fun isIdempotent() {
        val once = "T388".withRouteNumberSuffix()
        assertEquals(once, once.withRouteNumberSuffix())
    }

    @Test
    fun displayLineName_appliesSuffixAndFallback() {
        val digitOnly = BusLineDirection(lineId = "1", name = "", lineNo = "788", startStop = "A", endStop = "B", source = DataSourceType.CHELAILE)
        assertEquals("788路", digitOnly.displayLineName)

        val letterDigit = BusLineDirection(lineId = "2", name = "T388", lineNo = "T388", startStop = "A", endStop = "B", source = DataSourceType.CHELAILE)
        assertEquals("T388路", letterDigit.displayLineName)

        val withChinese = BusLineDirection(lineId = "3", name = "388路", lineNo = "388", startStop = "A", endStop = "B", source = DataSourceType.CHELAILE)
        assertEquals("388路", withChinese.displayLineName)
    }
}
