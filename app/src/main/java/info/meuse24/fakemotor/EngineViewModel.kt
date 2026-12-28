package info.meuse24.fakemotor

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import info.meuse24.fakemotor.core.DriveHistory
import info.meuse24.fakemotor.core.DriveMode
import info.meuse24.fakemotor.core.DriveSample
import info.meuse24.fakemotor.core.DriveSettings
import info.meuse24.fakemotor.core.EngineControls
import info.meuse24.fakemotor.core.EngineProfile
import info.meuse24.fakemotor.core.SoundParameter
import info.meuse24.fakemotor.core.SoundTuning
import info.meuse24.fakemotor.core.SprintKey

/**
 * Motor, Sensoren und Einstellungen für Oberfläche und Android Auto. Lebt so lange wie der App-Prozess,
 * siehe [FakeMotorApplication].
 */
class EngineViewModel(private val application: Application) {
    private val scope = MainScope()
    private val phone = PhoneSensors(application)
    private val roughLocation = RoughLocation(application)
    private val audio = EngineAudio(application, phone.inbox)
    private val store = SettingsStore(application)
    private val song = ThemeSong(application, scope)

    var controls by mutableStateOf(store.loadControls())
        private set
    var sprintBest by mutableStateOf(controls.sprintKey?.let(store::best))
        private set
    private var savedResult: IntArray? = null
    val sprintReading get() = status.drive?.sprint?.takeIf {
        controls.ignitionOn && controls.sprintActive && it.key == controls.sprintKey && it.restart == controls.sprintRestart
    }
    val sprintLocked get() = sprintReading?.locked == true

    fun celebrate(record: IntArray) = audio.celebrate(record)

    fun armSprint() = change { it.copy(lightsRequest = it.lightsRequest + 1) }

    fun rankings() = store.rankings()
    fun history(key: SprintKey) = store.history(key)

    fun raceAgainst(key: SprintKey) = change {
        it.copy(
            profile = key.profile, tuning = store.loadTuning(key.profile),
            manualRpm = it.manualRpm.coerceIn(key.profile.idleRpm, key.profile.redlineRpm),
            pedal = 0f, brake = 0f, sprintRestart = it.sprintRestart + 1,
            settings = it.settings.copy(powerPs = key.ps, sprintTarget = key.target, sprintLights = key.lights),
        )
    }

    // Die Getriebewahl bleibt erhalten. Nur driveSettings erzwingt im Sprint die Handschaltung.
    fun selectSprint(enabled: Boolean) = change {
        it.copy(
            mode = DriveMode.DRIVE, scenario = null, pedal = 0f, brake = 0f,
            ignitionOn = it.ignitionOn && !enabled,
            settings = it.settings.copy(sprintEnabled = enabled),
            sprintRestart = it.sprintRestart + 1,
        )
    }

    fun configuredBest() = if (controls.sprintActive) sprintBest else store.best(controls.configuredSprint())

    fun restartSprint() = change {
        it.copy(sprintRestart = it.sprintRestart + 1, pedal = 0f, brake = 0f)
    }

    var output by mutableStateOf(store.loadOutput())
        private set

    /** Titelsong bei ausgeschaltetem Motor. */
    var themeSong by mutableStateOf(store.loadThemeSong())
        private set
    var speedUnit by mutableStateOf(store.loadSpeedUnit())
        private set
    var temperatureUnit by mutableStateOf(store.loadTemperatureUnit())
        private set
    private var foreground = false
    private var serviceWanted = false
    private var backgroundWatch: Job? = null

    /** Der Motor wurde am Auto gestartet oder dort übernommen: Er beansprucht den Ton und geht beim Abstecken aus. */
    var belongsToCar = false
        private set

    /** Android wählt die Tonausgabe, nicht das Setup. */
    private var carOutput = false

    /** Neben Android Auto schweigt der Titelsong, sonst nähme er zum Beispiel dem Radio den Ton weg. */
    var carConnected = false
        set(connected) {
            field = connected
            updateSong()
        }

    /** Meldet Android Auto, dass sich etwas geändert haben kann. */
    var onChanged: (() -> Unit)? = null

