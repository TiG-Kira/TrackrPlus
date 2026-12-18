package com.trackr.service

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.trackr.R
import com.trackr.core.data.repository.SettingsRepository
import com.trackr.core.designsystem.theme.ThemeResolver
import com.trackr.core.model.IconPackStyle
import com.trackr.core.model.UiMode

internal data class NotificationTheme(
    val icon: Int,
    val accent: Int,
    val progress: Int,
    val upcoming: Int,
)

/** 通知由 System UI 决定明暗。取浅色方案的深色前景，避免染色锁屏卡片浅底浅字 (#31)。 */
internal class NotificationThemes(private val settings: SettingsRepository?) {
    private data class Inputs(
        val mode: UiMode,
        val configuration: Configuration,
    )

    private var cached: Pair<Inputs, NotificationTheme>? = null

    @Synchronized
    fun current(context: Context): NotificationTheme {
        val inputs = Inputs(
            mode = settings?.uiMode?.value ?: UiMode.Standard,
            configuration = context.resources.configuration,
        )
        cached?.let { (key, value) -> if (key == inputs) return value }
        val theme = resolve(inputs)
        cached = inputs.copy(configuration = Configuration(inputs.configuration)) to theme
        return theme
    }

    private fun resolve(inputs: Inputs): NotificationTheme {
        val resolved = ThemeResolver.resolve(inputs.mode)
        val icon = when (resolved.iconPack) {
            IconPackStyle.LineVector -> R.drawable.ic_stat_trackr
            IconPackStyle.PixelDotMatrix -> R.drawable.ic_stat_trackr_matrix
        }
        val scheme = resolved.tokens.colorScheme(darkTheme = false)
        return NotificationTheme(
            icon = icon,
            accent = readableAccent(scheme.primary.toArgb()),
            progress = scheme.secondary.toArgb(),
            upcoming = scheme.outline.toArgb(),
        )
    }

    private fun readableAccent(color: Int): Int {
        var result = color
        while (ColorUtils.calculateContrast(android.graphics.Color.WHITE, result) < 4.5) {
            result = ColorUtils.blendARGB(result, android.graphics.Color.BLACK, 0.1f)
        }
        return result
    }
}
