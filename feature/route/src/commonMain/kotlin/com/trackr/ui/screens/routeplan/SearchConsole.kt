package com.trackr.ui.screens.routeplan

import com.trackr.core.designsystem.component.dashboard.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.trackr.core.designsystem.ui.Card
import com.trackr.core.designsystem.ui.CardDefaults
import com.trackr.core.designsystem.ui.Icon
import com.trackr.core.designsystem.ui.IconButton
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.ui.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackr.core.designsystem.resources.Res
import com.trackr.core.designsystem.resources.ic_bus
import com.trackr.core.designsystem.resources.ic_close
import com.trackr.core.designsystem.resources.ic_delete
import com.trackr.core.designsystem.resources.ic_my_location
import com.trackr.core.designsystem.resources.ic_search
import com.trackr.core.designsystem.resources.ic_swap_vertical
import com.trackr.core.designsystem.theme.extendedColors
import com.trackr.core.model.AmapTipItem
import com.trackr.feature.route.resources.Res as RouteRes
import com.trackr.feature.route.resources.route_plan_clear_from
import com.trackr.feature.route.resources.route_plan_clear_to
import com.trackr.feature.route.resources.route_plan_from_hint
import com.trackr.feature.route.resources.route_plan_go
import com.trackr.feature.route.resources.route_plan_my_location
import com.trackr.feature.route.resources.route_plan_my_location_from
import com.trackr.feature.route.resources.route_plan_my_location_to
import com.trackr.feature.route.resources.route_plan_swap
import com.trackr.feature.route.resources.route_plan_to_hint
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