    /** Sensordaten echter Fahrten in eine Datei auf dem Handy schreiben. */
    var recordDrives by mutableStateOf(store.loadRecordDrives())
        private set
    var phoneStatus by mutableStateOf(PhoneStatus())
        private set

    /** Solange ein Probe-Gangwechsel klingt, macht der Titelsong Pause. */
    private var previewUntilNanos = 0L
    private val recorder = DriveHistory()

    /** Die letzten Sekunden der Fahrt, unabhängig vom gerade sichtbaren Bildschirm. */
    var history by mutableStateOf<List<DriveSample>>(emptyList())
        private set
    var status by mutableStateOf(AudioStatus())
        private set

    /** Wie [status], aber nur wenige Male pro Sekunde neu; für Zahlen, die niemand schneller liest. */
    var calmStatus by mutableStateOf(AudioStatus())
        private set
    private var calmNanos = 0L

    private val temperatures = store.loadTemperatures(controls.profile)
    private val readings = mutableStateMapOf<EngineProfile, Float>()
    private var temperatureMillis = SystemClock.elapsedRealtime()
    private var temperatureSavedMillis = 0L

    /** Berechnete Motortemperatur in °C. */
    val engineCelsius get() = temperatureOf(controls.profile)
    fun temperatureOf(profile: EngineProfile) = readings.getValue(profile)

    /** Letzte Außentemperatur in °C vom Wetterdienst, in allen Betriebsarten; null, wenn keine oder nur eine veraltete da ist. */
    var outsideCelsius by mutableStateOf(store.loadWeather())
        private set
    private var weather: Job? = null

    init {
        publishTemperatures()
        DriveService.onStopRequest = ::stopEngine
    }

    fun change(transform: (EngineControls) -> EngineControls) = change(fromCar = false, transform)

    private fun change(fromCar: Boolean, transform: (EngineControls) -> EngineControls) {
        val before = controls
        val after = transform(before).let { if (it.ignitionOn || it.pedal == 0f) it else it.copy(pedal = 0f) }
        if (sprintLocked && after.sprintActive && after.ignitionOn &&
            (before.sprintKey != after.sprintKey || before.settings.sprintTarget != after.settings.sprintTarget)
        ) return
        // Bis zum Wechsel gelten noch Profil, Zündung und Leistung des bisherigen Motors.
        val switched = before.profile !== after.profile
        if (switched || before.ignitionOn != after.ignitionOn || before.powerPs != after.powerPs) {
            advanceTemperatures()
            updateReadings()
            if (switched) store.saveTemperatures(temperatures)
            controls = after.copy(coldness = coldness(after.profile))
        } else controls = after
        if (before.sprintKey != after.sprintKey || before.sprintActive != after.sprintActive ||
            before.ignitionOn != after.ignitionOn || before.sprintRestart != after.sprintRestart
        ) sprintBest = after.sprintKey?.let(store::best)
        val saved = before.volume != controls.volume || before.settings != controls.settings ||
            before.soundDelaySeconds != controls.soundDelaySeconds || before.profile !== controls.profile
        if (saved) store.save(controls, output)
        // Erst beim nächsten Start neu entscheiden, sonst wechselte das Ausklingen den Lautsprecher.
        if (controls.ignitionOn && !before.ignitionOn) {
            belongsToCar = fromCar
            carOutput = fromCar
        }
        updateAudio()
        updateSong()
        updatePhone()
        if (before.ignitionOn != controls.ignitionOn) onIgnition(controls.ignitionOn)
        onChanged?.invoke()
    }

    private fun updateAudio() = audio.update(controls, if (carOutput) null else output)

    fun mayDriveLive() = phone.isPermitted()

    /** Startet „Live“. Läuft der Motor schon, wechselt es nur den Motor und holt einen am Handy gestarteten ins Auto. */
    fun startFromCar(profile: EngineProfile) {
        if (profile !== controls.profile) selectProfile(profile)
        if (controls.ignitionOn) {
            if (!belongsToCar) {
                belongsToCar = true
                carOutput = true
                updateAudio()
            }
        } else if (mayDriveLive()) {
            change(fromCar = true) { it.copy(mode = DriveMode.REAL, ignitionOn = true, settings = it.settings.copy(sprintEnabled = false)) }
            if (!foreground) watchInBackground()
        }
        onChanged?.invoke()
    }

