package info.meuse24.fakemotor.core

/** A parked test never proves the mapping under load. Only accept repeatable idle readings. */
fun ObdResult.plausibleAtRest(): Boolean {
    val raw = value ?: return false
    return when {
        request.sensor == ObdSensor.SPEED -> raw == 0f
        request.absolutePedal -> raw in 0f..76.5f // Allow an offset of up to 30 %.
        else -> raw in 0f..12.75f
    }
}

data class ObdTrial(val meb: Boolean, val results: List<ObdResult>, val benchmark: ObdBenchmark?) {
    val accepted: List<ObdRequest> = if (benchmark == null || benchmark.lost ||
        benchmark.livePeriodMillis !in 0f..900f) emptyList() else Obd.select(meb, results.filter { result ->
        val timing = benchmark.timings.singleOrNull { it.request == result.request } ?: return@filter false
        val low = timing.lowest ?: return@filter false
        val high = timing.highest ?: return@filter false
        result.plausibleAtRest() && timing.valid >= 3 && timing.valid >= timing.count * 0.9f &&
            result.copy(value = low).plausibleAtRest() && result.copy(value = high).plausibleAtRest() &&
            maxOf(high, result.value!!) - minOf(low, result.value) <= 5f
    }.map { it.request })

    val zero = results.firstOrNull { it.request in accepted && it.request.absolutePedal }?.value ?: 0f

    /** Do not mix profiles. A complete pair wins, then the shorter measured cycle. */
    fun betterThan(other: ObdTrial): Boolean = accepted.size > other.accepted.size ||
        (accepted.isNotEmpty() && accepted.size == other.accepted.size &&
            benchmark!!.livePeriodMillis < other.benchmark!!.livePeriodMillis)
}
