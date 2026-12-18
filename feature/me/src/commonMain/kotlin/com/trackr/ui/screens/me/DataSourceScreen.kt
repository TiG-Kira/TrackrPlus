package com.trackr.ui.screens.me

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import com.trackr.core.designsystem.ui.AlertDialog
import com.trackr.core.designsystem.ui.Card
import com.trackr.core.designsystem.ui.CardDefaults
import com.trackr.core.designsystem.ui.FilledTonalButton
import com.trackr.core.designsystem.ui.HorizontalDivider
import com.trackr.core.designsystem.ui.Icon
import com.trackr.core.designsystem.ui.IconButton
import com.trackr.core.designsystem.ui.ListItem
import com.trackr.core.designsystem.ui.ListItemDefaults
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.ui.RadioButton
import com.trackr.core.designsystem.ui.Scaffold
import com.trackr.core.designsystem.ui.Text
import com.trackr.core.designsystem.ui.TextButton
import com.trackr.ui.components.common.TrackrMiuixTopBar as TopAppBar
import com.trackr.core.model.EngineMode
import com.trackr.core.designsystem.ui.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackr.core.designsystem.component.dashboard.DashChip
import com.trackr.core.designsystem.component.dashboard.DashRow
import com.trackr.core.designsystem.component.dashboard.DashTile
import com.trackr.core.designsystem.component.dashboard.DashTop
import com.trackr.core.designsystem.component.dashboard.InstrumentLabel
import com.trackr.core.designsystem.component.dashboard.SignalDot
import com.trackr.core.designsystem.resources.Res
import com.trackr.core.designsystem.resources.action_back
import com.trackr.core.designsystem.resources.action_cancel
import com.trackr.core.designsystem.resources.ic_check
import com.trackr.core.designsystem.resources.ic_chevron_right
import com.trackr.core.designsystem.resources.ic_plus
import com.trackr.feature.me.resources.Res as MeRes
import com.trackr.feature.me.resources.me_data_source
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.glass.MiuixGlassIcons
import top.yukonga.miuix.kmp.icon.glass.*
import com.trackr.core.designsystem.ui.TrackrSymbolIcons


/**
 * 「数据源」统一列表页（08C）：
 * - 本地 JSON 规则与自建服务一视同仁，统一呈现为数据源列表；
 * - 当前在用的数据源置顶为主卡，直接提供「停用」与「查看详情」；
 * - 其余已添加的数据源列于下方，点左侧圆点一键切换，点卡片进入详情页；
 * - 底部悬浮统一主按钮「添加数据源」。
 */
