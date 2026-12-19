package com.trackr.ui.screens.routeplan

import com.trackr.core.model.AmapTransitSchemeResult
import com.trackr.core.model.CandidateLine
import com.trackr.core.model.GeoPoint
import com.trackr.core.model.TransitGroup
import com.trackr.core.model.TransitLeg
import com.trackr.core.model.Waypoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 途经点分段拼接纯函数测试 */
class ViaRoutePlanningTest {

    private fun scheme(
        title: String,
        legNames: List<Pair<String, String>>,
        origin: GeoPoint? = null,
        dest: GeoPoint? = null
    ): AmapTransitSchemeResult {
        val group = TransitGroup(
            id = title,
            name = title,
            legs = legNames.mapIndexed { index, (from, to) ->
                TransitLeg(
                    legIndex = index,
                    fromStopName = from,
                    toStopName = to,
                    candidateLines = listOf(
                        CandidateLine(cityId = "4403", lineId = "L$index", lineName = "线$index")
                    )
                )
            }
        )
        return AmapTransitSchemeResult(
            title = title,
            durationMinutes = 10,
            walkingMeters = 200,
            costYuan = "2",
            transferCount = legNames.size - 1,
            group = group,
            originPoint = origin,
            destinationPoint = dest
        )
    }

    @Test
    fun combine_threeSegments_marksWaypointStopsAndReindexes() {
        // 起点→途经1（1 程），途经1→途经2（2 程），途经2→终点（1 程）
        val segments = listOf(
            scheme("seg1", listOf("起点" to "途经一")),
            scheme("seg2", listOf("途经一" to "中间", "中间" to "途经二")),
            scheme("seg3", listOf("途经二" to "终点"))
        )
        val waypoints = listOf(
            Waypoint("途经一", "113.1,22.5"),
            Waypoint("途经二", "113.3,22.6")
        )

        val combined = ViaRoutePlanning.combine(segments, waypoints, "起点", "终点")
        val result = combined.scheme
        assertNotNull(result)
        assertTrue(combined.isComplete)
        assertEquals(4, result.group.legs.size)
        // 重新编号
        assertEquals(listOf(0, 1, 2, 3), result.group.legs.map { it.legIndex })
        // 中间段（seg1 / seg2）的最后一程打途经点标记，下车站写成途经点名
        assertTrue(result.group.legs[0].isWaypointStop)
        assertEquals("途经一", result.group.legs[0].toStopName)
        assertFalse(result.group.legs[1].isWaypointStop)
        assertTrue(result.group.legs[2].isWaypointStop)
        assertEquals("途经二", result.group.legs[2].toStopName)
        // 最后一段终点不打标记
        assertFalse(result.group.legs[3].isWaypointStop)
        assertEquals("终点", result.group.legs[3].toStopName)
        // 元数据累加：时长 30、步行 600、换乘 (0+1+0)=1
        assertEquals(30, result.durationMinutes)
        assertEquals(600, result.walkingMeters)
        assertEquals(1, result.transferCount)
        // 途经点写进 group
        assertEquals(2, result.group.waypoints.size)
    }

    @Test
    fun combine_firstAndLastSegment_pointsAreCarried() {
        val origin = GeoPoint(22.5, 113.1)
        val dest = GeoPoint(22.7, 113.4)
        val segments = listOf(
            scheme("seg1", listOf("起点" to "途经一"), origin = origin),
            scheme("seg2", listOf("途经一" to "终点"), dest = dest)
        )
        val combined = ViaRoutePlanning.combine(
            segments, listOf(Waypoint("途经一", "113.1,22.5")), "起点", "终点"
        )
        val result = combined.scheme
        assertNotNull(result)
        assertEquals(origin, result.originPoint)
        assertEquals(dest, result.destinationPoint)
    }

    @Test
    fun combine_missingSegment_isNotComplete() {
        val segments = listOf(
            scheme("seg1", listOf("起点" to "途经一")),
            null,
            scheme("seg3", listOf("途经二" to "终点"))
        )
        val combined = ViaRoutePlanning.combine(
            segments, listOf(Waypoint("途经一"), Waypoint("途经二")), "起点", "终点"
        )
        assertFalse(combined.isComplete)
        assertEquals(3, combined.segmentCount)
        assertEquals(2, combined.okSegments)
    }

    @Test
    fun combine_emptySegments_returnsNull() {
        val combined = ViaRoutePlanning.combine(emptyList(), emptyList(), "起点", "终点")
        assertTrue(combined.scheme == null)
        assertFalse(combined.isComplete)
    }

    @Test
    fun bestOfEach_takesFirstCandidate() {
        val a = scheme("a", listOf("x" to "y"))
        val b = scheme("b", listOf("y" to "z"))
        val best = ViaRoutePlanning.bestOfEach(listOf(listOf(a, b), listOf(b)))
        assertEquals(a, best[0])
        assertEquals(b, best[1])
    }

    private fun schemeWithLine(title: String, from: String, to: String, lineName: String): AmapTransitSchemeResult =
        scheme(title, listOf(from to to)).let { base ->
            base.copy(group = base.group.copy(
                legs = base.group.legs.map { leg ->
                    leg.copy(candidateLines = listOf(CandidateLine(cityId = "4403", lineId = title, lineName = lineName)))
                }
            ))
        }

    @Test
    fun combineAll_cartesianProductMultipleCombinations() {
        // 两段各有 2 个方案 → 最多 4 个组合；都成功拼接
        val seg1 = listOf(
            schemeWithLine("s1a", "起点", "途经一", "1路"),
            schemeWithLine("s1b", "起点", "途经一", "2路")
        )
        val seg2 = listOf(
            schemeWithLine("s2a", "途经一", "终点", "3路"),
            schemeWithLine("s2b", "途经一", "终点", "4路")
        )
        val combos = ViaRoutePlanning.combineAll(
            listOf(seg1, seg2), listOf(Waypoint("途经一", "113.1,22.5")), "起点", "终点"
        )
        assertEquals(4, combos.size)
        // 每个组合都是完整路线：2 程、第一段末程打途经点标记
        combos.forEach {
            assertEquals(2, it.group.legs.size)
            assertTrue(it.group.legs[0].isWaypointStop)
        }
        // 时长按时长升序排（这里都一样，稳定）
        assertTrue(combos.all { it.durationMinutes == 20 })
    }

    @Test
    fun combineAll_oneSegmentSingleScheme_notForcedUniqueViolation() {
        // 某段真的只有一个方案 → 组合数就是 1（唯一是合理的）
        val combos = ViaRoutePlanning.combineAll(
            listOf(
                listOf(schemeWithLine("only1", "起点", "途经一", "1路")),
                listOf(schemeWithLine("a", "途经一", "终点", "2路"), schemeWithLine("b", "途经一", "终点", "3路"))
            ),
            listOf(Waypoint("途经一")), "起点", "终点"
        )
        assertEquals(2, combos.size)
    }

    @Test
    fun combineAll_missingSegment_returnsOnlyCompleteCombos() {
        val combos = ViaRoutePlanning.combineAll(
            listOf(emptyList(), listOf(scheme("s2", listOf("途经一" to "终点")))),
            listOf(Waypoint("途经一")), "起点", "终点"
        )
        assertTrue(combos.isEmpty())
    }
}
