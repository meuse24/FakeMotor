package info.meuse24.fakemotor

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import info.meuse24.fakemotor.core.ObdTrial
import info.meuse24.fakemotor.core.plausibleAtRest
import info.meuse24.fakemotor.core.ObdAdapter
import info.meuse24.fakemotor.core.ObdCapture
import info.meuse24.fakemotor.core.ObdBenchmark
import info.meuse24.fakemotor.core.ObdLog
import info.meuse24.fakemotor.core.ObdRequest
import info.meuse24.fakemotor.core.ObdResult
import info.meuse24.fakemotor.core.ObdSensor
import info.meuse24.fakemotor.core.ObdSession
import info.meuse24.fakemotor.core.ObdStage
import info.meuse24.fakemotor.core.MebSignal
import info.meuse24.fakemotor.core.identify
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.compose.runtime.setValue
import info.meuse24.fakemotor.core.Obd
import info.meuse24.fakemotor.core.ObdReading
import info.meuse24.fakemotor.core.SensorInbox
import java.io.IOException
import java.io.Closeable
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*

data class ObdConfig(
    val address: String = "",
    val elroq: Boolean = false,
    val enabled: Boolean = false,
    val selected: List<ObdRequest> = emptyList(),
    val pedalZero: Float = 0f,
    /** Rohwert bei Vollgas, 255 ohne Abgleich. */
    val pedalFull: Float = 255f,
    val ble: Boolean = false,
) {
    val transport get() = if (ble) "BLE" else "Classic"
    val pedalRequest get() = selected.firstOrNull { it.sensor == ObdSensor.PEDAL }
}

internal fun ObdTrial.liveConfig(address: String, ble: Boolean = false): ObdConfig? =
    if (accepted.isEmpty()) null else ObdConfig(address, meb, true, accepted, zero, ble = ble)

fun Context.canConnectObd() = Build.VERSION.SDK_INT < 31 ||
    checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

/** Nur bereits gekoppelte Geräte, ohne reine BLE-Geräte (kein RFCOMM). Die Auswahl erfolgt ausdrücklich im Setup. */
@SuppressLint("MissingPermission")
fun Context.obdDevices(): List<Pair<String, String>> = try {
    if (!canConnectObd()) emptyList() else getSystemService(BluetoothManager::class.java)
        ?.adapter?.bondedDevices.orEmpty().filter { it.type != BluetoothDevice.DEVICE_TYPE_LE }
        .map { it.address to (it.name ?: it.address) }.sortedBy { it.second }
} catch (_: SecurityException) {
    emptyList()
}

class ObdConnection(private val context: Context, private val phone: PhoneSensors, private val scope: CoroutineScope) {
    private val inbox: SensorInbox get() = phone.inbox
    private var current: ObdConfig? = null
    private var job: Job? = null
    private val socketLock = Mutex()
    @Volatile private var insecureWorked = false
    var status by mutableIntStateOf(R.string.obd_idle)
        private set

    // Serialize publication with reset so a cancelled socket cannot restore stale data.
    @Synchronized
    private fun publish(owner: Job, reading: ObdReading) {
        if (owner.isActive) inbox.obd = reading
    }

