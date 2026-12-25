package com.example.tiltalarm

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/**
 * 重力センサー（なければ加速度センサー）から傾きを取得する。
 * start() 直後の姿勢を基準（ゼロ点）にするので、寝転んだ状態でも座った状態でも遊べる。
 *
 * コールバックは画面座標系の傾き（-1.0 〜 1.0）:
 *   ax: 正 = 画面右へ転がる / ay: 正 = 画面下へ転がる
 * ※縦持ち固定（portrait）前提。
 */
class TiltSensorManager(
    context: Context,
    private val onTilt: (ax: Float, ay: Float) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var baseX: Float? = null
    private var baseY: Float? = null
    private var fx = 0f
    private var fy = 0f
    private var hasFilter = false

    fun start() {
        recalibrate()
        sensor?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    fun recalibrate() {
        baseX = null
        baseY = null
        hasFilter = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val gx = event.values[0] / SensorManager.GRAVITY_EARTH
        val gy = event.values[1] / SensorManager.GRAVITY_EARTH

        // ローパスフィルタで振動ノイズを除去
        if (!hasFilter) {
            fx = gx; fy = gy; hasFilter = true
        } else {
            fx += 0.2f * (gx - fx)
            fy += 0.2f * (gy - fy)
        }
        if (baseX == null || baseY == null) {
            baseX = fx
            baseY = fy
        }
        val ax = -(fx - baseX!!)
        val ay = (fy - baseY!!)
        onTilt(ax.coerceIn(-1f, 1f), ay.coerceIn(-1f, 1f))
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
