package com.trackr.ui.screens.me

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import com.trackr.core.designsystem.ui.Card
import com.trackr.core.designsystem.ui.CardDefaults
import com.trackr.core.designsystem.ui.Icon
import com.trackr.core.designsystem.ui.IconButton
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.ui.OutlinedTextField
import com.trackr.core.designsystem.ui.Scaffold
import com.trackr.core.designsystem.ui.Text
import com.trackr.core.designsystem.ui.TextButton
import com.trackr.ui.components.common.TrackrMiuixTopBar as TopAppBar
import com.trackr.core.designsystem.ui.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trackr.core.designsystem.component.dashboard.DashButton
import com.trackr.core.designsystem.component.dashboard.DashTile
import com.trackr.core.designsystem.component.dashboard.DashTop
import com.trackr.core.designsystem.component.dashboard.InstrumentLabel
import com.trackr.core.designsystem.resources.Res
import com.trackr.core.designsystem.resources.action_back
import com.trackr.core.designsystem.resources.action_clear
import com.trackr.core.designsystem.resources.action_copy
import com.trackr.core.designsystem.resources.ic_chevron_right
import com.trackr.feature.me.resources.Res as MeRes
import com.trackr.feature.me.resources.me_amap_android_key
import com.trackr.feature.me.resources.me_amap_android_key_hint
import com.trackr.feature.me.resources.me_amap_bind_title
import com.trackr.feature.me.resources.me_amap_copy_both
import com.trackr.feature.me.resources.me_amap_intro_1
import com.trackr.feature.me.resources.me_amap_ios_intro
import com.trackr.feature.me.resources.me_amap_open_console
import com.trackr.feature.me.resources.me_amap_package
import com.trackr.feature.me.resources.me_amap_save
import com.trackr.feature.me.resources.me_amap_sha1
import com.trackr.feature.me.resources.me_amap_title
import com.trackr.feature.me.resources.me_amap_unreadable
import com.trackr.feature.me.resources.me_amap_web_key
import com.trackr.feature.me.resources.me_amap_web_key_hint
import com.trackr.feature.me.resources.me_amap_web_key_optional
import com.trackr.ui.platform.plainTextClipEntry
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.glass.MiuixGlassIcons
import top.yukonga.miuix.kmp.icon.glass.*
import com.trackr.core.designsystem.ui.TrackrSymbolIcons


/**
 * 高德 Key 子页（第 25 步把原来的对话框改成「我的」页签里的子页）。
 *
 * 两个槽各写各的、互不回落：Android 平台 Key 决定地图出不出图，Web 服务 Key 只给云端算路用。
 * 页面只显示平台确实有的槽（`showAndroidSlot`）；包名和签名 SHA-1 由 ViewModel 从平台能力读出来，方便复制去控制台绑定。
 */
