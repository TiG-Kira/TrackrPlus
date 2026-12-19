package com.trackr.feature.bus.home

import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.trackr.core.designsystem.ui.Icon
import com.trackr.ui.components.common.TrackrMiuixLargeTopBar as LargeTopAppBar
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.ui.Scaffold
import com.trackr.core.designsystem.ui.Surface
import com.trackr.core.designsystem.ui.Text
import com.trackr.core.designsystem.ui.TextButton
import com.trackr.core.designsystem.ui.TopAppBarDefaults
import com.trackr.core.designsystem.ui.TopAppBarScrollBehavior
import com.trackr.core.designsystem.ui.rememberPullToRefreshState
import com.trackr.ui.bottombar.LocalBottomBarHeight
import com.trackr.ui.components.common.TrackrPullToRefreshBox
import com.trackr.ui.motion.LocalSharedOriginRegistry
import com.trackr.ui.perf.trackrLayoutTrace
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.trackr.ui.components.message.HostMessage
import com.trackr.ui.components.message.UserMessageHost
import com.trackr.core.designsystem.resources.Res
import com.trackr.core.designsystem.resources.ic_arrow_drop_down
import com.trackr.core.designsystem.resources.ic_qr_code
import com.trackr.core.designsystem.resources.ic_route
import com.trackr.core.designsystem.resources.ic_search
import com.trackr.feature.bus.citypicker.CityPickerBottomSheet
import com.trackr.feature.bus.resources.Res as BusRes
import com.trackr.feature.bus.resources.bus_home_search_hint
import com.trackr.feature.bus.resources.bus_home_switch_city
import com.trackr.ui.components.transitcode.TransitCodeChooserSheet
import com.trackr.ui.bottombar.LocalTransitCodeBarState
import com.trackr.ui.bottombar.LocalBottomBarCollapseOffset
import kotlin.math.roundToInt
import com.trackr.ui.layout.fullWidthItem
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

/** 测试用的 tag */
internal object BusHomeTags {
    const val LIST = "bus_home_list"
    const val CITY_TITLE = "bus_home_city"
    const val CITY_TITLE_EXPANDED = "bus_home_city_expanded"
    const val LOCATE = "bus_home_locate"
    const val QUICK_PAY = "bus_home_quick_pay"
    const val NEAREST = "bus_home_nearest"
    const val SEARCH = "bus_home_search"
    const val METRO = "bus_home_metro"
    const val TRACKING_CARD = "bus_home_tracking"
    const val STOP_TRACKING = "bus_home_stop_tracking"
    const val EDIT_FAVORITES = "bus_home_edit_favorites"
    const val FAVORITES_CITY_FILTER_TRIGGER = "bus_home_fav_city_filter"
    const val FAVORITES_CITY_FILTER_ALL = "bus_home_fav_city_all"
    const val FAVORITES_CITY_FILTER_CURRENT = "bus_home_fav_city_current"
    const val FAVORITES_EXPAND_TOGGLE = "bus_home_fav_expand_toggle"
    const val CITY_LINES_EXPAND_TOGGLE = "bus_home_city_lines_expand_toggle"
    const val FAVORITES_SHOW_ALL_CITIES = "bus_home_fav_show_all_cities"
    const val NEARBY_HEADER = "bus_home_nearby_header"
    fun favoriteRow(key: String) = "bus_home_fav_$key"
    fun groupChip(id: String?) = "bus_home_group_${id ?: "all"}"

    /** 分组 chip 前的色点（分组设了颜色才有） */
    fun groupChipDot(id: String) = "bus_home_group_dot_$id"

    /** 卡片左边的分组色条，[cardTag] 是那张卡的 testTag */
    fun accentStripe(cardTag: String) = "${cardTag}_accent"
    fun nearbyStop(key: String) = "bus_home_nearby_$key"
}

/**
 * v3 公交首页（无状态）：顶栏城市名、搜索、追踪卡、收藏（车和路线一个列表 + 分组 chips）、附近 6 个站、
 * 本城线路（数据源支持时才有，默认折叠成 3 条），
 * 右下角「乘车码」悬浮按钮（往下滑缩小、往上滑展开）。下拉刷新。
 */
