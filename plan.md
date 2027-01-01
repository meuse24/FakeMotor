# M24 FakeMotor: Plan und Stand

Stand: 27.12.2026, Version 0.9

## Aktueller Stand

| Schritt | Status |
|---|---|
| M1 Projektgerüst | erledigt |
| M2 Klang zuerst | technisch auf dem Galaxy A53 geprüft, Hörurteil und Bluetooth-Test fehlen |
| M3 Virtuelles Auto und Sensoren | erledigt |
| M4 Von der Bewegung zur Drehzahl | erledigt, Höreindruck beim Fahren steht aus |
| M5 Bedienung und Einstellungen | erledigt |
| M6 Weitere Profile und Hörtest | V8 Sport, Diesel-Pickup, Schaltgeräusche und Leistungsregler eingebaut, Dauerlauf bestanden; Hörtest mit Bekannten fehlt |
| M7 Phase 2: Kette für fremde Sensorquellen öffnen | erledigt |
| M8 Phase 2: GPS und Aufzeichnung | erledigt |
| M9 Phase 2: Messfahrt und Abspielen | erledigt |
| M10 Phase 2: Beschleunigungssensor und Gyroskop | eingebaut und an der Messfahrt geprüft; Probefahrt fehlt |
| M11 Phase 2: Alltagsbetrieb | eingebaut und am Schreibtisch auf dem A53 geprüft; Probefahrt fehlt |

**Das geht schon**
- V8-Klang in Echtzeit, vollständig künstlich erzeugt. Erster Höreindruck im Emulator: „klingt gut“.
- Fünfter Motor „Raumschiff“ (bis 10.000 U/min, 6 Gänge) mit eigener Klangerzeugung `StarshipSynth`; Getriebe, Regler, Kaltlauf und Motorbremse unverändert. Klang am 27.12.2026 vom Nutzer für gut befunden
- Sechster Motor „V-Twin“ (bis 5.500 U/min, 6 Gänge): ungleicher Zündabstand 315/405 Grad, Ventiltickern, Tiefbass und Klonk des ersten Gangs. Klang am 27.12.2026 vom Nutzer für gut befunden
- Vier weitere Verbrenner: V8 klassisch, V8 Sport (bis 8.500 U/min, 7 Gänge), Diesel-Pickup (bis 3.200 U/min, 6 Gänge, Nageln und Turbopfeifen) und V8 Grollen (bis 6.300 U/min, 6 Gänge, nach einer Aufnahme abgestimmt). Der Wechsel geht auch während der Fahrt.
- Schaltgeräusche: metallisches Klack-Klack beim Schalten von Hand, Zündunterbrechung mit Knall in der Automatik, beim Diesel Abblasen des Turboladers
- Leistung je Motor einstellbar (50–1.000 PS, mit Anzeige der Zeit von 0 auf 100 km/h). Gewicht, Traktion und Höchsttempo gehören zum Motorprofil. Am Drehzahlbegrenzer wird das Auto beim Schalten von Hand nicht mehr schneller.
- Virtuelles Auto mit Gas und Bremse: Beschleunigung, 6 bis 8 Gänge je Motor, Kickdown, Zwischengas, Fahrzustände
- Fünf fertige Fahrten: Stadtverkehr, Vollgas, Landstraße, Autobahn, Tunnel ohne GPS. Sie schalten immer automatisch.
- Zweisprachig: Deutsch, wenn das Handy auf Deutsch eingestellt ist, bei allen anderen Sprachen Englisch
- Motor starten und abstellen, Gaspedal für den Motor im Stand, Drehzahlbegrenzer, Drehzahl und Last von Hand
- Bildschirme „Fahren“, „Klang“, „Setup“ (Einstellungen) und „Diagnose“, dazu „Info“ mit Kurzanleitung, Credits und Technik
- Oberfläche im Rennsport-Stil: runder Drehzahlmesser mit rotem Bereich je Motor, Schaltlichter, Metallpedale, Segmentregler. Alles ist gezeichnet; Bilddateien gibt es nur für die Motoren in Android Auto.
- Kurzer Startbildschirm (1,3 s, Antippen überspringt ihn) mit M24-Logo, gezeichnet in `Logo.kt`; das App-Symbol zeigt denselben Schriftzug
- Titelsong „Null Zylinder, voll Karacho“, auf Englisch „Zero Cylinders, Full Throttle“ (mit Suno erstellt) in Schleife, solange der Motor aus, die App im Vordergrund und das Handy nicht mit Android Auto verbunden ist. Ab Werk an, abschaltbar im Setup.
- Zehn Klangregler, auf kleinen Bildschirmen mit Scrollen. Werte bleiben für jeden Motor getrennt gespeichert
- Einstellungen für Motor, Leistung, Fahrstil, manuelles Schalten, Schaltruck, Schaltgeräusche, Ansprechverhalten, Bremsschwelle, Sensorfehler und Tonverzögerung, alle gespeichert
- Beim Loslassen der Regler „Schaltruck“ und „Schaltgeräusche“ ist ein Probe-Gangwechsel zu hören, auch bei ausgeschaltetem Motor
- Diagnose mit Zeitverläufen der letzten 30 Sekunden: Tempo (wahr und geschätzt), Beschleunigung, Drehzahl, Last, Gang, Fahrzustand. Die Aufzeichnung läuft auf allen Bildschirmen mit; Antippen oder Ziehen hält an und zeigt die Werte zu diesem Zeitpunkt.
- Auswahl der Tonausgabe, Standard ist der Handylautsprecher. Im Auto über dessen Anlage gehört, das funktioniert. Verzögerung noch nicht beurteilt.
- 71 automatische Tests in `:core`, alle bestanden
- 22 Gerätetests in `:app` (Zwei-Finger-Schalten, Speichern der Einstellungen, leiser bei Navigationsansagen, Sprachwahl, Android Auto, zweites Öffnen, Audiofehler), am 27.12.2026 im Emulator und auf dem S10e bestanden (dort auch mit dem Release-Build)
- Betriebsart „Live“: Der Motor folgt GPS, Beschleunigungssensor und Gyroskop und schaltet immer selbst. Das Handy darf beliebig, muss aber fest sitzen. Auf Wunsch schreibt die App alle Sensorwerte in eine Datei (ab Werk aus).
- Motor- und Außentemperatur, klein neben dem Drehzahlmesser (Abschnitt 4.6). Ein kalter Motor läuft unruhiger und mit höherem Leerlauf.
- Echte Fahrten laufen bei ausgeschaltetem Bildschirm und neben anderen Apps weiter. Bei Navigationsansagen wird der Motor leiser, bei Anrufen stumm.

**Das fehlt noch**
- Probefahrt mit M10 und M11
- Hörtest mit Bekannten; Version 0.5 dafür ist gebaut

