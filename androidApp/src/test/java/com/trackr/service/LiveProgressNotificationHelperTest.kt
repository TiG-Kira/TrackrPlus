package com.trackr.service

import android.app.Application
import android.app.Notification
import androidx.test.core.app.ApplicationProvider
import com.trackr.core.model.BoardChoice
import com.trackr.core.model.BoardOption
import com.trackr.core.model.LegPhase
import com.trackr.core.model.TrackingSessionState
import com.trackr.core.model.WatchLine
import com.trackr.core.model.WatchedLine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class LiveProgressNotificationHelperTest {

    private lateinit var context: Application

    /** App 启动时 Koin 建好的实例（原来经 object 转发） */
    private val liveNotifier: LiveProgressNotifier get() = GlobalContext.get().get()

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        liveNotifier.liveNotificationEnabledProvider = { true }
    }

    @After
    fun tearDown() {
        liveNotifier.resetLiveNotificationEnabledProvider()
        liveNotifier.resetCapsuleClock()
        liveNotifier.resetCapsuleInfoWindows()
        liveNotifier.resetPhaseIconPainter()
    }

    @Test
    fun collidingSessionHashes_keepNotificationActionsSeparate() {
        // 连完整 hash 都相同，不能靠扩大 requestCode 的位数解决。
        assertEquals("Aa".hashCode(), "BB".hashCode())
        val state = TrackingSessionState(isActive = true, lineName = "59路")
        val first = liveNotifier.buildNotification(context, state, sessionId = "Aa")
        val second = liveNotifier.buildNotification(context, state, sessionId = "BB")

        first.actions.forEach { action ->
            val intent = shadowOf(action.actionIntent).savedIntent
            if (intent.component?.className != TrackingActionReceiver::class.java.name) return@forEach
            val other = second.actions.first { it.title == action.title }
            assertNotEquals(action.actionIntent, other.actionIntent)
            assertEquals("Aa", intent.getStringExtra(TrackingActionReceiver.EXTRA_SESSION_ID))
            assertEquals("BB", shadowOf(other.actionIntent).savedIntent.getStringExtra(TrackingActionReceiver.EXTRA_SESSION_ID))
        }
        val refreshed = liveNotifier.buildNotification(context, state, sessionId = "Aa")
        assertEquals(first.actions.map { it.actionIntent }, refreshed.actions.map { it.actionIntent })
    }

    @Test
    fun collidingWatchLineHashes_keepStopActionsSeparate() {
        val state = watchWaitingState()
        val first = liveNotifier.buildNotification(context, state, sessionId = "watch", watchLineId = "Aa")
        val second = liveNotifier.buildNotification(context, state, sessionId = "watch", watchLineId = "BB")
        val firstStop = first.actions.first { it.title.toString().contains("结束") }.actionIntent
        val secondStop = second.actions.first { it.title.toString().contains("结束") }.actionIntent

        assertNotEquals(firstStop, secondStop)
        assertEquals("Aa", shadowOf(firstStop).savedIntent.getStringExtra(TrackingActionReceiver.EXTRA_WATCH_LINE_ID))
        assertEquals("BB", shadowOf(secondStop).savedIntent.getStringExtra(TrackingActionReceiver.EXTRA_WATCH_LINE_ID))
    }

    @Test
    fun testCalculateCurrentProgress_matchesRemainingStops() {
        // 目标候车站：第 10 站，追踪起始站：第 7 站；追踪区间共 3 个站间，maxProgress = 300
        val baseSession = TrackingSessionState(
            isActive = true,
            lineName = "49路",
            targetStopName = "上海体育馆",
            targetOrder = 10,
            startTrackingOrder = 7
        )

        // 1. 剩 3 站且刚驶离第 7 站（order=8, progress=0.0）：尚未走出追踪区间 → 0/300
        val stateAtStart = baseSession.copy(
            currentBusOrder = 8,
            currentBusProgress = 0.0f,
            stopsRemaining = 3
        )
        assertEquals(0, liveNotifier.calculateCurrentProgress(stateAtStart))

        // 2. 剩 2 站、行驶到第 7 与第 8 站中点：已完成 0.5 个站间 → 50/300
        val stateMidHop1 = baseSession.copy(
            currentBusOrder = 8,
            currentBusProgress = 0.5f,
            stopsRemaining = 2
        )
        assertEquals(50, liveNotifier.calculateCurrentProgress(stateMidHop1))

        // 3. 停靠第 8 站（progress=1.0）且剩 2 站：已完成 1 个站间 → 100/300
        val stateAtStop8 = baseSession.copy(
            currentBusOrder = 8,
            currentBusProgress = 1.0f,
            stopsRemaining = 2
        )
        assertEquals(100, liveNotifier.calculateCurrentProgress(stateAtStop8))

        // 4. 停靠第 9 站且剩 1 站：已完成 2 个站间 → 200/300（绝不能提前满格）
        val stateAtStop9 = baseSession.copy(
            currentBusOrder = 9,
            currentBusProgress = 1.0f,
            stopsRemaining = 1
        )
        assertEquals(200, liveNotifier.calculateCurrentProgress(stateAtStop9))

        // 5. 第 9 与第 10 站之间行驶（order=10, progress=0.6）且剩 0 站：已完成 2.6 个站间 → 260/300
        val stateApproaching = baseSession.copy(
            currentBusOrder = 10,
            currentBusProgress = 0.6f,
            stopsRemaining = 0
        )
        assertEquals(260, liveNotifier.calculateCurrentProgress(stateApproaching))

        // 6. 车辆已到达目标站停靠（isArrived=true）：进度必须为满格 300/300
        val stateArrived = baseSession.copy(
            currentBusOrder = 10,
            currentBusProgress = 1.0f,
            stopsRemaining = 0,
            isBusArrivedAtStop = true
        )
        assertEquals(300, liveNotifier.calculateCurrentProgress(stateArrived))
    }

    @Test
    fun testCalculateCurrentProgress_isMonotonicWithRemainingStops() {
        val baseSession = TrackingSessionState(
            isActive = true,
            lineName = "788",
            targetStopName = "珞雄路雄楚大道",
            targetOrder = 11,
            startTrackingOrder = 6
        )

        // 追踪区间：第 6 → 第 11 站，共 5 个站间，maxProgress = 500
        val remainingStops = listOf(4, 3, 2, 1, 0)
        val progresses = remainingStops.map { remaining ->
            liveNotifier.calculateCurrentProgress(
                baseSession.copy(
                    currentBusOrder = 11 - remaining,
                    currentBusProgress = 0.5f,
                    stopsRemaining = remaining
                )
            )
        }

        progresses.zipWithNext().forEach { (previous, next) ->
            assertTrue("剩余站数减少时进度必须单调递增：$progresses", next > previous)
        }
        // 剩 4 站：completed = 5 - (4 + 0.5) = 0.5 → 50/500
        assertEquals(50, progresses.first())
        // 剩 0 站：completed = 5 - 0.5 = 4.5 → 450/500
        assertEquals(450, progresses.last())
    }

    @Test
    fun testBuildNotification_capsuleAndContentTexts_avoidRemainingZeroStops() {
        // stopsRemaining == 0 但 ETA 90 秒：即将进站（新口径，不再受 45 秒门槛限制），未停靠不写“已进站”
        val stateApproaching = TrackingSessionState(
            isActive = true,
            lineName = "49路",
            targetStopName = "上海体育馆",
            targetOrder = 10,
            startTrackingOrder = 7,
            currentBusOrder = 10,
            currentBusProgress = 0.5f,
            stopsRemaining = 0,
            etaSeconds = 90,
            isBusArrivedAtStop = false
        )

        val notifApproaching = liveNotifier.buildNotification(context, stateApproaching)
        assertNotNull(notifApproaching)
        val title = notifApproaching.extras.getCharSequence("android.title")?.toString().orEmpty()
        val text = notifApproaching.extras.getCharSequence("android.text")?.toString().orEmpty()
        assertTrue("标题应包含线路名", title.contains("49路"))
        assertEquals("上海体育馆：2 分钟 · 即将进站", text)
        assertTrue("正文不应包含剩 0 站", !text.contains("剩 0 站"))
        assertFalse("未停靠不写已进站", text.contains("已进站"))
        assertEquals("即将进站", liveNotifier.shortCriticalTextFor(stateApproaching))

        // 验证到达状态
        val stateArrived = stateApproaching.copy(
            isBusArrivedAtStop = true,
            etaSeconds = 0
        )
        val notifArrived = liveNotifier.buildNotification(context, stateArrived)
        val arrivedText = notifArrived.extras.getCharSequence("android.text")?.toString().orEmpty()
        assertEquals("上海体育馆：已进站，快去上车", arrivedText)
        assertEquals("已进站", liveNotifier.shortCriticalTextFor(stateArrived))
    }

    // ---------------- 分组换乘两阶段 ----------------

    /** 路线追踪（TrackingTarget.Route）的会话 state 带 groupId：到达时阶段词写「目的站」 */
    private fun waitingState() = TrackingSessionState(
        isActive = true,
        lineName = "B612",
        targetStopName = "深大北门",
        targetOrder = 9,
        boardStopName = "科技园",
        boardStopOrder = 5,
        startTrackingOrder = 2,
        currentBusOrder = 3,
        currentBusProgress = 1.0f,
        stopsRemaining = 2,
        etaSeconds = 240,
        legPhase = LegPhase.WAITING_BOARD,
        currentLegIndex = 0,
        totalLegs = 2,
        groupId = "g-route"
    )

    private fun onBoardState() = waitingState().copy(
        legPhase = LegPhase.ON_BOARD,
        startTrackingOrder = 5,
        currentBusOrder = 7,
        currentBusProgress = 1.0f,
        stopsRemaining = 2,
        etaSeconds = 300
    )

    @Test
    fun shortCriticalText_byPhase() {
        // 补「路」后超过 7 字符上限，回退「等车2站」
        assertEquals("等车2站", liveNotifier.shortCriticalTextFor(waitingState()))
        assertEquals("等车2站", liveNotifier.shortCriticalTextFor(waitingState().copy(lineName = "高峰专线12")))
        assertEquals("2站下车", liveNotifier.shortCriticalTextFor(onBoardState()))
        val arrivedTransfer = onBoardState().copy(stopsRemaining = 0, isBusArrivedAtStop = true)
        assertEquals("换乘", liveNotifier.shortCriticalTextFor(arrivedTransfer))
        val arrivedLast = arrivedTransfer.copy(currentLegIndex = 1)
        assertEquals("已进站", liveNotifier.shortCriticalTextFor(arrivedLast))
        listOf(waitingState(), onBoardState(), arrivedTransfer, waitingState().copy(stopsRemaining = 12)).forEach {
            assertTrue(liveNotifier.shortCriticalTextFor(it).length <= 7)
        }
    }

    @Test
    fun buildTexts_waitingBoard() {
        val texts = liveNotifier.buildTexts(waitingState(), nextLineName = "M492")
        assertEquals("B612路 4 分钟到 科技园", texts.title)
        assertEquals("还有 2 站", texts.content)
        assertEquals("第 1/2 程 · 等车", texts.subText)

        val noEta = liveNotifier.buildTexts(waitingState().copy(etaSeconds = -1))
        assertEquals("B612路 还有 2 站到 科技园", noEta.title)
        assertEquals("暂无到站时间", noEta.content)

        val nextStop = liveNotifier.buildTexts(waitingState().copy(stopsRemaining = 0, etaSeconds = 90))
        assertEquals("B612路 2 分钟到 科技园", nextStop.title)
        assertEquals("即将进站", nextStop.content)
        assertEquals("即将进站", liveNotifier.shortCriticalTextFor(waitingState().copy(stopsRemaining = 0, etaSeconds = 90)))

        // 真正停靠才算「已进站」；只有 ETA 进站但未停靠是「即将进站」（见 ArrivalText.stateForSession）
        val arrived = waitingState().copy(stopsRemaining = 0, etaSeconds = 30, isBusArrivedAtStop = true)
        val arrivedTexts = liveNotifier.buildTexts(arrived)
        assertEquals("B612路 已进站 · 科技园", arrivedTexts.title)
        assertEquals("快去上车，上车后点「我已上车」", arrivedTexts.content)
        assertEquals("已进站", liveNotifier.shortCriticalTextFor(arrived))
    }

    @Test
    fun buildTexts_pinnedSingleBus_saysWhichBusAndGetOff() {
        // issue #52：只追一辆车到下车站
        val pinned = TrackingSessionState(
            isActive = true,
            lineName = "614路",
            endStopName = "猴屿乡政府站",
            targetStopName = "长乐职专站",
            targetOrder = 23,
            stopsRemaining = 3,
            etaSeconds = 600,
            legPhase = LegPhase.SINGLE,
            pinnedBusId = "bus-2",
            pinnedPlate = "闽A06303D"
        )
        assertEquals("只追 闽A06303D · 第23站", liveNotifier.buildTexts(pinned).subText)
        val arrived = liveNotifier.buildTexts(pinned.copy(stopsRemaining = 0, isBusArrivedAtStop = true, etaSeconds = 0))
        // 实时下一站就是下车站（stopsRemaining=0）→ 不追加实时站行，标题已经写了「请下车」
        assertEquals("长乐职专站：已进站，请下车", arrived.content)
        // 不指定车时照旧
        assertEquals("候车追踪 · 第23站", liveNotifier.buildTexts(pinned.copy(pinnedBusId = null)).subText)
    }

    @Test
    fun buildTexts_onBoard_withTransferAndRange() {
        // 没锁到实时站名（数据源没给）时不追加实时站行
        val texts = liveNotifier.buildTexts(onBoardState(), nextLineName = "M492")
        assertEquals("还有 2 站在 深大北门 下车", texts.title)
        assertEquals("约 5 分钟 · 下车后换乘 M492路 · 科技园 → 深大北门", texts.content)
        assertEquals("第 1/2 程 · 乘车", texts.subText)

        // 最后一程不写换乘
        val last = liveNotifier.buildTexts(onBoardState().copy(currentLegIndex = 1), nextLineName = null)
        assertFalse(last.content.contains("换乘"))
        assertEquals("第 2/2 程 · 乘车", last.subText)
    }

    @Test
    fun currentStopLine_usesRealtimeNextStopNameAndPhase() {
        // 车在站点 1 刚出站、要在站点 3 下车：实时下一站是「站点2」（不是下车站「深大北门」）
        val riding = onBoardState().copy(
            currentBusOrder = 7,
            stopsRemaining = 2,
            currentBusNextStopName = "站点2",
            currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_ON_WAY
        )
        assertEquals("下一站: 站点2", liveNotifier.currentStopLine(riding))
        assertTrue(liveNotifier.buildTexts(riding).content.endsWith("\n下一站: 站点2"))

        // 逼近站点 2 但没停靠：即将到达（哪怕 ETA 不在进站区间，只要是实时站 IMMINENT）
        val imminent = riding.copy(currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_IMMINENT)
        assertEquals("即将到达: 站点2", liveNotifier.currentStopLine(imminent))
        assertTrue(liveNotifier.buildTexts(imminent).content.endsWith("\n即将到达: 站点2"))

        // 已停靠站点 2：本站
        val stopped = riding.copy(currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_STOPPED)
        assertEquals("本站: 站点2", liveNotifier.currentStopLine(stopped))
        assertTrue(liveNotifier.buildTexts(stopped).content.endsWith("\n本站: 站点2"))

        // 过了站点 2：实时下一站换成站点 3
        val passed = riding.copy(currentBusNextStopName = "站点3")
        assertEquals("下一站: 站点3", liveNotifier.currentStopLine(passed))
    }

    @Test
    fun currentStopLine_appendsDistanceForOnWayAndImminentButNotStopped() {
        // 「下一站 / 即将到达」站名后用 · 带出剩余距离；「本站」已停靠不带距离
        val riding = onBoardState().copy(
            stopsRemaining = 2,
            currentBusNextStopName = "站点2",
            currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_ON_WAY,
            currentBusNextStopDistanceMeters = 320
        )
        assertEquals("下一站: 站点2 · 320米", liveNotifier.currentStopLine(riding))
        // 首帧即点亮信息段；阶段词进左侧图标，胶囊文字位只留纯站名，不带距离
        liveNotifier.resetCapsuleInfoWindows()
        liveNotifier.capsuleClock = { 1_000L }
        assertEquals("站点2", liveNotifier.shortCriticalTextFor(riding))

        val imminent = riding.copy(currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_IMMINENT,
            currentBusNextStopDistanceMeters = 80)
        assertEquals("即将到达: 站点2 · 80米", liveNotifier.currentStopLine(imminent))

        // 本站：距离字段即使有值也不显示
        val stopped = riding.copy(currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_STOPPED,
            currentBusNextStopDistanceMeters = 5)
        assertEquals("本站: 站点2", liveNotifier.currentStopLine(stopped))

        // 数据源没给距离：只显示站名，不带分隔符
        assertEquals("下一站: 站点2",
            liveNotifier.currentStopLine(riding.copy(currentBusNextStopDistanceMeters = null)))
        assertEquals("下一站: 站点2",
            liveNotifier.currentStopLine(riding.copy(currentBusNextStopDistanceMeters = 0)))
    }

    @Test
    fun capsuleWindow_distanceRefreshDoesNotResetButStateChangeDoes() {
        val hold = LiveProgressNotifier.CAPSULE_INFO_HOLD_MILLIS
        val riding = onBoardState().copy(
            stopsRemaining = 2,
            currentBusNextStopName = "站点2",
            currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_ON_WAY,
            currentBusNextStopDistanceMeters = 500
        )

        liveNotifier.capsuleClock = { 1_000L }
        assertEquals("站点2", liveNotifier.shortCriticalTextFor(riding))
        // 距离刷新（签名不变）：胶囊不显示距离，文案不变，也不重新点亮窗口
        liveNotifier.capsuleClock = { 1_000L + 5_000L }
        assertEquals("站点2",
            liveNotifier.shortCriticalTextFor(riding.copy(currentBusNextStopDistanceMeters = 180)))
        // 窗口仍按首次点亮计时，到点即回归
        liveNotifier.capsuleClock = { 1_000L + hold }
        assertEquals("2站下车", liveNotifier.shortCriticalTextFor(riding))

        // 车辆状态变化（阶段变 即将到达）即使上一轮窗口还在，也立即刷新并重算 15 秒
        liveNotifier.capsuleClock = { 100_000L }
        val imminent = riding.copy(currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_IMMINENT,
            currentBusNextStopDistanceMeters = 60)
        assertEquals("站点2", liveNotifier.shortCriticalTextFor(imminent))
        liveNotifier.capsuleClock = { 100_000L + hold - 1 }
        assertEquals("站点2", liveNotifier.shortCriticalTextFor(imminent))
    }

    @Test
    fun capsuleMarquee_shortTextUnchanged_andWrapsAtEnd() {
        val step = LiveProgressNotifier.CAPSULE_MARQUEE_STEP_MILLIS
        // 短文案原样返回，不逐帧滚
        assertEquals("站点2", liveNotifier.capsuleMarquee("站点2", 5 * step))

        // 长站名：循环串 = 站名 + 两个空格，窗口在其上环形取字符，全程连续滚动不跳变。
        // 窗口按可见字计数：空格只分隔不占名额，含空格时多补字把胶囊宽度撑住（始终 8 个可见字）。
        // 第 8 个可见字故意给系统截断变暗显示一半，暗示后面还有字（不追求看全这一字）。
        // name 8 字 → loop = "中山公园地铁站北  "（10 字符）
        val name = "中山公园地铁站北"
        assertEquals("中山公园地铁站北", liveNotifier.capsuleMarquee(name, 0))
        assertEquals("山公园地铁站北  中", liveNotifier.capsuleMarquee(name, step))
        // 滚过站名尾部进入两个空格分隔区：窗口含空格，多补字保持尺寸（首尾之间隔两个空格）
        assertEquals("公园地铁站北  中山", liveNotifier.capsuleMarquee(name, 2 * step))
        assertEquals("园地铁站北  中山公", liveNotifier.capsuleMarquee(name, 3 * step))
        assertEquals("地铁站北  中山公园", liveNotifier.capsuleMarquee(name, 4 * step))
        // 绕完一圈（cycle=10）回到起点，验证连续循环
        assertEquals("中山公园地铁站北", liveNotifier.capsuleMarquee(name, 10 * step))
        (0..20).forEach { i ->
            val w = liveNotifier.capsuleMarquee(name, i * step)
            assertEquals(8, w.count { it != ' ' }) // 任何一帧都有 8 个可见字，胶囊尺寸恒定
            assertTrue(w.length in 8..10)          // 含空格时多显示 1~2 字符补位
        }
    }

    @Test
    fun capsuleMarquee_narrowPunctuationDoesNotConsumeVisibleSlots() {
        val step = LiveProgressNotifier.CAPSULE_MARQUEE_STEP_MILLIS
        // 英文括号等半角标点和空格一样是窄分隔符，不占 8 个可见字名额，窗口会多显示它们来撑住尺寸
        val name = "中山公园(南)地铁站" // 10 字符，含 2 个英文括号
        assertEquals("中山公园(南)地铁站", liveNotifier.capsuleMarquee(name, 0))
        assertEquals("公园(南)地铁站  中山", liveNotifier.capsuleMarquee(name, 2 * step))
        (0..12).forEach { i ->
            val w = liveNotifier.capsuleMarquee(name, i * step)
            // 剔除窄分隔符（空格 + ASCII 标点）后恰好 8 个可见字
            assertEquals(8, w.count { !(it.code in 0x20..0x7E && !it.isLetterOrDigit()) })
        }
    }

    @Test
    fun capsuleLongStopName_scrollsWithinWindowAndRevertsAfter15s() {
        val hold = LiveProgressNotifier.CAPSULE_INFO_HOLD_MILLIS
        val step = LiveProgressNotifier.CAPSULE_MARQUEE_STEP_MILLIS
        val riding = onBoardState().copy(
            stopsRemaining = 2,
            currentBusNextStopName = "中山公园地铁站北",
            currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_ON_WAY
        )
        liveNotifier.resetCapsuleInfoWindows()
        liveNotifier.capsuleClock = { 10_000L }
        val first = liveNotifier.shortCriticalTextFor(riding)
        assertEquals("中山公园地铁站北", first)
        // 长站名每 tick 都要重发，滚动窗口逐帧前移
        assertTrue(liveNotifier.capsuleNeedsRerender(riding))
        liveNotifier.capsuleClock = { 10_000L + step }
        val second = liveNotifier.shortCriticalTextFor(riding)
        assertNotEquals(first, second)
        assertEquals("山公园地铁站北  中", second)
        // 到点仍回归正常文案，滚动不拖住 15 秒窗口
        liveNotifier.capsuleClock = { 10_000L + hold }
        assertEquals("2站下车", liveNotifier.shortCriticalTextFor(riding))
        assertFalse(liveNotifier.capsuleNeedsRerender(riding))
    }

    @Test
    fun capsulePhaseIcon_tracksPhaseWord_andClearsAfterWindow() {
        val hold = LiveProgressNotifier.CAPSULE_INFO_HOLD_MILLIS
        val riding = onBoardState().copy(
            stopsRemaining = 2,
            currentBusNextStopName = "站点2",
            currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_ON_WAY
        )
        // 用假 painter 记录最后一次画图标的文字；返回真 IconCompat 以便 buildNotification 正常构建
        val painted = mutableListOf<String>()
        val fakeIcon = androidx.core.graphics.drawable.IconCompat.createWithBitmap(
            android.graphics.Bitmap.createBitmap(2, 2, android.graphics.Bitmap.Config.ARGB_8888)
        )
        liveNotifier.phaseIconPainter = { _, _, word ->
            painted.add(word)
            fakeIcon
        }
        try {
            liveNotifier.resetCapsuleInfoWindows()
            liveNotifier.capsuleClock = { 1_000L }
            // 信息段：先渲染点亮窗口，再取阶段词（下一站）
            assertEquals("站点2", liveNotifier.shortCriticalTextFor(riding))
            assertEquals("下一站", liveNotifier.capsulePhaseWord(riding))
            var notification = liveNotifier.buildNotification(context, riding)
            assertNotNull(notification.smallIcon)
            // 大通知与胶囊共用同一个带阶段词的 smallIcon：painted 记到「下一站」，且不再设 largeIcon，
            // 通知左侧就是这一个阶段词位图，右侧不应再多出一个纯 App 图标。
            assertEquals(listOf("下一站"), painted)
            assertNull(notification.largeIcon)

            // 即将到达：阶段切换，图标文字跟着变
            liveNotifier.capsuleClock = { 2_000L }
            val imminent = riding.copy(currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_IMMINENT)
            assertEquals("站点2", liveNotifier.shortCriticalTextFor(imminent))
            assertEquals("即将到达", liveNotifier.capsulePhaseWord(imminent))

            // 已停靠：本站
            val stopped = riding.copy(currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_STOPPED)
            assertEquals("站点2", liveNotifier.shortCriticalTextFor(stopped))
            assertEquals("本站", liveNotifier.capsulePhaseWord(stopped))

            // 窗口到期：胶囊回归「x 站下车」，阶段词清空 → smallIcon 回退纯图标（painter 不再被调用）
            // 注意上面 stopped 在 2_000L 重新点亮过，到期基准取最后一次点亮时刻；
            // 且必须用同一 signature（stopped）渲染，否则 riding 的阶段不同会被当成新事件重新点亮
            painted.clear()
            liveNotifier.capsuleClock = { 2_000L + hold }
            assertEquals("2站下车", liveNotifier.shortCriticalTextFor(stopped))
            assertNull(liveNotifier.capsulePhaseWord(stopped))
            notification = liveNotifier.buildNotification(context, stopped)
            assertTrue(painted.isEmpty())
        } finally {
            liveNotifier.resetPhaseIconPainter()
        }
    }

    @Test
    fun phaseIconTextSize_leftStageWordComparableToRightStationName() {
        // 左侧阶段词画在图标位 bitmap 里，系统按高度等比缩放；字号须占到 bitmap 高度的约 0.55 以上，
        // 视觉上才和右侧由系统正文字号渲染的站名接近（此前 3 字 80/200=0.4，明显偏小）
        val iconSize = 200f // paintPhaseIcon 的 bitmap 高度，系统按此等比缩放
        assertTrue(liveNotifier.phaseIconTextSize(3) / iconSize >= 0.55f) // 下一站
        assertTrue(liveNotifier.phaseIconTextSize(2) / iconSize >= 0.55f) // 本站
        assertTrue(liveNotifier.phaseIconTextSize(4) / iconSize >= 0.45f) // 即将到达（4 字略收）
        // 字越少字号越大，逐级递减
        assertTrue(liveNotifier.phaseIconTextSize(2) > liveNotifier.phaseIconTextSize(3))
        assertTrue(liveNotifier.phaseIconTextSize(3) > liveNotifier.phaseIconTextSize(4))
    }

    @Test
    fun currentStopLine_hidesWhenNextStopIsDropStopOrNoName() {
        // 实时下一站就是下车站（stopsRemaining<=0）：标题已写「下一站 X 准备下车」，隐藏这一行
        val atDrop = onBoardState().copy(
            stopsRemaining = 0,
            etaSeconds = 90,
            currentBusNextStopName = "深大北门",
            currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_IMMINENT
        )
        assertNull(liveNotifier.currentStopLine(atDrop))
        assertFalse(liveNotifier.buildTexts(atDrop).content.contains("即将到达: 深大北门"))

        // 已到站停靠：同样隐藏
        val arrived = atDrop.copy(stopsRemaining = 0, isBusArrivedAtStop = true, etaSeconds = 0,
            currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_STOPPED)
        assertNull(liveNotifier.currentStopLine(arrived))

        // 没实时站名 / 没数据不追加
        assertNull(liveNotifier.currentStopLine(onBoardState().copy(currentBusNextStopName = "", stopsRemaining = 2)))
        assertNull(liveNotifier.currentStopLine(onBoardState().copy(stopsRemaining = -1, currentBusNextStopName = "站点2")))
    }

    @Test
    fun shortCriticalText_realtimeInfoWindow_eventDrivenAndRevertsAfter15s() {
        val hold = LiveProgressNotifier.CAPSULE_INFO_HOLD_MILLIS
        val riding = onBoardState().copy(
            stopsRemaining = 2,
            currentBusNextStopName = "站点2",
            currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_ON_WAY
        )

        // ① 刚显示实时通知（首次）→ 点亮信息段，保留 15 秒；阶段词进图标，文字位只留纯站名
        liveNotifier.capsuleClock = { 1_000L }
        assertEquals("站点2", liveNotifier.shortCriticalTextFor(riding))
        assertEquals("站点2", liveNotifier.shortCriticalTextFor(riding)) // 窗口内重复渲染不续期
        liveNotifier.capsuleClock = { 1_000L + hold - 1 }
        assertEquals("站点2", liveNotifier.shortCriticalTextFor(riding)) // 到点前仍是信息

        // 到点那一刻、渲染之前：ticker 应判定需要重发一次（类别即将翻转）
        liveNotifier.capsuleClock = { 1_000L + hold }
        assertTrue(liveNotifier.capsuleNeedsRerender(riding))
        // ② 15 秒到点（签名不变）→ 回归正常文案「x 站下车」，之后不再重发
        assertEquals("2站下车", liveNotifier.shortCriticalTextFor(riding))
        assertFalse(liveNotifier.capsuleNeedsRerender(riding))

        // ③ 下一站变化（站名变）→ 重新点亮 15 秒
        liveNotifier.capsuleClock = { 50_000L }
        val moved = riding.copy(currentBusNextStopName = "站点3")
        assertEquals("站点3", liveNotifier.shortCriticalTextFor(moved))
        // ④ 即将到站（阶段变）→ 重新点亮，阶段词改由左侧图标承载，文字位仍是站名
        val imminent = moved.copy(currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_IMMINENT)
        assertEquals("站点3", liveNotifier.shortCriticalTextFor(imminent))
        // ⑤ 已到站（阶段变）→ 重新点亮
        val stopped = moved.copy(currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_STOPPED)
        assertEquals("站点3", liveNotifier.shortCriticalTextFor(stopped))
        // 到点后再次回归
        liveNotifier.capsuleClock = { 50_000L + hold }
        assertTrue(liveNotifier.capsuleNeedsRerender(stopped))
        assertEquals("2站下车", liveNotifier.shortCriticalTextFor(stopped))

        // ⑥ 下一站就是下车站 → 进入到达段，左侧 icon 为「目的站」（路线追踪），右侧收紧为「即将进站」（未事实停靠）
        val atDrop = riding.copy(stopsRemaining = 0, currentBusNextStopName = "深大北门")
        assertFalse(liveNotifier.capsuleRotating(atDrop))
        assertEquals("即将进站", liveNotifier.shortCriticalTextFor(atDrop))
        assertEquals("目的站", liveNotifier.capsulePhaseWord(atDrop))

        // 只追一辆车（SINGLE + pinnedBus）：首次点亮 → 到点回归「剩 x 站」
        liveNotifier.resetCapsuleInfoWindows()
        val pinned = TrackingSessionState(
            isActive = true, legPhase = LegPhase.SINGLE, pinnedBusId = "b1",
            stopsRemaining = 3, currentBusNextStopName = "站点5",
            currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_ON_WAY
        )
        assertTrue(liveNotifier.capsuleRotating(pinned))
        liveNotifier.capsuleClock = { 10_000L }
        assertEquals("站点5", liveNotifier.shortCriticalTextFor(pinned))
        liveNotifier.capsuleClock = { 10_000L + hold }
        assertEquals("剩3站", liveNotifier.shortCriticalTextFor(pinned))

        // 等车阶段不使用实时站名，保持原有短文案
        val waiting = waitingState().copy(currentBusNextStopName = "站点2")
        assertFalse(liveNotifier.capsuleRotating(waiting))
        assertEquals("等车2站", liveNotifier.shortCriticalTextFor(waiting))
    }

    @Test
    fun notificationActions_byPhase() {
        val waiting = liveNotifier.notificationActions(waitingState())
        assertEquals(listOf("我已上车", "提前2站提醒", "结束"), waiting.map { it.label })
        assertEquals(TrackingActionReceiver.ACTION_CONFIRM_BOARDED, waiting.first().intentAction)

        val onBoard = liveNotifier.notificationActions(onBoardState())
        assertEquals(listOf("跳到下一程", "结束"), onBoard.map { it.label })
        assertEquals(TrackingActionReceiver.ACTION_NEXT_LEG, onBoard.first().intentAction)

        val onBoardLast = liveNotifier.notificationActions(onBoardState().copy(currentLegIndex = 1))
        assertEquals(listOf("结束"), onBoardLast.map { it.label })

        val single = liveNotifier.notificationActions(TrackingSessionState(isActive = true))
        assertEquals(listOf("提前2站提醒(切换)", "结束追踪"), single.map { it.label })
    }

    @Test
    fun waypointPaused_notificationShowsContinueAndTitle() {
        val paused = onBoardState().copy(pausedAtWaypoint = "科技园")
        val actions = liveNotifier.notificationActions(paused)
        assertEquals(listOf("继续", "结束"), actions.map { it.label })
        assertEquals(TrackingActionReceiver.ACTION_CONTINUE_VIA, actions.first().intentAction)

        val texts = liveNotifier.buildTexts(paused)
        assertEquals("已到途经点 科技园", texts.title)
        assertTrue(texts.content.contains("继续"))
        assertEquals("途经点", texts.shortCriticalText)
        assertEquals("途经点", liveNotifier.shortCriticalTextFor(paused))
    }

    @Test
    fun metroPaused_notificationShowsContinueAndTitle() {
        val paused = onBoardState().copy(pausedAtMetro = "地铁1号线")
        val actions = liveNotifier.notificationActions(paused)
        assertEquals(listOf("继续", "结束"), actions.map { it.label })
        assertEquals(TrackingActionReceiver.ACTION_CONTINUE_VIA, actions.first().intentAction)

        val texts = liveNotifier.buildTexts(paused)
        assertEquals("地铁1号线 地铁段 · 暂无法追踪", texts.title)
        assertTrue(texts.content.contains("继续"))
        assertEquals("地铁段", texts.shortCriticalText)
        assertEquals("地铁段", liveNotifier.shortCriticalTextFor(paused))
    }

    @Test
    fun progressRange_followsPhase() {
        // 等车：选中车辆时所在站(2) → 上车站(5)，共 3 个站间；车停在第 3 站、剩 2 站 → 1/3
        assertEquals(2 to 5, liveNotifier.progressRangeOf(waitingState()))
        assertEquals(100, liveNotifier.calculateCurrentProgress(waitingState()))
        // 乘车：上车站(5) → 下车站(9)，共 4 个站间；车停在第 7 站、剩 2 站 → 2/4
        assertEquals(5 to 9, liveNotifier.progressRangeOf(onBoardState()))
        assertEquals(200, liveNotifier.calculateCurrentProgress(onBoardState()))
    }

    @Test
    fun buildNotification_onBoard_keepsProgressStyleAndPhaseActions() {
        val notification = liveNotifier.buildNotification(context, onBoardState(), nextLineName = "M492")
        assertEquals("还有 2 站在 深大北门 下车", notification.extras.getCharSequence("android.title")?.toString())
        assertEquals("第 1/2 程 · 乘车", notification.extras.getCharSequence("android.subText")?.toString())
        assertEquals(listOf("跳到下一程", "结束"), notification.actions.map { it.title.toString() })
        assertEquals(400, notification.extras.getInt("android.progressMax"))
        assertEquals(200, notification.extras.getInt("android.progress"))
    }

    // ---------------------------------------------------------------- 一起等（第 15 步）

    private fun watched(id: String, name: String, eta: Int = -1, stops: Int = -1, busId: String? = "b-$id", arrived: Boolean = false) =
        WatchedLine(
            line = WatchLine(lineId = id, lineName = name, stopOrder = 5),
            busId = busId,
            stopsRemaining = stops,
            etaSeconds = eta,
            isArrived = arrived,
            hasData = true
        )

    private fun watchWaitingState() = TrackingSessionState(
        isActive = true,
        lineId = "L1",
        lineName = "325",
        legPhase = LegPhase.WAITING_BOARD,
        boardStopOrder = 5,
        boardStopName = "科技园站",
        targetStopName = "科技园站",
        targetOrder = 5,
        startTrackingOrder = 2,
        currentBusId = "b-L1",
        currentBusOrder = 3,
        stopsRemaining = 2,
        etaSeconds = 240
    )

    private val threeLines = LiveProgressNotifier.WatchNotice(
        lines = listOf(
            watched("L1", "325", eta = 240, stops = 2),
            watched("L2", "M194", eta = 540, stops = 4),
            watched("L3", "19", eta = 900, stops = 7)
        ),
        boardChoice = null
    )

    @Test
    fun watchTogether_waiting_titleIsFastest_contentNamesOnlySecondLine() {
        val notification = liveNotifier.buildNotification(context, watchWaitingState(), watch = threeLines)
        assertEquals("325路 4 分钟到 科技园站", notification.extras.getCharSequence("android.title")?.toString())
        val content = notification.extras.getCharSequence("android.text")?.toString().orEmpty()
        assertTrue(content, content.endsWith("M194路 9 分钟"))
        // R6：只写前 2 条
        assertFalse(content, content.contains("19 "))
        assertEquals("一起等 3 条", notification.extras.getCharSequence("android.subText")?.toString())
        assertEquals(listOf("我上车了", "乘车码", "结束"), notification.actions.map { it.title.toString() })
    }

    @Test
    fun watchTogether_actions_transitCodeOpensApp_otherButtonsBroadcast() {
        val waiting = liveNotifier.watchNotificationActions(watchWaitingState())
        assertEquals(TrackingActionReceiver.ACTION_CONFIRM_BOARDED, waiting[0].intentAction)
        assertTrue(waiting[1].opensTransitCode)
        assertEquals(TrackingActionReceiver.ACTION_STOP_TRACKING, waiting[2].intentAction)

        val riding = liveNotifier.watchNotificationActions(watchWaitingState().copy(legPhase = LegPhase.ON_BOARD))
        assertEquals(listOf("乘车码", "结束"), riding.map { it.label })

        val notification = liveNotifier.buildNotification(context, watchWaitingState(), watch = threeLines)
        val transitCode = notification.actions[1].actionIntent
        val intent = org.robolectric.Shadows.shadowOf(transitCode).savedIntent
        // 第 18 步：发 trackr://transit-code 链接（不再用 OPEN_TRANSIT_CODE action），显式指向 MainActivity
        assertEquals(android.content.Intent.ACTION_VIEW, intent.action)
        assertTrue(intent.dataString, intent.dataString.orEmpty().startsWith("trackr://transit-code?provider="))
        assertEquals("com.trackr.MainActivity", intent.component?.className)
        assertTrue(org.robolectric.Shadows.shadowOf(transitCode).isActivityIntent)
    }

    @Test
    fun watchTogether_boardChoice_andOnBoardTexts() {
        val choice = LiveProgressNotifier.WatchNotice(
            lines = threeLines.lines,
            boardChoice = BoardChoice(
                options = listOf(
                    BoardOption(lineId = "L1", lineName = "325", busId = "a"),
                    BoardOption(lineId = "L2", lineName = "M194", busId = "b")
                ),
                sinceMillis = 0L
            )
        )
        val texts = liveNotifier.buildWatchTexts(watchWaitingState(), choice)
        assertEquals("325路、M194路 都在 科技园站", texts.title)
        assertTrue(texts.content.contains("上了哪辆"))

        val onBoard = watchWaitingState().copy(
            legPhase = LegPhase.ON_BOARD,
            lockedBusId = "a",
            targetOrder = 12,
            targetStopName = "白石洲",
            stopsRemaining = 6,
            etaSeconds = -1
        )
        val riding = liveNotifier.buildWatchTexts(onBoard, LiveProgressNotifier.WatchNotice(emptyList(), null))
        assertEquals("已上 325路", riding.title)
        // 没有实时下一站名时不追加实时站行
        assertEquals("还有 6 站到终点 白石洲", riding.content)
    }

    @Test
    fun watchTogether_boardChoice_tapOpensChooseBoardedBusLink() {
        val pending = LiveProgressNotifier.WatchNotice(
            lines = threeLines.lines,
            boardChoice = BoardChoice(
                options = listOf(
                    BoardOption(lineId = "L1", lineName = "325", busId = "a"),
                    BoardOption(lineId = "L2", lineName = "M194", busId = "b")
                ),
                sinceMillis = 0L
            ),
            sessionId = "s-1"
        )
        val notification = liveNotifier.buildNotification(context, watchWaitingState(), watch = pending)
        val tap = org.robolectric.Shadows.shadowOf(notification.contentIntent).savedIntent
        assertEquals(android.content.Intent.ACTION_VIEW, tap.action)
        assertEquals("trackr://tracking/board?session=s-1", tap.dataString)
        assertEquals("com.trackr.MainActivity", tap.component?.className)

        // 没有待选：点通知照旧只拉起 App，不带链接
        val plain = liveNotifier.buildNotification(context, watchWaitingState(), watch = threeLines.copy(sessionId = "s-1"))
        assertNull(org.robolectric.Shadows.shadowOf(plain.contentIntent).savedIntent.data)
    }

    @Test
    fun watchTogether_lineShortTexts() {
        assertEquals("M194路 9 分钟", liveNotifier.watchLineShort(watched("L2", "M194", eta = 540, stops = 4)))
        assertEquals("M194路 3 站", liveNotifier.watchLineShort(watched("L2", "M194", stops = 3)))
        assertEquals("M194路 已进站", liveNotifier.watchLineShort(watched("L2", "M194", stops = 0, arrived = true)))
        assertEquals("M194路 暂无来车", liveNotifier.watchLineShort(watched("L2", "M194", busId = null)))
    }

    // D3：锁屏可见性。直接建实例，不走 object 转发
    private fun notifierWithLockScreen(setting: () -> Boolean) = LiveProgressNotifier(
        liveNotificationSetting = { true },
        nextLegLineNameOf = { null },
        showOnLockScreenSetting = setting
    )

    @Test
    fun buildNotification_lockScreenOn_isPublicWithoutPublicVersion() {
        val notification = notifierWithLockScreen { true }.buildNotification(context, onBoardState(), nextLineName = null)
        assertEquals(Notification.VISIBILITY_PUBLIC, notification.visibility)
        assertNull(notification.publicVersion)
    }

    @Test
    fun buildNotification_lockScreenOff_isPrivateWithRedactedPublicVersion() {
        val notification = notifierWithLockScreen { false }.buildNotification(context, onBoardState(), nextLineName = "M492")
        assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)

        val public = notification.publicVersion
        assertNotNull(public)
        val title = public!!.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        assertEquals("追客 · 追踪中", title)
        assertNull(public.extras.getCharSequence(Notification.EXTRA_TEXT))
        assertTrue(public.actions.isNullOrEmpty())
        // 完整版照旧
        assertEquals("还有 2 站在 深大北门 下车", notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
    }

    @Test
    fun buildNotification_lockScreenSettingThrows_fallsBackToPublic() {
        val notification = notifierWithLockScreen { error("读不到设置") }
            .buildNotification(context, onBoardState(), nextLineName = null)
        assertEquals(Notification.VISIBILITY_PUBLIC, notification.visibility)
        assertNull(notification.publicVersion)
    }

    // ---------------- 到达段四阶段显示口径（最终已进站收紧）----------------

    /** 路线追踪乘车、最后一程、剩 0 站：到达段，左侧 icon 内嵌「目的站」 */
    private fun targetStopRiding() = onBoardState().copy(
        legPhase = LegPhase.ON_BOARD,
        currentLegIndex = 1,
        totalLegs = 2,
        stopsRemaining = 0,
        currentBusOrder = 9,
        currentBusNextStopName = "深大北门"
    )

    @Test
    fun targetStopSegment_leftIconAlwaysTargetStop_rightTextByStopFact() {
        val approaching = targetStopRiding().copy(etaSeconds = 30, isBusArrivedAtStop = false)
        // 进站区域但未事实停靠：左 icon「目的站」（路线追踪），右「即将进站」
        assertEquals("目的站", liveNotifier.capsulePhaseWord(approaching))
        assertEquals("即将进站", liveNotifier.shortCriticalTextFor(approaching))

        // 事实停靠：左 icon 仍「目的站」，右「已进站」
        val stopped = approaching.copy(isBusArrivedAtStop = true, etaSeconds = 0)
        assertEquals("目的站", liveNotifier.capsulePhaseWord(stopped))
        assertEquals("已进站", liveNotifier.shortCriticalTextFor(stopped))

        // 到达段不走 15s 实时站窗口：任何时刻点都是同一口径
        val hold = LiveProgressNotifier.CAPSULE_INFO_HOLD_MILLIS
        liveNotifier.resetCapsuleInfoWindows()
        liveNotifier.capsuleClock = { 10_000L }
        assertEquals("目的站", liveNotifier.capsulePhaseWord(approaching))
        liveNotifier.capsuleClock = { 10_000L + hold }
        assertEquals("目的站", liveNotifier.capsulePhaseWord(approaching))
        assertEquals("即将进站", liveNotifier.shortCriticalTextFor(approaching))
    }

    @Test
    fun targetStopSegment_leftIconIsPaintedIntoSmallIcon() {
        val painted = mutableListOf<String>()
        val fakeIcon = androidx.core.graphics.drawable.IconCompat.createWithBitmap(
            android.graphics.Bitmap.createBitmap(2, 2, android.graphics.Bitmap.Config.ARGB_8888)
        )
        liveNotifier.phaseIconPainter = { _, _, word -> painted.add(word); fakeIcon }
        try {
            val approaching = targetStopRiding().copy(etaSeconds = 30, isBusArrivedAtStop = false)
            liveNotifier.resetCapsuleInfoWindows()
            val notification = liveNotifier.buildNotification(context, approaching)
            assertNotNull(notification.smallIcon)
            // 路线追踪到达段画进 smallIcon 的文字是「目的站」，不是「目标站」/下一站/即将到达/本站
            assertEquals(listOf("目的站"), painted)
        } finally {
            liveNotifier.resetPhaseIconPainter()
        }
    }

    @Test
    fun targetStopSegment_byTrackingSource_routeUsesDestination_othersKeepTargetStop() {
        // 路线追踪（state 带 groupId）到达 → 「目的站」
        val routeStopped = targetStopRiding().copy(isBusArrivedAtStop = true, etaSeconds = 0)
        assertEquals("目的站", liveNotifier.capsulePhaseWord(routeStopped))

        // 站点追踪：站点详情「一起等」上车后只追坐上的那辆（ON_BOARD，无 groupId）→ 仍「目标站」
        val watchStopped = watchWaitingState().copy(
            legPhase = LegPhase.ON_BOARD,
            lockedBusId = "b-L1",
            targetStopName = "白石洲",
            targetOrder = 12,
            stopsRemaining = 0,
            isBusArrivedAtStop = true,
            etaSeconds = 0
        )
        assertEquals("目标站", liveNotifier.capsulePhaseWord(watchStopped))
        assertEquals("已进站", liveNotifier.shortCriticalTextFor(watchStopped))

        // 线路页追踪「追这辆车」（SINGLE + pinnedBus，无 groupId）到达 → 仍「目标站」
        val pinnedStopped = TrackingSessionState(
            isActive = true,
            lineName = "614路",
            legPhase = LegPhase.SINGLE,
            pinnedBusId = "b1",
            targetStopName = "长乐职专站",
            targetOrder = 23,
            startTrackingOrder = 20,
            stopsRemaining = 0,
            isBusArrivedAtStop = true,
            etaSeconds = 0
        )
        assertEquals("目标站", liveNotifier.capsulePhaseWord(pinnedStopped))

        // 线路页「追踪这班车」（非锁定单车的 SINGLE）到达不显示阶段词，和原来一致
        val lineStopped = pinnedStopped.copy(pinnedBusId = null)
        assertNull(liveNotifier.capsulePhaseWord(lineStopped))

        // 页面画进 smallIcon 的也是同一套：站点追踪「目标站」
        val painted = mutableListOf<String>()
        val fakeIcon = androidx.core.graphics.drawable.IconCompat.createWithBitmap(
            android.graphics.Bitmap.createBitmap(2, 2, android.graphics.Bitmap.Config.ARGB_8888)
        )
        liveNotifier.phaseIconPainter = { _, _, word -> painted.add(word); fakeIcon }
        try {
            liveNotifier.resetCapsuleInfoWindows()
            liveNotifier.buildNotification(context, watchStopped, watch = threeLines)
            assertEquals(listOf("目标站"), painted)
        } finally {
            liveNotifier.resetPhaseIconPainter()
        }
    }

    @Test
    fun nextStopIsTargetStop_windowRevertsToBoardingOrApproachingWord() {
        val hold = LiveProgressNotifier.CAPSULE_INFO_HOLD_MILLIS
        // 下一站就是目标站（路线追踪 ON_BOARD）：15s 窗口内显示实时站名，收窄后右侧「准备下车」
        val riding = onBoardState().copy(
            stopsRemaining = 1,
            currentBusNextStopName = "深大北门",
            currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_ON_WAY,
            etaSeconds = 300,
            currentLegIndex = 1,
            totalLegs = 2
        )
        liveNotifier.resetCapsuleInfoWindows()
        liveNotifier.capsuleClock = { 20_000L }
        assertEquals("深大北门", liveNotifier.shortCriticalTextFor(riding))
        assertEquals("下一站", liveNotifier.capsulePhaseWord(riding))
        liveNotifier.capsuleClock = { 20_000L + hold }
        assertEquals("准备下车", liveNotifier.shortCriticalTextFor(riding))
        assertNull(liveNotifier.capsulePhaseWord(riding))

        // 车辆追踪（SINGLE + pinnedBus）：窗口收窄后右侧「即将到达」
        val pinned = TrackingSessionState(
            isActive = true,
            lineName = "614路",
            legPhase = LegPhase.SINGLE,
            pinnedBusId = "b1",
            targetStopName = "长乐职专站",
            targetOrder = 23,
            startTrackingOrder = 20,
            stopsRemaining = 1,
            etaSeconds = 300,
            currentBusNextStopName = "长乐职专站",
            currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_ON_WAY
        )
        liveNotifier.resetCapsuleInfoWindows()
        liveNotifier.capsuleClock = { 40_000L }
        assertEquals("长乐职专站", liveNotifier.shortCriticalTextFor(pinned))
        liveNotifier.capsuleClock = { 40_000L + hold }
        assertEquals("即将到达", liveNotifier.shortCriticalTextFor(pinned))
    }

    @Test
    fun waitingBoard_targetStopSegmentNeverShowsTargetStopWord() {
        // 等车阶段即便剩 0 站，也不显示「目标站」字样，左侧 icon 回退默认（capsulePhaseWord=null）
        val waiting = waitingState().copy(stopsRemaining = 0, etaSeconds = 30, isBusArrivedAtStop = false)
        assertNull(liveNotifier.capsulePhaseWord(waiting))
        assertEquals("即将进站", liveNotifier.shortCriticalTextFor(waiting))

        val arrived = waiting.copy(isBusArrivedAtStop = true, etaSeconds = 0)
        assertNull(liveNotifier.capsulePhaseWord(arrived))
        assertEquals("已进站", liveNotifier.shortCriticalTextFor(arrived))
    }

    @Test
    fun targetStopSegment_bodyTextUsesFactualArrival() {
        // 正文口径与胶囊一致：未事实停靠不写「到了」，事实停靠才写「请下车」
        val approaching = targetStopRiding().copy(etaSeconds = 30, isBusArrivedAtStop = false)
        val approachingTexts = liveNotifier.buildTexts(approaching, nextLineName = null)
        assertFalse(approachingTexts.title.contains("请下车"))
        assertTrue(approachingTexts.title.contains("深大北门"))

        val stopped = approaching.copy(isBusArrivedAtStop = true, etaSeconds = 0)
        val stoppedTexts = liveNotifier.buildTexts(stopped, nextLineName = null)
        assertTrue(stoppedTexts.title.contains("请下车"))
    }

    // ---------------- 展开态镜像 smallIcon 的阶段词段 ----------------

    /** 乘车、窗口内的实时信息段 state（带完整实时站名与距离） */
    private fun windowRiding(stopName: String, name: String = "深大北门") = onBoardState().copy(
        stopsRemaining = 2,
        currentBusNextStopName = name,
        currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_ON_WAY,
        currentBusNextStopDistanceMeters = 320,
        targetStopName = stopName,
        boardStopName = "科技园",
        etaSeconds = 300
    )

    @Test
    fun expandedMirrorsCapsule_whenPhaseWordAttached() {
        val hold = LiveProgressNotifier.CAPSULE_INFO_HOLD_MILLIS
        val riding = windowRiding("深大北门", name = "站点2")
        liveNotifier.resetCapsuleInfoWindows()
        liveNotifier.capsuleClock = { 10_000L }

        // 先点亮 15s 窗口（buildNotification 内部会先 buildTexts→shortCriticalTextFor 推进窗口）
        val notif = liveNotifier.buildNotification(context, riding, nextLineName = null)
        assertEquals("下一站", liveNotifier.capsulePhaseWord(riding))
        val title = notif.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = notif.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        // 大标题 = 带阶段前缀的完整站名（下一站→前方是 X），不是纯站名也不是滚动窗口
        assertEquals("前方是 站点2", title)
        // 原大标题退居正文第一行
        assertTrue(text.startsWith("还有 2 站在 深大北门 下车"))
        // 末尾实时站点行被裁掉（已在标题+icon 表达），正文不再重复
        assertFalse(text.contains("下一站:"))
        assertFalse(text.contains("320米"))

        // 窗口结束：smallIcon 恢复纯图标，正文一并恢复原样
        liveNotifier.capsuleClock = { 10_000L + hold }
        val restored = liveNotifier.buildNotification(context, riding, nextLineName = null)
        assertNull(liveNotifier.capsulePhaseWord(riding))
        assertEquals("还有 2 站在 深大北门 下车",
            restored.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        val restoredText = restored.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        assertTrue(restoredText.contains("下一站: 站点2"))
    }

    @Test
    fun expandedTitle_showsFullStopName_withoutMarquee() {
        // 长站名：胶囊逐帧滚动只显示 8 字窗口，展开态标题必须显示完整站名
        // 站名取 9 字（超过 8 字窗口），保证胶囊一屏读不全、展开标题能显示完整
        val longName = "珞雄路雄楚大道北站"
        val riding = windowRiding("深大北门", name = longName)
        liveNotifier.resetCapsuleInfoWindows()
        liveNotifier.capsuleClock = { 30_000L }

        // 药丸右侧是滚动窗口（≤8 可见字），展开标题是完整名
        val short = liveNotifier.shortCriticalTextFor(riding)
        assertNotEquals(longName, short)
        val full = liveNotifier.capsuleRightTextFull(riding)
        assertEquals("前方是 $longName", full)

        val notif = liveNotifier.buildNotification(context, riding, nextLineName = null)
        assertEquals("前方是 $longName",
            notif.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
    }

    @Test
    fun expandedTitle_phasePrefixMatchesSmallIconWord() {
        // 三个阶段的展开标题前缀与 smallIcon 阶段词语义一一对应，通知中心无图标时也能自解释
        val name = "站点2"
        liveNotifier.resetCapsuleInfoWindows()
        liveNotifier.capsuleClock = { 50_000L }
        val base = windowRiding("深大北门", name = name)
        assertEquals("前方是 $name", liveNotifier.expandedStopTitle(name, TrackingSessionState.NEXT_STOP_ON_WAY))
        assertEquals("前方到达 $name", liveNotifier.expandedStopTitle(name, TrackingSessionState.NEXT_STOP_IMMINENT))
        assertEquals("车辆抵达 $name", liveNotifier.expandedStopTitle(name, TrackingSessionState.NEXT_STOP_STOPPED))

        // 通过实际通知验证：即将到达阶段的标题带「前方到达」前缀
        val imminent = base.copy(currentBusNextStopPhase = TrackingSessionState.NEXT_STOP_IMMINENT)
        liveNotifier.buildNotification(context, imminent, nextLineName = null)
        assertEquals("即将到达", liveNotifier.capsulePhaseWord(imminent))
        val notif = liveNotifier.buildNotification(context, imminent, nextLineName = null)
        assertEquals("前方到达 $name", notif.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
    }

    @Test
    fun expandedMirrorsCapsule_targetStopSegment() {
        // 目标站段：标题=即将进站 / 已进站，原「到 X 了，请下车」下沉正文且不再单列实时站点行
        val approaching = targetStopRiding().copy(etaSeconds = 30, isBusArrivedAtStop = false)
        val notifApproach = liveNotifier.buildNotification(context, approaching, nextLineName = null)
        assertEquals("即将进站",
            notifApproach.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        val approachText = notifApproach.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        assertTrue(approachText.startsWith("下一站 深大北门，准备下车"))

        val stopped = approaching.copy(isBusArrivedAtStop = true, etaSeconds = 0)
        val notifStopped = liveNotifier.buildNotification(context, stopped, nextLineName = null)
        assertEquals("已进站",
            notifStopped.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
    }

    @Test
    fun expandedDoesNotMirror_whenNoPhaseWord() {
        // 等车 / 窗口外：smallIcon 无阶段词，展开态保持原大标题与正文
        val waiting = waitingState()
        val notif = liveNotifier.buildNotification(context, waiting, nextLineName = null)
        assertNull(liveNotifier.capsulePhaseWord(waiting))
        val texts = liveNotifier.buildTexts(waiting, nextLineName = null)
        assertEquals(texts.title, notif.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertEquals(texts.content, notif.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())
    }

    @Test
    fun liveUpdate_uiLayerAddsRouteSuffix_onlyForNumericRouteNumbers() {
        val numeric = waitingState().copy(lineName = "388")
        val texts = liveNotifier.buildTexts(numeric, nextLineName = "旅游专线2")
        assertEquals("388路 4 分钟到 科技园", texts.title)
        assertTrue("UI 补字不得改动会话里的数据层线路名", numeric.lineName == "388")

        val special = waitingState().copy(lineName = "旅游专线2")
        assertEquals("旅游专线2 4 分钟到 科技园", liveNotifier.buildTexts(special).title)

        // 胶囊短文案同样补字；超 7 字符时回退「等车N站」
        assertEquals("388路 2站", liveNotifier.shortCriticalTextFor(numeric.copy(stopsRemaining = 2)))
        assertEquals("等车2站", liveNotifier.shortCriticalTextFor(special.copy(stopsRemaining = 2)))

        // 一起等列表、待选、换乘文案都补字
        assertEquals("388路 9 分钟", liveNotifier.watchLineShort(watched("L1", "388", eta = 540)))
        assertEquals("旅游专线2 9 分钟", liveNotifier.watchLineShort(watched("L2", "旅游专线2", eta = 540)))
        val choice = LiveProgressNotifier.WatchNotice(
            lines = listOf(watched("L1", "388")),
            boardChoice = BoardChoice(
                options = listOf(BoardOption(lineId = "L1", lineName = "388", busId = "a")),
                sinceMillis = 0L
            )
        )
        assertEquals("388路 都在 科技园", liveNotifier.buildWatchTexts(numeric, choice).title)
    }
}
