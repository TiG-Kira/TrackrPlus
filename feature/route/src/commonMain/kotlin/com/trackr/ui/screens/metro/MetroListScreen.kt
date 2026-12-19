package com.trackr.ui.screens.metro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trackr.core.designsystem.resources.Res
import com.trackr.core.designsystem.resources.action_back
import com.trackr.core.designsystem.resources.ic_chevron_right
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.ui.Icon
import com.trackr.core.designsystem.ui.TrackrSymbolIcons
import com.trackr.core.designsystem.ui.Scaffold
import com.trackr.core.designsystem.ui.Surface
import com.trackr.core.designsystem.ui.Text
import com.trackr.core.designsystem.ui.TopAppBarDefaults
import com.trackr.ui.components.common.TrackrMiuixTopBar as TopAppBar
import com.trackr.core.model.MetroLine
import com.trackr.core.network.remote.amap.AmapMetroCityCatalog
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import top.yukonga.miuix.kmp.glass.GlassIconButton

/**
 * 城市地铁线路列表：顶部城市 chip 横向选择（43 城），下面按线路标志色列出线路卡片。
 * 静态数据（高德地铁图），不显示列车实时位置。
 */
@Composable
fun MetroListScreen(
    viewModel: MetroViewModel,
    initialCity: String,
    cityNameFromNav: String = "",
    onBack: () -> Unit,
    onOpenLine: (city: String, line: MetroLine) -> Unit,
    modifier: Modifier = Modifier
) {
    val startCity = cityNameFromNav.ifBlank { initialCity }.ifBlank { "深圳" }
    // 记住当前选中的城市（切城市后列表刷新）
    var selectedCity by androidx.compose.runtime.saveable.rememberSaveable(startCity) {
        androidx.compose.runtime.mutableStateOf(startCity)
    }
    val city = selectedCity

    LaunchedEffect(city) { viewModel.load(city) }
    val state by viewModel.lines.collectAsState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = "地铁线路",
                navigationIcon = {
                    GlassIconButton(onClick = onBack) {
                        Icon(
                            imageVector = TrackrSymbolIcons.Back,
                            contentDescription = stringResource(Res.string.action_back)
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "选择城市（${AmapMetroCityCatalog.supportedCities.size} 城）",
                    style = TrackrTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            item {
                // 城市 chip 用 FlowRow 排版
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AmapMetroCityCatalog.supportedCities.sorted().forEach { name ->
                        val active = name == city
                        Surface(
                            onClick = { selectedCity = name },
                            shape = RoundedCornerShape(16.dp),
                            color = if (active) TrackrTheme.colorScheme.primary else TrackrTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clip(RoundedCornerShape(16.dp))
                        ) {
                            Text(
                                text = name,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                color = if (active) TrackrTheme.colorScheme.onPrimary else TrackrTheme.colorScheme.onSurface,
                                style = TrackrTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
            item {
                Text(
                    text = "$city 地铁线路（静态站点数据，无列车实时位置）",
                    style = TrackrTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            when (val s = state) {
                is MetroViewModel.UiState.Loading, MetroViewModel.UiState.Idle -> {
                    item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text(text = "加载中…", color = TrackrTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                is MetroViewModel.UiState.Error -> {
                    item {
                        Text(
                            text = "加载失败：${s.message}",
                            color = TrackrTheme.colorScheme.error,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                is MetroViewModel.UiState.Success -> {
                    if (s.data.lines.isEmpty()) {
                        item {
                            Text(
                                text = "暂无 $city 的地铁数据",
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                textAlign = TextAlign.Center,
                                color = TrackrTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(s.data.lines, key = { it.id + it.name }) { line ->
                            MetroLineCard(line = line, onClick = { onOpenLine(city, line) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetroLineCard(line: MetroLine, onClick: () -> Unit) {
    val color = parseHexColor(line.colorHex) ?: TrackrTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = TrackrTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 线路色条 + 短名
            Surface(
                color = color,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(width = 44.dp, height = 32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = line.baseName.removePrefix("地铁").replace("号线", "").ifBlank { "线" },
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        style = TrackrTheme.typography.titleSmall
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = line.name, fontWeight = FontWeight.Bold, style = TrackrTheme.typography.bodyLarge)
                Text(
                    text = "${line.fromStopName} → ${line.toStopName} · 共 ${line.stations.size} 站",
                    style = TrackrTheme.typography.bodySmall,
                    color = TrackrTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = vectorResource(Res.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = TrackrTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 把 RRGGBB 解析为 Compose Color（commonMain，纯 Kotlin） */
internal fun parseHexColor(hex: String): Color? {
    val text = hex.trim().removePrefix("#")
    if (text.length != 6 || !text.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }) return null
    val value = text.toLongOrNull(16) ?: return null
    return Color(0xFF000000L or value)
}
