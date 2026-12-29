# M24 FakeMotor

[APK herunterladen](https://github.com/meuse24/FakeMotor/releases/download/v0.9.3/M24-FakeMotor-0.9.3.apk) · [Release 0.9.3](https://github.com/meuse24/FakeMotor/releases/tag/v0.9.3) · [Website](https://meuse24.github.io/FakeMotor/)

Android-App, die künstlichen Motorklang in Echtzeit erzeugt: V8 klassisch, V8 Sport, Diesel-Pickup, V8 Grollen, V-Twin und ein Raumschiff mit Gangschaltung, mit Schaltgeräuschen, einstellbarer Leistung und fertigen Fahrten. In „Live“ folgt der Motor dem eigenen Auto. Die App spricht Deutsch, wenn das Handy auf Deutsch eingestellt ist, sonst Englisch. Ein Wochenendprojekt im Vibe-Coding.

<img src="docs/fahren.png" width="240" alt="Bildschirm Fahren"> <img src="docs/echte-fahrt.png" width="240" alt="Bildschirm Live"> <img src="docs/setup.png" width="240" alt="Bildschirm Setup"> <img src="docs/info.png" width="240" alt="Bildschirm Info">

## Cockpit

Oben rechts wechselst du zwischen Simulator, Sprint, Live und Prüfstand. Dort findest du auch Setup, Diagnose und Info. Die Klangregler öffnest du unter **Setup → Klang**.

Bei Gas und Bremse reicht der Regelweg von der Unterkante der Metallplatte (0 %) bis zur Oberkante (100 %). Der Simulator zeigt die Motorlast an. Live zeigt zusätzlich die Beschleunigung der letzten 15 Sekunden. Im Prüfstand kannst du bei laufendem Motor mit **Hochlauf** einen achtsekündigen Drehzahltest starten.

## Sprint Challenge im Simulator

Wie schnell schaffst du 0–150 km/h oder 0–100 mph? Öffne oben rechts das Menü und wähle **🏁 Sprint**. Die Stoppuhr erscheint unter dem Tacho. Tippe vor dem Start auf das Zieltempo oder öffne **Setup → Sprint Challenge**. Die Geschwindigkeitseinheit wählst du unter **Setup → Einheiten**.

| Einheit | Sprintziele | Standard | Eigene Ziele | Zwischenzeiten |
|---|---|---|---|---|
| km/h | 80, 100, 150, 200 | 150 km/h | alle 5 km/h | alle 50 km/h |
| mph | 50, 60, 100, 120 | 100 mph | alle 5 mph | alle 20 mph |

Die Auswahl hängt von Motor und Leistung ab. Beim Wechsel der Einheit lädt die App das zuletzt gewählte Ziel und die passenden Bestzeiten und Ghosts. Bestehende km/h-Rekorde bleiben erhalten.

Beim Wechsel zu Sprint stoppt der Motor. **„Ich gegen mich“** läuft in Schleife, auf Englisch **„Me Versus Me“**. Beim Motorstart blendet der Song aus. Unter **Setup → Musik bei Motor aus** kannst du Sprint-Musik und Titelsong gemeinsam abschalten. [Songtexte und Audioformat](docs/sprint-song.md)

1. Starte den Motor im Simulator. Im Leerlauf **N** kannst du bereits Gas geben.
2. Drücke **+** für den ersten Gang. Jetzt läuft die Uhr. Schalte vor dem Drehzahlbegrenzer hoch.
3. Am Ziel bleibt die Zeit stehen. Tippe auf **Auswertung** für die Geschwindigkeitskurven, Zwischenzeiten und Schaltpunkte oder auf **Nochmal** für einen Start aus dem Stand. Der Motor läuft weiter.
4. Mit **×** kehrst du jederzeit zum Simulator zurück. Deine vorherige Wahl zwischen Automatik und Handschaltung bleibt erhalten.

Ein Wert von **−0,18 s** bedeutet, dass du dieselbe Geschwindigkeit 18 Hundertstel früher erreicht hast als bei deiner Bestzeit. Die App speichert die Rekorde lokal je Motor, PS-Zahl und Ziel. Werksleistung zählt als **Serie**, jede Abweichung als **Tuning**. Beim Zurückwechseln erscheint deine frühere Bestzeit wieder.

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

**Datenschutz:** Nur in dieser Betriebsart liest die App den genauen Standort und die Sensoren. „Weg und Sensoren aufzeichnen“ ist ab Werk aus. Für die Außentemperatur genügt der ungefähre Standort. Ist er freigegeben, schickt die App in jeder Betriebsart bei jedem Motorstart den auf etwa 1 km gerundeten Ort samt grober Höhe an [Open-Meteo](https://open-meteo.com). Alles andere bleibt auf dem Handy. Ausführlich in der [Datenschutzerklärung](PRIVACY.md).

## Fahrphysik und Temperatur

- Jedes virtuelle Auto beschleunigt und bremst nach seiner Art. Bei einer Vollbremsung quietschen die Reifen.
- Jeder Motor hat eine eigene Temperatur. Ein kalter Motor dreht im Leerlauf höher und läuft unruhiger. Beim Wechsel kühlt der bisherige Motor weiter ab. Die App speichert die Restwärme auch über einen Neustart hinweg.
- Tippe auf den Motornamen, um die Temperaturen aller sechs Profile zu sehen. Blau bedeutet kalt, Weiß zeigt die Aufwärmphase, Grün den Betriebsbereich, Orange einen heißen Motor und Rot eine Überhitzung. Beim Raumschiff siehst du die Reaktortemperatur.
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

## Aufgezeichnete Fahrten verwalten

Aktiviere im Modus **Live** die Option **Weg und Sensoren aufzeichnen** und starte den Motor. Unter **Diagnose → Aufgezeichnete Fahrten** siehst du die neuesten Fahrten zuerst, mit Startzeit, Dauer und Dateigröße. Oben steht der gesamte Speicherbedarf. Eine laufende Aufzeichnung ist gesperrt. Beende sie vor dem Teilen oder Löschen.

Tippe auf einzelne Fahrten oder auf **Alle auswählen**. **Löschen** entfernt nach Bestätigung die ausgewählten Originale dauerhaft. **Teilen** erstellt eine ZIP-Datei mit einer CSV pro Fahrt. Wähle den Datenumfang und dann **ZIP teilen**, um die Ziel-App festzulegen.

| Auswahl | Inhalt |
|---|---|
| Diagnose (Standard) | GPS-Tempo mit Genauigkeit, Beschleunigung, Gyroskop und relative Zeiten. Für die Motorberechnung am PC geeignet. |
| Komplett | Alle aufgezeichneten Daten einschließlich GPS-Route, Zeitstempeln und Gerätedaten. |
| Individuell | Passe die Häkchen an. Du kannst z. B. das Tempo ohne GPS-Koordinaten teilen. |

Die App verwendet für CSV-Spalten auf Deutsch das Semikolon (`;`) und in allen anderen Sprachen das Komma (`,`). Der Dezimalpunkt bleibt gleich. Beim Export gilt die aktuelle App-Sprache für alle Dateien im ZIP, auch für ältere Aufnahmen. Der Fahrtenmanager und das PC-Replay lesen beide Formate.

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
