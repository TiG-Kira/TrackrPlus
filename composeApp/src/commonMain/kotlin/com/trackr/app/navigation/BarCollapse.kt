package com.trackr.app.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * 底栏滚动收窄几何与动画口径 —— 与 Kiba（AM++ 同源）的
 * `BarCollapsePolicy` / `BarCollapseSprings` 数值口径逐条一致：
 *
 * 进度 0 = 装着全部页签的展开胶囊；1 = 收窄成左端单格玻璃方（当前页图标），
 * 底边始终钉在展开底栏的底边。全部几何都是两端测量值的线性插值，
 * progress=0 精确还原展开态；弹簧过冲直接进几何（几何故意不钳，过冲可见）。
 */
object BarCollapsePolicy {
    /** 收窄态单格控件边长（与 Kiba 收窄胶囊同口径：48dp）。 */
    const val CONTROL_DP = 48f

    /** 控件之间的间距。 */
    const val GAP_DP = 8

    /** 弹簧输出的带符号钳制（行程占比）：只切极端，弹簧形状两侧不变。 */
    const val SPRING_OVERSHOOT_LIMIT = 0.09f

    fun progress(value: Float): Float = if (!value.isFinite()) 0f else value.coerceIn(0f, 1f)

    fun lerp(from: Float, to: Float, p: Float): Float =
        if (!from.isFinite() || !to.isFinite() || !p.isFinite()) {
            if (from.isFinite()) from else 0f
        } else {
            from + (to - from) * p
        }

    fun sprungFraction(value: Float, limit: Float = SPRING_OVERSHOOT_LIMIT): Float =
        if (!value.isFinite()) 0f else value.coerceIn(-limit, 1f + limit)

    fun sprungFraction(
        value: Float,
        collapseScale: Float,
        expandScale: Float,
        limit: Float = SPRING_OVERSHOOT_LIMIT,
    ): Float {
        val clamped = sprungFraction(value, limit)
        val base = progress(clamped)
        val excess = clamped - base
        if (excess == 0f) return base
        val raw = if (excess > 0f) collapseScale else expandScale
        val scale = if (raw.isFinite() && raw >= 0f) raw else 1f
        return base + excess * scale
    }

    fun reboundOffset(
        travelPx: Float,
        p: Float,
        collapseScale: Float = 1f,
        expandScale: Float = 1f,
        maxExpandReboundPx: Float = Float.POSITIVE_INFINITY,
    ): Float {
        if (!travelPx.isFinite() || !p.isFinite()) return 0f
        val fraction = sprungFraction(p, collapseScale, expandScale)
        val excess = fraction - progress(fraction)
        if (excess == 0f) return 0f
        val offset = travelPx * excess
        if (offset <= 0f || !maxExpandReboundPx.isFinite()) return offset
        return offset.coerceAtMost(maxExpandReboundPx.coerceAtLeast(0f))
    }

    /** 胶囊行进宽度：起点边锚定在行上，只有终点边移动。 */
    fun capsuleWidth(
        expandedWidth: Float,
        collapsedWidth: Float,
        p: Float,
        collapseReboundScale: Float = 1f,
        expandReboundScale: Float = 1f,
        maxExpandReboundPx: Float = Float.POSITIVE_INFINITY,
    ): Float {
        val resting = lerp(expandedWidth, collapsedWidth, progress(p)).coerceAtLeast(0f)
        if (!expandedWidth.isFinite() || !collapsedWidth.isFinite()) return resting
        val rebound = reboundOffset(
            travelPx = collapsedWidth - expandedWidth,
            p = p,
            collapseScale = collapseReboundScale,
            expandScale = expandReboundScale,
            maxExpandReboundPx = maxExpandReboundPx,
        )
        return (resting + rebound).coerceAtLeast(0f)
    }

    fun capsuleHeight(expandedHeight: Float, collapsedHeight: Float, p: Float): Float =
        lerp(expandedHeight, collapsedHeight, sprungFraction(p)).coerceAtLeast(0f)