**Erkenntnisse**
- Die erste Klangversion hatte im Leerlauf rund 95 % der Energie unter 300 Hz und wäre auf einem Handylautsprecher kaum hörbar gewesen. Sie bekam mehr Obertöne; ein Test sichert das ab.
- Galaxy A53 (Android 16): Die Klangberechnung braucht rund 7 % eines Prozessorkerns. Der Audiopuffer liegt bei 12–28 ms, die Ausgabe läuft über den Handylautsprecher.
- 32 Sekunden Stadtverkehr liefen auf dem A53 ohne Aussetzer. Bei Bedienung mit Bildschirmwechseln und Screenshots wurden einmal 4 gezählt.
- Dauerlauf auf dem A53 am 26.12.2026: 15 Minuten Stadtverkehr (stumm, je 5 Minuten pro Motor) ohne Absturz, 1 Aussetzer, Puffer 12–16 ms, Akku konstant bei 35 °C. Klangberechnung im Debug-Build: V8 klassisch 8–9 %, V8 Sport 9–10 %, Diesel 11–12 % eines Kerns.
- Diagnose auf dem A53: Seltener neu zu zeichnen senkt die Last der ganzen App von rund 168 % auf 73 % eines Kerns. Scrollen ist mit 19–20 ms je Bild etwa gleich geblieben.
- Release-APK 0.4 am 26.12.2026 auf dem A53 geprüft (stumm): alle 4 Gerätetests zweimal bestanden, Titelsong in allen Zuständen richtig, kein Absturz.
- Release-APK 0.5 am 27.12.2026: alle 6 Gerätetests auf dem A53 bestanden. Im Emulator Update von 0.4 und „Live“ mit simuliertem GPS geprüft. `TwoFingerShiftTest` scheitert im Emulator weiterhin.
- Der Emulator zählt beim Motorstart rund 75 Audio-Aussetzer, der A53 nicht. Am 26.12.2026 lief er zudem so langsam, dass `TwoFingerShiftTest` dort mit alter und neuer Oberfläche scheiterte.
- Neue Oberfläche auf dem A53 (Debug-Build): „Fahren“ mit 61 Bildern pro Sekunde ohne Ruckler, im Median 14 ms je Bild (vorher 17–20 ms).
- Ein Release-Build braucht deutlich weniger als ein Debug-Build (Diagnose 46 statt 73 %, Klangberechnung 5,5 statt 11,7 % eines Kerns). Bekannte bekommen daher einen Release-Build. Mit der neuen Oberfläche auf dem A53: „Fahren“ mit 61 Bildern pro Sekunde, im Median 12 ms je Bild, ohne Ruckler.
- Das geschätzte Tempo weicht in allen simulierten Fahrten im Mittel um rund 0,5 km/h vom wahren ab (größter Einzelwert in der ausgewerteten Stichprobe: 1,8 km/h), auch bei 2 s GPS-Verzögerung. Jeder GPS-Wert wird dafür mit der Schätzung zum Messzeitpunkt verglichen. Echte Fahrten sind ungenauer: auf der Messfahrt im Mittel 1,3 km/h gegenüber dem um 0,5 s vorgezogenen GPS-Tempo.
- Der klassische V8 klingt abseits von Gangwechseln bitgenau wie vor dem Einbau der neuen Motoren (Vergleich der Hörproben).
- Schaltgeräusche dürfen nicht aus klingenden Eigentönen bestehen: Die erste Fassung klang „wie Kochlöffel auf Topf“. Trocken wird es mit Geräuschstößen von wenigen Millisekunden; ein Test begrenzt Nachklang und Tonhöhe.
- Alle Motoren teilten sich anfangs dasselbe schwache Auto (4,5 m/s²), deshalb wirkte der V8 Sport träge. Bei fester Traktion bringen zusätzliche PS kaum etwas, daher wächst sie oberhalb der Werksleistung mit.
- Der Diesel hat keine Nachzündungen im Schub, der Regler „Schubgurgeln“ ist bei ihm gesperrt. „Härte“ verstärkt bei ihm auch das Nageln, „Luftrauschen“ das Turbopfeifen.
- Tempo allein aus GPS (1 Wert pro Sekunde, 0,3 s alt, simuliert): im Mittel 1,0 bis 1,5 km/h Abweichung, bei plötzlichem Vollgas oder Bremsen kurz bis gut 20 km/h. Mit Beschleunigungssensor reagiert der Motor seit M10 deutlich schneller.
- Aufzeichnung auf dem A53: rund 42 MB pro Stunde bei 50 Werten pro Sekunde und vier Sensoren. Einen Luftdrucksensor hat es nicht, Steigungen kommen deshalb aus der Lage.

- V8 Grollen: Aus vier Hörproben wählte der Nutzer Variante 3b; ein durchgehendes Ansauggeräusch störte als Rauschen. Vergleichsmaterial liegt nur lokal in `klangvergleich`. Die drei anderen Motoren blieben bitgenau gleich.

- Temperaturen und Kaltlauf am 27.12.2026 im Emulator geprüft: Abruf, Betrieb ohne Netz, Hintergrund, Querformat, Auskühlen über einen App-Neustart. Alle 40 Hörproben des warmen Motors blieben bitgenau gleich. Auf dem A53 installiert und vom Nutzer freigegeben, dort noch nicht gefahren.
- `TwoFingerShiftTest` scheiterte im Emulator und am 27.12.2026 auch auf dem A53, obwohl die App richtig arbeitete: Die Test-Schnittstelle lieferte veraltete Beschreibungen („Gas ▲“ statt „Gas 90 %“). Der Test fragt die Werte jetzt frisch ab; danach alle 6 Gerätetests auf dem A53 bestanden. Er fährt seither immer mit dem V8 klassisch ab Werk, denn mit 50 PS reicht das Tempo nicht für den 3. Gang (Release-Build mit Einheiten, Gassperre, Schaltwahl und Besonderheiten auf der Info-Seite).

- Zweites Handy am 27.12.2026: Galaxy S10e (Android 12, 1080 × 2280) mit Release-APK 0.7. Alle 6 Gerätetests bestanden, kein Absturz, Raumschiff bei Vollgas ohne Aussetzer, Puffer 12 ms. Klang und Außentemperatur vom Nutzer für gut befunden. Es hat einen Luftdrucksensor, der A53 nicht. Testfahrt mit „Live“ siehe dritte Messfahrt.

**Offene Punkte**
- V8 Grollen samt neuem Schaltschlag am A53 und auf der Probefahrt beurteilen. Gefällt der Schlag, auf die anderen Motoren übertragen?
- Reifenquietschen anhören (`8-bremsen.wav` oder Vollbremsung in der App): Lautstärke und Tonhöhe stehen in `TyreSqueal`.
- Kaltlauf anhören (`7-kaltstart.wav` oder ein kalter Start in der App): Ist er zu stark oder zu schwach? Stellwerte: `COLD_…` in `EngineSynth`, `FAST_IDLE` in `EngineRunner`.
- Vor einer Veröffentlichung im Play Store: Der ungefähre Standort geht an Open-Meteo und gehört in die Angaben zur Datensicherheit und in die Datenschutzerklärung. Am 30.12.2026 stand im Store noch „Keine Daten erhoben“, das ist zu korrigieren. Der kostenlose Zugang gilt nur für nicht kommerzielle Nutzung.
- Nächster Schritt: Probefahrt mit M10 und M11.
- Version 0.5 an Bekannte geben und Rückmeldungen zum Klang sammeln (M6). Auf dem A53 liegt der Release-Build 0.5: Vor einem Wechsel zum Debug-Build Aufzeichnungen auslesen, dann deinstallieren.
- Titelsong anhören: Lautstärke im Vergleich zum Motor, Blenden, Übergang der Schleife. Ungetestet: Anruf, fremde Musik und die Pause beim Probe-Gangwechsel.
- Den Handylautsprecher bei verbundenem Bluetooth prüfen.
- Oberfläche noch nicht angesehen: Querformat mit großer Schrift und die Anzeige von Fehlermeldungen.
- Klangideen, noch nicht als Profil bestätigt: Auspuff-Tonlage 13 %, Blubbern 181 %, Unruhe 200 %, Härte 197 % oder Schubgurgeln 195 %, Resonanz 126 %, Blubbern 112 %, jeweils übrige Regler 100 %.

Bauen, testen und weitergeben: [README.md](README.md). Vorgaben für die Oberfläche: [docs/oberflaeche.md](docs/oberflaeche.md). Aufbau des Motorklangs und Vergleich mit echten Aufnahmen: [docs/motorklang.md](docs/motorklang.md).

## 1. Ziel

Eine Android-App erzeugt aus der Fahrzeugbewegung ein glaubwürdiges Motorgeräusch mit Drehzahl, Last und Schaltvorgängen.

Phase 1 lief **ohne echte Sensoren**, Phase 2 ergänzt sie (Abschnitt 9). In der Simulation liefert ein virtuelles Auto GPS- und Beschleunigungsdaten. So lassen sich Klang, Schaltverhalten und Einstellungen am Schreibtisch entwickeln und beurteilen.

**Der Prototyp soll zwei Fragen beantworten:**

1. Klingt das überzeugend genug, dass deine Bekannten es im Auto ausprobieren wollen?
2. Bleibt es überzeugend, wenn die Daten so ungenau und verzögert sind wie bei einem echten Handy?

### Im Umfang

- Simulierte Sensoren mit Gas, Bremse und fertigen Fahrszenarien
- Berechnung von Geschwindigkeit, Gang, Drehzahl und Motorlast
- Motorklang in Echtzeit, zuerst ein V8
- Bedienbare Einstellungen, die gespeichert bleiben
- Seit Phase 2: echte Sensoren, Aufzeichnung und Hintergrundbetrieb

