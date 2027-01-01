# Motorklang: Aufbau und Weiterentwicklung

Die Grundlagen stammen aus Version 0.5. Der Abschnitt zur Audioausgabe beschreibt Version 0.9.9. Das Dokument beschreibt, wie M24 FakeMotor den Motorklang berechnet und wie sich der Klang mit Aufnahmen echter Motoren verbessern lässt, auch zusammen mit einer KI, die Ton versteht. Es setzt keine Kenntnis des Projekts voraus.

**Kurz gefasst:** Der Klang ist vollständig berechnet, es gibt keine Aufnahmen in der App. Jede einzelne Zündung erzeugt einen Druckimpuls. Er läuft durch die Resonanzen des Auspuffs, wird übersteuert und gefiltert. Drehzahl und Last steuern alles, ein Motor ist nur ein Satz Zahlen.

## 1. Rahmen

| Thema | Festlegung |
|---|---|
| Format | Mono, 32-Bit-Gleitkomma, Abtastrate des Handys (meist 48 kHz) |
| Ziel | Handylautsprecher. Unter etwa 200 bis 300 Hz gibt er kaum etwas wieder, den tiefen Eindruck müssen Obertöne tragen |
| Rechenzeit | auf dem Galaxy A53 im Release-Build rund 5,5 % eines Prozessorkerns, im Debug-Build je nach Motor 8 bis 12 % |
| Echtzeit | Ein eigener Thread rechnet in Blöcken von höchstens 64 Samples. Darin keine Objekte anlegen, keine Sperren, keine Dateien |
| Wiederholbarkeit | Gleiche Eingaben ergeben bitgenau gleichen Ton, der Zufall hat einen festen Startwert |

| Datei in `core/src/main/kotlin/info/meuse24/fakemotor/core` | Aufgabe |
|---|---|
| `EngineSynth.kt` | die Klangerzeugung |
| `EngineProfile.kt` | die Zahlen der Motoren |
| `EngineVoice.kt` | gemeinsame Schnittstelle der Klangerzeuger |
| `StarshipSynth.kt` | eigener Klang des Raumschiffs, siehe Abschnitt 5 |
| `ShiftSound.kt` | Schaltgeräusche |
| `TyreSqueal.kt` | Reifenquietschen bei einer Vollbremsung |
| `SoundTuning.kt` | die zehn Regler des Bildschirms „Klang“ |
| `TuningGlide.kt` | führt die Reglerwerte weich nach, für alle Klangerzeuger |
| `Noise.kt` | Zufall mit festem Startwert und Glättungsformel |
| `Filters.kt` | ein Filterbaustein (Zustandsvariablenfilter) mit Tief-, Band- und Hochpass |
| `EngineRunner.kt` | verbindet Bedienung, Fahrt und Klang, Lautstärke und Motorwechsel |
| `FreeRevEngine.kt`, `Drivetrain.kt` | liefern Drehzahl und Last im Stand und beim Fahren |

## 2. Signalweg

```
Drehzahl, Last
     │
Kurbelwelle ──► Zündung (Zylinder, Stärke, Auspuffbank)
     │              + Nachzündungen im Schub
     │              + Knall beim Schalten
     ▼
je Bank:  Druckimpuls → Ausströmrauschen → 5 Resonanzen
     │
     ▼
Summe beider Bänke → Übersteuerung (tanh) → Tiefpass (Helligkeit) → Bass
     │
     + Dieselnageln, Turbopfeifen
     ▼
Hochpass 110 Hz → Pegel nach Last → + Schaltklacken → Begrenzung (tanh) → Lautstärke
     ▼
Tonausgabe
```

## 3. Eingangsgrößen

Die Klangerzeugung bekommt nur drei Werte: Drehzahl, Last (0 bis 1) und Lautstärke. Sie werden je Sample geglättet, mit Zeitkonstanten von 4, 25 und 20 ms.

