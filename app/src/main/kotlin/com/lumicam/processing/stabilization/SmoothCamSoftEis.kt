package com.lumicam.processing.stabilization

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.View
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * Sensor-guided software stabilization for the preview surface.
 *
 * Uses gyroscope + rotation vector when available, smooths motion, adds a small
 * inscribed crop, and applies inverse translation/rotation to the preview.
 */
class SmoothCamSoftEis(context: Context) : SensorEventListener {

    companion object {
        const val HORIZON_OFF = 0
        const val HORIZON_LEVEL = 1
        const val HORIZON_360 = 2
    }

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private var previewView: View? = null
    private var handlerThread: HandlerThread? = null
    private var handler: Handler? = null
    private var started = false

    @Volatile private var previewStabilizationEnabled = false
    @Volatile private var stabilizationStrength = 1.0f
    @Volatile private var horizonMode = HORIZON_OFF
    @Volatile private var isFrontCamera = false
    @Volatile private var smoothedRollDeg = 0.0f
    @Volatile private var smoothedDx = 0.0f
    @Volatile private var smoothedDy = 0.0f
    @Volatile private var motionLevel = 0.0f

    private var lastGyroTimestampNs = 0L
    private var lastUptimeNs = 0L
    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    fun setPreviewView(view: View?) {
        previewView = view
    }

    fun setStabilizationEnabled(enabled: Boolean) {
        previewStabilizationEnabled = enabled
        if (enabled) start() else stop()
    }

    fun setStrength(strength: Float) {
        stabilizationStrength = strength.coerceIn(0f, 1f)
    }

    fun setHorizonMode(mode: Int) {
        horizonMode = mode.coerceIn(HORIZON_OFF, HORIZON_360)
        // Reflect the change immediately: leaving horizon lock must snap the
        // preview back to 0 degrees instead of waiting for the next sensor event.
        if (previewStabilizationEnabled) applyPreviewWarp() else resetPreview(previewView)
    }

    fun setFrontCamera(front: Boolean) {
        isFrontCamera = front
    }

    fun reset() {
        smoothedRollDeg = 0f
        smoothedDx = 0f
        smoothedDy = 0f
        motionLevel = 0f
        lastGyroTimestampNs = 0L
        lastUptimeNs = 0L
        resetPreview(previewView)
    }

