package cmov.grupo16.aegis.feature_map.data.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * AccelerometerDetector (camada DATA - sensor)
 *
 * Lê o acelerómetro do telemóvel e avisa quando deteta um MOVIMENTO BRUSCO
 * (corrida súbita, queda, agitação forte).
 *
 * COMO DETETA:
 * Em repouso, o sensor mede só a gravidade (~9.81 m/s²). Calculamos:
 *     magnitude = √(x² + y² + z²)
 *     delta     = |magnitude − 9.81|    -> quanto o movimento foge do repouso
 *
 *  - Andar normalmente: delta < 3 m/s²
 *  - "Pico" brusco:     delta > PEAK_THRESHOLD
 *
 * Só avisamos com PEAKS_NEEDED picos em 2 segundos. Depois de um aviso,
 * esperamos 15 segundos antes de poder avisar outra vez.
 *
 * SENSIBILIDADE: os valores no fim do ficheiro estão BAIXOS para ser
 * fácil testar (até no emulador). Para uso real, subir para 12 e 3.
 */
class AccelerometerDetector(context: Context) : SensorEventListener {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    // "Canal" por onde avisamos que houve um movimento brusco.
    // SharedFlow = um EVENTO (acontece e passa), não um estado.
    private val _strongMovements = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val strongMovements: SharedFlow<Unit> = _strongMovements.asSharedFlow()

    private val peakTimes = mutableListOf<Long>() // momentos dos picos recentes
    private var lastAlertTime = 0L                // momento do último aviso

    /** Começa a ler o sensor (~50 leituras por segundo). */
    fun start() {
        if (accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    /** Para de ler o sensor (poupa bateria). */
    fun stop() {
        sensorManager.unregisterListener(this)
    }

    /** O Android chama esta função a cada nova leitura do sensor. */
    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return

        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]

        // 1) Quanto é que o movimento foge do repouso?
        val magnitude = sqrt(x * x + y * y + z * z)
        val delta = abs(magnitude - SensorManager.GRAVITY_EARTH)

        // 2) Não é um pico? Ignorar.
        if (delta < PEAK_THRESHOLD) return

        val now = System.currentTimeMillis()

        // 3) Leituras seguidas do MESMO safanão contam só como 1 pico
        if (peakTimes.isNotEmpty() && now - peakTimes.last() < 150) return

        // 4) Guardar este pico e esquecer os que têm mais de 2 segundos
        peakTimes.add(now)
        peakTimes.removeAll { now - it > 2_000 }

        // 5) Picos suficientes em 2 s, e já passaram 15 s desde o último aviso? -> AVISAR
        if (peakTimes.size >= PEAKS_NEEDED && now - lastAlertTime > 15_000) {
            lastAlertTime = now
            peakTimes.clear()
            _strongMovements.tryEmit(Unit)
        }
    }

    // Obrigatório pela interface SensorEventListener, mas não precisamos dele
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private companion object {
        const val PEAK_THRESHOLD = 5f  // m/s² acima da gravidade (uso real: 12f)
        const val PEAKS_NEEDED = 2     // picos em 2 segundos      (uso real: 3)
    }
}