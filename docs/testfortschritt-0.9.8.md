# Testprotokoll 0.9.8 · 01.01.2027

Lokale Uhrzeit. Details und Bewertung im [Testbericht](testbericht-0.9.8.md).

- 17:51 · Git-Abgleich mit v0.9.8 ohne Abweichung unter app und core. A53 mit Android 16 und Build 19 erkannt. Lokale .gitignore bleibt unberührt.
- 17:52 · Pixel 6a im flüchtigen Modus gestartet. Debug-Build, Android-Testpaket, erneuter Core-Test, WAV-Rendering und Release-Lint angestoßen.
- 17:53 · Vier CSVs für Offline-Replay gefunden. Testdaten und Rohlogs bleiben außerhalb des Git-Verlaufs.
- 17:53:52–17:57:42 · Signierte Installation auf A53 gestartet. Tour, Automatik, Gas und Bremse, Drehung, Home und Wiederaufnahme getestet. Beide Frame-Messungen abgeschlossen. Kein Dauerskript auf dem Telefon.
- 17:54 · Core, WAV, Build und Lint erfolgreich abgeschlossen. Pixel meldete einen System-UI-Hänger.
- 17:58 / 18:00 · Beide Emulatorläufe beendet. 41/51 bzw. 48/51 bestanden. Kein laufender Telefonlasttest in der anschließenden Sitzungspause.
- 20:16 · Nach USB-Unterbrechung beide Frame-Dateien und A53-Version überprüft. Kein weiterer Lasttest. Pixel-Systemdialog geschlossen.
- 20:17 · Zweiter Pixel-Durchlauf und gezielte Wiederholungen auf dem Tablet. 84 Audioproben und acht Replay-Ausgaben ausgewertet.
- 20:18 · Zusätzliche Displaygrößen, große Schrift und Eingabetests auf dem flüchtigen Tablet gestartet.
- 20:19 · Separater Kontrollversuch zur Sprint-Rangliste in isolierter Kopie gestartet.
- 20:22 · Kontroll-APK mit explizitem freien Start im Test bestanden. Auf allen drei Zusatzgrößen bestanden Pedal- und Flächenprüfung, der Schaltablauf scheiterte am ersten Gang. Ein separater Kurzlauf endete nach der Assertion mit nativem Absturz.
- 20:23 · Desktop Head Unit meldete ADB-Verbindung. Keine Projektion bestätigt. Temporäre Weiterleitung entfernt.
- 20:24–20:25 · Signierte 0.9.7 auf flüchtigem Tablet installiert, per Update auf 0.9.8 gewechselt. Erstinstallation unverändert. Zwei manuelle Starts und Display aus/an im kleinen Querformat erfolgreich. Tablet beendet.
- 20:25:56 · Pixel-Wiederholung nach über vier Minuten ohne Abschluss des Pedaltests gezielt abgebrochen. Die dadurch erzeugte Meldung „Process crashed“ ist kein zusätzlicher spontaner Absturz.
- 20:26 · Android Auto im Pixel-Abbild als inkompatibel angezeigt. Keine Installation oder Änderung an Google Play. Restliche UI-Fälle separat bei reduzierter Auflösung gestartet.
- 20:27–20:28 · Pixel-Nachtests mit Problemen bei Eingabeinjektion und Elementerkennung. Pixel beendet.
- 20:28–20:29 · Android Auto auf dem A53 geprüft, vorhandenen Entwicklermodus genutzt und temporären Head-Unit-Server gestartet.
- 20:29–20:30 · Echte Projektion an die DHU. Katalog, Live-Start, alle sieben Profile, Vor/Zurück, Pause und Wiederaufnahme getestet.
- 20:30–20:31 · Laufende Projektion getrennt, neu verbunden, Motor blieb aus. Server und Weiterleitung entfernt. Geräteausrichtung frei. Die zwei aktiven A53-Testfenster lagen zusammen unter 7 Minuten. Die Zeit der Sitzungspause zählt nicht als aktiver Test.
- Abschluss · App- und Core-Dateien gegen v0.9.8 geprüft. Nur lokale Berichte und Nachweise angelegt. Kein Commit und keine Veröffentlichung.

## Nachprüfung nach Lint- und Testkorrekturen · 01.01.2027

- 20:33–20:43 · Testursachen untersucht, SDK und Bibliotheken aktualisiert, Debug- und Test-APK gebaut.
- 20:43–20:46 · API 35 im temporären Tablet-Emulator, 51/51 bestanden. Core-Ergebnisse mit 140/140 bestätigt.
- 20:46–20:48 · Drei Displaykonfigurationen mit je drei bestandenen Tests. Backup-Regeln für ältere Systeme vervollständigt. Lint für Debug und Release ohne Befund.
- 20:48 · Finale APK installiert und sieben kritische Tests erfolgreich wiederholt. Emulator beendet. Keine Änderung am Handy oder im Play Store.