- Optionale OBD2-Livedaten ab 0.9.4 (Beta). Der aktuelle Entwicklungsstand unterstützt Bluetooth Classic und BLE, automatische Profilprüfung und Übernahme sowie teilbare Diagnose. Live nutzt die gespeicherte Verbindung und bei fehlenden Werten die Handyberechnung.
- [ ] BLE am Vgate iCar Pro 2S prüfen und mit Classic vergleichen. Verbindung, Messintervalle, Abbruch, Wiederverbindung und Rückfall auf das Handy protokollieren.
- [x] Sensortest vor dem ersten Einsatz am Auto erweitert: drei Verbindungsversuche (zuletzt ungesichert), `ATTP` statt `ATSP`, 600 ms Wartezeit, teilbare Analyse mit Bewertung und Befehlsprotokoll.
- [x] Erster Test am Elroq 85 am 31.12.2026 im Stand: Bluetooth Classic verbindet beim ersten Versuch, BLE ist nicht nötig. Tempo über 22F40D (17FC007B), Pedal über 22F449 (746), losgelassen 37/255. Profil OBD2 und 22F45A liefern nichts. Eine Runde dauerte rund 1,5 s, weil der Adapter nach jeder Antwort die volle Wartezeit abwartete. Danach Anzahl der Antworten an die Abfrage angehängt (`22F40D1`).
- [x] Vollgas-Abgleich (`pedalFull`): 10 s Messung, der zweithöchste Rohwert gilt als 100 %.
- [x] Zweiter Standtest am 31.12.2026 um 12:03 Uhr. Erwartete Runde 365 ms, 70 Antworten ohne Fehler, Pedalbereich 37–201. Standtest auf die bestätigten Abfragen und den unvollständigen Batteriestrom gekürzt. OBD2-Zeilen in Fahrtaufzeichnung und Diagnoseexport ergänzt.
- [x] Zwei Fahrten am 31.12.2026 ausgewertet. Bei der zweiten Fahrt 424 gültige Werte für Tempo und ebenso viele für Pedal. Drehmoment und Drehzahl blieben bis zum Ende verfügbar. Drehzahl, Lenkung und Spannung bleiben im Standtest, während der Fahrt liegt der Schwerpunkt auf Pedal, Tempo und Drehmoment.
- [x] 0.9.6 schnellerer Bremsbeginn mit und ohne Adapter. Vergleich der Aufnahme vom 31.12.2026 um 13:50 Uhr mit Classic V8 und Standardeinstellungen. Bei gleicher Schaltzahl im Median 240 ms früher heruntergeschaltet, nur mit Handysensoren 230 ms. Negatives Drehmoment ist nur ein zusätzlicher Hinweis.
- [x] 0.9.7 nach der Testfahrt um 14:08 Uhr wieder mit Brems- und Schaltlogik von 0.9.5. Drehmoment nur zur Aufzeichnung. OBD2 bleibt optional.
- [ ] Fahren bei GPS-Ausfall am Fahrzeug und Flusssteuerung im Stand prüfen.
- [ ] Elroq 85 Modelljahr 2027 mit Vgate iCar Pro 2S prüfen. Zeiten, Nullpunkt, Pedalverlauf und Verbindung mit Android Auto vergleichen.
- [ ] Vor der Play-Veröffentlichung unter „App-Inhalte“ den Diensttyp `connectedDevice` für die laufende Bluetooth-Verbindung erklären. Im Video Adapterauswahl, Start in Live, Fahrt im Hintergrund und Stoppen über die Benachrichtigung zeigen. [Play-Console-Hilfe](https://support.google.com/googleplay/android-developer/answer/13392821?hl=de)

### Nicht im Umfang

- Play Store, Konten, Bezahlung
- Android Auto (inzwischen als Medien-App umgesetzt)
- Echte Markennamen oder Aufnahmen echter Fahrzeuge

## 2. Annahmen

| Thema | Annahme |
|---|---|
| Zielgruppe | Prototyp für Bekannte (Variante A aus dem Dialog), Installation per APK |
| Technik | Kotlin, Jetpack Compose, Material 3 |
| Android-Version | minSdk 26, targetSdk 36 |
| Klangerzeugung | Vollständig synthetisch, daher keine Klangrechte nötig |
| Audio-Ausgabe | Zuerst `AudioTrack` in Kotlin. Auf dem Rechner ist kein NDK installiert, und für den Klangtest reicht das. |
| Tonausgabe | Standard ist der Handylautsprecher, weil Bluetooth den Ton verzögert. Bluetooth und Kabel bleiben wählbar. |
| Testgeräte | Samsung Galaxy A53 (Android 16), Galaxy S10e (Android 12) und Emulator `Pixel_6a`; Klang und Verzögerung immer auf einem echten Handy beurteilen |

## 3. Aufbau

Die Simulation liefert **Sensordaten, nicht direkt die Drehzahl**. Dadurch durchläuft sie dieselbe Verarbeitung wie echte Sensoren, nur die Quelle ist eine andere.

```
Gas/Bremse oder Szenario          GPS, Beschleunigung, Gyroskop des Handys
        │                                   │  PhoneSensors
   virtuelles Auto                     PhoneMount
   (wahres Tempo für Diagnose)         (Handyachsen → Fahrzeugachsen, Steigung)
        │                                   │
   simulierte Sensoren                 SensorInbox
   (Takt, Rauschen, Verzögerung)       (Sensor-Thread → Audio-Thread)
        │                                   │
        └───────────────┬───────────────────┘
        ┌───────────────┘
        ▼  SensorSource (gemeinsame Schnittstelle), ab hier DriveChain
   Bewegungsschätzung ──► Geschwindigkeit, Längs- und Querbeschleunigung
        │
   Fahrzustand (Automat) ──► Leerlauf, Beschleunigen, Halten, Schub, Bremsen
        │
   Getriebe und Motor ──► Gang, Drehzahl, Last
        │
   Klangerzeugung ──► AudioTrack
```

### Module

- **`:core`**: reines Kotlin ohne Android-Abhängigkeit. Enthält Simulation, Lageerkennung, Schätzung, Getriebe, Motor und Synthese. Damit schnell testbar, und Klänge lassen sich als WAV-Datei ausgeben.
- **`:app`**: Oberfläche (eine Datei je Bildschirm, Gemeinsames in `Pedals.kt` und `Components.kt`), Speicherung aller Einstellungen im `SettingsStore` und der Sprintzeiten im `SprintStore` (SharedPreferences), Motortemperaturen und Wetterabruf (`TemperatureController`), Audio-Ausgabe (`EngineAudio`, `Interruptions`), Handysensoren (`PhoneSensors`, `DriveRecording`) Hintergrundbetrieb (`DriveService`) und Android Auto (`CarMediaService`). `EngineViewModel` lebt im App-Prozess (`FakeMotorApplication`), damit Oberfläche und Android Auto denselben Motor bedienen.

Bewusst ohne Use Cases, Repository-Schnittstellen und Dependency Injection: Mit nur einer einzelnen Netzabfrage und ohne Datenbank würden sie nur Aufrufe durchreichen. Die Fachlogik ist durch `:core` bereits von Android getrennt.

### Zentrale Typen

```kotlin
/** Einfache Zahlen statt Objekten, damit im Audio-Thread kein Speicher angefordert wird. */
interface SensorListener {
    fun onGps(timestampNanos: Long, speedMps: Float)
    fun onAcceleration(timestampNanos: Long, x: Float, y: Float, z: Float)
    fun onSlope(acceleration: Float) // Hangabtrieb, bergauf positiv
}

interface SensorSource {
    /** Übergibt alle Werte, die bis nowNanos eingetroffen sind. */
    fun poll(nowNanos: Long, listener: SensorListener)
}

enum class DriveState { IDLE, ACCELERATING, CRUISING, COASTING, BRAKING }
```

Die Achsen sind auf das Fahrzeug bezogen (x rechts, y vorn, z oben). Bei echten Fahrten rechnet `PhoneMount` die Handyachsen vorher um. Die Fahrt wird in festen 10-ms-Schritten im Takt der Audio-Ausgabe berechnet, simulierte Fahrten sind dadurch wiederholbar.

## 4. Bausteine

### 4.1 Virtuelles Auto und simulierte Sensoren

- Gewicht, Leistung, Traktion und Höchsttempo kommen aus dem Motorprofil (`Vehicle`), die Leistung ist einstellbar:

| Motor | Leistung ab Werk | Gewicht | Höchsttempo | 0–100 km/h berechnet |
|---|---|---|---|---|
| V8 klassisch | 320 PS | 1.700 kg | 250 km/h | 4,7 s |
| V8 Sport | 620 PS | 1.500 kg | 320 km/h | 2,9 s |
| V8 Grollen | 450 PS | 1.650 kg | 280 km/h | 3,7 s |
| V-Twin | 90 PS | 400 kg | 185 km/h | 4,3 s |
| Raumschiff | 800 PS | 1.600 kg | 350 km/h | 2,7 s |
| Diesel-Pickup | 400 PS | 3.200 kg | 180 km/h | 6,8 s |

- **Bremse:** im unteren Pedalbereich sanft, oben immer kräftiger, voll ab 90 % Pedalweg. Eine Vollbremsung verzögert je nach Auto mit 8,5 bis 11,5 m/s²; berechneter Bremsweg aus 100 km/h: V8 Sport 38 m, V8 Grollen 40 m, V8 klassisch 41 m, Diesel-Pickup 48 m, Raumschiff 37 m, V-Twin 48 m. Nahe der Haftgrenze quietschen die Reifen (`TyreSqueal`), nur in der Simulation; die fertigen Fahrten bremsen dafür zu sanft.
- Das Auto reagiert auf Gas und Bremse; Luft- und Rollwiderstand sowie Rekuperation beim Loslassen werden vereinfacht berücksichtigt.
- **GPS:** 1 Hz, einstellbares Rauschen und Verzögerung, abschaltbar (Tunnel).
- **Beschleunigung:** 50 Hz, einstellbares Rauschen und Fahrbahnstöße.
- **Kurven:** Das virtuelle Auto erzeugt auch Querbeschleunigung.
- Die simulierten Werte kommen schon in Fahrzeugachsen an, die Lageerkennung ist nur bei echten Fahrten nötig.
- Ein fester Zufalls-Startwert macht Fahrten wiederholbar.

**Szenarien:** Leerlauf · Stadtverkehr mit Stop-and-go · Vollgas 0–100 km/h · Landstraße mit Kurven und Überholen · Autobahn mit konstantem Tempo · Tunnel ohne GPS

### 4.2 Bewegungsschätzung

- Die Beschleunigung schreibt die Geschwindigkeit zwischen den GPS-Werten fort; jeder GPS-Wert korrigiert sie sanft. Dafür genügt zunächst ein Komplementärfilter.
- **Längsbeschleunigung** bestimmt Last und Fahrzustand. **Querbeschleunigung** wird davon getrennt, damit eine Kurve nicht wie Gasgeben klingt. Zusätzlich unterdrückt sie Hochschalten mitten in der Kurve.
- Ohne GPS läuft die Schätzung einige Sekunden weiter und nähert sich danach einem ruhigen Klang an, statt davonzulaufen.
- Bei Stillstand wird die Geschwindigkeit sicher auf 0 gesetzt.
- Kommen keine Beschleunigungswerte, schreibt die Schätzung das Tempo allein aus dem GPS fort (M8). So beginnt jede echte Fahrt, bis die Lage des Handys bekannt ist (M10).

### 4.3 Fahrzustand, Getriebe und Motor

Ein endlicher Automat bestimmt den Fahrzustand:

| Zustand | Bedingung (Startwerte) | Wirkung |
|---|---|---|
| Leerlauf | unter 1 km/h | Leerlaufdrehzahl |
| Beschleunigen | über +0,5 m/s² | hohe Last, spätes Hochschalten |
| Halten | dazwischen | mittlere Last, niedrige Drehzahl, möglichst kein Schalten |
| Schub | −0,3 bis −1,5 m/s² | keine Last, optional Auspuffknallen |
| Bremsen | unter −1,5 m/s² | keine Last, Herunterschalten mit Zwischengas |

- Zum Verlassen eines Zustands gelten andere Schwellen als zum Eintreten, dazu kommt eine Mindestdauer. Sonst springt der Zustand bei Sensorrauschen.
- „Schub“ ist vom Bremsen getrennt, weil Elektroautos beim Loslassen des Pedals schon deutlich verzögern. Die Schwelle muss je Auto anpassbar sein.
- Der Automat steuert nur **Schaltverhalten und Effekte**. Drehzahl und Last bleiben stufenlos berechnet, sonst wären Zustandswechsel als Sprünge hörbar.
- Der Gangwechsel ist kein eigener Fahrzustand, sondern läuft im Getriebe parallel dazu.

```
Drehzahl = Geschwindigkeit / Radumfang × Gangübersetzung × Achsübersetzung × 60
```

Startwerte für den V8 (frei gewählt, ähnlich einer üblichen 8-Gang-Automatik):

| Parameter | Wert |
|---|---|
| Radradius | 0,34 m |
| Achsübersetzung | 3,5 |
| Gänge 1–8 | 4,71 · 3,14 · 2,10 · 1,67 · 1,29 · 1,00 · 0,84 · 0,67 |
| Leerlauf / Höchstdrehzahl | 650 / 6.200 U/min |

Rechenbeispiel: 50 km/h im 5. Gang ergeben rund 1.760 U/min.

- **Last:** geschätzt aus Beschleunigung, Fahrwiderstand und bei echten Fahrten Steigung, da das Handy das Gaspedal nicht kennt.
- **Schaltpunkte:** abhängig von Last und Fahrstil. Unterschiedliche Schwellen zum Hoch- und Herunterschalten sowie eine Mindestzeit pro Gang verhindern ständiges Hin- und Herschalten.
- **Schaltvorgang:** kurze Zugkraftunterbrechung im Klang, Drehzahlsprung, beim Herunterschalten Zwischengas.
- **Schaltgeräusche:** Von Hand zwei metallische Schläge (Gang heraus, Gang hinein), die nicht durch den Auspuff laufen. In der Automatik beim Hochschalten unter Last kurze Zündunterbrechung und Knall im Auspuff; je Motor verschieden stark, der „Schaltruck“ verstärkt Klacken und Knall.
- **Anfahren:** simulierte Wandlerkupplung, damit die Drehzahl nie unter Leerlauf fällt.
- **Gas im Stand:** nur über eine Taste in der App, da ohne Bewegung kein Sensor etwas meldet.

### 4.4 Klangerzeugung

- Grundton ist die Zündfrequenz: beim Viertakter `Drehzahl / 60 × Zylinder / 2`. Beim V8 sind das 43 Hz im Leerlauf und 413 Hz bei 6.200 U/min.
- Darüber liegen Obertöne, leichte Unregelmäßigkeit je Zylinder, Ansaug- und Auspuffrauschen sowie Resonanzfilter.
- Die Last steuert die Klangfarbe über Tiefpassfilter (mehr Last öffnet ihn), Rauheit und Lautstärkehüllkurven; im Schub optional Auspuffknallen.
- Handylautsprecher geben 43 Hz praktisch nicht wieder. Da er die Standardausgabe ist, wird der Klang gezielt dafür abgestimmt: Die Obertöne tragen den tiefen Eindruck, sehr tiefe Anteile werden herausgefiltert, damit der Lautsprecher nicht verzerrt.
- Die App legt den Handylautsprecher ausdrücklich als Ausgabe fest (`setPreferredDevice`), auch wenn das Handy per Bluetooth mit dem Auto verbunden ist. Ob das Gerät sich daran hält, wird geprüft und angezeigt.
- Parameter werden je Abtastwert geglättet, damit nichts knackt. Der Audio-Thread läuft getrennt, ohne Speicheranforderungen und Sperren.

**Motorprofile:** Das Profil ist reine Konfiguration (Zylinderzahl, Zündfolge, Drehzahlen, Resonanzen). Weitere Motoren brauchen daher überwiegend neue Werte statt neuer Technik; gute Reglerstellungen aus dem Bildschirm „Klang“ werden als Profil übernommen. Reihenfolge der Umsetzung:

1. **V8 klassisch**: tief, unregelmäßig blubbernd
2. **V8 Sport**: hochdrehend bis etwa 8.500 U/min, heller Klang (Richtung italienischer Sportwagen)
3. **Diesel-Pickup**: Reihensechszylinder, niedrige Drehzahl, Nageln und Turbopfeifen (Richtung schwerer US-Pickup)

### 4.5 Sprint Challenge und Musik

Die [Sprint Challenge](docs/sprint.md) misst je nach Einheit bis zum gewählten Ziel in km/h oder mph. Ziele, Ranglisten und Ghosts bleiben pro Einheit getrennt.

- Die Sprintansicht nutzt `sprint_song.ogg` in Deutsch und Englisch. Beim Wechsel in den Sprint stoppt der Motor. Die Musik endet mit dem Motorstart. Beide Musikstücke behalten ihre eigene Wiedergabeposition. [Vorlagen und Kodierung](docs/sprint-song.md)

- `ThemeSong` spielt `theme_song.ogg` (deutsch aus `res/raw-de`, sonst englisch aus `res/raw`) mit dem `MediaPlayer`, getrennt vom Motorklang. Einblenden 0,5 s, Ausblenden 0,3 s. Nach einer Pause geht es an derselben Stelle weiter.
- Er folgt dem Regler „Lautstärke“ und der gewählten Tonausgabe (diese erst ab Android 9).
- Läuft beim Öffnen der App schon andere Musik, bleibt er still. Bei Anrufen und während eines Probe-Gangwechsels macht er Pause. Ist Android Auto verbunden, schweigt er, sonst nähme er dem Radio den Ton weg.
- Dateien: Opus, mono, 48 kbit/s, je rund 1 MB, deutsch 160,6 s, englisch 156,4 s. Der englische ist 0,4 dB angehoben und am Ende um Stille und einen Störlaut gekürzt. Vorlagen für Suno: [docs/titelsong.md](docs/titelsong.md). Neu erzeugen, hier für den deutschen: `ffmpeg -i song.wav -map_metadata -1 -t 160.6 -af "pan=mono|c0=0.5*c0+0.5*c1" -c:a libopus -b:a 48k theme_song.ogg`

### 4.6 Temperaturen und Kaltlauf

- **Außentemperatur:** `OutsideTemperature` fragt Open-Meteo in allen Betriebsarten einmal je Motorstart, bei fehlendem Ort oder Netz bis zu zehnmal im Abstand von 30 s. Der Ort kommt vom GPS einer echten Fahrt, sonst einmalig von `RoughLocation` (ungefährer Standort aus WLAN und Mobilfunk). Er wird seit 0.9.5 auf 0,1° (vorher 0,01°) und die Höhe auf 50 m gerundet. Ohne Abruf gilt der zuletzt bekannte Wert, anfangs 20 °C.
- **Motortemperatur:** `EngineTemperature` rechnet mit einer Wärmekapazität von 100 kJ/K. Reibung und halbe Motorleistung heizen, der Thermostat öffnet ab 85 °C, Fahrtwind und Lüfter (ab 97 °C) kühlen. Simulierte Fahrten bei 20 °C außen: 80 °C nach 3 bis 6 Minuten, danach rund 87 °C; bei −10 °C dauert es 5 bis 9 Minuten.
- **Abkühlen:** Der stehende Motor nähert sich der Außentemperatur, der Abstand sinkt in rund 1,9 Stunden auf 37 %. Von 90 °C bei 10 °C außen: nach 30 Minuten 71 °C, nach 2 Stunden 37 °C. Der Stand wird beim Abstellen und während der Fahrt jede Minute gespeichert und gilt auch nach einem Neustart der App.
- **Kaltlauf:** Unter 60 °C schwanken die Zündungen stärker, einzelne kommen nur schwach, die Leerlaufdrehzahl liegt bis zu 40 % höher und wandert, der Diesel nagelt lauter. Unter Last tritt die Unruhe zurück. „Prüfstand“ gibt die Drehzahl weiter fest vor.

## 5. Bedienung

### Bildschirm „Fahren“

- Großer Drehzahlmesser, dazu Gang und Geschwindigkeit. Bei wenig Höhe, etwa im Querformat, ersetzt ihn ein Balken.
- Motor Start/Stopp mit Anlassergeräusch
- Gas- und Bremsregler, beide federn beim Loslassen zurück. Bei ausgeschaltetem Motor ist das Gas gesperrt.
- Szenario auswählen, starten, stoppen
- Beim Selbstfahren Umschalter „Automatik / Hand“ neben der Fahrtauswahl (dieselbe Einstellung wie im Setup)
- Bei manueller Schaltung große Tasten + und − zwischen Bremse und Gas, sie schalten schon beim Berühren
- Schnellzugriff auf Motorprofil und Leistung, bei genug Höhe auch auf die Lautstärke (sonst im Setup)
- Betriebsarten „Simulator“, „Live“, „Aufheulen“, „Prüfstand“
- In „Live“ statt der Pedale: Standortfreigabe, GPS-Empfang mit Hinweis „Sensoren aktiv“ und der Schalter für die Aufzeichnung. Geschaltet wird dort immer automatisch.
- Klein in den oberen Ecken neben dem Drehzahlmesser: links die letzte abgerufene Außentemperatur (höchstens drei Stunden alt, in allen Betriebsarten; sonst ein Strich, der beim Antippen nach dem ungefähren Standort fragt), rechts die Motortemperatur, ab 110 °C rot. Ist wenig Platz, stehen beide nur in der Diagnose.
- Deutliche Kennzeichnung „Simulation“, bei echten Fahrten „GPS-Fahrt“

### Bildschirm „Klang“

Zehn Schieberegler zum Experimentieren, jeweils 0–200 %, 100 % ist der Klang des Motorprofils: Auspuff-Tonlage, Blubbern, Schubgurgeln, Unruhe, Härte, Helligkeit, Bass, Resonanz, Aggressivität, Luftrauschen. Motorstart und Gaspedal bleiben dabei sichtbar. Jede Zeile ist mindestens 48 dp hoch; passen nicht alle auf den Bildschirm, lässt sich die Liste scrollen. Die Werte werden gespeichert.

### Bildschirm „Setup“ (Einstellungen)

Änderungen wirken sofort hörbar und bleiben nach einem Neustart erhalten.

| Gruppe | Einstellung | Bereich | Standard |
|---|---|---|---|
| Motor | Motorprofil | 6 Profile | V8 klassisch |
| Motor | Leistung, je Motor gespeichert | 50–1.000 PS | V8 klassisch 320, V8 Sport 620, Diesel-Pickup 400, V8 Grollen 450, V-Twin 90, Raumschiff 800 PS |
| Klang | Lautstärke | 0–100 % | 60 % |
| Klang | Tonausgabe | Handylautsprecher / Bluetooth / Kabel | Handylautsprecher |
| Klang | Knallen im Schub | Regler „Schubgurgeln“ im Bildschirm „Klang“, 0–200 % | 100 % |
| Klang | Musik bei Motor aus | an/aus | an |
| Einheiten | Tempo | km/h / mph | km/h |
| Einheiten | Temperatur | °C / °F | °C |
| Getriebe | Fahrstil | Komfort / Normal / Sport | Normal |
| Getriebe | Schaltmodus | Automatik / Manuell (+/−) | Automatik |
| Getriebe | Stärke des Schaltrucks | 0–100 % | 50 % |
| Getriebe | Schaltgeräusche | 0–200 % | 100 % |
| Reaktion | Ansprechverhalten | träge – direkt, 0–100 % | 60 % |
| Reaktion | Bremsschwelle (Rekuperation) | −0,8 bis −3,0 m/s² | −1,5 m/s² |
| Simulation | GPS-Verzögerung | 0–2.000 ms | 500 ms |
| Simulation | GPS-Rauschen | 0–2 m/s | 0,3 m/s |
| Simulation | Beschleunigungsrauschen | 0–1 m/s² | 0,15 m/s² |
| Simulation | GPS verfügbar | an/aus | an |
| Simulation | Zusätzliche Tonverzögerung | 0–500 ms | 0 ms |
| Live | GPS und Sensoren aufzeichnen (Schalter unter „Fahren“) | an/aus | aus |
| Allgemein | Auf Standard zurücksetzen | Taste mit Rückfrage | – |

Die **zusätzliche Tonverzögerung** dient nur dem Vergleich: Sie macht hörbar, wie Bluetooth mit recherchierten rund 0,3 s bei älteren Handys wirken würde.

### Bildschirm „Info“

Eigener Eintrag in der unteren Leiste: M24-Logo, Version, Besonderheiten (`feature_…`), Sensoren (`sensor_…`), Kurzanleitung, Credits, Technik. Der Motor läuft dabei weiter. Ändert sich die Bedienung, muss die Kurzanleitung in beiden Sprachen mitgeändert werden (`guide_…` in `strings.xml`).

### Bildschirm „Diagnose“

Zeitverlauf von wahrer und geschätzter Geschwindigkeit, Längs- und Querbeschleunigung, Fahrzustand, Drehzahl, Gang und Last sowie Anzahl der Audio-Aussetzer. Bei echten Fahrten steht statt des wahren Tempos das GPS-Tempo, dazu Genauigkeit, Lage im Auto und Aufzeichnung.

## 6. Umsetzungsschritte

Jeder Schritt endet mit einem prüfbaren Ergebnis.

### M1: Projektgerüst
- [x] Git-Repository, Gradle-Projekt, Module `:core` und `:app`, Navigation zwischen den Bildschirmen

**Fertig, wenn** die App im Emulator startet und Tests laufen.

### M2: Klang zuerst
- [x] V8-Synthese in `:core`, WAV-Ausgabe für Leerlauf, Hochdrehen und Schub
- [x] `AudioTrack`-Ausgabe über den Handylautsprecher
- [x] Aussetzer und Rechenlast auf einem echten Handy geprüft (Galaxy A53)
- [ ] Klang über den Handylautsprecher beurteilen
- [ ] Handylautsprecher trotz verbundenem Bluetooth prüfen
- [x] Provisorische Regler für Drehzahl und Last, dazu ein Gaspedal für den Motor im Stand
- [x] Bildschirm „Klang“ mit Schiebereglern, Werte gespeichert

**Fertig, wenn** der V8 über den Lautsprecher eines echten Handys über den gesamten Drehzahlbereich ohne Knacken läuft **und dir gefällt**. Der Klang ist das größte inhaltliche Risiko und kommt deshalb vor allem anderen.

### M3: Virtuelles Auto und Sensoren
- [x] Fahrzeugmodell, simulierte Sensoren, Szenarien, `SensorSource`

**Fertig, wenn** gleiche Startwerte exakt gleiche Fahrten liefern.

### M4: Von der Bewegung zur Drehzahl
- [x] Bewegungsschätzung, Fahrzustand, Getriebe, Last, Schaltvorgänge, Anbindung an den Klang

**Fertig, wenn** bei Standardrauschen
- die geschätzte Geschwindigkeit im Mittel höchstens 3 km/h abweicht,
- die Drehzahl nie unter Leerlauf oder über die Höchstdrehzahl gerät,
- bei konstantem Tempo keine Gangwechsel auftreten und der Zustand „Halten“ stabil bleibt,
- Kurven bei konstantem Tempo nicht als Beschleunigen erkannt werden.

### M5: Bedienung und Einstellungen
- [x] Vorgezogen: Grundversion von „Fahren“ (Drehzahlmesser, Motorstart, Gaspedal, Lautstärke), Auswahl der Tonausgabe, einfache Diagnose
- [x] „Fahren“ ergänzt: Geschwindigkeit, Gang, Fahrzustand, Bremse, Szenarien
- [x] Auswahl des Motorprofils in „Fahren“ und „Setup“
- [x] Übrige Einstellungen aus Abschnitt 5
- [x] Alle Einstellungen speichern (mit SharedPreferences statt DataStore, für die wenigen Werte genügt das)
- [x] Diagnose um Zeitverläufe ergänzen

**Fertig, wenn** jede Einstellung hörbar oder sichtbar wirkt und einen Neustart übersteht.

### M6: Weitere Profile und Hörtest
- [x] V8 Sport und Diesel-Pickup eingebaut
- [x] V8 Sport und Diesel-Pickup angehört
- [x] Schaltgeräusche für Automatik und Handschaltung eingebaut
- [x] Schaltgeräusche nach Rückmeldung überarbeitet, Hörprobe beim Loslassen der Regler
- [x] Leistung je Motor einstellbar
- [x] Rechenlast und Aussetzer mit den neuen Motoren auf dem A53 messen
- [x] Signierter Release-Build eingerichtet und auf dem A53 geprüft
- [ ] APK an Bekannte, Hörtest über den Handylautsprecher, möglichst auch im fahrenden Auto als Beifahrer (Simulation)
- [x] 15 Minuten Dauerlauf ohne Absturz und ohne hörbare Aussetzer

**Fertig, wenn** Rückmeldungen vorliegen.

## 7. Tests

- **Automatisch (`:core`):** Lageerkennung mit schief eingebautem und verdrehtem Handy, Fahrt nur mit GPS, Drehzahlberechnung, Fahrzustände, Schaltlogik, GPS-Ausfall, Stillstand, Wiederholbarkeit, Synthese ohne Übersteuerung und ohne ungültige Werte, Aufwärmen, Abkühlen und Kaltlauf
- **Automatisch (`:app`):** Schalten mit zweitem Finger bei gehaltenem Gas (`TwoFingerShiftTest`, läuft auf Gerät oder Emulator). Einstellungen speichern, laden und zurücksetzen (`SettingsStoreTest`, nutzt eigene Dateien). Motortemperaturen beim Motorwechsel und bei neuem Wetter (`TemperatureControllerTest`). Leiser bei Navigationsansagen (`InterruptionsTest`). Texte und Titelsong je Sprache (`LanguageTest`). Android Auto mit Radio, Musik, Abstecken und automatischem Start (`CarMediaServiceTest`, die Test-App spielt das Auto). Zweites Öffnen und Audiofehler (`MainActivityTest`).
- **Am Schreibtisch:** Aufgezeichnete Fahrten mit `replayDrive` durch die Kette schicken, Hörproben mit `renderWav` vor und nach einem Umbau vergleichen
- **Von Hand:** Klang über Handylautsprecher, Kabelkopfhörer und Bluetooth, dazu Probefahrten

## 8. Risiken

| Risiko | Umgang |
|---|---|
| Klang wirkt künstlich | M2 früh beurteilen. Alternative: lizenzierte Aufnahmen je Drehzahlbereich überblenden |
| Bluetooth-Verzögerung zerstört den Eindruck | Entschieden: Handylautsprecher als Standard |
| Handylautsprecher ist zu dünn oder im Fahrgeräusch zu leise | In M2 und M6 prüfen. Alternative: Autolautsprecher per Kabel (AUX/USB), sofern das Auto das anbietet; auch dort Verzögerung messen |
| Simulation ist zu gutmütig | Erledigt: Echte Fahrten werden aufgezeichnet und mit `replayDrive` abgespielt |
| Lageerkennung passt nur zu einem Auto und einem Handy | Weitere Fahrten aufzeichnen und vergleichen; im Zweifel gilt das GPS allein |
| `AudioTrack` reicht nicht | Audio-Ausgabe hinter Schnittstelle kapseln, bei Bedarf auf Oboe (C++, NDK) wechseln |
| WattGrowl deckt den Bedarf bereits | Parallel selbst testen und Unterschiede notieren |

## 9. Phase 2: echte Sensoren

Die simulierten Fahrten bleiben erhalten; „Live“ ist eine weitere Betriebsart.

### M7: Kette für fremde Sensorquellen öffnen
- [x] `DriveChain` (Schätzung → Fahrzustand → Getriebe) aus `DriveSimulation` herausgelöst, die `SensorSource` kommt von außen
- [x] Test mit fremder Quelle und eigener Uhr
- [x] Alle 30 Hörproben sind bitgenau gleich wie vor dem Umbau (26.12.2026)

### M8: GPS und Aufzeichnung
- [x] Standortfreigabe, Betriebsart „Live“, echte GPS-Quelle hinter `SensorSource`
- [x] Zeitbasis: Die Schritte zählt weiter der Ton, das Alter der Messwerte bestimmt die Systemuhr (`SensorClock`)
- [x] Tempo ohne Beschleunigungswerte fortschreiben (`MotionEstimator.advance`). Fällt GPS aus, bleibt das Tempo stehen (Tunnel); unter 30 km/h sinkt es nach 10 s auf null (Garage)
- [x] Start ohne GPS-Empfang abgesichert: Der Beschleunigung wird nach 16 s nicht mehr geglaubt. Das gilt auch für die Simulation mit „GPS verfügbar“ aus
- [x] Aufzeichnung als CSV, nur lokal auf dem Handy (`DriveRecording`): GPS (Tempo, Richtung, Position, Höhe, Genauigkeit), Beschleunigung, Gyroskop, Schwerkraft, Magnetfeld, Luftdruck. Ab Werk aus
- [x] Anzeige in der Diagnose
- [x] Info-Seite und README angepasst
- [x] Mit echtem GPS auf dem A53 ausprobiert

**Fertig, wenn** der Motor dem GPS-Tempo folgt und eine Fahrt vollständig aufgezeichnet wird.

### M9: Messfahrt und Abspielen
- [x] Messfahrt aufgezeichnet (34 Minuten, Stadt bis Schnellstraße, Bergstraße, rund ein Dutzend Stopps)
- [x] Fahrtenverwaltung unter Diagnose mit Mehrfachauswahl, Löschbestätigung und gefiltertem ZIP-Export. `RecordingFiles` schützt aktive Dateien, `DriveExport` verarbeitet CSV zeilenweise. `DriveExportTest` und `RecordingFilesTest` prüfen Feldfilter, ZIP-Inhalt, aktive Fahrten und Freigabe.
- [x] Deutscher Export mit Dezimalkomma (29.12.2026): Mit Dezimalpunkt las Excel `5.303157` als 5 Millionen und `9.5` als Datum. Die Originale behalten den Punkt, `replayDrive` liest beides.
- [x] Aufzeichnung durch Lageerkennung und Fahrkette abspielen: `.\gradlew :core:replayDrive -Pfahrt=ablage/fahrten/….csv`, mit `-PnurGps` ohne Beschleunigung
- [x] Fahreindruck (Škoda Elroq 85, elektrisch): Verzögerung ziemlich in Ordnung, Schalten nicht störend, Lautstärke in Ordnung, eventuell etwas lauter

**Ergebnisse der Messfahrt (A53)**
- GPS kam jede Sekunde, mit nur einer Lücke von 2 s. Tempofehler laut Handy im Mittel 1,3 km/h. Im Stand meldet es bis 2,4 km/h.
- Das GPS-Tempo hinkt dem Beschleunigungssensor um rund 0,5 s hinterher (0,35 bis 0,55 s je Fahrtviertel). Der Zeitstempel verrät das nicht, er zeigt nur 8 ms. `PhoneMount` zieht die Verzögerung selbst ab.
- Beim Anfahren reagiert der Beschleunigungssensor meist rund 1 s vor dem GPS.
- Der fertige Android-Sensor „Schwerkraft“ ist im Auto unbrauchbar: Übereinstimmung mit der GPS-Beschleunigung nur 0,44. Eigene Lageberechnung aus Gyroskop und Rohbeschleunigung: 0,90, nachdem Längs- und Kurvenbeschleunigung abgezogen wurden.
- Die Fahrtrichtung im Handy lässt sich aus der Fahrt bestimmen und blieb auf rund 5° stabil. Kurven sind sauber trennbar (Übereinstimmung mit Tempo × Gierrate 0,98).
- Steigungen bis rund 15 % sind aus der Lage erkennbar (Übereinstimmung mit der GPS-Höhe 0,92). Ohne Abzug wirken 10 % wie 1 m/s² Beschleunigung.
- Nur mit GPS schaltete der klassische V8 181-mal (5,3-mal pro Minute), davon 47-mal weniger als 2 s nach dem vorigen Gangwechsel. Das passt so: Es waren vor allem zwei Autobahnauffahrten, die Schaltlogik bleibt daher unverändert.
- Aufzeichnungen enthalten echte Wege und gehören nicht ins Git.

### M10: Beschleunigungssensor und Gyroskop
- [x] Handylage mit dem Gyroskop fortschreiben und langsam an der Rohbeschleunigung ausrichten (`PhoneMount`, Zeitkonstante 25 s, im Stand 1 s), Fahr- und Kurvenbeschleunigung vorher abziehen
- [x] Gyroskop-Nullpunkt im Stand messen
- [x] Fahrtrichtung beim Fahren lernen; bis dahin gilt allein das GPS, ebenso auf Handys ohne Gyroskop
- [x] GPS-Verzögerung von 0,5 s abziehen; GPS-Tempo, das kleiner als sein 1,5-facher Fehler ist, gilt als Stillstand. Seit 0.9 (`SpeedFilter`) nicht mehr aus der Fahrt heraus: Ist der Fehler größer als 2 m/s, wird der Wert bis zu 3,5 s lang ausgelassen
- [x] Steigungen erhöhen die Last, Gefälle senken sie
- [x] Gegen die Aufzeichnung geprüft (Werte unten)
- [ ] Probefahrt: Eindruck beim Anfahren, Bremsen und am Berg

| Abgespielte Messfahrt | nur GPS | mit Sensoren |
|---|---|---|
| Nachlauf der Beschleunigung | 1,8 s | 0,3 s |
| Anfahren, nach dem Lernen der Lage | rund 2 s | meist 0,3 bis 0,5 s |
| Wechsel des Fahrzustands je Minute | 13,5 | 13,6 |
| Gangwechsel | 178 | 205 |

Die Lage war je nach Startpunkt nach 20 bis 77 s erkannt. Abgestimmt und geprüft wurde an derselben Fahrt, mit einem Auto und einem Handy.

**Zweite Messfahrt am 27.12.2026** (Version 0.6, A53, 32 min, 19,5 km ohne Tunnel, bis 105 km/h), nachgerechnet mit `replayDrive`:

- Kein Absturz, Sensorwerte ohne Lücke, GPS auf 4 m genau. Die Lage war nach 43 s erkannt und ging nie verloren.
- Tempo im Mittel 1,8 km/h neben dem GPS, in 95 % der Zeit höchstens 5 km/h. 168 Gangwechsel (5,2 je Minute, erste Fahrt 6,0).
- **Tunnel, 170 s ohne GPS, im Gefälle:** Die Schätzung stieg in den ersten 14 s von 65 auf 80 km/h und blieb dort. Das stimmt mit den ziemlich genau 80 km/h überein, die der Fahrer angibt. Das Bremsen vor der Ausfahrt (dort laut GPS 51 km/h) fehlte, nach etwa 4 s stimmte das Tempo wieder.
- Nach 6 bis 16 s ohne GPS zählt der Beschleunigungssensor absichtlich nicht mehr. Ohne diese Grenze liefe das berechnete Tempo in diesem Tunnel auf 440 km/h davon, weil das Gefälle zu steil geschätzt wurde (Ursache siehe dritte Messfahrt).
- Der Fahrzustand wechselte 27,7-mal je Minute, auf der ersten Fahrt 13,6-mal, bei gleichem Auto und gleicher Halterung. Der Klang war nach Eindruck des Fahrers gut, daher unverändert.
- **Motorbremse bergab** fehlte dem Fahrer und kam danach dazu (`Drivetrain.engineBraking`): Muss der Motor im Gefälle über einige Sekunden mehr als 0,35 m/s² (bis Version 0.8: 0,7) zurückhalten, fällt die Last auf null, und die Automatik schaltet schrittweise herunter. In beiden Aufzeichnungen dreht der klassische V8 dort im Mittel 2.200 bis 2.600 statt 1.500 U/min; Gangwechsel 190 statt 168 und 217 statt 205. In der Simulation gibt es kein Gefälle. Diese Zahlen gelten für Version 0.7 mit dem Tunnelfehler unten.

**Dritte Messfahrt am 27.12.2026** (Version 0.8, Galaxy S10e, V-Twin, 38 min, rund 32 km, zweimal gut 150 s Tunnel mit rund 5 % Steigung, erst aufwärts, dann abwärts), nachgerechnet mit `replayDrive`:

- Kein Absturz, Sensorwerte ohne Lücke, GPS außerhalb des Tunnels ohne Aussetzer. Die Lage war nach 97 s erkannt und ging nie verloren.
- **Fehler im Tunnel gefunden:** `PhoneMount` rechnete ohne GPS mit der letzten GPS-Beschleunigung weiter. Die Lage kippte dadurch um bis zu 1,7 m/s², aufwärts klang der Motor deshalb nach Schub. Jetzt gilt der Wert höchstens 2,5 s (`tunnelEntryWhileAcceleratingKeepsSlope`).
- **Steigung gegen den Luftdruck geprüft:** Korrelation vorher 0,34, jetzt 0,89, Streuung 0,14 m/s². Die Schätzung fällt noch etwa 20 % zu flach aus.
- Tempo im Mittel 0,8 statt 0,9 km/h neben dem GPS. Im Tunnel aufwärts schätzt die App 100 km/h, gefahren wurden laut Fahrer höchstens 80. Schon vor der Einfahrt meldete das GPS 87, zuletzt ungenaue 94 km/h; das Abbremsen danach sieht die App ohne GPS nicht. Bewusst nicht begrenzt, denn auf der zweiten Messfahrt war der Anstieg von 65 auf 80 km/h richtig.
- Ton per Verbindung zum Auto, laut gestellt: funktioniert. Verzögerung nicht beurteilt. Navigation, ausgeschalteter Bildschirm und Anruf wurden nicht ausprobiert.
- **Schwelle der Motorbremse** von 0,7 auf 0,35 m/s² gesenkt, weil sie am zu steilen Gefälle abgestimmt war. Im gemessenen Gefälle ist die Last bei ruhiger Fahrt jetzt zu 44 % null statt nie, in der Ebene und bergauf weiterhin nie. Gangwechsel 103 statt 97. Eindruck auf der Straße steht aus.

**Einzelne unbrauchbare GPS-Werte** (Hinweis aus einem Review, 27.12.2026): In gut zwei Stunden aus vier Fahrten galten zwei davon während der Fahrt als Stillstand. Auf der zweiten Messfahrt fiel das Tempo dadurch von 23 auf 12 km/h, der Motor schaltete in den 1. Gang. Auf der dritten sackte es nach dem Tunnel auf 43 statt 57 km/h ab. `SpeedFilter` lässt solche Werte aus, sonst ändert sich auf den vier Fahrten nichts. Nach dem Tunnel liegt das Tempo dafür rund 20 s lang bis zu 3 km/h zu tief.

**Tunnel ohne GPS:** Am 27.12.2026 geprüft, ob längeres Vertrauen in die Sensoren hilft. Es bringt nichts Verlässliches, das Tempo zu halten bleibt richtig.

### M11: Alltagsbetrieb
- [x] Foreground Service (`DriveService`): Nur eine echte Fahrt läuft bei ausgeschaltetem Bildschirm oder in einer anderen App weiter. „Motor stoppen“ steht in der Benachrichtigung
- [x] Navigation und Anrufe (`Interruptions`): bei Ansagen 15 % Lautstärke, bei Anrufen, Klingeln und Weckern stumm. Der Motor beansprucht keinen Audiofokus, damit Musik weiterläuft
- [x] Vor der Fahrt einstellen, während der Fahrt nichts bedienen müssen
- [ ] Probefahrt mit ausgeschaltetem Bildschirm und mit Navigation; ein Anruf ist ungetestet
- Lautstärke wird nicht zusätzlich begrenzt: Auf der Messfahrt war sie eher zu leise. Warnsignale müssen hörbar bleiben, das bleibt Sache des Fahrers.

### M12: Android Auto
- [x] `CarMediaService` meldet sich als Medien-App: Motorliste mit Bildern, Start und Stopp, Vor und Zurück wechseln den Motor, Zustand von „Live“ als zweite Zeile. Ein Drehzahlmesser ist während der Fahrt nicht erlaubt; als Spiel liefe er nur im Stand
- [x] Vom Auto gestartet läuft immer „Live“. Dann beansprucht der Motor den Audiofokus, sonst schaltet das Auto nicht auf den Ton des Handys, und Android wählt die Tonausgabe statt des Setups. Startet danach Musik auf dem Handy, läuft der Motor weiter
- [x] Am 27.12.2026 mit dem Autobildschirm-Simulator von Google (Desktop Head Unit) und dem S10e geprüft: Motor und GPS starten bei geschlossener App und laufen bei gesperrtem Handy weiter. Android stuft den vom Auto gebundenen Dienst als berechtigt ein, den Standort zu nutzen
- [x] Erster Test im Auto am 27.12.2026 (Škoda Elroq, USB, im Stand): Motorliste, Start und Wechsel funktionieren, der Ton kommt aus dem Auto. Zwei Fehler gefunden und behoben: Nach dem Abstecken lief der Motor am Handy weiter, und nach dem Radio musste man erst stoppen und dann starten. Jetzt geht er beim Abstecken aus und beim Radio etwa 2 s nach dem Signal von Android
- [x] Sechs Motorbilder (`drawable-nodpi/engine_*.webp`). Einen eigenen Hintergrund erlaubt Android Auto nicht, es zeigt das Motorbild verschwommen dahinter. Die Bilder hat der Nutzer mit KI erzeugt. Vorlagen (PNG) und das Skript zum Einbauen liegen nur lokal in `ablage/auto-bilder`, Anleitung in `LIESMICH.md`
- [x] Zweiter Test im Elroq: Nach dem Radio genügt einmal Start, beim Abstecken geht der Motor aus, die Bilder gefallen
- [x] Code Review am 27.12.2026: neun Fehler behoben, jeder mit Gerätetest, der ohne die Behebung scheitert
  - Der Titelsong nahm dem Radio den Ton weg und blieb nach einer Pause am Auto stumm
  - Der Motor konnte beim Anstecken doch von selbst anspringen, wenn die App gerade beschäftigt war
  - Eine lange Pause im Hintergrund zählte als Laufzeit, der Motor galt noch als warm
  - Nach der Wahl der Tonausgabe lief der Motor beim Abstecken weiter. „Gehört dem Auto“ (`belongsToCar`) und die Tonausgabe sind jetzt getrennt
  - Ein Tipp im Auto holte weder einen am Handy gestarteten Motor noch den Ton nach fremder Musik ins Auto
  - Ein zweites Fenster der App stellte den Motor ab (jetzt `singleTask`)
  - Nach einem Audiofehler brach der nächste Start teils ab, und der Drehzahlmesser blieb stehen
  - Jede App auf dem Handy konnte eine Fahrt starten. Jetzt dürfen das nur Android Auto, vorinstallierte Apps und die eigene
- [x] Danach mit dem Autobildschirm-Simulator und dem S10e geprüft: automatischer Start 1 s nach dem Verbinden und die Wiederholung nach 5 s bleiben wirkungslos, ein am Handy gestarteter Motor wechselt beim Antippen ins Auto, beim Abstecken geht er aus. Den Ton wegnehmen wie ein Radio kann der Simulator nicht
- [ ] Im Auto prüfen: Radio bei geöffneter App am Handy, kein Anspringen beim Anstecken, Tasten am Lenkrad, Navigation, Musik neben dem Motor, eine Fahrt
- [ ] Sprachsuche ist ungetestet. Auf dem A53 (Android 16) erscheint die App im Elroq und spielt, mehr ist dort nicht geprüft
- Tempo vom Auto statt vom Handy: am 27.12.2026 mit einer eigenen Test-App (`D:\projects\CarDataTest`) geprüft und verworfen. Der Elroq liefert gute Werte, aber nur an Apps aus Google Play, und im verdeckten Hörtest war der Gewinn zu klein
- Ohne Play Store ist in den Entwicklereinstellungen von Android Auto „Unbekannte Quellen“ nötig. Android Auto schickt beim Verbinden von selbst „Start“ („Musik automatisch starten“). Bleibt es still, wiederholt es das nach genau 5 s. Die App ignoriert deshalb den ersten „Start“ in den ersten 8 s und jede Wiederholung nach 4 bis 6 s; ein eigener zweiter Tipp wirkt sofort, die Wahl eines Motors aus der Liste gilt sofort. Der Server für den Autobildschirm-Simulator muss vor der Fahrt beendet sein, sonst ist die App im Auto nicht verfügbar.

## 10. Offene Entscheidungen

Derzeit keine.

Entschieden:
- Die App heißt „M24 FakeMotor“.
- Texte stehen in `values/strings.xml` (Englisch, Standard) und `values-de/strings.xml` (Deutsch). `:core` kennt keine Texte für die Oberfläche, die Zuordnung steht in `Labels.kt`. Tempo steht ab Werk in beiden Sprachen in km/h, im Setup lässt sich mph wählen; PS heißen auf Englisch „hp“ ohne Umrechnung (1,4 % Unterschied). CSV-Spalten sind auf Deutsch durch Semikolon und sonst durch Komma getrennt. Sensorbezeichner und Dezimalpunkt bleiben gleich.
- Phase 2 beginnt, ohne auf den Hörtest mit Bekannten zu warten (26.12.2026).
- Echte Fahrten dürfen samt Position aufgezeichnet werden.
