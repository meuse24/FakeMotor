package info.meuse24.fakemotor

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import info.meuse24.fakemotor.core.ObdSensor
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

data class ObdConfig(val address: String = "", val elroq: Boolean = false, val enabled: Boolean = false)

fun Context.canConnectObd() = Build.VERSION.SDK_INT < 31 ||
    checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

/** Nur bereits gekoppelte Geräte. Die Auswahl erfolgt ausdrücklich im Setup. */
@SuppressLint("MissingPermission")
fun Context.obdDevices(): List<Pair<String, String>> = try {
    if (!canConnectObd()) emptyList() else getSystemService(BluetoothManager::class.java)
        ?.adapter?.bondedDevices.orEmpty().map { it.address to (it.name ?: it.address) }.sortedBy { it.second }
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
                        val session = ObdSession(next.elroq)
                        var misses = 0
                        while (isActive) {
                            val reading = session.poll(SystemClock::elapsedRealtimeNanos, query)
                            val now = SystemClock.elapsedRealtimeNanos()
                            val valid = reading.hasSpeed(now) || reading.hasLoad(now)
                            withContext(Dispatchers.Main) {
                                inbox.obd = reading
                                status = if (valid) R.string.obd_active else R.string.obd_no_data
                            }
                            if (valid) misses = 0 else if (++misses >= 4) break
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

    data class Result(val sensor: ObdSensor, val value: Int?, val millis: Long, val raw: String)

    suspend fun test(config: ObdConfig, report: (Result) -> Unit) {
        withAdapter(config) { query ->
            for (sensor in ObdSensor.entries) {
                val start = SystemClock.elapsedRealtime()
                val raw = query(sensor.command(config.elroq))
                val elapsed = SystemClock.elapsedRealtime() - start
                val result = Result(sensor, sensor.decode(raw, config.elroq), elapsed, raw.trim().take(128))
                withContext(Dispatchers.Main) { report(result) }
            }
        }
    }

    private suspend fun withAdapter(config: ObdConfig, run: suspend ((String) -> String) -> Unit) {
        socketLock.withLock {
            withContext(Dispatchers.IO) { connect(config, run) }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun connect(config: ObdConfig, run: suspend ((String) -> String) -> Unit) = coroutineScope {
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
            fun query(command: String): String {
                ensureActive()
                deadline.set(SystemClock.elapsedRealtime() + 10000)
                return socket.command(command)
            }
            Obd.initialize(config.elroq, ::query)
            run(::query)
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