    @Synchronized
    fun update(next: ObdConfig?) {
        if (next == current) return
        current = next
        job?.cancel()
        inbox.obd = ObdReading()
        status = R.string.obd_idle
        if (next == null) return
        job = scope.launch {
            var failures = 0
            while (isActive) {
                status = R.string.obd_connecting
                try {
                    // Jeder dritte Versuch ohne gesicherte Verbindung, manche Adapter brauchen das.
                    val insecure = insecureWorked != (failures % 3 == 2)
                    withAdapter(next, null, listOf(insecure)) { adapter ->
                        failures = 0
                        val session = ObdSession(next.elroq, next.selected, next.pedalZero, next.pedalFull)
                        val owner = currentCoroutineContext().job
                        var recording: String? = null
                        var capture: ObdCapture? = null
                        fun read(request: ObdRequest) =
                            capture?.primary(request, next.pedalZero, next.pedalFull) { adapter.read(request) }
                                ?: adapter.read(request)
                        val sendReading = { reading: ObdReading -> publish(owner, reading) }
                        while (isActive) {
                            val file = phone.status.recording
                            if (recording != file) {
                                recording = file
                                capture = file?.let { name ->
                                    ObdCapture(SystemClock::elapsedRealtimeNanos) { phone.recordObd(name, it) }
                                }
                            }
                            val start = SystemClock.elapsedRealtimeNanos()
                            val reading = session.poll(SystemClock::elapsedRealtimeNanos, sendReading, ::read)
                            val now = SystemClock.elapsedRealtimeNanos()
                            val valid = reading.hasSpeed(now) || reading.hasPedal(now)
                            withContext(Dispatchers.Main) {
                                status = if (valid) R.string.obd_active else R.string.obd_no_data
                            }
                            val pause = SystemClock.elapsedRealtime()
                            if (next.elroq && file != null && phone.status.recording == file) {
                                capture?.extra(start, reading, {
                                    session.refreshPedal(SystemClock::elapsedRealtimeNanos, sendReading, ::read)
                                }, adapter::probe)
                            }
                            delay((Obd.LIVE_PAUSE_MILLIS - (SystemClock.elapsedRealtime() - pause)).coerceAtLeast(0))
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    ensureActive()
                    failures++
                    status = if (context.canConnectObd()) R.string.obd_failed else R.string.obd_permission
                }
                inbox.obd = ObdReading()
                delay(8000)
            }
        }
    }

    /** Auto starts with MEB. Reset the ELM before standard OBD to remove CAN filters. */
    suspend fun test(
        address: String, ble: Boolean, meb: Boolean?, log: ObdLog, extended: Boolean, report: (ObdResult) -> Unit,
    ): ObdTrial {
        val config = ObdConfig(address, meb ?: true, ble = ble)
        var best: ObdTrial? = null
        try {
            withAdapter(config, log, listOf(false, false, true)) { adapter ->
                best = testProfiles(adapter, meb, log, extended, report)
            }
            return checkNotNull(best)
        } catch (e: Exception) {
            if (!currentCoroutineContext().isActive) log.cancelled = true
            else if (log.error == null) log.error = "${e.javaClass.simpleName}: ${e.message}"
            throw e
        }
    }

    /** Liest zehn Sekunden lang das Fahrpedal und liefert den Rohwert bei Vollgas, null bei zu wenig Pedalweg. */
    suspend fun measurePedal(config: ObdConfig, report: (Float) -> Unit): Float? {
        val request = checkNotNull(config.pedalRequest)
        val values = mutableListOf<Float>()
        withAdapter(config, null, listOf(false, false, true)) { adapter ->
            val end = SystemClock.elapsedRealtime() + 10_000
            while (SystemClock.elapsedRealtime() < end) {
                val value = request.decode(adapter.read(request)) ?: continue
                values.add(value)
                withContext(Dispatchers.Main) { report(value) }
            }
        }
        return Obd.pedalFull(values, config.pedalZero)
    }

    private suspend fun withAdapter(
        config: ObdConfig, log: ObdLog?, variants: List<Boolean>, run: suspend (ObdAdapter) -> Unit,
    ) {
        socketLock.withLock {
            withContext(Dispatchers.IO) { connect(config, log, variants, run) }
        }
    }

    /** [variants]: Verbindungsversuche der Reihe nach, true ohne gesicherte Verbindung. */
    @SuppressLint("MissingPermission")
    private suspend fun connect(
        config: ObdConfig, log: ObdLog?, variants: List<Boolean>, run: suspend (ObdAdapter) -> Unit,
    ) = coroutineScope {
        log?.stage = ObdStage.PERMISSION
        check(context.canConnectObd()) { "BLUETOOTH_CONNECT" }
        log?.stage = ObdStage.BLUETOOTH
        val adapter = checkNotNull(context.getSystemService(BluetoothManager::class.java)?.adapter) { "No Bluetooth" }
        check(adapter.isEnabled) { "Bluetooth off" }
        log?.stage = ObdStage.PAIRING
        val device = if (config.ble) adapter.getRemoteDevice(config.address)
            else checkNotNull(adapter.bondedDevices.firstOrNull { it.address == config.address }) { "Not paired" }
        log?.note("Bluetooth", "${device.name.orEmpty()} · " + if (config.ble) "BLE" else "Classic")
        if (!config.ble) log?.note("SPP", device.uuids?.let { list -> if (list.any { it.uuid == SPP }) "yes" else "no" } ?: "?")
        log?.stage = ObdStage.CONNECT

        // connect/read blockieren auch nach Coroutine-Abbruch. close() weckt beide auf.
        val open = AtomicReference<Closeable?>()
        val deadline = AtomicLong(Long.MAX_VALUE)
        val guard = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                while (true) {
                    val limit = deadline.get()
                    if (SystemClock.elapsedRealtime() >= limit && deadline.compareAndSet(limit, Long.MAX_VALUE)) {
                        log?.add("Timeout")
                        runCatching { open.getAndSet(null)?.close() }
                    }
                    delay(250)
                }
            } finally {
                runCatching { open.getAndSet(null)?.close() }
            }
        }
        try {
            val exchange: (String) -> String = if (config.ble) {
                val ble = BleObd()
                open.set(ble)
                ensureActive()
                deadline.set(SystemClock.elapsedRealtime() + 15000)
                ble.connect(context, device, log)
                ble::command
            } else {
                var connected: BluetoothSocket? = null
                for ((index, insecure) in variants.withIndex()) {
                    if (index > 0) delay(500)
                    ensureActive()
                    val socket = if (insecure) device.createInsecureRfcommSocketToServiceRecord(SPP)
                    else device.createRfcommSocketToServiceRecord(SPP)
                    open.set(socket)
                    // Ein Abbruch vor dem Eintragen hätte diesen Socket nicht mehr geschlossen.
                    if (!isActive) runCatching { socket.close() }
                    ensureActive()
                    deadline.set(SystemClock.elapsedRealtime() + 15000)
                    val name = "RFCOMM ${index + 1}/${variants.size} " + if (insecure) "insecure" else "secure"
                    try {
                        if (log == null) socket.connect() else log.trace(name) { socket.connect(); "OK" }
                        connected = socket
                        insecureWorked = insecure
                        log?.note("RFCOMM", name)
                        break
                    } catch (e: IOException) {
                        runCatching { socket.close() }
                        ensureActive()
                        if (index == variants.lastIndex) throw e
                    } finally {
                        deadline.set(Long.MAX_VALUE)
                    }
                }
                val socket = checkNotNull(connected)
                val send: (String) -> String = { socket.command(it) }
                send
            }
            deadline.set(Long.MAX_VALUE)
            log?.stage = ObdStage.INIT
            // Bis zur ersten Antwort des Autos kann jede Standardabfrage die Protokollsuche auslösen.
            var searching = true
            val commands = ObdAdapter { command ->
                ensureActive()
                val search = searching && (command.startsWith("01") || command == "0902")
                deadline.set(SystemClock.elapsedRealtime() + if (search) 30000 else 10000)
                try {
                    val reply = if (log == null) exchange(command) else log.trace(command) { exchange(command) }
                    if (search && reply.lineSequence().any { it.trim().startsWith("41") || it.contains("4902") }) searching = false
                    reply
                } finally {
                    deadline.set(Long.MAX_VALUE)
                }
            }
            commands.initialize()
            run(commands)
        } finally {
            guard.cancel()
            runCatching { open.getAndSet(null)?.close() }
        }
    }

