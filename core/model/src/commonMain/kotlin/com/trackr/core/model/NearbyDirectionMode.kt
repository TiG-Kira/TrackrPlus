package com.trackr.core.model

/**
 * 首页附近站卡片里，同一条线路的上下行怎么显示。
 *
 * - [Separate]：分开显示（每条方向一行，默认，和以前一样）。
 * - [SingleDirection]：只显示最近站台的方向（同一条线上下行都有时选最快到的那一行）。
 * - [Merged]：合并上下行成一张行，主行显示一个方向，另一方向收在同组的副行里。
 */
enum class NearbyDirectionMode { Separate, SingleDirection, Merged }
