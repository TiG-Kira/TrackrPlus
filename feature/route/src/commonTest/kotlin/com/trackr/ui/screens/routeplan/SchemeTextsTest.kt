package com.trackr.ui.screens.routeplan

import com.trackr.core.model.AmapTransitSchemeResult
import com.trackr.core.model.CandidateLine
import com.trackr.core.model.GroupTrackingSessionState
import com.trackr.core.model.LegPhase
import com.trackr.core.model.TrackingSessionState
import com.trackr.core.model.TransitGroup
import com.trackr.core.model.TransitLeg
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 规划页纯函数：方案标签选法、文案、分段条、追踪状态条（原 RoutePlanScreenTest 里的纯函数用例搬来） */
class SchemeTextsTest {

    private fun scheme(
        id: String,
        minutes: Int,
        transfers: Int,
        walk: Int,
        lineNames: List<String> = listOf("1路")
    ): AmapTransitSchemeResult {
        val legs = lineNames.mapIndexed { index, name ->
            TransitLeg(
                legIndex = index,
                fromStopName = "站$index",
                toStopName = "站${index + 1}",
                candidateLines = listOf(CandidateLine(cityId = "0755", lineId = "amap_$name", lineName = name)),
                walkingDistanceMeters = if (index == 0) 0 else 80
            )
        }
        return AmapTransitSchemeResult(
            title = id,
            durationMinutes = minutes,
            walkingMeters = walk,
            costYuan = "4.0",
            transferCount = transfers,
            group = TransitGroup(id = id, name = id, legs = legs)
        )
    }

    @Test
    fun pickSchemeTabs_threeDistinctWinners_getFixedNames() {
        val tabs = pickSchemeTabs(
            listOf(
                scheme("a", 32, 1, 820),
                scheme("b", 38, 0, 640),
                scheme("c", 35, 1, 260),
                scheme("d", 36, 1, 1100)
            )
        )
        assertEquals(listOf("最快", "少换乘", "少走路"), tabs.map { it.label })
        assertEquals(listOf("a", "b", "c"), tabs.map { it.scheme.group.id })
    }

    @Test
    fun pickSchemeTabs_sameSchemeWinsTwice_mergesNamesAndFillsWithOther() {
        // a 最快也换乘最少；c 走路最少；剩下的 b 补成「备选」
        val tabs = pickSchemeTabs(
            listOf(
                scheme("a", 30, 0, 800),
                scheme("b", 40, 1, 600),
                scheme("c", 45, 1, 200),
                scheme("d", 50, 2, 900)
            )
        )
        assertEquals(listOf("最快 · 少换乘", "少走路", "备选"), tabs.map { it.label })
        assertEquals(listOf("a", "c", "b"), tabs.map { it.scheme.group.id })
    }

    @Test
    fun pickSchemeTabs_tiesPreferFasterThenEarlier() {
        // 换乘平手取更快的 b；步行平手且时长平手取靠前的 a
        val tabs = pickSchemeTabs(
            listOf(
                scheme("a", 30, 1, 300),
                scheme("b", 28, 1, 300)
            )
        )
        assertEquals(listOf("最快 · 少换乘 · 少走路", "备选"), tabs.map { it.label })
        assertEquals(listOf("b", "a"), tabs.map { it.scheme.group.id })
    }

    @Test
    fun pickSchemeTabs_oneOrNone() {
        assertEquals(emptyList(), pickSchemeTabs(emptyList()))
        assertEquals(listOf("唯一方案"), pickSchemeTabs(listOf(scheme("a", 30, 1, 300))).map { it.label })
    }

    @Test
    fun metroSchemes_defaultExcludedAsAlternatives() {
        val bus = scheme("bus", 30, 1, 500)
        val metro = scheme("metro", 25, 0, 300, listOf("地铁1号线"))
        // 地铁方案排到后面、打「地铁备选」标签，公交方案拿「最快」
        val tabs = pickSchemeTabs(listOf(metro, bus))
        assertEquals(2, tabs.size)
        assertTrue(tabs[0].label.contains("最快"))
        assertEquals("bus", tabs[0].scheme.group.id)
        assertEquals(TAG_METRO, tabs[1].label)
        assertEquals("metro", tabs[1].scheme.group.id)
        assertTrue(schemeHasMetro(metro))
        assertFalse(schemeHasMetro(bus))
    }

