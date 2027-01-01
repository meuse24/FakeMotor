package info.meuse24.fakemotor

import android.app.Application
import android.app.KeyguardManager
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
    private val audio = EngineAudio(application, phone.inbox)
    private val store = SettingsStore(application)
    fun needsCockpitTour() = store.needsCockpitTour()
    fun finishCockpitTour() = store.finishCockpitTour()

    // Only the most recent report, in memory. It survives closing Setup.
    internal var lastObdReport by mutableStateOf<Pair<String, String>?>(null)
    val obd = ObdConnection(application, phone, scope)
    var obdConfig by mutableStateOf(store.loadObd())
        private set
    var obdReading by mutableStateOf(info.meuse24.fakemotor.core.ObdReading())
        private set

    fun changeObd(config: ObdConfig) {
        saveObdConfig(if (config.address != obdConfig.address || config.ble != obdConfig.ble || config.elroq != obdConfig.elroq) {
            config.copy(selected = emptyList(), pedalZero = 0f, pedalFull = 255f)
        } else config)
    }

    /** Test results include a fresh calibration for the new profile and adapter. */
    fun applyObdTest(address: String, ble: Boolean, trial: info.meuse24.fakemotor.core.ObdTrial) {
        val tested = trial.liveConfig(address, ble) ?: return
        store.recordAdapter(tested, checkNotNull(trial.benchmark).livePeriodMillis.toInt())
        saveObdConfig(tested)
    }

    internal fun adapterHistory() = store.adapterHistory()

    private fun saveObdConfig(config: ObdConfig) {
        obdConfig = config
        store.saveObd(obdConfig)
        updatePhone()
    }

    private val sprints = SprintStore(application)
    private val song = ThemeSong(application, scope)

    var controls by mutableStateOf(store.loadControls().let { saved ->
        saved.copy(settings = saved.settings.copy(autoNeutral = true))
    })
        private set
    var sprintBest by mutableStateOf(controls.sprintKey?.let(sprints::best))
        private set
    private var savedResult: IntArray? = null
    val sprintReading get() = status.drive?.sprint?.takeIf {
        controls.ignitionOn && controls.sprintActive && it.key == controls.sprintKey && it.restart == controls.sprintRestart
    }
    val sprintLocked by derivedStateOf { controls.sprintActive && sprintReading?.locked == true }

    fun celebrate(record: IntArray) = audio.celebrate(record)

    fun armSprint() = change { it.copy(lightsRequest = it.lightsRequest + 1) }

    fun customPower() = store.customPower(controls.profile)
    fun rankings() = sprints.rankings()
    fun archivedSprints() = sprints.archived()
    fun history(key: SprintKey) = sprints.history(key)

    fun raceAgainst(key: SprintKey) = change {
        it.copy(
            profile = key.profile, tuning = store.loadTuning(key.profile),
            manualRpm = it.manualRpm.coerceIn(key.profile.idleRpm, key.profile.redlineRpm),
            pedal = 0f, brake = 0f, sprintRestart = it.sprintRestart + 1,
            settings = it.settings.copy(
                powerPs = key.ps.takeIf { ps -> ps != key.workshop.power(key.profile) },
                workshop = key.workshop, sprintTarget = key.target, sprintLights = key.lights,
            ),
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

    fun configuredBest() = if (controls.sprintActive) sprintBest else sprints.best(controls.configuredSprint())

    fun restartSprint() = change {
        it.copy(sprintRestart = it.sprintRestart + 1, pedal = 0f, brake = 0f)
    }

    var output by mutableStateOf(store.loadOutput())
        private set

    /** Titelsong bei ausgeschaltetem Motor. */
    var themeSong by mutableStateOf(store.loadThemeSong())
        private set
    val speedUnit get() = controls.settings.speedUnit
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

    private val temperatures = TemperatureController(
        application, scope, store, controls.profile,
        controls = { controls }, status = { status }, position = { phone.status.position },
        onPublished = ::applyColdness,
    )

    /** Berechnete Motortemperatur in °C. */
    val engineCelsius get() = temperatureOf(controls.profile)
    fun temperatureOf(profile: EngineProfile) = temperatures.celsius(profile)

    /** Siehe [TemperatureController.outsideCelsius]. */
    val outsideCelsius get() = temperatures.outsideCelsius
    fun mayLocate() = temperatures.mayLocate()
    fun refreshOutside() = temperatures.refreshOutside()

    init {
        applyColdness()
        DriveService.onStopRequest = ::stopEngine
    }

    fun change(transform: (EngineControls) -> EngineControls) = change(fromCar = false, transform)

    private fun change(fromCar: Boolean, transform: (EngineControls) -> EngineControls) {
        val before = controls
        val after = transform(before).let {
            val stopped = before.ignitionOn && !it.ignitionOn
            val toAuto = before.settings.manualShift && !it.settings.manualShift
            when {
                stopped -> it.copy(pedal = 0f, settings = it.settings.copy(autoNeutral = true))
                toAuto -> it.copy(settings = it.settings.copy(autoNeutral = (status.drive?.gear ?: 0) == 0))
                !it.ignitionOn && it.pedal != 0f -> it.copy(pedal = 0f)
                else -> it
            }
        }
        if (before === after) return
        if (sprintLocked && after.sprintActive && after.ignitionOn &&
            (before.sprintKey != after.sprintKey || before.settings.sprintTarget != after.settings.sprintTarget)
        ) return
        // Bis zum Wechsel gelten noch Profil, Zündung und Leistung des bisherigen Motors.
        val switched = before.profile !== after.profile
        if (switched || before.ignitionOn != after.ignitionOn || before.powerPs != after.powerPs) {
            temperatures.advance()
            if (switched) temperatures.save()
            controls = after.copy(coldness = temperatures.coldness(after.profile))
        } else controls = after
        if (before.sprintKey != after.sprintKey || before.sprintActive != after.sprintActive ||
            before.ignitionOn != after.ignitionOn || before.sprintRestart != after.sprintRestart
        ) sprintBest = after.sprintKey?.let(sprints::best)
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
            temperatures.cancelRefresh()
            temperatures.save()
        }
    }

    private fun applyColdness() {
        val coldness = temperatures.coldness(controls.profile)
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
        val useObd = driving && obdConfig.enabled && obdConfig.address.isNotEmpty()
        obd.update(if (useObd) obdConfig else null)
        if (!useObd) obdReading = phone.inbox.obd
        val playing = controls.ignitionOn
        if (playing != serviceWanted || driving != DriveService.locationWanted || useObd != DriveService.obdWanted) {
            DriveService.locationWanted = driving
            DriveService.obdWanted = useObd
            serviceWanted = playing
            if (playing) DriveService.start(application) else DriveService.stop(application)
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
        if (unit == speedUnit || sprintLocked) return
        changeSettings { it.copy(speedUnit = unit, sprintTarget = store.loadSprintTarget(unit)) }
    }

    fun changeTemperatureUnit(unit: TemperatureUnit) {
        temperatureUnit = unit
        store.saveTemperatureUnit(unit)
    }

    fun enterForeground() {
        if (foreground) return
        foreground = true
        backgroundWatch?.cancel()
        song.onForeground(engineSounding = audio.status.playing)
        updateSong()
        updatePhone()
        // Erst eine sichtbare App darf dem Dienst den Standort sichern, falls ihn das Auto gestartet hat.
        if (serviceWanted && (DriveService.locationWanted || !DriveService.isRunning)) DriveService.start(application)
    }

    /** Beim Sperren bleibt der Motor hörbar. Ein normaler App-Wechsel beendet weiterhin die Simulation. */
    fun leaveForeground() {
        foreground = false
        if (controls.mode != DriveMode.REAL) temperatures.cancelRefresh()
        val locked = !application.getSystemService(PowerManager::class.java).isInteractive ||
            application.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        if (!serviceWanted || (!locked && controls.mode != DriveMode.REAL)) {
            stopEngine()
            temperatures.cancelRefresh()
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
                // onStop kann unmittelbar nach dem Start noch vor onStartCommand eintreffen.
                if (!foreground && !DriveService.isRunning && !belongsToCar) {
                    stopEngine()
                    break
                }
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
            settings = it.settings.copy(powerPs = store.loadPower(profile), workshop = store.loadWorkshop(profile)),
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
                settings = default.settings.copy(autoNeutral = it.settings.autoNeutral),
            )
        }
        store.resetPower()
        selectProfile(default.profile)
        saveOutput(OutputChoice.SPEAKER)
        changeThemeSong(true)
        store.clearAdapterHistory()
        lastObdReport = null
        changeObd(ObdConfig())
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
            sprints.save(sprint.key, result, sprint.reaction)
            savedResult = result
        }
        val now = System.nanoTime()
        if (now - calmNanos > 250_000_000) {
            calmNanos = now
            calmStatus = status
            phoneStatus = phone.status
            obdReading = phone.inbox.obd
            temperatures.update()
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

    private companion object {
        /** Mindestdauer; danach zählt, ob die Tonausgabe noch läuft. */
        const val PREVIEW_NANOS = 400_000_000L
    }
}