@Composable
fun BusHomeScreen(
    state: BusHomeUiState,
    onEvent: (BusHomeEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val kit = TrackrTheme.kit
    val fixedHeader = kit.homeHeader.fixed
    val inlineCode = kit.inlineTransitCode
    val showFab = state.showTransitCodeButton && !inlineCode
    // 追客+：乘车码按钮交由根底栏统一渲染（展开态 GlassNavigationBar trailingAction 的
    // 玻璃胶囊 / GlassIconButton，收窄态右端单格玻璃方，与左端当前页单格同一底边线）。
    val transitCodeBar = LocalTransitCodeBarState.current
    val qrIcon = vectorResource(Res.drawable.ic_qr_code)
    val trailingOwner = remember { Any() }
    SideEffect {
        if (transitCodeBar != null) {
            if (showFab) {
                // 统一圆钮（不显示文字），与定时页＋号同一形态：切页签尾槽几何不变
                transitCodeBar.update(
                    visible = true,
                    icon = qrIcon,
                    label = null,
                    onClick = { onEvent(BusHomeEvent.TransitCodeClicked) },
                    owner = trailingOwner,
                )
            } else {
                transitCodeBar.hide(trailingOwner)
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose { transitCodeBar?.hide(trailingOwner) }
    }
    // 「本城线路」展开没有：纯界面状态，换城市后回到折叠
    var cityLinesExpanded by rememberSaveable(state.currentCity.cityId) { mutableStateOf(false) }
    // 标题栏和「我的」页一样，用 Material3 原生的滚动折叠：往下滑收成一条，往上滑展开（Dashboard 顶栏不折叠，跳过分配）
    val topBarScrollBehavior = if (fixedHeader) null else TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val wideText = LocalDensity.current.fontScale > 1.25f
    val originRegistry = LocalSharedOriginRegistry.current

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            kit.homeHeader.Render(bento = {
                DashboardTopBar(state, onEvent)
            }, classic = {
                BusHomeTopBar(
                    cityName = state.currentCity.cityName,
                    onCityClick = { onEvent(BusHomeEvent.OpenCityPicker) },
                    scrollBehavior = topBarScrollBehavior!!
                )
            })
        },
        // 一次性消息：一条一条显示，显示完回报
        snackbarHost = {
            UserMessageHost(
                message = state.userMessages.firstOrNull()?.let { HostMessage(key = it.id, text = it.text) },
                onResult = { key, _ -> onEvent(BusHomeEvent.MessageShown(key as Long)) },
                modifier = Modifier.padding(bottom = LocalBottomBarHeight.current)
            )
        }
    ) { innerPadding ->
        val pullState = rememberPullToRefreshState()
        val layoutDirection = LocalLayoutDirection.current
        val dimens = TrackrTheme.dimens
        val colors = TrackrTheme.colorScheme
        val cardCornerRadius = TrackrTheme.specs.surface.cardCornerRadius
        val cardShape = remember(cardCornerRadius) { RoundedCornerShape(cardCornerRadius) }
        val grid = kit.favorites.supportsHalfWidth || kit.supportsWatchGrid
        val twoColumnTiles = grid && !wideText && androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width >=
            with(LocalDensity.current) { 340.dp.roundToPx() }
        val gutter = if (kit.needsHomeGutter) 16.dp else 0.dp
        val gap = if (grid) 12.dp else dimens.spaceS
        TrackrPullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { onEvent(BusHomeEvent.Refresh) },
            state = pullState,
            modifier = Modifier.fillMaxSize(),
            indicatorTopPadding = innerPadding.calculateTopPadding(),
            // 顶栏滚动折叠交给 miuix PullToRefresh 统一委派（玻璃顶栏钉住折叠区间，滚动直达列表）
            topAppBarScrollBehavior = topBarScrollBehavior,
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (twoColumnTiles) 2 else 1),
                modifier = Modifier
                    .fillMaxSize()
                    .trackrLayoutTrace("bus_home_grid")
                    .testTag(BusHomeTags.LIST),
                contentPadding = PaddingValues(
                    start = innerPadding.calculateStartPadding(layoutDirection) + gutter,
                    end = innerPadding.calculateEndPadding(layoutDirection) + gutter,
                    top = innerPadding.calculateTopPadding() + if (fixedHeader) 0.dp else dimens.spaceM,
                    // 留出底栏和悬浮按钮的高度，最后一个站不被挡住（按钮已关闭就不用留）
                    bottom = innerPadding.calculateBottomPadding() + LocalBottomBarHeight.current +
                        if (showFab) FAB_CLEARANCE else gutter
                ),
                horizontalArrangement = Arrangement.spacedBy(if (twoColumnTiles) gap else 0.dp),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                // 同时追多项时一项一张卡；Nothing 仪表盘里同一站「一起等」合为 1 张黑底大磁贴 + 下方 2 列小磁贴
                kit.hero.appendItems(bento = {
                    dashboardTrackingItems(state.trackingCards, onEvent)
                }, classic = {
                    state.trackingCards.forEach { card ->
                        fullWidthItem(key = card.key, contentType = "tracking") {
                            TrackingCard(
                                card = card,
                                onOpen = { onEvent(BusHomeEvent.OpenLine(card.open)) },
                                onStop = { onEvent(BusHomeEvent.StopTracking(card.sessionId, card.watchLineId)) }
                            )
                        }
                    }
                })

                if (!fixedHeader) {
                    fullWidthItem(key = "search", contentType = "search") {
                        SearchEntry(onClick = { onEvent(BusHomeEvent.OpenSearch) })
                    }
                }
                // 地铁入口：静态高德地铁线路（43 城），与搜索并列常驻
                fullWidthItem(key = "metro_entry", contentType = "metro") {
                    MetroEntry(onClick = { onEvent(BusHomeEvent.OpenMetro(state.currentCity.cityName)) })
                }
                val showQuickPay = inlineCode && state.showTransitCodeButton
                val showNearest = kit.showNearestShortcut && state.nearbyCards.isNotEmpty()
                if (showQuickPay || showNearest) {
                    fullWidthItem(key = "shortcuts", contentType = "shortcuts") {
                        DashboardShortcuts(state, onEvent, showQuickPay, showNearest)
                    }
                }

                state.locationIssue?.let { issue ->
                    fullWidthItem(key = "location_hint", contentType = "location_hint") {
                        LocationHint(issue = issue, onEvent = onEvent)
                    }
                }

                favoritesSection(
                    state = state,
                    style = kit.favorites,
                    createInHeader = fixedHeader,
                    compactTiles = twoColumnTiles,
                    colors = colors,
                    cardShape = cardShape,
                    originRegistry = originRegistry,
                    onEvent = onEvent
                )

                nearbySection(
                    state = state,
                    style = kit.nearby,
                    wideText = wideText,
                    colors = colors,
                    cardShape = cardShape,
                    originRegistry = originRegistry,
                    onEvent = onEvent
                )

                cityLinesSection(
                    state = state,
                    expanded = cityLinesExpanded,
                    onToggleExpanded = { cityLinesExpanded = !cityLinesExpanded },
                    onEvent = onEvent
                )
            }
        }
    }

    if (state.isCityPickerOpen) {
        CityPickerBottomSheet(
            currentCity = state.currentCity,
            locatedCity = state.locatedCity,
            selectedProvince = state.selectedProvince,
            cities = state.cities,
            recentCities = state.recentCities,
            searchQuery = state.citySearchQuery,
            onSearchQueryChange = { onEvent(BusHomeEvent.CitySearchChanged(it)) },
            onSelectProvince = { onEvent(BusHomeEvent.ProvinceSelected(it)) },
            onSelectCity = { onEvent(BusHomeEvent.CitySelected(it)) },
            onRelocate = { onEvent(BusHomeEvent.RelocateCity) },
            onDismiss = { onEvent(BusHomeEvent.CloseCityPicker) },
            unreachableCityNames = state.unreachableCityNames
        )
    }

    if (state.isTransitCodeSheetOpen) {
        TransitCodeChooserSheet(
            onDismiss = { onEvent(BusHomeEvent.TransitCodeSheetDismissed) },
            onSelect = { provider, save -> onEvent(BusHomeEvent.TransitCodeChosen(provider, save)) }
        )
    }
}