@Composable
fun AmapKeyScreen(
    state: AmapKeyUiState,
    onEvent: (AmapKeyEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboard.current
    val clipboardScope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current

    fun copy(text: String, what: String) {
        clipboardScope.launch { clipboard.setClipEntry(plainTextClipEntry(text)) }
        onEvent(AmapKeyEvent.Copied(what))
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { MeMessageHost(state.userMessages) { onEvent(AmapKeyEvent.MessageShown(it)) } },
        topBar = {
            val title = stringResource(MeRes.string.me_amap_title)
            val back = { onEvent(AmapKeyEvent.Back) }
            TrackrTheme.kit.topBar.Render(bento = {
                DashTop(title, subtitle = "AMAP KEY", back = back) { Spacer(Modifier.size(44.dp)) }
            }, classic = {
                TopAppBar(
                    title = title,
                    navigationIcon = {
                        GlassIconButton(onClick = back) {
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
            SettingsActionBar(stringResource(MeRes.string.me_amap_save), "btn_amap_key_save", state.canSave) {
                onEvent(AmapKeyEvent.Save)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                end = 16.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "intro") {
                Text(
                    text = if (state.showAndroidSlot) stringResource(MeRes.string.me_amap_intro_1)
                    else stringResource(MeRes.string.me_amap_ios_intro),
                    style = TrackrTheme.typography.bodySmall,
                    color = TrackrTheme.colorScheme.onSurfaceVariant
                )
            }

            item(key = "identity") {
                val copyBoth = {
                    val text = buildString {
                        append("包名：${state.appId}")
                        state.sha1?.takeIf { it.isNotBlank() }?.let { append("\nSHA-1：$it") }
                    }
                    copy(text, "包名和 SHA-1")
                }
                val openConsole: () -> Unit = {
                    runCatching { uriHandler.openUri(AMAP_CONSOLE_URL) }
                        .onFailure { onEvent(AmapKeyEvent.OpenConsoleFailed) }
                }
                val copyLabel = stringResource(MeRes.string.me_amap_copy_both)
                val consoleLabel = stringResource(MeRes.string.me_amap_open_console)
                val title = stringResource(MeRes.string.me_amap_bind_title)
                val bindingInfo: @Composable () -> Unit = {
                    IdentityRow(
                        label = if (state.showAndroidSlot) stringResource(MeRes.string.me_amap_package) else "Bundle ID",
                        value = state.appId,
                        onCopy = { copy(state.appId, if (state.showAndroidSlot) "包名" else "Bundle ID") }
                    )
                    if (state.showAndroidSlot) {
                        Spacer(modifier = Modifier.height(8.dp))
                        IdentityRow(
                            label = stringResource(MeRes.string.me_amap_sha1),
                            value = state.sha1?.takeIf { it.isNotBlank() } ?: stringResource(MeRes.string.me_amap_unreadable),
                            onCopy = state.sha1?.takeIf { it.isNotBlank() }?.let { sha1 ->
                                { copy(sha1, "SHA-1") }
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                TrackrTheme.kit.hero.Render(classic = {
                    Card(colors = CardDefaults.cardColors(containerColor = TrackrTheme.colorScheme.surfaceContainerLow)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(title, style = TrackrTheme.typography.labelLarge)
                            Spacer(Modifier.height(8.dp))
                            bindingInfo()
                            FlowRow {
                                if (state.showAndroidSlot) {
                                    TextButton(copyBoth, Modifier.testTag("btn_copy_pkg_sha1")) { Text(copyLabel) }
                                }
                                TextButton(openConsole, Modifier.testTag("btn_open_amap_console")) { Text(consoleLabel) }
                            }
                        }
                    }
                }, bento = {
                    DashTile {
                        InstrumentLabel(title, size = 11)
                        bindingInfo()
                        if (state.showAndroidSlot) {
                            DashButton(copyLabel, Modifier.fillMaxWidth().testTag("btn_copy_pkg_sha1"),
                                primary = false, height = 44, onClick = copyBoth)
                        }
                        DashButton(consoleLabel, Modifier.fillMaxWidth().testTag("btn_open_amap_console"),
                            height = 44, onClick = openConsole)
                    }
                })
            }

            if (state.showAndroidSlot) {
                item(key = "android_key") {
                    KeyField(
                        state.androidInput, stringResource(MeRes.string.me_amap_android_key),
                        stringResource(MeRes.string.me_amap_android_key_hint), state.androidKeyValid,
                        state.androidHint, "input_amap_android_key"
                    ) { onEvent(AmapKeyEvent.EditAndroidKey(it)) }
                }
            }

            if (state.showIosSlot) item(key = "ios_key") {
                KeyField(
                    state.iosInput, "iOS 地图 Key（可选）", "", state.iosKeyValid,
                    state.iosHint, "input_amap_ios_key"
                ) { onEvent(AmapKeyEvent.EditIosKey(it)) }
            }

            item(key = "web_key") {
                KeyField(
                    state.webInput,
                    if (state.showAndroidSlot) stringResource(MeRes.string.me_amap_web_key_optional)
                    else stringResource(MeRes.string.me_amap_web_key),
                    stringResource(MeRes.string.me_amap_web_key_hint), state.webKeyValid,
                    state.webHint, "input_amap_web_key"
                ) { onEvent(AmapKeyEvent.EditWebKey(it)) }
            }

            if (state.showIosSlot && state.privacyConsented) item(key = "revoke_privacy") {
                TextButton(onClick = { onEvent(AmapKeyEvent.RevokePrivacy) }) { Text("撤回高德隐私授权") }
            }
            item(key = "status") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = vectorResource(Res.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = TrackrTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = state.statusText,
                        style = TrackrTheme.typography.bodySmall,
                        color = TrackrTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** 一行「标签 + 等宽值 + 复制按钮」 */
@Composable
private fun IdentityRow(
    label: String,
    value: String,
    onCopy: (() -> Unit)?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = TrackrTheme.typography.labelSmall,
                color = TrackrTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = TrackrTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = TrackrTheme.colorScheme.onSurface
            )
        }
        if (onCopy != null) {
            TextButton(onClick = onCopy) {
                Text(stringResource(Res.string.action_copy), style = TrackrTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun KeyField(
    value: String,
    label: String,
    placeholder: String,
    valid: Boolean,
    hint: String?,
    tag: String,
    onChange: (String) -> Unit
) {
    val clear: @Composable () -> Unit = {
        if (value.isNotEmpty()) {
            TextButton(onClick = { onChange("") }) {
                Text(stringResource(Res.string.action_clear), style = TrackrTheme.typography.labelSmall)
            }
        }
    }
    TrackrTheme.kit.settingsRows.Render(classic = {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth().testTag(tag),
            label = { Text(label) },
            placeholder = { Text(placeholder) },
            isError = !valid,
            supportingText = hint?.let { { Text(it) } },
            trailingIcon = clear,
            singleLine = true
        )
    }, bento = {
        DashTile {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InstrumentLabel(label, Modifier.weight(1f), size = 12)
                clear()
            }
            TonalInputField(value, onChange, placeholder, testTag = tag, label = label, errorMessage = hint?.takeUnless { valid })
            if (hint != null) {
                Text(hint, style = TrackrTheme.typography.bodySmall,
                    color = if (valid) TrackrTheme.colorScheme.onSurfaceVariant else TrackrTheme.colorScheme.error)
            }
        }
    })
}
