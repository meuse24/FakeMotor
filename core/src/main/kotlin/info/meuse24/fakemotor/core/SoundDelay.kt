package info.meuse24.fakemotor.core

/** Verzögert den Ton, um etwa Bluetooth nachzustellen. Änderungen gleiten, statt zu knacken. */
internal class SoundDelay(private val sampleRate: Int) {
    private val ring = FloatArray((MAX_SECONDS * sampleRate).toInt() + 2)
    private var position = 0
    private var delay = 0f // in Samples

    fun process(buffer: FloatArray, offset: Int, frames: Int, seconds: Float) {
        val target = (seconds.coerceIn(0f, MAX_SECONDS) * sampleRate).toInt().toFloat()
        for (i in offset until offset + frames) {
            ring[position] = buffer[i]
            if (delay != target) delay = approach(delay, target, 0.25f)
            val whole = delay.toInt()
            val share = delay - whole
            var newer = position - whole
            if (newer < 0) newer += ring.size
            val older = if (newer == 0) ring.size - 1 else newer - 1
            buffer[i] = if (share == 0f) ring[newer] else ring[newer] * (1f - share) + ring[older] * share
            position = if (position == ring.size - 1) 0 else position + 1
        }
    }

    companion object {
        const val MAX_SECONDS = 0.5f
    }
}
