package com.trackr.core.model

/**
 * 站台切换标签（**仅 UI 文案用**）：给每个站台编号，并列出该车场所有线路的不同终点站方向，
 * 形如「站台 1 · 往 A站、B站 方向」。
 *
 * 旧逻辑只取出现次数最多的单个终点站（「往 X」），同一站台有多条开往不同方向的车时会漏标；
 * 现在把该车场所有不同终点站都列出来（按首次出现顺序、去空、去重），让用户一眼看到该站台的全部方向。
 * 没有拿到任何线路/终点站（空壳站台、补全失败）时只返回「站台 N」，不带方向后缀。
 *
 * @param stops 站台列表，顺序即站台编号（从 1 起）
 */
fun platformLabels(stops: List<NearbyStop>): List<String> = stops.mapIndexed { idx, stop ->
    val ends = stop.lines
        .filter { it.line.lineId.isNotBlank() }
        .map { it.line.endStop.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
    val base = "站台 ${idx + 1}"
    if (ends.isEmpty()) base else "$base · 往 ${ends.joinToString("、")} 方向"
}
