package com.akynex.logicmix.feature.splash

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Pure timeline math of the startup splash (no Android types), so it can be unit-tested. All times are seconds. */
object SplashMotion {
    /**
     * 0-4.2 s energy build-up (orbit at full speed from 3.5 s), 4.2-5.2 s logo reveal on the audio climax, then the
     * logo is held with a residual glow then it fades to black over [FADE_LEN] s and the black screen is held for [BLACK_HOLD] s;
     * the home screen then fades in from black (see MainActivity).
     * [DURATION] is the minimum; the screen passes a longer `total` when the audio logo is longer.
     */
    const val DURATION = 9.35f
    const val CUBE_END = DURATION
    const val FADE_LEN = 0.9f

    /** The audio logo fades in from silence over this many seconds, matching the orbit accelerating. */
    const val AUDIO_FADE_IN = 5f
    const val AUDIO_FADE_OUT = 2f

    /** Gain factor in [0, 1] of the audio logo at playhead [seconds]: smooth S-curve, exactly 0 at the start and 1 afterwards. */
    fun audioFadeIn(seconds: Float): Float = smooth(seconds / AUDIO_FADE_IN)

    /** 1 until the last [AUDIO_FADE_OUT] seconds of the file, then a smooth drop to exactly 0 at its end. */
    fun audioFadeOut(seconds: Float, duration: Float): Float = smooth((duration - seconds) / AUDIO_FADE_OUT)

    fun audioEnvelope(seconds: Float, duration: Float): Float = audioFadeIn(seconds) * audioFadeOut(seconds, duration)
    const val BLACK_HOLD = 0.25f
    const val REDUCED_DURATION = 1.6f
    const val FADE_IN_END = 0.5f
    const val RAMP_END = 1.5f
    const val HOLD_END = DURATION - BLACK_HOLD - FADE_LEN
    const val FADE_OUT_START = HOLD_END

    /** Moment the fade to black begins; the screen is fully black from `fadeStart + FADE_LEN`. */
    fun fadeStart(total: Float = DURATION): Float = total - BLACK_HOLD - FADE_LEN

    /** Pulse amplitude relative to the previous splash: one third (segments, their scale, core and cube breathing). */
    const val PULSE_AMPLITUDE = 1f / 3f

    /** Segment travel as a fraction of the cube size (3-7%). */
    const val MIN_AMPLITUDE = 0.03f
    const val MAX_AMPLITUDE = 0.07f

    /** Orbit ellipse in the 1024 px layer space, fitted to the artwork. */
    const val ORBIT_CX = 502f
    const val ORBIT_CY = 511f
    const val ORBIT_A = 432f
    const val ORBIT_B = 187f
    const val ORBIT_ANGLE_DEG = 151.7f

    enum class Segment(val dx: Float, val dy: Float, val delay: Float, val phase: Float) {
        Core(0f, 0f, 0f, 0f),
        Top(0f, -1f, 0.00f, 0.0f),
        Left(-0.9f, 0.4f, 0.12f, 1.7f),
        Right(0.9f, 0.4f, 0.24f, 3.4f),
        Bottom(0f, 1f, 0.36f, 5.1f),
    }

    const val LOGO_START = 4.2f // the climax of vortex_revelation.m4a
    const val LOGO_DURATION = 1.0f // reveal; then the composition is held until FADE_OUT_START and the overlay fades
    const val LOGO_START_SCALE = 0.07f
    const val LOGO_START_ANGLE = -180f

    fun logoProgress(t: Float): Float = ((t - LOGO_START) / LOGO_DURATION).coerceIn(0f, 1f)

    /** Grows from 7% through a ~106% overshoot back to 100%. */
    fun logoScale(p: Float): Float {
        val u = p - 1f
        val back = 1f + 2.4f * u * u * u + 1.4f * u * u
        return LOGO_START_SCALE + (1f - LOGO_START_SCALE) * back
    }

    /** Turns from -180 degrees to exactly 0; only the logo rotates. */
    fun logoAngle(p: Float): Float { val u = 1f - p; return LOGO_START_ANGLE * u * u * u }

    fun logoAlpha(p: Float): Float = smooth(p / 0.2f)

