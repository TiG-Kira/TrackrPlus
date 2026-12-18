package com.trackr.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.trackr.core.designsystem.ui.Checkbox
import com.trackr.core.designsystem.ui.Icon
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.ui.ModalBottomSheet
import com.trackr.core.designsystem.ui.SheetValue
import com.trackr.core.designsystem.ui.Surface
import com.trackr.core.designsystem.ui.Text
import com.trackr.core.designsystem.ui.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackr.core.designsystem.resources.Res
import com.trackr.core.designsystem.resources.ic_qr_code
import com.trackr.core.designsystem.resources.transit_code
import com.trackr.core.model.TransitCodeProvider
import com.trackr.feature.line.resources.Res as LineRes
import com.trackr.feature.line.resources.line_code_alipay
import com.trackr.feature.line.resources.line_code_long_press
import com.trackr.feature.line.resources.line_code_pick
import com.trackr.feature.line.resources.line_code_remember
import com.trackr.feature.line.resources.line_code_unionpay
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

/**
 * 乘车码快捷唤醒 BottomSheet 选择弹窗（支持支付宝与云闪付）
 */
@Composable
fun TransitCodeBottomSheet(
    onDismiss: () -> Unit,
    onSelectProvider: (provider: TransitCodeProvider, saveAsDefault: Boolean) -> Unit
) {
    // 跳过半展开：锚点只有收起 / 完全展开
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    var rememberChoice by remember { mutableStateOf(false) }

    val alipayColor = Color(0xFF1677FF)
    val unionpayColor = Color(0xFFE60012)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = TrackrTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = stringResource(Res.string.transit_code),
                style = TrackrTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = TrackrTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(LineRes.string.line_code_pick),
                style = TrackrTheme.typography.bodySmall,
                color = TrackrTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 1. 支付宝乘车码选项卡
            Surface(
                onClick = { onSelectProvider(TransitCodeProvider.ALIPAY, rememberChoice) },
                shape = TrackrTheme.shapes.medium,
                color = alipayColor.copy(alpha = 0.08f),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = alipayColor,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = vectorResource(Res.drawable.ic_qr_code),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.padding(8.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(LineRes.string.line_code_alipay),
                            style = TrackrTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = TrackrTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 2. 云闪付乘车码选项卡
            Surface(
                onClick = { onSelectProvider(TransitCodeProvider.UNIONPAY, rememberChoice) },
                shape = TrackrTheme.shapes.medium,
                color = unionpayColor.copy(alpha = 0.08f),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = unionpayColor,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = vectorResource(Res.drawable.ic_qr_code),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.padding(8.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(LineRes.string.line_code_unionpay),
                            style = TrackrTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = TrackrTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3. 记住选择勾选框
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { rememberChoice = !rememberChoice }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Checkbox(
                    checked = rememberChoice,
                    onCheckedChange = { rememberChoice = it }
                )
                Spacer(modifier = Modifier.width(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(LineRes.string.line_code_remember),
                        style = TrackrTheme.typography.bodySmall,
                        color = TrackrTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(LineRes.string.line_code_long_press),
                        style = TrackrTheme.typography.labelSmall,
                        color = TrackrTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
