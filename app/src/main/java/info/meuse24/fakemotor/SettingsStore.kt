package info.meuse24.fakemotor

import android.content.Context
import info.meuse24.fakemotor.core.SprintKey
import android.content.SharedPreferences
import info.meuse24.fakemotor.core.DriveSettings
import info.meuse24.fakemotor.core.DriveStyle
import info.meuse24.fakemotor.core.EngineControls
import info.meuse24.fakemotor.core.EngineProfile
import info.meuse24.fakemotor.core.EngineTemperature
import info.meuse24.fakemotor.core.EngineTemperatures
import info.meuse24.fakemotor.core.SensorErrors
import info.meuse24.fakemotor.core.SoundParameter
import info.meuse24.fakemotor.core.SoundTuning

data class SprintEntry(val ticks: Int, val date: Long, val reaction: Int? = null)

/**
 * Speichert alle Einstellungen samt Klangreglern.
 *
 * @param filePrefix trennt Tests von den echten Einstellungen
 */
class SettingsStore(private val context: Context, private val filePrefix: String = "") {
    private val prefs = open("settings")

    private val sprints = open("sprints")

    fun best(key: SprintKey): IntArray? {
        val raw = sprints.getString(key.storageKey, null) ?: return null
        val times = raw.split(',').map { it.toIntOrNull() ?: return null }
        return times.takeIf { it.size == key.target + 1 && it.first() == 0 && it.last() > 0 }?.toIntArray()
    }

    fun history(key: SprintKey): List<SprintEntry> {
        val raw = sprints.getString("top-${key.storageKey}", null)
        // Vor Einführung der Historie wurde kein Datum gespeichert.
        if (raw == null) return best(key)?.let { listOf(SprintEntry(it.last(), 0)) }.orEmpty()
        return raw.lines().mapNotNull { line ->
            val fields = line.split(',')
            if (fields.size != 3) return@mapNotNull null
            SprintEntry(fields[0].toIntOrNull() ?: return@mapNotNull null,
                fields[1].toLongOrNull() ?: return@mapNotNull null, fields[2].toIntOrNull())
        }
    }

    fun saveSprint(key: SprintKey, times: IntArray, reaction: Int? = null) {
        val old = best(key)
        val top = (history(key) + SprintEntry(times.last(), System.currentTimeMillis(), reaction))
            .sortedBy { it.ticks }.take(10)
        val edit = sprints.edit()
        if (old == null || times.last() < old.last()) {
            edit.putString(key.storageKey, times.joinToString(","))
        }
        edit.putString("top-${key.storageKey}", top.joinToString("\n") {
            "${it.ticks},${it.date},${it.reaction ?: ""}"
        }).apply()
    }

    fun rankings(): Map<SprintKey, Int> = buildMap {
        for ((id, raw) in sprints.all) {
            if (raw !is String || !id.startsWith("v1-")) continue
            val profile = EngineProfile.all.firstOrNull { id.startsWith("v1-${it.id}-") } ?: continue
            val parts = id.removePrefix("v1-${profile.id}-").split('-')
            val ps = parts.first().toFloatOrNull() ?: continue
            val target = parts.getOrNull(1)?.toIntOrNull() ?: continue
            val key = SprintKey(profile, ps, target, id.endsWith("-lights"))
            if (key.storageKey == id) put(key, raw.substringAfterLast(',').toIntOrNull() ?: continue)
        }
    }

    fun loadOutput() = prefs.enum("output", OutputChoice.SPEAKER)

    fun loadControls(): EngineControls {
        val default = EngineControls()
        val drive = default.settings
        val errors = drive.sensorErrors
        val profileId = prefs.getString("profile", null)
        val profile = EngineProfile.all.firstOrNull { it.id == profileId } ?: default.profile
        return EngineControls(
            profile = profile,
            tuning = loadTuning(profile),
            volume = prefs.getFloat("volume", default.volume),
            soundDelaySeconds = prefs.getFloat("soundDelay", default.soundDelaySeconds),
            settings = DriveSettings(
                powerPs = loadPower(profile),
                style = prefs.enum("style", drive.style),
                sprintLights = prefs.getBoolean("sprintLights", false),
                sprintTarget = prefs.getInt("sprintTarget", 150).coerceIn(10, 350),
                manualShift = prefs.getBoolean("manualShift", drive.manualShift),
                shiftStrength = prefs.getFloat("shiftStrength", drive.shiftStrength),
                shiftSound = prefs.getFloat("shiftSound", drive.shiftSound),
                response = prefs.getFloat("response", drive.response),
                brakeThreshold = prefs.getFloat("brakeThreshold", drive.brakeThreshold),
                sensorErrors = SensorErrors(
                    gpsDelaySeconds = prefs.getFloat("gpsDelay", errors.gpsDelaySeconds),
                    gpsNoiseMps = prefs.getFloat("gpsNoise", errors.gpsNoiseMps),
                    accelerationNoise = prefs.getFloat("accelerationNoise", errors.accelerationNoise),
                    gpsEnabled = prefs.getBoolean("gpsEnabled", errors.gpsEnabled),
                ),
            ),
        )
    }

    fun loadThemeSong() = prefs.getBoolean("themeSong", true)

    fun saveThemeSong(on: Boolean) = prefs.edit().putBoolean("themeSong", on).apply()

    /** Ab Werk aus, weil die Aufzeichnung den gefahrenen Weg enthält. */
    fun loadRecordDrives() = prefs.getBoolean("recordDrives", false)

    fun saveRecordDrives(on: Boolean) = prefs.edit().putBoolean("recordDrives", on).apply()

