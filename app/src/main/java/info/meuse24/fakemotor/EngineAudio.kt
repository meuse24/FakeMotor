package info.meuse24.fakemotor

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.annotation.StringRes
import info.meuse24.fakemotor.core.DriveReadout
import info.meuse24.fakemotor.core.EngineControls
import info.meuse24.fakemotor.core.EngineRunner
import info.meuse24.fakemotor.core.SensorSource
import kotlin.concurrent.thread

enum class OutputChoice(@param:StringRes val label: Int, val deviceTypes: Set<Int>) {
    SPEAKER(R.string.output_speaker, setOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)),
    BLUETOOTH(
        R.string.output_bluetooth,
        buildSet {
            add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(AudioDeviceInfo.TYPE_BLE_HEADSET)
                add(AudioDeviceInfo.TYPE_BLE_SPEAKER)
            }
        },
    ),
    WIRED(
        R.string.output_wired,
        setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE,
        ),
    ),
}

data class AudioStatus(
    val playing: Boolean = false,
    val rpm: Float = 0f,
    val load: Float = 0f,
    val drive: DriveReadout? = null,
    val sampleRate: Int = 0,
    val bufferMillis: Int = 0,
    val underruns: Int = 0,
    val routedType: Int? = null,
    val error: String? = null,
) {
    fun isRoutedTo(choice: OutputChoice) = routedType in choice.deviceTypes
}

/** Spielt den Motorklang in einem eigenen Thread, solange der Motor läuft. */
class EngineAudio(private val context: Context, phone: SensorSource) {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val sampleRate =
        audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 48_000
    private val burst =
        audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull()
            ?.coerceIn(64, 2048) ?: 256

    private val interruptions = Interruptions(audioManager)
    private val runner = EngineRunner(sampleRate, phone, SystemClock::elapsedRealtimeNanos)

    private val lock = Any()
    private var playing = false // geschützt durch lock

    @Volatile private var output: OutputChoice? = OutputChoice.SPEAKER
    @Volatile private var trackStatus = AudioStatus()

    /** Nach einem Fehler rechnet niemand weiter, dann gelten Drehzahl und Tempo als null. */
    val status: AudioStatus
        get() = trackStatus.let { if (it.error != null) it else it.copy(rpm = runner.rpm, load = runner.load, drive = runner.drive) }

    /** @param output null überlässt Android die Wahl, bei Android Auto ist das die Autoanlage */
    fun update(controls: EngineControls, output: OutputChoice?) {
        this.output = output
        synchronized(lock) {
            runner.controls = controls
            if ((controls.ignitionOn || runner.previewPending) && !playing) {
                playing = true
                trackStatus = AudioStatus() // Ein alter Fehler würde den neuen Start gleich wieder abbrechen.
                thread(name = "engine-audio") { play() }
            }
        }
    }

    fun celebrate(record: IntArray) = runner.celebrate(record)

    private fun play() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        try {
            val track = createTrack()
            try {
                stream(track)
            } finally {
                track.release()
            }
        } catch (e: Exception) {
            Log.e("EngineAudio", "Audio-Ausgabe fehlgeschlagen", e)
            synchronized(lock) {
                playing = false
                trackStatus = AudioStatus(error = context.getString(R.string.audio_failed, e.message))
            }
        }
    }

    private fun createTrack(): AudioTrack {
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val minBytes = AudioTrack.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT,
        )
        check(minBytes > 0) { context.getString(R.string.audio_format) }
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(format)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .setBufferSizeInBytes(maxOf(minBytes, burst * 8 * Float.SIZE_BYTES))
            .build()
            .also { check(it.state == AudioTrack.STATE_INITIALIZED) { context.getString(R.string.audio_not_ready) } }
    }

    private fun stream(track: AudioTrack) {
        val block = FloatArray(burst)
        // Vor dem ersten Ton routen. Bei Android Auto entscheidet Android über die Ausgabe.
        var applied = output
        if (applied != null) track.setPreferredDevice(audioManager.findOutput(applied))
        val initialFrames = burst * 4
        var bufferFrames = track.setBufferSizeInFrames(initialFrames).takeIf { it > 0 }
            ?: track.bufferSizeInFrames
        var underruns = 0
        val statusInterval = sampleRate / burst / 4
        var blocksUntilStatus = statusInterval
        runner.ducking = interruptions.level()
        startPrimed(track, block, minOf(initialFrames, bufferFrames))
        publish(track, bufferFrames, underruns, playing = true)

        while (true) {
            val wanted = output
            if (wanted != applied) {
                track.setPreferredDevice(wanted?.let(audioManager::findOutput))
                applied = wanted
            }
            runner.render(block, block.size)
            writeFully(track, block, 0, block.size)

            val total = track.underrunCount
            if (total > underruns) {
                underruns = total
                val resized = track.setBufferSizeInFrames(bufferFrames + burst)
                if (resized > 0) bufferFrames = resized
            }
            if (blocksUntilStatus-- <= 0) {
                blocksUntilStatus = statusInterval
                runner.ducking = interruptions.level()
                publish(track, bufferFrames, underruns, playing = true)
            }
            if (runner.isSilent) {
                val finished = synchronized(lock) {
                    // Wurde inzwischen neu gestartet, läuft dieser Thread einfach weiter.
                    if (runner.controls.ignitionOn || runner.previewPending) false else {
                        playing = false
                        publish(track, bufferFrames, underruns, playing = false)
                        true
                    }
                }
                if (finished) return
            }
        }
    }

    /** Mit echtem Motorsignal vorfüllen. Vor play() darf ein voller Puffer den Thread nie blockieren. */
    private fun startPrimed(track: AudioTrack, block: FloatArray, frames: Int) {
        var remaining = frames
        while (remaining > 0) {
            val count = minOf(remaining, block.size)
            runner.render(block, count)
            val written = track.write(block, 0, count, AudioTrack.WRITE_NON_BLOCKING)
            check(written >= 0) { context.getString(R.string.audio_write_error, written) }
            if (written < count) {
                // Manche Ausgaben nehmen vor dem Start weniger Daten an als angekündigt.
                track.play()
                writeFully(track, block, written, count)
                return
            }
            remaining -= count
        }
        track.play()
    }

    private fun writeFully(track: AudioTrack, block: FloatArray, start: Int, end: Int) {
        var offset = start
        while (offset < end) {
            val written = track.write(block, offset, end - offset, AudioTrack.WRITE_BLOCKING)
            check(written > 0) { context.getString(R.string.audio_write_error, written) }
            offset += written
        }
    }

    private fun publish(track: AudioTrack, bufferFrames: Int, underruns: Int, playing: Boolean) {
        trackStatus = AudioStatus(
            playing = playing,
            sampleRate = sampleRate,
            bufferMillis = bufferFrames * 1000 / sampleRate,
            underruns = underruns,
            routedType = track.routedDevice?.type,
        )
    }
}

internal fun AudioManager.findOutput(choice: OutputChoice): AudioDeviceInfo? =
    getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.type in choice.deviceTypes }
