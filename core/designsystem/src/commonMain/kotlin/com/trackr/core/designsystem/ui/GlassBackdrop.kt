package com.trackr.core.designsystem.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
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
 */
@Stable
class PageGlassBackdropState {
    private val layers = mutableStateMapOf<Any, Backdrop>()

    /** 当前应采样的页级取景层；无页面注册时为 null（消费者回落无采样分支）。 */
    val current: Backdrop?
        get() = layers.values.lastOrNull()

    fun put(owner: Any, backdrop: Backdrop) {
        layers[owner] = backdrop
    }

    fun remove(owner: Any) {
        layers.remove(owner)
    }
}

val LocalPageGlassBackdropState = staticCompositionLocalOf<PageGlassBackdropState?> { null }