    /** 收窄控件下沉多少，让它的底边落在展开底栏的底边上。 */
    fun collapseDrop(expandedBoxHeightPx: Float, collapsedControlHeightPx: Float, p: Float): Float {
        if (!expandedBoxHeightPx.isFinite() || !collapsedControlHeightPx.isFinite()) return 0f
        val span = ((expandedBoxHeightPx - collapsedControlHeightPx) / 2f).coerceAtLeast(0f)
        return span * progress(p)
    }

    fun expandedContentAlpha(p: Float): Float = 1f - smoothStep(progress(p), 0.43f, 0.72f)

    fun compactContentAlpha(p: Float): Float = smoothStep(progress(p), 0.52f, 0.82f)

    fun searchAlpha(p: Float): Float = smoothStep(progress(p), 0.60f, 0.85f)

    fun searchWidth(
        expandedCellWidth: Float,
        collapsedWidth: Float,
        expandedRowWidth: Float,
        p: Float,
        collapseReboundScale: Float = 1f,
        expandReboundScale: Float = 1f,
        maxExpandReboundPx: Float = Float.POSITIVE_INFINITY,
    ): Float {
        val resting = lerp(expandedCellWidth, collapsedWidth, progress(p)).coerceAtLeast(0f)
        if (!expandedCellWidth.isFinite() || !collapsedWidth.isFinite()) return resting
        val rebound = reboundOffset(
            travelPx = collapsedWidth - expandedRowWidth,
            p = p,
            collapseScale = collapseReboundScale,
            expandScale = expandReboundScale,
            maxExpandReboundPx = maxExpandReboundPx,
        )
        return (resting + rebound).coerceAtLeast(0f)
    }

    fun searchInteractive(p: Float): Boolean = searchAlpha(p) > 0.5f

    fun compactInteractive(p: Float): Boolean = !expandedInteractive(p)

    fun expandedInteractive(p: Float): Boolean = expandedContentAlpha(p) > 0.5f

    private fun smoothStep(value: Float, start: Float, end: Float): Float {
        if (end <= start) return if (value >= end) 1f else 0f
        val t = ((value - start) / (end - start)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}

/**
 * 每个方向一条完整弹簧：收窄松一点、弹得明显；展开收着点。
 * 调用方在计算 target 的那一帧按方向挑弹簧（`Animatable.animateTo` 只在动画启动时采纳 spec）。
 */
object BarCollapseSprings {
    const val CollapseBounce = 0.30f

    const val ExpandBounce = 0.245f

    const val Stiffness = 250f

    fun dampingRatio(bounce: Float): Float = (1f - bounce).coerceIn(0.05f, 1f)

    val CollapseOvershoot: Float = run {
        val z = dampingRatio(CollapseBounce).toDouble()
        exp(-PI * z / sqrt(1.0 - z * z)).toFloat()
    }

    val ExpandOvershoot: Float = run {
        val z = dampingRatio(ExpandBounce).toDouble()
        exp(-PI * z / sqrt(1.0 - z * z)).toFloat()
    }

    val CollapseSpec: SpringSpec<Float> = spring(
        dampingRatio = dampingRatio(CollapseBounce),
        stiffness = Stiffness,
        visibilityThreshold = 0.001f,
    )

    val ExpandSpec: SpringSpec<Float> = spring(
        dampingRatio = dampingRatio(ExpandBounce),
        stiffness = Stiffness,
        visibilityThreshold = 0.001f,
    )
}

/**
 * 收窄动画状态机：滚动累计跨过阈值收窄 / 反向跨过阈值展开；点击左端单格胶囊展开。
 * 三条通道（胶囊几何、横向/纵向让位）共享一次动画请求，错峰 50ms。
 */
class BarCollapseState(private val scope: CoroutineScope) {
    private val barAnim = Animatable(0f)
    private val miniHorizontalAnim = Animatable(0f)
    private val miniVerticalAnim = Animatable(0f)
    private var motionJob: Job? = null
    private var targetCollapsed = false

    var isRunning by mutableStateOf(false)
        private set

    /** 胶囊几何进度（含弹簧过冲，消费方自己决定钳不钳）。 */
    val progress: Float get() = barAnim.value

    val miniHorizontal: Float get() = miniHorizontalAnim.value

    val miniVertical: Float get() = miniVerticalAnim.value

    val isCollapsed: Boolean get() = targetCollapsed

    fun request(collapsed: Boolean) {
        if (targetCollapsed == collapsed) return
        val target = if (collapsed) 1f else 0f
        val shortReversal = isRunning && abs(target - BarCollapsePolicy.progress(miniVerticalAnim.value)) <= 0.35f
        val barVelocity = barAnim.velocity
        val horizontalVelocity = miniHorizontalAnim.velocity
        val verticalVelocity = miniVerticalAnim.velocity
        motionJob?.cancel()
        targetCollapsed = collapsed
        isRunning = true
        val spec = if (collapsed) BarCollapseSprings.CollapseSpec else BarCollapseSprings.ExpandSpec
        val horizontalSpec = if (shortReversal) MiniSettleSpec else MiniHorizontalSpec
        val verticalSpec = when {
            shortReversal -> MiniSettleSpec
            collapsed -> MiniSinkSpec
            else -> MiniLiftSpec
        }
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                coroutineScope {
                    launch {
                        if (!collapsed && !shortReversal) delay(MiniStaggerMs)
                        miniHorizontalAnim.animateTo(target, horizontalSpec, initialVelocity = horizontalVelocity) {}
                    }
                    launch {
                        if (collapsed && !shortReversal) delay(MiniStaggerMs)
                        miniVerticalAnim.animateTo(target, verticalSpec, initialVelocity = verticalVelocity) {}
                    }
                    barAnim.animateTo(target, spec, initialVelocity = barVelocity) {}
                }
            } finally {
                isRunning = false
            }
        }
        motionJob = job
        job.start()
    }

