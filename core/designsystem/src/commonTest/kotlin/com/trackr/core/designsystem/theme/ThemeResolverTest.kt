package com.trackr.core.designsystem.theme

import com.trackr.core.designsystem.theme.specs.PageTransitionStyle
import com.trackr.core.designsystem.theme.specs.TrackrMotionSpec
import com.trackr.core.model.IconPackStyle
import com.trackr.core.model.RouteRailStyle
import com.trackr.core.model.TabBarStyle
import com.trackr.core.model.UiMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThemeResolverTest {

    @Test
    fun standard_resolvesMiuixScheme() {
        val resolved = ThemeResolver.resolve(UiMode.Standard)

        assertEquals(UiMode.Standard, resolved.uiMode)
        assertEquals(StandardTokens, resolved.tokens)
        assertEquals(RouteRailStyle.ContinuousLine, resolved.specs.layout.routeRail)
        assertEquals(PageTransitionStyle.SharedAxis, resolved.specs.motion.navigation.pageTransition)
        assertTrue(resolved.specs.motion.sharedElementsEnabled)
        assertTrue(resolved.specs.motion.microMotionEnabled)
        assertFalse(resolved.specs.motion.reducedMotion)
        assertEquals(TabBarStyle.ClassicDocked, resolved.tabBar)
        assertEquals(IconPackStyle.LineVector, resolved.iconPack)
        assertFalse(resolved.supportsDynamicColor)
    }

    @Test
    fun elder_resolvesLargeTouchTargetsAndCalmMotion() {
        val resolved = ThemeResolver.resolve(UiMode.Elder)

        assertEquals(UiMode.Elder, resolved.uiMode)
        assertEquals(ElderTokens, resolved.tokens)
        assertEquals(ElderDimens, resolved.tokens.dimens)
        assertEquals(StandardDimens, ThemeResolver.resolve(UiMode.Standard).tokens.dimens)
        assertEquals(RouteRailStyle.ContinuousLine, resolved.specs.layout.routeRail)
        assertEquals(PageTransitionStyle.FadeOnly, resolved.specs.motion.navigation.pageTransition)
        assertFalse(resolved.specs.motion.transit.pulseEnabled)
        assertFalse(resolved.specs.motion.sharedElementsEnabled)
        assertFalse(resolved.specs.motion.microMotionEnabled)
        assertEquals(TabBarStyle.ClassicDocked, resolved.tabBar)
        assertEquals(IconPackStyle.LineVector, resolved.iconPack)
        assertFalse(resolved.supportsDynamicColor)
    }

    @Test
    fun reducedMotion_overridesEveryUiMode() {
        for (uiMode in UiMode.entries) {
            val resolved = ThemeResolver.resolve(uiMode = uiMode, reducedMotion = true)
            assertEquals(TrackrMotionSpec.Reduced, resolved.specs.motion)
            assertTrue(resolved.specs.motion.reducedMotion)
            assertEquals(PageTransitionStyle.Instant, resolved.specs.motion.navigation.pageTransition)
            assertFalse(resolved.specs.motion.panel.animateSize)
            assertFalse(resolved.specs.motion.transit.pulseEnabled)
            assertFalse(resolved.specs.motion.transit.animateBusMovement)
            assertFalse(resolved.specs.motion.sharedElementsEnabled)
            assertFalse(resolved.specs.motion.microMotionEnabled)
        }
    }

    @Test
    fun defaultResolve_matchesStandardWithoutReducedMotion() {
        val resolved = ThemeResolver.resolve(UiMode.Standard)
        assertFalse(resolved.specs.motion.reducedMotion)
    }
}