/** 顶部悬浮搜索岛：起点 / 终点两行 + 互换 + 规划，下面是输入提示 */
@Composable
internal fun SearchConsole(
    originText: String,
    destText: String,
    tipsField: TipsField?,
    tips: List<AmapTipItem>,
    onEvent: (RoutePlanEvent) -> Unit,
    modifier: Modifier = Modifier,
    waypoints: List<WaypointInput> = emptyList(),
    waypointTipsIndex: Int? = null,
    waypointTips: List<AmapTipItem> = emptyList()
) {
    // 光标落在哪个框。空着的时候弹一条「我的位置」选项，两个框一样
    var originFocused by remember { mutableStateOf(false) }
    var destFocused by remember { mutableStateOf(false) }
    val focusedField = when {
        destFocused -> TipsField.Dest
        originFocused -> TipsField.Origin
        else -> null
    }
    val myLocationField = focusedField?.takeIf { field ->
        when (field) {
            TipsField.Origin -> originText.isBlank()
            TipsField.Dest -> destText.isBlank()
        }
    }
    // 已经弹出「我的位置」时不再叠别的提示；提示只给正在编辑的那个框，避免旧结果串台
    val visibleTips = if (myLocationField == null && tipsField == focusedField) tips else emptyList()

    val consoleShape = RoundedCornerShape(TrackrTheme.specs.surface.cardCornerRadius)
    Column(modifier = modifier) {
        TrackrTheme.kit.routeSearch.Render(bento = {
            DashTile(Modifier.testTag("top_search_console"), gap = 12) {
                DashRow(gap = 12) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlaceInputRow(originText, "起点", TrackrTheme.colorScheme.onSurface, "input_origin", "清空起点",
                            ImeAction.Default, { onEvent(RoutePlanEvent.OriginChanged(it)) },
                            { onEvent(RoutePlanEvent.ClearOrigin) }, {}, { originFocused = it })
                        PlaceInputRow(destText, "终点", TrackrTheme.colorScheme.secondary, "input_dest", "清空终点",
                            ImeAction.Search, { onEvent(RoutePlanEvent.DestChanged(it)) },
                            { onEvent(RoutePlanEvent.ClearDest) }, { onEvent(RoutePlanEvent.Submit) }, { destFocused = it })
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DashIcon(
                            Res.drawable.ic_swap_vertical, stringResource(RouteRes.string.route_plan_swap),
                            Modifier.testTag("btn_swap_origin_dest"), color = TrackrTheme.colorScheme.background
                        ) { onEvent(RoutePlanEvent.SwapOriginDest) }
                        DashIcon(
                            Res.drawable.ic_search, stringResource(RouteRes.string.route_plan_go),
                            Modifier.testTag("btn_trigger_plan"), inverse = true
                        ) { onEvent(RoutePlanEvent.Submit) }
                    }
                }
            }
        }, classic = {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(elevation = 8.dp, shape = consoleShape)
                    .testTag("top_search_console"),
                shape = consoleShape,
                colors = CardDefaults.cardColors(
                    containerColor = TrackrTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, TrackrTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlaceInputRow(
                            value = originText,
                            placeholder = stringResource(RouteRes.string.route_plan_from_hint),
                            dotColor = TrackrTheme.extendedColors.success,
                            inputTag = "input_origin",
                            clearDescription = stringResource(RouteRes.string.route_plan_clear_from),
                            imeAction = ImeAction.Default,
                            onValueChange = { onEvent(RoutePlanEvent.OriginChanged(it)) },
                            onClear = { onEvent(RoutePlanEvent.ClearOrigin) },
                            onSearch = {},
                            onFocusChanged = { originFocused = it },
                            // 选中的「我的位置」用主色写，让用户看见它真的在生效
                            highlightValue = stringResource(RouteRes.string.route_plan_my_location)
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp)
                                .height(0.8.dp)
                                .background(TrackrTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        )

                        PlaceInputRow(
                            value = destText,
                            placeholder = stringResource(RouteRes.string.route_plan_to_hint),
                            dotColor = TrackrTheme.colorScheme.error,
                            inputTag = "input_dest",
                            clearDescription = stringResource(RouteRes.string.route_plan_clear_to),
                            imeAction = ImeAction.Search,
                            onValueChange = { onEvent(RoutePlanEvent.DestChanged(it)) },
                            onClear = { onEvent(RoutePlanEvent.ClearDest) },
                            onSearch = { onEvent(RoutePlanEvent.Submit) },
                            onFocusChanged = { destFocused = it },
                            highlightValue = stringResource(RouteRes.string.route_plan_my_location)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // 互换 / 规划上下叠放，和两行输入对齐（7d1cc92 压成横排后用户要求恢复原高度）
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { onEvent(RoutePlanEvent.SwapOriginDest) },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(TrackrTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .testTag("btn_swap_origin_dest")
                        ) {
                            Icon(
                                imageVector = vectorResource(Res.drawable.ic_swap_vertical),
                                contentDescription = stringResource(RouteRes.string.route_plan_swap),
                                tint = TrackrTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = { onEvent(RoutePlanEvent.Submit) },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(TrackrTheme.colorScheme.primary)
                                .testTag("btn_trigger_plan")
                        ) {
                            Icon(
                                imageVector = vectorResource(Res.drawable.ic_search),
                                contentDescription = stringResource(RouteRes.string.route_plan_go),
                                tint = TrackrTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        })

        AnimatedVisibility(
            visible = myLocationField != null || visibleTips.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            TipsCard(
                myLocationField = myLocationField,
                tips = visibleTips,
                onPickMyLocation = { field -> onEvent(RoutePlanEvent.PickMyLocation(field)) },
                onPick = { tip -> tipsField?.let { onEvent(RoutePlanEvent.PickTip(it, tip)) } }
            )
        }

        // 途经点：起点和终点之间最多插 4 个停留点，分段算路、到站暂停等继续
        WaypointSection(
            waypoints = waypoints,
            tipsIndex = waypointTipsIndex,
            tips = waypointTips,
            onEvent = onEvent
        )
    }
}

/** 途经点输入区：一行一个途经点 + 删除按钮 + 「添加途经点」；正在编辑的那行下面挂输入提示 */
@Composable
private fun WaypointSection(
    waypoints: List<WaypointInput>,
    tipsIndex: Int?,
    tips: List<AmapTipItem>,
    onEvent: (RoutePlanEvent) -> Unit
) {
    val labelColor = TrackrTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        waypoints.forEachIndexed { index, wp ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = TrackrTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "途经${index + 1}",
                        color = labelColor,
                        style = TrackrTheme.typography.bodySmall,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        BasicTextField(
                            value = wp.text,
                            onValueChange = { onEvent(RoutePlanEvent.WaypointChanged(index, it)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_waypoint_$index")
                                .onFocusChanged { if (it.isFocused) onEvent(RoutePlanEvent.WaypointFocused(index)) },
                            textStyle = TextStyle(
                                color = TrackrTheme.colorScheme.onSurface,
                                fontSize = 15.sp
                            ),
                            singleLine = true,
                            cursorBrush = SolidColor(TrackrTheme.colorScheme.primary),
                            decorationBox = { inner ->
                                if (wp.text.isEmpty()) {
                                    Text("输入途经点站名", color = labelColor, style = TrackrTheme.typography.bodyMedium)
                                }
                                inner()
                            }
                        )
                    }
                    IconButton(onClick = { onEvent(RoutePlanEvent.RemoveWaypoint(index)) }) {
                        Icon(
                            imageVector = vectorResource(Res.drawable.ic_delete),
                            contentDescription = "删除途经点",
                            tint = labelColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                AnimatedVisibility(visible = tipsIndex == index && tips.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        itemsIndexed(
                            items = tips,
                            key = { i, tip -> "$i|${tip.name}|${tip.location}" }
                        ) { _, tip ->
                            TipRow(tip = tip, onClick = { onEvent(RoutePlanEvent.PickWaypointTip(index, tip)) })
                        }
                    }
                }
            }
        }
        if (waypoints.size < MAX_WAYPOINTS) {
            Text(
                text = "＋ 添加途经点（${waypoints.size}/$MAX_WAYPOINTS）",
                color = TrackrTheme.colorScheme.primary,
                style = TrackrTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_add_waypoint")
                    .clickable { onEvent(RoutePlanEvent.AddWaypoint) }
                    .padding(vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun PlaceInputRow(
    value: String,
    placeholder: String,
    dotColor: Color,
    inputTag: String,
    clearDescription: String,
    imeAction: ImeAction,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    /** 这段文字用主色写（选中的「我的位置」）；其他文字用常规色 */
    highlightValue: String? = null
) {
    val primary = TrackrTheme.colorScheme.primary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(dotColor, CircleShape)
        )
        Spacer(modifier = Modifier.width(10.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(1f)
                .then(if (TrackrTheme.kit.routeSearch.filledInput) Modifier.clip(RoundedCornerShape(14.dp))
                    .background(TrackrTheme.colorScheme.background).padding(horizontal = 12.dp, vertical = 11.dp) else Modifier)
                .onFocusChanged { onFocusChanged(it.isFocused) }
                .testTag(inputTag),
            keyboardOptions = KeyboardOptions(imeAction = imeAction),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            textStyle = TextStyle(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (highlightValue != null && value == highlightValue) {
                    primary
                } else {
                    TrackrTheme.colorScheme.onSurface
                }
            ),
            singleLine = true,
            cursorBrush = SolidColor(TrackrTheme.colorScheme.primary),
            decorationBox = { innerTextField ->
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = TrackrTheme.typography.bodyMedium.copy(
                            color = TrackrTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
                innerTextField()
            }
        )
        if (value.isNotEmpty()) {
            IconButton(onClick = onClear, modifier = Modifier.size(24.dp)) {
                Icon(
                    imageVector = vectorResource(Res.drawable.ic_close),
                    contentDescription = clearDescription,
                    tint = TrackrTheme.colorScheme.outline,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/** 空输入框点进去时弹出的「我的位置」选项（起点 / 终点两个框共用） */
@Composable
private fun MyLocationRow(field: TipsField, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("tip_my_location")
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .background(TrackrTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = vectorResource(Res.drawable.ic_my_location),
                contentDescription = null,
                tint = TrackrTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(RouteRes.string.route_plan_my_location),
                style = TrackrTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = TrackrTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(
                    when (field) {
                        TipsField.Origin -> RouteRes.string.route_plan_my_location_from
                        TipsField.Dest -> RouteRes.string.route_plan_my_location_to
                    }
                ),
                style = TrackrTheme.typography.bodySmall,
                color = TrackrTheme.colorScheme.outline
            )
        }
    }
}

/** 输入提示下拉卡片：空输入框时上面一条「我的位置」，下面是高德输入提示 */
@Composable
private fun TipsCard(
    myLocationField: TipsField?,
    tips: List<AmapTipItem>,
    onPickMyLocation: (TipsField) -> Unit,
    onPick: (AmapTipItem) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .heightIn(max = 280.dp)
            .shadow(elevation = 6.dp, shape = TrackrTheme.shapes.medium)
            .testTag("route_plan_tips"),
        shape = TrackrTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = TrackrTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (myLocationField != null) {
                MyLocationRow(field = myLocationField, onClick = { onPickMyLocation(myLocationField) })
            }
            if (tips.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    // 高德提示可能重名，key 带上序号保证唯一
                    itemsIndexed(
                        items = tips,
                        key = { index, tip -> "$index|${tip.name}|${tip.location}" },
                        contentType = { _, _ -> "tip" }
                    ) { _, tip ->
                        TipRow(tip = tip, onClick = { onPick(tip) })
                    }
                }
            }
        }
    }
}

@Composable
private fun TipRow(tip: AmapTipItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val isStation = tip.address.contains("地铁") || tip.name.contains("地铁") || tip.name.contains("站")
        Icon(
            imageVector = vectorResource(if (isStation) Res.drawable.ic_bus else Res.drawable.ic_search),
            contentDescription = null,
            tint = TrackrTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tip.name,
                style = TrackrTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = TrackrTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val detail = listOfNotNull(
                tip.district.takeIf { it.isNotBlank() },
                tip.address.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
            if (detail.isNotBlank()) {
                Text(
                    text = detail,
                    style = TrackrTheme.typography.bodySmall,
                    color = TrackrTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