    private fun onIgnition(on: Boolean) {
        if (on) {
            refreshOutside()
        } else {
            weather?.cancel()
            store.saveTemperatures(temperatures)
        }
    }

    fun mayLocate() = roughLocation.isPermitted()

    /** Holt die Außentemperatur: bei jedem Motorstart, nach dem Erteilen der Freigabe und auf Wunsch. */
    fun refreshOutside() {
        weather?.cancel()
        weather = scope.launch { fetchOutside() }
    }

    /** Ohne Ort oder Netz einige Versuche. */
    private suspend fun fetchOutside() {
        repeat(WEATHER_ATTEMPTS) {
            if (!mayLocate()) return
            val position = phone.status.position ?: roughLocation.find()
            val celsius = position?.let { OutsideTemperature.fetch(it) }
            if (celsius != null) {
                advanceTemperatures()
                temperatures.updateOutside(celsius)
                store.saveWeather(celsius)
                store.saveTemperatures(temperatures)
                publishTemperatures()
                return
            }
            delay(WEATHER_RETRY_MILLIS)
        }
    }

    private fun advanceTemperatures() {
        val now = SystemClock.elapsedRealtime()
        val seconds = (now - temperatureMillis) / 1000f
        temperatureMillis = now
        temperatures.advance(seconds, controls.profile.takeIf { controls.ignitionOn },
            status.rpm, status.load, status.drive?.speed ?: 0f, controls.powerPs)
        if (controls.ignitionOn && now - temperatureSavedMillis > 60_000) {
            temperatureSavedMillis = now
            store.saveTemperatures(temperatures)
        }
    }

    private fun updateReadings() {
        for (profile in EngineProfile.all) readings[profile] = tenths(temperatures[profile].celsius)
    }

    private fun coldness(profile: EngineProfile) = (temperatures[profile].coldness * 50).roundToInt() / 50f

    private fun publishTemperatures() {
        updateReadings()
        outsideCelsius = store.loadWeather()
        val coldness = coldness(controls.profile)
        if (coldness != controls.coldness) {
            controls = controls.copy(coldness = coldness)
            updateAudio()
        }
    }

    fun changeRecordDrives(on: Boolean) {
        recordDrives = on
        store.saveRecordDrives(on)
        updatePhone()
    }

    /** Auch nach dem Erteilen der Standortfreigabe aufrufen. GPS sucht schon vor dem Motorstart. */
    fun updatePhone() {
        val real = controls.mode == DriveMode.REAL
        val driving = real && controls.ignitionOn && phone.isPermitted()
        if (driving != serviceWanted) {
            serviceWanted = driving
            if (driving) DriveService.start(application) else DriveService.stop(application)
        }
        val active = real && (foreground || driving)
        phone.update(active, recording = active && recordDrives && controls.ignitionOn)
    }

    fun changeThemeSong(on: Boolean) {
        themeSong = on
        store.saveThemeSong(on)
        updateSong()
    }

    fun changeSpeedUnit(unit: SpeedUnit) {
        speedUnit = unit
        store.saveSpeedUnit(unit)
    }

    fun changeTemperatureUnit(unit: TemperatureUnit) {
        temperatureUnit = unit
        store.saveTemperatureUnit(unit)
    }

    fun enterForeground() {
        if (foreground) return
        foreground = true
        song.onForeground(engineSounding = audio.status.playing)
        updateSong()
        updatePhone()
        // Erst eine sichtbare App darf dem Dienst den Standort sichern, falls ihn das Auto gestartet hat.
        if (serviceWanted) DriveService.start(application)
    }

    /** Nur eine echte Fahrt läuft weiter, wenn der Bildschirm ausgeht oder eine andere App kommt. */
    fun leaveForeground() {
        foreground = false
        if (!serviceWanted || !(DriveService.isRunning || belongsToCar)) {
            stopEngine()
            weather?.cancel()
            return
        }
        watchInBackground()
    }

    /** Ohne Bildaufbau fragt sonst niemand nach Audiofehlern und GPS-Empfang. */
    private fun watchInBackground() {
        backgroundWatch?.cancel()
        backgroundWatch = scope.launch {
            while (!foreground && controls.ignitionOn) {
                refreshStatus()
                delay(1000)
            }
        }
    }

