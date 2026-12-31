# M24 FakeMotor

[APK herunterladen](https://github.com/meuse24/FakeMotor/releases/download/v0.9.4/M24-FakeMotor-0.9.4.apk) · [Release 0.9.4](https://github.com/meuse24/FakeMotor/releases/tag/v0.9.4) · [Website](https://meuse24.github.io/FakeMotor/)

Android-App, die künstlichen Motorklang in Echtzeit erzeugt: V8 klassisch, V8 Sport, Diesel-Pickup, V8 Grollen, V-Twin, Yamaha Tracer 9 GT+ und ein Raumschiff mit Gangschaltung, mit Schaltgeräuschen, einstellbarer Leistung und fertigen Fahrten. In „Live“ folgt der Motor dem eigenen Auto. Die App spricht Deutsch, wenn das Handy auf Deutsch eingestellt ist, sonst Englisch. Ein Wochenendprojekt im Vibe-Coding.

<img src="docs/fahren.png" width="210" alt="Simulator mit Handschaltung"> <img src="docs/hauptmenue.png" width="210" alt="Hauptmenü im Cockpit"> <img src="docs/echte-fahrt.png" width="210" alt="Live mit simuliertem GPS-Signal"> <img src="docs/pruefstand.png" width="210" alt="Drehzahl und Last während des Hochlaufs">

## Cockpit

Oben rechts wechselst du zwischen Simulator, Sprint, Live und Prüfstand. Dort findest du auch Werkstatt, Setup, Diagnose und Info. Im **Setup** siehst du die aktuellen Werte schon in der Übersicht. Tippe auf eine Zeile, um die Optionen auf- und wieder zuzuklappen. **Klang** öffnet die Klangregler direkt.

| Bereich | Einstellungen |
|---|---|
| Motor und Ton | Motor, Klang, Tonausgabe und Musik einschließlich Tonverzögerung |
| Fahren | Getriebe und Reaktion, Sprint Challenge, OBD2-Livedaten |
| Allgemein | Einheiten und simulierte Sensorfehler |

**Bildschirm aus:** Ein laufender Motor bleibt beim Sperren in allen Modi hörbar. Beim Wechsel zu einer anderen App läuft nur Live weiter. Du kannst den Motor in der Benachrichtigung stoppen, sofern Benachrichtigungen erlaubt sind.

- **Simulator** – Wähle **Selbst fahren** und **Auto** oder **Hand**. Die Automatik startet beim Selbstfahren in **N**. Zwischen den Pedalen wählst du **D** zum Fahren oder **N** zum freien Hochdrehen und Ausrollen. Bei Gas und Bremse entspricht die Unterkante der Metallplatte 0 %, die Mitte 50 % und die Oberkante 100 %. Beim Loslassen federt das Pedal zurück. Die Motorlast unter dem Tacho kann vom Pedaldruck abweichen.
  - Bei **Hand** kannst du Gas halten und mit dem zweiten Finger zwischen den Pedalen auf **+** oder **−** tippen. Aus dem ersten Gang schaltest du mit **−** in den Leerlauf.
  - Im niedrigen Querformat wandert die Starttaste nach links unter die Instrumente. In sehr kleinen Fenstern kannst du über die Instrumente nach oben wischen, um die unteren Tasten zu erreichen.
- **Live** – Der Beschleunigungsbalken zeigt Bremsen links und Beschleunigen rechts. Nach der Standortfreigabe siehst du bei ausreichendem Platz den Verlauf der letzten 15 Sekunden.
- **Prüfstand** – Die grüne Kurve zeigt die Drehzahl im Verhältnis zur Drehzahlgrenze, die blaue die Last. **Leerlauf**, **50 %** und **Vollgas** stellen beide Regler ein. **Hochlauf** fährt bei laufendem Motor in rund acht Sekunden vom Leerlauf bis zur Drehzahlgrenze und kehrt zum vorherigen Drehzahlwert zurück. Die Last bleibt dabei gleich. **Stopp** setzt die Drehzahl auf Leerlauf. Auch das Bewegen eines Reglers bricht den Test ab.

Auf kleinen Displays entfallen einzelne Zusatzanzeigen und Schnellwahltasten. Über **☰** erreichst du das Menü auch dann, wenn der Modusname keinen Platz hat. Mit dem Zurück-Pfeil oder der Android-Zurück-Geste kommst du von Klang ins Setup und von dort ins Cockpit.

<img src="docs/setup.png" width="210" alt="Setup mit aufklappbaren Bereichen und aktuellen Werten"> <img src="docs/klang.png" width="210" alt="Klangregler und Pedale"> <img src="docs/info.png" width="210" alt="Info zu Version 0.9.4">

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

<img src="docs/werkstatt.png" width="240" alt="Werkstatt mit Stage 3 und Zeitvergleich für die Yamaha Tracer 9 GT+"> <img src="docs/eigene-leistung.png" width="240" alt="Eigene Leistung mit PS-Regler und Serienvergleich">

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
2. Drücke **+** für den ersten Gang. Jetzt läuft die Uhr. Schalte vor dem Drehzahlbegrenzer hoch.
3. Am Ziel bleibt die Zeit stehen. Tippe auf **Auswertung** für die Geschwindigkeitskurven, Zwischenzeiten und Schaltpunkte oder auf **Nochmal** für einen Start aus dem Stand. Der Motor läuft weiter.
4. Mit **×** kehrst du jederzeit zum Simulator zurück. Deine vorherige Wahl zwischen Automatik und Handschaltung bleibt erhalten.

Ein Wert von **−0,18 s** bedeutet, dass du dieselbe Geschwindigkeit 18 Hundertstel früher erreicht hast als bei deiner Bestzeit. Die App speichert Rekorde getrennt nach Motor, Stufe oder eigener PS-Zahl, Ziel, Einheit und Startart. Eigene PS auf Werksleistung zählen als **Serie**. Eine Stage hat auch bei gleicher Leistung einen eigenen Ghost. Beim Zurückwechseln erscheint deine frühere Bestzeit wieder.

**Ampelstart** lässt sich über das Zieltempo zuschalten. Starte den Motor und tippe auf **Ampel starten**. Jede rote Lampe hat einen kurzen Ton. Sobald alle fünf Lampen erlöschen und der höhere Startton erklingt, zählt die Zeit inklusive deiner Reaktion. Ein zu früher Gangwechsel ist ein Fehlstart. Tippe auf ↻ für einen neuen Versuch.

**🏆 Bestzeiten** zeigt die Ranglisten für freie Starts und Ampelstarts getrennt. Tippe auf eine Motorzeile für deine zehn schnellsten Zeiten und den direkten Wechsel zur gewählten Konfiguration. Im Rennen zeigt Grün deinen Fortschritt und Gold die Bestfahrt zum gleichen Zeitpunkt.

Die Challenge läuft ausschließlich im Simulator. [Details zu Zeitmessung, Fahrphysik und Rekorden](docs/sprint.md)

## Live im eigenen Auto

- Der Motor folgt GPS, Beschleunigungssensor und Gyroskop. Das Handy darf beliebig, muss aber fest im Auto sitzen: Nach etwa einer Minute Fahrt kennt die App seine Lage („Sensoren aktiv“), bis dahin gilt nur das GPS.
- Nach dem Motorstart darf der Bildschirm aus oder die Navigation offen sein. Bei Ansagen wird der Motor leiser, bei Anrufen stumm.
- Bedienen nur vor der Fahrt oder als Beifahrer. Warnsignale müssen hörbar bleiben.
- Bisher mit einem Auto und zwei Handys (Galaxy A53 und S10e) abgestimmt.

### Android Auto

Unter Windows bevorzugt `Start-FakeMotor-DHU.cmd` ein per USB angeschlossenes Handy mit aktiviertem und autorisiertem USB-Debugging. Ohne Handy startet der Launcher FakeMotor auf dem Emulator `Pixel_6a`. Wenn dort nur der Android-Auto-Platzhalter installiert ist, läuft FakeMotor ohne DHU. In PowerShell lässt sich das Ziel mit `-Handy` oder `-NurEmulator` vorgeben. Für Änderungen am Code vorher in Android Studio auf dem Zielgerät **Run** ausführen.

Die Desktop Head Unit (DHU) im SDK Manager unter **SDK Tools** installieren. Auf dem Android-Gerät Android Auto im Play Store aktualisieren. In den Android-Auto-Einstellungen zehnmal auf **Version** tippen und den Entwicklermodus bestätigen. Im Dreipunktmenü den **Head-Unit-Server** starten. Das Skript richtet die ADB-Weiterleitung auf Port 5277 ein und öffnet die DHU. Beim ersten Verbinden die Abfragen auf dem Gerät bestätigen. Siehe [Google-Anleitung zur DHU](https://developer.android.com/training/cars/testing/dhu).

<img src="docs/android-auto.png" width="480" alt="Motorliste in Android Auto">

FakeMotor erscheint bei den Medien-Apps: Ein Tippen auf einen Motor startet „Live“, Pause stellt ihn ab, Vor und Zurück wechseln den Motor. Vorher einmal am Handy „Live“ öffnen und den genauen Standort freigeben.

Für die APK von GitHub muss Android Auto unbekannte Quellen erlauben: in den Einstellungen von Android Auto unten zehnmal auf „Version“ tippen, dann oben rechts Menü → Entwicklereinstellungen → „Unbekannte Quellen“.

### OBD2-Livedaten (Beta)

**Ohne Adapter** bleibt die Option ausgeschaltet. Live funktioniert weiterhin mit GPS und den Bewegungssensoren des Handys. Über Bluetooth Classic kann FakeMotor zusätzlich Tempo und Fahrpedalstellung auslesen. Die Standortfreigabe bleibt für Live erforderlich.

#### Erster Test am Fahrzeug

1. Stelle das Auto sicher ab, schalte es fahrbereit und lass das Fahrpedal los. Stoppe den virtuellen Motor und beende andere OBD-Apps. Kopple den Adapter in den Android-Bluetooth-Einstellungen. Beim Vgate iCar Pro 2S wähle „Android-Vlink“ mit dem Kopplungscode 1234. „IOS-Vlink“ ist die BLE-Verbindung für iPhones. Reine BLE-Adapter werden nicht unterstützt und erscheinen nicht in der Geräteauswahl.
2. Schalte **Setup → OBD2-Livedaten** ein, erlaube bei Bedarf „Geräte in der Nähe“ und wähle den Adapter. Das Profil **OBD2** prüft Standardabfragen. Für den Elroq 85 wähle **Škoda Elroq**. Am Modelljahr 2027 antworteten im Stand 22F40D (Tempo) und 22F449 (absolutes Pedal), auf die Standardabfragen kam keine Antwort. Eine Fahrt steht noch aus.
3. Tippe auf **Tempo und Fahrpedal testen**. Die App versucht bis zu dreimal, den Adapter zu erreichen, zuletzt über eine ungesicherte Bluetooth-Verbindung. Der Test zeigt pro Adresse und Code den Messwert, die Dauer einschließlich möglicher Wiederholungen und die letzte Rohantwort. Ein Häkchen kennzeichnet die bevorzugte gültige Antwort je Sensor. Null ist im Stand ein möglicher Messwert. Eine gültige Antwort allein beweist noch nicht, dass die Zuordnung stimmt. Gibt es gültige Antworten, folgt ein Messlauf von etwa 10 Sekunden. Er fragt die bevorzugten Werte ohne Pause ab. Danach zeigt die App eine Bewertung im Klartext sowie mittlere und maximale Antwortzeit, gültige Messwerte pro Sekunde und Fehler. In Live kommt nach jeder Runde eine Pause von 75 ms dazu.
4. Prüfe die Ergebnisse und tippe auf **Funktionierende Abfragen übernehmen**. Bei absoluter Pedalstellung dient der Messwert des losgelassenen Pedals als Nullpunkt. Der Wechsel von Adapter oder Profil löscht die Auswahl. **Analyse als Textdatei teilen** erzeugt einen Bericht mit Bewertung, Adapterdaten (Name, Version, Bordspannung), Abfragen, Antwortzeiten, erwarteter Rate in Live und Befehlsprotokoll. Vom Messlauf enthält es nur Fehler, die Auswertung steht im Bericht. **Analyse als Datei speichern** legt ihn auf dem Handy ab. Der Bericht nennt Handymodell und Android-Version, aber weder Standort noch Bluetooth-Adresse. Es gibt ihn auch nach einem Fehlversuch, dann mit dem fehlgeschlagenen Schritt und der Fehlermeldung.
5. Tippe auf **Vollgas abgleichen**, nur im Stand in P mit angezogener Parkbremse. Tritt das Pedal langsam ganz durch und halte es. Die App liest es zehn Sekunden lang und speichert den Höchstwert. Ohne Abgleich gilt 255 als Vollgas, das erreichen manche Autos nie.
6. Starte den Motor in **Live**. Die App verwendet die gewählten Abfragen. Ohne gespeicherte Auswahl nutzt sie die Vorgaben des Profils. Fehlen Daten länger als 0,9 Sekunden, übernimmt pro Messwert die Handyberechnung. Nach drei Fehlversuchen pausiert die Abfrage 30 Sekunden. Bei Verbindungsverlust versucht die App den Neuaufbau, bei jedem dritten Versuch ungesichert.

| Messwert | Standard | Zusätzliche Testabfragen beim Elroq |
|---|---|---|
| Tempo | 010D | 22F40D |
| Fahrpedal | 015A oder 0149 (absolut) | 22F45A oder 22F449 (absolut) |

Live fragt höchstens zwei Werte ab. Der Test bevorzugt die relative Fahrpedalstellung. Die absolute Variante wird erst nach Übernahme des Tests mit dem gemessenen Nullpunkt verwendet. Das Fahrpedal beeinflusst die Last während der Fahrt zu 65 %, die Bewegungsschätzung zu 35 %. Im Stand reagiert der Klang ab mehr als 5 % Pedalstellung. Die App erkennt Verzögerung aus der Bewegung und liest kein Bremspedal aus. Die virtuelle Drehzahl folgt dem simulierten Getriebe. Die App codiert keine Steuergeräte. Aufzeichnung und Replay enthalten nur die bisherigen Handydaten.

Die Testabfragen orientieren sich an der [SAE-J1979-Parameterübersicht](https://pelican.clutch.engineering/cars/saej1979/parameters), [WiCAN, Elroq](https://github.com/meatpiHQ/wican-fw/blob/main/vehicle_profiles.json) und [OBDb, Škoda Enyaq](https://github.com/OBDb/Skoda-Enyaq/blob/main/signalsets/v3/default.json) (OBDb, [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/), für den Profiltest ausgewählte und angepasste Signaldaten).

**Datenschutz:** Nur in dieser Betriebsart liest die App den genauen Standort und die Sensoren. „Weg und Sensoren aufzeichnen“ ist ab Werk aus. Für die Außentemperatur genügt der ungefähre Standort. Ist er freigegeben, schickt die App in jeder Betriebsart bei jedem Motorstart den auf etwa 1 km gerundeten Ort samt grober Höhe an [Open-Meteo](https://open-meteo.com). Alles andere bleibt auf dem Handy. Ausführlich in der [Datenschutzerklärung](PRIVACY.md).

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
| `docs` | [Leitfaden für die Oberfläche](docs/oberflaeche.md), [Aufbau des Motorklangs](docs/motorklang.md), [Vorlagen für den Titelsong](docs/titelsong.md), Bildschirmfotos |
| [`plan.md`](plan.md) | Stand, Entscheidungen, Messwerte, offene Punkte |
| `ablage` | Nur lokal: weitergegebene APKs, Hörproben, Entwürfe, aufgezeichnete Fahrten |

## Bauen

Voraussetzung ist ein Android SDK (Pfad in `local.properties`), am einfachsten über Android Studio. minSdk 26 (Android 8.0).

```
.\gradlew :app:assembleDebug      # Debug-Build
.\gradlew :core:test              # Tests der Fachlogik
.\gradlew :core:renderWav         # Hörproben nach core\build\wav
.\gradlew :app:assembleRelease    # APK zum Weitergeben
```

Die Release-APK liegt danach in `app\build\outputs\apk\release`. Vor jeder Weitergabe `versionCode` in `app/build.gradle.kts` erhöhen.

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

Aktiviere im Modus **Live** die Option **Weg und Sensoren aufzeichnen** und starte den Motor. Unter **Diagnose → Aufgezeichnete Fahrten** siehst du die neuesten Fahrten zuerst, mit Startzeit, Dauer und Dateigröße. Oben steht der gesamte Speicherbedarf. Eine laufende Aufzeichnung ist gesperrt. Beende sie vor dem Teilen oder Löschen.

Tippe auf einzelne Fahrten oder auf **Alle auswählen**. **Löschen** entfernt nach Bestätigung die ausgewählten Originale dauerhaft. **Teilen** erstellt eine ZIP-Datei mit einer CSV pro Fahrt. Wähle den Datenumfang und dann **ZIP teilen**, um die Ziel-App festzulegen.

| Auswahl | Inhalt |
|---|---|
| Diagnose (Standard) | GPS-Tempo mit Genauigkeit, Beschleunigung, Gyroskop und relative Zeiten. Für die Motorberechnung am PC geeignet. |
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
