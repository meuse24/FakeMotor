package info.meuse24.fakemotor.core

/**
 * Macht einen Motor weniger gleichmäßig und lässt ihn beim Gaswegnehmen deutlich leiser werden.
 *
 * @param rangeDb so viel leiser ist der Motor ohne Last, zusätzlich zur schwächeren Zündung
 * @param drive Faktor auf die Übersteuerung; kleiner lässt mehr Dynamik übrig
 * @param loadCalm wie stark Last die ungleichen Zündungen glättet; 1 wie bei den übrigen Motoren
 * @param timing Streuung der Zündzeitpunkte als Anteil des Zündabstands
 * @param wander langsame Schwankung der Lautstärke
 * @param idleWander langsame Schwankung der Drehzahl ohne Last
 * @param intake Ansauggeräusch im Takt der Zündungen, nur unter Last
 * @param air Faktor auf das Ausströmrauschen
 */
class Liveliness(
    val rangeDb: Float,
    val drive: Float,
    val loadCalm: Float,
    val timing: Float,
    val wander: Float,
    val idleWander: Float,
    val intake: Float,
    val air: Float,
)

/**
 * Beschreibt einen Motor rein über Daten.
 *
 * @param cylinderBank Auspuffbank (0 oder 1) in Zündreihenfolge. Zünden Bänke ungleichmäßig
 *   abwechselnd, entsteht das typische Blubbern.
 * @param cylinderStrength feste Lautstärkeunterschiede der Zylinder, in Zündreihenfolge
 * @param id dauerhafter Schlüssel für gespeicherte Einstellungen
 * @param inertia Trägheit beim Hochdrehen; größer bedeutet behäbiger
 * @param brightness Faktor auf die Grenzfrequenz des Klangs
 * @param pulseLength Faktor auf die Länge der Druckimpulse; länger klingt weicher
 * @param level gleicht die Lautstärke der Motoren untereinander an
 * @param afterfire Stärke der Nachzündungen im Schub; 0 beim Diesel
 * @param knock Stärke des Dieselnagelns
 * @param turbo Stärke des Turbopfeifens
 * @param liveliness Unruhe und Dynamik nach dem Vorbild einer Aufnahme; null lässt sie weg
 * @param firingGaps Abstand bis zur nächsten Zündung je Zylinder, in Zündreihenfolge und als Vielfaches
 *   des mittleren Abstands; null zündet gleichmäßig
 * @param valvetrain Tickern von Stößeln und Ventilen zwischen den Zündungen
 * @param lowCutHz darunter wird der Klang leiser, weil Handylautsprecher nur verzerren würden
 * @param starship klingt über [StarshipSynth]; die Angaben zu Zylindern und Auspuff gelten dann nicht
 */
