# Nachmessung auf dem Galaxy A53 · FakeMotor 0.9.9 (20)

Signierte Release-App auf SM-A536B mit Android 16, 1080 × 2400 Pixeln, 540 dpi, 60 Hz. V8 klassisch, Simulator, keine Änderungen am App-Code. Ausgangspunkt ist der [Gerätetest](testbericht-0.9.9-a53.md).

## Bildfolge

Je drei Sekunden Android-Systemtrace mit atrace (gfx, view), nach Prozess gefiltert. Für die Vergleichsmessungen wurde die Hochformatausrichtung fixiert. Die Zählung unterscheidet Choreographer#doFrame und draw-VRI. Zusätzlich wurden mit dumpsys gfxinfo framestats kurz danach jeweils 114 gültige DisplayPresentTime-Werte sortiert und die Bildabstände bestimmt. Es zählen positive Zeitdifferenzen unter einer Sekunde zwischen IntendedVsync und DisplayPresentTime. Die Messfenster sind zeitlich versetzt.

| Zustand | Takte | Zeichenvorgänge | Bilder/s | Bildabstand Median / P95 |
| --- | ---: | ---: | ---: | ---: |
| Leerlauf nach Bremsen und Neutralwahl | 180 | 65 | 21,2 | 50,1 / 66,8 ms |
| Automatikfahrt mit Gas | 179 | 179 | 59,9 | 16,7 / 16,7 ms |

Eine weitere Standmessung ergab 180 Takte und 70 Zeichenvorgänge. Im Stand vergingen zwischen FrameStartTime und SyncQueued im Median 1,38 ms, während der Fahrt 2,08 ms. Bis GpuCompleted ab IntendedVsync vergingen 24,86 bzw. 28,12 ms. Die gemeldeten FrameDeadline-Abstände lagen im Median bei 16,67 bzw. 50,11 ms. Die reine Quote verspäteter Frames aus dem Ersttest lässt sich daher nicht in eine gleich hohe Ausfallquote der angezeigten Bilder umrechnen.

MainActivity fordert pro Bildschirmtakt den Status an. EngineViewModel speichert AudioStatus als Compose-Zustand, Dashboard liest die Drehzahl im Zeichenpfad und nutzt für einige Zahlen den nur etwa viermal pro Sekunde aktualisierten calmStatus. Bei gleichbleibenden Daten kann Compose Zeichenvorgänge auslassen. Der Trace belegt die geringere Zahl von Zeichenanforderungen, aber keine exakte Zuordnung zu einzelnen Zustandsänderungen. Die Laufzeit bis zur GPU-Fertigstellung kann zusätzlich einzelne Termine überschreiten. Keine pauschale Erzwingung von 60 Neuzeichnungen im Stand empfohlen.

## Audio

AudioFlinger, 48 kHz, Beobachtung der jeweils aktiven Motor-Spur. Der Unterlaufzähler gibt hier fehlende Frames an. Er ist von der Ereigniszahl aus AudioTrack.underrunCount zu unterscheiden. Ein Block enthält 192 Frames (4 ms). EngineAudio.stream beginnt mit drei Blöcken und erhöht die Puffergröße nach einem beobachteten Anstieg um einen Block.

| Messreihe | Fehlende Frames je Spur |
| --- | --- |
| Erster Start, Stand, Drehung und Fahrversuche | 0 |
| Fünf Neustarts, Display an, Stichproben nach etwa 1 und 3 Sekunden | 0→0, 192→192, 0→384, 0→0, 192→192 |
| Vier weitere Starts mit Scheduler-Aufzeichnung | 0, 0, 384, 0 |
| Letzte Spur vor und während Displaysperre | 0 vor Sperre und 0 in allen fünf Folgemessungen |

Bei vier von zehn beobachteten Motorstarts registrierte AudioFlinger früh Unterläufe. 192 bzw. 384 Frames entsprechen zusammen 4 bzw. 8 ms pro betroffener Spur. Die Puffergröße stieg jeweils von 576 auf 768 Frames (12 auf 16 ms). Der beobachtete erste Langlauf blieb bei 576 Frames ohne Unterlauf. Beim Sperrtest lief die gleiche Spur in Dozing mindestens 15 Sekunden weiter. Die frühere Auffälligkeit bei der Sperre war in dieser Wiederholung nicht reproduzierbar.