- **Leerlauf (N) im Simulator:** Hier liefert `FreeRevEngine` die Werte: Anlassen mit 220 U/min für 0,6 s, 0,3 s Hochdrehen, dann Leerlauf mit Last 0,12.
- **Beim Fahren** berechnet `Drivetrain` die Drehzahl aus Tempo und Gang, die Last aus Beschleunigung und Fahrwiderstand. Im Schub und beim Bremsen ist die Last 0. Geht es in „Live“ länger bergab, bremst der Motor: Last 0 und ein kleinerer Gang, je steiler, desto höher die Drehzahl. In „Live“ kommen Tempo und Beschleunigung aus GPS und Sensoren.
- **Prüfstand:** Hier lassen sich beide Werte in der App fest einstellen. Das ist der beste Zustand für Vergleiche mit Aufnahmen.
- **Am Drehzahlbegrenzer** springt die Last schnell zwischen 0 und einem hohen Wert.

Die Lautstärke wirkt ganz am Ende als `Regler²`. Der Standard von 60 % entspricht also 0,36 oder −8,9 dB.

## 4. Die Stufen im Einzelnen

`t` steht für den jeweiligen Klangregler: 0 bis 2, 1 ist neutral.

### 4.1 Zündfolge

Zündungen pro Sekunde beim Viertakter:

```
f = Drehzahl / 120 × Zylinderzahl
```

Beim V8 sind das 43 Hz bei 650 U/min und 413 Hz bei 6.200 U/min. Die Zündungen folgen in **genau gleichen Zeitabständen**. Fällt eine zwischen zwei Samples, wird sie anteilig verteilt, sonst klingen hohe Drehzahlen kratzig.

Stärke einer Zündung:

```
Zylinder × Schwankung × (0,65 + 0,35 × Last) × Bank
Schwankung = 1 + Zufall(−1…1) × roughness × (1,4 − Last) × t_Unruhe^2,5
```

- `cylinderStrength` macht einzelne Zylinder fest lauter oder leiser.
- `cylinderBank` ordnet jede Zündung einer von zwei Auspuffbänken zu, `bankGain` macht eine Bank leiser.
- Beim klassischen V8 zünden die Bänke ungleichmäßig (L R R L R L L R, Kreuzkurbelwelle). Zusammen mit `bankGain` entsteht daraus das Blubbern. Beim V8 Sport wechseln sie streng ab (flache Kurbelwelle), das klingt glatt.
- „Blubbern“ streckt die Abweichungen von Zylindern und Bänken vom Mittelwert, über 100 % doppelt so schnell (`2t − 1`, höchstens dreifach).

### 4.2 Druckimpuls

Zwei gleiche Tiefpässe hintereinander formen aus jeder Zündung einen Impuls `x · e^(−x)`, mit x = Zeit / τ und auf gleiche Höhe normiert:

```
τ = (0,50 − 0,28 × Last) ms × pulseLength / 2^(t_Härte − 1)
```

Unter Last ist der Impuls also kürzer und obertonreicher. Danach wird er mit Rauschen moduliert, das Ausströmgeräusch folgt damit dem Druck:

```
Druck × (1 + Zufall × (0,25 + 0,35 × Last) × t_Luftrauschen)
```

### 4.3 Auspuffresonanzen

Je Bank laufen fünf Bandpässe (Güte 2,2) parallel, dazu 45 % des Impulses direkt. Frequenzen und Stärken stehen im Profil, die zweite Bank ist um 9 % höher gestimmt.

- „Tonlage“ verschiebt alle Resonanzen um den Faktor `2^(t − 1)`, also bis zu einer Oktave.
- „Resonanz“ multipliziert die Stärken mit `t`.

Die Resonanzen hängen nicht von der Drehzahl ab. Deshalb klingt der Motor beim Hochdrehen nicht wie eine schneller abgespielte Aufnahme.

### 4.4 Übersteuerung, Helligkeit, Bass

- **Übersteuerung:** `tanh(Summe × (1,6 + 1,6 × Last) × 2^(1,5 × (t_Aggressivität − 1)))`
- **Tiefpass** (12 dB je Oktave): `(1.500 + 4.500 × Last + 1.500 × Drehzahl/Höchstdrehzahl) Hz × brightness × 2^(1,5 × (t_Helligkeit − 1))`
- **Bass:** Der Anteil unter 200 Hz wird mit `t_Bass − 1` dazugerechnet, bei neutralem Regler also gar nicht.

### 4.5 Schubgurgeln