class EngineProfile(
    val id: String,
    val name: String,
    val idleRpm: Float,
    val redlineRpm: Float,
    val cylinderBank: IntArray,
    val cylinderStrength: FloatArray,
    val bankGain: FloatArray,
    val resonancesHz: FloatArray,
    val resonanceGains: FloatArray,
    val roughness: Float,
    val gearing: Gearing,
    val shift: ShiftCharacter,
    val vehicle: Vehicle,
    val thermal: ThermalProfile,
    val inertia: Float = 1f,
    val brightness: Float = 1f,
    val pulseLength: Float = 1f,
    val level: Float = 1f,
    val afterfire: Float = 1f,
    val knock: Float = 0f,
    val turbo: Float = 0f,
    val liveliness: Liveliness? = null,
    val firingGaps: FloatArray? = null,
    val valvetrain: Float = 0f,
    val lowCutHz: Float = 110f,
    val starship: Boolean = false,
) {
    val cylinders: Int get() = cylinderBank.size

    init {
        require(cylinderStrength.size == cylinders)
        require(resonancesHz.size == resonanceGains.size)
        require(bankGain.size == 2 && cylinderBank.all { it in 0..1 })
        require(idleRpm < redlineRpm)
        require(firingGaps == null || firingGaps.size == cylinders)
    }

    /** Zündungen pro Sekunde beim Viertakter. */
    fun firingHz(rpm: Float): Float = rpm / 120f * cylinders

    companion object {
        /** Kreuzkurbelwelle, Zündfolge 1-8-4-3-6-5-7-2: Bänke L R R L R L L R. */
        val ClassicV8 = EngineProfile(
            id = "classic-v8",
            thermal = ThermalProfile(nominal = 90f, capacityKJ = 100f, halfLifeMinutes = 77f),
            name = "V8 klassisch",
            idleRpm = 650f,
            redlineRpm = 6200f,
            cylinderBank = intArrayOf(0, 1, 1, 0, 1, 0, 0, 1),
            cylinderStrength = floatArrayOf(1.06f, 0.92f, 1.0f, 1.1f, 0.9f, 1.02f, 0.94f, 1.06f),
            bankGain = floatArrayOf(1f, 0.6f),
            resonancesHz = floatArrayOf(130f, 290f, 620f, 1150f, 2100f),
            resonanceGains = floatArrayOf(0.5f, 0.7f, 1.3f, 1.3f, 0.8f),
            roughness = 0.12f,
            gearing = Gearing(
                ratios = floatArrayOf(4.71f, 3.14f, 2.10f, 1.67f, 1.29f, 1.00f, 0.84f, 0.67f),
                finalDrive = 3.5f,
                wheelRadius = 0.34f,
            ),
            vehicle = Vehicle(powerPs = 320f, massKg = 1700f, traction = 7f, topSpeedKmh = 250f, braking = 10f),
            shift = ShiftCharacter(
                clickHz = floatArrayOf(1500f, 3000f),
                clickSeconds = 0.0022f,
                thudHz = 230f,
                clack = 0.9f,
                automaticClunk = 0.3f,
                ignitionCut = 0.5f,
                bang = 0.4f,
            ),
        )

        /** Flache Kurbelwelle: Die Bänke zünden streng abwechselnd, das klingt glatt und hell. */
        val SportV8 = EngineProfile(
            id = "sport-v8",
            thermal = ThermalProfile(nominal = 95f, capacityKJ = 85f, halfLifeMinutes = 54f),
            name = "V8 Sport",
            idleRpm = 950f,
            redlineRpm = 8500f,
            cylinderBank = intArrayOf(0, 1, 0, 1, 0, 1, 0, 1),
            cylinderStrength = floatArrayOf(1.05f, 0.94f, 1.0f, 1.07f, 0.93f, 1.03f, 0.96f, 1.02f),
            bankGain = floatArrayOf(1f, 0.72f),
            resonancesHz = floatArrayOf(210f, 480f, 980f, 1900f, 3300f),
            resonanceGains = floatArrayOf(0.4f, 0.7f, 1.3f, 1.4f, 1.0f),
            roughness = 0.11f,
            gearing = Gearing(
                ratios = floatArrayOf(3.08f, 2.19f, 1.63f, 1.29f, 1.03f, 0.84f, 0.69f),
                finalDrive = 4.4f,
                wheelRadius = 0.34f,
                shiftTime = 0.6f, // Doppelkupplung
                slipRpm = 2000f,
                lockRpm = 3200f,
            ),
            vehicle = Vehicle(powerPs = 620f, massKg = 1500f, traction = 10f, topSpeedKmh = 320f, braking = 11.5f),
            // Offene Schaltkulisse, in der Automatik Doppelkupplung mit Zündunterbrechung
            shift = ShiftCharacter(
                clickHz = floatArrayOf(2400f, 4800f),
                clickSeconds = 0.0014f,
                thudHz = 330f,
                clack = 1.2f,
                automaticClunk = 0.3f,
                ignitionCut = 0.95f,
                bang = 1f,
            ),
            inertia = 0.7f,
            brightness = 1.35f,
            pulseLength = 0.8f,
            afterfire = 1.2f,
        )

        /**
         * Reihensechszylinder, Zündfolge 1-5-3-6-2-4. Vordere und hintere drei Zylinder strömen
         * durch getrennte Krümmer zum Turbolader, daher auch hier zwei „Bänke“.
         */
        val DieselPickup = EngineProfile(
            id = "diesel-pickup",
            thermal = ThermalProfile(nominal = 85f, capacityKJ = 145f, halfLifeMinutes = 105f),
            name = "Diesel-Pickup",
            idleRpm = 650f,
            redlineRpm = 3200f,
            cylinderBank = intArrayOf(0, 1, 0, 1, 0, 1),
            cylinderStrength = floatArrayOf(1.08f, 0.94f, 1.0f, 1.06f, 0.9f, 1.02f),
            bankGain = floatArrayOf(1f, 0.8f),
            resonancesHz = floatArrayOf(115f, 240f, 480f, 850f, 1500f),
            resonanceGains = floatArrayOf(0.4f, 0.8f, 1.4f, 1.2f, 0.7f),
            roughness = 0.13f,
            gearing = Gearing(
                ratios = floatArrayOf(3.23f, 1.84f, 1.41f, 1.00f, 0.82f, 0.63f),
                finalDrive = 3.42f,
                wheelRadius = 0.40f,
                shiftTime = 1.2f,
                slipRpm = 900f,
                lockRpm = 1700f,
            ),
            vehicle = Vehicle(powerPs = 400f, massKg = 3200f, traction = 5f, topSpeedKmh = 180f, braking = 8.5f),
            // Ohne Zündung gibt es keinen Knall, dafür bläst der Turbolader ab.
            shift = ShiftCharacter(
                clickHz = floatArrayOf(1000f, 2300f),
                clickSeconds = 0.003f,
                thudHz = 190f,
                clack = 1.1f,
                automaticClunk = 0.5f,
                ignitionCut = 0f,
                bang = 0f,
                blowOff = 0.35f,
            ),
            inertia = 1.8f,
            brightness = 0.7f,
            pulseLength = 1.3f,
            level = 1.2f,
            afterfire = 0f,
            knock = 1.4f,
            turbo = 1f,
        )

        /**
         * Nach dem Vorbild einer Aufnahme: Die zweite Bank ist fast stumm, dadurch grollen die Töne
         * beim 0,5- und 1,5-Fachen der Zündfrequenz. Ohne Gas wird der Motor deutlich leiser.
         */
        val RumbleV8 = EngineProfile(
            id = "rumble-v8",
            thermal = ThermalProfile(nominal = 92f, capacityKJ = 110f, halfLifeMinutes = 83f),
            name = "V8 Grollen",
            idleRpm = 950f,
            redlineRpm = 6300f,
            cylinderBank = intArrayOf(0, 1, 0, 1, 0, 1, 0, 1),
            cylinderStrength = floatArrayOf(1.06f, 0.92f, 1.0f, 1.1f, 0.9f, 1.02f, 0.94f, 1.06f),
            bankGain = floatArrayOf(1f, 0.08f),
            resonancesHz = floatArrayOf(130f, 270f, 520f, 900f, 1700f),
            resonanceGains = floatArrayOf(0.9f, 1.15f, 1.45f, 0.4f, 0.2f),
            roughness = 0.2f,
            gearing = Gearing(
                ratios = floatArrayOf(2.97f, 2.10f, 1.56f, 1.21f, 1.00f, 0.80f),
                finalDrive = 3.7f,
                wheelRadius = 0.34f,
                shiftTime = 1.4f,
            ),
            vehicle = Vehicle(powerPs = 450f, massKg = 1650f, traction = 8f, topSpeedKmh = 280f, braking = 10.5f),
            // Ein kräftiger Schlag mitten in der Gaspause, sonst nur ein leises Lösen des Gangs
            shift = ShiftCharacter(
                clickHz = floatArrayOf(2600f, 3800f),
                clickSeconds = 0.0045f,
                thudHz = 300f,
                clack = 0.38f,
                automaticClunk = 0.39f,
                ignitionCut = 0f,
                bang = 0f,
                release = 0.2f,
                engageAt = 0.55f,
                toneHz = 5000f,
            ),
            brightness = 0.8f,
            liveliness = Liveliness(
                rangeDb = 11f,
                drive = 0.65f,
                loadCalm = 0.2f,
                timing = 0.04f,
                wander = 0.09f,
                idleWander = 0.012f,
                intake = 0.24f,
                air = 0.5f,
            ),
        )

        /**
         * Luftgekühlter 45-Grad-V-Twin eines schweren Motorrads. Beide Pleuel sitzen auf einem Hubzapfen,
         * deshalb zündet er nach 315 und 405 Grad: „Potato-Potato“.
         */
        val VTwin = EngineProfile(
            id = "v-twin",
            thermal = ThermalProfile(nominal = 105f, capacityKJ = 48f, halfLifeMinutes = 32f),
            name = "V-Twin",
            idleRpm = 850f,
            redlineRpm = 5500f,
            cylinderBank = intArrayOf(0, 1),
            cylinderStrength = floatArrayOf(1.1f, 0.9f),
            bankGain = floatArrayOf(1f, 0.85f),
            firingGaps = floatArrayOf(315f / 360f, 405f / 360f),
            resonancesHz = floatArrayOf(78f, 145f, 340f, 760f, 1700f),
            resonanceGains = floatArrayOf(0.8f, 0.7f, 1.1f, 1.8f, 1.5f),
            roughness = 0.16f,
            gearing = Gearing(
                ratios = floatArrayOf(3.34f, 2.31f, 1.75f, 1.42f, 1.17f, 1.00f),
                finalDrive = 2.79f,
                wheelRadius = 0.33f,
                shiftTime = 1.2f,
                slipRpm = 1300f,
                lockRpm = 2100f,
            ),
            // Gewicht mit Fahrer
            vehicle = Vehicle(powerPs = 90f, massKg = 400f, traction = 7f, topSpeedKmh = 185f, braking = 8.5f),
            shift = ShiftCharacter(
                clickHz = floatArrayOf(1100f, 2500f),
                clickSeconds = 0.003f,
                thudHz = 170f,
                clack = 1.5f,
                automaticClunk = 0.9f,
                ignitionCut = 0f,
                bang = 0f,
                firstGear = 1.3f,
            ),
            inertia = 1.7f,
            brightness = 0.9f,
            pulseLength = 0.9f,
            level = 1.5f,
            afterfire = 0.8f,
            valvetrain = 0.16f,
            lowCutHz = 55f,
            liveliness = Liveliness(
                rangeDb = 5f,
                drive = 0.9f,
                loadCalm = 0.5f,
                timing = 0.012f,
                wander = 0.05f,
                idleWander = 0.02f,
                intake = 0.12f,
                air = 0.5f,
            ),
        )

        /** Yamaha Tracer 9 GT+ mit CP3-Reihendreizylinder, 240° Zündabstand und gemeinsamem Sammler. */
        val Tracer9 = EngineProfile(
            id = "tracer-9-gt-plus",
            name = "Yamaha Tracer 9 GT+",
            thermal = ThermalProfile(nominal = 88f, capacityKJ = 45f, halfLifeMinutes = 28f),
            idleRpm = 1200f,
            redlineRpm = 10800f,
            cylinderBank = intArrayOf(0, 0, 0),
            cylinderStrength = floatArrayOf(1f, 0.85f, 1.15f),
            bankGain = floatArrayOf(1f, 1f),
            resonancesHz = floatArrayOf(155f, 310f, 630f, 1250f, 2450f),
            resonanceGains = floatArrayOf(0.7f, 0.9f, 1.4f, 1.8f, 1.3f),
            roughness = 0.12f,
            gearing = Gearing(
                ratios = floatArrayOf(2.571f, 1.947f, 1.619f, 1.381f, 1.190f, 1.037f),
                finalDrive = 1.681f * 2.813f, // Primärtrieb und Kette
                wheelRadius = 0.31f,
                shiftTime = 0.65f,
                slipRpm = 2200f,
                lockRpm = 3400f,
            ),
            vehicle = Vehicle(powerPs = 119f, massKg = 320f, traction = 9f, topSpeedKmh = 220f, braking = 9.5f),
            shift = ShiftCharacter(
                clickHz = floatArrayOf(2100f, 4200f),
                clickSeconds = 0.0016f,
                thudHz = 280f,
                clack = 1.1f,
                automaticClunk = 0.45f,
                ignitionCut = 0.9f,
                bang = 0.35f,
                firstGear = 0.7f,
            ),
            inertia = 0.55f,
            brightness = 1.4f,
            pulseLength = 0.75f,
            afterfire = 0.55f,
            valvetrain = 0.06f,
            liveliness = Liveliness(
                rangeDb = 4f,
                drive = 0.85f,
                loadCalm = 1f,
                timing = 0.004f,
                wander = 0.025f,
                idleWander = 0.008f,
                intake = 0.32f,
                air = 0.65f,
            ),
        )

        /** Frei erfundener Antrieb mit sechs Gängen, siehe [StarshipSynth]. */
        val Starship = EngineProfile(
            id = "starship",
            thermal = ThermalProfile(nominal = 75f, capacityKJ = 68f, halfLifeMinutes = 16f),
            name = "Raumschiff",
            idleRpm = 1700f,
            redlineRpm = 10_000f,
            cylinderBank = intArrayOf(0),
            cylinderStrength = floatArrayOf(1f),
            bankGain = floatArrayOf(1f, 1f),
            resonancesHz = floatArrayOf(),
            resonanceGains = floatArrayOf(),
            roughness = 0f,
            gearing = Gearing(
                ratios = floatArrayOf(3.67f, 2.38f, 1.67f, 1.23f, 0.93f, 0.72f),
                finalDrive = 5f,
                wheelRadius = 0.34f,
                shiftTime = 0.9f,
                slipRpm = 2200f,
                lockRpm = 4200f,
            ),
            vehicle = Vehicle(powerPs = 800f, massKg = 1600f, traction = 11f, topSpeedKmh = 350f, braking = 12f),
            shift = ShiftCharacter(
                clickHz = floatArrayOf(),
                clickSeconds = 0.002f,
                thudHz = 300f,
                clack = 1f,
                automaticClunk = 0.8f,
                ignitionCut = 0f,
                bang = 0f,
                engageAt = 0.85f,
            ),
            inertia = 0.6f,
            starship = true,
        )

        val all = listOf(ClassicV8, SportV8, DieselPickup, RumbleV8, VTwin, Starship, Tracer9)
    }
}
