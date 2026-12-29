package com.trackr.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.IconCompat
import com.trackr.core.data.repository.SettingsRepository
import com.trackr.core.domain.arrival.ArrivalRules
import com.trackr.core.domain.arrival.ArrivalState
import com.trackr.core.domain.arrival.ArrivalText
import com.trackr.core.domain.math.RouteProjectionMath
import com.trackr.core.model.BoardChoice
import com.trackr.core.model.LegPhase
import com.trackr.core.model.TrackingSession
import com.trackr.core.model.TrackingSessionState
import com.trackr.core.model.TransitCodeProvider
import com.trackr.core.model.WatchedLine
import com.trackr.core.model.withRouteNumberSuffix
import com.trackr.core.navigation.deeplink.DeepLinkUris
import com.trackr.util.TransitCodeHelper
import com.trackr.service.vendor.LiveUpdatePromotion
import com.trackr.service.vendor.OppoFluidCloudAdapter
import com.trackr.service.vendor.XiaomiFocusAdapter

/**
 * 负责构建常驻实时公交进度通知，深度适配 Android 16 / Core-KTX 1.19.0 的 NotificationCompat.ProgressStyle 实时活动
 *
 * 由 Koin 提供单例（原来的 object `LiveProgressNotificationHelper` 已删，只有文件名还沿用旧名）。
 *
 * @param liveNotificationSetting 读「实时通知」设置开关（Koin 里接仓库）
 * @param nextLegLineNameOf 第 N 程之后那一程的线路名（Koin 里接 `TrackingRepository` 的会话）
 * @param showOnLockScreenSetting 读「锁屏显示」开关（D3）；读不到按开
 * @param transitCodeProviderSetting 读「乘车码」默认平台（一起等通知的「乘车码」按钮用）；读不到按「每次询问」
 */
