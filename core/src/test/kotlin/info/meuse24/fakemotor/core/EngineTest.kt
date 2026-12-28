package info.meuse24.fakemotor.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineTest {
    private val rate = 48_000
    private val v8 = EngineProfile.ClassicV8

    private fun steady(
        rpm: Float,
        load: Float,
        tuning: SoundTuning = SoundTuning(),
        profile: EngineProfile = v8,
    ): FloatArray {
        val synth = EngineVoice.of(profile, rate)
        synth.setTuning(tuning)
        synth.setTargets(rpm, load, 1f)
        val out = FloatArray(rate * 2)
        synth.render(out, 0, out.size)
        return out.copyOfRange(rate, rate * 2)
    }

    private fun magnitude(x: FloatArray, hz: Double): Double {
        var re = 0.0
        var im = 0.0
        x.forEachIndexed { i, v ->
            val a = 2 * PI * hz * i / rate
            re += v * cos(a)
            im += v * sin(a)
        }
        return hypot(re, im) / x.size
    }

    private fun rms(x: FloatArray) = sqrt(x.sumOf { (it * it).toDouble() } / x.size)

    private fun largestStep(x: FloatArray) = (1 until x.size).maxOf { abs(x[it] - x[it - 1]) }

    /** Anteil schneller Änderungen; steigt mit der Helligkeit des Klangs. */
    private fun brightness(x: FloatArray) =
        rms(FloatArray(x.size - 1) { x[it + 1] - x[it] }) / rms(x)

    @Test
    fun firingFrequencyMatchesV8() {
        assertEquals(43.3f, v8.firingHz(650f), 0.1f)
        assertEquals(413.3f, v8.firingHz(6200f), 0.1f)
    }

    @Test
    fun pitchFollowsRpm() {
        for (profile in EngineProfile.all - EngineProfile.Starship) for (share in listOf(0.25f, 0.5f, 0.97f)) {
            // Gerade Zahl von Arbeitsspielen pro Sekunde, sonst verschmiert das Spektrum
            val rpm = (profile.redlineRpm * share / 240f).toInt() * 240f
            val x = steady(rpm, 0.8f, profile = profile)
            val firing = profile.firingHz(rpm).toDouble()
            // Tiefe Grundtöne sind für den Lautsprecher herausgefiltert, dann zählt ein Oberton.
            val harmonic = firing * ceil(150 / firing)
            val gap = magnitude(x, harmonic + rpm / 240)
            if (profile.liveliness != null) {
                // Hier tragen die halben Zündordnungen den Klang; die gestreuten Zündungen füllen die Lücken
                // zufällig, deshalb zählt der Durchschnitt mehrerer Lücken.
                val gaps = (3..14).map { magnitude(x, (it + 0.5) * rpm / 120) }.average()
                val loudest = (1..maxOf(6, (400 / firing).toInt())).map { it * firing / 2 }.filter { it > 110 }.maxOf { magnitude(x, it) }
                println("${profile.name} rpm=$rpm: stärkster Ton ${loudest / gaps}-mal so stark wie die Lücken")
                assertTrue("${profile.name} rpm=$rpm", loudest > 10 * gaps)
                continue
            }
            // Zwischen den Motorordnungen (Vielfache der halben Drehzahl) darf kaum Energie liegen.
            assertTrue("${profile.name} rpm=$rpm", magnitude(x, harmonic) > 10 * gap)
        }
    }

    @Test
    fun loadMakesSoundBrighterAndLouder() {
        for (profile in EngineProfile.all) {
            val coast = steady(profile.redlineRpm / 2, 0f, profile = profile)
            val full = steady(profile.redlineRpm / 2, 1f, profile = profile)
            assertTrue(profile.name, rms(full) > rms(coast) * 1.3)
            // Beim Diesel übertönt das Nageln ohne Last den dumpferen Auspuff.
            if (profile.knock == 0f) assertTrue(profile.name, brightness(full) > brightness(coast) * 1.2)
        }
    }

    /** Handylautsprecher geben tiefe Töne kaum wieder, daher muss genug Energie darüber liegen. */
    @Test
    fun phoneSpeakerGetsEnoughHarmonics() {
        for (profile in EngineProfile.all) for ((revs, load) in listOf(0f to 0.12f, 0.35f to 0f, 0.35f to 1f, 0.96f to 1f)) {
            val rpm = profile.idleRpm + revs * (profile.redlineRpm - profile.idleRpm)
            // Tieferen Bass gibt erst das Autoradio wieder, am Handy fällt er weg.
            val phone = StateVariableFilter(rate).apply { set(110f, 0.707f) }
            val x = steady(rpm, load, profile = profile).also {
                if (profile.lowCutHz < 110f) for (i in it.indices) { phone.process(it[i]); it[i] = phone.high }
            }
            val filter = StateVariableFilter(rate).apply { set(450f, 0.707f) }
            val audible = FloatArray(x.size) { filter.process(x[it]); filter.high }
            val share = rms(audible) / rms(x)
            println("${profile.name} rpm=$rpm load=$load rms=${rms(x)} Anteil über 450 Hz: $share")
            assertTrue("${profile.name} rpm=$rpm load=$load Anteil $share", share > 0.45)
        }
    }

    @Test
    fun everyTuningChangesSoundAndStaysClean() {
        for (profile in EngineProfile.all) for (parameter in SoundParameter.entries) {
            // Schubgurgeln gibt es nur ohne Last.
            val load = if (parameter == SoundParameter.OVERRUN) 0f else 0.6f
            if (parameter == SoundParameter.OVERRUN && profile.afterfire == 0f) continue
            val neutral = steady(2500f, load, profile = profile)
            val changes = listOf(0f, 2f).map { value ->
                val x = steady(2500f, load, SoundTuning().with(parameter, value), profile)
                assertTrue("$parameter=$value", x.all { it.isFinite() && abs(it) < 1f })
                rms(FloatArray(x.size) { x[it] - neutral[it] }) / rms(neutral)
            }
            println("${profile.name} $parameter: Änderung bei 0 und 200 %: $changes")
            assertTrue("${profile.name} $parameter kaum hörbar: $changes", changes.max() > 0.1)
        }
        for (profile in EngineProfile.all) for (value in listOf(0f, 2f)) {
            val all = SoundParameter.entries.fold(SoundTuning()) { t, p -> t.with(p, value) }
            assertTrue(steady(profile.redlineRpm, 1f, all, profile).all { it.isFinite() && abs(it) < 1f })
        }
    }

    @Test
    fun overrunOnlyGurglesWithoutLoadAboveIdle() {
        fun difference(rpm: Float, load: Float): Double {
            val off = steady(rpm, load, SoundTuning().with(SoundParameter.OVERRUN, 0f))
            val on = steady(rpm, load, SoundTuning().with(SoundParameter.OVERRUN, 2f))
            return rms(FloatArray(on.size) { on[it] - off[it] }) / rms(off)
        }
        assertEquals("Volllast", 0.0, difference(3000f, 1f), 0.0)
        assertEquals("gleichmäßige Fahrt", 0.0, difference(2000f, 0.17f), 0.0)
        assertEquals("Leerlauf", 0.0, difference(650f, 0f), 0.0)
        assertTrue(difference(3000f, 0f) > 0.3)
    }

    @Test
    fun movingSlidersDoesNotClick() {
        fun script(moving: Boolean) = renderScript(4f) { t ->
            val value = if (moving && (t * 4).toInt() % 2 == 1) 1.5f else 1f
            val tuning = SoundParameter.entries.fold(SoundTuning()) { s, p -> s.with(p, value) }
            EngineControls(
                ignitionOn = true, settings = DriveSettings(manualShift = true), pedal = 0.4f, volume = 1f, tuning = tuning,
            )
        }
        val high = SoundParameter.entries.fold(SoundTuning()) { s, p -> s.with(p, 1.5f) }
        val normalStep = maxOf(
            largestStep(script(false)),
            listOf(1500f, 2500f, 3500f).maxOf { largestStep(steady(it, 0.6f, high)) },
        )
        val step = largestStep(script(true))
        assertTrue("Sprung $step, im Gleichlauf $normalStep", step < normalStep * 1.15f)
    }

    @Test
    fun fullDriveIsFiniteUnclippedAndWithoutClicks() {
        val x = renderScript(12f) { t ->
            EngineControls(
                ignitionOn = t < 10f,
                pedal = if (t in 2f..5f || t in 6f..6.2f) 1f else 0f,
                mode = if (t in 7f..8f) DriveMode.MANUAL else DriveMode.DRIVE,
                settings = DriveSettings(manualShift = true),
                manualRpm = 4000f,
                volume = 1f,
            )
        }
        assertTrue(x.all { it.isFinite() && abs(it) < 1f })
        // Ein Knacken wäre steiler als alles, was der gleichmäßig laufende Motor erzeugt.
        val normalStep = listOf(1500f, 3000f, 4500f, 6200f).maxOf { largestStep(steady(it, 1f)) }
        val step = largestStep(x)
        println("größter Sprung $step, im Gleichlauf $normalStep")
        assertTrue("Sprung $step, im Gleichlauf $normalStep", step < normalStep * 1.15f)
        assertTrue("nach dem Abstellen still", x.takeLast(2400).all { abs(it) < 1e-3f })
    }

    /** Vollgas, Schub und Abstellen: kein Motor knackt oder übersteuert. */
    @Test
    fun allEnginesRevCleanly() {
        for (profile in EngineProfile.all) {
            val x = renderScript(8f) { t ->
                EngineControls(
                    profile, t < 6f, pedal = if (t in 2f..4f) 1f else 0f, volume = 1f,
                    settings = DriveSettings(manualShift = true),
                )
            }
            assertTrue(profile.name, x.all { it.isFinite() && abs(it) < 1f })
            val normalStep = listOf(0.25f, 0.5f, 0.75f, 1f).maxOf {
                largestStep(steady(profile.redlineRpm * it, 1f, profile = profile))
            }
            val step = largestStep(x)
            println("${profile.name}: größter Sprung $step, im Gleichlauf $normalStep")
            assertTrue("${profile.name}: Sprung $step, im Gleichlauf $normalStep", step < normalStep * 1.2f)
            assertTrue("nach dem Abstellen still", x.takeLast(2400).all { abs(it) < 1e-3f })
        }
    }

    /** Das Wechseln blendet aus, tauscht den Motor und fährt mit gleichem Tempo weiter. */
    @Test
    fun switchingEngineWhileDrivingIsSmooth() {
        val runner = EngineRunner(rate)
        val block = FloatArray(480)
        fun play(profile: EngineProfile, seconds: Float): FloatArray {
            runner.controls = EngineControls(profile, ignitionOn = true, pedal = 0.5f, volume = 1f)
            return FloatArray((seconds * rate).toInt()).also { out ->
                for (start in out.indices step 480) {
                    runner.render(block, 480)
                    block.copyInto(out, start)
                }
            }
        }
        play(EngineProfile.SportV8, 7f)
        for (next in listOf(EngineProfile.DieselPickup, v8, EngineProfile.SportV8)) {
            val speed = runner.drive!!.speed
            val x = play(next, 1f)
            assertTrue(x.all { it.isFinite() && abs(it) < 1f })
            // Kurz nach dem Tausch ist es fast still, danach klingt der neue Motor.
            assertTrue("${next.name} blendet nicht aus", rms(x.copyOfRange(5280, 5760)) < 0.1 * rms(x.copyOfRange(24_000, 48_000)))
            assertTrue("${next.name} Drehzahl ${runner.rpm}", runner.rpm in next.idleRpm..next.redlineRpm)
            assertTrue("fährt weiter", runner.drive!!.speed > speed && runner.drive!!.gear > 1)
        }
    }

    @Test
    fun enginesDifferInCharacter() {
        val (classic, sport, diesel) = EngineProfile.all.map {
            brightness(steady(it.idleRpm + 0.6f * (it.redlineRpm - it.idleRpm), 0.8f, profile = it))
        }
        println("Helligkeit: klassisch $classic, Sport $sport, Diesel $diesel")
        assertTrue(sport > classic * 1.2 && diesel < sport)
    }

    @Test
    fun turboWhistlesUnderLoadOnly() {
        fun treble(load: Float): Double {
            val x = steady(2800f, load, profile = EngineProfile.DieselPickup)
            // Hier pfeift der Lader; das Nageln liegt überwiegend tiefer.
            val filter = StateVariableFilter(rate).apply { set(5800f, 5f) }
            return rms(FloatArray(x.size) { filter.process(x[it]); filter.band })
        }
        assertTrue("${treble(1f)} ${treble(0f)}", treble(1f) > treble(0f) * 1.5)
    }

    /** Vollgas mit einem Gangwechsel nach 3 s (von Hand) oder nach Wahl der Automatik. */
    private fun shifting(profile: EngineProfile, manual: Boolean, amount: Float) = renderScript(8f) { t ->
        EngineControls(
            profile, ignitionOn = true, pedal = 1f, volume = 1f,
            settings = DriveSettings(manualShift = manual, shiftSound = amount),
            shiftRequests = when {
                !manual || t <= 1f -> 0
                t <= 3f -> 1 // N → 1
                else -> 2 // 1 → 2
            },
        )
    }

    private fun window(x: FloatArray, from: Float, to: Float) =
        x.copyOfRange((from * rate).toInt(), (to * rate).toInt())

    @Test
    fun manualShiftClacksTwice() {
        for (profile in EngineProfile.all - EngineProfile.Starship) {
            val quiet = shifting(profile, manual = true, amount = 0f)
            val loud = shifting(profile, manual = true, amount = 1f)
            val clack = FloatArray(quiet.size) { loud[it] - quiet[it] }
            // Beim Anfahren ist beim V-Twin der erste Gang zu hören.
            assertEquals("vor dem Schalten unverändert", 0.0, rms(window(clack, 2f, 3f)), 0.0)
            assertEquals("im Leerlauf kein Einrasten", 0.0, rms(window(clack, 0f, 1f)), 0.0)
            val start = rms(window(clack, 1f, 2f))
            assertTrue(profile.name, if (profile.shift.firstGear > 0f) start > 0.01 else start == 0.0)
            val out = rms(window(clack, 3f, 3.03f))
            val between = rms(window(clack, 3.13f, 3.18f))
            val second = 3f + 0.25f * profile.shift.engageAt * profile.gearing.shiftTime.coerceAtLeast(1f)
            val into = rms(window(clack, second, second + 0.035f))
            val engine = rms(window(quiet, 3f, 3.25f))
            println("${profile.name}: raus $out, dazwischen $between, rein $into, Motor $engine")
            assertTrue(profile.name, out > 1.5 * between && into > 2 * between && into > 0.2 * engine)

            // Trocken und ohne Tonhöhe: nach 25 ms vorbei, keine Frequenz sticht heraus.
            // Der Turbo bläst beim Diesel länger ab, deshalb zählt dort der leisere zweite Schlag nicht.
            val hit = window(clack, second, second + 0.05f)
            if (profile.shift.blowOff == 0f) {
                val tail = rms(window(clack, second + 0.025f, second + 0.05f)) / rms(window(clack, second, second + 0.025f))
                assertTrue("${profile.name} klingt nach: $tail", tail < 0.05)
            }
            val spectrum = (800..8000 step 20).map { hz -> magnitude(hit, hz.toDouble()).let { it * it } }
            val peak = spectrum.max() / spectrum.average()
            println("${profile.name}: stärkste Frequenz $peak-mal so stark wie der Durchschnitt")
            assertTrue("${profile.name} klingt tonal: $peak", peak < 12)
        }
    }

    /** Kurze und lange Pause wechseln sich ab: 315 und 405 Grad statt zweimal 360. */
    @Test
    fun vTwinFiresUnevenly() {
        val x = steady(900f, 0.12f, SoundTuning().with(SoundParameter.ROUGHNESS, 0f), EngineProfile.VTwin)
        val step = rate / 1000
        val envelope = FloatArray(x.size / step) { rms(x.copyOfRange(it * step, (it + 1) * step)).toFloat() }
        val mean = envelope.average()
        fun match(degrees: Float): Double {
            val lag = (degrees / 360f / 900f * 60_000).toInt()
            return (0 until envelope.size - lag).sumOf { (envelope[it] - mean) * (envelope[it + lag] - mean) }
        }
        println("V-Twin: 315° ${match(315f)}, 360° ${match(360f)}, 405° ${match(405f)}, 720° ${match(720f)}")
        assertTrue(match(315f) > match(360f) && match(405f) > match(360f) && match(720f) > match(315f))
    }

    @Test
    fun starshipPitchFollowsRpm() {
        val ship = EngineProfile.Starship
        // Ganze Schwingungen je Sekunde; ohne Unruhe und Pulsieren stehen die Töne still.
        val calm = SoundTuning().with(SoundParameter.ROUGHNESS, 0f).with(SoundParameter.BURBLE, 0f)
        for (hz in listOf(100, 200, 400)) {
            val x = steady(hz / StarshipSynth.HZ_PER_RPM, 0.6f, calm, ship)
            val tones = (2..6).map { magnitude(x, it * hz.toDouble()) }.average()
            val gaps = (2..6).map { magnitude(x, (it + 0.27) * hz) }.average()
            println("Raumschiff $hz Hz: Töne ${tones / gaps}-mal so stark wie die Lücken")
            assertTrue("$hz Hz", tones > 10 * gaps)
        }
        // Der zweite Inverterton fällt, während die Drehzahl steigt.
        fun falling(rpm: Float) = 5200.0 - 9 * rpm * StarshipSynth.HZ_PER_RPM
        for (rpm in listOf(4000f, 8000f)) {
            val x = steady(rpm, 0.6f, calm, ship)
            assertTrue("$rpm", magnitude(x, falling(rpm)) > 5 * magnitude(x, falling(rpm) + 37))
        }
    }

    @Test
    fun starshipShiftCutsPowerThenEngages() {
        for (manual in listOf(true, false)) {
            val quiet = shifting(EngineProfile.Starship, manual, amount = 0f)
            val loud = shifting(EngineProfile.Starship, manual, amount = 1f)
            val change = FloatArray(quiet.size) { loud[it] - quiet[it] }
            val first = change.indexOfFirst { it != 0f } / rate.toFloat()
            val sweep = rms(window(change, first, first + 0.06f))
            val engage = rms(window(change, first + (if (manual) 0.21f else 0.19f), first + 0.3f))
            val engine = rms(window(quiet, first - 0.2f, first))
            println("Raumschiff von Hand=$manual: ab $first s, Absturz $sweep, Einrasten $engage, Antrieb $engine")
            assertTrue(sweep > 0.3 * engine && engage > 0.3 * engine)
        }
    }

    @Test
    fun scenariosAlwaysShiftAutomatically() {
        fun drive(manual: Boolean) = renderScript(12f) {
            EngineControls(
                ignitionOn = true, scenario = Scenario.FULL_THROTTLE,
                settings = DriveSettings(manualShift = manual),
            )
        }
        assertArrayEquals(drive(manual = false), drive(manual = true), 0f)
    }

    @Test
    fun automaticUpshiftCutsIgnitionThenBangs() {
        val sport = EngineProfile.SportV8
        val simulation = DriveSimulation(sport)
        val runnerDelay = 0.6f // Anlassen, bevor die Fahrt beginnt
        var seconds = 0f
        while (simulation.drivetrain.shiftCount == 0) {
            simulation.step(1f, 0f)
            seconds += DriveSimulation.STEP_SECONDS
        }
        val quiet = shifting(sport, manual = false, amount = 0f)
        val loud = shifting(sport, manual = false, amount = 1f)
        val first = loud.indices.first { loud[it] != quiet[it] } / rate.toFloat()
        assertEquals(seconds + runnerDelay, first, 0.05f)
        val before = rms(window(loud, first - 0.1f, first))
        val cut = rms(window(loud, first + 0.03f, first + 0.07f))
        val bang = rms(window(loud, first + 0.078f, first + 0.13f))
        println("V8 Sport hochschalten: vorher $before, unterbrochen $cut, Knall $bang")
        assertTrue(cut < 0.5 * before && bang > 2.5 * cut)
    }

    /** Hörprobe beim Loslassen der Regler, bei ausgeschaltetem und bei laufendem Motor. */
    @Test
    fun previewPlaysOneShiftAndStops() {
        fun preview(profile: EngineProfile, on: Boolean, manual: Boolean, strength: Float, amount: Float) =
            renderScript(3f) { t ->
                EngineControls(
                    profile, ignitionOn = on, volume = 1f, previewRequests = if (t > 0.5f) 1 else 0,
                    settings = DriveSettings(manualShift = manual, shiftStrength = strength, shiftSound = amount),
                )
            }
        for (profile in EngineProfile.all) for (manual in listOf(true, false)) {
            val normal = preview(profile, false, manual, 0.5f, 1f)
            assertEquals(0.0, rms(window(normal, 0f, 0.5f)), 0.0)
            assertTrue(profile.name, rms(window(normal, 0.6f, 1.4f)) > 0.1)
            assertTrue("endet wieder", window(normal, 2.3f, 3f).all { abs(it) < 1e-3f })
            for (other in listOf(
                preview(profile, false, manual, 1f, 1f), preview(profile, false, manual, 0.5f, 2f),
            )) {
                val change = rms(FloatArray(normal.size) { other[it] - normal[it] }) / rms(normal)
                println("${profile.name} von Hand=$manual: Probe ändert sich um $change")
                assertTrue("${profile.name} Regler kaum hörbar: $change", change > 0.05)
            }
            val running = preview(profile, true, manual, 0.5f, 1f)
            assertTrue(running.all { it.isFinite() && abs(it) < 1f })
            assertTrue("Motor läuft weiter", rms(window(running, 2.5f, 3f)) > 0.03)
        }
    }

    @Test
    fun shiftSoundsStayClean() {
        for (profile in EngineProfile.all) for (manual in listOf(true, false)) {
            assertTrue(shifting(profile, manual, 2f).all { it.isFinite() && abs(it) < 1f })
        }
    }

    @Test
    fun sameInputGivesSameSound() {
        val on = EngineControls(ignitionOn = true)
        assertArrayEquals(renderScript(1f) { on }, renderScript(1f) { on }, 0f)
    }

    @Test
    fun pedalRevsEngineAndReleaseReturnsToIdle() {
        val engine = FreeRevEngine(v8)
        fun run(seconds: Float, pedal: Float, check: () -> Unit = {}) =
            repeat((seconds * 1000).toInt()) { engine.update(0.001f, true, pedal); check() }

        run(4f, 0f)
        assertEquals(v8.idleRpm, engine.rpm, 30f)
        run(0.3f, 1f)
        assertEquals(1f, engine.load, 0.4f)
        run(3f, 1f) { assertTrue(engine.rpm in v8.idleRpm..v8.redlineRpm) }
        assertTrue("Begrenzer bei ${engine.rpm}", engine.rpm > v8.redlineRpm - 250f)
        run(0.2f, 0f)
        assertEquals("Schub ohne Last", 0f, engine.load, 0f)
        run(5f, 0f) { assertTrue(engine.rpm >= v8.idleRpm - 1f) }
        assertEquals(v8.idleRpm, engine.rpm, 30f)
    }

    @Test
    fun rendersMuchFasterThanRealTime() {
        renderScript(5f) { EngineControls(ignitionOn = true, pedal = 0.5f) }
        val start = System.nanoTime()
        renderScript(10f) { EngineControls(ignitionOn = true, pedal = 0.5f) }
        val share = (System.nanoTime() - start) / 10e9
        println("Rechenzeit: ${"%.2f".format(share * 100)} % der Echtzeit")
        assertTrue("Anteil $share", share < 0.2)
    }
}
