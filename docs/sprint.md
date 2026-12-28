# Sprint Challenge

## Ablauf

Beim Wechsel in den Sprint schaltet die App den Motor aus und setzt Gas und Bremse zurück. Bei eingeschalteter Menü-Musik läuft der [Sprint-Song](sprint-song.md) in Schleife. Der Motorstart blendet ihn aus. **Nochmal** setzt nur den Versuch zurück und lässt den Motor laufen.

Über **Fahren → 🏁 Sprint** wechselt die App aus jeder Betriebsart zum Selbstfahren im Simulator. Die Sprintanzeige ersetzt die Betriebsarten und die Auswahl für Fahrt und Schaltung. Im Querformat stehen Uhr und Aktionen in den beiden bisherigen Menüpositionen. Vor dem Start öffnet ein Tipp auf das Zieltempo dieselben Einstellungen wie **Setup → Sprint Challenge**.

Im Sprint erzwingt `EngineControls.driveSettings` die Handschaltung, während `settings.manualShift` die normale Getriebewahl behält. **×** beendet den Sprint und bringt die Simulator-Menüs mit dieser Getriebewahl zurück. Die App speichert das Ziel und die Rekorde. Nach einem Kaltstart öffnet sich der normale Simulator.

| Zustand | Verhalten |
|---|---|
| Bereit | Der Motor läuft im Leerlauf. Gasgeben in N verändert die Startdrehzahl. |
| Laufend | Beim freien Start beginnt die Messung mit dem Wechsel von N in Gang 1 aus dem Stand. Beim Ampelstart beginnt sie beim Erlöschen der Lampen. Bremsen und erneutes Auskuppeln halten sie nicht an. Motor, Leistung und Ziel bleiben gesperrt. |
| Ziel | Der erste Simulationsschritt mit mindestens der Zielgeschwindigkeit fixiert das Ergebnis. **Auswertung** zeigt die Zeiten alle 50 km/h und die Zielzeit. **Nochmal** startet einen neuen Versuch. |
| Neustart | Die Simulation beginnt wieder bei 0 km/h in N. Die Zündung bleibt an. Ein abgebrochener Versuch ergibt keinen Rekord. |

## Messung und Fahrphysik

Für den Ampelstart aktiviert **Ampel starten** die erste Lampe. Vier weitere folgen im Abstand von 0,6 s. Alle fünf erlöschen nach weiteren 0,7 bis 2,5 s. Ein Schaltversuch während der Rotphase sperrt den Lauf bis zum Neustart. Die Reaktionszeit vom Erlöschen bis zum ersten Gang ist Teil der Gesamtzeit. Sie richtet sich nach der Simulationszeit und hängt auch von Bildschirm- und Eingabeverzögerungen ab.

`StartSignal` erzeugt zu jeder roten Lampe einen kurzen Ton (880 Hz, 140 ms) und bei der Freigabe einen höheren Ton (1.320 Hz, 430 ms). Die Signale folgen der Motorlautstärke. Sie werden nach der simulierten Audioverzögerung eingemischt. Echte Bluetooth-Geräte können den Ton dennoch verzögern.

Bei einer neuen Bestzeit erscheinen sechs Feuerwerksfontänen über dem Drehzahlmesser. Funken, Knall und Knistern folgen der gemeinsamen Zeitachse in `RecordFireworks`. Der Effekt dauert 3,6 Sekunden, folgt der Motorlautstärke und wird beim erneuten Öffnen der Ansicht nicht wiederholt. Ein neuer Versuch beendet ihn sofort.

`DriveSimulation` zählt Schritte von 10 ms. `SprintChallenge` vergleicht die Geschwindigkeit von `VirtualCar` in m/s mit den Schwellen in km/h geteilt durch 3,6. Das gerundete Tempo auf dem Display und die Aktualisierungsrate der Oberfläche bestimmen die Zeit nicht.

Für jeden vollen km/h zählt das erste Erreichen. Die Differenz im Cockpit vergleicht die zuletzt erreichte Schwelle mit demselben Punkt der bisherigen Bestfahrt. Beim Bremsen bleibt die Differenz bis zur nächsten neuen Schwelle stehen. Ohne Bestfahrt fehlt der Vergleich. Die beiden Balken und das Diagramm zeigen das höchste bis dahin erreichte Tempo. Die Referenz bleibt bis zum Neustart dieselbe, auch wenn der aktuelle Lauf einen Rekord erzielt.

Die Auswertung erfasst bis zu 100 Gangwechsel zwischen Fahrgängen mit Drehzahl vor dem Wechsel. „Optimal“ ist ein Richtwert für Hochschalten ab 85 % der Höchstdrehzahl. Hat der Begrenzer in diesem Gang eingegriffen, hat diese Meldung Vorrang.

Im Sprint beeinflussen Anfahrdrehzahl und Gang die verfügbare Antriebskraft. Während des Schaltens fällt die Zugkraft aus. Die Schätzung unter dem Leistungsregler berücksichtigt diese Effekte nicht.

Das Ziel wird in km/h gespeichert. `sprintLimit` prüft Übersetzung, Drehzahlgrenze, Leistung, Fahrwiderstand und die Leistungsbegrenzung nahe der Höchstgeschwindigkeit. Bei Bedarf sinkt das wirksame Ziel. Die ursprüngliche Auswahl bleibt für leistungsstärkere Konfigurationen erhalten.

## Lokale Rekorde

`SettingsStore` speichert in den SharedPreferences `sprints` die schnellste vollständige Zeitreihe je `SprintKey`. Der Schlüssel enthält Physikversion, Motor-ID, effektive PS und wirksames Ziel. Eine explizit eingestellte Werksleistung zählt ebenfalls als Serie. Eine langsamere oder gleich schnelle Fahrt überschreibt den Rekord nicht.

Ampelstarts erhalten den Zusatz `-lights`. Unter `top-` gefolgt vom jeweiligen Schlüssel stehen die zehn schnellsten Ergebnisse mit Zeitstempel und optionaler Reaktionszeit. Für ältere Rekorde fehlt das Datum. Der Pokal öffnet diese lokale Rangliste. Die Schaltanalyse gibt es nur für den aktuellen Lauf.

Bei Änderungen an der Zeitmessung oder Fahrphysik, die Zeiten unvergleichbar machen, die Version in `SprintKey.storageKey` und der Ranglistenabfrage erhöhen. Alte Einträge bleiben gespeichert und werden in der neuen Wertung nicht geladen.

## Tests

- `SprintTest` prüft Start, Ziel, Zwischenzeiten, Neustart und erreichbare Ziele bei minimaler, serienmäßiger und maximaler Leistung für alle sechs Profile.
- `SettingsStoreTest.sprintRecordsSurvivePowerChanges` prüft die Trennung nach Leistung und den Schutz vor langsameren Ergebnissen.
- `TwoFingerShiftTest.sprintStartsFinishesAndResets` fährt auf Android bis 20 km/h und prüft Leistungssperre, Zieleinlauf und Neustart.
