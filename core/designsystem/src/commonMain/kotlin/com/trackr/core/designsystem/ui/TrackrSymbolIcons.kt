// Copyright 2026, Trackr+
// SPDX-License-Identifier: Apache-2.0

package com.trackr.core.designsystem.ui

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector

/**
 * miuix 官方 Symbol 图标（变量字体）快照。
 *
 * miuix 的返回箭头是 Symbol 体系里的 `MiuixIcons.Symbol.Back`——HyperOS 风格、
 * 粗细随字重变化的自绘箭头。玻璃图标集（`MiuixGlassIcons`）里的 Back 是细线变体，
 * 视觉上与 Material ArrowBack 几乎一致，因此全站返回按钮统一走这里。
 *
 * Symbol 是运行时按字重生成的路径，这里固化成 [ImageVector] 便于放进 `Icon` 等
 * 需要 ImageVector 的位置。
 */
object TrackrSymbolIcons {

    /** miuix 返回箭头（Symbol Regular 字重，24dp）。 */
    val Back: ImageVector by lazy {
        MiuixIcons.Symbol.Back.toImageVector(weight = SymbolWeights.Regular, defaultSize = 24.dp)
    }

    /** miuix 返回箭头（Symbol Medium 字重，24dp），用于强调态。 */
    val BackMedium: ImageVector by lazy {
        MiuixIcons.Symbol.Back.toImageVector(weight = SymbolWeights.Medium, defaultSize = 24.dp)
    }

    /** 便于按需指定尺寸/字重重新固化的通用入口。 */
    fun back(size: Dp = 24.dp, weight: Float = SymbolWeights.Regular): ImageVector =
        MiuixIcons.Symbol.Back.toImageVector(weight = weight, defaultSize = size)
}