/** 顶栏：大标题是城市名（v3），点它换城市；和「我的」页一样滚动收起成一条 */
@Composable
private fun BusHomeTopBar(
    cityName: String,
    onCityClick: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior
) {
    LargeTopAppBar(
        largeTitle = cityName,
        // 展开态大标题也做成可点击换城市，并保留下箭头：与收缩态同一条点击语义，
        // 用户无论顶栏展开还是收起都能点城市名进入切换页。title1(32sp) 与 miuix 展开态口径一致。
        largeTitleContent = {
            Surface(
                onClick = onCityClick,
                shape = RoundedCornerShape(8.dp),
                color = Color.Transparent,
                modifier = Modifier.testTag(BusHomeTags.CITY_TITLE_EXPANDED)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    // 城市名 3 字以上时，文字与下箭头之间留白，避免文字顶到点击涟漪边界；
                    // 水平 padding 让点击热区在文字两侧都留出呼吸空间。
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = cityName,
                        fontSize = MiuixTheme.textStyles.title1.fontSize,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = vectorResource(Res.drawable.ic_arrow_drop_down),
                        contentDescription = stringResource(BusRes.string.bus_home_switch_city)
                    )
                }
            }
        },
        title = {
            Surface(
                onClick = onCityClick,
                shape = CircleShape,
                // 透明底：展开 / 收起时都让标题栏自己的底色透出来，只保留点击涟漪
                color = Color.Transparent,
                modifier = Modifier.testTag(BusHomeTags.CITY_TITLE)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    // 水平 padding：城市名 3 字以上时文字不再顶到点击涟漪 / 胶囊边界，
                    // 文字与下箭头之间再用 Spacer 留白，长城市名也不会贴边。
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    // 收缩态对齐 miuix 紧凑标题口径：title3(20sp) + Medium
                    Text(
                        text = cityName,
                        fontSize = MiuixTheme.textStyles.title3.fontSize,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = vectorResource(Res.drawable.ic_arrow_drop_down),
                        contentDescription = stringResource(BusRes.string.bus_home_switch_city)
                    )
                }
            }
        },
        scrollBehavior = scrollBehavior,
    )
}

