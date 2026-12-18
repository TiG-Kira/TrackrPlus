package com.trackr.ui.screens.linedetail

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.model.BusLineDirection
import com.trackr.core.model.BusStop
import com.trackr.core.model.LiveBus
import com.trackr.core.model.RailMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 收缩态滚动崩溃复现（1.0.4 用户实机反馈：所有带按钮的顶栏收起后继续滚动，
 * 玻璃按钮底板出现时大概率闪退；根因是顶栏在被采样层内自采样，miuix rc06 已修）。
 * Robolectric 不跑真着色器，但收起路径里的状态机 / 布局 / 绘制逻辑异常会在这里抛出。
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LineDetailCollapseScrollTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val stops = (1..10).map { BusStop(stopId = "s$it", name = "第${it}站", order = it) }

    private fun show() {
        val line = BusLineDirection(
            lineId = "mg:0:莆田市:153路:1",
            name = "153路",
            startStop = "莆田汽车站",
            endStop = "枫亭汽车站",
            firstTime = "06:20",
            lastTime = "18:30"
        )
        // 一辆快到目标站的车：order == 选中站、ETA 落在进站区间（显示口径「即将进站」）
        val bus = LiveBus(
            busId = "bus-1",
            plateOrFleetNo = "",
            order = 5,
            etaSeconds = 30,
            distanceToTargetMeters = 323,
            speedKmh = 8.0,
        )
        composeTestRule.setContent {
            TrackrTheme {
                LineDetailScreen(
                    state = LineDetailUiState(
                        lineNameHint = "153路",
                        isLoading = false,
                        static = LineStatic(line = line, reverseDirection = null, stops = stops),
                        selectedStop = stops[4],
                        live = LineLive(buses = listOf(bus)),
                        railMode = RailMode.Horizontal,
                        isFavorite = false,
                    ),
                    onEvent = {}
                )
            }
        }
    }

    @Test
    fun collapseThenScroll_doesNotCrash() {
        show()

        val scrollTarget = composeTestRule.onNodeWithText("莆田汽车站 → 枫亭汽车站")

        // 上滑多次收起顶栏（横排内容是整页 verticalScroll）
        repeat(4) {
            composeTestRule.waitForIdle()
            scrollTarget.performTouchInput { swipeUp() }
        }
        composeTestRule.waitForIdle()
        assertTrue(composeTestRule.onAllNodesWithText("153路").fetchSemanticsNodes().isNotEmpty())

        // 收缩态继续上下滚动（按钮底板 / band 材质出现、复位的窗口）
        repeat(3) {
            scrollTarget.performTouchInput { swipeDown() }
            composeTestRule.waitForIdle()
            scrollTarget.performTouchInput { swipeUp() }
            composeTestRule.waitForIdle()
        }

        // 收起后能再展开：反复下拉回到展开态，全程无异常
        repeat(3) {
            scrollTarget.performTouchInput { swipeDown() }
            composeTestRule.waitForIdle()
        }
        composeTestRule.waitForIdle()
        assertTrue(composeTestRule.onAllNodesWithText("第5站").fetchSemanticsNodes().isNotEmpty())
    }
}
