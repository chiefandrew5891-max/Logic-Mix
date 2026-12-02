package com.akynex.logicmix

import com.akynex.logicmix.feature.splash.SplashMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashMotionTest {
    @Test fun segmentsStartAndEndAtRest() {
        assertEquals(0f, SplashMotion.amplitude(0f), 0f)
        assertEquals(0f, SplashMotion.amplitude(SplashMotion.DURATION), 1e-6f)
        assertEquals(0f, SplashMotion.orbitEnergy(SplashMotion.DURATION), 1e-6f)
        SplashMotion.Segment.values().forEach { assertEquals(0f, SplashMotion.spread(it, SplashMotion.DURATION), 1e-5f) }
    }

    @Test fun travelStaysWithinThreeToSevenPercent() {
        SplashMotion.Segment.values().filter { it != SplashMotion.Segment.Core }.forEach {
            val a = SplashMotion.amplitudeFor(it)
            assertTrue(a >= SplashMotion.MIN_AMPLITUDE && a <= SplashMotion.MAX_AMPLITUDE)
        }
    }

    @Test fun fadesInAndOut() {
        assertEquals(0f, SplashMotion.appear(0f), 0f)
        assertEquals(1f, SplashMotion.appear(0.5f), 0f)
        assertEquals(1f, SplashMotion.overlayAlpha(5.0f), 0f)
        assertEquals(0f, SplashMotion.overlayAlpha(SplashMotion.DURATION), 1e-6f)
    }

    @Test fun orbitAcceleratesSmoothlyToTopSpeed() {
        assertEquals(0f, SplashMotion.orbitTurns(0.4f), 0f)
        assertEquals(SplashMotion.ORBIT_START_SPEED, SplashMotion.orbitSpeed(0.5f), 1e-6f)
        assertEquals(SplashMotion.ORBIT_TOP_SPEED, SplashMotion.orbitSpeed(3.5f), 1e-6f)
        var prevTurns = 0f
        var prevSpeed = 0f
        var t = 0.5f
        while (t < 6f) {
            val turns = SplashMotion.orbitTurns(t)
            val v = SplashMotion.orbitSpeed(t)
            assertTrue(turns >= prevTurns && v >= prevSpeed)
            assertTrue(v <= SplashMotion.ORBIT_TOP_SPEED + 1e-4f)
            prevTurns = turns; prevSpeed = v; t += 0.01f
        }
    }

    @Test fun logoSizeFollowsTheCubePulse() {
        val t = 5.0f
        val logo = SplashMotion.logoPulse(t) - 1f
        val cube = SplashMotion.breathScale(t) - 1f
        assertTrue(logo * cube >= 0f)
        assertTrue(kotlin.math.abs(logo) <= 0.025f + 1e-6f)
        assertEquals(1f, SplashMotion.logoPulse(3.5f), 0f)
    }

    @Test fun orbitPointsLieOnScreenAndFrontIsLowerHalf() {
        for (i in 0 until 64) {
            val th = (i / 64f) * 6.2831855f
            val (x, y) = SplashMotion.orbitPoint(th)
            assertTrue(x in 0f..1024f && y in 0f..1024f)
        }
        val (_, yFront) = SplashMotion.orbitPoint(-1.5707964f)
        val (_, yBack) = SplashMotion.orbitPoint(1.5707964f)
        assertTrue(SplashMotion.isFront(-1.5f) && !SplashMotion.isFront(1.5f))
        assertTrue(yFront > yBack)
    }

    @Test fun logoRevealsFromCentreWithOvershoot() {
        assertEquals(0f, SplashMotion.logoAlpha(SplashMotion.logoProgress(0f)), 0f)
        assertEquals(-180f, SplashMotion.logoAngle(0f), 0f)
        assertEquals(0.07f, SplashMotion.logoScale(0f), 1e-6f)
        assertEquals(0f, SplashMotion.logoAngle(1f), 0f)
        assertEquals(1f, SplashMotion.logoScale(1f), 1e-6f)
        val peak = (0..100).maxOf { SplashMotion.logoScale(it / 100f) }
        assertTrue(peak in 1.05f..1.08f)
        assertTrue(SplashMotion.LOGO_START + SplashMotion.LOGO_DURATION + 0.5f <= SplashMotion.FADE_OUT_START)
    }

    @Test fun audioEnvelopeIsFiveSecondFadeInFullLevelAndTwoSecondFadeOutToZero() {
        val d = 9f
        assertEquals(0f, SplashMotion.audioEnvelope(0f, d), 0f)
        assertEquals(1f, SplashMotion.audioEnvelope(5f, d), 1e-6f)
        assertEquals(1f, SplashMotion.audioEnvelope(d - 2f, d), 1e-6f)
        assertEquals(0.5f, SplashMotion.audioEnvelope(d - 1f, d), 1e-6f)
        assertEquals(0f, SplashMotion.audioEnvelope(d, d), 0f)
        assertEquals(0f, SplashMotion.audioEnvelope(d + 1f, d), 0f)
        var prev = 1f
        for (i in 0..200) { val g = SplashMotion.audioEnvelope(d - 2f + i / 100f, d); assertTrue(g <= prev + 1e-6f); prev = g }
    }

    @Test fun audioFadeInStartsSilentRisesSmoothlyAndEndsAtFullLevel() {
        assertEquals(0f, SplashMotion.audioFadeIn(0f), 0f)
        assertEquals(1f, SplashMotion.audioFadeIn(SplashMotion.AUDIO_FADE_IN), 1e-6f)
        assertEquals(1f, SplashMotion.audioFadeIn(8f), 0f)
        assertEquals(0.5f, SplashMotion.audioFadeIn(SplashMotion.AUDIO_FADE_IN / 2), 1e-6f)
        var prev = 0f
        for (i in 1..250) { val g = SplashMotion.audioFadeIn(i / 100f); assertTrue(g >= prev); prev = g }
    }

    @Test fun afterglowAppearsAfterLogoAndFadesWithTheOverlay() {
        assertEquals(0f, SplashMotion.afterglow(SplashMotion.LOGO_START), 1e-6f)
        assertTrue(SplashMotion.afterglow(6f) > 0f)
        assertEquals(0f, SplashMotion.overlayAlpha(10f, 10f), 1e-6f)
        assertEquals(1f, SplashMotion.overlayAlpha(SplashMotion.fadeStart(10f) - 0.01f, 10f), 1e-2f)
    }

    @Test fun longerTimelineKeepsLogoVisibleUntilFinalFade() {
        val total = 11f
        assertEquals(1f, SplashMotion.overlayAlpha(SplashMotion.fadeStart(total) - 0.1f, total), 1e-6f)
        // fully black before the end, then a short black hold
        assertEquals(0f, SplashMotion.overlayAlpha(SplashMotion.fadeStart(total) + SplashMotion.FADE_LEN, total), 1e-6f)
        assertEquals(SplashMotion.BLACK_HOLD, total - SplashMotion.fadeStart(total) - SplashMotion.FADE_LEN, 1e-6f)
        assertTrue(SplashMotion.orbitEnergy(7f, total) < SplashMotion.orbitEnergy(3f, total))
    }

    @Test fun pulseAmplitudeIsOneThirdOfTheOriginal() {
        val t = 3.0f
        val a = SplashMotion.amplitude(t)
        assertEquals(0.035f * a / 3f * (0.5f + 0.5f * kotlin.math.sin(2.0 * Math.PI * t * 1.6).toFloat()), SplashMotion.coreScale(t) - 1f, 1e-6f)
        assertEquals(0.015f * a / 3f * SplashMotion.pulse(t), SplashMotion.breathScale(t) - 1f, 1e-6f)
        SplashMotion.Segment.values().filter { it != SplashMotion.Segment.Core }.forEach {
            assertEquals(0.03f / 3f * SplashMotion.spread(it, t), SplashMotion.segmentScale(it, t) - 1f, 1e-6f)
        }
    }
}
