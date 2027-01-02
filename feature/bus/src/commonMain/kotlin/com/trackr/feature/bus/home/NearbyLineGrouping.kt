package com.trackr.feature.bus.home

import com.trackr.core.model.NearbyStopLineStatus

/**
 * 附近站里同一条线路的方向分组（参考 chelaile-open 的 NearbyDirection，改成 Kotlin 纯函数方便单测）。
 *
 * 同一条线的上下行共享线路名称与线路编号，仅 direction 不同；一组最多两个方向，方向不能重复，
 * 若起终点信息都完整则必须互为起终点（互逆）才合并，否则单独成组。
 */
internal object NearbyLineGrouping {

    fun routeKey(status: NearbyStopLineStatus): String {
        val line = status.line
        val name = line.name.trim()
        val no = line.lineNo.trim()
        val id = line.lineId.trim()
        val resolvedName = name.ifEmpty { no }.ifEmpty { id }
        val resolvedNo = no.ifEmpty { resolvedName }
        return "$resolvedName|$resolvedNo"
    }

    private fun compatible(bucket: List<NearbyStopLineStatus>, candidate: NearbyStopLineStatus): Boolean {
        if (bucket.isEmpty()) return true
        if (bucket.size >= 2) return false
        val line = candidate.line
        if (bucket.any { it.line.direction == line.direction }) return false
        val first = bucket.first().line
        val es = first.startStop.trim()
        val ee = first.endStop.trim()
        val ns = line.startStop.trim()
        val ne = line.endStop.trim()
        if (es.isNotEmpty() && ee.isNotEmpty() && ns.isNotEmpty() && ne.isNotEmpty()) {
            return ns == ee && ne == es
        }
        return true
    }

    /** 按线路名称 + 线路编号分组，保留原始出现顺序；不和前面任一组兼容就加后缀另起一组 */
    fun group(lines: List<NearbyStopLineStatus>): List<List<NearbyStopLineStatus>> {
        if (lines.isEmpty()) return emptyList()
        val grouped = LinkedHashMap<String, MutableList<NearbyStopLineStatus>>()
        for (status in lines) {
            if (status.line.lineId.isBlank() && status.line.name.isBlank() && status.line.lineNo.isBlank()) continue
            val base = routeKey(status)
            var key = base
            var suffix = 1
            var bucket = grouped[key]
            while (bucket != null && !compatible(bucket, status)) {
                suffix++
                key = "$base|group$suffix"
                bucket = grouped[key]
            }
            if (bucket == null) {
                bucket = mutableListOf()
                grouped[key] = bucket
            }
            bucket.add(status)
        }
        return grouped.values.toList()
    }
}
