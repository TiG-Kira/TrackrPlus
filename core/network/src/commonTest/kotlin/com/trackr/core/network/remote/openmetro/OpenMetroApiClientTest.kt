package com.trackr.core.network.remote.openmetro

import com.trackr.core.network.testing.unusedHttpClient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Open Metro 线路匹配纯函数测试（1.1.7） */
class OpenMetroApiClientTest {

    private val client = OpenMetroApiClient(unusedHttpClient())

    @Test
    fun networkIdOf_mapsCities() {
        assertEquals("cn-shenzhen", OpenMetroApiClient.networkIdOf("深圳"))
        assertEquals("cn-shenzhen", OpenMetroApiClient.networkIdOf("深圳市"))
        assertEquals("cn-beijing", OpenMetroApiClient.networkIdOf("北京"))
        assertEquals("cn-hongkong", OpenMetroApiClient.networkIdOf("中国香港"))
        assertNull(OpenMetroApiClient.networkIdOf("没有地铁的城市"))
    }

    @Test
    fun lineKeyOf_extractsNumber() {
        assertEquals("1号线", OpenMetroApiClient.lineKeyOf("地铁1号线(罗宝线)"))
        assertEquals("1号线", OpenMetroApiClient.lineKeyOf("1号线/罗宝线"))
        assertEquals("11号线", OpenMetroApiClient.lineKeyOf("地铁11号线"))
        assertEquals("ApM线", OpenMetroApiClient.lineKeyOf("ApM线"))
    }

    @Test
    fun lineMatches_numberDoesNotCrossMatch() {
        assertTrue(OpenMetroApiClient.lineMatches("地铁1号线(罗宝线)", "1号线"))
        // 1号线 不能匹配 11号线
        assertFalse(OpenMetroApiClient.lineMatches("地铁1号线", "11号线"))
        assertTrue(OpenMetroApiClient.lineMatches("地铁11号线", "11号线"))
        // 无编号的线路名走短名相等匹配
        assertTrue(OpenMetroApiClient.lineMatches("ApM线", "ApM线"))
        assertFalse(OpenMetroApiClient.lineMatches("ApM线", "广惠城际"))
    }
}