    @Test
    fun metroBackups_cappedAtTwo_andPrimaryStaysBus() {
        val buses = listOf(
            scheme("busA", 40, 1, 500),
            scheme("busB", 45, 0, 400),
            scheme("busC", 50, 2, 300)
        )
        val metros = listOf(
            scheme("metro1", 20, 0, 200, listOf("地铁1号线")),
            scheme("metro2", 22, 1, 220, listOf("地铁2号线")),
            scheme("metro3", 25, 0, 250, listOf("地铁3号线")),
            scheme("metro4", 28, 1, 280, listOf("地铁4号线"))
        )
        // 普通规划 3 个主力位
        val tabs = pickSchemeTabs(metros + buses, maxTabs = MAX_SCHEME_TABS)
        // 首要推荐必为全程公交
        assertFalse(schemeHasMetro(tabs.first().scheme))
        assertTrue(tabs.first().label.contains("最快"))
        // 地铁备选最多 2 条，且全部排在公交之后
        val metroTabs = tabs.filter { it.label == TAG_METRO }
        assertTrue(metroTabs.size <= MAX_METRO_BACKUPS)
        assertEquals(2, metroTabs.size)
        val firstMetro = tabs.indexOfFirst { it.label == TAG_METRO }
        val lastBus = tabs.indexOfLast { it.label != TAG_METRO }
        assertTrue(firstMetro > lastBus, "地铁备选应排在全部公交主力之后")
        // 3 个公交主力 + 2 个地铁备选
        assertEquals(listOf("busA", "busB", "busC", "metro1", "metro2"), tabs.map { it.scheme.group.id })
    }

    @Test
    fun allBusPlans_noMetroBackupTag() {
        val tabs = pickSchemeTabs(
            listOf(
                scheme("a", 30, 1, 500),
                scheme("b", 38, 0, 400),
                scheme("c", 45, 2, 300)
            )
        )
        assertTrue(tabs.all { !schemeHasMetro(it.scheme) })
        assertTrue(tabs.none { it.label == TAG_METRO })
    }

    @Test
    fun allMetroPlans_fallbackToLimitedMetroBackups() {
        val metros = listOf(
            scheme("m1", 20, 0, 200, listOf("地铁1号线")),
            scheme("m2", 25, 1, 250, listOf("地铁2号线")),
            scheme("m3", 30, 0, 300, listOf("地铁3号线"))
        )
        val tabs = pickSchemeTabs(metros, maxTabs = MAX_VIA_SCHEME_TABS)
        // 没有任何公交时退回地铁备选，但仍最多 2 条
        assertEquals(MAX_METRO_BACKUPS, tabs.size)
        assertTrue(tabs.all { it.label == TAG_METRO })
    }

    @Test
    fun busOnlyLegs_stripsMetroAndReindexes() {
        val mixed = scheme("mixed", 40, 2, 600, listOf("B612", "地铁1号线", "M492"))
        val busLegs = busOnlyLegs(mixed)
        assertNotNull(busLegs)
        assertEquals(2, busLegs.size)
        assertEquals(listOf(0, 1), busLegs.map { it.legIndex })
        assertEquals(listOf("B612", "M492"), busLegs.map { it.primaryLine!!.lineName })
        // 纯地铁方案没有可追踪公交程
        val pureMetro = scheme("pure", 20, 0, 200, listOf("地铁2号线"))
        assertEquals(null, busOnlyLegs(pureMetro))
    }

    @Test
    fun schemeTexts_summaryTimesAndSegments() {
        assertEquals("步行 820 米 · 换乘 1 次 · ¥4.0", schemeSummaryText(scheme("s0", 32, 1, 820)))
        assertEquals("步行 640 米 · 不用换乘 · ¥4.0", schemeSummaryText(scheme("s1", 38, 0, 640)))
        assertEquals("直达", schemeTransferText(scheme("s1", 38, 0, 640)))
        assertEquals("换 1 次", schemeTransferText(scheme("s0", 32, 1, 820)))

        val zone = TimeZone.of("Asia/Shanghai")
        val now = LocalDateTime(2026, 10, 31, 7, 42).toInstant(zone).toEpochMilliseconds()
        assertEquals("07:42 出发 · 08:14 到", departArriveText(now, 32, zone))

        // 步行 240 米：第 2 程前 80 米 + 末段 160 米；站序不可信，两程平分剩余时长
        val segments = planSegments(scheme("x", 30, 1, 240, listOf("B612", "M492")))
        assertEquals(listOf(false, true, false, true), segments.map { it.isWalk })
        assertEquals(listOf("B612", "", "M492", ""), segments.map { it.label })
        assertEquals(1f, segments[1].weight, 0.01f)
        assertEquals(2f, segments[3].weight, 0.01f)
        assertEquals(13.5f, segments[0].weight, 0.01f)
    }

    private fun trackingSession(phase: LegPhase, stops: Int, eta: Int) = GroupTrackingSessionState(
        groupId = "s0",
        activeLegIndex = 0,
        totalLegs = 2,
        trackingSessionState = TrackingSessionState(
            isActive = true,
            legPhase = phase,
            stopsRemaining = stops,
            etaSeconds = eta,
            currentLegIndex = 0,
            totalLegs = 2
        )
    )

    @Test
    fun trackingStatusText_byPhase() {
        assertEquals("第 1/2 程 · 等车 · 4 分钟", trackingStatusText(trackingSession(LegPhase.WAITING_BOARD, 2, 240)))
        assertEquals("第 1/2 程 · 乘车 · 2 站后下车", trackingStatusText(trackingSession(LegPhase.ON_BOARD, 2, 300)))
        assertEquals(LegPhase.ON_BOARD, trackingPhaseOf(trackingSession(LegPhase.ON_BOARD, 2, 300)))
    }
}