    private var driveVisible = true

    fun showDriveScreen(visible: Boolean) {
        driveVisible = visible
        updateSong()
    }

    private fun updateSong() = song.update(
        themeSong && foreground && !carConnected && !controls.ignitionOn && previewUntilNanos == 0L, controls.volume, output,
        sprint = driveVisible && controls.sprintActive,
    )

    /** Jeder Motor behält seine eigenen Klangregler. */
    fun selectProfile(profile: EngineProfile) = change {
        it.copy(
            profile = profile,
            tuning = store.loadTuning(profile),
            settings = it.settings.copy(powerPs = store.loadPower(profile)),
            manualRpm = it.manualRpm.coerceIn(profile.idleRpm, profile.redlineRpm),
        )
    }

    fun changeSettings(transform: (DriveSettings) -> DriveSettings) =
        change { it.copy(settings = transform(it.settings)) }

    fun shift(step: Int) = change { it.copy(shiftRequests = it.shiftRequests + step) }

    /** Lässt einen Gangwechsel mit den aktuellen Einstellungen hören. */
    fun previewShift() {
        previewUntilNanos = System.nanoTime() + PREVIEW_NANOS
        change { it.copy(previewRequests = it.previewRequests + 1) }
    }

    /** Der Klang hat eine eigene Taste zum Zurücksetzen und bleibt hier unverändert. */
    fun resetSettings() {
        val default = EngineControls()
        change {
            it.copy(
                volume = default.volume,
                soundDelaySeconds = default.soundDelaySeconds,
                settings = default.settings,
            )
        }
        store.resetPower()
        selectProfile(default.profile)
        saveOutput(OutputChoice.SPEAKER)
        changeThemeSong(true)
        changeRecordDrives(false)
        changeSpeedUnit(SpeedUnit.KMH)
        changeTemperatureUnit(TemperatureUnit.CELSIUS)
    }

    fun tune(parameter: SoundParameter, value: Float) {
        change { it.copy(tuning = it.tuning.with(parameter, value)) }
        store.saveTuning(controls.profile, parameter, value)
    }

    fun resetTuning() {
        change { it.copy(tuning = SoundTuning()) }
        store.resetTuning(controls.profile)
    }

    /** Gilt sofort, auch wenn der Ton gerade aus dem Auto kommt. */
    fun selectOutput(choice: OutputChoice) {
        carOutput = false
        saveOutput(choice)
    }

    private fun saveOutput(choice: OutputChoice) {
        output = choice
        store.save(controls, choice)
        updateAudio()
        updateSong()
    }

    fun refreshStatus() {
        status = audio.status
        val sprint = status.drive?.sprint
        val result = sprint?.result
        if (result != null && result !== savedResult) {
            store.saveSprint(sprint.key, result, sprint.reaction)
            savedResult = result
        }
        val now = System.nanoTime()
        if (now - calmNanos > 250_000_000) {
            calmNanos = now
            calmStatus = status
            phoneStatus = phone.status
            advanceTemperatures()
            publishTemperatures()
            onChanged?.invoke()
        }
        if (previewUntilNanos != 0L && now > previewUntilNanos && !status.playing) {
            previewUntilNanos = 0L
            updateSong()
        }
        recorder.add(now, status.drive, status.rpm, status.load)
        history = recorder.samples
        // Nach einem Audiofehler soll die Starttaste wieder „Start“ zeigen.
        if (status.error != null && controls.ignitionOn && !status.playing) {
            change { it.copy(ignitionOn = false, pedal = 0f, brake = 0f) }
        }
    }

    fun stopEngine() = change { it.copy(ignitionOn = false, pedal = 0f, brake = 0f) }

    /** Feiner braucht es die Anzeige nicht, sonst würde sie ständig neu aufgebaut. */
    private fun tenths(value: Float) = (value * 10).roundToInt() / 10f

    private companion object {
        /** Mindestdauer; danach zählt, ob die Tonausgabe noch läuft. */
        const val PREVIEW_NANOS = 400_000_000L
        const val WEATHER_ATTEMPTS = 10
        const val WEATHER_RETRY_MILLIS = 30_000L
    }
}
