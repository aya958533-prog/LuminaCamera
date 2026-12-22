package com.lumina.camera.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.atan2

/**
 * Provides smooth roll angle (degrees) for the iPhone-style horizon spirit level.
 */
class OrientationSensor(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var filteredX = 0f
    private var filteredY = 0f
    private var filteredZ = 0f
    private var onUpdate: ((rollDeg: Float, isLevel: Boolean, isFlat: Boolean) -> Unit)? = null

    fun start(listener: (rollDeg: Float, isLevel: Boolean, isFlat: Boolean) -> Unit) {
        onUpdate = listener
        accelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        onUpdate = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        val alpha = 0.16f
        filteredX += alpha * (event.values[0] - filteredX)
        filteredY += alpha * (event.values[1] - filteredY)
        filteredZ += alpha * (event.values[2] - filteredZ)

        // Detect when phone is laid flat (top-down shot)
        val isFlat = abs(filteredZ) > 8.6f
        val rawDeg = Math.toDegrees(atan2(filteredX.toDouble(), filteredY.toDouble())).toFloat()
        // Normalize angle relative to nearest 90-degree orientation
        val nearest = ((rawDeg / 90f).let { kotlin.math.round(it) }) * 90f
        val delta = rawDeg - nearest
        val isLevel = !isFlat && abs(delta) < 1.3f

        onUpdate?.invoke(delta, isLevel, isFlat)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
