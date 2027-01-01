package info.meuse24.fakemotor.core

import org.junit.Assert.*
import org.junit.Test

class ObdAdaptersTest {
    private val classic = AdapterChoice("01", false, "Android-Vlink")
    private val ble = AdapterChoice("02", true, "IOS-Vlink")
    private val unknown = AdapterChoice("03", true, "")
    private val devices = listOf(unknown, ble, classic)

    @Test fun vlinkIsListedAheadOfUnknownWithoutOverridingSavedSelection() {
        val choices = rankAdapters(devices, emptyList(), ble.key)
        assertEquals(listOf(ble, classic), choices.primary)
        assertNull(choices.fastest)
        assertEquals(ble, rankAdapters(devices, emptyList(), "").primary.first())
        assertEquals(classic, rankAdapters(devices, emptyList(), classic.key).primary.first())
        assertEquals(listOf(unknown), choices.others)
        assertNotEquals(classic.key, classic.copy(ble = true).key)
    }

    @Test fun savedOrProvenUnnamedDeviceIsNeverHidden() {
        assertTrue(unknown in rankAdapters(devices, emptyList(), unknown.key).primary)
        val tested = AdapterScore(unknown.key, true, 1, 100)
        assertTrue(unknown in rankAdapters(devices, listOf(tested), ble.key).primary)
    }

    @Test fun comparableMeasurementsOverrideDefault() {
        val first = AdapterScore(ble.key, true, 2, 214)
        val second = AdapterScore(classic.key, true, 2, 420)
        fun best(score: AdapterScore) = rankAdapters(devices, listOf(score, second), classic.key).fastest
        assertEquals(ble.key, best(first))
        assertNull(best(first.copy(signals = 1)))
        assertNull(best(first.copy(meb = false)))
        assertNull(best(first.copy(periodMs = null)))
        assertNull(best(first.copy(periodMs = 420)))
        assertEquals(classic.key, best(first.copy(periodMs = 500)))
    }
}
