# Titelsong: Vorlagen für Suno

Zum Einfügen in Suno im Custom Mode. Je nach Version heißen die Felder etwas anders.

| Fassung | Stand |
|---|---|
| Deutsch: „Null Zylinder, voll Karacho“ | in der App (`app/src/main/res/raw-de/theme_song.ogg`). Letzte Vorlage vor dem fertigen Song vom 26.12.2026; ob in Suno noch etwas geändert wurde, ist nicht festgehalten |
| Englisch: „Zero Cylinders, Full Throttle“ | in der App (`app/src/main/res/raw/theme_song.ogg`), erzeugt am 27.12.2026 |

## Einstellungen für beide Fassungen

| Option | Wert |
|---|---|
| Model | das neueste im Pro-Abo |
| Vocal Gender | Male |
| Weirdness | 30 % |
| Style Influence | 80 % |
| Instrumental | aus |

Exclude Styles:

```
punk, metal, techno, drum and bass, double-time drums, fast tempo, shouting, screaming, gang vocals, busy arrangement, schlager, ballad, long intro, fade out
```

Der Song läuft in Schleife. Wichtig sind deshalb ein sofortiger Einstieg und ein klares Ende ohne Ausblenden. Zu hektisch: `100 BPM` und `minimal arrangement`. Zu brav: `120 BPM` und `powerful distorted guitar riff`.

## Deutsch

Title:

```
Null Zylinder, voll Karacho
```

Styles:

```
cool laid-back German funk rock, 112 BPM, E minor, steady head-nodding groove, fat funky bassline, crunchy mid-tempo guitar riff, tight dry drums, warm retro synths, subtle V8 engine rumble, relaxed cheeky male vocal with dry humor, clear German pronunciation, catchy singalong chorus, open road cruising feel, spacious uncluttered mix, starts immediately, clean ending
```

Lyrics:

```
[Intro: deep engine idle, funky bass riff]
(Wrumm...)
Ja, schnurrt doch.

[Verse 1: relaxed, almost spoken]
Ich steh an der Ampel, ganz lässig, ganz cool
Mein Auto ist leise, fast wie ein Bürostuhl
Ich greif in die Tasche, das Handy geht an
Mal hören, was so ein Lautsprecher kann

[Chorus: catchy, laid-back]
Fake Motor
Null Zylinder, voll Karacho
Fake Motor
Mein Handy macht auf Macho
Es blubbert, es brummt, und die Nachbarn sind wach
Null Liter Verbrauch, aber hundert Pro Krach

[Instrumental: guitar riff, 4 bars]

[Verse 2: relaxed, almost spoken]
Der Tankwart, der winkt, doch ich fahr nur vorbei
Ich tank an der Dose, mit Kaffee dabei
Die Oma am Gehsteig, die nickt mir noch zu
Die hat auch einen Vau Acht, und zwar im Schuh

[Chorus: catchy, laid-back]
Fake Motor
Null Zylinder, voll Karacho
Fake Motor
Mein Handy macht auf Macho
Es blubbert, es brummt, und die Nachbarn sind wach
Null Liter Verbrauch, aber hundert Pro Krach

[Outro: bass riff from intro]
Motor aus?
Dann drück halt auf Start.
(Wrumm...)
[End]
```

## Englisch

Keine wörtliche Übersetzung: gleicher Aufbau, gleiche Witze, aber eigene Reime.

Title:

```
Zero Cylinders, Full Throttle
```

Styles:

```
cool laid-back funk rock, 112 BPM, E minor, steady head-nodding groove, fat funky bassline, crunchy mid-tempo guitar riff, tight dry drums, warm retro synths, subtle V8 engine rumble, relaxed cheeky male vocal with dry humor, clear English pronunciation, catchy singalong chorus, open road cruising feel, spacious uncluttered mix, starts immediately, clean ending
```

Lyrics:

```
[Intro: deep engine idle, funky bass riff]
(Vroom...)
Yeah, she's purring.

[Verse 1: relaxed, almost spoken]
I roll to the red light, as cool as can be
My car is as loud as a warm cup of tea
I reach in my pocket, my phone's good to go
Let's hear what a speaker can do for the show

[Chorus: catchy, laid-back]
Fake Motor
Zero cylinders, full throttle
Fake Motor
Got my thunder in a bottle
It burbles, it growls, and the neighbors all frown
Not one drop of gas, but I wake the whole town

[Instrumental: guitar riff, 4 bars]

[Verse 2: relaxed, almost spoken]
The gas station waves, but I just cruise on by
I fill up on coffee while the socket's nearby
There's Grandma out walking, she gives me a nod
Her walker's a V eight, a real hot rod

[Chorus: catchy, laid-back]
Fake Motor
Zero cylinders, full throttle
Fake Motor
Got my thunder in a bottle
It burbles, it growls, and the neighbors all frown
Not one drop of gas, but I wake the whole town

[Outro: bass riff from intro]
Engine off?
Well, just press start.
(Vroom...)
[End]
```

## Einbau

Datei umwandeln wie in [`plan.md`](../plan.md), Abschnitt 4.5, beschrieben. Der deutsche Song liegt in `res/raw-de`, der englische in `res/raw`, beide heißen `theme_song.ogg`. Android wählt nach der Sprache des Handys.
