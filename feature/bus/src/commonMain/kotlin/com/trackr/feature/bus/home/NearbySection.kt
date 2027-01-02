package com.trackr.feature.bus.home

import com.trackr.core.designsystem.theme.SlotRenderer
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.LazyGridScope
import com.trackr.core.designsystem.ui.CircularProgressIndicator
import com.trackr.core.designsystem.theme.TrackrColorScheme
import com.trackr.core.designsystem.ui.Icon
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.ui.Text
import com.trackr.core.designsystem.ui.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trackr.core.designsystem.component.TrackrSurfaceCard
import com.trackr.core.designsystem.resources.Res
import com.trackr.core.designsystem.resources.action_relocate
import com.trackr.core.designsystem.resources.action_retry
import com.trackr.core.designsystem.resources.ic_chevron_right
import androidx.compose.foundation.lazy.grid.items
import com.trackr.core.designsystem.theme.item
import com.trackr.feature.bus.resources.Res as BusRes
import com.trackr.feature.bus.resources.bus_nearby_empty
import com.trackr.feature.bus.resources.bus_nearby_stop_detail
import com.trackr.feature.bus.resources.bus_nearby_title
import com.trackr.ui.components.arrival.LineBadge
import com.trackr.ui.components.arrival.arrivalToneColor
import com.trackr.ui.components.sort.LineSortToggle
import com.trackr.ui.layout.fullWidthItem
import com.trackr.ui.layout.trackrAnimateItemPlacement
import com.trackr.ui.motion.SharedOrigin
import com.trackr.ui.motion.SharedOriginRegistry
import com.trackr.ui.motion.TrackrSharedKey
import com.trackr.ui.motion.trackrLineOriginSharedBounds
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

/**
 * 「附近」：固定 6 个站（v3），每个站一张卡，站名一行点进站点页，下面每条线一行点进线路页。
 * 卡里的线不多，用 Column 不用 Lazy（§4.3）。
 */
internal fun LazyGridScope.nearbySection(
    state: BusHomeUiState,
    style: SlotRenderer,
    wideText: Boolean = false,
    colors: TrackrColorScheme,
    cardShape: Shape,
    originRegistry: SharedOriginRegistry? = null,
    onEvent: (BusHomeEvent) -> Unit
) {
    fullWidthItem(key = "nearby_header", contentType = "section_header") {
        style.Render(bento = {
            DashboardNearbyHeader(state, onEvent)
        }, classic = {
            SectionHeader(
                title = stringResource(BusRes.string.bus_nearby_title),
                modifier = Modifier.testTag(BusHomeTags.NEARBY_HEADER),
                trailing = if (state.nearbyCards.isNotEmpty()) {
                    {
                        LineSortToggle(
                            sortByArrival = state.sortNearbyByArrival,
                            onChange = { onEvent(BusHomeEvent.SetNearbySortByArrival(it)) }
                        )
                    }
                } else {
                    null
                }
            )
        })
    }

    when {
        state.nearbyCards.isEmpty() && state.isBusy -> fullWidthItem(key = "nearby_loading", contentType = "loading") {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 3.dp)
            }
        }
        state.nearbyCards.isEmpty() && state.nearbyError != null -> fullWidthItem(key = "nearby_error", contentType = "empty_hint") {
            EmptyHint(text = state.nearbyError) {
                TextButton(onClick = { onEvent(BusHomeEvent.Refresh) }) { Text(stringResource(Res.string.action_retry)) }
            }
        }
        state.nearbyCards.isEmpty() -> fullWidthItem(key = "nearby_empty", contentType = "empty_hint") {
            EmptyHint(text = stringResource(BusRes.string.bus_nearby_empty)) {
                TextButton(onClick = { onEvent(BusHomeEvent.RetryLocation) }) { Text(stringResource(Res.string.action_relocate)) }
            }
        }
        else -> items(
            items = state.nearbyCards,
            key = { it.key },
            span = { GridItemSpan(maxLineSpan) },
            contentType = { "nearby_stop" },
        ) { stop ->
            style.Render(bento = {
                DashboardNearbyStop(
                    stop = stop,
                    onEvent = onEvent,
                    colors = colors,
                    cardShape = cardShape,
                    modifier = trackrAnimateItemPlacement(),
                    wideText = wideText,
                    originRegistry = originRegistry,
                )
            }, classic = {
                Box(trackrAnimateItemPlacement()) {
                    NearbyStopCard(
                        stop = stop,
                        originRegistry = originRegistry,
                        onOpenStop = { onEvent(BusHomeEvent.OpenStop(stop.open)) },
                        onOpenLine = { line, sharedKey -> onEvent(BusHomeEvent.OpenLine(line.open, sharedKey)) }
                    )
                }
            })
        }
    }
}