    fun loadSpeedUnit() = prefs.enum("speedUnit", SpeedUnit.KMH)

    fun saveSpeedUnit(unit: SpeedUnit) = prefs.edit().putString("speedUnit", unit.name).apply()

    fun loadTemperatureUnit() = prefs.enum("temperatureUnit", TemperatureUnit.CELSIUS)

    fun saveTemperatureUnit(unit: TemperatureUnit) = prefs.edit().putString("temperatureUnit", unit.name).apply()

    /** Vom Wetterdienst gemeldete Außentemperatur in °C samt Abrufzeit. */
    fun saveWeather(celsius: Float) = prefs.edit()
        .putFloat("weatherCelsius", celsius)
        .putLong("weatherMillis", System.currentTimeMillis())
        .apply()

    /** Letzte abgerufene Außentemperatur oder null, wenn es keine gibt oder sie veraltet ist. */
    fun loadWeather(): Float? {
        val age = System.currentTimeMillis() - prefs.getLong("weatherMillis", 0)
        return if (age in 0..WEATHER_MAX_AGE_MILLIS) prefs.getFloat("weatherCelsius", 0f) else null
    }

    /** Alle Profile haben denselben Zeitstempel, da sie gemeinsam fortgeschrieben werden. */
    fun saveTemperatures(temperatures: EngineTemperatures) {
        val edit = prefs.edit().remove("engineCelsius")
            .putFloat("outsideCelsius", temperatures[EngineProfile.ClassicV8].outside)
            .putLong("temperatureMillis", System.currentTimeMillis())
        for (profile in EngineProfile.all) {
            edit.putFloat("engineCelsius-${profile.id}", temperatures[profile].celsius)
        }
        edit.apply()
    }

    fun loadTemperatures(selected: EngineProfile): EngineTemperatures {
        val weather = loadWeather()
        val outside = prefs.getFloat("outsideCelsius", weather ?: EngineTemperature.ASSUMED_OUTSIDE)
        val temperatures = EngineTemperatures(outside)
        val legacy = prefs.contains("engineCelsius")
        val elapsed = (System.currentTimeMillis() - prefs.getLong("temperatureMillis", System.currentTimeMillis()))
            .coerceAtLeast(0L) / 1000f
        for (profile in EngineProfile.all) {
            val fallback = if (legacy && profile === selected) prefs.getFloat("engineCelsius", outside) else outside
            temperatures[profile].restore(prefs.getFloat("engineCelsius-${profile.id}", fallback), outside)
            temperatures[profile].rest(elapsed)
        }
        if (weather != null && weather != outside) temperatures.updateOutside(weather)
        if (legacy) saveTemperatures(temperatures)
        return temperatures
    }

    /** Jeder Motor hat seine eigene Leistung; null bedeutet Leistung ab Werk. */
    fun loadPower(profile: EngineProfile): Float? =
        if (prefs.contains(powerKey(profile))) prefs.getFloat(powerKey(profile), 0f) else null

    fun resetPower() = prefs.edit().apply { EngineProfile.all.forEach { remove(powerKey(it)) } }.apply()

    private fun powerKey(profile: EngineProfile) = "power-${profile.id}"

    fun save(controls: EngineControls, output: OutputChoice) {
        val drive = controls.settings
        val errors = drive.sensorErrors
        prefs.edit()
            .putString("output", output.name)
            .putString("profile", controls.profile.id)
            .apply { drive.powerPs?.let { putFloat(powerKey(controls.profile), it) } }
            .putFloat("volume", controls.volume)
            .putFloat("soundDelay", controls.soundDelaySeconds)
            .putString("style", drive.style.name)
            .remove("sprintEnabled")
            .putBoolean("sprintLights", drive.sprintLights)
            .putInt("sprintTarget", drive.sprintTarget)
            .putBoolean("manualShift", drive.manualShift)
            .putFloat("shiftStrength", drive.shiftStrength)
            .putFloat("shiftSound", drive.shiftSound)
            .putFloat("response", drive.response)
            .putFloat("brakeThreshold", drive.brakeThreshold)
            .putFloat("gpsDelay", errors.gpsDelaySeconds)
            .putFloat("gpsNoise", errors.gpsNoiseMps)
            .putFloat("accelerationNoise", errors.accelerationNoise)
            .putBoolean("gpsEnabled", errors.gpsEnabled)
            .apply()
    }

    /** Jeder Motor hat seine eigenen Klangregler. */
    fun loadTuning(profile: EngineProfile): SoundTuning {
        val saved = tuningPrefs(profile)
        return SoundParameter.entries.fold(SoundTuning()) { tuning, parameter ->
            tuning.with(parameter, saved.getFloat(parameter.name, SoundTuning.NEUTRAL))
        }
    }

    fun saveTuning(profile: EngineProfile, parameter: SoundParameter, value: Float) =
        tuningPrefs(profile).edit().putFloat(parameter.name, value).apply()

    fun resetTuning(profile: EngineProfile) = tuningPrefs(profile).edit().clear().apply()

    /** Der klassische V8 war zuerst da und nutzt weiter die Datei ohne Zusatz. */
    private fun tuningPrefs(profile: EngineProfile) =
        open(if (profile === EngineProfile.ClassicV8) "tuning" else "tuning-${profile.id}")

    private fun open(name: String) = context.getSharedPreferences(filePrefix + name, Context.MODE_PRIVATE)

    private companion object {
        const val WEATHER_MAX_AGE_MILLIS = 3 * 60 * 60 * 1000L
    }

    private inline fun <reified T : Enum<T>> SharedPreferences.enum(key: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == getString(key, null) } ?: default
}
