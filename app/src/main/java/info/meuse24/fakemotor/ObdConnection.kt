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
import info.meuse24.fakemotor.core.ObdAdapter
import info.meuse24.fakemotor.core.ObdBenchmark
import info.meuse24.fakemotor.core.ObdRequest
import info.meuse24.fakemotor.core.ObdSession
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.compose.runtime.setValue
import info.meuse24.fakemotor.core.Obd
import info.meuse24.fakemotor.core.ObdReading
import info.meuse24.fakemotor.core.SensorInbox
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.*

data class ObdConfig(
    val address: String = "",
    val elroq: Boolean = false,
    val enabled: Boolean = false,
    val selected: List<ObdRequest> = emptyList(),
    val pedalZero: Float = 0f,
)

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

class ObdConnection(private val context: Context, private val inbox: SensorInbox, private val scope: CoroutineScope) {
    private var current: ObdConfig? = null
    private var job: Job? = null
    private val socketLock = Mutex()
    var status by mutableIntStateOf(R.string.obd_idle)
        private set

    fun update(next: ObdConfig?) {
        if (next == current) return
        current = next
        job?.cancel()
        inbox.obd = ObdReading()
        status = R.string.obd_idle
        if (next == null) return
        job = scope.launch {
            while (isActive) {
                status = R.string.obd_connecting
                try {
                    withAdapter(next) { query ->
                        val session = ObdSession(next.elroq, next.selected, next.pedalZero)
                        while (isActive) {
                            val reading = session.poll(SystemClock::elapsedRealtimeNanos, query)
                            val now = SystemClock.elapsedRealtimeNanos()
                            val valid = reading.hasSpeed(now) || reading.hasPedal(now)
                            withContext(Dispatchers.Main) {
                                inbox.obd = reading
                                status = if (valid) R.string.obd_active else R.string.obd_no_data
                            }
                            delay(75)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    ensureActive()
                    status = if (context.canConnectObd()) R.string.obd_failed else R.string.obd_permission
                }
                inbox.obd = ObdReading()
                delay(8000)
            }
        }
    }

    data class Result(val request: ObdRequest, val value: Float?, val millis: Long, val raw: String)

    suspend fun test(config: ObdConfig, report: (Result) -> Unit, benchmark: (ObdBenchmark) -> Unit) {
        withAdapter(config) { query ->
            val working = mutableListOf<ObdRequest>()
            for (request in Obd.candidates(config.elroq)) {
                val start = SystemClock.elapsedRealtime()
                var raw = ""
                var value: Float? = null
                for (attempt in 1..3) {
                    raw = try {
                        query(request)
                    } catch (e: IllegalStateException) {
                        if (e is CancellationException) throw e
                        "ELM: ${e.message}"
                    }
                    value = request.decode(raw)
                    if (value != null) break
                    delay(100)
                }
                if (value != null) working.add(request)
                val result = Result(request, value, SystemClock.elapsedRealtime() - start, raw.trim().take(128))
                withContext(Dispatchers.Main) { report(result) }
            }
            val selected = Obd.select(config.elroq, working)
            if (selected.isNotEmpty()) {
                val measured = ObdBenchmark.run(selected, 10_000_000_000L, SystemClock::elapsedRealtimeNanos, query)
                // Nach einem Abbruch schließt der Wächter den Socket. Das ist kein Verbindungsverlust.
                currentCoroutineContext().ensureActive()
                withContext(Dispatchers.Main) { benchmark(measured) }
            }
        }
    }

    private suspend fun withAdapter(config: ObdConfig, run: suspend ((ObdRequest) -> String) -> Unit) {
        socketLock.withLock {
            withContext(Dispatchers.IO) { connect(config, run) }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun connect(config: ObdConfig, run: suspend ((ObdRequest) -> String) -> Unit) = coroutineScope {
        check(context.canConnectObd())
        val adapter = checkNotNull(context.getSystemService(BluetoothManager::class.java)?.adapter)
        check(adapter.isEnabled)
        val device = adapter.bondedDevices.first { it.address == config.address }
        val spp = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")
        val socket = device.createRfcommSocketToServiceRecord(spp)
        // connect/read blockieren auch nach Coroutine-Abbruch. close() weckt beide auf.
        val deadline = AtomicLong(SystemClock.elapsedRealtime() + 15000)
        val guard = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                while (SystemClock.elapsedRealtime() < deadline.get()) delay(250)
            } finally {
                runCatching { socket.close() }
            }
        }
        try {
            socket.connect()
            var searching = !config.elroq
            val adapterCommands = ObdAdapter { command ->
                ensureActive()
                val search = searching && command.startsWith("01")
                if (search) searching = false
                deadline.set(SystemClock.elapsedRealtime() + if (search) 30000 else 10000)
                socket.command(command).also { deadline.set(Long.MAX_VALUE) }
            }
            adapterCommands.initialize()
            run(adapterCommands::read)
        } finally {
            guard.cancel()
        }
    }

    private fun BluetoothSocket.command(command: String): String {
        outputStream.write((command + "\r").toByteArray(Charsets.US_ASCII))
        val response = StringBuilder()
        while (response.length < 1024) {
            val byte = inputStream.read()
            if (byte < 0) throw IOException("EOF")
            if (byte == '>'.code) return response.toString()
            response.append(byte.toChar())
        }
        throw IOException("ELM327")
    }
}
