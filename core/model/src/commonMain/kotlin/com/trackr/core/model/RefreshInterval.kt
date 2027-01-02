package com.trackr.core.model

/**
 * 首页、站点页、线路页的自动刷新间隔（秒）。
 * 没存过或认不出按 [Three]（保留原来的 3 秒轮询）。
 */
enum class RefreshInterval(val seconds: Int) {
    Three(3),
    Five(5),
    Ten(10),
    Fifteen(15),
    Thirty(30);

    val millis: Long get() = seconds * 1000L
}
