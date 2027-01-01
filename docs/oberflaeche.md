# Leitfaden: Bedienelemente ersetzen oder neu entwickeln

Für Überarbeitungen der Oberfläche, auch durch andere. Aussehen, Anordnung und Animationen sind frei. Dieser Abschnitt beschreibt, was gleich bleiben muss, damit Klang, Fahrt und gespeicherte Werte weiter funktionieren.

## Grenzen

- Zur Oberfläche gehören `MainActivity.kt` (Navigation, Farben), `DriveScreen.kt`, `Dashboard.kt`, `CockpitMeters.kt`, `CockpitFinish.kt`, `DynoControls.kt`, `SoundScreen.kt`, `WorkshopScreen.kt`, `SettingsScreen.kt`, `CockpitTour.kt`, `ObdSettings.kt`, `BlePicker.kt`, `DiagnosticsScreen.kt`, `InfoScreen.kt`, `DriveCharts.kt`, `Pedals.kt`, `ShiftControls.kt`, `RealDrivePanel.kt`, `Components.kt`, `Logo.kt` und `app/src/main/res`.
- **Nicht ändern:** das Modul `:core`, `EngineAudio.kt`, `PhoneSensors.kt`, `DriveRecording.kt`, `DriveService.kt`, `Interruptions.kt`, `ThemeSong.kt` und `SettingsStore.kt`, `OutsideTemperature.kt`, `RoughLocation.kt`. `EngineViewModel.kt` ist die Schnittstelle zur Oberfläche: Ergänzen ist möglich, Vorhandenes umbenennen oder entfernen nicht.
- Die Oberfläche rechnet nichts selbst. Drehzahl, Tempo, Gang und Last kommen fertig aus `:core`.
- **Texte nie fest in den Code schreiben:** Pflege Texte in `values/` (Englisch) und `values-de/` (Deutsch). Neben `strings.xml` gibt es `tour.xml` für den Lernmodus und `obd.xml` für die Adaptereinrichtung. Fehlt die deutsche Fassung, meldet `:app:lintDebug` einen Fehler. Namen von Motoren, Betriebsarten, Fahrten und Fahrzuständen liefert `Labels.kt`.
- Technik ist Jetpack Compose, minSdk 26. Eine Game-Engine würde Navigation, Tests und Lebenszyklus ersetzen und ist nicht vorgesehen.

## Schnittstelle: lesen

| Wert | Quelle | Bereich |
|---|---|---|
| Drehzahl, Last | `model.status.rpm`, `.load` | 0 bis Höchstdrehzahl, 0–1 |
| Tempo, Gang, Fahrzustand | `model.status.drive` | m/s, 0 für N oder Gang ab 1, `DriveState`; **null** bei stehendem Motor und im „Prüfstand“ (`DriveMode.hasDrive`) |
| GPS, Freigabe, erkannte Lage, laufende Aufzeichnung | `model.phoneStatus`; ob aufgezeichnet werden soll: `model.recordDrives` | nur in „Live“ aktuell |
| Pedale einer fertigen Fahrt | `model.status.drive?.pedal`, `.brake` | 0–1 |
| Eingaben und Einstellungen | `model.controls` | siehe `EngineControls`, `DriveSettings` |
| Motor (Name, Leerlauf, Höchstdrehzahl, Gänge) | `model.controls.profile` | alle Motoren: `EngineProfile.all`; angezeigter Name: `stringResource(profile.label)` |
| Verlauf der letzten 30 s | `model.history` | rund 10 Werte pro Sekunde |
| Motortemperatur, Außentemperatur | `model.engineCelsius`, `model.outsideCelsius` | °C; außen **null**, wenn kein Abruf aus den letzten drei Stunden da ist. Dann zeigt das Cockpit einen Strich, Antippen ruft `model.refreshOutside()` oder fragt nach dem Standort (`rememberLocationRequest`) |
| Restwärme in der Motorliste | `model.temperatureOf(profile)` | In °C. `profile.thermal.state(celsius)` liefert den [Wärmezustand](temperatur.md) für Farbe und Vorlesetext. |
| Sprint | `model.controls.sprintActive`, `model.sprintReading`, `model.sprintBest` | [Startampel, laufender Versuch und Referenzfahrt](sprint.md). Die Sprintuhr und die Aktionen ersetzen die Auswahl für Fahrt und Schaltung. Das Hauptmenü bleibt erreichbar. |
| Einheiten der Anzeige | `model.speedUnit`, `model.temperatureUnit` | Umrechnung nur über `Units.kt`, gerechnet wird in m/s und °C |
| Fehler der Tonausgabe | `model.status.error` | Text oder null, muss sichtbar bleiben |

