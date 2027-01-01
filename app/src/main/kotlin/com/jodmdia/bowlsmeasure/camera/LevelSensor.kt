package com.jodmdia.bowlsmeasure.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

/** One gravity reading in device axes. */
class GravityReading(val x: Double, val y: Double, val z: Double)

class LevelSensor @Inject constructor(@ApplicationContext context: Context) {
    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val gravity = manager.getDefaultSensor(Sensor.TYPE_GRAVITY)
    private val accelerometer = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    /** Without either sensor the app cannot tell whether the phone is level, so it must not measure. */
    val exists: Boolean get() = gravity != null || accelerometer != null

    fun readings(): Flow<GravityReading> = callbackFlow {
        val sensor = gravity ?: accelerometer
        // The plain accelerometer also feels the hand, so it needs more smoothing.
        val keep = if (gravity != null) 0.6 else 0.92
        var last: GravityReading? = null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val p = last
                val now = if (p == null) {
                    GravityReading(e.values[0].toDouble(), e.values[1].toDouble(), e.values[2].toDouble())
                } else {
                    GravityReading(
                        p.x * keep + e.values[0] * (1 - keep),
                        p.y * keep + e.values[1] * (1 - keep),
                        p.z * keep + e.values[2] * (1 - keep),
                    )
                }
                last = now
                trySend(now)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        awaitClose { manager.unregisterListener(listener) }
    }.conflate()
}
