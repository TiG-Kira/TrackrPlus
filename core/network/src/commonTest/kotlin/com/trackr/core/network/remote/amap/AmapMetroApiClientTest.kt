package com.trackr.core.network.remote.amap

import com.trackr.core.network.json.JSONObject
import com.trackr.core.network.testing.unusedHttpClient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AmapMetroApiClientTest {

    private val client = AmapMetroApiClient(unusedHttpClient())

    private val sample = """
    {
      "s": "深圳市地铁", "i": "4403",
      "l": [
        {
          "kn": "地铁1号线(罗宝线)", "ln": "1号线/罗宝线", "cl": "00AB4F", "li": "L1|L1R",
          "st": [
            { "n": "罗湖", "sl": "114.118666,22.532083", "sid": "S1", "r": "L1|L2" },
            { "n": "国贸", "sl": "114.117000,22.533000", "sid": "S2", "r": "L1" },
            { "n": "老街", "sl": "114.116000,22.534000", "sid": "S3", "r": "L1|L3" }
          ]
        },
        {
          "kn": "地铁2号线(8号线)", "ln": "2号线/8号线", "cl": "B35A1F", "li": "L2|L2R",
          "st": [
            { "n": "赤湾", "sl": "113.900000,22.480000", "sid": "S4", "r": "L2" }
          ]
        }
      ]
    }
    """.trimIndent()

    @Test
    fun buildSubwayUrl_usesCodeAndPinyin() {
        val ref = AmapMetroCityCatalog.refOf("深圳市")!!
        assertEquals("4403", ref.code)
        assertEquals("shenzhen", ref.pinyin)
        assertEquals(
            "https://map.amap.com/service/subway?srhdata=4403_drw_shenzhen.json",
            AmapMetroApiClient.buildSubwayUrl(ref)
        )
    }

    @Test
    fun cityCatalog_coversMajorCities() {
        assertEquals("1100", AmapMetroCityCatalog.refOf("北京")!!.code)
        assertEquals("3100", AmapMetroCityCatalog.refOf("上海")!!.code)
        assertEquals("beijing", AmapMetroCityCatalog.refOf("北京")!!.pinyin)
        assertTrue(AmapMetroCityCatalog.supportedCities.size >= 40)
        assertEquals(null, AmapMetroCityCatalog.refOf("没有地铁的城市"))
    }

    @Test
    fun parseSubway_parsesLinesStationsColorsAndTransfers() {
        val lines = client.parseSubway(JSONObject(sample), "深圳", "4403")
        assertEquals(2, lines.size)

        val line1 = lines.first { it.name.startsWith("地铁1号线") }
        assertEquals("00AB4F", line1.colorHex)
        assertEquals("地铁1号线", line1.baseName)
        assertEquals("罗湖", line1.fromStopName)
        assertEquals("老街", line1.toStopName)
        assertEquals(3, line1.stations.size)

        // 经纬度 GCJ-02 解析
        val luohu = line1.stations.first()
        assertEquals("罗湖", luohu.name)
        assertNotNull(luohu.point)
        assertEquals(22.532083, luohu.point!!.lat, 0.00001)
        assertEquals(114.118666, luohu.point!!.lng, 0.00001)
        // 换乘站：罗湖 r=L1|L2
        assertTrue(luohu.isTransfer)
        assertEquals(2, luohu.lineIds.size)
        assertTrue(luohu.transfers.isNotEmpty())

        // 非换乘站：国贸 r=L1
        val guomao = line1.stations[1]
        assertFalse(guomao.isTransfer)
        assertTrue(guomao.transfers.size == 1)
    }
}
