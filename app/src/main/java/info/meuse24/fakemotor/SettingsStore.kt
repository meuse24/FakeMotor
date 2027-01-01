package info.meuse24.fakemotor

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import info.meuse24.fakemotor.core.Obd
import info.meuse24.fakemotor.core.AdapterScore
import info.meuse24.fakemotor.core.adapterKey
import info.meuse24.fakemotor.core.DriveSettings
import info.meuse24.fakemotor.core.DriveStyle
import info.meuse24.fakemotor.core.EngineControls
import info.meuse24.fakemotor.core.EngineProfile
import info.meuse24.fakemotor.core.EngineTemperature
import info.meuse24.fakemotor.core.EngineTemperatures
import info.meuse24.fakemotor.core.SensorErrors
import info.meuse24.fakemotor.core.SoundParameter
import info.meuse24.fakemotor.core.SoundTuning
import info.meuse24.fakemotor.core.Workshop

/**
 * Speichert alle Einstellungen samt Klangreglern; Sprintzeiten liegen im [SprintStore].
 *
 * @param filePrefix trennt Tests von den echten Einstellungen
 */
class SettingsStore(private val context: Context, private val filePrefix: String = "") {
    private val prefs = open("settings")

    init {
        EngineProfile.all.forEach(::migrateWorkshop)
        // Only undo the 0.9.6 default on devices that ran its migration.
        if (prefs.getBoolean("brakeDefault096", false)) {
            prefs.edit {
                remove("brakeDefault096")
                if (prefs.getFloat("brakeThreshold", Float.NaN) == -1.2f) remove("brakeThreshold")
            }
        }
    }

    fun needsCockpitTour() = !prefs.getBoolean("cockpitTourSeen", false)

    fun finishCockpitTour() = prefs.edit { putBoolean("cockpitTourSeen", true) }

    fun loadOutput() = prefs.enum("output", OutputChoice.SPEAKER)