- `status` ändert sich bei jedem Bild. Für Zahlen, die niemand so schnell liest, `calmStatus` verwenden (4-mal pro Sekunde).
- **Skalen nie fest verdrahten:** Die Höchstdrehzahl liegt je nach Motor bei 3.200 bis 8.500 U/min, die Gangzahl bei 6 bis 8. Hintergrundbilder mit aufgemalter Skala bräuchten eine Fassung je Motor. Beim Motorwechsel kann die Drehzahl kurz über der neuen Skala liegen, die Nadel muss am Ende stehen bleiben.

## Schnittstelle: steuern

| Element | Aufruf |
|---|---|
| Gas, Bremse | `model.change { it.copy(pedal = v) }`, `brake = v`, jeweils 0–1 |
| Motor an/aus | `ignitionOn` umschalten und dabei `pedal` und `brake` auf 0 setzen |
| Betriebsart, fertige Fahrt | `mode` bzw. `scenario` setzen, ebenfalls Pedale auf 0 |
| Hoch-/Herunterschalten | `model.shift(1)`, `model.shift(-1)` |
| Motor wählen | `model.selectProfile(...)`, **nicht** `copy(profile = ...)`: Nur so werden Leistung und Klangregler des Motors geladen |
| Werkstatt | Serie oder Stage über `workshop` mit `powerPs = null`. Eigene PS über `Workshop.Stock` mit `powerPs` zwischen `Vehicle.MIN_PS` und `Vehicle.MAX_PS`. |
| Automatik beim Selbstfahren | `autoNeutral` wählt N oder D. Bei fertigen und echten Fahrten erzwingt `driveSettings` die Fahrstellung. |
| Übrige Einstellungen | `model.changeSettings { ... }`, Lautstärke über `model.change { it.copy(volume = v) }` |
| Aufzeichnung echter Fahrten | `model.changeRecordDrives(on)`, nach dem Erteilen der Standortfreigabe `model.updatePhone()` |
| Titelsong an/aus | `model.changeThemeSong(on)` |
| Klangregler | `model.tune(parameter, v)`, 0–2, dabei ist 1 der Klang des Profils |
| Probe-Gangwechsel | `model.previewShift()` beim **Loslassen** von „Schaltruck“ und „Schaltgeräusche“, nicht während des Ziehens |

Gespeichert wird dabei automatisch. Die Oberfläche greift nie selbst auf SharedPreferences, `EngineAudio` oder den Audio-Thread zu.

## Navigation und Instrumente

