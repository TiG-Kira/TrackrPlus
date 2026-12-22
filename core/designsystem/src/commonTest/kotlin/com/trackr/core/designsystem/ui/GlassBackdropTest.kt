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
}
