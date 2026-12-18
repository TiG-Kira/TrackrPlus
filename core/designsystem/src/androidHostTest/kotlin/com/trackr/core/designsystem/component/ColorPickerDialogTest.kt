package com.trackr.core.designsystem.component

import android.view.View.MeasureSpec
import androidx.compose.ui.geometry.Offset
import com.trackr.core.designsystem.ui.Scaffold
import com.trackr.core.designsystem.ui.Surface
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.compose.runtime.CompositionLocalProvider
import com.trackr.core.designsystem.theme.TrackrTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ColorPickerDialogTest {
    @get:Rule val rule = createComposeRule()
    private var applied: Int? = null
    private var dismissed = false

    // miuix OverlayDialog 内部的 NavigationBackHandler 需要 NavigationEventDispatcherOwner，
    // Robolectric 空 Activity 环境不提供，测试里手动补上。
    private class TestOwner : NavigationEventDispatcherOwner {
        override val navigationEventDispatcher = NavigationEventDispatcher()
    }

    private fun show() {
        rule.setContent {
            CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides TestOwner()) {
                TrackrTheme {
                    // miuix OverlayDialog 需要 Scaffold 默认的 MiuixPopupHost 才能挂载弹层内容。
                    Scaffold { _ ->
                        Surface(Modifier.fillMaxSize()) { ColorPickerDialog(0x1F5FD6, onDismiss = { dismissed = true }, onColor = { applied = it }) }
                    }
                }
            }
        }
    }

    @Test
    fun rgbAndHexInputsStaySynchronizedAndApplyExactRgb() {
        show()
        rule.onNodeWithTag("color_picker_R").assertTextContains("31")
        rule.onNodeWithTag("color_picker_R").performTextReplacement("255")
        rule.onNodeWithTag("color_picker_hex").assertTextContains("#FF5FD6")
        rule.onNodeWithTag("color_picker_hex").performTextReplacement("#00FF00")
        rule.onNodeWithTag("color_picker_R").assertTextContains("0")
        rule.onNodeWithTag("color_picker_G").assertTextContains("255")
        rule.onNodeWithTag("color_picker_B").assertTextContains("0")
        rule.onNodeWithTag("color_picker_confirm").performClick()
        assertEquals(0x00FF00, applied)
    }

    @Test
    fun paletteStateDescriptionShowsSinglePercentSign() {
        show()
        val state = rule.onNodeWithTag("color_picker_palette").fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription]
        // Compose 资源的格式化不认 %% 转义，写成 %% 会原样显示两个百分号（#40）
        assertFalse(state, state.contains("%%"))
        assertTrue(state, Regex("""\d+%""").containsMatchIn(state))
    }

    @Test
    fun tappingAndDraggingPaletteUpdateRgbAndHex() {
        show()
        rule.onNodeWithTag("color_picker_hex").performTextReplacement("#00FF00")
        rule.onNodeWithTag("color_picker_palette").performTouchInput { click(center) }
        rule.onNodeWithTag("color_picker_R").assertTextContains("64")
        rule.onNodeWithTag("color_picker_G").assertTextContains("128")
        rule.onNodeWithTag("color_picker_B").assertTextContains("64")
        rule.onNodeWithTag("color_picker_palette").performTouchInput {
            swipe(center, Offset(width - 1f, height - 1f))
        }
        rule.onNodeWithTag("color_picker_R").assertTextContains("0")
        rule.onNodeWithTag("color_picker_B").assertTextContains("0")
        assertNull(applied)
    }

    @Test
    fun invalidChannelsDisableApplyAndCancelLeavesAppliedColorUntouched() {
        show()
        rule.onNodeWithTag("color_picker_R").performTextReplacement("999")
        rule.onNodeWithTag("color_picker_confirm").assertIsNotEnabled()
        rule.onNodeWithTag("color_picker_R").performTextReplacement("128")
        rule.onNodeWithTag("color_picker_confirm").assertIsEnabled()
        rule.onNodeWithTag("color_picker_hex").performTextReplacement("#XYZ")
        rule.onNodeWithTag("color_picker_confirm").assertIsNotEnabled()
        rule.onNodeWithTag("color_picker_cancel").performClick()
        assertTrue(dismissed)
        assertNull(applied)
    }

    /** #80：键盘把弹窗挤矮、内容要滚动时，敲一个字符窗口会重新布局，内容不能跳回顶部 */
    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h420dp")
    @org.junit.Ignore("miuix OverlayDialog 是 Compose 弹层，不是 android.app.Dialog，无法用 ShadowDialog 量窗口；重排不跳动改在模拟器/真机回归验证")
    fun windowRelayoutKeepsScrolledHexFieldInPlace() {
        show()
        rule.onNodeWithTag("color_picker_hex").performScrollTo().performClick()
        rule.waitForIdle()
        fun hexTop() = rule.onNodeWithTag("color_picker_hex").fetchSemanticsNode().positionInRoot.y
        fun scrolled() = rule.onNode(hasScrollAction()).fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange].value()
        val top = hexTop()
        val offset = scrolled()
        assertTrue("弹窗内容应当已经滚动", offset > 0f)

        // 弹窗是包内容高度的窗口，重新布局时系统先按整屏高度量一遍，再按键盘上方的实际高度量一遍。
        // Robolectric 里没有键盘，这里照真机的顺序量两遍。
        val decor = ShadowDialog.getLatestDialog().window!!.decorView
        rule.runOnUiThread {
            val width = MeasureSpec.makeMeasureSpec(decor.width, MeasureSpec.EXACTLY)
            val height = decor.height
            decor.measure(width, MeasureSpec.makeMeasureSpec(height * 4, MeasureSpec.AT_MOST))
            assertTrue("第一遍应当放得下全部内容", decor.measuredHeight > height)
            decor.measure(width, MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST))
            decor.layout(decor.left, decor.top, decor.right, decor.top + decor.measuredHeight)
        }

        assertEquals(offset, scrolled())
        assertEquals(top, hexTop())
    }

    @Test
    fun pickerDraftSurvivesSavedStateRestoration() {
        val restoration = StateRestorationTester(rule)
        restoration.setContent {
            CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides TestOwner()) {
                TrackrTheme {
                    // 弹层内容挂在 Scaffold 的 MiuixPopupHost 上，这里也要有 Scaffold 才能挂载。
                    Scaffold { _ ->
                        Surface(Modifier.fillMaxSize()) { ColorPickerDialog(0x1F5FD6, onDismiss = {}, onColor = { applied = it }) }
                    }
                }
            }
        }
        rule.onNodeWithTag("color_picker_hex").performTextReplacement("#CF304A")
        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithTag("color_picker_hex").assertTextContains("#CF304A")
        rule.onNodeWithTag("color_picker_R").assertTextContains("207")
        rule.onNodeWithTag("color_picker_confirm").performClick()
        assertEquals(0xCF304A, applied)
    }
}