    fun expand() = request(false)

    private companion object {
        const val MiniStaggerMs = 50L
        private const val MiniSinkDamping = 0.76f

        val MiniHorizontalSpec = spring(0.72f, 304.6f, 0.001f)

        val MiniSinkSpec = spring(MiniSinkDamping, 223.8f, 0.001f)

        val MiniLiftSpec = spring(0.72f, 438.6f, 0.001f)

        val MiniSettleSpec = spring(1f, 438.6f, 0.001f)
    }
}

/** 一帧的三控件几何（像素）：底边恒钉在展开底栏的底边（top = 行高 - 当前高）。 */
data class CollapseGeometry(
    val capsuleWidth: Float,
    val controlHeight: Float,
    val top: Float,
    val searchWidth: Float,
)

/**
 * 收窄态的行内几何：页签格宽口径与 GlassNavigationBar 一致（左右各 8dp inset）；
 * 左端单格胶囊宽从整行收成 48dp 方形，行内先垂直居中、再随进度下沉。
 */
fun collapseGeometry(
    p: Float,
    rowWidthPx: Float,
    navFullHeightPx: Float,
    controlPx: Float,
    gapPx: Float,
    tabsCount: Int,
): CollapseGeometry {
    val densityPx = if (BarCollapsePolicy.GAP_DP == 0) 1f else gapPx / BarCollapsePolicy.GAP_DP
    val h = BarCollapsePolicy.capsuleHeight(navFullHeightPx, controlPx, p)
    val capW = BarCollapsePolicy.capsuleWidth(rowWidthPx, controlPx, p, 1f, 1f, gapPx)
    val cellWidth = ((rowWidthPx - 8f * densityPx) / tabsCount.coerceAtLeast(1)).coerceAtLeast(0f)
    val searchW = BarCollapsePolicy.searchWidth(cellWidth, controlPx, rowWidthPx, p, 1f, 1f, gapPx)
    return CollapseGeometry(
        capsuleWidth = capW,
        controlHeight = h,
        top = (navFullHeightPx - h) / 2f +
            BarCollapsePolicy.collapseDrop(navFullHeightPx, controlPx, p),
        searchWidth = searchW,
    )
}
