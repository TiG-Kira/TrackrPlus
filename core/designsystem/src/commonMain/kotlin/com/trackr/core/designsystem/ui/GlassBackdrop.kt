package com.trackr.core.designsystem.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import top.yukonga.miuix.kmp.blur.Backdrop

/**
 * 顶栏玻璃取景层（页级）：只允许页面显式提供**不含顶栏自身**的层。
 *
 * 根级记录层若包含顶栏（或任何玻璃按钮自身子树），玻璃按钮（projectBackwards 节点）
 * 采样含自身子树的层时，hwui prepareTree 投影会无限递归，在 HyperOS 实机上以
 * RenderThread 栈溢出（SIGSEGV）闪退。页面经 [Scaffold] 自动挂载内容层并 provide 这里，
 * 顶栏（topBar 槽在内容层外）采样即得 Kiba 同款真玻璃。
 */
val LocalTopBarGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * 页面玻璃取景层注册表：页面经 [Scaffold] 把内容层登记上来，根底栏（在页面组合之外、
 * 读不到页面内部的 CompositionLocal）从这里读「当前页内容层」采样。
 *
 * 多页并存（转场动画期间新旧页同时在组合里）时用 [put]/[remove] 记账，[current] 取
 * 最后注册的存活层：push 时新页后注册 → 取新页；pop 时新页移除 → 自动回落旧页
 * （根 Scaffold 注册的整树层兜底）。
 *
 * 实现要点（修复偶现「底栏/圆钮底板消失」）：
 * - 用**有序列表**按 put 顺序记录，[current] 确定性取最后注册项；不用
 *   `mutableStateMapOf.values.lastOrNull()`——后者依赖无序 HashMap 迭代，转场多页
 *   并存时会偶发取到正被 dispose 的旧页层，其 GraphicsLayer 已失效，miuix 采样到空
 *   内容即不绘制，底栏底板与圆钮便会同时消失。
 * - 用显式 [mutableStateOf] 暴露 [current]：put/remove 更新它即可让底栏/圆钮重组。
 *   这样即使某页层被移除，消费者也会立即重算并回落到有效层，不会持续采样失效层。
 */
@Stable
class PageGlassBackdropState {
    private data class Entry(val owner: Any, val backdrop: Backdrop)

    /** 按注册顺序排列，最后一项即当前页层。 */
    private val layers = mutableListOf<Entry>()

    private val _current = mutableStateOf<Backdrop?>(null)

    /** 当前应采样的页级取景层；无页面注册时为 null（消费者回落无采样分支）。 */
    val current: Backdrop?
        get() = _current.value

    fun put(owner: Any, backdrop: Backdrop) {
        // 同一 owner 先移除旧项：backdrop 因图形资源重建而换新时，确保登记的是最新对象。
        layers.removeAll { it.owner === owner }
        layers.add(Entry(owner, backdrop))
        _current.value = layers.last().backdrop
    }

    fun remove(owner: Any) {
        layers.removeAll { it.owner === owner }
        // 回落到最后一个存活层（根 Scaffold 的整树层兜底），而非直接置 null。
        _current.value = layers.lastOrNull()?.backdrop
    }
}

val LocalPageGlassBackdropState = staticCompositionLocalOf<PageGlassBackdropState?> { null }
