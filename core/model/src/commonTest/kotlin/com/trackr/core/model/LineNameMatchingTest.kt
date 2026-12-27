package com.trackr.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 线路名对齐（issue：高德线路名与数据源叫法不一致导致搜不到）：
 * 别名切分、核心名归一、同线判定、搜索关键字降级。
 */
class LineNameMatchingTest {

    @Test
    fun aliases_splitOnSeparatorsAndDropAnnotations() {
        assertEquals(listOf("S2路", "商务公交2路"), lineNameAliases("S2路/商务公交2路"))
        assertEquals(listOf("300路", "快线"), lineNameAliases("300路｜快线"))
        assertEquals(listOf("B796"), lineNameAliases("B796[区间]"))
        assertEquals(listOf("地铁1号线"), lineNameAliases("地铁1号线(罗宝线)"))
        // 普通名字原样返回一个；空名不产出
        assertEquals(listOf("49路"), lineNameAliases("49路"))
        assertEquals(emptyList(), lineNameAliases("   "))
    }

    @Test
    fun coreName_stripsAnnotationsPrefixesAndSuffixes() {
        assertEquals("S2", coreLineName("S2路"))
        assertEquals("1号", coreLineName("地铁1号线"))
        assertEquals("1号", coreLineName("1号线"))
        assertEquals("B796", coreLineName("B796[区间]"))
        assertEquals("商务公交2", coreLineName("商务公交2路"))
        // 归一不能把名字剥成空（「路」本身当线路名时不吞掉）
        assertEquals("路", coreLineName("路"))
    }

    @Test
    fun sameName_matchesByAliasOrChineseSuffix() {
        // 高德「S2路/商务公交2路」对数据源「S2」：任一别名对上就算同一条线
        assertTrue(isSameLineName("S2路/商务公交2路", "S2"))
        assertTrue(isSameLineName("S2", "S2路/商务公交2路"))
        // 地铁两边叫法不一
        assertTrue(isSameLineName("地铁1号线", "1号线"))
        // 多出来的只是中文后缀（「300快」对「300」）
        assertTrue(isSameLineName("300快", "300"))
        assertTrue(isSameLineName("49路", "49"))
    }

    @Test
    fun sameName_rejectsDifferentLinesAndBlankNames() {
        // 多出来含字母 / 数字就不是同一条线
        assertFalse(isSameLineName("S2A", "S2"))
        assertFalse(isSameLineName("12路", "1路"))
        assertFalse(isSameLineName("49路", "50路"))
        assertFalse(isSameLineName("", "S2"))
        assertFalse(isSameLineName("S2", ""))
    }

    @Test
    fun searchKeywords_preferRawThenAliasesThenCoreName() {
        assertEquals(
            listOf("S2路/商务公交2路", "S2路", "S2", "商务公交2路", "商务公交2"),
            lineNameSearchKeywords("S2路/商务公交2路")
        )
        assertEquals(listOf("地铁1号线", "1号"), lineNameSearchKeywords("地铁1号线"))
        // 上限 5 个，别名很多也不打爆上游
        assertEquals(5, lineNameSearchKeywords("a/路b/路c/路d/路e/路f").size)
    }
}
