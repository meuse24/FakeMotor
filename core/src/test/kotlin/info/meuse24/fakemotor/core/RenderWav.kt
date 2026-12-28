package info.meuse24.fakemotor.core

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val RATE = 48_000

/** Rendert [seconds] Sekunden; [at] liefert die Bedienwerte zum jeweiligen Zeitpunkt. */
internal fun renderScript(seconds: Float, at: (Float) -> EngineControls): FloatArray {
    val runner = EngineRunner(RATE)
    val block = FloatArray(240)
    val out = FloatArray((seconds * RATE).toInt() / 240 * 240)
    for (start in out.indices step 240) {
        runner.controls = at(start / RATE.toFloat())
        runner.render(block, 240)
        block.copyInto(out, start)
    }
    return out
}

private fun writeWav(file: File, samples: FloatArray) {
    val data = ByteBuffer.allocate(44 + samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
    data.put("RIFF".toByteArray()).putInt(36 + samples.size * 2).put("WAVEfmt ".toByteArray())
    data.putInt(16).putShort(1).putShort(1).putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16)
    data.put("data".toByteArray()).putInt(samples.size * 2)
    samples.forEach { data.putShort((it.coerceIn(-1f, 1f) * 32767).toInt().toShort()) }
    file.writeBytes(data.array())
}

fun main(args: Array<String>) {
    EngineProfile.all.parallelStream().forEach { renderSamples(File(args[0], it.id).apply { mkdirs() }, it) }
}

private fun renderSamples(dir: File, profile: EngineProfile) {
    val on = EngineControls(profile, ignitionOn = true, volume = 1f)
    writeWav(File(dir, "1-leerlauf.wav"), renderScript(6f) { on })
    writeWav(File(dir, "2-gasstoesse.wav"), renderScript(10f) { t ->
        val pedal = when (t) {
            in 2f..2.3f -> 0.5f
            in 3.5f..3.9f -> 0.7f
            in 5.5f..8f -> 1f
            else -> 0f
        }
        on.copy(ignitionOn = t < 9f, settings = DriveSettings(manualShift = true), pedal = pedal)
    })
    writeWav(File(dir, "3-volllast-und-schub.wav"), renderScript(14f) { t ->
        val rpm = profile.redlineRpm / 6200f *
            if (t < 8f) 1000f + (t - 1f) * 740f else 6200f - (t - 8f) * 900f
        on.copy(mode = DriveMode.MANUAL, manualRpm = rpm, manualLoad = if (t < 8f) 1f else 0f)
    })
    // Vollgas, danach Bremsen; von Hand wird im festen Takt geschaltet.
    val pull = on.copy(pedal = 1f)
    writeWav(File(dir, "5-schalten-automatik.wav"), renderScript(16f) { t ->
        if (t < 11f) pull else pull.copy(pedal = 0f, brake = 0.35f)
    })
    writeWav(File(dir, "6-schalten-von-hand.wav"), renderScript(16f) { t ->
        val shifts = listOf(1f, 3f, 4.5f, 6.5f, 8.5f).count { t > it } - listOf(11.5f, 12.5f, 13.5f).count { t > it }
        val manual = pull.copy(settings = DriveSettings(manualShift = true), shiftRequests = shifts)
        if (t < 11f) manual else manual.copy(pedal = 0f, brake = 0.35f)
    })
    // Kalt gestartet, in der Mitte ein Gasstoß; zum Vergleich mit 1-leerlauf
    writeWav(File(dir, "7-kaltstart.wav"), renderScript(12f) { t ->
        on.copy(settings = DriveSettings(manualShift = true), pedal = if (t in 7f..7.4f) 0.5f else 0f, coldness = 0.8f)
    })
    // Zuerst eine Vollbremsung, danach zum Vergleich sanft
    writeWav(File(dir, "8-bremsen.wav"), renderScript(22f) { t ->
        val gas = t in 1f..6f || t in 11f..16f
        on.copy(pedal = if (gas) 1f else 0f, brake = if (t in 6.3f..10.5f) 1f else if (t > 16.3f) 0.45f else 0f)
    })
    for (scenario in Scenario.entries) {
        val name = "4-fahrt-${scenario.name.lowercase()}.wav"
        writeWav(File(dir, name), renderScript(scenario.seconds) { on.copy(scenario = scenario) })
    }
    println("Hörproben: $dir")
}
