package com.example.mapsforgetester.data.repository

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.mapsforgetester.domain.model.MotionData
import com.example.mapsforgetester.domain.model.Vector3D
import com.example.mapsforgetester.domain.repository.MotionSensorRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class MotionSensorRepositoryImpl(
    private val context: Context
) : MotionSensorRepository {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val gyroscope = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _motionData = MutableStateFlow(MotionData())
    override val motionData: StateFlow<MotionData> = _motionData.asStateFlow()

    private var isMonitoring = false

    private val sensorEventListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val values = event.values.clone()
            val timestamp = event.timestamp

            when (event.sensor.type) {
                Sensor.TYPE_GYROSCOPE -> {
                    val gyroVector = Vector3D(
                        x = values[0],
                        y = values[1],
                        z = values[2],
                        timestamp = timestamp
                    )
                    _motionData.update { it.copy(gyroscope = gyroVector) }
                }
                Sensor.TYPE_ACCELEROMETER -> {
                    val accelVector = Vector3D(
                        x = values[0],
                        y = values[1],
                        z = values[2],
                        timestamp = timestamp
                    )
                    _motionData.update { it.copy(accelerometer = accelVector) }
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    override fun startMonitoring() {
        if (isMonitoring) return
        isMonitoring = true

        sensorManager?.let { manager ->
            gyroscope?.let { gyro ->
                manager.registerListener(sensorEventListener, gyro, SensorManager.SENSOR_DELAY_GAME)
            }
            accelerometer?.let { accel ->
                manager.registerListener(sensorEventListener, accel, SensorManager.SENSOR_DELAY_GAME)
            }
        }
    }

    override fun stopMonitoring() {
        if (!isMonitoring) return
        isMonitoring = false

        sensorManager?.let { manager ->
            manager.unregisterListener(sensorEventListener)
        }
    }
}
