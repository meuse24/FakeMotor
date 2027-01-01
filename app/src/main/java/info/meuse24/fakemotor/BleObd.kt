package info.meuse24.fakemotor

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.BluetoothGattCharacteristic as Char
import android.content.Context
import android.os.Build
import info.meuse24.fakemotor.core.BleReply
import info.meuse24.fakemotor.core.ObdLog
import info.meuse24.fakemotor.core.findBlePort
import java.io.Closeable
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** One GATT client per connection. Only the OBD IO worker waits, never an Android callback. */
@SuppressLint("MissingPermission")
@Suppress("DEPRECATION")
internal class BleObd : BluetoothGattCallback(), Closeable {
    private sealed interface Event {
        object Connected : Event
        object Discovered : Event
        object Subscribed : Event
        object Written : Event
        class Bytes(val data: ByteArray) : Event
        class Failed(val reason: String) : Event
    }

    private val events = ArrayBlockingQueue<Event>(128)
    private val closed = AtomicBoolean()
    @Volatile private var client: BluetoothGatt? = null
    @Volatile private var input: Char? = null
    private lateinit var output: Char

    private fun emit(event: Event) {
        if (!closed.get() && !events.offer(event)) {
            events.clear()
            events.offer(Event.Failed("BLE buffer full"))
        }
    }

    private fun complete(status: Int, event: Event) =
        emit(if (status == BluetoothGatt.GATT_SUCCESS) event else Event.Failed("GATT status $status"))

    override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
        if (newState == BluetoothProfile.STATE_CONNECTED) complete(status, Event.Connected)
        else if (status != 0 || newState == BluetoothProfile.STATE_DISCONNECTED) emit(Event.Failed("BLE disconnected ($status)"))
    }

    override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) = complete(status, Event.Discovered)
    override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) =
        complete(status, Event.Subscribed)
    override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: Char, status: Int) =
        complete(status, Event.Written)

    @Deprecated("Android before API 33")
    override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: Char) {
        if (Build.VERSION.SDK_INT < 33 && characteristic === input) {
            characteristic.value?.let { emit(Event.Bytes(it.copyOf())) }
        }
    }

    override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: Char, value: ByteArray) {
        if (characteristic === input) emit(Event.Bytes(value.copyOf()))
    }

    private fun next(): Event {
        if (closed.get()) throw IOException("BLE closed")
        val event = events.poll(31, TimeUnit.SECONDS) ?: throw IOException("BLE timeout")
        if (event is Event.Failed) throw IOException(event.reason)
        return event
    }

    private fun await(expected: Event) {
        var event = next()
        while (event is Event.Bytes) event = next() // Unsolicited banner while subscribing.
        if (event !== expected) throw IOException("Unexpected GATT callback")
    }

    fun connect(context: Context, device: BluetoothDevice, log: ObdLog?) {
        val gatt = device.connectGatt(context, false, this, BluetoothDevice.TRANSPORT_LE)
            ?: throw IOException("BLE unavailable")
        client = gatt
        if (closed.get()) {
            gatt.close()
            throw IOException("BLE closed")
        }
        await(Event.Connected)
        if (!gatt.discoverServices()) throw IOException("BLE discovery failed")
        await(Event.Discovered)
        val cccd = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        fun channel(s: UUID, id: UUID) = gatt.getService(s)?.getCharacteristic(id)
        fun Char.has(mask: Int) = properties and mask != 0
        val port = findBlePort(
            { s, id -> channel(s, id)?.run { has(Char.PROPERTY_NOTIFY or Char.PROPERTY_INDICATE) &&
                getDescriptor(cccd) != null } == true },
            { s, id -> channel(s, id)?.has(Char.PROPERTY_WRITE or Char.PROPERTY_WRITE_NO_RESPONSE) == true },
        ) ?: run {
            log?.note("GATT", gatt.services.take(16).joinToString { it.uuid.toString() })
            throw IOException("Unsupported BLE serial service")
        }
        val rx = checkNotNull(channel(port.service, port.receive))
        input = rx
        output = checkNotNull(channel(port.service, port.transmit))
        log?.note("GATT", "${port.service} RX=${port.receive} TX=${port.transmit}")
        if (!gatt.setCharacteristicNotification(rx, true)) throw IOException("BLE notifications unavailable")
        val descriptor = checkNotNull(rx.getDescriptor(cccd))
        val value = if (rx.has(Char.PROPERTY_NOTIFY)) BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        val started = if (Build.VERSION.SDK_INT >= 33) gatt.writeDescriptor(descriptor, value) == BluetoothStatusCodes.SUCCESS
        else descriptor.setValue(value) && gatt.writeDescriptor(descriptor)
        if (!started) throw IOException("BLE subscription failed")
        await(Event.Subscribed)
    }

    fun command(command: String): String {
        val gatt = client ?: throw IOException("BLE closed")
        val data = (command + "\r").toByteArray(Charsets.US_ASCII)
        // Every fixed ELM command fits the minimum ATT payload. No MTU negotiation required.
        require(data.size <= 20)
        val type = if (output.properties and Char.PROPERTY_WRITE != 0) Char.WRITE_TYPE_DEFAULT
            else Char.WRITE_TYPE_NO_RESPONSE
        val sent = if (Build.VERSION.SDK_INT >= 33) gatt.writeCharacteristic(output, data, type) == BluetoothStatusCodes.SUCCESS
        else {
            output.writeType = type
            output.setValue(data) && gatt.writeCharacteristic(output)
        }
        if (!sent) throw IOException("BLE write failed")
        val reply = BleReply()
        while (true) {
            when (val event = next()) {
                Event.Written -> reply.written()
                is Event.Bytes -> reply.receive(event.data)
                else -> throw IOException("Unexpected BLE event")
            }
            reply.result()?.let { return it }
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        events.clear()
        events.offer(Event.Failed("BLE closed"))
        client?.let {
            runCatching { it.disconnect() }
            runCatching { it.close() }
        }
    }
}
