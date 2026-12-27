package com.trackr.core.model

/**
 * 线路名对齐：同一条线在高德和实时数据源里的叫法常常不一样——
 * 高德给「S2路/商务公交2路」，数据源里只有「S2」；高德给「地铁1号线」，地铁图里是「地铁1号线(罗宝线)」。
 * 这里给出别名切分、核心名归一、同线判定与搜索关键字，路线对齐（`RouteAlignmentService`）和地铁线路匹配共用。
 */

/** 别名分隔符：高德常用「/」把主名和别名并排，也有用顿号、逗号的 */
private val LINE_NAME_ALIAS_SEPARATOR = Regex("""[/／|｜、,，;；]""")

/** 括号 / 方括号附注：「地铁1号线(罗宝线)」「B796[区间]」 */
private val LINE_NAME_ANNOTATION_REGEX = Regex("""[（(][^）)]*[）)]|\[[^\[\]]*]""")

/** 线路名前缀：地铁两边叫法不一（「地铁1号线」/「1号线」） */
private val LINE_NAME_PREFIXES = listOf("地铁", "轨道交通")

/** 线路名尾部可剥的后缀词（数据源写「S2路」、高德只给「S2」，反过来也一样） */
private val LINE_NAME_SUFFIXES = listOf("快线", "支线", "专线", "内环", "外环", "上行", "下行", "区间", "路", "线")

/** 一个线路名最多拆出几个搜索关键字，避免名字里别名很多时打爆上游搜索 */
private const val MAX_LINE_NAME_KEYWORDS = 5

/**
 * 把线路名拆成别名：先剥附注，再按分隔符切。
 * 「S2路/商务公交2路」→ ["S2路", "商务公交2路"]；普通名字原样返回一个。
 */
fun lineNameAliases(name: String): List<String> =
    name.replace(LINE_NAME_ANNOTATION_REGEX, " ")
        .split(LINE_NAME_ALIAS_SEPARATOR)
        .map { it.trim() }
        .filter { it.isNotBlank() }

/**
 * 线路名归一：剥括号附注与空白、去「地铁 / 轨道交通」前缀、去尾部「路 / 线 / 快线 …」后缀。
 * 「S2路」→「S2」、「地铁1号线」→「1号」、「B796[区间]」→「B796」。
 */
fun coreLineName(name: String): String {
    var current = name.replace(LINE_NAME_ANNOTATION_REGEX, "")
        .replace(" ", "")
        .replace("　", "") // 全角空格
        .trim()
    for (prefix in LINE_NAME_PREFIXES) {
        while (current.startsWith(prefix) && current.length > prefix.length) {
            current = current.removePrefix(prefix)
        }
    }
    while (true) {
        val suffix = LINE_NAME_SUFFIXES.firstOrNull { current.endsWith(it) && current.length > it.length } ?: break
        current = current.removeSuffix(suffix)
    }
    return current
}

/**
 * 两个线路名是不是同一条线：任一别名归一后相等，或一边是另一边的前缀且多出来的只是中文后缀
 * （「300快」对「300」）。多出来的含字母 / 数字就不是同一条线（「S2A」≠「S2」、「12路」≠「1路」）。
 */
fun isSameLineName(left: String, right: String): Boolean {
    if (left.isBlank() || right.isBlank()) return false
    val leftAliases = lineNameAliases(left)
    val rightAliases = lineNameAliases(right)
    if (leftAliases.isEmpty() || rightAliases.isEmpty()) return false
    return leftAliases.any { l ->
        rightAliases.any { r -> sameCoreLineName(coreLineName(l), coreLineName(r)) }
    }
}

/**
 * 高德线路名 → 依次尝试的搜索关键字：先原名（保持旧行为），再逐个别名，最后才是剥掉后缀的短名。
 * 「S2路/商务公交2路」→ ["S2路/商务公交2路", "S2路", "S2", "商务公交2路", "商务公交2"]。
 */
fun lineNameSearchKeywords(name: String): List<String> {
    val keywords = LinkedHashSet<String>()
    val raw = name.trim()
    if (raw.isNotEmpty()) keywords += raw
    for (alias in lineNameAliases(name)) {
        keywords += alias
        val core = coreLineName(alias)
        if (core.isNotEmpty()) keywords += core
    }
    return keywords.take(MAX_LINE_NAME_KEYWORDS)
}

private fun sameCoreLineName(a: String, b: String): Boolean {
    if (a.isEmpty() || b.isEmpty()) return false
    if (a == b) return true
    return onlySuffixExtra(a, b) || onlySuffixExtra(b, a)
}

/** [longer] 是 [shorter] 加上一段不含字母数字的中文后缀 */
private fun onlySuffixExtra(longer: String, shorter: String): Boolean {
    if (shorter.isEmpty() || longer.length <= shorter.length) return false
    if (!longer.startsWith(shorter)) return false
    return longer.removePrefix(shorter).none { it in '0'..'9' || it in 'a'..'z' || it in 'A'..'Z' }
}
