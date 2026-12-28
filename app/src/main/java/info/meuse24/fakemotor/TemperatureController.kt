package info.meuse24.fakemotor

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import info.meuse24.fakemotor.core.EngineControls
import info.meuse24.fakemotor.core.EngineProfile
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Schreibt die Temperaturen aller Motoren fort und holt die Außentemperatur. Nur im Main-Thread benutzen.
 *
 * @param selected zuletzt gewählter Motor, erbt die Temperatur aus älteren Versionen
 * @param controls Bedienwerte des Motors, der seit dem letzten Fortschreiben lief
 * @param position genauer Ort, falls gerade bekannt
 * @param onPublished nach jeder neuen Anzeige durch [update] oder das Wetter
 */
class TemperatureController(
    context: Context,
    private val scope: CoroutineScope,
    private val store: SettingsStore,
    selected: EngineProfile,
    private val controls: () -> EngineControls,
    private val status: () -> AudioStatus,
    private val position: () -> Position?,
    private val onPublished: () -> Unit,
) {
    private val roughLocation = RoughLocation(context)
    private val engines = store.loadTemperatures(selected)
    private val readings = mutableStateMapOf<EngineProfile, Float>()
    private var advancedMillis = SystemClock.elapsedRealtime()
    private var savedMillis = 0L
    private var weather: Job? = null

    /** Letzte Außentemperatur in °C vom Wetterdienst, in allen Betriebsarten; null, wenn keine oder nur eine veraltete da ist. */
    var outsideCelsius by mutableStateOf(store.loadWeather())
        private set

    init {
        updateReadings()
    }

    /** Berechnete Motortemperatur in °C für die Anzeige. */
    fun celsius(profile: EngineProfile) = readings.getValue(profile)

    /** Grob gestuft, damit sich die Bedienwerte nicht ständig ändern. */
    fun coldness(profile: EngineProfile) = (engines[profile].coldness * 50).roundToInt() / 50f

    /** Rechnet bis jetzt. Vor jedem Wechsel von Motor, Zündung oder Leistung aufrufen, solange [controls] noch die alten Werte liefert. */
    fun advance() {
        val now = SystemClock.elapsedRealtime()
        val seconds = (now - advancedMillis) / 1000f
        advancedMillis = now
        val controls = controls()
        val status = status()
        engines.advance(seconds, controls.profile.takeIf { controls.ignitionOn },
            status.rpm, status.load, status.drive?.speed ?: 0f, controls.powerPs)
        if (controls.ignitionOn && now - savedMillis > SAVE_MILLIS) {
            savedMillis = now
            save()
        }
        updateReadings()
    }

    /** Wie [advance], prüft außerdem das Alter der Außentemperatur. */
    fun update() {
        advance()
        publish()
    }

    fun save() = store.saveTemperatures(engines)

    fun mayLocate() = roughLocation.isPermitted()

    /** Holt die Außentemperatur: bei jedem Motorstart, nach dem Erteilen der Freigabe und auf Wunsch. */
    fun refreshOutside() {
        cancelRefresh()
        weather = scope.launch { fetchOutside() }
    }

    fun cancelRefresh() {
        weather?.cancel()
    }

    /** Ohne Ort oder Netz einige Versuche. */
    private suspend fun fetchOutside() {
        repeat(WEATHER_ATTEMPTS) {
            if (!mayLocate()) return
            val celsius = (position() ?: roughLocation.find())?.let { OutsideTemperature.fetch(it) }
            if (celsius != null) {
                applyOutside(celsius)
                return
            }
            delay(WEATHER_RETRY_MILLIS)
        }
    }

    /** Bis zum neuen Wert gilt noch die alte Umgebung. */
    internal fun applyOutside(celsius: Float) {
        advance()
        engines.updateOutside(celsius)
        store.saveWeather(celsius)
        save()
        publish()
    }

    private fun publish() {
        updateReadings()
        outsideCelsius = store.loadWeather()
        onPublished()
    }

    /** Feiner als Zehntel braucht es die Anzeige nicht, sonst würde sie ständig neu aufgebaut. */
    private fun updateReadings() {
        for (profile in EngineProfile.all) readings[profile] = (engines[profile].celsius * 10).roundToInt() / 10f
    }

    private companion object {
        const val SAVE_MILLIS = 60_000L
        const val WEATHER_ATTEMPTS = 10
        const val WEATHER_RETRY_MILLIS = 30_000L
    }
}
