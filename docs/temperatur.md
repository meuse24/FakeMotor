# Motortemperaturen

Tippe oben im Cockpit auf den Motornamen. In der Liste steht neben jedem Profil die aktuelle simulierte Temperatur. Wechselst du vom warmen V8 zu einem kalten Diesel, hörst du den höheren, unruhigen Leerlauf des Diesels. Beim Zurückwechseln hat der V8 noch seine Restwärme. Beim Raumschiff heißt der Wert **Reaktortemperatur**.

## Profile

Die Werte sind für die Simulation gewählt. Der Richtwert beschreibt die Mitte des Betriebsbereichs. Die tatsächliche Temperatur schwankt mit Außentemperatur, Drehzahl, Last und Fahrtwind.

| Profil | Richtwert | Wärmekapazität | Halbwertszeit im Stand |
|---|---:|---:|---:|
| V8 klassisch | 90 °C | 100 kJ/K | 77 min |
| V8 Sport | 95 °C | 85 kJ/K | 54 min |
| Diesel-Pickup | 85 °C | 145 kJ/K | 105 min |
| V8 Grollen | 92 °C | 110 kJ/K | 83 min |
| Yamaha Tracer 9 GT+ | 88 °C | 45 kJ/K | 28 min |
| V-Twin | 105 °C | 48 kJ/K | 32 min |
| Raumschiff | 75 °C | 68 kJ/K | 16 min |

Die Halbwertszeit bezieht sich auf den Unterschied zur Umgebung. Bei 10 °C Außentemperatur kühlt der V-Twin in 32 Minuten von 90 auf 50 °C ab. Nach weiteren 32 Minuten hat er noch 30 °C.

## Farbanzeige

| Farbe | Zustand | Beginn |
|---|---|---|
| Blau | Kalt | Unter 40 °C |
| Weiß | Aufwärmphase | Ab 40 °C |
| Grün | Betriebswarm | 10 °C unter dem Richtwert |
| Orange | Heiß | 10 °C über dem Richtwert |
| Rot mit Ausrufezeichen im Cockpit | Überhitzt | 20 °C über dem Richtwert |

Die Diagnose nennt den Zustand auch als Text. Die Anzeige lässt sich auf °F umstellen. Die Simulation rechnet immer in °C.

## Berechnung und Speicherung

`EngineTemperatures` führt pro Motorprofil eine eigene `EngineTemperature`. Beim aktiven Motor liefern Reibung und Motorleistung Wärme. Der Thermostat öffnet ab 5 °C unter dem Richtwert, der Lüfter läuft ab 7 °C darüber an. Für abgestellte Profile berechnet die App die Abkühlung aus der verstrichenen Zeit. Alle Profile teilen sich die Umgebung. Ohne Wetterwert oder gespeicherte Umgebung beginnt die Simulation bei 20 °C.

Vor einem Wechsel von Motor, Leistung oder Zündung rechnet `EngineViewModel` das bisherige Profil bis zum Wechselzeitpunkt fort. Eine andere PS-Zahl verändert die weitere Wärmeentwicklung und erhält die aktuelle Temperatur. Die Kaltlaufkorrektur beeinflusst Klang und Leerlauf. Die Sprintwertung bleibt unabhängig von der Restwärme.

`SettingsStore` speichert die Werte aller Profile mit Motor-ID und gemeinsamem Zeitstempel beim Motorwechsel, beim Abstellen, nach einer Wetteraktualisierung und während des Betriebs ungefähr einmal pro Minute. Beim Laden wird die vergangene Zeit als Standzeit berücksichtigt. Beim ersten Start nach dem Update erhält nur das zuletzt gewählte Profil den früheren gemeinsamen Temperaturwert.

## Prüfungen

`EngineTemperatureTest` prüft die Profile in allen Fahrszenarien bei −10, 20 und 35 °C, die Farbgrenzen und die getrennte Abkühlung. `SettingsStoreTest` prüft die Übernahme älterer Werte und die Restwärme nach einem Neustart.