@Composable
private fun NearbyStopCard(
    stop: NearbyStopUi,
    originRegistry: SharedOriginRegistry? = null,
    onOpenStop: () -> Unit,
    onOpenLine: (NearbyLineUi, TrackrSharedKey.LineBadge?) -> Unit
) {
    val dimens = TrackrTheme.dimens
    val horizontalInset = dimens.cardPadding
    TrackrSurfaceCard(
        // miuix 默认卡片色（surfaceContainer）
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = dimens.screenPadding)
            .testTag(BusHomeTags.nearbyStop(stop.key))
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenStop)
                    .padding(
                        start = horizontalInset,
                        end = dimens.spaceS,
                        top = dimens.spaceM,
                        bottom = if (stop.lines.isEmpty()) dimens.spaceM else dimens.spaceS
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = stop.name, style = TrackrTheme.typography.item, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (stop.meta.isNotBlank()) {
                        Text(
                            text = stop.meta,
                            style = TrackrTheme.typography.bodySmall,
                            color = TrackrTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = vectorResource(Res.drawable.ic_chevron_right),
                    contentDescription = stringResource(BusRes.string.bus_nearby_stop_detail),
                    tint = TrackrTheme.colorScheme.onSurfaceVariant
                )
            }
            if (stop.lines.isNotEmpty()) {
                stop.lines.forEach { line ->
                    NearbyLineRow(
                        stopKey = stop.key,
                        line = line,
                        originRegistry = originRegistry,
                        onClick = { sharedKey -> onOpenLine(line, sharedKey) }
                    )
                    line.secondary?.let { alt ->
                        NearbyLineRow(
                            stopKey = stop.key,
                            line = alt,
                            originRegistry = originRegistry,
                            showBadge = false,
                            onClick = { onOpenLine(alt, null) }
                        )
                    }
                }
                Spacer(modifier = Modifier.padding(bottom = dimens.spaceXs))
            }
        }
    }
}

/** 到站时间独占一行，避免长线路名或方向挤掉时间单位。 */
@Composable
private fun NearbyLineRow(
    stopKey: String,
    line: NearbyLineUi,
    originRegistry: SharedOriginRegistry? = null,
    showBadge: Boolean = true,
    onClick: (TrackrSharedKey.LineBadge?) -> Unit,
) {
    val dimens = TrackrTheme.dimens
    val sharedKey = line.open.lineId.takeIf { showBadge && originRegistry?.denseListsEnabled == true && it.isNotBlank() }?.let { lineId ->
        TrackrSharedKey.LineBadge(
            origin = SharedOrigin.HomeNearby,
            cityId = line.open.cityId,
            lineId = lineId,
            stopId = line.open.stopId,
            instanceKey = "${stopKey}:$lineId",
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick(sharedKey) }
            .padding(
                start = dimens.cardPadding + if (showBadge) 0.dp else 56.dp,
                end = dimens.cardPadding,
                top = dimens.spaceS,
                bottom = dimens.spaceS
            )
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (showBadge) {
                LineBadge(
                    name = line.lineName,
                    modifier = Modifier
                        .widthIn(max = 200.dp)
                        .trackrLineOriginSharedBounds(
                            key = sharedKey,
                            originRegistry = originRegistry,
                            clipShape = TrackrTheme.shapes.small,
                        ),
                )
                Spacer(modifier = Modifier.width(dimens.spaceS))
            }
            Text(
                text = line.direction,
                style = TrackrTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(dimens.spaceXs))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = line.arrival.big,
                style = TrackrTheme.typography.item,
                color = arrivalToneColor(line.arrival.tone),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (line.arrival.small.isNotBlank()) {
                Spacer(modifier = Modifier.width(dimens.spaceS))
                Text(
                    text = line.arrival.small,
                    style = TrackrTheme.typography.bodySmall,
                    color = TrackrTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
