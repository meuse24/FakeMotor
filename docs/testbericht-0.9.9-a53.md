# FakeMotor 0.9.9 (20) auf dem Samsung Galaxy A53

Gerät SM-A536B, Android 16 (API 36), 1080 × 2400 Pixel, 540 dpi. Lokaler Branch `refactor/0.9.9`. Beim Anschließen war das Paket nicht installiert. Die signierte Release-APK wurde frisch installiert und die Version im Paketmanager kontrolliert. Der separate [Emulatortest](refactoring-0.9.9.md) deckt das Update von 0.9.8 ab.

## Automatisierte Tests am Gerät

Der Debug-Build aus demselben Quellstand erhielt für den Test per temporärem Gradle-Init-Skript die Paketendung `.qa99`. Die Tests konnten damit eigene Dateien, Einstellungen und Berechtigungen nutzen. Test-App und Runner sind wieder entfernt.

| Durchlauf | Ergebnis |
| --- | --- |
| Vollständige Instrumentierung | 54 bestanden, 0 fehlgeschlagen, 1 übersprungen in 122,5 s |
| Zusätzlicher Durchlauf der acht Bedienungstests | 8 bestanden in 78,9 s. Das Gerät wechselte zwischen Tests teilweise ins Hochformat. |
| Gezielter Sprint im Querformat | 1 bestanden in 20,5 s. Start, Ziel, Bestzeiten, Auswertung, OK ohne Scrollen und Neustart. |

Der Hauptlauf umfasste 13 Tests des Android-Auto-Dienstes sowie Audiofokus, Sprachwahl, Musik, Wiederanlauf nach Audiofehlern, OBD-Testberichte, Fahrtenverwaltung, Einstellungen, Temperatur, Schalten bei gehaltenem Gas, Pedale, Ampel und Sprints in km/h und mph. Der Test für das Ausschalten des Displays erkennt die sichere Gerätesperre und überspringt sich. Die separate Prüfung unten erfasst den Audiostream bis zum Abschalten der App. Die Rückkehr nach einer manuellen Entsperrung blieb offen.

## Signierte Release-App

- Start im deutschen Cockpit, Motorstart, Automatik, Hoch- und Querformat, Drehung bei laufendem Motor und Stopp geprüft. Gas und Bremse erreichten 100 % auf den Pedalflächen. Unter Gas schaltete die Automatik hoch, die Bremse brachte das Fahrzeug zum Stillstand.
- Desktop Head Unit mit dem A53 verbunden. Ohne genaue Standortfreigabe zeigte die Projektion den Freigabehinweis. Nach temporärer Freigabe erschienen die sieben Motorprofile. Live-Start, Wechsel durch alle sieben Profile bis zurück zum V8, Pause und Wiederaufnahme funktionierten. Nach dem Trennen war der Fahrdienst nicht mehr aktiv. Standortfreigabe wieder entzogen, Head-Unit-Server beendet und ADB-Weiterleitung entfernt.
- Android meldete bei gesperrtem Display dreimal im Abstand von etwa drei Sekunden den Zustand `Dozing`. Dieselbe aktive 48-kHz-Spur lief weiter. Der AudioFlinger-Serverzähler stieg von `000AC2C0` über `000DFC80` auf `0010A4C0`. Der Underrun-Zähler stieg von 0 auf 192 Frames und blieb dort. Das entspricht 4 ms fehlenden Audiodaten. Die Hörbarkeit ist ungeklärt. Der Motor wurde zum Abschluss per ADB gestoppt.
- In den Android-Beendigungsgründen der Release-App erschienen nur die bewusst ausgeführten Stopps. Automatische Drehung und fehlende Standort- und Benachrichtigungsfreigabe entsprechen dem Ausgangszustand.

## Auffälligkeiten

Die kombinierte Messung mit Start und Drehung ergab 315 verspätete Frames bei 1.775 Frames (17,75 % laut Android gfxinfo). Im stabilen Leerlauf waren es 199 von 224 (88,84 %, ältere Android-Metrik 12,5 %). Für die sichtbare Bildfolge wurden jeweils 120 verschiedene DisplayPresentTime-Zeitstempel ausgewertet. Bei 60 Hz erreichte der Leerlauf rund 23,1 Bilder/s, die aktive Fahrt unter Gas 59,9 Bilder/s und die anschließende Fahrt ebenfalls 59,9 Bilder/s. Diese kurzen Stichproben zeigen einen Unterschied zwischen Betriebszuständen. Ein Vergleich mit derselben Messung unter 0.9.8 fehlt.

Auf der ersten Simulator-Audiospur waren bereits 768 Underrun-Frames erfasst. Der Zähler blieb bei den folgenden Stichproben stabil. Vor 1.0 Leerlauf und Audioübergänge unter kontrollierten Bedingungen wiederholen und auf hörbare Aussetzer prüfen. Für eine reale Probefahrt bleiben GPS unter Bewegung, echte OBD-Hardware, Bluetooth und das Infotainmentsystem des Fahrzeugs offen.

## Nachträge zum gleichen Versionscode

Die oben beschriebenen Messungen stammen vom ersten Teststand. Die [Audiooptimierung und der Vergleich der Motorstarts](performance-0.9.9-a53.md) folgten danach. Im nächsten Schritt wurden die [Cockpitflächen](oberflaeche.md#cockpit-ab-099) überarbeitet und in beiden Ausrichtungen im Emulator kontrolliert. Die signierte APK mit den neuen Instrumenten wurde auf dem A53 als Update installiert. Ihre SHA-256-Prüfsumme stimmte auf Gerät und Build-Rechner überein.

`477402a7daa8aba242e5285f2fe9589077cf2efdbff6269f6a9cce1b18167164`

Die vollständige Gerätetestreihe wurde nach den grafischen Änderungen nicht wiederholt.