    fun loadControls(): EngineControls {
        val default = EngineControls()
        val unit = loadSpeedUnit()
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
                workshop = loadWorkshop(profile),
                style = prefs.enum("style", drive.style),
                sprintLights = prefs.getBoolean("sprintLights", DriveSettings().sprintLights),
                speedUnit = unit,
                sprintTarget = loadSprintTarget(unit),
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

    fun adapterHistory(): List<AdapterScore> {
        val saved = prefs.getString("obdHistory", null).orEmpty().split(';').mapNotNull { entry ->
            val fields = entry.split(',')
            if (fields.size != 4) return@mapNotNull null
            val count = fields[2].toIntOrNull() ?: return@mapNotNull null
            AdapterScore(fields[0], fields[1] == "true", count, fields[3].toIntOrNull())
        }
        // Older builds stored the selected queries, but no benchmark.
        val active = loadObd()
        if (active.selected.isEmpty() || active.address.isEmpty()) return saved
        val key = adapterKey(active.address, active.ble)
        return if (saved.any { it.key == key }) saved
        else listOf(AdapterScore(key, active.elroq, active.selected.size, null)) + saved
    }

    fun recordAdapter(config: ObdConfig, periodMs: Int) {
        if (config.selected.isEmpty() || config.address.isEmpty()) return
        val score = AdapterScore(adapterKey(config.address, config.ble), config.elroq, config.selected.size, periodMs)
        val recent = listOf(score) + adapterHistory().filterNot { it.key == score.key }
        prefs.edit {
            putString("obdHistory", recent.take(12).joinToString(";") {
                "${it.key},${it.meb},${it.signals},${it.periodMs ?: ""}"
            })
        }
    }

    fun clearAdapterHistory() = prefs.edit { remove("obdHistory") }

    fun loadObd(): ObdConfig {
        val elroq = prefs.getBoolean("obdElroq", false)
        val saved = prefs.getStringSet("obdRequests", emptySet()).orEmpty()
        val requests = Obd.candidates(elroq).filter { it.storageKey in saved }
        return ObdConfig(
            prefs.getString("obdAddress", null).orEmpty(), elroq, prefs.getBoolean("obdEnabled", false),
            Obd.select(elroq, requests), prefs.getFloat("obdZero", 0f), prefs.getFloat("obdFull", 255f),
            ble = prefs.getBoolean("obdBle", false),
        )
    }

    fun saveObd(config: ObdConfig) = prefs.edit()
        .putString("obdAddress", config.address)
        .putBoolean("obdElroq", config.elroq)
        .putBoolean("obdBle", config.ble)
        .putStringSet("obdRequests", config.selected.map { it.storageKey }.toSet())
        .putFloat("obdZero", config.pedalZero)
        .putFloat("obdFull", config.pedalFull)
        .putBoolean("obdEnabled", config.enabled).apply()

    /** Ab Werk aus, weil die Aufzeichnung den gefahrenen Weg enthält. */
    fun loadRecordDrives() = prefs.getBoolean("recordDrives", false)

    fun saveRecordDrives(on: Boolean) = prefs.edit().putBoolean("recordDrives", on).apply()

    fun loadSpeedUnit() = prefs.enum("speedUnit", SpeedUnit.KMH)

    private fun targetKey(unit: SpeedUnit) = if (unit == SpeedUnit.MPH) "sprintTargetMph" else "sprintTarget"

    fun loadSprintTarget(unit: SpeedUnit) =
        prefs.getInt(targetKey(unit), DriveSettings(speedUnit = unit).sprintTarget).coerceIn(10, 350)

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

    /** Manuelle Leistung pro Motor. Ohne Vorgabe gilt die Werkstatt-Abstimmung. */
    fun loadPower(profile: EngineProfile): Float? =
        if (prefs.contains(powerKey(profile))) prefs.getFloat(powerKey(profile), 0f) else null

    fun loadWorkshop(profile: EngineProfile) = prefs.enum("workshop-${profile.id}", Workshop.Stock)

    fun customPower(profile: EngineProfile) = loadPower(profile)
        ?: prefs.getFloat("custom-${profile.id}", profile.vehicle.powerPs)

    private fun migrateWorkshop(profile: EngineProfile) {
        val key = "workshop-${profile.id}"
        val stored = prefs.getString(key, null) ?: return
        val legacy = Workshop.legacyPower(profile, stored) ?: return
        val preset = when (stored) {
            "11100" -> Workshop.Stage1
            "22211" -> Workshop.Stage2
            "33333" -> Workshop.Stage3
            else -> Workshop.Stock
        }
        val power = loadPower(profile) ?: legacy
        val stage = if (power == preset.power(profile)) preset else Workshop.Stock
        val edit = prefs.edit().putString(key, stage.name)
        if (power == stage.power(profile)) {
            edit.remove(powerKey(profile))
        } else {
            edit.putFloat(powerKey(profile), power).putFloat("custom-${profile.id}", power)
        }
        edit.apply()
    }

    fun resetPower() = prefs.edit().apply {
        EngineProfile.all.forEach { remove(powerKey(it)).remove("workshop-${it.id}").remove("custom-${it.id}") }
    }.apply()

    private fun powerKey(profile: EngineProfile) = "power-${profile.id}"

    fun save(controls: EngineControls, output: OutputChoice) {
        val drive = controls.settings
        val errors = drive.sensorErrors
        prefs.edit()
            .putString("output", output.name)
            .putString("profile", controls.profile.id)
            .putString("workshop-${controls.profile.id}", drive.workshop.name)
            .apply {
                val key = powerKey(controls.profile)
                drive.powerPs?.let { putFloat(key, it).putFloat("custom-${controls.profile.id}", it) } ?: remove(key)
            }
            .putFloat("volume", controls.volume)
            .putFloat("soundDelay", controls.soundDelaySeconds)
            .putString("style", drive.style.name)
            .remove("sprintEnabled")
            .putBoolean("sprintLights", drive.sprintLights)
            .putString("speedUnit", drive.speedUnit.name)
            .putInt(targetKey(drive.speedUnit), drive.sprintTarget)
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
