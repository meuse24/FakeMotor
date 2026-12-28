# FakeMotor · Sprint Challenge

## Suno Custom · Advanced

Zwei eigenständige Sprachfassungen für denselben Menü-Loop. Die Hook beginnt sofort, damit sie auch bei einem schnellen Motorstart hörbar ist. Gold steht für die bisherige Bestfahrt, Grün für den aktuellen Versuch.

| Feld | Empfehlung |
|---|---|
| Lyrics | Manual |
| Instrumental | Off |
| Vocal Gender | Male |
| Weirdness | 28 % |
| Style Influence | 85 % |
| Tempo | 128 BPM, 4/4 |
| Tonart | Fis-Moll / F-sharp minor |
| Loop-Ziel | 32 Takte, 60 Sekunden |

### Exclude Styles

```text
long intro, spoken countdown, starting beeps, sirens, engine samples, tire squeals, crowd noise, screaming, metal growls, festival EDM drops, orchestral trailer, long guitar solo, fade-in, fade-out, final chord, silence
```

## Deutsch

### Title

Ich gegen mich

### Styles

```text
Nächtlicher Electro-Rock mit treibendem Breakbeat, 128 BPM, 4/4, Fis-Moll. Startaufstellung im Neonlicht, gespannte Ruhe vor dem Rennen. Tiefe, leicht raue Männerstimme, klares Deutsch, rhythmisch und selbstbewusst. Die Hook „Ich gegen mich“ auf Schlag eins, gedoppelte Stimme als knappe Antwort. Kurzes verzerrtes Gitarrenriff im Wechsel mit federndem Synthbass, trockene Kick, knackige Snare, metallische Hi-Hats. In der Strophe nah am Mikrofon, fast gesprochen. Im Refrain breite Gitarren und eine einfache, einprägsame Gesangslinie. Druckvolle, klare Mitten für Handylautsprecher. 32 Takte als nahtloser Loop. Das letzte Schlagzeug-Fill führt ohne Pause direkt auf den ersten Schlag der Hook.
```

### Lyrics

```text
[Hook – 8 bars, immediate, doubled vocal]
Ich gegen mich!
Gold gegen Grün.
Ein Hundertstel reicht,
um vorbeizuzieh’n.
Ich gegen mich!
Der Typ da im Licht
trägt meinen Namen
und fährt genau wie ich.

[Verse – 8 bars, low rhythmic vocal]
Siehst du den Knick
in der goldenen Spur?
Da fehlt mir ein Schlag,
ein einziger nur.
Zu früh in den Zweiten,
da war’s schon vorbei.
Heut zähl ich noch eins,
dann kommt die Zwei.

[Break – 4 bars, bass and drums, call and response]
Wen seh ich da?
(Mich von gestern.)
Und heute?
(Ein bisschen schneller.)

[Hook – 8 bars, wide guitars]
Ich gegen mich!
Gold gegen Grün.
Ein Hundertstel reicht,
um vorbeizuzieh’n.
Ich gegen mich!
Der Typ da im Licht
trägt meinen Namen
und fährt genau wie ich.

[Turnaround – 4 bars, instrumental]
[Opening riff, tight drum pickup straight into the hook]
```

## English

### Title

Me Versus Me

### Styles

```text
Night-racing electro rock with a driving breakbeat, 128 BPM, 4/4, F-sharp minor. Neon starting grid, controlled tension before launch. Low gritty male lead, crisp English diction, cool swagger. Hit “Me versus me” on beat one with a tight double-tracked response. Short distorted guitar motif trading punches with a springy synth bass, dry kick, sharp snare, metallic hi-hats. Close-mic half-spoken verse, wide guitars and a simple chantable melodic hook. Punchy midrange that translates to phone speakers. One seamless 32-bar menu loop. Keep the groove running through the last four bars. A short drum pickup leads straight back into the first downbeat of the hook.
```

### Lyrics

```text
[Hook – 8 bars, immediate, doubled vocal]
Me versus me!
Gold against green.
One hundredth of a second
is all I need.
Me versus me!
I know that ride.
The ghost out in front
was me last night.

[Verse – 8 bars, low rhythmic vocal]
That thin gold line
across the glass,
I know the spot
where I can pass.
He grabs second
just a beat too soon.
I hold first longer
and slip right through.

[Break – 4 bars, bass and drums, call and response]
Who’s that up ahead?
(Yesterday’s me.)
What’s it gonna take?
(One more beat.)

[Hook – 8 bars, wide guitars]
Me versus me!
Gold against green.
One hundredth of a second
is all I need.
Me versus me!
I know that ride.
The ghost out in front
was me last night.

[Turnaround – 4 bars, instrumental]
[Opening riff, tight drum pickup straight into the hook]
```

## Einbau

Beim Wechsel zu Sprint stoppt der Motor. Bei aktivierter Titelmusik spielt `ThemeSong` den Sprint-Song in Schleife, solange die Sprintansicht sichtbar und der Motor aus ist. Beim Motorstart blendet der Song in 300 ms aus. Außerhalb der Sprintansicht bleibt der bisherige Titelsong erhalten.

| Ausgangsdatei | Ziel unter `app/src/main/res` | Beginn | Länge | Größe |
|---|---|---:|---:|---:|
| Ich gegen mich.wav | `raw-de/sprint_song.ogg` | 0,208 s | 59,537 s | 300.902 Byte |
| Me Versus Me.wav | `raw/sprint_song.ogg` | 0 s | 64,060 s | 308.846 Byte |

Die gelieferten WAV-Dateien bleiben unverändert. Beide Kanäle gehen zu gleichen Teilen in die Monospur ein. Die Pegelkorrektur beträgt +0,5 dB für Deutsch und +1,3 dB für Englisch. Beide Versionen erreichen nach dem Kodieren −18,3 LUFS wie die Titelsongs. Ein kurzer Ein- und Auslauf von 2 und 45 ms glättet die Schnittkanten. Das Format ist Ogg Opus mit 48 kHz und variabler Bitrate um 40 kbit/s.