Bei Last unter 0,06 und deutlich über Leerlauf (Beginn beim 1,7-Fachen, voll ab dem 2,7-Fachen der Leerlaufdrehzahl) kommen zusätzliche Druckstöße dazu, je nach Einstellung rund fünf Gruppen pro Sekunde mit 2 bis 8 Zündungen. Die Größe ist zufällig, `0,4 + 2,6 × Zufall²`: viele kleine ergeben Gurgeln, einzelne große ein Knallen. `afterfire` regelt die Stärke je Motor, der Diesel hat 0.

### 4.6 Diesel

- **Nageln:** Jede Zündung stößt Rauschen an, das mit 1,2 ms ausklingt und durch Bandpässe bei 1.500, 2.600 und 4.100 Hz läuft (Güte 4). Stärke `knock × (1 − 0,5 × Last) × 2^(t_Härte − 1)`: im Leerlauf deutlich, unter Last schwächer.
- **Turbolader:** Ein Sinuston von 1.800 bis 6.500 Hz mit Rauschen. Seine Drehzahl folgt der Last träge (0,45 s hoch, 0,7 s herunter), deshalb pfeift er nach dem Gaswegnehmen nach.

### 4.7 Ausgang

```
tanh(Hochpass110Hz(Klang) × (0,55 + 0,35 × Last) × 1,2 × level + Schaltklacken) × Lautstärke
```

Der Hochpass schützt den Handylautsprecher vor Anteilen, die er nur verzerren würde. `level` gleicht die Motoren untereinander an.

### 4.8 Schaltgeräusche

- **Von Hand:** zwei metallische Schläge, Gang heraus und Gang hinein. Jeder besteht aus drei Kontakten im Abstand weniger Millisekunden: gefiltertes Rauschen (Ausklingzeit `clickSeconds`) und ein kurzer dumpfer Gehäuseschlag bei `thudHz`. Sie laufen am Auspuff vorbei.
- **Automatik, Hochschalten unter Last:** Die Zündung setzt höchstens 90 ms aus (`ignitionCut`), danach folgen fünf schwächer werdende Druckstöße im Abstand von rund 11 ms durch den Auspuff (`bang`).
- **Diesel:** Statt des Knalls bläst der Turbolader ab, Rauschen um 3.200 Hz mit 90 ms Ausklingzeit (`blowOff`).

Eine frühere Fassung verwendete klingende Eigentöne und wirkte „wie Kochlöffel auf Topf“. Schläge deshalb immer aus sehr kurzen Geräuschstößen aufbauen.

### 4.9 Lebendigkeit (nur V8 Grollen)

Das Profilfeld `liveliness` schaltet zusätzliche Stufen ein. Motoren ohne dieses Feld klingen bitgenau wie zuvor, der Zufall kommt aus einem eigenen Generator.

- **Dynamik:** Statt `0,55 + 0,35 × Last` gilt `0,9 × 10^(−(1 − Last) × rangeDb / 20)`, die Übersteuerung sinkt um den Faktor `drive`.
- **Zündstreuung:** Jede Zündung weicht zufällig um `timing × (1,5 − Last)` des Zündabstands vom Takt ab, ohne dass sich die Drehzahl verstimmt.
- **Schwankungen:** Lautstärke (`wander`, geglättet, sonst zischelt sie) und Drehzahl ohne Last (`idleWander`).
- **Ansauggeräusch:** Rauschen im Takt der Zündungen, `Last²`. Ein durchgehendes Rauschen störte beim Anhören.
- „Luftrauschen“ wirkt hier mit `t^2,5` auf Ausström- und Ansauggeräusch.

## 5. Die Motoren

Der **V8 Grollen** ist nach einer Aufnahme abgestimmt (Werte in `EngineProfile.RumbleV8`): Bankfolge 01010101 mit `bankGain` 1 / 0,08. Dadurch werden die Töne beim 0,5- und 1,5-Fachen der Zündfrequenz so stark wie der Zündton. Beim klassischen V8 löschen sie sich durch die Bankfolge aus, kein Regler holt sie zurück. Beim Schalten steht ein einzelner Schlag in der Gaspause (`release`, `engageAt`, `toneHz`): Die Aufnahme zeigt 2 ms Anstieg, rund 10 ms Ausklang und den Schwerpunkt des Metalls bei 2,5 bis 4,5 kHz. Die Tabellen zeigen V8 klassisch, V8 Sport und Diesel-Pickup.

