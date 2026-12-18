package com.trackr.ui.bottombar

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 「乘车码」按钮在底栏内的状态：由首页（公交）注册可见性、展开态与点击回调；
 * 底栏在展开态（GlassNavigationBar trailingAction）与收窄态（右端单格玻璃方）都显示它，
 * 两端几何由底栏统一驱动（Kiba 同款收缩 / 展开）。
 */
@Stable
class TransitCodeBarState {
    var visible: Boolean by mutableStateOf(false)
    var expanded: Boolean by mutableStateOf(true)
    var onClick: (() -> Unit)? by mutableStateOf(null)

    fun update(visible: Boolean, expanded: Boolean, onClick: () -> Unit) {
        this.visible = visible
        this.expanded = expanded
        this.onClick = onClick
    }

    fun hide() {
        visible = false
        onClick = null
    }
}

val LocalTransitCodeBarState = staticCompositionLocalOf<TransitCodeBarState?> { null }
