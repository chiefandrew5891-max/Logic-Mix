package com.akynex.logicmix.core.designsystem

/** Pure sampling rule, kept free of Android types so it is unit tested on the JVM. */
object ImageSampling {
    /** Largest power-of-two sample size that still leaves the decoded image at least [reqW] x [reqH] (never below 1). */
    fun sampleSize(srcW: Int, srcH: Int, reqW: Int, reqH: Int): Int {
        if (srcW <= 0 || srcH <= 0 || reqW <= 0 || reqH <= 0) return 1
        var s = 1
        while (srcW / (s * 2) >= reqW && srcH / (s * 2) >= reqH) s *= 2
        return s
    }
}