    private fun BluetoothSocket.command(command: String): String {
        outputStream.write((command + "\r").toByteArray(Charsets.US_ASCII))
        val response = StringBuilder()
        while (response.length < 1024) {
            val byte = inputStream.read()
            if (byte < 0) throw IOException("EOF")
            if (byte == '>'.code) return response.toString()
            // Der ELM327 streut laut Datenblatt gelegentlich Nullbytes ein.
            if (byte != 0) response.append(byte.toChar())
        }
        throw IOException("ELM327: no prompt for $command")
    }

    private companion object {
        val SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")
    }
}

internal suspend fun testProfiles(
    adapter: ObdAdapter, meb: Boolean?, log: ObdLog, extended: Boolean, report: (ObdResult) -> Unit,
    now: () -> Long = SystemClock::elapsedRealtimeNanos,
): ObdTrial {
    var best: ObdTrial? = null
    for (profile in if (meb == null) listOf(true, false) else listOf(meb)) {
        log.testingMeb = profile
        log.add(if (profile) "MEB" else "OBD2")
        if (best != null) {
            log.stage = ObdStage.INIT
            adapter.initialize()
        }
        val trial = measure(profile, log, adapter, extended, report, now)
        log.trials = log.trials + trial
        if (trial.benchmark?.lost == true) throw IOException("OBD connection lost")
        if (best == null || trial.betterThan(best)) best = trial
        if (trial.accepted.size == 2) break
    }
    log.stage = ObdStage.DONE
    return checkNotNull(best)
}