| Wert | V8 klassisch | V8 Sport | Diesel-Pickup |
|---|---|---|---|
| Leerlauf / Höchstdrehzahl | 650 / 6.200 | 950 / 8.500 | 650 / 3.200 U/min |
| Zylinder, Bankfolge | 8, 01101001 | 8, 01010101 | 6, 010101 |
| `cylinderStrength` | 1,06 0,92 1,00 1,10 0,90 1,02 0,94 1,06 | 1,05 0,94 1,00 1,07 0,93 1,03 0,96 1,02 | 1,08 0,94 1,00 1,06 0,90 1,02 |
| `bankGain` | 1 / 0,6 | 1 / 0,72 | 1 / 0,8 |
| `resonancesHz` | 130 290 620 1150 2100 | 210 480 980 1900 3300 | 115 240 480 850 1500 |
| `resonanceGains` | 0,5 0,7 1,3 1,3 0,8 | 0,4 0,7 1,3 1,4 1,0 | 0,4 0,8 1,4 1,2 0,7 |
| `roughness` | 0,12 | 0,11 | 0,13 |
| `brightness` | 1 | 1,35 | 0,7 |
| `pulseLength` | 1 | 0,8 | 1,3 |
| `level` | 1 | 1 | 1,2 |
| `afterfire` | 1 | 1,2 | 0 |
| `knock` / `turbo` | 0 / 0 | 0 / 0 | 1,4 / 1 |
| `inertia` (Trägheit beim Hochdrehen) | 1 | 0,7 | 1,8 |

| Schalten | V8 klassisch | V8 Sport | Diesel-Pickup |
|---|---|---|---|
| `clickHz` | 1500 / 3000 | 2400 / 4800 | 1000 / 2300 |
| `clickSeconds` | 0,0022 | 0,0014 | 0,003 |
| `thudHz` | 230 | 330 | 190 |
| `clack` (von Hand) | 0,9 | 1,2 | 1,1 |
| `automaticClunk` | 0,3 | 0,3 | 0,5 |
| `ignitionCut` / `bang` | 0,5 / 0,4 | 0,95 / 1 | 0 / 0 |
| `blowOff` | 0 | 0 | 0,35 |

### V-Twin

Der V-Twin (`EngineProfile.VTwin`, 850 bis 5.500 U/min, 6 Gänge, 90 PS, 400 kg mit Fahrer) bildet einen luftgekühlten 45-Grad-Motor mit einem gemeinsamen Hubzapfen nach. Er nutzt `EngineSynth` mit eigenen Feldern, für den ungleichmäßigen Zündrhythmus und die mechanischen Geräusche:

| Feld | Wert | Wirkung |
|---|---|---|
| `firingGaps` | 315/360 und 405/360 | kurze und lange Pause im Wechsel; „Blubbern“ verstärkt oder glättet sie |
| `valvetrain` | 0,16 | Ventiltickern bei 30 und 62 % des Zündabstands, kalt lauter |
| `lowCutHz` | 55 statt 110 | lässt den Tiefbass fürs Autoradio durch |
| `firstGear` in `ShiftCharacter` | 1,3 | Schlag beim Einlegen des ersten Gangs, 1,2 s nach dem Anspringen oder beim ersten Gasgeben |

Die Hüllkurve im Leerlauf wiederholt sich messbar nach 315, 405 und 720 Grad, nicht nach 360 (`vTwinFiresUnevenly`).

### Yamaha Tracer 9 GT+

