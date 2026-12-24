package pro.halim.falak.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

val LocalMotion = compositionLocalOf { true }

fun motionAllowed(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f

@Composable
fun rememberTilt(): State<Offset> {
    val tilt = remember { mutableStateOf(Offset.Zero) }
    if (!LocalMotion.current) return tilt
    val context = LocalContext.current
    val manager = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val listener = remember {
        object : SensorEventListener {
            private var rest: Offset? = null

            override fun onSensorChanged(event: SensorEvent) {
                val now = Offset(event.values[0], event.values[1]) / SensorManager.GRAVITY_EARTH
                val from = rest ?: now
                rest = from + (now - from) * 0.01f
                val target = now - from
                val aim = Offset(target.x.coerceIn(-0.6f, 0.6f), (-target.y).coerceIn(-0.6f, 0.6f)) / 0.6f
                val step = (aim - tilt.value) * 0.12f
                if (step.getDistance() > 0.004f) tilt.value += step
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
    }
    LifecycleResumeEffect(manager) {
        val sensor = manager.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onPauseOrDispose { manager.unregisterListener(listener) }
    }
    return tilt
}
