# M24 FakeMotor

[English](README.md) · [Fragen und Ideen](https://github.com/meuse24/FakeMotor/discussions) · [Fehler melden](https://github.com/meuse24/FakeMotor/issues/new/choose)

**Entwicklungsstand 0.9.9 · Build 20 · Android ab 8.0**

Im [Cockpit](docs/oberflaeche.md) hebt sich die Carbonstruktur von den deckenden Instrumenten und einheitlichen Bedienelementen ab. Bei einer neuen [Sprint-Bestzeit](docs/sprint.md) siehst du deine Zeit vor dem Feuerwerk. In der Auswertung bleibt **OK** beim Scrollen sichtbar. Über **Menü → Info** erreichst du die [Homepage mit Trailer und Hörproben](https://meuse24.github.io/FakeMotor/).

Die App bereitet die Audioausgabe vor dem Motorstart vor. Details findest du in den [Messungen am A53](docs/performance-0.9.9-a53.md), im [Gerätetest](docs/testbericht-0.9.9-a53.md) und im [Bericht zum Refactoring](docs/refactoring-0.9.9.md).

[Veröffentlichte APK 0.9.8 herunterladen](https://github.com/meuse24/FakeMotor/releases/download/v0.9.8/M24-FakeMotor-0.9.8.apk) · [Offener Test bei Google Play](https://play.google.com/apps/testing/info.meuse24.fakemotor) · [Website mit Hörproben](https://meuse24.github.io/FakeMotor/) · [FAQ](https://meuse24.github.io/FakeMotor/#faq)

FakeMotor erzeugt Motorklang in Echtzeit. Im Modus **Live** folgt der Klang deiner Fahrt über GPS und Bewegungssensoren. Ein OBD2-Adapter ist optional. Im **Simulator** kannst du alle sieben Motoren im Stand ausprobieren, vom klassischen V8 bis zum Raumschiff.

## Installation und Updates

- **GitHub** – Öffne die heruntergeladene APK auf dem Handy. Wenn Android nachfragt, erlaube dem Browser die Installation aus dieser Quelle. Danach kannst du die Erlaubnis wieder entziehen. Die GitHub-Version 0.9.7 lässt sich direkt aktualisieren.
- **Google Play** – [Öffne die Testseite](https://play.google.com/apps/testing/info.meuse24.fakemotor) und tritt dem Test bei. Öffne anschließend mit demselben Konto die [Store-Seite](https://play.google.com/store/apps/details?id=info.meuse24.fakemotor). Der offene Test für 0.9.7 wurde eingereicht. Der Zugang hängt von der Freigabe und der Verfügbarkeit für dein Konto ab.
- **Wechsel zwischen GitHub und Google Play** – Sichere wichtige Fahrten vorher. Bei unterschiedlichen Signaturen verlangt Android eine Deinstallation. Dabei gehen Einstellungen und lokale Aufzeichnungen verloren.

<details>
<summary>Prüfsumme der GitHub-APK 0.9.8</summary>

SHA-256 für <code>M24-FakeMotor-0.9.8.apk</code>

```text
b0e9801120d86fa8d68dff3bd8977a28449b39a6b1ec28d99b8a4a739a4d1c97
```

</details>

## Erste Schritte

1. Starte im **Simulator** und probiere im Stand die virtuellen Pedale aus.
2. Richte **Live** vor Fahrtbeginn ein. Befestige das Handy, erlaube den genauen Standort und starte den virtuellen Motor. Halte Warnsignale hörbar.
3. Wenn du Fahrzeugdaten nutzen möchtest, [teste den Adapter im Stand](#obd2-livedaten-beta). Version 0.9.8 unterstützt Bluetooth Classic und kompatible BLE-Adapter.

[Änderungen in 0.9.8](https://github.com/meuse24/FakeMotor/releases/tag/v0.9.8) · [Android Auto](#android-auto) · [OBD2-Fehlersuche](docs/obd2.md#fehlersuche) · [Datenschutz](PRIVACY.md)

<img src="site/media/de-1.webp" width="210" alt="Cockpit"> <img src="site/media/de-2.webp" width="210" alt="Sprint"> <img src="site/media/de-3.webp" width="210" alt="Simulierte GPS-Fahrt"> <img src="site/media/de-6.webp" width="210" alt="Prüfstand">

Beim ersten Start zeigt der **Lernmodus** direkt im Cockpit die Motorwahl, Starttaste, Bedienung und das Hauptmenü. Du kannst ihn überspringen und bei ausgeschaltetem Motor unter **Setup → Lernmodus starten** wiederholen.

## Cockpit

Oben rechts wechselst du zwischen Simulator, Sprint, Live und Prüfstand. Dort findest du auch Werkstatt, Setup, Diagnose und Info. Im **Setup** siehst du die aktuellen Werte schon in der Übersicht. Tippe auf eine Zeile, um die Optionen auf- und wieder zuzuklappen. **Klang** öffnet die Klangregler direkt.

| Bereich | Einstellungen |
|---|---|
| Motor und Ton | Motor, Klang, Tonausgabe und Musik einschließlich Tonverzögerung |
| Fahren | Getriebe und Reaktion, Sprint Challenge, OBD2-Livedaten |
| Allgemein | Einheiten und simulierte Sensorfehler |

**Bildschirm aus:** Ein laufender Motor bleibt beim Sperren in allen Modi hörbar. Beim Wechsel zu einer anderen App läuft nur Live weiter. Du kannst den Motor in der Benachrichtigung stoppen, sofern Benachrichtigungen erlaubt sind.

- **Simulator** – Wähle **Selbst fahren** und **Auto** oder **Hand**. Die Automatik startet beim Selbstfahren in **N**. Links im Cockpit wählst du **D** zum Fahren oder **N** zum freien Hochdrehen und Ausrollen. Bei Gas und Bremse entspricht die Unterkante der Metallplatte 0 %, die Mitte etwa 56 % und das obere Zehntel 100 %. Beim Loslassen federt das Pedal zurück. Die Motorlast unter dem Tacho kann vom Pedaldruck abweichen.
  - Bei **Hand** kannst du Gas halten und mit dem zweiten Finger links auf **+** oder **−** tippen. Aus dem ersten Gang schaltest du mit **−** in den Leerlauf.
  - Im niedrigen Querformat wandert die Starttaste nach links unter die Instrumente. In sehr kleinen Fenstern kannst du über die Instrumente nach oben wischen, um die unteren Tasten zu erreichen.
- **Live** – Der Beschleunigungsbalken zeigt Bremsen links und Beschleunigen rechts. Nach der Standortfreigabe siehst du bei ausreichendem Platz den Verlauf der letzten 15 Sekunden.
- **Prüfstand** – Die grüne Kurve zeigt die Drehzahl im Verhältnis zur Drehzahlgrenze, die blaue die Last. **Leerlauf**, **50 %** und **Vollgas** stellen beide Regler ein. **Hochlauf** fährt bei laufendem Motor in rund acht Sekunden vom Leerlauf bis zur Drehzahlgrenze und kehrt zum vorherigen Drehzahlwert zurück. Die Last bleibt dabei gleich. **Stopp** setzt die Drehzahl auf Leerlauf. Auch das Bewegen eines Reglers bricht den Test ab.

Auf kleinen Displays entfallen einzelne Zusatzanzeigen und Schnellwahltasten. Über **☰** erreichst du das Menü auch dann, wenn der Modusname keinen Platz hat. Mit dem Zurück-Pfeil oder der Android-Zurück-Geste kommst du von Klang ins Setup und von dort ins Cockpit.

<img src="site/media/de-7.webp" width="210" alt="Setup"> <img src="site/media/de-5.webp" width="210" alt="Klangregler">

## Werkstatt

Öffne **☰ → Werkstatt** oder tippe im Cockpit auf den Motornamen und dann auf **Werkstatt**. Die Auswahl gilt sofort für den aktuellen Motor und bleibt beim Wechsel erhalten.

| Auswahl | Wirkung |
|---|---|
| Serie | Werksleistung und Originalgetriebe |
| Stage 1 | Mehr Durchzug in der Mitte, kräftigerer Klang und kürzere Schaltzeiten |
| Stage 2 | Mehr Spitzenleistung, kürzere Übersetzung und schnelleres Hochdrehen |
| Stage 3 | Höchste Leistung der drei Stufen und schnellste Gangwechsel |
| Eigene Leistung | 50 bis 1.000 PS mit Serienkennlinie, Seriengetriebe und Serienklang |

Die zehn Regler unter **Setup → Klang** bleiben in allen Varianten aktiv. **Hörprobe** spielt einen Gangwechsel. Mit **Zur Serie** und **Zurück zum Tuning** vergleichst du beide Varianten, solange die Werkstatt geöffnet bleibt. Beim Wechsel zu einer Stage merkt sich die App deine eigene PS-Zahl.

Die graue Kurve zeigt die simulierte Sprintleistung der Serie, die grüne deine Wahl. Die Zeiten darunter vergleichen zwei Vollgasfahrten mit Automatik auf 100 km/h oder 60 mph. Bei der Yamaha Tracer 9 GT+ ergibt die Simulation für 0–100 km/h **3,24 s** in Serie und **2,86 s** mit Stage 3. Im [manuellen Sprint](docs/sprint.md) entscheiden auch Startdrehzahl und Schaltpunkte. In Live beeinflusst die Abstimmung nur die Simulation.

<img src="site/media/de-4.webp" width="240" alt="Motorenwerkstatt">

Beim Update bleiben frühere Stufen ausgewählt. Eigene Teilekombinationen übernimmt die App mit ihrer bisherigen PS-Zahl als **Eigene Leistung**. Frühere Werkstattzeiten findest du in der Sprint-Rangliste unter **Tuning → Archiv** beim jeweiligen Ziel und Starttyp.

## Sprint Challenge im Simulator

Wie schnell schaffst du 0–150 km/h oder 0–100 mph? Öffne oben rechts das Menü und wähle **🏁 Sprint**. Die Stoppuhr erscheint unter dem Tacho. Tippe vor dem Start auf das Zieltempo oder öffne **Setup → Sprint Challenge**. Die Geschwindigkeitseinheit wählst du unter **Setup → Einheiten**.

| Einheit | Sprintziele | Standard | Eigene Ziele | Zwischenzeiten |
|---|---|---|---|---|
| km/h | 80, 100, 150, 200 | 150 km/h | alle 5 km/h | alle 50 km/h |
| mph | 50, 60, 100, 120 | 100 mph | alle 5 mph | alle 20 mph |

Die Auswahl hängt von Motor und Leistung ab. Beim Wechsel der Einheit lädt die App das zuletzt gewählte Ziel und die passenden Bestzeiten und Ghosts. Bestehende km/h-Rekorde bleiben erhalten.

Beim Wechsel zu Sprint stoppt der Motor. **„Ich gegen mich“** läuft in Schleife, auf Englisch **„Me Versus Me“**. Beim Motorstart blendet der Song aus. Unter **Setup → Tonausgabe und Musik → Musik bei Motor aus** kannst du Sprint-Musik und Titelsong gemeinsam abschalten. [Songtexte und Audioformat](docs/sprint-song.md)

1. Starte den Motor im Simulator. Im Leerlauf **N** kannst du bereits Gas geben.
2. Tippe auf **Ampel starten**. Wenn alle fünf roten Lichter erlöschen, drücke **+** für den ersten Gang. Beim freien Start beginnt die Messung direkt mit **+**. Schalte vor dem Drehzahlbegrenzer hoch.
3. Am Ziel bleibt die Zeit stehen. Tippe auf **Auswertung** für die Geschwindigkeitskurven, Zwischenzeiten und Schaltpunkte oder auf **Nochmal** für einen Start aus dem Stand. Der Motor läuft weiter.
4. Mit **×** kehrst du jederzeit zum Simulator zurück. Deine vorherige Wahl zwischen Automatik und Handschaltung bleibt erhalten.

Ein Wert von **−0,18 s** bedeutet, dass du dieselbe Geschwindigkeit 18 Hundertstel früher erreicht hast als bei deiner Bestzeit. Die App speichert Rekorde getrennt nach Motor, Stufe oder eigener PS-Zahl, Ziel, Einheit und Startart. Eigene PS auf Werksleistung zählen als **Serie**. Eine Stage hat auch bei gleicher Leistung einen eigenen Ghost. Beim Zurückwechseln erscheint deine frühere Bestzeit wieder.

**Ampelstart** ist ab Werk aktiv. Über das Zieltempo wechselst du zum freien Start. Eine gespeicherte Auswahl bleibt beim Update erhalten. Starte den Motor und tippe auf **Ampel starten**. Jede rote Lampe hat einen kurzen Ton. Sobald alle fünf Lampen erlöschen und der höhere Startton erklingt, zählt die Zeit inklusive deiner Reaktion. Ein zu früher Gangwechsel ist ein Fehlstart. Tippe auf ↻ für einen neuen Versuch.

**🏆 Bestzeiten** zeigt die Ranglisten für freie Starts und Ampelstarts getrennt. Tippe auf eine Motorzeile für deine zehn schnellsten Zeiten und den direkten Wechsel zur gewählten Konfiguration. Im Rennen zeigt Grün deinen Fortschritt und Gold die Bestfahrt zum gleichen Zeitpunkt.

Die Challenge läuft ausschließlich im Simulator. [Details zu Zeitmessung, Fahrphysik und Rekorden](docs/sprint.md)

## Live im eigenen Auto

- Der Motor folgt GPS, Beschleunigungssensor und Gyroskop. Das Handy darf beliebig, muss aber fest im Auto sitzen: Nach etwa einer Minute Fahrt kennt die App seine Lage („Sensoren aktiv“), bis dahin gilt nur das GPS.
- Nach dem Motorstart darf der Bildschirm aus oder die Navigation offen sein. Bei Ansagen wird der Motor leiser, bei Anrufen stumm.
- Bedienen nur vor der Fahrt oder als Beifahrer. Warnsignale müssen hörbar bleiben.
- Bisher mit einem Auto und zwei Handys (Galaxy A53 und S10e) abgestimmt.

### Android Auto

<img src="docs/android-auto.png" width="480" alt="Motorliste in Android Auto">

FakeMotor erscheint bei den Medien-Apps: Ein Tippen auf einen Motor startet „Live“, Pause stellt ihn ab, Vor und Zurück wechseln den Motor. Vorher einmal am Handy „Live“ öffnen und den genauen Standort freigeben.

Für die APK von GitHub muss Android Auto unbekannte Quellen erlauben: in den Einstellungen von Android Auto unten zehnmal auf „Version“ tippen, dann oben rechts Menü → Entwicklereinstellungen → „Unbekannte Quellen“.

#### Android Auto am PC testen (optional)

Für die Fahrt im Auto brauchst du weder Android Studio noch den Head-Unit-Server. Die folgenden Schritte richten die Desktop Head Unit (DHU) für Entwicklung und Tests ein.

Unter Windows bevorzugt `Start-FakeMotor-DHU.cmd` ein per USB angeschlossenes Handy mit aktiviertem und autorisiertem USB-Debugging. Ohne Handy startet der Launcher FakeMotor auf dem Emulator `Pixel_6a`. Wenn dort nur der Android-Auto-Platzhalter installiert ist, läuft FakeMotor ohne DHU. In PowerShell lässt sich das Ziel mit `-Handy` oder `-NurEmulator` vorgeben. Für Änderungen am Code vorher in Android Studio auf dem Zielgerät **Run** ausführen.

Die Desktop Head Unit (DHU) im SDK Manager unter **SDK Tools** installieren. Auf dem Android-Gerät Android Auto im Play Store aktualisieren. In den Android-Auto-Einstellungen zehnmal auf **Version** tippen und den Entwicklermodus bestätigen. Im Dreipunktmenü den **Head-Unit-Server** starten. Das Skript richtet die ADB-Weiterleitung auf Port 5277 ein und öffnet die DHU. Beim ersten Verbinden die Abfragen auf dem Gerät bestätigen. Siehe [Google-Anleitung zur DHU](https://developer.android.com/training/cars/testing/dhu).

### OBD2-Livedaten (Beta)

**Ohne Adapter** bleibt die Option ausgeschaltet. Live funktioniert weiterhin mit GPS und den Bewegungssensoren des Handys. Über Bluetooth Classic oder Bluetooth Low Energy (BLE) kann FakeMotor zusätzlich Tempo und Fahrpedalstellung auslesen. Die Standortfreigabe bleibt für Live erforderlich.

[Technische Dokumentation zur OBD2-Integration](docs/obd2.md) · [Abfragen und Adressen](docs/obd2.md#abfragen) · [Fehlersuche](docs/obd2.md#fehlersuche)

#### Erster Test am Fahrzeug

1. Stelle das Auto sicher ab, lass das Fahrpedal los und stoppe den virtuellen Motor. Beende andere OBD-Apps. Für Classic kopple den Adapter vorab in Android. Beim getesteten Vgate iCar Pro 2S heißt der Classic-Eintrag **Android-Vlink** (Kopplungscode 1234). BLE-Geräte lassen sich direkt in der App suchen.
2. Tippe unter **Setup → OBD2-Livedaten** auf **Adapter testen und übernehmen**. Ab Android 12 erlaube bei Bedarf „Geräte in der Nähe“. Die BLE-Suche läuft bis zu zwölf Sekunden. Bis Android 11 tippe für BLE auf **BLE-Adapter suchen** und erlaube die Standortfreigabe. Tippe nur auf deinen OBD2-Adapter. Die Auswahl startet den Test.
3. Lass das Fahrpedal während des gesamten Tests los. **Auto** prüft VW-Konzern · MEB und bei Bedarf Standard-OBD2. Unter **Testoptionen** kannst du auch direkt **MEB** oder **OBD2** wählen. Je Profil dauert der Messlauf etwa zehn Sekunden, zuzüglich Verbindung und Fahrzeugerkennung. Die FIN wird lokal ausgewertet und verworfen. Die fünf zusätzlichen MEB-Abfragen sind optional.
4. Die App aktiviert das Profil mit den meisten brauchbaren Signalen und zeigt die geschätzte Live-Rundendauer. Für fehlende Werte nutzt sie die Handysensoren. Ohne brauchbare Daten, bei Abbruch oder Fehler bleiben die bisherigen Einstellungen erhalten. Bei Fahrzeugwechsel erneut testen. Jeder erfolgreiche Test setzt den Vollgasabgleich zurück. Den genauen Standort für Live kannst du direkt im Setup freigeben.
5. Live verwendet den gespeicherten Adapter ohne erneute Suche. **Gespeicherten Adapter testen** prüft ihn bei Bedarf erneut. Über **Adapteroptionen → Anderen Adapter wählen** kannst du optional auf ein anderes Gerät oder von Classic auf BLE wechseln. Erst ein erfolgreicher Test ersetzt die alte Verbindung. Unter **Adapteroptionen** lässt sich mit **Vollgas abgleichen** die obere Pedalgrenze bestimmen. Den Abgleich nur im Stand in P mit angezogener Parkbremse verwenden. Die App verwendet den zweithöchsten Wert einer zehnsekündigen Messung. Ohne gültigen Abgleich gilt 255 als Obergrenze.
6. Bei Problemen kannst du den Standbericht über **Diagnose teilen** oder **Diagnosedetails → Analyse als Datei speichern** weitergeben. Er enthält Adapter- und Gerätedaten, Abfragen und Antwortzeiten. Die FIN, der Standort und die Bluetooth-Adresse sind ausgenommen.

Beim Vgate iCar Pro 2S erschien der BLE-Zugang im Test als **IOS-Vlink**, der Classic-Zugang als **Android-Vlink**. Die App markiert erfolgreiche Verbindungen mit **✓ Getestet**. Unbekannte Geräte findest du unter **Weitere Geräte anzeigen**. Bei der Ersteinrichtung steht BLE vorn. Später bleibt die gespeicherte Verbindung an erster Stelle, auch wenn ein anderer Adapter schneller war.

#### Live und Testfahrt

Starte den virtuellen Motor in **Live**. Der Adapter ergänzt die Handyberechnung. Nach 900 ms ohne frischen Wert übernimmt das Handy für Tempo und Pedal getrennt. Bei GPS-Ausfall kann frisches Fahrzeugtempo die Geschwindigkeitsschätzung weiter korrigieren. Ohne beide Tempoquellen ist die Schätzung nur vorübergehend verlässlich.

Für eine Testfahrt aktiviere vor dem Start **GPS, Sensoren und OBD2 aufzeichnen** und prüfe im Stand, ob der OBD2-Zähler steigt. Die Aufnahme speichert Tempo und Pedal sowie im MEB-Profil nach Verfügbarkeit zusätzlich Drehmoment. In Version 0.9.8 dient das Drehmoment ausschließlich der Aufzeichnung. Bremsreaktion und Gangwahl entsprechen wieder Version 0.9.5.

Nach dem Anhalten den virtuellen Motor stoppen. Unter **Diagnose → Aufgezeichnete Fahrten** siehst du die OBD2-Analyse der neuesten abgeschlossenen Fahrt. Für eine ältere Fahrt wähle sie einzeln aus. Die Analyse zeigt gültige Werte, Aktualisierungsrate und Lücken über 900 ms je Hauptsensor. Ein Hinweis erscheint, wenn ein erfasstes Signal in den letzten 30 Sekunden keinen gültigen Wert mehr lieferte.

Zum Weitergeben der Fahrt wähle **Teilen → Diagnose → ZIP teilen**. Die lokale Aufnahme enthält die GPS-Route. Der Diagnoseexport lässt die Koordinaten weg. Mehr zu [CSV-Format, Export und Auswertung](docs/obd2.md#aufzeichnung-und-analyse).

**Datenschutz:** Live nutzt den genauen Standort für die Geschwindigkeit. Die Fahrtaufzeichnung ist ab Werk ausgeschaltet. Für die Außentemperatur genügt der ungefähre Standort. Ist er freigegeben, schickt die App in jeder Betriebsart bei jedem Motorstart den auf etwa 10 km gerundeten Ort (vor 0.9.5 etwa 1 km) samt grober Höhe an [Open-Meteo](https://open-meteo.com). Fahrtaufzeichnungen und OBD2-Berichte teilst du nur auf eigene Initiative. Der vollständige Export einer Fahrt enthält die genaue Route. Ausführlich in der [Datenschutzerklärung](PRIVACY.md).

## Fahrphysik und Temperatur

- Jedes virtuelle Auto beschleunigt und bremst nach seiner Art. Bei einer Vollbremsung quietschen die Reifen.
- Jeder Motor hat eine eigene Temperatur. Ein kalter Motor dreht im Leerlauf höher und läuft unruhiger. Beim Wechsel kühlt der bisherige Motor weiter ab. Die App speichert die Restwärme auch über einen Neustart hinweg.
- Tippe auf den Motornamen, um die Temperaturen aller Profile zu sehen. Blau bedeutet kalt, Weiß zeigt die Aufwärmphase, Grün den Betriebsbereich, Orange einen heißen Motor und Rot eine Überhitzung. Beim Raumschiff siehst du die Reaktortemperatur.
- [Temperaturverläufe, Richtwerte und Speicherung](docs/temperatur.md)

## Aufbau

| Ordner | Inhalt |
|---|---|
| `core` | Reines Kotlin ohne Android: Simulation, Lageerkennung, Getriebe, Motor, Klangerzeugung |
| `app` | Oberfläche (Jetpack Compose), Tonausgabe, Handysensoren, Hintergrundbetrieb, Android Auto, Titelsong, Einstellungen |
| `docs` | [OBD2-Integration](docs/obd2.md), [Leitfaden für die Oberfläche](docs/oberflaeche.md), [Aufbau des Motorklangs](docs/motorklang.md), [Vorlagen für den Titelsong](docs/titelsong.md), Bildschirmfotos |
| [`plan.md`](plan.md) | Stand, Entscheidungen, Messwerte, offene Punkte |
| `ablage` | Nur lokal: weitergegebene APKs, Hörproben, Entwürfe, aufgezeichnete Fahrten |

## Bauen

Für den veröffentlichten Stand nutze den [Quellcode des Tags v0.9.8](https://github.com/meuse24/FakeMotor/tree/v0.9.8). Der Entwicklungszweig kann davon abweichen.

Voraussetzung ist Android SDK 37.1 (Pfad in `local.properties`), am einfachsten über Android Studio. minSdk 26 (Android 8.0).

```
.\gradlew :app:assembleDebug      # Debug-Build
.\gradlew :core:test              # Tests der Fachlogik
.\gradlew :core:renderWav         # Hörproben nach core\build\wav
.\gradlew :app:assembleRelease    # APK zum Weitergeben
.\gradlew :app:bundleRelease      # Android App Bundle für Google Play
```

Die Release-APK liegt danach in `app\build\outputs\apk\release`. Das Play-Bundle liegt in `app/build/outputs/bundle/release/app-release.aab`. Für eine neue Play-Version den `versionCode` in `app/build.gradle.kts` erhöhen und den `versionName` anpassen.

### Signatur

`keyandroid.jks` und `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) gehören in den Projektordner und **nie ins Git**. Ohne sie bleibt der Release-Build unsigniert. Sie müssen getrennt gesichert werden: Ohne den Schlüssel sind keine Updates der installierten App möglich.

Debug- und Release-Build haben verschiedene Signaturen. Zum Wechseln auf demselben Handy muss die App deinstalliert werden, dabei gehen Einstellungen und Aufzeichnungen verloren.

## Gerätetests

```
.\gradlew :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb install -r app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
adb shell am instrument -w info.meuse24.fakemotor.test/androidx.test.runner.AndroidJUnitRunner
```

- Nicht `connectedAndroidTest` verwenden: Es deinstalliert danach die App samt Einstellungen.
- Das Handy währenddessen nicht benutzen, ein App-Wechsel lässt `TwoFingerShiftTest` scheitern.
- Gegen einen Release-Build muss die Test-APK mit `apksigner` und demselben Schlüssel neu signiert werden.

Für einen gezielten Cockpit-Test im Hochformat und bei 480 × 240 dp im Querformat genügt nach der Installation dieser Aufruf. Er prüft die Größe und Trennung der Tippflächen, schnelle Pedalbewegungen und das Schalten bei gehaltenem Gas.

```powershell
$klasse = "info.meuse24.fakemotor.TwoFingerShiftTest"
adb shell am instrument -w -e class "$klasse#cockpitControlsHaveSeparateTouchTargets,$klasse#pressureFollowsEachMetalPlate,$klasse#shiftsWhileGasIsHeld" info.meuse24.fakemotor.test/androidx.test.runner.AndroidJUnitRunner
```

Weitere Prüfschritte für Split-Screen und große Schrift stehen im [Leitfaden zur Oberfläche](docs/oberflaeche.md#tests-und-abnahme).

## Aufgezeichnete Fahrten verwalten

Aktiviere im Modus **Live** die Option **GPS und Sensoren aufzeichnen** (mit Adapter **GPS, Sensoren und OBD2 aufzeichnen**) und starte den Motor. Unter **Diagnose → Aufgezeichnete Fahrten** siehst du die neuesten Fahrten zuerst, mit Startzeit, Dauer und Dateigröße. Oben steht der gesamte Speicherbedarf. Eine laufende Aufzeichnung ist gesperrt. Beende sie vor dem Teilen oder Löschen.

Tippe auf einzelne Fahrten oder auf **Alle auswählen**. **Löschen** entfernt nach Bestätigung die ausgewählten Originale dauerhaft. **Teilen** erstellt eine ZIP-Datei mit einer CSV pro Fahrt. Wähle den Datenumfang und dann **ZIP teilen**, um die Ziel-App festzulegen.

| Auswahl | Inhalt |
|---|---|
| Diagnose (Standard) | GPS-Tempo mit Genauigkeit, Beschleunigung, Gyroskop, verfügbare OBD2-Messdaten und relative Zeiten. Für die Motorberechnung am PC geeignet. |
| Komplett | Alle aufgezeichneten Daten einschließlich GPS-Route, Zeitstempeln und Gerätedaten. |
| Individuell | Passe die Häkchen an. Du kannst z. B. das Tempo ohne GPS-Koordinaten teilen. |

Die App verwendet für CSV-Spalten auf Deutsch das Semikolon (`;`) und in allen anderen Sprachen das Komma (`,`). Exporte auf Deutsch haben ein Dezimalkomma (`5,3`), damit Excel sie in deutscher Einstellung per Doppelklick richtig öffnet. In allen anderen Sprachen und in den Originalen auf dem Handy bleibt der Dezimalpunkt. Beim Export gilt die aktuelle App-Sprache für alle Dateien im ZIP, auch für ältere Aufnahmen. Der Fahrtenmanager und das PC-Replay lesen beide Formate.

Die Originale bleiben beim Teilen unverändert. Ohne Datum und Uhrzeit beginnen die Zeitangaben relativ zum Fahrtstart. Auch Bewegungsdaten können Rückschlüsse auf die Fahrt erlauben. [Datenschutz](PRIVACY.md)

## Echte Fahrten auslesen und abspielen

Entpacke eine geteilte Diagnose- oder Komplett-ZIP nach `ablage/fahrten` oder kopiere die Originale mit dem ersten Befehl direkt vom Handy.

Aufzeichnungen liegen auf dem Handy und verschwinden beim Deinstallieren. Sie enthalten den gefahrenen Weg und gehören nicht ins Git; der Ordner `ablage` wird dort nicht erfasst.

```
adb pull /sdcard/Android/data/info.meuse24.fakemotor/files/fahrten ablage
.\gradlew :core:replayDrive -Pfahrt=ablage/fahrten/<Datei>.csv
```

Die Aufzeichnung enthält eine Zeile je Messwert, die Spalten stehen am Anfang der Datei. `replayDrive` schickt sie durch dieselbe Berechnung wie die App und schreibt Tempo, Gang, Drehzahl und Last nach `core\build\fahrt.csv`. Mit `-PnurGps` lässt es die Bewegungssensoren weg.

## Credits

© 2026 MEUSE24 Günther Meusburger. Entwickelt mit Claude Code (Anthropic) und Codex (OpenAI). Titelsong „Null Zylinder, voll Karacho“ und Sprint-Song „Ich gegen mich“ samt englischen Fassungen erstellt mit Suno. Wetterdaten von [Open-Meteo.com](https://open-meteo.com) (CC BY 4.0), kostenlos nur für nicht kommerzielle Nutzung.

## Lizenz

[MIT](LICENSE). Ausgenommen sind die mit Suno erstellten Songs (`theme_song.ogg` und `sprint_song.ogg` in beiden Sprachen, auch in den Promo-Videos). Wetterdaten: [Open-Meteo](https://open-meteo.com), CC BY 4.0.
