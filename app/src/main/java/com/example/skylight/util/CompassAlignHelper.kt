package com.example.skylight.util

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/**
 * Leak-free one-shot phone compass helper using SensorManager.
 * Prefers TYPE_ROTATION_VECTOR and falls back to TYPE_ACCELEROMETER + TYPE_MAGNETIC_FIELD.
 * Immediately unregisters listeners once a heading is captured or after [timeoutMillis].
 */
object CompassAlignHelper {

    private const val DEFAULT_TIMEOUT_MS = 3_000L

    fun readCompassHeading(
        context: Context,
        timeoutMillis: Long = DEFAULT_TIMEOUT_MS,
        onHeading: (azimuthDeg: Float) -> Unit,
        onError: (String) -> Unit
    ): () -> Unit {
        val appContext = context.applicationContext
        val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val mainHandler = Handler(Looper.getMainLooper())

        if (sensorManager == null) {
            mainHandler.post { onError("Compass sensors are unavailable on this device.") }
            return {}
        }

        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (rotationSensor == null && (accelSensor == null || magnetSensor == null)) {
            mainHandler.post { onError("No magnetometer/compass sensor found on this device.") }
            return {}
        }

        val finished = AtomicBoolean(false)
        val rotationMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)
        var lastAccel: FloatArray? = null
        var lastMagnet: FloatArray? = null
        var samplesSeen = 0

        var listenerRef: SensorEventListener? = null
        var timeoutRunnable: Runnable? = null

        fun cleanup() {
            timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            timeoutRunnable = null
            listenerRef?.let {
                try {
                    sensorManager.unregisterListener(it)
                } catch (_: Exception) {
                }
            }
            listenerRef = null
        }

        fun deliverHeading(rawAzimuthDeg: Float) {
            if (!finished.compareAndSet(false, true)) return
            cleanup()
            val normalized = (((rawAzimuthDeg % 360f) + 360f) % 360f).roundToInt().toFloat() % 360f
            mainHandler.post { onHeading(normalized) }
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (finished.get()) return
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.getOrientation(rotationMatrix, orientationAngles)
                        samplesSeen++
                        // Skip the very first warm-up sample if possible
                        if (samplesSeen >= 2) {
                            deliverHeading(Math.toDegrees(orientationAngles[0].toDouble()).toFloat())
                        }
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        lastAccel = event.values.copyOf()
                        val m = lastMagnet ?: return
                        if (SensorManager.getRotationMatrix(rotationMatrix, null, lastAccel, m)) {
                            SensorManager.getOrientation(rotationMatrix, orientationAngles)
                            samplesSeen++
                            if (samplesSeen >= 2) {
                                deliverHeading(Math.toDegrees(orientationAngles[0].toDouble()).toFloat())
                            }
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        lastMagnet = event.values.copyOf()
                        val a = lastAccel ?: return
                        if (SensorManager.getRotationMatrix(rotationMatrix, null, a, lastMagnet)) {
                            SensorManager.getOrientation(rotationMatrix, orientationAngles)
                            samplesSeen++
                            if (samplesSeen >= 2) {
                                deliverHeading(Math.toDegrees(orientationAngles[0].toDouble()).toFloat())
                            }
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        listenerRef = listener

        val timeout = Runnable {
            if (finished.compareAndSet(false, true)) {
                cleanup()
                onError("Compass reading timed out. Hold your phone flat and try again.")
            }
        }
        timeoutRunnable = timeout
        mainHandler.postDelayed(timeout, timeoutMillis)

        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(listener, magnetSensor, SensorManager.SENSOR_DELAY_UI)
        }

        return {
            if (finished.compareAndSet(false, true)) {
                cleanup()
            }
        }
    }
}
