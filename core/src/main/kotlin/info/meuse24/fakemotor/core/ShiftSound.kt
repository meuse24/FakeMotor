package info.meuse24.fakemotor.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Klang der Gangwechsel eines Motorprofils. Alle Stärken: 0 = aus.
 *
 * @param clickHz Mitten der breiten Bänder, in denen Metall auf Metall schlägt; ohne hörbare Tonhöhe
 * @param clickSeconds Ausklingzeit eines Kontakts; kurz klingt trocken
 * @param thudHz dumpfer Schlag des Gehäuses
 * @param clack Klacken beim Schalten von Hand
 * @param automaticClunk mechanischer Schlag, wenn die Automatik schaltet
 * @param ignitionCut Tiefe der Zündunterbrechung beim automatischen Hochschalten, höchstens 1
 * @param bang Knall, wenn die Zündung wieder einsetzt
 * @param blowOff Abblasen des Turboladers beim Hochschalten
 * @param release Stärke des ersten Schlags beim Schalten von Hand (Gang heraus) gegenüber dem zweiten
 * @param engageAt Zeitpunkt des zweiten Schlags als Anteil der Schaltdauer
 * @param toneHz nimmt dem Klacken das Zischeln darüber; 0 = aus
 * @param firstGear Schlag beim Einlegen des ersten Gangs vor dem Anfahren
 */
class ShiftCharacter(
    val clickHz: FloatArray,
    val clickSeconds: Float,
    val thudHz: Float,
    val clack: Float,
    val automaticClunk: Float,
    val ignitionCut: Float,
    val bang: Float,
    val blowOff: Float = 0f,
    val release: Float = 0.6f,
    val engageAt: Float = 0.8f,
    val toneHz: Float = 0f,
    val firstGear: Float = 0f,
)

/** Zeitlicher Ablauf eines Gangwechsels. Nur im Audio-Thread verwenden, legt keine Objekte an. */
internal class ShiftSound(private val character: ShiftCharacter, private val sampleRate: Int) {
    /** Faktor auf die normalen Zündungen; exakt 1 außerhalb von Gangwechseln. */
    var ignition = 1f
        private set

    /** Zusätzlicher Druckstoß im Auspuff für dieses Sample. */
    var pop = 0f
        private set

    /** Hebt den Auspuffklang während des Knalls an. */
    var boost = 0f
        private set

    private val clickFilters = Array(character.clickHz.size) { i ->
        // Breite Filter schwingen nicht nach, sonst klingt es nach Topf statt nach Getriebe.
        StateVariableFilter(sampleRate).apply { set(character.clickHz[i], 0.9f) }
    }
    private val clickTone = StateVariableFilter(sampleRate).apply { set(character.toneHz, 0.707f) }
    private val clickDecay = exp(-1f / (character.clickSeconds * sampleRate))
    private var clickEnvelope = 0f
    private var contactsLeft = 0
    private var nextContact = 0
    private var hitShare = 0f

    // Der Gehäuseschlag ist nach gut einer Schwingung vorbei.
    private val thudAngle = 2f * PI.toFloat() * character.thudHz / sampleRate
    private val thudRadius = exp(-1f / (0.0035f * sampleRate))
    private val thudFeedback1 = 2f * thudRadius * cos(thudAngle)
    private val thudFeedback2 = -thudRadius * thudRadius
    private val thudGain = 0.5f * sin(thudAngle)
    private var thud1 = 0f
    private var thud2 = 0f

    private var active = false
    private var time = 0
    private var secondHit = 0
    private var hitStrength = 0f
    private var cutSamples = 0
    private var cutDepth = 0f
    private var bangStrength = 0f
    private var popsLeft = 0
    private var nextPop = 0
    private var hiss = 0f
    private var random = 7
    private val hissFilter = StateVariableFilter(sampleRate).apply { set(3200f, 0.9f) }

    private val cutSmoothing = 1f - exp(-1f / (0.0015f * sampleRate))
    private val boostDecay = exp(-1f / (0.03f * sampleRate))
    private val hissDecay = exp(-1f / (0.09f * sampleRate))

