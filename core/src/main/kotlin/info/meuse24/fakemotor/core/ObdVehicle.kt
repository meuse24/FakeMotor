package info.meuse24.fakemotor.core

import java.util.concurrent.CancellationException

// Never retain the full VIN, even in a data class or the command trace.
data class VehicleType(val manufacturerCode: String, val typeCode: String?, val year: Int?, val likelyElroq: Boolean) {
    // Type codes can be shared by related models. Never use these hints to select signals.
    val likelyModel: String? get() = when {
        likelyElroq -> "Škoda Elroq"
        manufacturerCode == "TMB" && typeCode == "NY" -> "Škoda Enyaq / Elroq"
        manufacturerCode == "WVW" && typeCode == "E1" -> "VW ID.3"
        manufacturerCode == "WVG" && typeCode == "E2" -> "VW ID.4 / ID.5"
        manufacturerCode == "VSS" && typeCode == "K1" -> "CUPRA Born"
        manufacturerCode == "WAU" && typeCode == "FZ" -> "Audi Q4 e-tron"
        else -> null
    }
}
data class ObdVehicle(val type: VehicleType?, val system: String?, val part: String?, val software: String?)

internal enum class Identification(val command: String, val prefix: String) {
    STANDARD("0902", "490201"), MEB("22F802", "62F802"), VIN("22F190", "62F190"),
    SYSTEM("22F197", "62F197"), PART("22F187", "62F187"), SOFTWARE("22F189", "62F189");

    fun decode(raw: String): String? {
        val lines = raw.lineSequence().map { it.replace(" ", "").uppercase() }.toList()
        val data = (lines.isoPayload() ?: lines.firstOrNull { it.startsWith(prefix) }) ?: return null
        if (!data.startsWith(prefix) || !data.isHex()) return null
        var bytes = data.drop(prefix.length)
        if (this == MEB && bytes.length == 36 && bytes.startsWith("01")) bytes = bytes.drop(2)
        return bytes.chunked(2).map { it.toInt(16).toChar() }.joinToString("")
            .trim(' ', '\u0000', '\u00ff').takeIf { it.length in 1..48 && it.all { ch -> ch in ' '..'~' } }
    }
}

private val vinPattern = Regex("[A-HJ-NPR-Z0-9]{17}")

internal fun vehicleType(vin: String): VehicleType? {
    if (!vinPattern.matches(vin) || vin.takeLast(4).any { !it.isDigit() }) return null
    val wmi = vin.take(3)
    if (wmi !in setOf("TMB", "WVW", "WVG", "WAU", "WA1", "VSS", "1V2")) return VehicleType(wmi, null, null, false)
    val type = vin.substring(6, 8)
    val year = "ABCDEFGHJKLMNPRSTVWXY123456789".indexOf(vin[9]).takeIf { it >= 0 }?.plus(2010)
    return VehicleType(wmi, type, year, wmi == "TMB" && type == "NY" && vin[3] == 'N' && year != null && year >= 2025)
}

fun ObdAdapter.identify(elroq: Boolean): ObdVehicle {
    fun read(id: Identification): String? = try {
        id.decode(identificationReply(id))
    } catch (e: IllegalStateException) {
        if (e is CancellationException) throw e
        null
    }
    if (!elroq) return ObdVehicle(read(Identification.STANDARD)?.let(::vehicleType), null, null, null)
    val type = read(Identification.MEB)?.let(::vehicleType) ?: read(Identification.VIN)?.let(::vehicleType)
    fun detail(id: Identification) = read(id)?.takeUnless { vinPattern.containsMatchIn(it.uppercase()) }
    return ObdVehicle(type, detail(Identification.SYSTEM), detail(Identification.PART), detail(Identification.SOFTWARE))
}
