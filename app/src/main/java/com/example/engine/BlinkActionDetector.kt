package com.example.engine

/**
 * Pure Kotlin state machine that detects intentional double eye-blinks
 * from ML Kit left/right eye-open probabilities (0.0 = closed, 1.0 = open).
 *
 * Filters out natural single blinks, slow eye-closures (> 950ms / sleeping),
 * missing frames, and prevents accidental double-triggers with a cooldown.
 */
class BlinkActionDetector(
    private val closedThreshold: Float = 0.28f,
    private val openThreshold: Float = 0.62f,
    private val minBlinkDurationMs: Long = 50L,
    private val maxBlinkDurationMs: Long = 950L,
    private val doubleBlinkWindowMs: Long = 1_150L,
    private val cooldownMs: Long = 1_200L,
) {
    private var eyesClosed = false
    private var closedStartedMs = 0L
    private var lastBlinkCompletedMs = 0L
    private var lastTriggeredMs = 0L

    /**
     * Feeds a new eye probability sample.
     * @return true if an intentional 2x blink was detected on this sample.
     */
    fun onEyeProbabilities(
        leftOpenProb: Float?,
        rightOpenProb: Float?,
        nowMs: Long,
    ): Boolean {
        if (leftOpenProb == null || rightOpenProb == null) {
            return false
        }
        val avgOpen = (leftOpenProb + rightOpenProb) * 0.5f
        val bothClosed = leftOpenProb <= closedThreshold && rightOpenProb <= closedThreshold ||
            avgOpen <= closedThreshold
        val bothOpen = leftOpenProb >= openThreshold && rightOpenProb >= openThreshold ||
            avgOpen >= openThreshold

        // Ignore signals while inside post-trigger cooldown
        if (lastTriggeredMs > 0L && nowMs - lastTriggeredMs < cooldownMs) {
            if (bothOpen) eyesClosed = false
            return false
        }

        if (!eyesClosed && bothClosed) {
            eyesClosed = true
            closedStartedMs = nowMs
            return false
        }

        if (eyesClosed && bothOpen) {
            eyesClosed = false
            val duration = nowMs - closedStartedMs
            if (duration in minBlinkDurationMs..maxBlinkDurationMs) {
                val gap = nowMs - lastBlinkCompletedMs
                return if (lastBlinkCompletedMs > 0L && gap in 120L..doubleBlinkWindowMs) {
                    lastBlinkCompletedMs = 0L
                    lastTriggeredMs = nowMs
                    true
                } else {
                    lastBlinkCompletedMs = nowMs
                    false
                }
            } else {
                // Too slow (likely resting/sleeping) or glitchy fast — reset pair window
                lastBlinkCompletedMs = 0L
            }
        }
        return false
    }

    /** Clears transient blink state when the face leaves the camera frame or detector stops. */
    fun reset() {
        eyesClosed = false
        closedStartedMs = 0L
        lastBlinkCompletedMs = 0L
    }
}