@Composable
private fun SearchEntry(onClick: () -> Unit) {
    val dimens = TrackrTheme.dimens
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = TrackrTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = dimens.screenPadding)
            .testTag(BusHomeTags.SEARCH)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = dimens.spaceL, vertical = dimens.spaceM),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = vectorResource(Res.drawable.ic_search),
                contentDescription = null,
                tint = TrackrTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(dimens.spaceS))
            Text(
                text = stringResource(BusRes.string.bus_home_search_hint),
                style = TrackrTheme.typography.bodyLarge,
                color = TrackrTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 地铁入口：静态高德地铁线路，全国 43 城 */
@Composable
private fun MetroEntry(onClick: () -> Unit) {
    val dimens = TrackrTheme.dimens
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = TrackrTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = dimens.screenPadding)
            .testTag(BusHomeTags.METRO)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = dimens.spaceL, vertical = dimens.spaceM),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = vectorResource(Res.drawable.ic_route),
                contentDescription = null,
                tint = TrackrTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(dimens.spaceS))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "地铁线路",
                    style = TrackrTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "全国 43 城 · 线路图与站点（静态数据）",
                    style = TrackrTheme.typography.bodySmall,
                    color = TrackrTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** 定位拿不到时的常驻提示（是状态，不是一次性消息）：文案和按钮跟着原因变，见 [LocationIssue] */
@Composable
private fun LocationHint(issue: LocationIssue, onEvent: (BusHomeEvent) -> Unit) {
    val dimens = TrackrTheme.dimens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = dimens.screenPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackrTheme.icons.Radar(
            contentDescription = null,
            tint = TrackrTheme.colors.warn,
            size = 16.dp
        )
        Spacer(modifier = Modifier.width(dimens.spaceS))
        Text(
            text = stringResource(issue.messageRes),
            style = TrackrTheme.typography.bodySmall,
            color = TrackrTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = { onEvent(issue.actionEvent) }) { Text(stringResource(issue.actionRes)) }
    }
}

/** 区块标题（「收藏」「附近」），右边可以放一个文字按钮 */
@Composable
internal fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = TrackrTheme.dimens.screenPadding + 4.dp, end = TrackrTheme.dimens.spaceXs, top = TrackrTheme.dimens.spaceM),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(text = title, style = TrackrTheme.typography.titleMedium, color = TrackrTheme.colorScheme.onSurface)
        if (trailing != null) {
            Box(modifier = Modifier.align(Alignment.CenterEnd)) { trailing() }
        }
    }
}

/** 悬浮按钮的高度 + 间距 */
private val FAB_CLEARANCE = 72.dp