@Composable
fun DataSourceScreen(
    state: DataSourceUiState,
    onEvent: (DataSourceEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TrackrTheme.colorScheme
    var confirmDisconnect by rememberSaveable { mutableStateOf(false) }

    val totalCount = state.rules.size + if (state.protocolConfigured) 1 else 0
    val activeRule = state.rules.firstOrNull { it.active }
    val inactiveRules = state.rules.filterNot { it.active }
    val showInactiveProtocol = state.protocolConfigured && !state.protocolInUse

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = colors.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { MeMessageHost(state.userMessages) { onEvent(DataSourceEvent.MessageShown(it)) } },
        topBar = {
            TrackrTheme.kit.topBar.Render(bento = {
                DashTop(
                    title = stringResource(MeRes.string.me_data_source),
                    subtitle = if (totalCount > 0) "DATA SOURCES · $totalCount" else "DATA SOURCES",
                    back = { onEvent(DataSourceEvent.Back) },
                    actions = { Spacer(Modifier.size(44.dp)) }
                )
            }, classic = {
                TopAppBar(
                    title = stringResource(MeRes.string.me_data_source),
                    navigationIcon = {
                        GlassIconButton(onClick = { onEvent(DataSourceEvent.Back) }) {
                            Icon(
                                imageVector = TrackrSymbolIcons.Back,
                                contentDescription = stringResource(Res.string.action_back)
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            })
        },
        bottomBar = {
            SettingsActionBar("添加数据源", "btn_add_rule", leadingIcon = {
                Icon(vectorResource(Res.drawable.ic_plus), null, Modifier.size(20.dp))
            }) { onEvent(DataSourceEvent.AddRule) }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("data_source_list")
                .padding(bottom = innerPadding.calculateBottomPadding()),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                end = 16.dp,
                bottom = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. 当前使用中的数据源
            if (activeRule != null) {
                item(key = "active_rule_${activeRule.digest}") {
                    ActiveSourceHeroTile(
                        title = activeRule.name,
                        subtitle = if (activeRule.hostCount > 1) {
                            "${activeRule.hosts.substringBefore("、")} · ${activeRule.hostCount} HOSTS"
                        } else {
                            activeRule.hosts
                        },
                        typeBadge = "JSON 规则",
                        testTag = "saved_rule_${activeRule.digest}",
                        onDisconnect = { confirmDisconnect = true },
                        onOpenDetail = { onEvent(DataSourceEvent.OpenRuleDetail(activeRule.digest)) }
                    )
                }
            } else if (state.protocolInUse) {
                item(key = "active_protocol") {
                    ActiveSourceHeroTile(
                        title = state.protocolHost.ifBlank { "自建服务" },
                        subtitle = state.protocolBaseUrl,
                        typeBadge = "PROTOCOL V1",
                        testTag = "saved_protocol",
                        onDisconnect = { confirmDisconnect = true },
                        onOpenDetail = { onEvent(DataSourceEvent.OpenProtocolDetail) }
                    )
                }
            } else {
                item(key = "active_builtin") {
                    BuiltinSourceHeroTile(
                        engineMode = state.engineMode,
                        onSelect = { onEvent(DataSourceEvent.UseBuiltin(it)) }
                    )
                }
            }

            // 2. 其他已添加的数据源（未启用规则 + 未启用自建服务）
            if (inactiveRules.isNotEmpty() || showInactiveProtocol) {
                item(key = "other_header") {
                    TrackrTheme.kit.settingsRows.Render(classic = {
                        Text(
                            "已添加 · 点圆点切换，点卡片看详情",
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                            style = TrackrTheme.typography.labelLarge,
                            color = colors.onSurfaceVariant
                        )
                    }, bento = {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp, end = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            InstrumentLabel(
                                text = if (state.active != null) "OTHER SOURCES · 已添加" else "SOURCES · 已添加",
                                size = 11
                            )
                            InstrumentLabel("点圆点切换 · 点卡片看详情", size = 10)
                        }
                    })
                }

                items(items = inactiveRules, key = { "inactive_rule_${it.digest}" }) { rule ->
                    InactiveSourceTile(
                        title = rule.name,
                        subtitle = rule.hosts,
                        typeBadge = "规则",
                        rowTag = "saved_rule_${rule.digest}",
                        switchTag = "switch_rule_${rule.digest}",
                        onSwitch = { onEvent(DataSourceEvent.UseRule(rule.digest)) },
                        onOpenDetail = { onEvent(DataSourceEvent.OpenRuleDetail(rule.digest)) }
                    )
                }

                if (showInactiveProtocol) {
                    item(key = "inactive_protocol") {
                        InactiveSourceTile(
                            title = state.protocolHost.ifBlank { "自建服务" },
                            subtitle = state.protocolBaseUrl,
                            typeBadge = "PROTOCOL V1",
                            rowTag = "saved_protocol",
                            switchTag = "switch_protocol",
                            onSwitch = { onEvent(DataSourceEvent.UseProtocol) },
                            onOpenDetail = { onEvent(DataSourceEvent.OpenProtocolDetail) }
                        )
                    }
                }
            }

            // 3. 合规说明
            item(key = "disclaimer") {
                Text(
                    text = "内置「车来了」「掌公数据」「灵致数据」三个数据源，无需配置即可查车，点选即可切换。\n也可导入本地 JSON 规则或连接自建服务覆盖内置源；数据来源与合规性由你自行负责。",
                    style = TrackrTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }
    }

    val activeToStop = state.active
    if (confirmDisconnect && activeToStop != null) {
        ConfirmDialog(
            title = "停用数据源？",
            text = when {
                activeToStop.isRule -> "规则「${activeToStop.title}」会留在列表里，随时可以再选。停用后查不了实时公交。"
                else -> "会清掉自建服务的地址和令牌。停用后查不了实时公交。"
            },
            confirmLabel = "停用",
            destructive = true,
            onConfirm = {
                onEvent(DataSourceEvent.Disconnect)
                confirmDisconnect = false
            },
            onDismiss = { confirmDisconnect = false }
        )
    }
}

/**
 * 内置数据源选择卡：车来了 / 掌公数据 / 灵致数据。
 * 当前生效的那一个高亮并带「使用中」标记，点另一个立即切换（走 [DataSourceEvent.UseBuiltin]）。
 */
@Composable
private fun BuiltinSourceHeroTile(
    engineMode: EngineMode,
    onSelect: (EngineMode) -> Unit
) {
    val colors = TrackrTheme.colorScheme
    val effective = if (engineMode == EngineMode.CUSTOM) EngineMode.CHELAILE else engineMode
    Card(
        modifier = Modifier.fillMaxWidth().testTag("builtin_chelaile_source"),
        shape = TrackrTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer)
    ) {
        Column(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.background(colors.primaryContainer, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(vectorResource(Res.drawable.ic_check), null, Modifier.size(16.dp), tint = colors.onPrimaryContainer)
                Text(
                    "使用中 · 内置数据源",
                    style = TrackrTheme.typography.labelMedium,
                    color = colors.onPrimaryContainer
                )
            }
            BUILTIN_SOURCES.forEach { source ->
                val selected = source.first == effective
                BuiltinSourceRow(
                    title = source.second,
                    subtitle = source.third,
                    selected = selected,
                    testTag = "builtin_source_${source.first.name.lowercase()}",
                    modifier = Modifier.fillMaxWidth().clickable {
                        if (source.first != effective) onSelect(source.first)
                    }
                )
            }
        }
    }
}

/** 内置源展示顺序与说明（车来了 / 掌公数据 / 灵致数据） */
private val BUILTIN_SOURCES = listOf(
    Triple(EngineMode.CHELAILE, "车来了", "全国 400+ 城市实时公交 · 自动按定位选城"),
    Triple(EngineMode.MYGOLBS, "掌公数据", "掌上公交全国实时数据 · 县级城市覆盖广"),
    Triple(EngineMode.LENZ, "灵致数据", "朗斯掌上出行 · 县级线路与掌上出行时刻表"),
)

@Composable
private fun BuiltinSourceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colors = TrackrTheme.colorScheme
    Row(
        modifier = modifier
            .clip(TrackrTheme.shapes.large)
            .background(if (selected) colors.primaryContainer.copy(alpha = 0.55f) else colors.surfaceContainerLow)
            .testTag(testTag)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = TrackrTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) colors.onPrimaryContainer else colors.onSurface
            )
            Text(
                text = subtitle,
                style = TrackrTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Text(
                text = "使用中",
                style = TrackrTheme.typography.labelMedium,
                color = colors.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun ActiveSourceHeroTile(
    title: String,
    subtitle: String,
    typeBadge: String,
    testTag: String,
    onDisconnect: () -> Unit,
    onOpenDetail: () -> Unit
) {
    TrackrTheme.kit.hero.Render(classic = {
        val colors = TrackrTheme.colorScheme
        Card(
            modifier = Modifier.fillMaxWidth().testTag(testTag)
                .selectable(selected = true, role = Role.RadioButton, onClick = onOpenDetail),
            shape = TrackrTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.background(colors.primaryContainer, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(vectorResource(Res.drawable.ic_check), null, Modifier.size(16.dp), tint = colors.onPrimaryContainer)
                    Text(
                        "使用中 · $typeBadge",
                        style = TrackrTheme.typography.labelMedium,
                        color = colors.onPrimaryContainer
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, style = TrackrTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, style = TrackrTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onDisconnect, Modifier.testTag("btn_disconnect_source")) {
                        Text("停用", color = colors.onSurfaceVariant)
                    }
                    FilledTonalButton(onOpenDetail) {
                        Text("查看详情")
                        Icon(vectorResource(Res.drawable.ic_chevron_right), null, Modifier.size(18.dp))
                    }
                }
            }
        }
    }, bento = {
        val ink = TrackrTheme.colorScheme.inverseOnSurface
        val muted = ink.copy(alpha = 0.68f)
        val chipBg = ink.copy(alpha = 0.12f)
        val divider = ink.copy(alpha = 0.12f)

        DashTile(
            modifier = Modifier
                .testTag(testTag)
                .selectable(selected = true, role = Role.RadioButton, onClick = onOpenDetail),
            inverse = true,
            padding = 18,
            gap = 12
        ) {
            DashRow {
                SignalDot()
                InstrumentLabel("ACTIVE · 使用中", Modifier.weight(1f), color = ink.copy(alpha = 0.85f), size = 10)
                DashChip(label = typeBadge, background = chipBg, ink = ink, size = 10)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    fontSize = 19.sp,
                    lineHeight = 25.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    fontFamily = FontFamily.Monospace,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(color = divider)
            DashRow {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(chipBg)
                        .clickable(onClick = onDisconnect)
                        .testTag("btn_disconnect_source")
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    InstrumentLabel("停用", color = ink, size = 11)
                }
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onOpenDetail)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    InstrumentLabel("查看详情", color = ink, size = 11)
                    Icon(
                        imageVector = vectorResource(Res.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = ink,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    })
}

@Composable
private fun InactiveSourceTile(
    title: String,
    subtitle: String,
    typeBadge: String,
    rowTag: String,
    switchTag: String,
    onSwitch: () -> Unit,
    onOpenDetail: () -> Unit
) {
    val colors = TrackrTheme.colorScheme
    TrackrTheme.kit.settingsRows.Render(classic = {
        ListItem(
            onClick = onOpenDetail,
            modifier = Modifier.clip(TrackrTheme.shapes.large).testTag(rowTag),
            colors = ListItemDefaults.colors(containerColor = colors.surfaceContainer),
            supportingContent = { Text(subtitle) },
            overlineContent = { Text(typeBadge) },
            leadingContent = {
                RadioButton(false, onSwitch, Modifier.testTag(switchTag))
            },
            trailingContent = { Icon(vectorResource(Res.drawable.ic_chevron_right), "查看详情") }
        ) { Text(title) }
    }, bento = {
        DashTile(
            modifier = Modifier.testTag(rowTag),
            padding = 0,
            gap = 0
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 左侧圆点：一键切换启用（独立点击热区，不与右侧进详情合并语义）
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .selectable(selected = false, role = Role.RadioButton, onClick = onSwitch)
                        .testTag(switchTag),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .border(1.5.dp, colors.outline, CircleShape)
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenDetail)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = title,
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            DashChip(label = typeBadge, background = colors.background, ink = colors.onSurfaceVariant, size = 9)
                        }
                        Text(
                            text = subtitle,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            fontFamily = FontFamily.Monospace,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = vectorResource(Res.drawable.ic_chevron_right),
                        contentDescription = "查看详情",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    })
}

@Composable
internal fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    destructive: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = if (text.isBlank()) null else {
            { Text(text) }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirmLabel,
                    color = if (destructive) TrackrTheme.colorScheme.error else Color.Unspecified
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } }
    )
}