    /**
     * @param power Last vor dem Gangwechsel; ohne Last knallt nichts
     * @param strength Härte des Schaltrucks, 0 bis 1
     * @param amount eingestellte Stärke der Schaltgeräusche, 0 bis 2
     */
    fun start(up: Boolean, manual: Boolean, power: Float, seconds: Float, strength: Float, amount: Float) {
        if (amount <= 0f) return
        val pull = ((power - 0.2f) / 0.5f).coerceIn(0f, 1f)
        active = true
        time = 0
        popsLeft = 0
        contactsLeft = 0
        hitStrength = amount * (0.5f + strength) * if (manual) character.clack else character.automaticClunk
        secondHit = (seconds * character.engageAt * sampleRate).toInt()
        // Von Hand: Gang heraus, Gang hinein. Die Automatik legt nur ein.
        if (manual) hit(character.release)

        val ignitionCut = up && !manual && character.ignitionCut > 0f && pull > 0f
        cutSamples = if (ignitionCut) (minOf(seconds * 0.5f, 0.09f) * sampleRate).toInt() else 0
        cutDepth = (character.ignitionCut * pull * amount).coerceAtMost(1f)
        bangStrength = character.bang * pull * amount * (0.4f + 1.2f * strength)
        if (up) hiss = character.blowOff * pull * amount
    }

    /** Der erste Gang rastet im Stand ein. */
    fun startFirstGear(strength: Float, amount: Float) {
        if (amount <= 0f || character.firstGear <= 0f) return
        start(up = false, manual = false, power = 0f, seconds = 0f, strength = strength, amount = amount)
        hitStrength = amount * (0.5f + strength) * character.firstGear
    }

    /** Berechnet ein Sample und liefert den Anteil, der nicht durch den Auspuff geht. */
    fun next(): Float {
        pop = 0f
        if (!active) return 0f
        if (time == secondHit) hit(1f)
        val wanted = if (time < cutSamples) 1f - cutDepth else 1f
        ignition += (wanted - ignition) * cutSmoothing
        if (cutSamples > 0 && time == cutSamples && bangStrength > 0f) {
            popsLeft = POPS
            nextPop = time
            boost = 0.7f * bangStrength
        }
        // Mehrere dichte, schwächer werdende Druckstöße klingen als trockenes „Brap“.
        if (popsLeft > 0 && time >= nextPop) {
            pop = 3.5f * bangStrength * (popsLeft / POPS.toFloat()) * (1f + 0.25f * noise())
            popsLeft--
            nextPop = time + ((0.011f + 0.003f * noise()) * sampleRate).toInt()
        }
        boost *= boostDecay

        var sound = click()
        if (character.blowOff > 0f) {
            hiss *= hissDecay
            hissFilter.process(noise() * hiss)
            sound += hissFilter.band
        }
        if (++time > sampleRate) finish()
        return sound
    }

    private fun hit(share: Float) {
        hitShare = share * hitStrength
        contactsLeft = CONTACT_SHARE.size
        nextContact = time
    }

    private fun click(): Float {
        if (contactsLeft > 0 && time >= nextContact) {
            val contact = CONTACT_SHARE.size - contactsLeft
            // Kein Schlag trifft genau wie der vorige.
            val force = hitShare * CONTACT_SHARE[contact] * (1f + 0.15f * noise())
            clickEnvelope += force
            thud1 += thudGain * force
            nextContact = time + (CONTACT_GAP[contact] * (1f + 0.25f * noise()) * sampleRate).toInt()
            contactsLeft--
        }
        val x = clickEnvelope * noise() * 1.6f
        clickEnvelope *= clickDecay
        var y = 0f
        for (filter in clickFilters) {
            filter.process(x)
            y += filter.band
        }
        if (character.toneHz > 0f) {
            clickTone.process(y)
            y = clickTone.low
        }
        val thud = thudFeedback1 * thud1 + thudFeedback2 * thud2
        thud2 = thud1
        thud1 = thud
        return y + thud
    }

    private fun finish() {
        active = false
        ignition = 1f
        boost = 0f
        hiss = 0f
        contactsLeft = 0
        clickEnvelope = 0f
        thud1 = 0f
        thud2 = 0f
    }

    private fun noise(): Float {
        random = random xor (random shl 13)
        random = random xor (random ushr 17)
        random = random xor (random shl 5)
        return random / 2147483648f
    }

    private companion object {
        const val POPS = 5

        /** Schaltstange und Klauen prellen: Anlegen, Anschlag, Nachfedern. */
        val CONTACT_SHARE = floatArrayOf(0.45f, 1f, 0.35f)
        val CONTACT_GAP = floatArrayOf(0.0035f, 0.005f, 0f)
    }
}