    fun start() {
        if (started) return
        val thread = HandlerThread("LUMICAM-SoftEIS").apply { start() }
        handlerThread = thread
        handler = Handler(thread.looper)

        try {
            val gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
            val rotation = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
                ?: sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)

            if (gyro != null) {
                sensorManager.registerListener(this, gyro, SensorManager.SENSOR_DELAY_GAME, handler)
            }
            if (rotation != null) {
                sensorManager.registerListener(this, rotation, SensorManager.SENSOR_DELAY_GAME, handler)
            }
            started = gyro != null || rotation != null
        } catch (_: Exception) {
            started = false
        }
    }

    fun stop() {
        try { sensorManager.unregisterListener(this) } catch (_: Exception) {}
        handlerThread?.quitSafely()
        handlerThread = null
        handler = null
        started = false
        reset()
    }

    fun getMotionLevel(): Float = motionLevel

    fun status(): String {
        return "softEIS=${if (previewStabilizationEnabled) "on" else "off"} roll=%.1f° dx=%.1f dy=%.1f motion=%.1f".format(
            smoothedRollDeg, smoothedDx, smoothedDy, motionLevel
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onSensorChanged(event: SensorEvent) {
        val nowNs = SystemClock.elapsedRealtimeNanos()
        val dt = if (lastUptimeNs > 0L) {
            ((nowNs - lastUptimeNs) * 1e-9f).coerceIn(0.001f, 0.2f)
        } else 1f / 60f
        lastUptimeNs = nowNs

        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> handleGyroscope(event, dt)
            Sensor.TYPE_ROTATION_VECTOR,
            Sensor.TYPE_GAME_ROTATION_VECTOR -> handleRotationVector(event, dt)
        }
    }

    private fun handleGyroscope(event: SensorEvent, dt: Float) {
        val eventDt = if (lastGyroTimestampNs > 0L) {
            ((event.timestamp - lastGyroTimestampNs) * 1e-9f).coerceIn(0.001f, 0.2f)
        } else dt
        lastGyroTimestampNs = event.timestamp

        val gx = event.values.getOrElse(0) { 0f }
        val gy = event.values.getOrElse(1) { 0f }
        val gz = event.values.getOrElse(2) { 0f }

        val view = previewView
        val width = max(1, view?.width ?: 1080)
        val height = max(1, view?.height ?: 1920)
        val scale = min(width, height) * 0.5f

        val targetDx = gy * scale * eventDt
        val targetDy = -gx * scale * eventDt

        // SmoothCam-style smoothing. Strength shortens/lengthens settling time.
        val tau = (0.35f / stabilizationStrength.coerceAtLeast(0.05f)).coerceIn(0.05f, 1.5f)
        val alpha = (1f - exp(-eventDt / tau)).coerceIn(0f, 1f)

        smoothedDx += (targetDx - smoothedDx) * alpha
        smoothedDy += (targetDy - smoothedDy) * alpha

        motionLevel = (kotlin.math.abs(targetDx) + kotlin.math.abs(targetDy)).coerceIn(0f, 1f)

        applyPreviewWarp()
    }

    private fun handleRotationVector(event: SensorEvent, dt: Float) {
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
        SensorManager.getOrientation(rotationMatrix, orientationAngles)

        val rollRad = orientationAngles.getOrElse(2) { 0f }
        val signedRoll = if (isFrontCamera) -rollRad else rollRad
        val targetRollDeg = Math.toDegrees(signedRoll.toDouble()).toFloat()

        val maxRoll = when (horizonMode) {
            HORIZON_LEVEL -> 45f
            HORIZON_360 -> 180f
            else -> 45f
        }
        val clampedTarget = targetRollDeg.coerceIn(-maxRoll, maxRoll)
        val tau = (0.35f / stabilizationStrength.coerceAtLeast(0.05f)).coerceIn(0.05f, 1.5f)
        val alpha = (1f - exp(-dt / tau)).coerceIn(0f, 1f)

        smoothedRollDeg += (clampedTarget - smoothedRollDeg) * alpha
        applyPreviewWarp()
    }

    private fun applyPreviewWarp() {
        val view = previewView ?: return
        if (!previewStabilizationEnabled) return

        val width = max(1, view.width)
        val height = max(1, view.height)
        val maxShift = min(width, height) * 0.04f * stabilizationStrength
        val shiftX = smoothedDx.coerceIn(-maxShift, maxShift)
        val shiftY = smoothedDy.coerceIn(-maxShift, maxShift)
        val scale = 1.04f + 0.03f * stabilizationStrength

        view.post {
            view.pivotX = width / 2f
            view.pivotY = height / 2f
            view.scaleX = scale
            view.scaleY = scale
            view.translationX = -shiftX
            view.translationY = -shiftY
            // Rotation is ONLY applied when the user explicitly enables horizon
            // lock. Applying it in normal stabilisation made the preview appear
            // to spin ("frame muter"). Default OFF => always upright.
            view.rotation = if (horizonMode == HORIZON_OFF) {
                0f
            } else {
                (-smoothedRollDeg * stabilizationStrength).coerceIn(-25f, 25f)
            }
        }
    }

    private fun resetPreview(view: View?) {
        val v = view ?: return
        v.post {
            v.pivotX = v.width / 2f
            v.pivotY = v.height / 2f
            v.scaleX = 1f
            v.scaleY = 1f
            v.translationX = 0f
            v.translationY = 0f
            v.rotation = 0f
        }
    }
}
