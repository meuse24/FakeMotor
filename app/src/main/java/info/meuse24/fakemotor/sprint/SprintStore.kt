package info.meuse24.fakemotor.sprint

import android.content.Context
import androidx.core.content.edit
import info.meuse24.fakemotor.core.EngineProfile
import info.meuse24.fakemotor.core.SprintKey
import info.meuse24.fakemotor.core.Workshop
import info.meuse24.fakemotor.core.SpeedUnit

data class SprintEntry(val ticks: Int, val date: Long, val reaction: Int? = null)

/**
 * Speichert Bestzeiten und Ranglisten der Sprint Challenge.
 *
 * @param filePrefix trennt Tests von den echten Zeiten
 */
class SprintStore(context: Context, filePrefix: String = "") {
    private val sprints = context.getSharedPreferences(filePrefix + "sprints", Context.MODE_PRIVATE)

    fun best(key: SprintKey): IntArray? {
        val raw = sprints.getString(key.storageKey, null) ?: return null
        val times = raw.split(',').map { it.toIntOrNull() ?: return null }
        return times.takeIf { it.size == key.target + 1 && it.first() == 0 && it.last() > 0 }?.toIntArray()
    }

    fun history(key: SprintKey): List<SprintEntry> {
        val raw = sprints.getString("top-${key.storageKey}", null)
        // Vor Einführung der Historie wurde kein Datum gespeichert.
        if (raw == null) return best(key)?.let { listOf(SprintEntry(it.last(), 0)) }.orEmpty()
        return raw.lines().mapNotNull { line ->
            val fields = line.split(',')
            if (fields.size != 3) return@mapNotNull null
            SprintEntry(fields[0].toIntOrNull() ?: return@mapNotNull null,
                fields[1].toLongOrNull() ?: return@mapNotNull null, fields[2].toIntOrNull())
        }
    }

    fun save(key: SprintKey, times: IntArray, reaction: Int? = null) {
        val old = best(key)
        val top = (history(key) + SprintEntry(times.last(), System.currentTimeMillis(), reaction))
            .sortedBy { it.ticks }.take(10)
        sprints.edit {
            if (old == null || times.last() < old.last()) {
                putString(key.storageKey, times.joinToString(","))
            }
            putString("top-${key.storageKey}", top.joinToString("\n") {
                "${it.ticks},${it.date},${it.reaction ?: ""}"
            })
        }
    }

    fun rankings(): Map<SprintKey, Int> = buildMap {
        for (record in records()) {
            if (record.id == record.key.storageKey) put(record.key, record.ticks)
        }
    }

    /** Nur zur Ansicht. Die frühere Einzelabstimmung lässt sich nicht mehr nachfahren. */
    fun archived() = records().filter { it.id.startsWith("v1-") && "-w" in it.id }.sortedBy { it.ticks }

    data class Record(val id: String, val key: SprintKey, val ticks: Int)

    private fun records(): List<Record> = buildList {
        for ((id, raw) in sprints.all) {
            if (raw !is String || !(id.startsWith("v1-") || id.startsWith("v2-"))) continue
            val body = id.substringAfter('-')
            val profile = EngineProfile.all.firstOrNull { body.startsWith("${it.id}-") } ?: continue
            val parts = body.removePrefix("${profile.id}-").split('-')
            val ps = parts.first().toFloatOrNull() ?: continue
            val target = parts.getOrNull(1)?.toIntOrNull() ?: continue
            val unit = if ("mph" in parts) SpeedUnit.MPH else SpeedUnit.KMH
            val stage = Workshop.entries.firstOrNull { "stage${it.level}" in parts } ?: Workshop.Stock
            val key = SprintKey(profile, ps, target, id.endsWith("-lights"), unit, stage)
            add(Record(id, key, raw.substringAfterLast(',').toIntOrNull() ?: continue))
        }
    }
}
