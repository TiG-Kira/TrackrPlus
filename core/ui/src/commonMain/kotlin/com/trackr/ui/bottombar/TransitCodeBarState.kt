package com.trackr.ui.bottombar

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 页面注册到根底栏尾部的悬浮操作（乘乘车码「乘车码」胶囊、定时页「新建定时」＋号等）：
 * 由页面声明可见性、图标 / 文字形态与点击回调；底栏在展开态（GlassNavigationBar
 * trailingAction）与收窄态（右端单格玻璃方）都显示它，两端几何由底栏统一驱动
 * （Kiba 同款收缩 / 展开）。同一时刻只有当前页签注册的尾巴会显示。
 */
@Stable
class TransitCodeBarState {
    var visible: Boolean by mutableStateOf(false)

    /** 展开态胶囊是否带文字（乘车码带「乘车码」，＋号按钮不带）。 */
    var expanded: Boolean by mutableStateOf(true)

    /** 收窄态单格玻璃方与展开态图标；为 null 时回落乘车码二维码图标。 */
    var icon: ImageVector? by mutableStateOf(null)

    /** 展开态胶囊文字；null 表示纯图标按钮。 */
    var label: String? by mutableStateOf(null)

    /** 测试 / UI 自动化定位用 tag，渲染到尾槽内容上（如 reminders_fab_add）。 */
    var testTag: String? by mutableStateOf(null)

    var onClick: (() -> Unit)? by mutableStateOf(null)

    /** 当前注册方令牌：页面切换动画期间旧页注销晚于新页注册，用令牌防止旧页 hide() 误清新页注册。 */
    var owner: Any? by mutableStateOf(null)

    fun update(
        visible: Boolean,
        icon: ImageVector? = null,
        label: String? = null,
        expanded: Boolean = true,
        testTag: String? = null,
        onClick: () -> Unit,
        owner: Any? = null,
    ) {
        this.visible = visible
        this.icon = icon
        this.label = label
        this.expanded = expanded
        this.testTag = testTag
        this.onClick = onClick
        this.owner = owner
    }

    /** [owner] 非空时仅清除自己注册的尾巴（不匹配说明新页面已接管，不动）。 */
    fun hide(owner: Any? = null) {
        if (owner != null && owner != this.owner) return
        visible = false
        onClick = null
    }
}

val LocalTransitCodeBarState = staticCompositionLocalOf<TransitCodeBarState?> { null }