private suspend fun measure(
    meb: Boolean, log: ObdLog, adapter: ObdAdapter, extended: Boolean, report: (ObdResult) -> Unit, now: () -> Long,
): ObdTrial {
    for (command in listOf("ATI", "AT@1", "ATRV")) log.note(command, adapter.info(command))
    log.stage = ObdStage.IDENTIFY
    val vehicle = adapter.identify(meb)
    if (log.vehicle?.type == null) log.vehicle = log.vehicle?.copy(type = vehicle.type) ?: vehicle
    log.stage = ObdStage.QUERIES
    val results = mutableListOf<ObdResult>()
    for (request in Obd.testRequests(meb)) {
        val start = SystemClock.elapsedRealtime()
        var raw = ""
        var value: Float? = null
        for (attempt in 1..3) {
            raw = try {
                adapter.read(request)
            } catch (e: IllegalStateException) {
                if (e is CancellationException) throw e
                "ELM: ${e.message}"
            }
            value = request.decode(raw)
            // Eine erfolglose Protokollsuche dauert lange und wird durch Wiederholen nicht besser.
            if (value != null || raw.contains("UNABLE")) break
            delay(100)
        }
        val result = ObdResult(request, value, SystemClock.elapsedRealtime() - start, raw.trim().take(128))
        results.add(result)
        withContext(Dispatchers.Main) { report(result) }
    }
    log.note("ATDPN", adapter.info("ATDPN"))
    val selected = Obd.select(meb, results.filter { it.plausibleAtRest() }.map { it.request })
    var measured: ObdBenchmark? = null
    if (selected.isNotEmpty()) {
        log.stage = ObdStage.BENCHMARK
        log.muted = true
        measured = try {
            ObdBenchmark.run(selected, 10_000_000_000L, now, adapter::read)
        } finally {
            log.muted = false
        }
        // Nach einem Abbruch schließt der Wächter den Socket. Das ist kein Verbindungsverlust.
        currentCoroutineContext().ensureActive()
        if (measured.lost) return ObdTrial(meb, results, measured)
        log.note("ATRV", adapter.info("ATRV"))
    }
    if (extended && meb) {
        log.stage = ObdStage.EXTRA
        for (signal in MebSignal.entries) {
            currentCoroutineContext().ensureActive()
            val found = try {
                signal.matches(adapter.probe(signal))
            } catch (e: IllegalStateException) {
                if (e is CancellationException) throw e
                false
            }
            log.probe(signal, found)
        }
    }
    return ObdTrial(meb, results, measured)
}
