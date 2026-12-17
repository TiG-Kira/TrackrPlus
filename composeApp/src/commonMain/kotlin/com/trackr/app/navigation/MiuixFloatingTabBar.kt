package com.trackr.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.dropUnlessResumed
import com.trackr.app.bottomTabLabel
import com.trackr.core.navigation.ScreenKey
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 追客+ 浮动导航栏（miuix [FloatingNavigationBar] 胶囊容器 + 带文字的页签项）。
 *
 * - 外观：miuix 的 squircle 胶囊、surfaceContainer 底色与柔和投影；
 * - 底部再叠一层从透明到 surface 的渐隐蒙版，让列表滚到栏下方时自然渐隐；
 * - 动画（收起为左下小圆钮 / 还原）由 TrackrRoot 统一驱动，这里只负责展开态内容。
 */
internal class MiuixFloatingTabBar : AppTabBar {
    override val collapsesOnScroll: Boolean = true
    override val initialContentHeight = 78.dp

    @Composable
    override fun Content(
        tabs: List<ScreenKey>,
        selected: ScreenKey,
        onSelect: (ScreenKey) -> Unit,
        modifier: Modifier,
    ) {
        val surface = MiuixTheme.colorScheme.surface
        Box(modifier = modifier.fillMaxWidth()) {
            // 底栏渐隐：下实上虚，内容从栏后滚过时平滑淡出
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to surface.copy(alpha = 0.72f),
                            1f to surface,
                        )
                    )
            )
            FloatingNavigationBar(
                modifier = Modifier
                    .testTag("miuix_floating_tab_bar")
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp, bottom = 10.dp),
                color = MiuixTheme.colorScheme.surfaceContainer,
                cornerRadius = 28.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEach { key ->
                        MiuixTabItem(
                            key = key,
                            label = bottomTabLabel(key),
                            selected = selected == key,
                            onClick = dropUnlessResumed { onSelect(key) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiuixTabItem(
    key: ScreenKey,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val contentColor = if (selected) colors.primary else colors.onSurfaceVariantSummary
    val containerColor = if (selected) colors.primary.copy(alpha = 0.12f) else Color.Transparent
    Column(
        modifier = Modifier
            .width(72.dp)
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(containerColor)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .testTag("floating_tab_${key::class.simpleName}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppTabIcon(key, contentDescription = label, tint = contentColor, size = 22.dp)
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

/** 导航栏收起后停在左下角的小圆钮：显示当前页签图标，点击还原导航栏。 */
@Composable
internal fun CollapsedNavOrb(
    key: ScreenKey,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(colors.surfaceContainer)
            .selectable(selected = false, onClick = onClick, role = Role.Button)
            .testTag("collapsed_nav_orb"),
        contentAlignment = Alignment.Center,
    ) {
        AppTabIcon(key, contentDescription = bottomTabLabel(key), tint = colors.onSurfaceContainer, size = 24.dp)
    }
}
