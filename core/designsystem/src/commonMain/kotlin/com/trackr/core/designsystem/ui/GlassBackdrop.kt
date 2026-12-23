package com.trackr.core.designsystem.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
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
 * - 用显式版本号暴露状态：put/remove 更新它即可让底栏/圆钮重组。
 *   这样即使某页层被移除，消费者也会立即重算并回落到有效层，不会持续采样失效层。
 * - **内容子树过滤**：`Scaffold` 的内容层本身就包着它的 content。content 里若再放
 *   采样页级层的玻璃控件（以后加的 FAB、页内玻璃卡片等），采样到含自己的层仍会成环。
 *   因此 `Scaffold` 给 content 提供 [forDescendants] 视图：把本层（以及所有祖先内容层）
 *   从候选里排除，找不到可采样的外层就回落 null（走 miuix 的实色 fallback）。
 *   顶栏 / 底栏槽在内容层之外，不经过这个过滤。
 */
@Stable
class PageGlassBackdropState private constructor(
    private val root: PageGlassBackdropState?,
    private val excludedOwners: Set<Any>,
) {
    constructor() : this(null, emptySet())

    private data class Entry(
        val owner: Any,
        val backdrop: Backdrop,
        /** 当前页是否允许底栏 scrim 做渐进纹理模糊（全屏原生地图页须关闭）。 */
        val allowScrimTextureBlur: Boolean = true,
        /** 根 Scaffold 注册的整树兜底层：只作无页面层时的兜底，不参与常规页面采样竞争。 */
        val isRoot: Boolean = false,
    )

    /** 所有视图共享同一份根注册表（视图本身不持有层）。 */
    private val shared: PageGlassBackdropState get() = root ?: this

    /** 按注册顺序排列，最后一项即最新注册的层；只在根实例上非空。 */
    private val layers = mutableListOf<Entry>()

    /**
     * 每次 put/remove 自增。读取它（而不是只读最后一层的 Backdrop）才能保证过滤视图
     * 在「被移除的不是最后一项」时也收到失效通知，不会继续采样已经 dispose 的层。
     */
    private val version = mutableIntStateOf(0)

    /** 当前注册的页面层数（不含根整树兜底层）。>1 表示导航转场期间新旧页并存。 */
    private val activePageLayerCount: Int
        get() {
            val state = shared
            state.version.intValue
            return state.layers.count { !it.isRoot }
        }

    /**
     * 选出当前应采样的注册项；读取 version 订阅所有增删（过滤视图候选可能不是最后一层）。
     *
     * 优先取「最后注册的页面层」，根 Scaffold 的整树兜底层只在没有任何页面层时才启用：
     * 返回转场期间根层若因图形资源重建被重新 put 而排到末尾，直接取 layers.last() 会
     * 突然改采整树层（坐标基准与页面层不同），造成底栏模糊错位。
     */
    private fun pickEntry(): Entry? {
        val state = shared
        state.version.intValue
        if (state.layers.isEmpty()) return null
        for (index in state.layers.indices.reversed()) {
            val entry = state.layers[index]
            if (!entry.isRoot && entry.owner !in excludedOwners) return entry
        }
        for (index in state.layers.indices.reversed()) {
            val entry = state.layers[index]
            if (entry.isRoot && entry.owner !in excludedOwners) return entry
        }
        return null
    }

    /** 当前应采样的页级取景层；无可采样的存活层时为 null（消费者回落无采样分支）。 */
    val current: Backdrop? get() = pickEntry()?.backdrop

    /**
     * 专供**跨子树玻璃消费者**（顶栏以外的底栏胶囊 / 圆钮 / 收窄单格 / 页内 GlassBar /
     * GlassCircleIconButton / TransitCodeFab）的安全取景层，返回 null 即走 miuix 实色 fallback、
     * 零采样、零 `projectBackwards` 投影。
     *
     * 为什么不能直接用 [current]：miuix rc06 的 `LayerBackdrop.shouldSkipSampling` 只靠 Compose
     * 节点树的 `isCapturedByAncestor` 挡自采样，而本项目把取景层经全局注册表 / CompositionLocal
     * 跨子树交给玻璃控件，绕开了那层树关系判定。一旦采样到「含消费者自身的整树根层」或「转场
     * 多页并存时带水平滑动位移的退场页」，hwui `RenderNode::prepareTreeImpl` 投影递归会在
     * HyperOS 实机以 RenderThread 栈溢出（SIGSEGV）闪退——这与渐进模糊开关无关，因此无模糊
     * 版本同样复现。仅在「单页稳定态且栈顶是非 root 页面层」时交付采样源，从结构上杜绝该环。
     */
    val safeGlassBackdrop: Backdrop?
        get() = pickEntry()?.takeIf { !it.isRoot && activePageLayerCount == 1 }?.backdrop

    /**
     * 专供根底栏 scrim 的渐进纹理模糊使用，返回 null 即回落纯四段渐隐：
     * - 当前页禁止纹理模糊（全屏原生地图页，原生 View 坐标与屏幕不一致、采样会糊成发白
     *   雾带且与底栏对不齐）；
     * - 导航转场期间新旧页并存（>1 个页面层）：退场页带水平滑动位移，采样它会让底栏
     *   模糊与页面错位；统一在转场期只保留渐隐，待单页稳定后再恢复纹理模糊。
     *
     * 按「当前存活的最新页面层」判定而非回退到更早允许模糊的层——转场期间路线页层仍在
     * 栈顶时必须保持禁用，避免残留地图层继续被底栏采样错位。
     */
    val scrimBackdrop: Backdrop?
        get() = pickEntry()?.takeIf {
            !it.isRoot && it.allowScrimTextureBlur && activePageLayerCount == 1
        }?.backdrop

    fun put(
        owner: Any,
        backdrop: Backdrop,
        allowScrimTextureBlur: Boolean = true,
        isRoot: Boolean = false,
    ) {
        val state = shared
        // 同一 owner 先移除旧项：backdrop 因图形资源重建而换新时，确保登记的是最新对象，
        // 同时把它移到注册顺序末尾（最新页）。
        state.layers.removeAll { it.owner === owner }
        state.layers.add(Entry(owner, backdrop, allowScrimTextureBlur, isRoot))
        state.version.intValue++
    }

    fun remove(owner: Any) {
        val state = shared
        if (state.layers.removeAll { it.owner === owner }) {
            state.version.intValue++
        }
    }

    /**
     * 给本层 Scaffold 的 content 子树使用的视图：不再把 [owner]（以及本视图已经排除的
     * 所有祖先内容层）当作候选取景源。登记仍然写回同一份根注册表，根底栏仍可取到最新层。
     */
    fun forDescendants(owner: Any): PageGlassBackdropState =
        PageGlassBackdropState(root = shared, excludedOwners = excludedOwners + owner)
}

val LocalPageGlassBackdropState = staticCompositionLocalOf<PageGlassBackdropState?> { null }
