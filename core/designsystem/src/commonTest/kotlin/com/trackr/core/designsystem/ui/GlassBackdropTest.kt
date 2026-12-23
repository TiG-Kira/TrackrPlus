package com.trackr.core.designsystem.ui

import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import top.yukonga.miuix.kmp.blur.Backdrop
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * 页级玻璃取景层注册表的回归测试。
 *
 * 重点不是「能取到最后一层」，而是闪退防护的两条不变量：
 * 1. 被 dispose 的层立刻失效（即便移除的不是最后一层，过滤视图也要回落到下一个存活层）；
 * 2. content 子树的过滤视图永远拿不到本层 / 祖先内容层，找不到外层时回落 null（实色 fallback）。
 */
class PageGlassBackdropStateTest {

    private class FakeBackdrop(private val label: String) : Backdrop {
        override val isCoordinatesDependent: Boolean = false
        override fun DrawScope.drawBackdrop(
            density: Density,
            coordinates: LayoutCoordinates?,
            layerBlock: (GraphicsLayerScope.() -> Unit)?,
            downscaleFactor: Float,
        ) = Unit

        override fun toString(): String = label
    }

    @Test
    fun current_followsLastRegisteredLayer_andFallsBackOnRemove() {
        val state = PageGlassBackdropState()
        val root = FakeBackdrop("root")
        val pageA = FakeBackdrop("pageA")
        val pageB = FakeBackdrop("pageB")
        val rootOwner = Any()
        val aOwner = Any()
        val bOwner = Any()

        assertNull(state.current)
        state.put(rootOwner, root)
        assertEquals(root, state.current)
        state.put(aOwner, pageA)
        assertEquals(pageA, state.current)
        state.put(bOwner, pageB)
        assertEquals(pageB, state.current)

        state.remove(bOwner)
        assertEquals(pageA, state.current)
        state.remove(aOwner)
        assertEquals(root, state.current)
        state.remove(rootOwner)
        assertNull(state.current)
    }

    @Test
    fun putSameOwner_replacesBackdropAndMovesItToNewest() {
        val state = PageGlassBackdropState()
        val owner = Any()
        val old = FakeBackdrop("old")
        val other = FakeBackdrop("other")
        val otherOwner = Any()
        val new = FakeBackdrop("new")

        state.put(owner, old)
        state.put(otherOwner, other)
        assertEquals(other, state.current)

        state.put(owner, new)
        assertEquals(new, state.current)

        state.remove(owner)
        assertEquals(other, state.current)
    }

    @Test
    fun contentView_neverSamplesOwnOrAncestorContentLayer() {
        val state = PageGlassBackdropState()
        val rootOwner = Any()
        val pageOwner = Any()
        val nestedOwner = Any()
        val root = FakeBackdrop("root")
        val page = FakeBackdrop("page")
        val nested = FakeBackdrop("nested")
        state.put(rootOwner, root)

        val rootContent = state.forDescendants(rootOwner)
        assertNull(rootContent.current, "根内容里没有外层可采，必须回落 null 而不是采根层")

        state.put(pageOwner, page)
        assertEquals(page, state.current)
        assertEquals(page, rootContent.current, "根层 content 视图可以看到页面自己的层（它不含根底栏）")

        val pageContent = rootContent.forDescendants(pageOwner)
        assertNull(pageContent.current, "页面 content 排除根层与本层后必须回落 null")

        // 嵌套页面：自己注册到同一份根注册表，外层 content 视图仍不能采到它。
        state.put(nestedOwner, nested)
        assertEquals(nested, state.current)
        assertEquals(nested, pageContent.current, "页面的 content 仍排除 root 与 page，只能看到更深层嵌套层")

        val nestedContent = pageContent.forDescendants(nestedOwner)
        assertNull(nestedContent.current, "嵌套 content 排除 root/page/nested 后没有可采层")

        // 同层重复 put（图形资源重建换新对象）后依然不能采到自己，只能回落更深层。
        val replacement = FakeBackdrop("replacement")
        state.put(pageOwner, replacement)
        assertEquals(nested, pageContent.current, "排除集合按 owner 记，换对象后不会重新暴露本层")
        assertEquals(replacement, state.current)
    }

    @Test
    fun removingNonLastLayer_invalidatesFilteredViewImmediately() {
        val state = PageGlassBackdropState()
        val rootOwner = Any()
        val pageOwner = Any()
        val root = FakeBackdrop("root")
        val page = FakeBackdrop("page")
        state.put(rootOwner, root)
        state.put(pageOwner, page)

        val pageContent = state.forDescendants(pageOwner)
        assertEquals(root, pageContent.current)

        // 移除的不是最后一层：未过滤的 current 还是 page（对象没变），但过滤视图必须马上
        // 发现 root 已不在，返回 null，不能再把已 dispose 的 root 层交给 miuix 采样。
        state.remove(rootOwner)
        assertEquals(page, state.current)
        assertNull(pageContent.current)
    }