class LiveProgressNotifier(
    private val liveNotificationSetting: () -> Boolean,
    private val nextLegLineNameOf: (legIndex: Int) -> String?,
    private val showOnLockScreenSetting: () -> Boolean = { true },
    private val transitCodeProviderSetting: () -> TransitCodeProvider = { TransitCodeProvider.ASK_ALWAYS },
    settings: SettingsRepository? = null,
) {
    internal val themes = NotificationThemes(settings)

    /**
     * 一起等时通知要多写的东西（第 15 步）：等车时的几条线（按到站先后）和「上了哪辆？」待选。
     * 单线路、路线传 null。
     */
    data class WatchNotice(
        val lines: List<WatchedLine>,
        val boardChoice: BoardChoice?,
        /** 有待选时点通知打开「上了哪辆？」弹层要带的会话 id */
        val sessionId: String = ""
    ) {
        companion object {
            /** 会话是一起等、或路线处于多线等车阶段时给出，否则 null */
            fun of(session: TrackingSession?): WatchNotice? =
                session?.takeIf { it.watchTarget != null || it.isMultiLineWaiting }
                    ?.let { WatchNotice(it.watchedLines, it.boardChoice, it.sessionId) }
        }
    }

    /**
     * 是否开启常驻实时通知，以可注入 provider 的形式提供，
     * 避免直接耦合全局单例，同时保证读取失败时安全降级。
     * 兜底值见 [readLiveNotificationEnabled]。
     */
    internal var liveNotificationEnabledProvider: () -> Boolean = { readLiveNotificationEnabled() }

    internal fun resetLiveNotificationEnabledProvider() {
        liveNotificationEnabledProvider = { readLiveNotificationEnabled() }
    }

    /**
     * 胶囊展示窗口的时钟（返回毫秒），默认设备启动至今的单调毫秒数。
     * 注入是为了测试能稳定控制 15 秒窗口；真机上用来给「实时站信息」计时。
     */
    internal var capsuleClock: () -> Long = { SystemClock.elapsedRealtime() }

    internal fun resetCapsuleClock() {
        capsuleClock = { SystemClock.elapsedRealtime() }
        capsuleInfoWindows.clear()
    }

    /**
     * 每条通知实时站信息的展示窗口：
     * - [signature] 上次点亮的「站名|阶段」，用来识别新事件（下一站变化 / 即将到站 / 已到站）；
     * - [showUntilMs] 信息展示到期的单调时刻；
     * - [lastShownWasInfo] 最近一次 [shortCriticalTextFor] 返回的是不是信息段，供 ticker 判断是否需要重发以回归正常文案。
     */
    private data class CapsuleInfoWindow(
        val signature: String,
        val showUntilMs: Long,
        /** 点亮时刻：长胶囊文字滚动的起始基准，文字换站时随窗口一起重算 */
        val litAtMs: Long,
        var lastShownWasInfo: Boolean
    )

    /** 按通知身份索引的展示窗口；key 见 [capsuleKeyOf] */
    private val capsuleInfoWindows = mutableMapOf<String, CapsuleInfoWindow>()

    /** 用状态里的稳定字段区分不同线路 / 程 / 阶段 / 锁定车辆的通知，避免多会话串味 */
    private fun capsuleKeyOf(state: TrackingSessionState): String =
        "${state.lineId}|${state.currentLegIndex}|${state.legPhase}|${state.currentBusId ?: state.pinnedBusId ?: ""}"

    /** 测试用：清空所有展示窗口，保证用例之间互不串扰 */
    internal fun resetCapsuleInfoWindows() {
        capsuleInfoWindows.clear()
    }

    /**
     * 服务里的 ticker 用：当前时刻这条通知需不需要重发一次。
     * - 类别翻转（窗口刚点亮 / 刚到期）时返回 true，让 15 秒回归及时落到状态栏；
     * - 信息段里文字超过 7 字符时每 tick 都返回 true，让 [capsuleMarquee] 的短文本窗口
     *   逐帧前移，把完整站名滚出来。短文本仍只在翻转时重发一次，平时不动，避免抖动通知。
     * 只读、不改窗口；窗口的推进只发生在 [shortCriticalTextFor] 真正渲染时。
     */
    internal fun capsuleNeedsRerender(state: TrackingSessionState): Boolean {
        if (!capsuleRotating(state)) return false
        val window = capsuleInfoWindows[capsuleKeyOf(state)] ?: return false
        val shouldBeInfo = capsuleClock() < window.showUntilMs
        if (shouldBeInfo != window.lastShownWasInfo) return true
        // 只有站名本身超过 7 个汉字才滚动：短站名连同「下一站: 」前缀虽略超 7 字符，
        // 但一直是这么显示的，不逐帧重发，避免十几个用例和既有观感一起翻掉
        return shouldBeInfo && state.currentBusNextStopName.length > MAX_SHORT_TEXT_LENGTH
    }

    /**
     * 读取“实时通知”开关；读取失败时返回 [LIVE_NOTIFICATION_ENABLED_FALLBACK]。
     * 常驻通知与 [ArrivalAlertNotifier] 共用此函数，保证两处兜底值一致。
     */
    internal fun readLiveNotificationEnabled(): Boolean =
        runCatching { liveNotificationSetting() }
            .getOrDefault(LIVE_NOTIFICATION_ENABLED_FALLBACK)

    /**
     * 确保常驻低干扰渠道创建
     */
    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = notificationManager.getNotificationChannel(CHANNEL_ID_LIVE_PROGRESS)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID_LIVE_PROGRESS,
                    CHANNEL_NAME_LIVE_PROGRESS,
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "常驻显示当前正在追踪公交的站间进度、剩余站数与预估时间"
                    setShowBadge(false)
                    enableLights(false)
                    enableVibration(false)
                }
                notificationManager.createNotificationChannel(channel)
            }
        }
    }

    /**
     * 计算进度标尺：以「追踪起始站 → 目标候车站」的追踪区间为基准，
     * 保证进度条填充比例与「剩 N 站」文案始终一致
     */
    fun calculateSpanAndMaxProgress(startTrackingOrder: Int, targetOrder: Int): Pair<Int, Int> {
        val hops = (targetOrder - startTrackingOrder).coerceAtLeast(1)
        return hops to (hops * 100)
    }

    /**
     * 按阶段确定进度条区间（起始站序 → 目标站序）：
     * - WAITING_BOARD：选中车辆时它所在的站 → 上车站
     * - ON_BOARD：上车站 → 下车站
     * - SINGLE：追踪起始站 → 目标候车站（原有语义）
     */
    fun progressRangeOf(state: TrackingSessionState): Pair<Int, Int> = when (state.legPhase) {
        LegPhase.WAITING_BOARD -> {
            val board = if (state.boardStopOrder > 0) state.boardStopOrder else state.targetOrder
            state.startTrackingOrder.coerceAtMost(board - 1).coerceAtLeast(1) to board
        }
        LegPhase.ON_BOARD -> {
            val board = if (state.boardStopOrder > 0) state.boardStopOrder else state.startTrackingOrder
            board to state.targetOrder
        }
        LegPhase.SINGLE -> state.startTrackingOrder to state.targetOrder
    }

    /**
     * 计算当前车辆相对于追踪区间的进度 [0, maxProgress]
     * 剩余站数是唯一基准：已完成站间数 = 区间站间数 - (剩余站数 + 未走完的当前站间比例)
     */
    fun calculateCurrentProgress(
        state: TrackingSessionState,
        isArrived: Boolean = ArrivalRules.isSessionArrived(state)
    ): Int {
        val (startOrder, endOrder) = progressRangeOf(state)
        val (hops, maxProgress) = calculateSpanAndMaxProgress(startOrder, endOrder)
        if (isArrived) return maxProgress
        if (state.currentBusOrder <= 0 || state.stopsRemaining < 0) return 0

        // 用 Double 计算，避免 1 - 0.6f 之类的浮点误差把 260 截断成 259
        val segmentFraction = state.currentBusProgress.coerceIn(0f, 1f).toDouble()
        val remainingHops = state.stopsRemaining + (1.0 - segmentFraction)
        val completedHops = (hops - remainingHops).coerceIn(0.0, hops.toDouble())
        return (completedHops / hops * maxProgress).toInt().coerceIn(0, maxProgress)
    }

    /**
     * 构建站点标点：系统最多渲染 4 个，且首尾位置的标点会被丢弃，
     * 因此只在区间内部均匀取点，站距过密时抽稀
     */
    private fun buildStationPoints(
        theme: NotificationTheme,
        span: Int,
        currentProgress: Int
    ): List<NotificationCompat.ProgressStyle.Point> {
        val maxPoints = 4
        if (span <= 1) return emptyList()
        val innerHops = (1 until span).toList()
        val step = ((innerHops.size + maxPoints - 1) / maxPoints).coerceAtLeast(1)
        return innerHops
            .filterIndexed { index, _ -> index % step == 0 }
            .take(maxPoints)
            .map { hopIndex ->
                val pointPos = hopIndex * 100
                val pointColor = if (pointPos <= currentProgress) theme.progress else theme.upcoming
                NotificationCompat.ProgressStyle.Point(pointPos).setColor(pointColor)
            }
    }

    /**
     * 构建适合前台服务与常驻通知栏的 NotificationCompat 实例
     */
    fun buildNotification(
        context: Context,
        state: TrackingSessionState,
        nextLineName: String? = nextLegLineNameOf(state.currentLegIndex),
        watch: WatchNotice? = null,
        sessionId: String = "",
        allowPromotion: Boolean = true,
        /** 一起等里这条通知属于哪条线（按钮广播带出去，点「结束」只去掉这条线） */
        watchLineId: String = "",
        /** 自动判上车暂停的说明（issue #49），有就顶替副标题；null = 正常 */
        boardingNotice: String? = null
    ): Notification {
        ensureNotificationChannel(context)
        val theme = themes.current(context)

        val (startOrder, endOrder) = progressRangeOf(state)
        val (span, maxProgress) = calculateSpanAndMaxProgress(startOrder, endOrder)
        val isArrived = isArrivedState(state)
        val currentProgress = calculateCurrentProgress(state, isArrived)

        // 3. 单段进度条：填充/未填充由 styledByProgress 统一着色，避免双段叠加导致填充比例失真
        val segments = listOf(
            NotificationCompat.ProgressStyle.Segment(maxProgress).setColor(theme.progress)
        )

        // 4. 站点标点：仅取区间内部站点，且受系统 4 个标点上限约束
        val points = buildStationPoints(theme, span, currentProgress)

        val progressStyle = NotificationCompat.ProgressStyle()
            .setStyledByProgress(true)
            .setProgress(currentProgress)
            .setProgressSegments(segments)
            .setProgressPoints(points)
            .setProgressTrackerIcon(
                IconCompat.createWithResource(context, theme.icon)
            )

        // 5~6. 胶囊短文本与标题 / 正文 / 展开文本（按阶段）
        val texts = if (watch != null) buildWatchTexts(state, watch) else buildTexts(state, nextLineName)
        val isLiveEnabled = liveNotificationEnabledProvider()

        // 胶囊左侧「长图标」：实时站信息段把阶段词画成 Bitmap 塞进 smallIcon，
        // 和右侧纯站名组成「左阶段 / 右站名」的两侧文字。窗口外回退默认 App 图标。
        // 必须在 buildTexts 之后读：shortCriticalTextFor 会推进窗口，这里只读结果。
        val phaseWord = capsulePhaseWord(state)
        // smallIcon 是否带阶段词：镜像展开态与图标严格共用这一个判定，避免两者时序错位。
        val phaseWordAttached = isLiveEnabled && allowPromotion && phaseWord != null
        val smallIcon = if (phaseWordAttached) {
            phaseIconPainter(context, theme.icon, phaseWord)
        } else {
            IconCompat.createWithResource(context, theme.icon)
        }

        // 顺从 smallIcon：图标带上阶段词的这段（15s 实时信息窗口 / 目标站段），展开态大通知
        // 同步镜像胶囊——大标题临时换成药丸右侧的**完整**内容（长站名显示全名、不滚动，
        // 展开态一行足够长），原大标题退居正文第一行；末尾的实时站点行已在「大标题 + smallIcon」
        // 表达过，裁掉避免重复。smallIcon 恢复纯图标时（phaseWord=null），正文一并恢复原样。
        val displayTitle = if (phaseWordAttached) capsuleRightTextFull(state) else texts.title
        val displayContent = if (phaseWordAttached) {
            listOf(texts.title, stripCurrentStopLine(texts.content, state))
                .filter { it.isNotBlank() }
                .joinToString("\n")
        } else {
            texts.content
        }
        // 7. 通知点击与 Action Intent：一起等有「上了哪辆？」待选时点通知直接打开那个弹层，否则只拉起 App
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            requestCodeOf(CONTENT_REQUEST_CODE, sessionId, watchLineId),
            contentIntent(context, watch),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID_LIVE_PROGRESS)
            .setSmallIcon(smallIcon)
            // 给系统一个明确的强调色，别让它自己挑（issue #31：不指定时锁屏卡片会出现浅底浅字，
            // 几乎看不见）。染色通知拿它当背景、非染色通知拿它当图标/强调色，使用对比度校正后的主题色。
            .setColor(theme.accent)
            .setContentTitle(displayTitle)
            .setContentText(displayContent)
            .setSubText(boardingNotice ?: texts.subText)
            .setStyle(progressStyle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(maxProgress, currentProgress, false)
            .setContentIntent(contentPendingIntent)

        // D3：默认锁屏显示全部内容；已关闭锁屏开关只显示「追客 · 追踪中」（系统设成隐藏敏感内容时生效）
        if (runCatching { showOnLockScreenSetting() }.getOrDefault(true)) {
            builder.setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        } else {
            builder.setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(buildLockScreenPublicVersion(context, theme))
        }

        // 按钮（最多 3 个）：等车 = 我已上车 / 提前N站提醒 / 结束；乘车 = 跳到下一程（非最后一程）/ 结束
        // 一起等：等车 = 我上车了 / 乘车码 / 结束；乘车 = 乘车码 / 结束
        val actions = if (watch != null) watchNotificationActions(state) else notificationActions(state, nextLineName)
        actions.forEach { action ->
            val intent = if (action.opensTransitCode) {
                transitCodePendingIntent(context, action.requestCode)
            } else {
                receiverPendingIntent(context, action.intentAction, action.requestCode, sessionId, watchLineId)
            }
            builder.addAction(0, action.label, intent)
        }

        if (isLiveEnabled && allowPromotion) {
            builder.setRequestPromotedOngoing(true)
            builder.setShortCriticalText(texts.shortCriticalText)
            if (XiaomiFocusAdapter.isXiaomiRom()) {
                XiaomiFocusAdapter.attachFocusParams(builder, state, nextLineName)
            }
        }

        val notification = if (isLiveEnabled && allowPromotion) buildPromotable(builder) else builder.build()
        if (isLiveEnabled && allowPromotion && LiveUpdatePromotion.isPromotionSupported()) {
            logPromotionState(context, notification)
        }
        return notification
    }

    /**
     * 染色和上岛的关系，平台代码和官方文档说法正好相反（issue #27）：
     * - AOSP `Notification.hasPromotableCharacteristics()` 要求 `isColorizedRequested()`，
     *   不染色在 Pixel / 原生 Android 16 上永远 promotable=false；
     * - developer.android.com 的 Live Updates 细则却写「不能 setColorized(true)」。
     * 谁对由设备说了算：先按文档不染色，设备仍判定不可上岛再染一次，用设备认可的那个；
     * 两次都不认就保持不染色。系统低于 Android 16 没有这套判定，直接不染色。
     * 只能在真机验证，Robolectric 4.14 暂无 SDK 36 运行时。
     *
     * 染色版必须带明确的强调色：染色通知的前景/背景由系统按 `notification.color` 推算，
     * 不给颜色它就得自己挑一对，锁屏卡片会挑出浅底浅字（issue #31）。
     */
    private fun buildPromotable(builder: NotificationCompat.Builder): Notification {
        if (!LiveUpdatePromotion.isPromotionSupported()) return builder.build()
        val plain = builder.build()
        if (isPromotable(plain)) return plain
        val colorized = builder.setColorized(true).build()
        return if (isPromotable(colorized)) colorized else plain
    }

    private fun isPromotable(notification: Notification): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA &&
            notification.hasPromotableCharacteristics()

    /** 锁屏开关关掉时锁屏上看到的版本：不带线路、站名和按钮，但点了要能打开 App（不然锁屏上这条是死链） */
    private fun buildLockScreenPublicVersion(context: Context, theme: NotificationTheme): Notification =
        NotificationCompat.Builder(context, CHANNEL_ID_LIVE_PROGRESS)
            .setSmallIcon(theme.icon)
            .setColor(theme.accent)
            .setContentTitle(LOCK_SCREEN_PUBLIC_TITLE)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    CONTENT_REQUEST_CODE,
                    contentIntent(context, watch = null),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()

    /**
     * LiveUpdate 通知的 UI 层线路显示名：纯数字/字母数字路号补「路」字。
     * 只用于最终渲染的文本，会话 / 数据层仍保留上游原始线路名（匹配上游要用原值）。
     */
    private fun displayLineName(name: String): String = name.trim().withRouteNumberSuffix()

    /** 通知上的文字 */
    data class NotificationTexts(
        val title: String,
        val content: String,
        val subText: String,
        val shortCriticalText: String
    )

    /**
     * 通知按钮。
     * @param opensTransitCode true = 点了打开乘车码（打开 App 的乘车码入口，和桌面快捷方式同一个），不发广播
     */
    data class NotificationAction(
        val label: String,
        val intentAction: String,
        val requestCode: Int,
        val opensTransitCode: Boolean = false
    )

    internal fun isArrivedState(state: TrackingSessionState): Boolean =
        ArrivalRules.isSessionArrived(state)

    /**
     * 显示口径的「已进站」：到目标站这一格且车辆**事实停靠**。
     * 区别于宽松的 [isArrivedState]（ETA 落在进站区间就算到站，用于提醒与进度条满格）：
     * 显示上必须把「即将进站」（进站区域但未停靠）和「已进站」分开，否则会提前报已到站。
     */
    internal fun isFactuallyArrived(state: TrackingSessionState): Boolean =
        state.stopsRemaining == 0 && state.isBusArrivedAtStop

    /** 是否乘车态：分组追踪的乘车阶段 / 锁定单车的单线路追踪（与 [capsuleRotating] 的 riding 一致）。 */
    private fun isRiding(state: TrackingSessionState): Boolean =
        state.legPhase == LegPhase.ON_BOARD ||
            (state.legPhase == LegPhase.SINGLE && state.isPinnedBus)

    /**
     * 是否乘车追踪的「到达段」（剩 0 站）：包含即将进站与已进站，胶囊左侧 icon 内嵌到达阶段词
     * （路线追踪写「目的站」，站点追踪 / 线路页追踪写「目标站」，见 [TrackingSessionState.isRouteTracking]）。
     * 等车段（WAITING_BOARD）和非锁车的单线路候车追踪不算——用户口径：等车不显示阶段词。
     */
    private fun isAtTargetStop(state: TrackingSessionState): Boolean =
        state.stopsRemaining == 0 && isRiding(state)

    private fun isLastLeg(state: TrackingSessionState): Boolean =
        state.currentLegIndex >= state.totalLegs - 1

    private fun etaMinutesText(etaSeconds: Int): String? =
        ArrivalText.minutesOf(etaSeconds)?.let { "约 $it 分钟" }

    /**
     * 车辆相对实时下一站（[TrackingSessionState.currentBusNextStopName]）的阶段短词。
     * - [TrackingSessionState.NEXT_STOP_ON_WAY] 在途 → 下一站
     * - [TrackingSessionState.NEXT_STOP_IMMINENT] 逼近未停靠 → 即将到达
     * - [TrackingSessionState.NEXT_STOP_STOPPED] 已停靠 → 本站
     */
    private fun nextStopPhaseWord(phase: Int): String = when (phase) {
        TrackingSessionState.NEXT_STOP_STOPPED -> "本站"
        TrackingSessionState.NEXT_STOP_IMMINENT -> "即将到达"
        else -> "下一站"
    }

    /**
     * 状态栏胶囊左侧「长图标」：在 [baseIcon] 的 ic_stat_trackr 右侧接上阶段词，一起画成 Bitmap
     * 塞进 smallIcon。图标位本身就显示「图标 + 下一站/即将到达/本站」，右侧文字位只剩纯站名。
     *
     * 原生 Android 16 胶囊（promoted ongoing）和小米焦点通知都把 smallIcon 当作左侧图标位，
     * 右侧文字位只有 [shortCriticalTextFor] 一个字符串。参考超级岛歌词的做法：把图标和文字画成
     * 一张位图当图标，于是「阶段」天然落在左侧、站名落在右侧，两侧文字不再挤在同一个字符串里。
     *
     * 超时后 [capsulePhaseWord] 返回 null，smallIcon 回退为纯 [baseIcon]（不带阶段词），
     * 即「剩 x 站」时左侧只有原本的 ic_stat_trackr。
     *
     * 白色实心字 + 系统 tint：smallIcon 是单色图标，系统按 alpha 染色，画白色即可随主题反色。
     * 字号按字数自适应，2~4 个汉字都撑满图标高度。
     *
     * [phaseIconPainter] 可注入，单元测试用假实现记录传入的文字，无需真 Canvas。
     */
    internal var phaseIconPainter: (Context, Int, String) -> IconCompat =
        { context, iconRes, word -> paintPhaseIcon(context, iconRes, word) }

    internal fun resetPhaseIconPainter() {
        phaseIconPainter = { context, iconRes, word -> paintPhaseIcon(context, iconRes, word) }
    }

    /**
     * 左侧阶段词在图标位 bitmap 里的字号。
     *
     * 系统把 200px 高的 bitmap 等比缩放到状态栏图标高度后，文字视觉大小 = textSize / 200 × 图标高度。
     * 右侧站名由系统按状态栏正文字号直接渲染，因此 textSize 须占到 bitmap 高度的约 0.55~0.66，两侧才接近；
     * 此前 3 字仅 80f（占 0.4）导致「下一站」明显小于右侧站名。
     */
    internal fun phaseIconTextSize(wordLength: Int): Float = when (wordLength) {
        2 -> 132f   // 本站
        3 -> 116f   // 下一站
        else -> 96f // 即将到达（4 字，略收避免过宽）
    }

    /** 真实绘制：ic_stat_trackr + 阶段词 → 白色 Bitmap → IconCompat */
    private fun paintPhaseIcon(context: Context, iconRes: Int, word: String): IconCompat {
        val iconSize = 200
        val gap = 24
        val paint = Paint().apply {
            color = Color.WHITE
            isAntiAlias = true
            isFakeBoldText = true
            textAlign = Paint.Align.LEFT
            textSize = phaseIconTextSize(word.length)
        }
        val textWidth = paint.measureText(word)
        val width = (iconSize + gap + textWidth + 24f).toInt()
        val height = iconSize
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        // 左侧：原 ic_stat_trackr（白色 vector，系统按 alpha 染色）
        ResourcesCompat.getDrawable(context.resources, iconRes, context.theme)?.let { drawable ->
            drawable.setBounds(0, 0, iconSize, iconSize)
            drawable.draw(canvas)
        }
        // 右侧：阶段词，垂直居中
        canvas.drawText(
            word,
            (iconSize + gap).toFloat(),
            height / 2f - (paint.ascent() + paint.descent()) / 2f,
            paint
        )
        return IconCompat.createWithBitmap(bitmap)
    }

    /**
     * 当前是否处于实时站信息段、且该显示哪个阶段词图标。
     * 窗口外返回 null（调用方回退到默认 App 图标）。只读、不改窗口。
     */
    internal fun capsulePhaseWord(state: TrackingSessionState): String? {
        // 到达段（乘车、剩 0 站）：左侧 icon 固定内嵌阶段词——路线追踪写「目的站」，站点追踪（一起等）
        // 和线路页追踪（追这辆车）仍写「目标站」；不走 15s 实时站窗口。
        // 这是终态提示，站名恒为目标站、无需滚动；等车段 by isAtTargetStop 判定排除。
        if (isAtTargetStop(state)) return if (state.isRouteTracking) "目的站" else "目标站"
        if (!capsuleRotating(state)) return null
        val window = capsuleInfoWindows[capsuleKeyOf(state)] ?: return null
        if (capsuleClock() >= window.showUntilMs) return null
        return nextStopPhaseWord(state.currentBusNextStopPhase)
    }

    /**
     * 实时站的阶段短语：「下一站: 站点2」（胶囊）/「下一站: 站点2 · 320米」（通知正文）。
     *
     * [includeDistance]=true（通知正文）时，「下一站 / 即将到达」阶段在站名后用
     * [RouteProjectionMath.formatDistanceText] 带出到站剩余距离，与站名之间用「 · 」分隔；
     * 数据源没给距离（null / <=0）时只显示站名。「本站」阶段车已停靠、距离为 0 无意义，不带距离。
     * [includeDistance]=false（胶囊）时只显示「阶段词: 站名」，不显示距离。
     *
     * 注意：距离不进入胶囊 signature（见 [shortCriticalTextFor]），每轮轮询的距离刷新不会重新点亮
     * 15 秒窗口；只有站名 / 阶段变化（车辆进出站、过站换下一站）才立即刷新并重算窗口。
     */
    private fun currentStopPhrase(
        state: TrackingSessionState,
        name: String,
        includeDistance: Boolean = true
    ): String {
        val word = nextStopPhaseWord(state.currentBusNextStopPhase)
        // 胶囊不显示距离（只留阶段词+站名）；「本站」车已停靠，距离无意义，也不带
        if (!includeDistance || state.currentBusNextStopPhase == TrackingSessionState.NEXT_STOP_STOPPED) {
            return "$word: $name"
        }
        val distance = RouteProjectionMath.formatDistanceText(state.currentBusNextStopDistanceMeters)
        return if (distance.isEmpty()) "$word: $name" else "$word: $name · $distance"
    }

    /** 胶囊是否可显示实时站信息：已上车且实时下一站还没到下车站、且拿到了实时站名 */
    internal fun capsuleRotating(state: TrackingSessionState): Boolean {
        val riding = state.legPhase == LegPhase.ON_BOARD ||
            (state.legPhase == LegPhase.SINGLE && state.isPinnedBus)
        return riding && state.stopsRemaining > 0 &&
            state.currentBusNextStopName.takeIf { it.isNotBlank() } != null
    }

    /**
     * 窄分隔符：空格 + ASCII 半角标点（英文括号、逗号、句号、连字符、冒号等）。
     * 这些字符视觉宽度远小于汉字，滚动窗口里不该占「7 个可见字」的名额，否则窗口内汉字变少、
     * 胶囊看起来会缩小。全角标点（中文括号等）宽度等同汉字，不算窄分隔符、照常占名额。
     */
    private fun isNarrowSeparator(ch: Char): Boolean =
        ch.code in 0x20..0x7E && !ch.isLetterOrDigit()

    /**
     * 胶囊长文字滚动：Android 16 shortCriticalText 只有一个文字位、最多 7 字符，系统自己不跑马灯。
     * 由 ticker 每 [CAPSULE_TICK_INTERVAL_MILLIS] 重发一次通知，按点亮后经过的时间把窗口逐字前移。
     * 循环串为「站名 + 两个空格」，窗口在其上环形取字符，因此滚动全程连续——滚到站名尾部会经过两个空格
     * 再接回开头，不会突然跳变。窗口按「可见字」计数：[isNarrowSeparator] 的窄字符（空格、英文括号等半角标点）
     * 只作分隔、不占名额，凑满 [CAPSULE_MARQUEE_WINDOW_LENGTH]（8 个）可见字才算一屏；滚到首尾衔接、
     * 窗口含窄字符时会自动往后多补字，避免可见字变少导致胶囊尺寸缩小。短文字（≤7 字）原样返回。
     *
     * 窗口给 8 字是有意为之：系统胶囊一屏只有 7 字宽，第 8 个字会被截断变暗显示一半，
     * 从而暗示「后面还有字、可以继续滚」；我们不追求第 8 字看全（它本就只看得见一半）。
     */
    internal fun capsuleMarquee(text: String, elapsedMs: Long): String {
        if (text.length <= MAX_SHORT_TEXT_LENGTH) return text
        // 循环串 = 站名 + 两个空格作分隔；在其上环形取字符，滚到尾部接回开头时中间隔两个空格，全程连续。
        // 窗口按「可见字」计数：空格/英文括号等窄分隔符不占名额，凑够 8 个可见字才算一屏。这样滚到首尾衔接、
        // 窗口里出现窄字符时会自动往后多补一个字，胶囊宽度不会缩小（多显示的字正是被窄字符占掉的位置）。
        val loop = text + "  "
        val cycle = loop.length
        val step = (elapsedMs / CAPSULE_MARQUEE_STEP_MILLIS % cycle).toInt()
        return buildString {
            var visible = 0
            var i = 0
            while (visible < CAPSULE_MARQUEE_WINDOW_LENGTH && i < cycle) {
                val ch = loop[(step + i) % cycle]
                append(ch)
                if (!isNarrowSeparator(ch)) visible++
                i++
            }
        }
    }

    /**
     * 状态栏胶囊短文本（Android 16 shortCriticalText），小米焦点通知胶囊也复用本方法。
     *
     * 已上车（路线跟踪 ON_BOARD / 只追一辆车 pinnedBus）且实时下一站还没到下车站时，胶囊只有一个文字位，
     * 采用**事件驱动的 15 秒展示窗口**（不是固定周期轮换）：
     * - 刚显示实时通知（该通知首次拿到实时站名）、车辆下一站变化、进入「即将到达」、进入「本站」——这四类事件
     *   发生时点亮信息段，并保留 [CAPSULE_INFO_HOLD_MILLIS]。此时文字位只返回**纯站名**（阶段词已由
     *   [capsulePhaseWord] 画成 Bitmap 塞进胶囊左侧 smallIcon，两侧天然分工，不再带阶段词和冒号）；
     * - 窗口内重复渲染不会续期，15 秒一过就回归正常文案「剩 x 站」/「x 站下车」。
     * 事件以 (站名, 阶段) 签名为准：只要签名不变就不重新点亮，避免同一站反复弹出。
     * 服务里的 5 秒 ticker 只在「点亮 / 到期」翻转时重发一次，让回归及时落到状态栏和小米胶囊。
     *
     * 下一站就是下车站（stopsRemaining <= 0）/ 没实时站名：按原有短文案（准备下车 / 换乘 / 已进站）。
     * 到目标站即停止显示实时信息，回归原行为。
     *
     * 等车阶段保持原样：
     * - "B612 2站"，放不下时"等车2站"；车下一站就到上车站时"下一站到"
     * 「已进站」只按 [ArrivalRules] 判（ETA 1..45 秒或已停靠）；剩 0 站但没到写「即将进站」（站态口径）。
     * 原有短文案仍受 7 字符上限约束；动态胶囊要放站名，不截断。
     */
    fun shortCriticalTextFor(state: TrackingSessionState): String {
        // 暂停态：胶囊固定显示「途经点」/「地铁段」，不再显示实时站轮换
        if (state.isPausedAtMetro) return "地铁段"
        if (state.isPausedAtWaypoint) return "途经点"
        val factuallyArrived = isFactuallyArrived(state)
        // 到达段（乘车、剩 0 站）：左侧 icon 内嵌到达阶段词（路线追踪「目的站」、其余「目标站」，见 capsulePhaseWord），
        // 右侧收紧为「即将进站」(进站区域未停靠) /「已进站」(事实停靠)。等车段不在此列。
        // 换乘中间程保留「换乘 / 换乘中」的提示语义，只是左侧 icon 同样带到达阶段词。
        if (isAtTargetStop(state)) return targetStopRightText(state)
        if (capsuleRotating(state)) {
            val name = state.currentBusNextStopName
            val key = capsuleKeyOf(state)
            val signature = "$name|${state.currentBusNextStopPhase}"
            val now = capsuleClock()
            val window = capsuleInfoWindows[key]
            // 首次点亮、或站名/阶段变化（下一站推进 / 即将到达 / 已到站）→ 重新点亮 15 秒
            val newEvent = window == null || window.signature != signature
            if (newEvent) {
                capsuleInfoWindows[key] = CapsuleInfoWindow(signature, now + CAPSULE_INFO_HOLD_MILLIS, now, true)
            }
            val current = capsuleInfoWindows[key]!!
            val showStopInfo = now < current.showUntilMs
            // 记录本次渲染的类别，供 ticker 判断是否需要在类别翻转时重发
            current.lastShownWasInfo = showStopInfo
            // 阶段词（下一站/即将到达/本站）已画成 Bitmap 塞进 smallIcon（胶囊左位），
            // 右侧文字位只放纯站名，不再带阶段词和冒号——两侧天然分工。距离只在通知正文里。
            if (showStopInfo) {
                // 站名超过 7 个汉字才滚动，系统胶囊只给 7 字符一屏，不滚就读不全站名
                return if (name.length > MAX_SHORT_TEXT_LENGTH) {
                    capsuleMarquee(name, now - current.litAtMs)
                } else {
                    name
                }
            }
            // 窗口到期：回归下面的正常文案
        } else {
            // 不再满足实时站信息条件（到站 / 没站名 / 非乘车）：清掉窗口，避免残留签名影响下次
            capsuleInfoWindows.remove(capsuleKeyOf(state))
        }
        return when (state.legPhase) {
            LegPhase.WAITING_BOARD -> when {
                state.stopsRemaining < 0 -> "等车中"
                factuallyArrived -> "已进站"
                state.stopsRemaining == 0 -> "即将进站"
                else -> {
                    val withLine = "${displayLineName(state.lineName)} ${state.stopsRemaining}站"
                    if (withLine.length <= MAX_SHORT_TEXT_LENGTH) withLine else "等车${state.stopsRemaining}站"
                }
            }
            LegPhase.ON_BOARD -> when {
                // 下一站就是目标站（路线追踪）：15s 窗口收窄后提示「准备下车」
                state.stopsRemaining == 1 -> "准备下车"
                factuallyArrived && !isLastLeg(state) -> "换乘"
                factuallyArrived -> "已进站"
                state.stopsRemaining > 1 -> "${state.stopsRemaining}站下车"
                else -> "乘车中"
            }
            LegPhase.SINGLE -> {
                val isMultiLeg = state.totalLegs > 1
                when {
                    // 下一站就是目标站（车辆追踪=锁定单车）：窗口收窄后提示「即将到达」
                    state.stopsRemaining == 1 && state.isPinnedBus -> "即将到达"
                    factuallyArrived && isMultiLeg && !isLastLeg(state) -> "换乘中"
                    factuallyArrived -> "已进站"
                    state.stopsRemaining == 0 -> "即将进站"
                    state.stopsRemaining > 0 -> "剩${state.stopsRemaining}站"
                    else -> "追踪中"
                }
            }
        }.take(MAX_SHORT_TEXT_LENGTH)
    }

    /**
     * 目标站段（乘车、剩 0 站）胶囊右侧文案，胶囊与展开态大标题共用，保证两处口径一致。
     * - 进站区域未事实停靠 → 即将进站
     * - 中间程换乘 → 换乘 / 换乘中
     * - 最后一程事实停靠 → 已进站
     */
    private fun targetStopRightText(state: TrackingSessionState): String {
        if (!isFactuallyArrived(state)) return "即将进站"
        if (!isLastLeg(state)) {
            return if (state.legPhase == LegPhase.ON_BOARD) "换乘" else "换乘中"
        }
        return "已进站"
    }

    /**
     * 15s 实时信息段在展开态大标题里的阶段句。图标带阶段词时，通知中心展开卡片可能只显示 App logo、
     * 不显示 smallIcon 的阶段词——带上前缀的标题就能自解释车辆状态，语义与 smallIcon 阶段词一致又不冲突。
     * - [NEXT_STOP_ON_WAY] 下一站 → 前方是 X
     * - [NEXT_STOP_IMMINENT] 即将到达 → 前方到达 X
     * - [NEXT_STOP_STOPPED] 本站 → 车辆抵达 X
     */
    internal fun expandedStopTitle(name: String, phase: Int): String = when (phase) {
        TrackingSessionState.NEXT_STOP_STOPPED -> "车辆抵达 $name"
        TrackingSessionState.NEXT_STOP_IMMINENT -> "前方到达 $name"
        else -> "前方是 $name"
    }

    /**
     * 镜像到展开态大标题的「完整内容」——与胶囊共用同一套判定，但**不滚动、不截断**：
     * 状态栏胶囊只有 7 字符一屏，长站名要 [capsuleMarquee] 逐帧滚；展开态一行足够长，
     * 直接显示完整阶段句（见 [expandedStopTitle]）。供 [buildNotification] 在 smallIcon 带阶段词时镜像。
     *
     * - 目标站段：「即将进站 / 已进站」短文案（与胶囊一致）。
     * - 15s 实时信息段：带阶段前缀的完整站名，不滚动。
     * 镜像路径只在 phaseWord 非空时调用，恰好命中前两个分支——只读窗口、不推进；
     * 第三个分支仅为函数完整性兜底（正常镜像到不了），会借 [shortCriticalTextFor] 取窗口外文案。
     * 调用方须先调过 [shortCriticalTextFor] 让窗口点亮，顺序见 [buildNotification]。
     */
    internal fun capsuleRightTextFull(state: TrackingSessionState): String {
        if (isAtTargetStop(state)) return targetStopRightText(state)
        if (capsuleRotating(state)) {
            val window = capsuleInfoWindows[capsuleKeyOf(state)]
            if (window != null && capsuleClock() < window.showUntilMs) {
                return expandedStopTitle(state.currentBusNextStopName, state.currentBusNextStopPhase)
            }
        }
        // 窗口外回退到 original 短文案口径（此时 phaseWord 为 null，正常不会用于镜像）
        return shortCriticalTextFor(state)
    }

    /**
     * 实时通知正文末尾单独一行写车辆**实时正驶向的那一站**（追踪车辆 / 行程追踪的「已上车」情况）：
     * - 在途：「下一站: <实时站名>」
     * - 逼近但没停靠（即将到站）：「即将到达: <实时站名>」
     * - 已停靠这一站：「本站: <实时站名>」
     *
     * 站名用 [TrackingSessionState.currentBusNextStopName]（来自 LiveBus.nextStopName，车自己正接近的站），
     * 不是下车站 targetStopName；阶段用 [ArrivalRules.nextStopPhaseOf] 按实时站判。
     * 车过了这一站，下一轮 order 前进、站名随之换成下一站。
     *
     * 两种例外不写这一行：
     * - 实时下一站就是下车站（stopsRemaining <= 0）：标题已有「下一站 X 准备下车 / 到 X 了」，不重复；
     * - 数据源没给站名或还没锁定车（currentBusNextStopName 为空）。
     */
    internal fun currentStopLine(state: TrackingSessionState): String? {
        val name = state.currentBusNextStopName.takeIf { it.isNotBlank() } ?: return null
        if (state.stopsRemaining <= 0) return null
        return currentStopPhrase(state, name)
    }

    /** 正文后追加当前站点名这一行（有才加），保留原有正文不动 */
    private fun contentWithCurrentStop(content: String, state: TrackingSessionState): String =
        listOfNotNull(content, currentStopLine(state)).joinToString("\n")

    /**
     * 展开态镜像时裁掉正文末尾那行实时站点：它已在「大标题=药丸右侧站名 + smallIcon=阶段词」表达过。
     * 只裁精确匹配 [currentStopLine] 的末尾一行，普通正文一行都不动。
     */
    private fun stripCurrentStopLine(content: String, state: TrackingSessionState): String {
        val line = currentStopLine(state) ?: return content
        return if (content.endsWith("\n$line")) content.removeSuffix("\n$line") else content
    }

    /**
     * 按阶段生成通知文字。
     * @param nextLineName 下一程线路名（乘车阶段写"下车后换乘 X"；最后一程传 null）
     */
    fun buildTexts(state: TrackingSessionState, nextLineName: String? = null): NotificationTexts {
        // 地铁段暂停：追踪没结束（卡片与常驻通知保留），前方是地铁段、无法追踪，等用户坐完地铁点「继续」
        if (state.isPausedAtMetro) {
            val name = state.pausedAtMetro
            val legLabel = "第 ${state.currentLegIndex + 1}/${state.totalLegs.coerceAtLeast(1)} 程"
            return NotificationTexts(
                "$name 地铁段 · 暂无法追踪",
                "请乘坐地铁，到站后点「继续」追踪下一程公交 · 点「结束」停止",
                "$legLabel · 地铁段暂停",
                "地铁段"
            )
        }
        // 途经点暂停：追踪没结束（卡片与常驻通知都保留），但车已停在途经点等用户点「继续」
        if (state.isPausedAtWaypoint) {
            val name = state.pausedAtWaypoint
            val legLabel = "第 ${state.currentLegIndex + 1}/${state.totalLegs.coerceAtLeast(1)} 程"
            return NotificationTexts(
                "已到途经点 $name",
                "点击「继续」前往下一程 · 点「结束」停止追踪",
                "$legLabel · 途经点暂停",
                "途经点"
            )
        }
        val shortText = shortCriticalTextFor(state)
        // 正文的「到站了」只认事实停靠（收紧口径）；进度条满格仍用宽松口径（buildNotification 内），
        // 两处互不干扰。进站区域未停靠时写「即将进站」，不提前说「到了」。
        val isArrived = isFactuallyArrived(state)
        val legLabel = "第 ${state.currentLegIndex + 1}/${state.totalLegs.coerceAtLeast(1)} 程"
        val boardName = state.boardStopName.ifBlank { "上车站" }
        val dropName = state.targetStopName
        val eta = etaMinutesText(state.etaSeconds)

        return when (state.legPhase) {
            LegPhase.WAITING_BOARD -> {
                // 大字进标题、小字进正文，和线路页、追踪卡同一套 ArrivalText
                val arrival = ArrivalText.stateForSession(state)
                val display = ArrivalText.format(arrival)
                val lineName = displayLineName(state.lineName)
                val title = when {
                    arrival is ArrivalState.Loading -> "$lineName 等车 · $boardName"
                    arrival is ArrivalState.Arriving -> "$lineName 已进站 · $boardName"
                    arrival is ArrivalState.OnTheWay && arrival.minutes != null ->
                        "$lineName ${display.headline}到 $boardName"
                    state.stopsRemaining == 0 -> "$lineName 即将进站 $boardName"
                    else -> "$lineName 还有 ${state.stopsRemaining} 站到 $boardName"
                }
                val content = when (arrival) {
                    ArrivalState.Loading -> state.statusSummary
                    is ArrivalState.Arriving -> "快去上车，上车后点「我已上车」"
                    else -> display.detail.ifBlank { "等车中" }
                }
                // 等车区间起点站名拿不到，只写目标站（已在标题中）
                NotificationTexts(title, content, "$legLabel · 等车", shortText)
            }

            LegPhase.ON_BOARD -> {
                val title = when {
                    isArrived -> "到 $dropName 了，请下车"
                    state.stopsRemaining == 0 -> "下一站 $dropName，准备下车"
                    else -> "还有 ${state.stopsRemaining} 站在 $dropName 下车"
                }
                val transfer = nextLineName?.takeIf { !isLastLeg(state) && it.isNotBlank() }
                    ?.let { "下车后换乘 ${displayLineName(it)}" }
                val range = state.boardStopName.takeIf { it.isNotBlank() }?.let { "$it → $dropName" }
                val content = if (state.isSignalLost) {
                    listOfNotNull("信号丢失，显示的是上次位置", transfer).joinToString(" · ")
                } else {
                    // ProgressStyle 没有展开大文本，区间两头站名放在内容末尾
                    listOfNotNull(eta, transfer, range).joinToString(" · ").ifEmpty { "乘车中" }
                }
                NotificationTexts(title, contentWithCurrentStop(content, state), "$legLabel · 乘车", shortText)
            }

            LegPhase.SINGLE -> buildSingleTexts(state, shortText, isArrived, nextLineName)
        }
    }

    /** 单线路（非分组）追踪：保持原有文案 */
    private fun buildSingleTexts(
        state: TrackingSessionState,
        shortText: String,
        isArrived: Boolean,
        nextLineName: String? = null
    ): NotificationTexts {
        val isMultiLeg = state.totalLegs > 1
        val currentLegNum = state.currentLegIndex + 1
        val lineName = displayLineName(state.lineName)
        val title = if (isMultiLeg) {
            val destination = state.endStopName.ifEmpty { state.targetStopName }
            "[$currentLegNum/${state.totalLegs}程] $lineName 开往 $destination"
        } else if (state.endStopName.isNotEmpty()) {
            "$lineName 开往 ${state.endStopName}"
        } else {
            "$lineName 实时在途追踪"
        }

        // 到站文字走 ArrivalText：「科技园：8 分钟 · 还有 4 站」「科技园：到站了，快去上车」
        val display = ArrivalText.format(ArrivalText.stateForSession(state))
        val minutesPart = ArrivalText.minutesText(state.etaSeconds)?.let { "（$it）" }.orEmpty()
        val contentText = when {
            isArrived && isMultiLeg && currentLegNum < state.totalLegs ->
                "到达换乘站 ${state.targetStopName}，自动切换下一程"
            isArrived && state.isPinnedBus ->
                "${state.targetStopName}：已进站，请下车"
            isArrived ->
                "${state.targetStopName}：已进站，快去上车"
            state.stopsRemaining == 0 && isMultiLeg ->
                "即将进站换乘站 ${state.targetStopName}$minutesPart"
            state.stopsRemaining > 0 && isMultiLeg ->
                "[$currentLegNum/${state.totalLegs}程 换乘] 距换乘站 ${state.targetStopName} 还有 ${state.stopsRemaining} 站$minutesPart"
            state.stopsRemaining >= 0 ->
                "${state.targetStopName}：${display.short}"
            else ->
                "${state.targetStopName}：${state.statusSummary}"
        }

        val subText = if (isMultiLeg) {
            "换乘追踪 · 第$currentLegNum/${state.totalLegs}程"
        } else if (state.isPinnedBus) {
            val plate = state.pinnedPlate.ifBlank { "这辆车" }
            if (!nextLineName.isNullOrBlank()) {
                "只追 $plate · 下车后追踪 ${displayLineName(nextLineName)}"
            } else {
                "只追 $plate · 第${state.targetOrder}站"
            }
        } else {
            "候车追踪 · 第${state.targetOrder}站"
        }

        // 追踪车辆（只追这一辆）的已上车阶段也把当前站点名单独一行写进正文
        val fullContent = if (state.isPinnedBus) contentWithCurrentStop(contentText, state) else contentText
        return NotificationTexts(title, fullContent, subText, shortText)
    }

    /** 按阶段决定通知按钮（最多 3 个） */
    fun notificationActions(state: TrackingSessionState, nextLineName: String? = null): List<NotificationAction> {
        // 暂停态（途经点 / 地铁段）：「继续」（清暂停、切下一程）+ 结束；不再显示跳程 / 提醒站数
        if (state.isPaused) {
            return listOf(
                NotificationAction("继续", TrackingActionReceiver.ACTION_CONTINUE_VIA, 206),
                NotificationAction("结束", TrackingActionReceiver.ACTION_STOP_TRACKING, 202)
            )
        }
        val cycle = NotificationAction(
            "提前${state.alertThresholdStops}站提醒",
            TrackingActionReceiver.ACTION_CYCLE_THRESHOLD,
            201
        )
        val stop = NotificationAction("结束", TrackingActionReceiver.ACTION_STOP_TRACKING, 202)
        return when (state.legPhase) {
            LegPhase.WAITING_BOARD -> listOf(
                NotificationAction("我已上车", TrackingActionReceiver.ACTION_CONFIRM_BOARDED, 203),
                cycle,
                stop
            )
            LegPhase.ON_BOARD -> buildList {
                // 「不是本车」（防车辆识别错误）：第一次点换相近的其他车，第二次点改 GPS 追踪；
                // 已切 GPS（gpsOnlyRequested）后不再显示
                if (!state.gpsOnlyRequested && (state.lockedBusId != null || state.isVirtualBus || state.isSignalLost || state.stopsRemaining < 0)) {
                    add(NotificationAction("不是本车", TrackingActionReceiver.ACTION_REJECT_BUS, 207))
                }
                if (!isLastLeg(state)) {
                    add(NotificationAction("跳到下一程", TrackingActionReceiver.ACTION_NEXT_LEG, 204))
                }
                add(stop)
            }
            LegPhase.SINGLE -> buildList {
                if (state.isPinnedBus && !nextLineName.isNullOrBlank()) {
                    add(NotificationAction("跳到下一程", TrackingActionReceiver.ACTION_NEXT_LEG, 204))
                    add(cycle)
                    add(stop)
                } else {
                    add(cycle.copy(label = "提前${state.alertThresholdStops}站提醒(切换)"))
                    add(stop.copy(label = "结束追踪"))
                }
            }
        }
    }

    /**
     * 一起等的通知文字（第 15 步，R6：只写前 2 条）。
     * - 等车：标题写最先到的那辆（「325 4 分钟到 科技园」），正文写它的小字和第 2 条线（「还有 2 站 · M194 9 分钟」）
     * - 「上了哪辆？」：标题写哪几条线都在站
     * - 乘车：没有下车站，写还有几站到终点
     */
    fun buildWatchTexts(state: TrackingSessionState, watch: WatchNotice): NotificationTexts {
        val shortText = shortCriticalTextFor(state)
        val stopName = state.boardStopName.ifBlank { state.targetStopName }.ifBlank { "上车站" }
        if (state.legPhase == LegPhase.ON_BOARD) {
            val title = "已上 ${displayLineName(state.lineName)}"
            val content = when {
                state.isSignalLost -> "信号丢失，显示的是上次位置"
                state.lockedBusId == null || state.stopsRemaining < 0 -> state.statusSummary
                isFactuallyArrived(state) -> "到终点站 ${state.targetStopName} 了"
                else -> listOfNotNull(
                    "还有 ${state.stopsRemaining} 站到终点 ${state.targetStopName}",
                    etaMinutesText(state.etaSeconds)
                ).joinToString(" · ")
            }
            return NotificationTexts(title, contentWithCurrentStop(content, state), "一起等 · 乘车", shortText)
        }
        val subText = if (state.totalLegs > 1) {
            "第 ${state.currentLegIndex + 1}/${state.totalLegs} 程 · 一起等 ${watch.lines.size.coerceAtLeast(1)} 条"
        } else {
            "一起等 ${watch.lines.size.coerceAtLeast(1)} 条"
        }
        val choice = watch.boardChoice
        if (choice != null) {
            val names = choice.options.joinToString("、") { displayLineName(it.lineName) }
            return NotificationTexts("$names 都在 $stopName", "上了哪辆？打开追客选一下", subText, "上了哪辆")
        }
        val primaryTexts = buildTexts(state)
        val title = primaryTexts.title
        val primaryDetail = when (ArrivalText.stateForSession(state)) {
            ArrivalState.Loading -> state.statusSummary
            is ArrivalState.Arriving -> "快去上车，上车后点「我上车了」"
            else -> primaryTexts.content
        }
        val second = watch.lines.drop(1).firstOrNull()?.let(::watchLineShort)
        return NotificationTexts(title, listOfNotNull(primaryDetail, second).joinToString(" · "), subText, shortText)
    }

    /** 一起等列表里一条线的短文字：「M194 9 分钟」「M194 3 站」「M194 到站了」「M194 暂无来车」 */
    internal fun watchLineShort(line: WatchedLine): String {
        val name = displayLineName(line.line.lineName)
        val minutes = ArrivalText.minutesOf(line.etaSeconds)
        return when {
            line.busId == null -> if (line.hasData) "$name 暂无来车" else "$name 暂无数据"
            line.isArrived -> "$name 已进站"
            minutes != null -> "$name $minutes 分钟"
            line.stopsRemaining >= 0 -> "$name ${line.stopsRemaining} 站"
            else -> name
        }
    }

    /** 一起等的通知按钮：等车 = 我上车了 / 乘车码 / 结束；乘车 = 乘车码 / 结束 */
    fun watchNotificationActions(state: TrackingSessionState): List<NotificationAction> {
        val transitCode = NotificationAction("乘车码", ACTION_OPEN_TRANSIT_CODE, 205, opensTransitCode = true)
        val stop = NotificationAction("结束", TrackingActionReceiver.ACTION_STOP_TRACKING, 202)
        return when (state.legPhase) {
            LegPhase.WAITING_BOARD -> listOf(
                NotificationAction("我上车了", TrackingActionReceiver.ACTION_CONFIRM_BOARDED, 203),
                transitCode,
                stop
            )
            else -> listOf(transitCode, stop)
        }
    }

    /**
     * 「乘车码」按钮：打开 App 的乘车码入口（`trackr://transit-code?provider=`，和桌面快捷方式一样，§3.6）。
     * 默认平台选了「每次询问」或读不到时，装了支付宝用支付宝，否则云闪付。
     */
    private fun transitCodePendingIntent(context: Context, requestCode: Int): PendingIntent {
        val provider = when (runCatching { transitCodeProviderSetting() }.getOrDefault(TransitCodeProvider.ASK_ALWAYS)) {
            TransitCodeProvider.ALIPAY -> TransitCodeProvider.ALIPAY
            TransitCodeProvider.UNIONPAY -> TransitCodeProvider.UNIONPAY
            TransitCodeProvider.DIDI -> TransitCodeProvider.DIDI
            TransitCodeProvider.ASK_ALWAYS ->
                when {
                    TransitCodeHelper.isAlipayInstalled(context) -> TransitCodeProvider.ALIPAY
                    TransitCodeHelper.isUnionPayInstalled(context) -> TransitCodeProvider.UNIONPAY
                    else -> TransitCodeProvider.UNIONPAY
                }
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(DeepLinkUris.transitCode(provider)))
            .setClassName(context.packageName, "com.trackr.MainActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** 点通知本身：有「上了哪辆？」待选发 `trackr://tracking/board?session=`（§3.6），否则只拉起 App（页面不变） */
    internal fun contentIntent(context: Context, watch: WatchNotice?): Intent {
        val sessionId = watch?.sessionId.orEmpty()
        if (watch?.boardChoice != null && sessionId.isNotBlank()) {
            return Intent(Intent.ACTION_VIEW, Uri.parse(DeepLinkUris.chooseBoardedBus(sessionId)))
                .setClassName(context.packageName, "com.trackr.MainActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val launchIntent = Intent(context, com.trackr.MainActivity::class.java)
        launchIntent.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        return launchIntent
    }

    private fun receiverPendingIntent(
        context: Context,
        action: String,
        requestCode: Int,
        sessionId: String = "",
        watchLineId: String = ""
    ): PendingIntent {
        val intent = Intent(context, TrackingActionReceiver::class.java).apply {
            this.action = action
            // PendingIntent 的身份不包含 extras；截断的 hash 请求码可能碰撞，导致按钮
            // 被另一份会话覆盖。完整标识放进参与 filterEquals 的 data，刷新同一条仍可复用。
            data = Uri.Builder()
                .scheme("trackr")
                .authority("tracking-action")
                .appendPath(sessionId)
                .appendPath(watchLineId)
                .build()
            if (sessionId.isNotBlank()) putExtra(TrackingActionReceiver.EXTRA_SESSION_ID, sessionId)
            if (watchLineId.isNotBlank()) putExtra(TrackingActionReceiver.EXTRA_WATCH_LINE_ID, watchLineId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCodeOf(requestCode, sessionId, watchLineId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * 同一份会话的 PendingIntent 请求码。它只是稳定的分桶，不能保证唯一；
     * 广播按钮的会话与线路身份由 Intent.data 保证，不能只依赖这个截断哈希。
     */
    private fun requestCodeOf(base: Int, sessionId: String, watchLineId: String = ""): Int {
        val key = if (watchLineId.isEmpty()) sessionId else "$sessionId#$watchLineId"
        return if (key.isEmpty()) base else base * 4096 + (key.hashCode() and 0xFFF)
    }

    /**
     * 把 `hasPromotableCharacteristics()` 的每一项单独打出来。
     * 只看总结果 `promotable=false` 定位不了是哪一项不满足（issue #27 就卡在这），
     * 逐项打出来后，用户贴一行日志就能知道差什么。
     */
    @Suppress("DEPRECATION")
    private fun logPromotionState(context: Context, notification: Notification) {
        try {
            val canPost = LiveUpdatePromotion.canPromote(context)
            val promotable = isPromotable(notification)
            val extras = notification.extras
            val hasCustomViews = notification.contentView != null ||
                notification.bigContentView != null ||
                notification.headsUpContentView != null
            Log.i(
                TAG,
                "promotion canPost=$canPost promotable=$promotable " +
                        "requested=${NotificationCompat.isRequestPromotedOngoing(notification)} " +
                        // AOSP 要求染色（Android 16 及主线），官方文档要求不染色，两边都能被这一项验证
                        "colorized=${extras?.getBoolean(NotificationCompat.EXTRA_COLORIZED) == true} " +
                        "ongoing=${notification.flags and Notification.FLAG_ONGOING_EVENT != 0} " +
                        "title=${!extras?.getCharSequence(NotificationCompat.EXTRA_TITLE).isNullOrBlank()} " +
                        "groupSummary=${notification.flags and Notification.FLAG_GROUP_SUMMARY != 0} " +
                        "customViews=$hasCustomViews " +
                        "template=${extras?.getString(NotificationCompat.EXTRA_TEMPLATE)} " +
                        "importance=${channelImportance(context)} " +
                        "fluidCloud=${OppoFluidCloudAdapter.isColorOs()}"
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to inspect promotion state", e)
        }
    }

    /** 通知渠道重要级别；IMPORTANCE_MIN 会让通知失去上岛资格（文档明列的限制之一） */
    private fun channelImportance(context: Context): Int? =
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
            ?.getNotificationChannel(CHANNEL_ID_LIVE_PROGRESS)
            ?.importance

    /**
     * 刷新一项追踪的常驻通知（一份会话一条）。
     * @param notificationId 这条通知的 id：一份会话固定一个（见 [notificationIdOf]），由 sessionId 决定
     */
    fun updateNotification(
        context: Context,
        state: TrackingSessionState,
        watch: WatchNotice? = null,
        sessionId: String = "",
        allowPromotion: Boolean = true,
        nextLineName: String? = null,
        notificationId: Int = NOTIFICATION_ID_LIVE_PROGRESS,
        watchLineId: String = "",
        boardingNotice: String? = null
    ) {
        if (!state.isActive) {
            cancelNotification(context, notificationId)
            return
        }
        val notification = buildNotification(
            context = context,
            state = state,
            nextLineName = nextLineName,
            watch = watch,
            sessionId = sessionId,
            allowPromotion = allowPromotion,
            watchLineId = watchLineId,
            boardingNotice = boardingNotice
        )
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Cannot update notification: missing POST_NOTIFICATIONS permission", e)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update live progress notification", e)
        }
    }

    /** 取消一条常驻通知（默认那条：没有会话时进前台用的占位通知） */
    fun cancelNotification(context: Context, notificationId: Int = NOTIFICATION_ID_LIVE_PROGRESS) {
        try {
            XiaomiFocusAdapter.cancelFocusNotification(context, notificationId)
            NotificationManagerCompat.from(context).cancel(notificationId)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to cancel live progress notification", e)
        }
    }

    /**
     * 一份会话的常驻通知 id：由 sessionId 决定，**同一项追踪从开始到结束都用同一个 id**。
     *
     * 不按列表位置分：前面一项结束时后面那项要挪 id（撤一条再发一条），漏撤一次就会在通知栏留下
     * 一条点不动的常驻通知。按 sessionId 分之后，结束哪一项就精确撤哪一条，位置怎么变都不用挪。
     */
    fun notificationIdOf(sessionId: String): Int = notificationIdOfSession(sessionId)

    companion object {
        private const val TAG = "LiveProgressNotif"

        const val CHANNEL_ID_LIVE_PROGRESS = "bus_live_progress"
        private const val CHANNEL_NAME_LIVE_PROGRESS = "实时在途追踪与进度"

        const val NOTIFICATION_ID_LIVE_PROGRESS = 10001

        /** 同时追多项时每项一条的通知 id 起点（10001 留给没有 sessionId 的旧调用） */
        const val NOTIFICATION_ID_FIRST_PER_SESSION = 11000

        /**
         * 一份会话的常驻通知 id。广播接收器也要能算出同一个值（用户在通知栏点「结束」时精确撤掉
         * 那一条），所以是纯函数、只跟 sessionId 有关。
         */
        fun notificationIdOfSession(sessionId: String): Int =
            if (sessionId.isEmpty()) {
                NOTIFICATION_ID_LIVE_PROGRESS
            } else {
                NOTIFICATION_ID_FIRST_PER_SESSION + (sessionId.hashCode() and 0xFFFFF)
            }

        /**
         * 撤掉某一项追踪的常驻通知。会话已经不在仓库里时（进程刚被拉起 / 已经结束过）也照样能撤，
         * 免得留一条怎么点都没反应的常驻通知。
         */
        fun cancelSessionNotification(context: Context, sessionId: String) {
            runCatching {
                val notificationId = notificationIdOfSession(sessionId)
                XiaomiFocusAdapter.cancelFocusNotification(context, notificationId)
                NotificationManagerCompat.from(context).cancel(notificationId)
            }
        }

        /**
         * 一起等里一条线的通知标识：一条线一条常驻通知，各自有进度和「结束」，
         * 所以通知 id 要按「会话 + 线」分，不能只按会话。
         */
        fun watchLineKey(sessionId: String, lineId: String): String = "$sessionId#$lineId"

        /** 撤掉一起等里某条线的通知（那条线被去掉 / 结束后） */
        fun cancelWatchLineNotification(context: Context, sessionId: String, lineId: String) {
            runCatching {
                val notificationId = notificationIdOfSession(watchLineKey(sessionId, lineId))
                XiaomiFocusAdapter.cancelFocusNotification(context, notificationId)
                NotificationManagerCompat.from(context).cancel(notificationId)
            }
        }

        /** 点通知本身进 App 的 PendingIntent 请求码（多份会话时再加 sessionId 的散列） */
        private const val CONTENT_REQUEST_CODE = 200

        /** Android 16 胶囊短文本的建议长度上限，也是「站名超过多少字才启动滚动」的触发阈值 */
        private const val MAX_SHORT_TEXT_LENGTH = 7

        /**
         * 滚动时一屏给出的可见字数：故意比系统一屏宽度（[MAX_SHORT_TEXT_LENGTH]）多给 1 个字。
         * 多出的第 8 个字会被系统胶囊宽度截断、变暗只显示一半，自然暗示「后面还有字」，
         * 比只给 7 个字（截断处无残字、看不出还能滚）观感更好。触发滚动仍看 [MAX_SHORT_TEXT_LENGTH]。
         */
        private const val CAPSULE_MARQUEE_WINDOW_LENGTH = 8

        /**
         * 实时站信息的展示时长（毫秒）：点亮后保留这么久回归正常胶囊文案。
         * 由事件（首次显示 / 下一站变化 / 即将到达 / 已到站）触发，不是固定周期轮换。
         */
        const val CAPSULE_INFO_HOLD_MILLIS = 15_000L

        /**
         * 胶囊长文字滚动的步进间隔（毫秒）：每走一格把短文本窗口前移一个字符。
         * 与 ticker 周期一致，滚动靠逐帧重发通知推进。
         */
        const val CAPSULE_MARQUEE_STEP_MILLIS = 1_000L

        /**
         * 胶囊刷新 ticker 周期（毫秒）：信息段「点亮 / 到期」翻转时重发一次通知，
         * 让 15 秒到点后的回归及时落到状态栏；文字超过 7 字符时每 tick 都重发，逐帧推进滚动窗口。
         * 短文本仍只在翻转时重发，平时不动，避免抖动通知。
         */
        const val CAPSULE_TICK_INTERVAL_MILLIS = 1_000L

        /** 默认预设的品牌蓝，保留为锁屏回归测试基准。 */
        internal val COLOR_ACCENT = 0xFF1F5FD6.toInt()

        /** 读取失败时的兜底值，与设置项默认值（开启）一致；常驻通知和强提醒共用 */
        internal const val LIVE_NOTIFICATION_ENABLED_FALLBACK = true

        /** 锁屏开关关掉时锁屏上的标题（D3） */
        internal const val LOCK_SCREEN_PUBLIC_TITLE = "追客 · 追踪中"

        /**
         * 「乘车码」按钮在 [NotificationAction] 里的标识。第 18 步起按钮发的是 `trackr://transit-code` 链接，
         * 这个 action 只剩旧版兼容（已发出的旧通知，`DeepLinkIntents` 还认它）。
         */
        const val ACTION_OPEN_TRANSIT_CODE = "com.github.u5151561.trackr.action.OPEN_TRANSIT_CODE"
    }
}