Seit 0.9.8 liegt die Gangwahl links, im Querformat unter dem M24-Logo. Gas bleibt rechts. Die Canvas-Zeichnungen geben Instrumenten, Startampel und Bedienelementen durch Lichtkanten und Schatten räumliche Tiefe. **Info** verlinkt direkt unter der Einleitung die deutsche oder englische [Homepage](https://meuse24.github.io/FakeMotor/).

Die App startet im Cockpit. Das Menü oben rechts enthält Simulator, Sprint, Live und Prüfstand. Unterhalb der Trennlinie stehen Werkstatt, Setup, Diagnose und Info. Auf schmalen Bildschirmen zeigt die Taste nur das Menüsymbol. Ein Häkchen kennzeichnet den aktuellen Modus im Menü.

Die **Werkstatt** ist auch über die Motorauswahl erreichbar. Dort liegen die vier festen Abstimmungen und **Eigene Leistung** mit dem einzigen PS-Regler. Die Hörprobe nutzt die gewählte Stufe. Der Serienvergleich schaltet sofort um.

Das Setup hat die Bereiche „Motor und Ton“, „Fahren“ und „Allgemein“. Die Zeilen zeigen aktuelle Werte und lassen sich unabhängig aufklappen. **Setup → Klang** öffnet die Klangregler direkt unter der Motorauswahl. Musik, Lautstärke, Ausgabe und Tonverzögerung stehen zusammen unter „Tonausgabe und Musik“. Zurück führt von dort ins Setup, von den aufgezeichneten Fahrten zur Diagnose und von den Hauptseiten ins Cockpit. Das gilt für die Zurück-Taste im Kopfbereich und die Android-Zurück-Geste.

| Modus | Zusätzliche Anzeigen bei ausreichender Höhe |
|---|---|
| Simulator | Der segmentierte Balken zeigt die Motorlast aus `status.load`. Sie kann vom Pedaldruck abweichen. |
| Sprint | Die Zeitmessung hat Vorrang. Die zusätzlichen Messbalken entfallen. |
| Live | Beschleunigung links vom Nullpunkt beim Bremsen, rechts beim Beschleunigen. Dazu Motorlast und bei Standortfreigabe der Verlauf der letzten 15 Sekunden aus `model.history`. |
| Prüfstand | Drehzahl relativ zur Drehzahlgrenze und Last der letzten 15 Sekunden. Die Messwerte stammen direkt aus dem Motorstatus, da es im Prüfstand keine Fahrtdaten gibt. |

## Verhalten, das erhalten bleiben muss

- **Gas:** wirkt nur bei eingeschaltetem Motor, sonst ist das Pedal gesperrt und abgeblendet.
- **Pedale:** Die Unterkante der Metallplatte entspricht 0 %, die Mitte rund 56 % und das obere Zehntel 100 %. Oberhalb und unterhalb bleibt der Wert am jeweiligen Anschlag. Zeichnung und Gestenauswertung teilen sich `PlateRange`. Die Pedale federn beim Loslassen auf 0, auch wenn die Geste abgebrochen wird (`finally` in `Pedal`). Sonst gibt der Motor dauerhaft Gas.
- **Mehrere Finger:** Gas halten und gleichzeitig schalten muss gehen. Jedes Element verfolgt nur seinen eigenen Finger; Gesten nicht zentral für den ganzen Bildschirm abfangen. `Pedal` und `ShiftPaddle` sind die Vorlage.
- **Schalttasten:** lösen beim Berühren aus, nicht erst beim Loslassen. Sichtbar nur bei `mode == DRIVE` und `controls.driveSettings.manualShift`. Dieser Wert ist bei fertigen und echten Fahrten immer falsch; `controls.settings.manualShift` wäre der falsche.
- **Fertige Fahrten:** Pedale zeigen nur an und nehmen keine Eingaben an.
- **Live:** keine Pedale. Ein Fehler der Aufzeichnung (`phoneStatus.recordingError`) muss sichtbar bleiben, ebenso, dass aufgezeichnet wird.
- **Diesel:** „Schubgurgeln“ ist gesperrt, wenn `profile.afterfire` 0 ist.
- **Bildschirm:** bleibt an, solange der Motor läuft (`KeepScreenOn`). Beim Verlassen der App stoppt der Motor, außer in „Live“ mit Standortfreigabe (`DriveService`); beim Drehen des Handys läuft er weiter.
- Keine zusätzlichen Bedientöne: Sie würden den Motorklang überlagern.

## Grafik und Leistung

- Der Klang hat Vorrang. Ziel auf dem Galaxy A53 sind 60 Bilder pro Sekunde und höchstens ein Tonaussetzer in 15 Minuten. Beim Messen den ersten Durchlauf getrennt ausweisen und alle Durchläufe mit derselben Build-Variante und denselben Eingaben vergleichen.
- `Pedal` fordert beim ersten Kontakt mit `requestUnbufferedDispatch` direkte Eingaben an. Bei schnellen Richtungswechseln kann eine extrapolierte Position den Druck verfälschen. Bleibt der Druck gleich, entfällt die erneute Aktualisierung der Motorsteuerung.
- Der Drehzahlmesser zeichnet in einer eigenen Ebene. Die Last- und Beschleunigungsbalken beobachten die Anzahl leuchtender Segmente. Die Menüs beobachten die Sprintsperre über `derivedStateOf`.
- Feststehendes (Rahmen, Skala, Leuchteffekte) einmal zeichnen und zwischenspeichern, pro Bild nur Bewegliches: `graphicsLayer { rotationZ = ... }` für Nadeln, `drawWithCache` für Skalen. Werte erst beim Zeichnen lesen, dann entfällt das Neuaufbauen der Oberfläche.
- Unschärfe, große Schatten und Partikel sparsam einsetzen. `Modifier.blur` und eigene Shader (`RuntimeShader`) gibt es erst ab Android 12 bzw. 13, minSdk 26 braucht dafür eine einfache Variante.
- Im Zeichnen keine Objekte in Mengen anlegen und keine Bilder laden.
- `rpm` ist bereits geglättet. Zusätzliche Animation der Nadel macht sie nur träge gegenüber dem Klang.
- Vektorgrafik (`VectorDrawable`) bevorzugen. Fotos und Texturen als WebP in `drawable-nodpi`, in Anzeigegröße.
- Leistung im Release-Build beurteilen, Debug-Builds sind deutlich langsamer.

## Layout und Zugänglichkeit

- Ab 440 dp verfügbarer Breite nutzt das Cockpit im Querformat zwei Spalten. Reicht die Höhe rechts für Pedale und Zündung zusammen nicht aus, sitzt die Starttaste links unter den Instrumenten. Unterhalb der Mindesthöhe lässt sich das Cockpit über die Instrumente scrollen.
- Im Setup reserviert die Zeile zuerst Platz für den Schalter. Die Beschriftung darf umbrechen und die Zeile über 48 dp hinaus vergrößern.
- Die App zeichnet bis unter die Systemleisten; die Abstände aus `Scaffold` übernehmen.
- Tippflächen mindestens 48 dp. Zustände nie nur über Farbe zeigen. Text und Werte als echter Text, nicht als Teil eines Bildes.
- Selbst gezeichnete Elemente brauchen `semantics` (Beschreibung, Rolle, Aktion) für Vorlesefunktion und Tests.

## Tests und Abnahme

- `TwoFingerShiftTest` sucht nach sichtbaren Texten und Beschreibungen: „Motor starten“, „Motor stoppen“, „Gas“, „Hochschalten“, „Gang 3“, „Gas“ mit Prozentwert und „Gas ▲“. Werden sie geändert, muss der Test mitgeändert werden.
- `cockpitControlsHaveSeparateTouchTargets` prüft Starttaste, beide Pedale und beide Schalttasten auf mindestens 48 × 48 dp und Überschneidungen. Im Hochformat und bei 480 × 240 dp im Querformat ausführen.
- `pressureFollowsEachMetalPlate` prüft beide Pedale bei 0, 50, 100, 25, 75 und erneut 50 % sowie die Rückkehr auf null beim Loslassen. `shiftsWhileGasIsHeld` erwartet beim Schalten weiterhin 100 % Gas.
- Bei 400 × 240 dp über die Instrumente nach oben wischen. Die Starttaste muss vollständig erreichbar sein. Bei 320 × 568 dp und 200 % Schriftgröße im Setup die Musikoption prüfen. Beschriftung und Schalter müssen nebeneinander vollständig sichtbar sein.
- Danach prüfen: `.\gradlew :core:test`, die Gerätetests (siehe [README](../README.de.md)), alle Motoren, alle drei Betriebsarten, Hoch- und Querformat, Motorwechsel während der Fahrt, Loslassen aller Pedale.

## Rechte und Übergabe

- Nur eigene oder frei lizenzierte Grafiken und Schriften, Lizenz und Quelle je Datei notieren. Keine Markennamen, Logos oder nachgebauten Originalinstrumente echter Hersteller.
- Für die Übergabe am einfachsten: ein eigener Git-Branch ab dem aktuellen Stand. Reicht jemand nur Entwürfe ein, werden gebraucht: Bildschirme als Bild, Einzelteile getrennt (Hintergrund, Nadel, Pedal in Ruhe und gedrückt), Farben, Schriften und Maße in dp.

## Cockpit ab 0.9.9

Die Carbonstruktur in `CockpitFinish.kt` entsteht aus einer kleinen, wiederholten Canvas-Kachel. Sie bleibt zwischen den Instrumenten sichtbar. Das geschlossene Zifferblatt hat einen deckenden Graphitverlauf. Lastanzeige, Beschleunigungsanzeige und kompakter Drehzahlbalken liegen auf einer deckenden Fläche.

Pedale, Motorauswahl, Hauptmenü und Streckenauswahl teilen sich `cockpitFrame`. Bei ausgeschaltetem Motor wird nur der Inhalt des Gaspedals abgedunkelt. Das erhält den Hintergrund und den Kontrast zum Carbon. Die aktive Pedalfarbe bleibt am Rand sichtbar.

[Hochformat](qa099/cockpit.png) · [Querformat](qa099/cockpit-quer.jpg) · [Sprint und Auswertung](sprint.md)
