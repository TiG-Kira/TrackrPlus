package com.trackr.service

import android.app.Notification
import android.content.Context
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import androidx.test.core.app.ApplicationProvider
import com.trackr.R
import com.trackr.core.designsystem.theme.ThemeResolver
import com.trackr.core.model.TrackingSessionState
import com.trackr.core.model.UiMode
import com.trackr.core.testing.FakeSettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import androidx.compose.ui.graphics.toArgb

@RunWith(RobolectricTestRunner::class)
class NotificationThemeTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val settings = FakeSettingsRepository()
    private val notifier = LiveProgressNotifier({ true }, { null }, { false }, settings = settings)
    private val state = TrackingSessionState(
        isActive = true, lineName = "49路", targetStopName = "体育馆",
        startTrackingOrder = 1, targetOrder = 6, currentBusOrder = 3, stopsRemaining = 3,
    )

    private fun readableAccent(color: Int): Int {
        var result = color
        while (ColorUtils.calculateContrast(Color.WHITE, result) < 4.5) {
            result = ColorUtils.blendARGB(result, Color.BLACK, 0.1f)
        }
        return result
    }

    @Test
    fun notificationKeepsIconsActionsAndPrivateLockScreen() {
        val original = notifier.buildNotification(context, state)
        for (mode in UiMode.entries) {
            settings.setUiMode(mode)
            val notification = notifier.buildNotification(context, state)
            val scheme = ThemeResolver.resolve(mode).tokens.colorScheme(darkTheme = false)
            val expectedAccent = readableAccent(scheme.primary.toArgb())
            assertEquals(R.drawable.ic_stat_trackr, notification.smallIcon.resId)
            assertEquals(expectedAccent, notification.color)
            assertEquals(R.drawable.ic_stat_trackr, notification.publicVersion.smallIcon.resId)
            assertEquals(expectedAccent, notification.publicVersion.color)
            assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
            assertEquals(
                original.publicVersion.extras.getString(Notification.EXTRA_TITLE),
                notification.publicVersion.extras.getString(Notification.EXTRA_TITLE)
            )
            assertEquals(original.actions.map { it.title }, notification.actions.map { it.title })
            val stop = notification.actions.single { it.title.toString() == "结束追踪" }
            assertEquals(TrackingActionReceiver.ACTION_STOP_TRACKING, shadowOf(stop.actionIntent).savedIntent.action)
            assertEquals(
                original.extras.getInt(Notification.EXTRA_PROGRESS),
                notification.extras.getInt(Notification.EXTRA_PROGRESS)
            )
            val theme = notifier.themes.current(context)
            assertEquals(scheme.secondary.toArgb(), theme.progress)
            assertEquals(scheme.outline.toArgb(), theme.upcoming)
            assertTrue(ColorUtils.calculateContrast(Color.WHITE, theme.accent) >= 4.5)
        }
    }
}
