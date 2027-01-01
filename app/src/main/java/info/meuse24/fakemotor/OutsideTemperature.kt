package info.meuse24.fakemotor

import android.util.Log
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

/** Ort für die Wetterabfrage. */
data class Position(val latitude: Double, val longitude: Double, val altitude: Double?)

/** Fragt die aktuelle Lufttemperatur bei Open-Meteo ab, ohne Schlüssel und Konto. */
object OutsideTemperature {
    /** Lufttemperatur in °C oder null, wenn der Dienst nicht erreichbar ist. */
    suspend fun fetch(position: Position): Float? = withContext(Dispatchers.IO) {
        try {
            val connection = URL(url(position)).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = TIMEOUT_MILLIS
                connection.readTimeout = TIMEOUT_MILLIS
                // Sonst schickt Android Gerätemodell und Version mit.
                connection.setRequestProperty("User-Agent", "Android")
                val answer = connection.inputStream.bufferedReader().use { it.readText() }
                JSONObject(answer).getJSONObject("current").getDouble("temperature_2m").toFloat()
                    .takeIf { it in -90f..60f }
            } finally {
                connection.disconnect()
            }
        } catch (e: IOException) {
            Log.w("OutsideTemperature", "Wetterdienst nicht erreichbar: ${e.javaClass.simpleName}")
            null
        } catch (e: JSONException) {
            Log.w("OutsideTemperature", "Unerwartete Antwort des Wetterdienstes")
            null
        }
    }

    /** Der Ort geht nur auf 0,1° (etwa 10 km) gerundet hinaus; die Höhe hält das Ergebnis im Gebirge richtig. */
    private fun url(position: Position): String {
        val place = "latitude=%.1f&longitude=%.1f".format(Locale.ROOT, position.latitude, position.longitude)
        val elevation = position.altitude?.let { "&elevation=${(it / 50).roundToInt() * 50}" }.orEmpty()
        return "https://api.open-meteo.com/v1/forecast?$place$elevation&current=temperature_2m"
    }

    private const val TIMEOUT_MILLIS = 10_000
}
