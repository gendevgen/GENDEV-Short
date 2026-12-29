package com.example.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/**
 * Zero-permission hardware proximity sensor controller for hands-free Shorts navigation.
 * - Single quick wave (near -> far within 900ms) -> Next Short.
 * - Double quick wave (within 1.1s of the first wave) -> Previous Short.
 */
class HandWaveSensor(
    context: Context,
    private val onWaveNext: () -> Unit,
    private val onWavePrev: () -> Unit,
    private val onAvailabilityChanged: (Boolean) -> Unit = {},
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val proximitySensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)

    val isAvailable: Boolean
        get() = proximitySensor != null

    private var isListening = false
    private var isNear = false
    private var nearStartedMs = 0L
    private var lastWaveCompletedMs = 0L
    private var pendingSingleWaveRunnable: Runnable? = null
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())

    fun start() {
        val sensor = proximitySensor
        onAvailabilityChanged(sensor != null)
        if (sensor == null || isListening) return
        isNear = false
        nearStartedMs = 0L
        sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        isListening = true
    }

    fun stop() {
        pendingSingleWaveRunnable?.let { handler.removeCallbacks(it) }
        pendingSingleWaveRunnable = null
        if (isListening) {
            sensorManager?.unregisterListener(this)
            isListening = false
        }
        isNear = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val sensor = proximitySensor ?: return
        if (event == null || event.sensor.type != Sensor.TYPE_PROXIMITY) return

        val distance = event.values.firstOrNull() ?: return
        val maxRange = sensor.maximumRange.coerceAtLeast(1f)
        val currentlyNear = distance < maxRange * 0.6f && distance < 5f
        val now = System.currentTimeMillis()

        if (currentlyNear && !isNear) {
            isNear = true
            nearStartedMs = now
        } else if (!currentlyNear && isNear) {
            isNear = false
            val heldMs = now - nearStartedMs
            // Filter out accidental long obstructions (e.g. putting phone in pocket or ear)
            if (heldMs in 40L..900L) {
                handleQuickWave(now)
            }
        }
    }

    private fun handleQuickWave(now: Long) {
        val pending = pendingSingleWaveRunnable
        if (pending != null && (now - lastWaveCompletedMs) <= 1_100L) {
            // Double wave -> Previous Short
            handler.removeCallbacks(pending)
            pendingSingleWaveRunnable = null
            lastWaveCompletedMs = 0L
            onWavePrev()
            return
        }

        lastWaveCompletedMs = now
        val runnable = Runnable {
            pendingSingleWaveRunnable = null
            onWaveNext()
        }
        pendingSingleWaveRunnable = runnable
        // Small window to distinguish single wave vs double wave
        handler.postDelayed(runnable, 380L)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
