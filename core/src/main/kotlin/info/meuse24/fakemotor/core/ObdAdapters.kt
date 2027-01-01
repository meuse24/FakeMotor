package info.meuse24.fakemotor.core

/** Classic and GATT can share an address, but have different timings. */
fun adapterKey(address: String, ble: Boolean) = (if (ble) "LE/" else "SPP/") + address

data class AdapterScore(val key: String, val meb: Boolean, val signals: Int, val periodMs: Int?)

data class AdapterChoice(val address: String, val ble: Boolean, val name: String) {
    val key = adapterKey(address, ble)
    val vlink = name.equals("Android-Vlink", true) || name.equals("IOS-Vlink", true)
    val known = vlink || obdNames.containsMatchIn(name)

    private companion object {
        val obdNames = Regex("OBD|ELM[- ]?327|VGATE|VLINK|ICAR PRO|VEEPEAK|LELINK|KONNWEI", RegexOption.IGNORE_CASE)
    }
}

data class AdapterList(val primary: List<AdapterChoice>, val others: List<AdapterChoice>, val fastest: String?)

fun rankAdapters(devices: List<AdapterChoice>, history: List<AdapterScore>, current: String): AdapterList {
    val scores = history.associateBy { it.key }
    val (primary, others) = devices.distinctBy { it.key }.partition {
        it.known || it.key == current || it.key in scores
    }
    // Compare measured cycles only with both signals and the same vehicle profile.
    val measured = primary.mapNotNull { scores[it.key] }.filter { it.signals == 2 && it.periodMs != null }
    val profile = scores[current]?.meb ?: measured.firstOrNull()?.meb
    val comparable = measured.filter { it.meb == profile }
    val fastest = if (comparable.size >= 2 && comparable.map { it.periodMs }.distinct().size > 1)
        comparable.minBy { it.periodMs!! }.key else null
    val order = compareByDescending<AdapterChoice> { it.key == current }
        .thenByDescending { it.ble }
        .thenByDescending { it.key in scores }
        .thenByDescending { it.vlink }
        .thenBy { it.name.lowercase() }.thenBy { it.address }
    return AdapterList(primary.sortedWith(order), others.sortedWith(order), fastest)
}