In der Scheduler-Aufzeichnung mit 384 fehlenden Frames wartete der Audiothread etwa 10 ms nach seiner Benennung 13,10 ms auf eine Binder-Antwort. Die längste gemessene Wartezeit nach dem Aufwecken bis zur Zuteilung einer CPU betrug 2,51 ms. Ein fehlerfreier Start enthielt ebenfalls eine Binder-Wartezeit von 11,72 ms. Der genaue Zeitpunkt der Pufferentleerung und die aufgerufene Binder-Methode sind damit nicht belegt. Ein weiteres Ereignis trat erst zwischen erster und zweiter Stichprobe auf. Die Hörbarkeit wurde nicht bewertet.

## Ausgangshypothese vor der Änderung

In einer getrennten Testvariante zuerst die Ausgaberoute vor play() setzen und den Puffer vorfüllen. Dann separat vier statt drei Startblöcke testen. Je Variante mehrere Kalt- und Warmstarts, laufende Fahrt und Displaysperre vergleichen. Unterlaufzähler und Zeit bis zur ersten hörbaren Reaktion gemeinsam bewerten. Derzeit liegt kein Vorher-nachher-Vergleich mit 0.9.8 am A53 vor.

Nach der Messung wurde die automatische Drehung wiederhergestellt und der Motor durch Stoppen der App beendet.

## Audiooptimierung und Kontrollmessung

Der neue Release-Build behält Version 0.9.9 (20). SHA-256 der getesteten APK ist `658C444971DBE6087DB60D9E3019904F2687D3B2604CD68BE9CDEA22E30D0065`.

`EngineAudio` wählt das gewünschte Ausgabegerät vor Wiedergabebeginn. Bei Android Auto bleibt die Wahl beim System. Vier Blöcke mit synthetisiertem Motorsignal werden vorab ohne Blockieren geschrieben, höchstens bis zur von Android gewährten Puffergröße. Bei einer Teilannahme startet die Wiedergabe und der Rest des Blocks wird nachgereicht. Das Nachschreiben gilt auch im laufenden Betrieb. Der Puffer kann weiterhin schrittweise wachsen.

### Vergleich der signierten Builds auf dem A53

Zehn Motorstarts pro Stand, jeweils im selben App-Prozess, V8 klassisch, Hochformat, Display an. Abfrage der aktiven 48-kHz-Motorspur mit AudioFlinger nach etwa 0,6 und 3 Sekunden. Anschließend Motorstopp und zwei Sekunden Pause.

| Messwert | Vorher | Optimiert |
| --- | ---: | ---: |
| Angeforderter Startpuffer am A53 | 12 ms | 16 ms |
| Starts mit Unterlauf | 3 von 10 | 0 von 10 |
| Fehlende Frames insgesamt | 576 | 0 |
| Median bis zum ersten beobachteten FastMixer-Wecksignal | 47,0 ms | 48,6 ms |

Die letzte Zeile stammt aus vier separaten Scheduler-Traces je Build. Gemessen wurde vom Benennen des Audiothreads bis zum ersten Wecksignal des FastMixers für diesen Thread. Die Einzelwerte lagen vorher bei 24,52 bis 55,80 ms und danach bei 33,44 bis 94,80 ms. Das kleine Sample und die Streuung erlauben keine Aussage über die wahrnehmbare Verzögerung vom Antippen bis zum ersten Ton.

Im zusätzlichen Fahrtversuch war der Zähler nach Beschleunigung und Wechsel ins Querformat zunächst null. Bis zur nächsten Abfrage vor der Displaysperre stieg er auf 192 fehlende Frames (4 ms). In diesem Intervall lagen auch das Zurückdrehen und die Neutralwahl. Der genaue Auslöser ist offen. Der Puffer wuchs automatisch auf 960 Frames (20 ms). Während der folgenden fünf Messungen bei gesperrtem Display über mindestens 15 Sekunden lief dieselbe Spur ohne weitere Unterläufe weiter.

Der Vergleich prüft die Kombination der Änderungen. Er isoliert den Beitrag der einzelnen Maßnahmen nicht. Ein genereller Wechsel auf fünf Startblöcke würde auch bei störungsfreien Starts weitere 4 ms Puffer vorsehen. Für den nächsten Praxistest bleiben vier Blöcke und die automatische Anpassung eingestellt.

Nach der Änderung bestanden 140 Core-Tests und alle 55 Instrumentierungstests auf dem API-35-Emulator. Debug- und Release-Lint meldeten keine Befunde. Die aktualisierte Release-App blieb auf dem A53 installiert.
