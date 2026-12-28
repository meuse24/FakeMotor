# Sprint Challenge

## Ablauf

Unter **Setup → Getriebe** aktiviert die Challenge die Handschaltung und beendet eine eventuell ausgewählte vorgefertigte Fahrt. Die Zeitmessung ist nur beim Selbstfahren im Simulator aktiv. Im Cockpit ersetzt die Uhr die Auswahl für Fahrt und Schaltung. Ein Tipp auf die Uhr öffnet den Dialog zum Neustarten oder Beenden. Beim Beenden bleibt die Handschaltung aktiv.

| Zustand | Verhalten |
|---|---|
| Bereit | Der Motor läuft im Leerlauf. Gasgeben in N verändert die Startdrehzahl. |
| Laufend | Der Wechsel von N in Gang 1 aus dem Stand startet die Uhr. Bremsen und erneutes Auskuppeln halten sie nicht an. Motor, Leistung und Ziel bleiben gesperrt. |
| Ziel | Der erste Simulationsschritt mit mindestens der Zielgeschwindigkeit fixiert das Ergebnis. Der Dialog zeigt die Zwischenzeiten alle 50 km/h unterhalb des Ziels. |
| Neustart | Die Simulation beginnt wieder bei 0 km/h in N. Die Zündung bleibt an. Ein abgebrochener Versuch ergibt keinen Rekord. |

## Messung und Fahrphysik

`DriveSimulation` zählt Schritte von 10 ms. `SprintChallenge` vergleicht die Geschwindigkeit von `VirtualCar` in m/s mit den Schwellen in km/h geteilt durch 3,6. Das gerundete Tempo auf dem Display und die Aktualisierungsrate der Oberfläche bestimmen die Zeit nicht.

Für jeden vollen km/h zählt das erste Erreichen. Die Differenz im Cockpit vergleicht die zuletzt erreichte Schwelle mit demselben Punkt der bisherigen Bestfahrt. Beim Bremsen bleibt die Differenz bis zur nächsten neuen Schwelle stehen. Ohne Bestfahrt fehlt der Vergleich.

Im Sprint beeinflussen Anfahrdrehzahl und Gang die verfügbare Antriebskraft. Während des Schaltens fällt die Zugkraft aus. Die Schätzung unter dem Leistungsregler berücksichtigt diese Effekte nicht.

Das Ziel wird in km/h gespeichert. `sprintLimit` prüft Übersetzung, Drehzahlgrenze, Leistung, Fahrwiderstand und die Leistungsbegrenzung nahe der Höchstgeschwindigkeit. Bei Bedarf sinkt das wirksame Ziel. Die ursprüngliche Auswahl bleibt für leistungsstärkere Konfigurationen erhalten.

## Lokale Rekorde

`SettingsStore` speichert in den SharedPreferences `sprints` die schnellste vollständige Zeitreihe je `SprintKey`. Der Schlüssel enthält Physikversion, Motor-ID, effektive PS und wirksames Ziel. Eine explizit eingestellte Werksleistung zählt ebenfalls als Serie. Eine langsamere oder gleich schnelle Fahrt überschreibt den Rekord nicht.

Bei Änderungen an der Zeitmessung oder Fahrphysik, die Zeiten unvergleichbar machen, die Version in `SprintKey.storageKey` erhöhen. Alte Einträge bleiben gespeichert und werden in der neuen Wertung nicht geladen.

## Tests

- `SprintTest` prüft Start, Ziel, Zwischenzeiten, Neustart und erreichbare Ziele bei minimaler, serienmäßiger und maximaler Leistung für alle sechs Profile.
- `SettingsStoreTest.sprintRecordsSurvivePowerChanges` prüft die Trennung nach Leistung und den Schutz vor langsameren Ergebnissen.
- `TwoFingerShiftTest.sprintStartsFinishesAndResets` fährt auf Android bis 20 km/h und prüft Leistungssperre, Zieleinlauf und Neustart.
