package com.trackr.core.network.remote.chelaile

import com.trackr.core.model.BusStop
import com.trackr.core.network.remote.chelaile.ChelaileApiClient.Companion.nextStopNameOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChelaileApiClientTest {

    private val stops = listOf(
        BusStop(stopId = "s1", name = "科技园", order = 1),
        BusStop(stopId = "s2", name = "深大北门", order = 2),
        BusStop(stopId = "s3", name = "白石洲", order = 3)
    )

    @Test
    fun upstreamName_isPreferred() {
        assertEquals("上游站名", nextStopNameOf("上游站名", 2, stops))
    }

    @Test
    fun missingName_fallsBackToStopOrder() {
        assertEquals("深大北门", nextStopNameOf(null, 2, stops))
        assertEquals("深大北门", nextStopNameOf("", 2, stops))
        assertEquals("深大北门", nextStopNameOf("   ", 2, stops))
    }

    @Test
    fun unknownOrInvalidOrder_returnsNull() {
        assertNull(nextStopNameOf(null, 0, stops))
        assertNull(nextStopNameOf(null, -1, stops))
        assertNull(nextStopNameOf(null, 999, stops))
    }
}