    fun smooth(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

    /** Overall opacity of the artwork: fades in over 0.5 s. */
    fun appear(t: Float): Float = smooth(t / FADE_IN_END)

    /** Opacity of the artwork: 1 until [fadeStart], then a smooth fade to 0 (black screen) within [FADE_LEN]. */
    fun overlayAlpha(t: Float, total: Float = DURATION): Float =
        1f - smooth((t - fadeStart(total)) / FADE_LEN)

    /** 0 -> 1 during 0.5-1.5 s, hold, back to 0 during the fade to black. */
    fun amplitude(t: Float, total: Float = DURATION): Float = when {
        t < FADE_IN_END -> 0f
        t < RAMP_END -> smooth((t - FADE_IN_END) / (RAMP_END - FADE_IN_END))
        t < fadeStart(total) -> 1f
        else -> 1f - smooth((t - fadeStart(total)) / FADE_LEN)
    }

    /** Soft residual energy glow behind the settled logo: rises after the reveal, breathes lightly, eases down. */
    fun afterglow(t: Float, total: Float = DURATION): Float {
        val start = LOGO_START + LOGO_DURATION
        val rise = smooth((t - start) / 0.6f)
        val span = (fadeStart(total) - start).coerceAtLeast(0.5f)
        val settle = 1f - 0.35f * smooth((t - start) / span)
        return rise * settle * (0.8f + 0.2f * pulse(t))
    }

    /** Signed travel factor in [0, 1] of a segment (breathes apart and back, never past its own amplitude). */
    fun spread(segment: Segment, t: Float, total: Float = DURATION): Float {
        if (segment == Segment.Core) return 0f
        val local = t - segment.delay
        val wave = 0.5f + 0.5f * sin(2.0 * PI * (local * 0.9f) + segment.phase - PI / 2).toFloat()
        return amplitude(t, total) * wave
    }

    /** Travel in fractions of the cube size for a segment; magnitude between MIN and MAX at full spread. */
    fun amplitudeFor(segment: Segment): Float = when (segment) {
        Segment.Top, Segment.Bottom -> 0.07f
        Segment.Left, Segment.Right -> 0.06f
        Segment.Core -> 0f
    }

    /** Size pulse of a segment about the cube centre (no rotation); the per-segment delay keeps them out of phase. */
    fun segmentScale(segment: Segment, t: Float, total: Float = DURATION): Float = 1f + 0.03f * PULSE_AMPLITUDE * spread(segment, t, total)

    fun coreScale(t: Float, total: Float = DURATION): Float = 1f + 0.035f * PULSE_AMPLITUDE * amplitude(t, total) * (0.5f + 0.5f * sin(2.0 * PI * t * 1.6).toFloat())
    fun coreGlow(t: Float, total: Float = DURATION): Float = amplitude(t, total) * (0.5f + 0.5f * sin(2.0 * PI * t * 1.6 - PI / 2).toFloat())
    /** The single shared pulse in [-1, 1] driving the cube breathing and the logo size, so the two are always in sync. */
    fun pulse(t: Float): Float = sin(2.0 * PI * t * 0.8).toFloat()
    fun breathScale(t: Float, total: Float = DURATION): Float = 1f + 0.015f * PULSE_AMPLITUDE * amplitude(t, total) * pulse(t)

    /** Logo size factor (+-2.5%) from the shared [pulse]; blended in once the logo has settled after the reveal. */
    fun logoPulse(t: Float, total: Float = DURATION): Float =
        1f + 0.025f * amplitude(t, total) * smooth((t - (LOGO_START + LOGO_DURATION)) / 0.3f) * pulse(t)

    const val ORBIT_START = 0.5f
    const val ORBIT_FULL = 3.5f
    const val ORBIT_START_SPEED = 0.2f // revolutions per second at ORBIT_START
    const val ORBIT_TOP_SPEED = 3.0f // revolutions per second from ORBIT_FULL on

    /**
     * Energy-pulse strength: ramps in from 0.5 s; after the logo has settled the surrounding particles gradually
     * die down to a quarter, and they are gone with the final fade.
     */
    fun orbitEnergy(t: Float, total: Float = DURATION): Float {
        val settled = LOGO_START + LOGO_DURATION
        val calm = 1f - 0.75f * smooth((t - settled) / (fadeStart(total) - settled).coerceAtLeast(0.5f))
        return smooth((t - ORBIT_START) / 0.4f) * calm * (1f - smooth((t - fadeStart(total)) / FADE_LEN))
    }

    /** Revolutions per second: eases quadratically from the start speed to the top speed and never decreases. */
    fun orbitSpeed(t: Float): Float {
        val s = ((t - ORBIT_START) / (ORBIT_FULL - ORBIT_START)).coerceIn(0f, 1f)
        return ORBIT_START_SPEED + (ORBIT_TOP_SPEED - ORBIT_START_SPEED) * s * s
    }

    /** Revolutions completed at time t (the integral of [orbitSpeed]). */
    fun orbitTurns(t: Float): Float {
        val d = ORBIT_FULL - ORBIT_START
        val tau = (t - ORBIT_START).coerceAtLeast(0f)
        val inRamp = tau.coerceAtMost(d)
        val ramp = ORBIT_START_SPEED * inRamp + (ORBIT_TOP_SPEED - ORBIT_START_SPEED) * inRamp * inRamp * inRamp / (3f * d * d)
        return ramp + ORBIT_TOP_SPEED * (tau - inRamp)
    }

    /** Position on the orbit ellipse for angle [theta] (radians). Returns x, y in layer space. */
    fun orbitPoint(theta: Float): Pair<Float, Float> {
        val phi = Math.toRadians(ORBIT_ANGLE_DEG.toDouble())
        val ex = ORBIT_A * cos(theta.toDouble())
        val ey = ORBIT_B * sin(theta.toDouble())
        val x = ORBIT_CX + ex * cos(phi) - ey * sin(phi)
        val y = ORBIT_CY + ex * sin(phi) + ey * cos(phi)
        return x.toFloat() to y.toFloat()
    }

    /** The near half of the ellipse is drawn over the cube: it is on the lower side of the major axis. */
    fun isFront(theta: Float): Boolean = sin(theta.toDouble()) < 0.0

    /** Deterministic pseudo-random value in [0, 1) from an index and a salt. */
    fun hash01(i: Int, salt: Int): Float {
        var h = i * 374761393 + salt * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFFFF) / 16777216f
    }
}
