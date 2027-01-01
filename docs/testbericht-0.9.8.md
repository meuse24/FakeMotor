# M24 FakeMotor 0.9.8 (19) · Testbericht vor 1.0

**01.01.2027 · Vorläufige Empfehlung: im Test bleiben.** Die Kernlogik ist in den vorhandenen Prüfungen stabil. Die Android-Tests sind nicht vollständig grün. Fahrzeugfreigabe und Alltagstauglichkeit lassen sich aus einem Emulatorlauf nicht ableiten.

[Zeitprotokoll](testfortschritt-0.9.8.md) · [Testanleitung](../README.de.md#gerätetests) · [OBD2](obd2.md) · [Sprint](sprint.md)

## 1. Umfang und Grenzen

- Arbeitsstand `943b7ac`. Kein Unterschied in `app/` und `core/` zum Tag `v0.9.8`. Keine Änderung an der App. Keine Veröffentlichung. Das Release auf dem A53 blieb installiert.
- Windows, Android SDK 37, Ziel-API 36, Mindest-API 26. Release auf echter Hardware, Instrumentierung mit Debug-Build 0.9.8-neutral auf zwei unabhängigen flüchtigen AVDs. Debug-Zeiten sind keine Release-Benchmarks.
- Rohdaten in `ablage/qa098/` lokal. Keine Koordinaten, Fahrzeugkennungen oder privaten Fahrtdateien im Bericht. Uhrzeiten beziehen sich auf die Uhr des Testrechners. Die Sitzung wurde unterbrochen. Es gab keinen mehrstündigen Lastlauf.
- Getestet wurden die vorhandenen automatischen Prüfungen und ausgewählte manuelle bzw. geskriptete Abläufe. Kein vollständiger Beweis für alle Kombinationen, keine Gerätefreigabe für Android 8 bis 14 und kein Hörtest im Fahrzeug.

## 2. Samsung Galaxy A53 · Android 16 · signierter Build 19

1080 × 2400 px, wirksame Dichte 540 dpi (bereits vor Testbeginn eingestellt), nominell 320 × 711 dp vor Systemleisten. Start per ADB. Kaltstart 547 ms bis zur Android-Startmeldung, Rückkehr aus Home 146 ms. Je ein Messpunkt, keine Messung bis zur ersten bedienbaren Eingabe. Tour bis Schritt 2 geprüft und übersprungen. Der Lernmodus ist damit als gesehen markiert. Er lässt sich im Setup erneut starten.

**Ablauf.** V8 klassisch, 320 PS. Motorstart in N, Wechsel auf D. Acht Zyklen mit ca. 6,4 s Gas und 1,6 s Bremse im Hochformat, anschließend sechs Zyklen mit ca. 6 s Gas und 2,5 s Bremse im Querformat. Keine Fahrt im Straßenverkehr. Die Eingaben wurden auf dem Display simuliert. Messung per `dumpsys gfxinfo` nach Reset je Fenster.

| Messwert | Hochformat | Querformat |
|---|---:|---:|
| Gerenderte Frames | 3.908 | 3.126 |
| Ruckler laut Android | 7 (0,18 %) | 0 (0 %) |
| Ältere Zählweise „legacy“ | 396 (10,13 %) | 50 (1,60 %) |
| Framezeit p50 / p90 | 26 / 28 ms | 20 / 24 ms |
| Framezeit p95 / p99 | 29 / 32 ms | 25 / 27 ms |
| Verpasste VSyncs | 0 | 0 |
| Slow UI thread | 3 | 0 |

Die beiden Android-Zählweisen bewerten Frames unterschiedlich. Eine p95 von 29 ms bedeutet, dass rund 95 % der erfassten Frames in höchstens 29 ms fertig waren. Keine Garantie für durchgehend 60 oder 120 fps. Der Android-Zähler „High input latency“ war mit 7.773 bzw. 6.235 auffällig hoch, sogar höher als die Framezahl. Er liefert hier keine verwertbare Zeit von der Berührung bis zum Ton. Für eine belastbare Aussage Messung mit FrameTimeline und externem Audiosignal wiederholen.

**Sichtkontrolle.** Gas 100 % auf der Metallfläche, im simulierten Lauf 147 km/h in Gang 6. Nach Rotation blieb der Motor an, Gangwahl und Logo links, Gas rechts, kein sichtbares Überdecken. Home stoppte den Simulator wie in `EngineViewModel.leaveForeground()` vorgesehen. Nach Rückkehr Motor aus und N. Das ist ein anderer Ablauf als Live mit laufendem Navigationsprogramm. Beide Messdateien lagen vor der USB-Unterbrechung vor. Ausrichtung am Ende wieder frei.

| Lokale Uhrzeit | PSS in KiB | CPU laut top | Akkutemperatur | Akkustand |
|---|---:|---:|---:|---:|
| 17:54:37 | 105.161 | 79 % | 29,6 °C | 80 % |
| 17:54:55 | 104.785 | 87 % | 29,5 °C | 80 % |
| 17:55:27 | 126.960 | 87 % | 29,6 °C | 80 % |
| 17:56:09, nach Home | 84.318 | 0 % | 29,5 °C | 80 % |

Temperatur vor Start 29,1 °C. Thermischer Status 0 bei den vier Stichproben. CPU bezieht sich auf Prozesslast mit ungefähr 100 % pro voll ausgelastetem Kern. PSS umfasst anteilig gemeinsam genutzten Speicher. Der Rückgang nach Home ist positiv, schließt ein Leck aber nicht aus. USB verbunden, daher keine belastbare Akkulaufzeit. Letzter Simulator-Messlauf endete 17:57:42, rund 3 min 50 s nach dem ersten Start. Kein automatischer Motorstopp am Ende des zweiten Messfensters protokolliert. Der Prozess wurde laut Android um 18:26 durch Entfernen der Aufgabe beendet. Die tatsächliche Laufzeit des Motors nach dem Messfenster ist unbekannt.

## 3. Core, Simulation und Audio

**140 von 140 JUnit-Tests bestanden.** Erneuter Lauf mit dem Gradle-Wrapper, einschließlich der zuvor auffälligen Werkstatt- und Sprinttests.

| Bereich | Tests | Beispiele |
|---|---:|---|
| EngineTest | 23 | Zündfrequenz, Tonhöhe, Harmonische, Regler, Motorwechsel, Klicks |
| DriveTest | 36 | Bewegungsmodell, Sensoren und Fahrzeugzustände |
| BrakeResponseTest + BrakingTest | 6 | Bremsen, Schub und Reaktion |
| EngineTemperatureTest | 11 | thermisches Modell |
| SprintTest + WorkshopTest | 17 | Startarten, Wertung, Getriebe, Leistungsstufen aller Motoren |
| BleElmTest + ObdAdaptersTest + ObdTest + ObdTrialTest | 35 | Adapterwahl, Elroq-Frames, Zeitüberschreitungen, Kalibrierung, Rückfall aufs Handy |
| DriveExportTest + DriveHistoryTest | 12 | Historie, Aufzeichnung, Export |

**Klangprüfung.** 7 Profile × 12 frisch gerenderte WAVs, je Profil 465 s, insgesamt 54 min 15 s offline gerendert. Mono, 48 kHz, 16 Bit. Leerlauf, Gasstöße, Lastwechsel, Kaltstart, Bremsung, manuelles und automatisches Schalten sowie Stadt, Land, Autobahn, Tunnel und Vollgas. Spitzenwert als Betrag der PCM-Probe. Stärkste Spektrallinie der letzten zwei Leerlaufsekunden per FFT mit Hann-Fenster, kein Maß für die reale Zündfrequenz.

| Profil | Spitze von 32.767 | Dominante Linie |
|---|---:|---:|
| Classic V8 | 31.914 | 130 Hz |
| Diesel Pickup | 32.404 | 227,5 Hz |
| Rumble V8 | 29.632 | 128 Hz |
| Sport V8 | 32.364 | 190 Hz |
| Starship | 30.432 | 427,5 Hz |
| Tracer 9 GT+ | 32.326 | 150,5 Hz |
| V-Twin | 32.229 | 64 Hz |

Kein Sample erreichte den digitalen Anschlag. Keine stumme Datei. Bei Tracer und V-Twin traten im Startbereich vollständige 50-ms-Nullblöcke auf. Bei Gasstößen wurde das Ausschwingen separat betrachtet. Dies ist ein Offline-Test, kein Nachweis unterbrechungsfreier Bluetooth-Ausgabe. Anlasser beider Motorräder gezielt anhören.

## 4. Replay echter Aufzeichnungen

Vier lokale CSV-Dateien chronologisch anonymisiert. Je ein Durchlauf mit GPS + Bewegungsdaten und nur GPS durch `ReplayDriveKt`, Classic V8, Standardparameter. Zeitreihe mit ca. 10 Hz. Endzeiten weichen geringfügig ab, da die letzte GPS-Meldung nicht immer das letzte Sensorereignis ist.

| Fahrt | Dauer mit Sensoren | Schaltungen mit Sensoren / nur GPS | Max. U/min mit Sensoren / nur GPS |
|---|---:|---:|---:|
| A | 34:25 | 211 / 178 | 4.656 / 5.035 |
| B | 32:06 | 194 / 152 | 4.635 / 4.390 |
| C | 0:07 | 0 / 0 | 650 / 650 |
| D | 37:54 | 155 / 127 | 5.250 / 5.454 |

Keine NaN- oder unendlichen Werte in den ausgewerteten numerischen Spalten. Tempo nie negativ, Last zwischen 0 und 1. Lageerkennung in allen drei längeren Aufzeichnungen erreicht. C ist nur eine Stillstandsprobe. **560 gegenüber 457 Schaltungen** in den drei längeren Fahrten, rund 23 % mehr mit Sensoren. Kein Beweis für Fehlschaltungen. Vor 1.0 bei gleichmäßiger Fahrt auf unnötiges Hoch- und Herunterschalten achten. Der Replay verarbeitet GPS und Bewegung, keine Live-OBD2-Verbindung. Eine unabhängige Referenzmessung fehlt.

## 5. Android-Instrumentierung

Die Zahlen sind einzelne Testläufe, keine zusammenaddierte Erfolgsquote. Unterschiedliche Ergebnisse desselben Tests stehen absichtlich nebeneinander.

| Umgebung | Ergebnis | Einordnung |
|---|---|---|
| Pixel 6a, API 37, 1080 × 2400 / 420 dpi, erster Lauf | 41/51 bestanden | System-UI-Dialog „isn't responding“ verdeckte FakeMotor. Alle acht TwoFingerShiftTest-Fälle und eine UI-Prüfung der Aufzeichnungsanalyse scheiterten. Zusätzlich scheiterte der Ranglistentest. |
| Tablet, API 35, 1920 × 1200 / 224 dpi | 48/51 bestanden | Radio-Audiofokus, englische Musikschleife und Ranglistentest rot. Alle acht Cockpit-Tests grün. |
| Tablet, drei gezielte Nachtests | je 2/3 bestanden | Radio und englische Schleife dreimal grün, Rangliste dreimal rot. |
| Pixel nach Schließen des Systemdialogs | 43 bestanden, 3 fehlgeschlagen, 5 ohne Abschluss | Motortemperatur, Rangliste, Fehlstart. Test 47 nach >4 min ohne Resultat beendet. Vier weitere Fälle noch nicht gestartet. Die Aufzeichnungsanalyse, Schalten mit gehaltenem Gas und km/h-Sprint bestanden. |
| Tablet 480 × 240 dp, Schrift 100 % | 2/3 bestanden | Flächen und Pedalwege grün. Erster Gang nicht im erwarteten Zeitfenster erkannt. |
| Tablet 320 × 640 dp, Schrift 130 % | 2/3 bestanden | Gleicher Befund im Hochformat. |
| Tablet 800 × 500 dp, Schrift 130 % | 2/3 bestanden | Gleicher Befund im Querformat. |
| Pixel 720 × 1600 / 280 dpi, Teilserie | 1/5 bestanden | Mindestflächen bestanden. Vier Prüfungen scheiterten beim Einspeisen der Touch-Ereignisse in Zeile 340. |
| Pixel zurück auf Originalauflösung | 0/2 im letzten Nachtest | Starttaste bei Ampeltest nicht gefunden (Zeile 135), Eingabe im Neutraltest gescheitert. Keine belastbare Aussage zum eigentlichen Ablauf aus diesen beiden Nachtests. |

**Was die Eingabetests abdecken.** Mindestmaß 48 dp, keine Überschneidung von Start, Gas, Bremse, + und −, Schaltwippen links und Gas rechts. Druckwerte 0, 50, 100, 25, 75 und wieder 50 % mit Toleranz ±1 Prozentpunkt sowie 100 % ab 90 % Weg und Rückkehr auf null. Ein separater Test hält Gas und schaltet gleichzeitig. Bei den drei abweichenden Displaygrößen kam dieser Test gar nicht bis zum Zweifingerteil, weil schon die Vorbedingung in Zeile 295 fehlschlug.

### Befunde und Priorität

1. **Hoch – nativer Absturz im isolierten API-35-Emulator.** Nach der Assertion im zusätzlichen Einzeltest bei 480 × 240 dp meldete Android um 20:22:53 einen SIGSEGV im FakeMotor-Prozess. PC 0, nächster Frame im Dalvik-JIT-Cache bei `CancellableContinuationImpl.installParentHandle`. Auch andere Prozesse dieses Abbilds zeigten Laufzeitfehler. Eine Ursache in ART, Emulator oder App lässt sich damit nicht sicher trennen. Im signierten Release auf dem gleichen AVD gelang die Gangwahl zweimal, nach ca. 4 und 1,5 s Wartezeit. Das war eine manuelle Nachstellung der Startsequenz, kein identischer Instrumentierungslauf. Vor Freigabe auf sauberem AVD und zweitem ARM-Gerät wiederholen, einschließlich mehrerer Start-Stopp-Zyklen. Keine App-Korrektur allein anhand dieses Stacks ableiten.
2. **Hoch – zeitabhängige UI-Prüfungen.** Der kleine Schaltversuch erwartet nach 1,5 s Wartezeit und + das Label „Gear 1“. Im Einzelversuch war der Motor zwischenzeitlich erst bei 220 U/min. Im zweiten Pixel-Lauf wurde der Fehlstart in `TwoFingerShiftTest.kt:139` nicht erkannt. Das Pixel meldete während des späteren Pedaltests 3.131 ruckelnde Frames von 3.132, p50 150 ms. Die Ergebnisse sind für eine Zeitbewertung auf echter Hardware ungeeignet. Künftig getrennt auf die Startbereitschaft und auf die Reaktion nach dem Tippen prüfen. Den eigentlichen Multi-Touch-Ablauf auf kleiner Hardware wiederholen.
3. **Mittel – reproduzierbarer Testfehler in der Rangliste.** `SettingsStoreTest.kt:174–186` nimmt `EngineControls().configuredSprint()` als freien Start an. Seit 0.9.8 ist `sprintLights=true`. Der zweite Schlüssel mit `.copy(lights=true)` ist identisch. Dadurch rutscht der Wert 600 in die vermeintlich andere Liste und verdrängt 2.100. In einer getrennten Kopie nur die Testvoraussetzung auf `.copy(lights=false)` gesetzt, Test-APK neu gebaut, gegen dieselbe Debug-App ausgeführt. Ergebnis 1/1 bestanden, danach originales Testpaket wiederhergestellt. Das spricht für eine veraltete Testannahme. Kein Beleg für vermischte Nutzerdaten. Originaltest unverändert.
4. **Mittel – Audiofokus und Loop.** `radioKeepsPlayingWhileAppIsOpen` meldete einmal „Titelsong bleibt still“ als verletzte Erwartung. Bei `bothSprintTracksLoop` scheiterte einmal die Positions-/Wiedergabeprüfung der englischen Schleife. Je drei isolierte Nachläufe bestanden. Reihenfolge, Last und echten Bluetooth-Wechsel prüfen, bevor das als reiner Testeffekt eingestuft wird.
5. **Mittel – Abkühlen.** Im zweiten Pixel-Lauf meldete `CarMediaServiceTest.kt:249` 15,2 °C statt 25 ± 5 °C nach simulierter Abkühlung. Im ersten Pixel- und im Tablet-Lauf bestanden. Wetterwert, Cache und Zeitpunkt des Abrufs in einem Folgetest kontrollieren. Die 11 Core-Temperaturtests bestanden.
6. **Niedrig – kleine Tourkarte.** Bei 480 × 240 dp ist der englische Erklärungstext im ersten Schritt unten angeschnitten. Die Textspalte ist scrollbar, „Skip“ und „Next“ blieben sichtbar. Einen kurzen Hinweis auf das Scrollen prüfen.

## 6. Update, Hintergrund und Medien

- Signaturen der APKs 0.9.7 (18) und 0.9.8 (19) mit `apksigner verify --print-certs` geprüft. Identisches Zertifikat. SHA-256 der APK 0.9.8 stimmt mit dem deutschen Handbuch überein: `b0e9801120d86fa8d68dff3bd8977a28449b39a6b1ec28d99b8a4a739a4d1c97`.
- Auf dem flüchtigen API-35-Tablet wurde 0.9.7 gestartet und danach 0.9.8 mit `adb install -r` darüber installiert. Beide Kaltstarts mit Status OK, identische `firstInstallTime` 20:23:31. Kein Nachweis einer vollständigen Migration echter Benutzerdaten. Separate Tests decken gespeicherte Einstellungen, Adapterhistorie und ältere Bestzeiten ab.
- Bildschirm im signierten Build für ca. vier Sekunden aus. Android meldete „Asleep“ und einen aktiven Media-Playback-Vordergrunddienst. Nach dem Aufwecken wieder Gang 1 und laufender Motor. Die instrumentierte Prüfung der Fortschreibung bei ausgeschaltetem Display bestand im vollständigen Tablet- und Pixel-Lauf für Simulator, Sprint, Prüfstand und Live.
- Die MediaBrowser-Tests simulieren Android Auto. Katalog, Starten, Wechseln, Stoppen, Trennung, Autoplay-Schutz und erlaubte Clients geprüft. Die Navigationsansage wurde über Audiofokus simuliert. Kein echter Anruf, kein physischer Lautsprecherwechsel.
- **Android-Auto-Projektion über das A53 bestanden.** Der erste DHU-Versuch am Pixel-AVD zeigte nur eine Transportverbindung. Das dortige Android-Auto-Abbild meldete Inkompatibilität. Daraufhin die Desktop Head Unit 2.0 mit dem A53 (Android Auto 18.2.664664-release) verbunden. Gerät und App blieben unverändert installiert. Der Entwicklermodus war bereits aktiv.

### Android Auto · A53 über USB, DHU 800 × 480

| Schritt | Beobachtung |
|---|---|
| Verbinden | Protokoll 1.7, erfolgreiche Verbindung. FakeMotor als Medien-App verfügbar, zunächst „Motor aus“. |
| Katalog und Start | Motorliste sichtbar. V8 klassisch per Touch ausgewählt. Zunächst GPS-Suche, anschließend „Live-Fahrt läuft“. |
| Vor und zurück | Alle sieben Profile erreicht. Titel, Bild und Akzentfarbe wechseln. Vorwärts vom letzten zum ersten und rückwärts zum letzten Profil geprüft. |
| Pause und Wiedergabe | „Motor aus“ und kein aktiver DriveService im Vordergrund. Erneuter Start auf V8 Sport erfolgreich. |
| Trennen bei laufendem Motor | Nach Beenden der DHU kein aktiver DriveService mehr. |
| Wiederverbinden | FakeMotor zeigte V8 Sport mit „Motor aus“. Kein unerwünschter Neustart. |
| Abschluss | DHU und temporärer Server beendet, keine Portweiterleitung und kein aktiver FakeMotor-Vordergrunddienst zurückgeblieben. |

![Android Auto mit den FakeMotor-Motoren](qa098/katalog.png)

![Motorwechsel, Rücksprung und Pause im Android-Auto-Player](qa098/wechsel.jpg)

Die Screenshots dokumentieren die Anzeige und die Steuerung im Stand. Nicht gemessen wurden Klangqualität, Latenz am Fahrzeug, Positionsgenauigkeit oder Verhalten bei echter Fahrt. Ein ADB-Verbindungstest ersetzt auch keine Google-Freigabe.

## 7. Build, Sprachen und Datenschutz

**Gradle erfolgreich, 2 min 16 s.** Release-Lint 0 Fehler und 25 Warnungen. Davon 14 UseKtx, 3 GradleDependency, 2 NewerVersionAvailable, 2 InlinedApi, je 1 OldTargetApi, UnusedAttribute, ExportedService und DataExtractionRules. Die wichtigsten Prüfpunkte:

- `CarMediaService` wird für Medienbrowser exportiert. `onGetRoot` prüft über `mayControlEngine` Android Auto, eigene UID, System-UID und vorinstallierte System-Apps. Der Test für unbekannte Clients bestand. Vor 1.0 bewusst entscheiden, ob alle vorinstallierten Apps nötig sind. Keine pauschale Berechtigung ergänzen, ohne Android Auto zu testen.
- `DriveService` und der FileProvider sind nicht exportiert. Freigaben verwenden temporäre URI-Berechtigungen. Aktive Aufzeichnungen und ZIP-Freigabe wurden instrumentiert geprüft. `allowBackup=false` ist gesetzt. Explizite Android-12+-Regeln für Gerätemigration und Sicherung prüfen, insbesondere für Fahrten.
- Standort, Bluetooth, Internet, Vordergrunddienst, Benachrichtigungen und Wake-Lock sind im Manifest deklariert. Der Wetterabruf formatiert Breite und Länge auf eine Dezimalstelle, die Höhe auf 50 m, und nutzt HTTPS. Das ist eine statische Prüfung, kein Mitschnitt des Verkehrs. Ein vollständiger Fahrt-Export kann sensible Daten enthalten.
- BLE-Audiotypen ab API 31 werden als Konstanten verglichen. Das Scan-Attribut gilt ebenfalls ab 31. Für API 26–30 wurde kein echtes Gerät geprüft. Ziel-API 36 separat von der SDK-37-Kompilierung bewerten.
- **Übersetzungen:** 550 String-IDs im Standardordner, 548 deutsche. Nur App-Name und Yamaha-Modell fehlen absichtlich in Deutsch, beide `translatable=false`. Auswahl von Sprache und Musik für Deutschland, Österreich, Schweiz sowie Englisch als Rückfall im Ressourcentest bestanden. Keine vollständige Sichtprüfung aller Texte.
- Beim Build der isolierten Testkopie meldete die Ressourcenverarbeitung für `guide_start` in beiden Sprachen eine Formatwarnung wegen mehrfacher Prozentzeichen. Der Text wird ohne Formatargumente gelesen. Bei einer späteren Änderung `formatted="false"` prüfen. Diese Warnung ist nicht Teil der 25 Lint-Meldungen.

## 8. Reproduktion und Nachweise

Aus dem Projektverzeichnis in PowerShell mit Android SDK, JDK und Gradle-Wrapper. Die Android-Testpakete nur auf isolierten Testgeräten verwenden. Einige Tests erteilen Laufzeitberechtigungen und schreiben Testdaten. Die Debug-APK kann die signierte GitHub-App nicht direkt aktualisieren.

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :core:test --rerun :core:renderWav :app:lintRelease --continue --console=plain
adb -s <AVD> install -r app/build/outputs/apk/debug/app-debug.apk
adb -s <AVD> install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s <AVD> shell am instrument -w -r info.meuse24.fakemotor.test/androidx.test.runner.AndroidJUnitRunner
```

- Core-XML in `core/build/test-results/test`, Lint in `app/build/reports/lint-results-release.html`. Build-Ausgaben können bei einem neuen Lauf überschrieben werden.
- Unter `ablage/qa098/` liegen u. a. `build.log`, `drive.txt`, `landdrive.txt`, `emutest.log`, `tablet.log`, `repeat1.log` bis `repeat3.log`, `pixel2.log`, `pixel3.log`, `matrix*.log`, `probe.log`, `short.log`, `dhu.err`, `eval.py` und verkleinerte Sichtkontrollen. Die lokale Kontrollkopie unter `check/` ist kein Bestandteil der App.
- Replay über die bereits kompilierten Testklassen mit den Argumenten Eingabepfad, separater Ausgabepfad und GPS-only-Schalter. `false` bezeichnet Sensorfusion, `true` reines GPS. Das lokale Auswerteskript liest die acht resultierenden CSVs sowie die neu erzeugten WAVs. Die Originalfahrten blieben unverändert.

## 9. Vor der Produktionsentscheidung

1. **Zuerst reproduzieren.** Zwei reale ARM-Geräte, eins mit kleinem Bildschirm. Je zehn Motorstarts kalt und warm. Nach bestätigtem Motorlauf sofort +, dann Gas halten und zweimal hochschalten. Erwartung: erster Gang sichtbar, durchgehend Gas und Gang 3 nach zwei weiteren Schaltungen. Kein Absturz beim Verlassen oder erneuten Öffnen. Bei Abweichung Zeitpunkt, Gerät und anonymisierten Stack sichern.
2. **Tests stabilisieren.** Freien Start im Ranglistentest explizit setzen. Die Originalsuite anschließend ohne Wiederholungen durchlaufen lassen. Radio, Loop und Temperatur mit kontrollierten Ausgangsbedingungen erneut testen. Die Änderungen sind Vorschläge, nicht umgesetzt.
3. **Im Stand im Auto.** Tatsächliche Android-Auto-Projektion, Auswahl aller Motoren, Pause, Trennung, Wiederverbindung, Telefonat und Navi-Ansage testen. Bei fremder Audioquelle darf die App nicht selbstständig Musik starten. Warnsignale müssen hörbar bleiben.
4. **Probefahrt.** Vorher einrichten. Nur Beifahrer bedienen die App unterwegs. Eine vergleichbare Strecke mit und ohne OBD2, konstantes Tempo, Ausrollen, sanftes Bremsen, Steigung und GPS-Ausfall beobachten. Lastreaktion, Schaltpendeln und Bluetooth-Verzögerung notieren. Nur bereinigte Daten teilen.

**Entscheidung:** Die vorliegenden Messungen rechtfertigen weitere Tests der 0.9.8. Für eine uneingeschränkte 1.0-Empfehlung fehlen ein stabiler Android-Durchlauf, die Einordnung des nativen Absturzes und die reale Fahrzeugprüfung.

## 10. Nachprüfung am 01.01.2027 nach lokalen Änderungen

Die Abschnitte 1 bis 9 beziehen sich auf den ursprünglichen Stand. Diese Nachprüfung gilt für den geänderten Arbeitsbaum, Debug-APK auf dem isolierten M24TabletStore (API 35). Die signierte App auf dem A53 blieb unverändert.

| Auffälligkeit | Ursache oder Hypothese und Änderung |
| --- | --- |
| Bestenliste | Der neue Ampelstandard ließ beide Testfälle dieselbe Liste verwenden. Der Test setzt den klassischen Start explizit und vergleicht wieder zwei getrennte Top Ten. |
| Radio | Globale Wiedergabedaten erlauben keine eindeutige Zuordnung zum Titelsong. Der Test prüft den eigenen Player und den Fokus des simulierten Radios über 2,5 Sekunden. |
| Musikschleifen | Feste Wartezeiten konnten den asynchronen Sprung verpassen. Der Test wartet auf die Bestätigung und prüft Positionen vor und nach dem Schleifenübergang für beide Sprachen. |
| Abkühlung | Die Wetterabfrage konnte während des Tests die Umgebungstemperatur ändern. Der Test isoliert die Simulation von der Abfrage und prüft 25 ± 5 °C direkt beim Start über das Modell. Die MediaSession wird separat getestet. |
| Schalten, Ampel und Pedale | Ein fester Startzeitpunkt und das Warten auf vollständigen UI-Leerlauf waren bei laufender Animation unzuverlässig. Die Tests warten auf Fensterfokus, Motordrehzahl, Startphase oder Pedalwert. Fehler bei der Eingabe nennen Aktion und Position. |

Der frühere native Absturz und die System-UI-Hänger auf dem Pixel-Emulator bleiben separat zu beobachten. Ein erfolgreicher Tablet-Lauf klärt ihre Ursache nicht.

### Ergebnisse der Nachprüfung

- Android Lint für Debug und Release jeweils von 25 Warnungen auf 0 Warnungen und 0 Fehler. Keine globale Baseline. Der exportierte MediaBrowser hat eine lokale Ausnahme mit Verweis auf die Clientprüfung. Die BLE-Berechtigung ist als API 31 markiert. Backup und Geräteübertragung sind explizit ausgeschlossen.
- Build mit Android SDK 37.1, Ziel-API 37, Mindest-API 26, Kotlin 2.5.0 und Compose BOM 2026.12.00. Der Material-3-Regler wurde an die geänderte Schnittstelle angepasst. Separate Kotlin-Compilerhinweise unter anderem zu ignorierten Rückgabewerten bleiben bestehen.
- Core 140/140 ohne übersprungene Tests. Android 51/51 in 173,7 Sekunden. Zusätzliche Prüfung von Schalten bei gehaltenem Gas, Pedaldruck und getrennten Touchflächen in drei Konfigurationen.

| Nutzgröße in dp | Schrift | Ergebnis |
| --- | --- | --- |
| 480 × 240 quer | 100 % | 3/3 |
| 320 × 640 hoch | 130 % | 3/3 |
| 800 × 500 quer | 130 % | 3/3 |

Der vollständige Lauf und die neun Zusatzprüfungen liefen vor der letzten Ergänzung der Backup-Regeln für Android 8 bis 11. Die Änderungen an der Ziel-API und den Bibliotheken sollten vor Freigabe auf einem aktuellen Android-Gerät und mit Android Auto erneut geprüft werden.

Mit der finalen Debug-APK bestanden erneut 7/7 gezielte Tests in 32,9 Sekunden (Radio, Abkühlung, Medienzugriff, Musikschleifen, Bestenlisten, Ampel und Schalten bei gehaltenem Gas).