Das Profil `EngineProfile.Tracer9` orientiert sich am [CP3 mit 890 cm³ und 119 PS](https://cdn2.yamaha-motor.eu/prod/product-assets/2025/MT09ATRDXCS/Factsheets/2025-MT09ATRDXCS_en.pdf). Alle drei Zylinder speisen denselben Sammler. Bei 10.000 U/min ergeben die gleichmäßigen 240° Zündabstand einen Grundton von 250 Hz. Unter Last tritt das Ansauggeräusch hervor. Die Automatik schaltet mit kurzer Zündunterbrechung durch sechs Gänge.

Drehzahlbereich (1.200 bis 10.800 U/min), Gewicht mit Fahrer (320 kg), Fahrwiderstände, Temperatur und Klang sind Modellannahmen.

### Raumschiff

Das Raumschiff (`EngineProfile.Starship`, 1.700 bis 10.000 U/min, 6 Gänge, 800 PS) hat keine Zündungen und nutzt `StarshipSynth` statt `EngineSynth`. Drehzahl, Last, Getriebe, Regler und Kaltlauf kommen wie bei den anderen Motoren an.

| Schicht | Aufbau | Regler |
|---|---|---|
| Reaktor | drei verstimmte Sägezähne (71 bis 420 Hz) und eine Quinte, drei Resonanzen öffnen sich mit Last und Drehzahl | Tonlage, Unruhe (Verstimmung), Resonanz |
| Inverter | Ton beim 7-Fachen des Grundtons, ein zweiter bei 5.200 Hz minus dem 9-Fachen fällt ihm entgegen | Härte |
| Warpfeld | Lautstärke pulsiert mit 2 bis 10 Hz | Blubbern |
| Plasma | Rauschen unter Last | Luftrauschen |
| Rückspeisung | Flirren mit 17 Hz ohne Last | Schubgurgeln |

Beim Schalten bricht die Energie ein, ein Ton stürzt von 3.400 Hz ab (beim Herunterschalten steigt er), und beim Einrasten folgen ein Schlag und ein kurzer Kraftschub. `clack`, `automaticClunk` und `engageAt` aus `ShiftCharacter` gelten, die übrigen Schaltwerte nicht. Kalt flackert der Reaktor.

Die Werte sind nach Gehör und Überlegung gewählt, **nicht an echten Motoren gemessen**.

## 6. Klangregler in Profilwerte umrechnen

Zehn Eigenschaften lassen sich in der App unter „Klang“ ohne neuen Build ausprobieren. Eine gute Einstellung `t` (150 % = 1,5) wird so zum festen Wert im Profil:

| Regler | Neuer Profilwert |
|---|---|
| Tonlage | `resonancesHz × 2^(t − 1)` |
| Blubbern | Abweichung vom Mittel strecken, mit b = t bis 100 %, darüber b = 2t − 1: `cylinderStrength = 1 + (alt − 1) × b`, `bankGain = Mittel + (alt − Mittel) × b` |
| Schubgurgeln | `afterfire × t` |
| Unruhe | `roughness × t^2,5` |
| Härte | `pulseLength / 2^(t − 1)`, beim Diesel zusätzlich `knock × 2^(t − 1)` |
| Helligkeit | `brightness × 2^(1,5 × (t − 1))` |
| Resonanz | `resonanceGains × t` |
| Bass, Aggressivität, Luftrauschen | kein Feld im Profil, dafür wäre ein neues nötig (beim Turbopfeifen: `turbo × t`) |

Danach gehört der Regler zurück auf 100 %, sonst wirkt die Änderung doppelt.

## 7. Hörproben und Messwerte

```
.\gradlew :core:renderWav
```

schreibt je Motor zwölf Dateien nach `core\build\wav` (mono, 48 kHz, 16 Bit, volle Lautstärke):

| Datei | Inhalt |
|---|---|
| `1-leerlauf` | Anlassen, dann Leerlauf (6 s) |
| `2-gasstoesse` | Gasstöße bei 2 und 3,5 s, Vollgas von 5,5 bis 8 s, Abstellen bei 9 s |
| `3-volllast-und-schub` | bis 8 s Hochdrehen mit Last 1, danach Auslaufen mit Last 0 |
| `4-fahrt-…` | die fünf fertigen Fahrten |
| `5-schalten-automatik` | Vollgas bis 11 s, dann Bremsen |
| `6-schalten-von-hand` | hoch bei 3, 4,5, 6,5 und 8,5 s, herunter bei 11,5, 12,5 und 13,5 s |
| `7-kaltstart` | kalter Motor (Kälte 0,8), Gasstoß bei 7 s |
| `8-bremsen` | Vollbremsung ab 6,3 s, sanfte Bremsung ab 16,3 s |

In `3-volllast-und-schub` ist die Drehzahl zu jedem Zeitpunkt bekannt, mit k = Höchstdrehzahl / 6.200 (klassisch 1, Sport 1,371, Diesel 0,516):

```
1 bis 8 s:    Drehzahl = k × (1.000 + 740 × (Zeit − 1))
8 bis 14 s:   Drehzahl = k × (6.200 − 900 × (Zeit − 8)), mindestens Leerlauf
```

Gemessen am 26.12.2026. Die Bänder zeigen den Anteil der Energie in Prozent, der Schwerpunkt ist die mittlere Frequenz nach Energie:

| Zustand | Pegel (RMS) | Schwerpunkt | < 150 Hz | 150–500 | 500–2.000 | > 2.000 |
|---|---|---|---|---|---|---|
| Klassisch, Leerlauf | −20,6 dBFS | 359 Hz | 18 | 59 | 23 | 0 |
| Klassisch, Volllast 3.100 | −8,3 | 663 | 0 | 26 | 70 | 3 |
| Klassisch, Volllast 5.890 | −6,5 | 807 | 1 | 39 | 56 | 4 |
| Klassisch, Schub 3.100 | −14,1 | 376 | 4 | 71 | 24 | 1 |
| Sport, Leerlauf | −19,9 | 476 | 7 | 59 | 33 | 1 |
| Sport, Volllast 4.250 | −8,6 | 956 | 1 | 13 | 81 | 6 |
| Sport, Volllast 8.075 | −5,7 | 975 | 1 | 1 | 92 | 7 |
| Sport, Schub 4.250 | −14,5 | 541 | 3 | 52 | 43 | 2 |
| Diesel, Leerlauf | −18,6 | 571 | 16 | 70 | 8 | 6 |
| Diesel, Volllast 1.600 | −9,5 | 545 | 2 | 73 | 22 | 3 |
| Diesel, Volllast 3.040 | −7,1 | 660 | 3 | 73 | 20 | 3 |
| Diesel, Schub 1.600 | −16,1 | 791 | 7 | 75 | 7 | 12 |

Das Blubbern des klassischen V8 zeigt sich in den Tönen zwischen den Vielfachen der Zündfrequenz. Im Leerlauf liegen sie 17 dB oder mehr unter dem stärksten Ton.

## 8. Was das Modell vereinfacht

Diese Punkte folgen aus dem Code. Wie viel sie zum künstlichen Eindruck beitragen, ist eine Vermutung; genau das sollen die Vergleiche mit Aufnahmen klären.

| Vereinfachung | Möglicher Höreindruck | Ansatz |
|---|---|---|
| Leerlaufdrehzahl ist völlig konstant | „Standbild“, zu regelmäßig | Drehzahl langsam und leicht zufällig schwanken lassen |
| Zündabstände sind exakt gleich, nur die Stärke schwankt | maschinenhaft | kleine zeitliche Streuung je Zündung, im Leerlauf mehr |
| Bänke unterscheiden sich nur in Stärke und 9 % Stimmung | schwaches Blubbern beim klassischen V8 | Laufzeiten je Zylinder oder Bank |
| Resonanzen sind einfache Bandpässe, ohne Laufzeit und Reflexion | wenig „Rohr“ und Tiefe | kurze Verzögerungsleitung mit Rückführung je Bank |
| Impulsform hängt nur von der Last ab | ähnlicher Charakter über alle Drehzahlen | Impulslänge zusätzlich an die Drehzahl koppeln |
| Kein eigenes Ansauggeräusch | wenig Brüllen bei Vollgas | zweiter Weg mit eigener Resonanz, stark lastabhängig |
| Keine Geräusche von Ventiltrieb, Riemen und Lüfter | Leerlauf wirkt leer | leises, drehzahlgleiches Ticken und Rauschen |
| Anlasser ist nur der langsam drehende Motor | Start unecht | eigenes Anlassergeräusch |
| Übersteuerung ohne erhöhte Abtastrate | mögliche unharmonische Töne bei hoher Drehzahl | nur diese Stufe doppelt abtasten |
| Mono, ohne Raum | trocken | für den Handylautsprecher vermutlich unwichtig |

### Reifenquietschen

`TyreSqueal` mischt sich erst nach dem Motor dazu; ohne Schlupf bleibt der Ton bitgenau unverändert. Zwei leicht verstimmte Töne (720 Hz im Stand bis 1.150 Hz ab 108 km/h, mit zwei Obertönen) schwanken unabhängig in Höhe und Stärke, dazu Rauschen beim 1,9-Fachen der Tonhöhe. Es beginnt ab 80 % der Bremskraft. Hörprobe: `8-bremsen` (Vollbremsung ab 6,3 s, sanfte Bremsung ab 16,3 s).

### Kalter Motor

`setColdness` (0 warm bis 1 strenger Frost, aus der Motortemperatur) verändert nur den kalten Motor, warm bleibt der Klang bitgenau gleich. Alles außer dem Nageln tritt mit der Last zurück:

- Zündungen schwanken zusätzlich mit 18 % Streuung, bei strengem Frost kommt im Leerlauf etwa jede 25. nur mit 30 % Stärke
- die Drehzahl wandert langsam um rund 1,5 %, dazu bis zu 40 % höherer Leerlauf (`FAST_IDLE` in `EngineRunner.kt`)
- der Diesel nagelt bis zu 50 % lauter

Hörprobe: `7-kaltstart` (Kälte 0,8, Gasstoß bei 7 s).

## 9. Vom Höreindruck zum Wert

| Eindruck gegenüber der Aufnahme | Zuerst versuchen |
|---|---|
| zu dünn, zu klein | Tonlage herunter, untere `resonanceGains` hoch |
| zu dumpf / zu grell | `brightness`, obere `resonanceGains` |
| zu gleichmäßig | `roughness`, `cylinderStrength`, dann Abschnitt 8 |
| zu wenig Blubbern | `bankGain` weiter spreizen |
| summt wie ein Synthesizer | `roughness` und Luftrauschen hoch, Resonanz herunter |
| scheppert, klingt hohl | Resonanz herunter, `resonancesHz` ungleichmäßiger verteilen |
| Lastwechsel kaum hörbar | Lastanteile in Impulslänge, Übersteuerung und Tiefpass |
| Diesel nagelt zu hell oder zu tief | `KNOCK_HZ` und Ausklingzeit in `EngineSynth.kt` |
| Tonhöhe falsch | nicht der Klang: Zylinderzahl und Drehzahl der Aufnahme prüfen |

## 10. Mit einer multimodalen KI verbessern

### Aufnahmen vorbereiten

- Zu jedem Motor möglichst getrennte Aufnahmen: Leerlauf warm, konstante mittlere Drehzahl, Hochdrehen, Volllast, Schub, Schalten.
- Unkomprimiert (WAV, 48 kHz), ohne automatische Pegelregelung, nicht übersteuert. Motor, Drehzahl, Last und Mikrofonposition notieren: Am Auspuff, im Innenraum und im Motorraum klingt derselbe Motor völlig verschieden. Für einen Vergleich eine Position wählen und dabei bleiben.
- Fehlt die Drehzahl, hilft die Zündfrequenz: `Drehzahl = 120 × f / Zylinderzahl`. Vorsicht, der stärkste Ton ist oft ein Vielfaches davon.
- Eigene Aufnahmen sind am einfachsten. Bei fremden vorher prüfen, ob sie so verwendet und hochgeladen werden dürfen. Stimmen herausschneiden.
- Die Aufnahmen dienen nur als Vergleich. In die App und ins Git gehören sie nicht, ein passender Platz ist `ablage`.

### Fair vergleichen

1. Gleicher Zustand und gleiche Drehzahl, je 3 bis 5 Sekunden.
2. Auf gleiche Lautheit bringen, sonst gewinnt fast immer das lautere Beispiel.
3. Beide Dateien gleich filtern: Hochpass 110 Hz wie in der App. Für den Eindruck am Handy zusätzlich über den Handylautsprecher anhören.
4. Spektrogramme und Messwerte mitgeben. Manche KI verarbeitet Ton nur mit verringerter Abtastrate, feine Höhen hört sie dann nicht.
5. Eine Kontrolle einbauen: zweimal dieselbe Datei als „A“ und „B“. Beschreibt die KI Unterschiede, sind auch ihre übrigen Urteile mit Vorsicht zu nehmen.

### Ablauf

1. Einen Motor und einen Zustand wählen, am besten den klassischen V8 im Leerlauf.
2. KI vergleichen lassen und höchstens drei Änderungen verlangen.
3. Regler, die es in der App gibt, zuerst dort ausprobieren. Alles andere im Code ändern.
4. `.\gradlew :core:test :core:renderWav` ausführen, neue Hörproben vergleichen.
5. Am Handy anhören. Was besser klingt, entscheidet der Mensch.
6. Wert, Grund und Eindruck notieren, dann erst der nächste Zustand.

Mitgeben: dieses Dokument, `EngineSynth.kt`, `EngineProfile.kt`, bei Bedarf `ShiftSound.kt`, die Aufnahme und die passende Hörprobe.

### Vorlage für die Anfrage

```
Du hilfst, einen berechneten Motorklang einem echten Motor anzunähern.
Lies zuerst motorklang.md. Der Klang bleibt vollständig berechnet, ohne Aufnahmen.

Referenz: <Datei>, <Motor>, <Drehzahl> U/min, <Last>, Mikrofon <Position>
Hörprobe: <Datei>, gleicher Zustand, gleiche Lautheit
Wiedergabe: Handylautsprecher, unter 200 Hz kaum hörbar

1. Beschreibe getrennt, was du in beiden Dateien hörst: Grundcharakter,
   Regelmäßigkeit, Obertöne, Rauschen, Nachklang, Lastgefühl.
2. Nenne die drei Unterschiede, die am meisten stören, mit Zeitstellen.
   Trenne Gehörtes von Vermutetem. Sage, was du nicht beurteilen kannst.
3. Schlage höchstens drei Änderungen vor, die wichtigste zuerst:
   Parameter oder Stufe | alter Wert | neuer Wert | erwartete Wirkung
   Bevorzuge vorhandene Werte. Neue Stufen nur, wenn Werte nicht reichen,
   dann mit Formel und geschätztem Rechenaufwand.
4. Nenne zu jeder Änderung, woran wir hören oder messen, ob sie geholfen hat
   und bei welcher Drehzahl oder Last sie schaden könnte.
```

## 11. Regeln für Änderungen

- **Echtzeit:** Im Audio-Thread nichts anlegen und nicht warten. Filter und Exponentialfunktionen nur alle 32 Samples neu berechnen, nicht je Sample.
- **Kein Knacken:** Neue Größen gleiten lassen, nie springen.
- **Neutral bleibt neutral:** Bei 100 % muss jeder Regler genau den Klang des Profils ergeben.
- **`id` der Motoren nie ändern,** daran hängen gespeicherte Einstellungen.
- **Andere Motoren schützen:** Vor der Änderung Prüfsummen der Hörproben sichern. Danach dürfen sich nur die Dateien des bearbeiteten Motors unterscheiden. Neue Zufallszahlen in `EngineSynth` verschieben den Zufall aller Motoren, dafür einen eigenen Generator verwenden.
- **Keine Markennamen** und keine Aufnahmen echter Fahrzeuge in der App.

`:core:test` prüft unter anderem:

| Prüfung | Grenze |
|---|---|
| Tonhöhe folgt der Drehzahl | Zündton mehr als 10-mal so stark wie die Lücken zwischen den Motorordnungen |
| Handylautsprecher | über 450 Hz mindestens 45 % des Effektivwerts, in vier Zuständen je Motor |
| Volllast gegen Schub, gleiche Drehzahl | mindestens 1,3-mal so laut; ohne Diesel auch 1,2-mal so hell |
| Übersteuerung | jeder Wert unter 1, auch wenn alle Regler auf 0 oder 200 % stehen |
| Knacken | größter Sprung höchstens 15 bis 20 % über dem des gleichmäßig laufenden Motors |
| Jeder Regler | verändert den Klang um mindestens 10 % |
| Schaltschläge | nach 25 ms vorbei, keine herausstechende Tonhöhe |
| Rechenzeit | unter 20 % der Echtzeit auf dem Rechner |

Eine zeitliche Streuung der Zündungen kann die Prüfung der Tonhöhe verletzen. Dann bewusst entscheiden, ob die Grenze noch passt, und sie nicht einfach lockern.

## Audioausgabe ab 0.9.9

`EngineAudio.stream` wählt zuerst das Ausgabegerät. Bei Android Auto bestimmt das System die Route. `startPrimed` füllt vor der Wiedergabe bis zu vier Ausgabeblöcke mit Motorsignal. Die tatsächliche Blockgröße gibt das Gerät vor. Auf dem Galaxy A53 ergeben vier Blöcke mit je 192 Frames bei 48 kHz eine Pufferdauer von 16 ms.

Nimmt Android vor dem Start nur einen Teil an, beginnt die Wiedergabe und `writeFully` überträgt den Rest. Bei einem Unterlauf fordert die App einen weiteren Block an. Die Pufferdauer ist nur ein Teil der hörbaren Verzögerung. Siehe [Messung vor und nach der Änderung](performance-0.9.9-a53.md).