    @Test
    fun scrimBackdrop_disabledOnMapPage_withoutFallingBackToEarlierLayer() {
        val state = PageGlassBackdropState()
        val rootOwner = Any()
        val mapOwner = Any()
        val root = FakeBackdrop("root")
        val map = FakeBackdrop("map")

        state.put(rootOwner, root)
        assertEquals(root, state.scrimBackdrop, "普通页面底栏 scrim 正常采样当前层")

        // 路线页（全屏原生地图）禁用底栏纹理模糊，但玻璃胶囊仍走 current 采样本层。
        state.put(mapOwner, map, allowScrimTextureBlur = false)
        assertEquals(map, state.current, "玻璃胶囊/圆钮仍采样本页层")
        assertNull(state.scrimBackdrop, "底栏 scrim 必须回落纯渐隐，不能采样地图层")

        // 路线页移除后，栈顶回到根层，底栏 scrim 自动恢复纹理模糊。
        state.remove(mapOwner)
        assertEquals(root, state.scrimBackdrop, "离开路线页后底栏 scrim 恢复采样")
    }

    @Test
    fun rootLayer_neverPreemptsPageLayer_evenWhenRePutLast() {
        val state = PageGlassBackdropState()
        val rootOwner = Any()
        val pageOwner = Any()
        val root = FakeBackdrop("root")
        val page = FakeBackdrop("page")
        state.put(rootOwner, root, isRoot = true)
        state.put(pageOwner, page)
        assertEquals(page, state.current)
        assertEquals(page, state.scrimBackdrop)

        // 图形资源重建导致根层被重新 put 到列表末尾：不能让整树兜底层抢占当前页层，
        // 否则底栏/圆钮会突然改采坐标基准不同的整树层，返回导航时表现为模糊错位。
        state.put(rootOwner, root, isRoot = true)
        assertEquals(page, state.current, "根层重新注册后仍须优先采当前页面层")
        assertEquals(page, state.scrimBackdrop, "底栏 scrim 同样不能回落到整树根层")

        state.remove(pageOwner)
        assertEquals(root, state.current, "无页面层时才回落根整树兜底层")
        assertNull(state.scrimBackdrop, "根整树兜底层曾致概率性采样闪退，底栏 scrim 绝不采样它")
    }

    @Test
    fun scrimBackdrop_pureFadeWhileTransitionHasMultiplePageLayers() {
        val state = PageGlassBackdropState()
        val rootOwner = Any()
        val prevOwner = Any()
        val nextOwner = Any()
        val root = FakeBackdrop("root")
        val prev = FakeBackdrop("prev")
        val next = FakeBackdrop("next")
        state.put(rootOwner, root, isRoot = true)
        state.put(prevOwner, prev)

        // 返回转场期间：目标页先重新 put，退场页尚未 remove，两页并存。
        state.put(nextOwner, next)
        assertEquals(next, state.current, "玻璃胶囊仍采最新目标页层")
        assertNull(state.scrimBackdrop, "转场多页并存时底栏 scrim 回落纯渐隐，避免采样带滑动位移的层")

        // 退场页 dispose 后回到单页稳定态，纹理模糊恢复。
        state.remove(prevOwner)
        assertEquals(next, state.scrimBackdrop, "单页稳定后底栏 scrim 恢复纹理模糊")
    }

    @Test
    fun safeGlassBackdrop_onlyOnStableSingleNonRootPage() {
        val state = PageGlassBackdropState()
        val rootOwner = Any()
        val pageOwner = Any()
        val otherOwner = Any()
        val root = FakeBackdrop("root")
        val page = FakeBackdrop("page")
        val other = FakeBackdrop("other")

        // 只有根整树层（含所有页面/顶栏）时绝不能交给跨子树玻璃消费者采样：
        // 历史上采样根 NavDisplay 层导致 HyperOS RenderThread 投影递归 SIGSEGV。
        state.put(rootOwner, root, isRoot = true)
        assertEquals(root, state.current, "current 仍保留整树兜底语义供内部过滤视图使用")
        assertNull(state.safeGlassBackdrop, "跨子树玻璃消费者绝不采样整树根层")

        // 单页稳定态：交付该页内容层（不含顶栏/底栏自身）。
        state.put(pageOwner, page)
        assertEquals(page, state.safeGlassBackdrop)

        // 转场多页并存：退场页带水平位移，采样会成环或错位，统一回落 null 走实色 fallback。
        state.put(otherOwner, other)
        assertEquals(other, state.current)
        assertNull(state.safeGlassBackdrop, "转场多页并存时不向玻璃消费者交付任何采样源")

        state.remove(otherOwner)
        assertEquals(page, state.safeGlassBackdrop, "单页稳定后恢复采样")

        state.remove(pageOwner)
        assertNull(state.safeGlassBackdrop, "页面全部 dispose 后不回落整树根层")
    }
}
