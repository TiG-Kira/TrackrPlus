package com.trackr.feature.route

import com.trackr.core.model.CandidateLine
import com.trackr.core.model.isSubwayLineName
import com.trackr.core.navigation.ScreenKey
import com.trackr.ui.screens.favoritesgroup.boardStopOrderForDetail

/**
 * 从路线规划 / 路线详情的一条候选线路跳线路详情：带上上车站和下车站名。
 * 高德方案没对齐到实时源时站序是占位的（上车站 = 1），只带站序会落到首站、方向也可能反；
 * 线路页按站名找候车站并判方向。
 */
fun CandidateLine.toLineDetailKey(): ScreenKey.LineDetail = ScreenKey.LineDetail(
    cityId = cityId,
    lineId = lineId,
    targetOrder = boardStopOrderForDetail(),
    stopId = "",
    source = source,
    lineName = lineName,
    boardStopName = startStopName,
    alightStopName = endStopName
)

/**
 * 点候选线跳哪个详情页：
 * - 地铁段（高德「地铁1号线」）跳本 App 的地铁线路图 [ScreenKey.MetroLineDetail]——数据源搜索不提供地铁的
 *   实时在途数据，候选线上的 id 是高德公交线路 id，拿它打开线路详情只会落到失效页；地铁页按线路名匹配。
 * - 其余仍是公交线路详情 [toLineDetailKey]。
 *
 * @param fallbackCityName 候选线没记城市（老数据）时用当前所选城市
 */
fun CandidateLine.toDetailScreenKey(fallbackCityName: String): ScreenKey =
    if (isSubwayLineName(lineName)) {
        ScreenKey.MetroLineDetail(
            cityName = cityName.ifBlank { fallbackCityName },
            lineId = lineId,
            lineName = lineName
        )
    } else {
        toLineDetailKey()
    }
