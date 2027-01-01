"""M24 FakeMotor • 60 + 120 s / 1080p. Run from promo/Redline."""

import shutil
import subprocess as sp
import sys
from pathlib import Path

import cv2 as cv
import numpy as np
from redline import R, black, cover, driver, lime, logo, pics, samples, txt, white
from scipy.io import wavfile

raw = Path("../work/long")
res = Path("../../app/src/main/res")
engines = [
    "classic-v8",
    "sport-v8",
    "rumble-v8",
    "diesel-pickup",
    "v-twin",
    "tracer-9-gt-plus",
    "starship",
]
art = ["classic_v8", "sport_v8", "rumble_v8", "diesel_pickup", "v_twin", "tracer_9", "starship"]
# Start, source, headline and second line, supporting copy
cuts = [
    (
        0,
        "intro",
        "NULL ZYLINDER.|ZERO CYLINDERS.",
        "VOLL KARACHO.|FULL THROTTLE.",
        "Dein Handy macht den Motorsound.|Your phone makes the engine roar.",
    ),
    (
        3,
        "gps",
        "DEIN TEMPO.|YOUR SPEED.",
        "DEIN V8.|YOUR V8.",
        "GPS und Sensoren machen Tempo hörbar.|GPS and motion sensors set the pace.",
    ),
    (
        7,
        "auto",
        "ANDROID AUTO|ANDROID AUTO",
        "MOTOR AN.|START IT UP.",
        "Wähle deinen Motor. Er läuft auch bei gesperrtem Handy.|Pick an engine. Keep listening with the screen off.",
    ),
    (
        10.5,
        "obd",
        "PEDALDATEN|PEDAL DATA",
        "PER OBD2.|VIA OBD2.",
        "Live mit Bluetooth-Adapter (Beta).|Live with a compatible Bluetooth adapter (beta).",
    ),
    (
        13.5,
        "logs",
        "FAHRT SPEICHERN.|LOG A DRIVE.",
        "KURVEN LESEN.|READ THE GRAPHS.",
        "Tempo und Beschleunigung als CSV teilen.|Share speed and acceleration as CSV.",
    ),
    (16.5, "e0", "V8|CLASSIC", "KLASSISCH|V8", ""),
    (18, "e1", "V8|SPORT", "SPORT|V8", ""),
    (19.5, "e2", "V8|RUMBLE", "GROLLEN|V8", ""),
    (21, "e3", "DIESEL|DIESEL", "PICKUP|PICKUP", ""),
    (22.5, "e4", "V-TWIN|V-TWIN", "90 PS|90 HP", ""),
    (24, "e5", "YAMAHA|YAMAHA", "TRACER 9 GT+|TRACER 9 GT+", ""),
    (25.5, "e6", "RAUMSCHIFF|STARSHIP", "6 GÄNGE|6 GEARS", ""),
    (
        27,
        "mix",
        "ZEHN REGLER.|TEN SLIDERS.",
        "DEIN SOUND.|YOUR SOUND.",
        "Mehr Bass? Mehr Blubbern? Dreh auf.|More bass? More burble? Turn it up.",
    ),
    (
        30,
        "workshop",
        "SERIE ODER|STOCK OR",
        "STAGE 3?|STAGE 3?",
        "Drei Stufen oder 50 bis 1.000 PS nach Wahl.|Three stages or your own 50 to 1,000 hp tune.",
    ),
    (
        33,
        "dyno",
        "AB AUF DEN|HIT THE",
        "PRÜFSTAND.|DYNO.",
        "Stell die Last ein und hör den Hochlauf.|Set the load and hear the revs climb.",
    ),
    (
        36,
        "trips",
        "LINKS SCHALTEN.|LEFT THUMB.",
        "RECHTS GAS.|RIGHT THUMB.",
        "Im Querformat hast du beide Pedale im Blick.|Shift on the left. Hit the gas on the right.",
    ),
    (
        39,
        "drive",
        "SCHALTEN?|AUTOMATIC",
        "DU WÄHLST.|OR MANUAL?",
        "Automatik oder selbst schalten.|Hit the gas. Find your shift point.",
    ),
    (
        42,
        "lights",
        "AMPEL AUS.|LIGHTS OUT.",
        "ERSTER GANG.|FIRST GEAR.",
        "Sprint Challenge im Simulator|Sprint Challenge in the simulator",
    ),
    (
        45.5,
        "race",
        "ICH GEGEN|ME VERSUS",
        "MICH.|ME.",
        "Schlag die goldene Bestzeit.|Beat your personal best in gold.",
    ),
    (
        51,
        "analysis",
        "WO LIEGT|WHERE CAN YOU",
        "DEIN LIMIT?|GAIN A TENTH?",
        "Prüfe Reaktion, Zwischenzeiten und Schaltpunkte.|Check your reaction, splits and shifts.",
    ),
    (
        54,
        "board",
        "DEIN ZIEL.|YOUR TARGET.",
        "DEIN REKORD.|YOUR RECORD.",
        "Vergleiche Serie und Tuning nach Motor.|Compare stock and tuned times by engine.",
    ),
    (
        57,
        "end",
        "M24|M24",
        "FakeMotor|FakeMotor",
        "Jetzt auf Android ausprobieren.|Try it on Android today.",
    ),
]


def timeline(extended):
    if not extended:
        return cuts
    times = [0, 4, 10, 18, 22, *range(34, 48, 2), 48, 53, 61, 66, 74, 98, 102, 109, 113, 117]
    assert len(times) == len(cuts)
    extra = [
        (
            14,
            "audio",
            "DEIN AUTO.|YOUR CAR.",
            "DEINE BOXEN.|YOUR SPEAKERS.",
            "Bluetooth, Kabel oder Handy. Du wählst.|Choose Bluetooth, a cable or your phone.",
        ),
        (
            26,
            "export",
            "DU ENTSCHEIDEST,|YOU CHOOSE",
            "WAS DU TEILST.|WHAT TO SHARE.",
            "Exportiere auf Wunsch ohne GPS-Route.|Leave your GPS route out of the export.",
        ),
        (
            30,
            "temps",
            "KALTSTART.|COLD START.",
            "ECHTER CHARAKTER.|REAL CHARACTER.",
            "Jeder Motor wird warm und kühlt wieder ab.|Each engine warms up and cools down.",
        ),
        (
            57,
            "power",
            "WIE VIEL PS|HOW MUCH POWER",
            "DARF ES SEIN?|DO YOU WANT?",
            "Wähle die Leistung für jeden Motor selbst.|Set the power for each engine.",
        ),
        (
            70,
            "sensors",
            "GPS WEG?|LOST GPS?",
            "TESTE ES.|TRY IT.",
            "Simuliere Aussetzer und Sensorrauschen.|Simulate GPS loss and sensor noise.",
        ),
        (
            78,
            "manual",
            "ZWEI PEDALE.|TWO PEDALS.",
            "ZWEI DAUMEN.|TWO THUMBS.",
            "Gib Gas und schalte selbst mit Plus und Minus.|Use the pedals and tap + or – to shift.",
        ),
        (
            82,
            "gears",
            "SANFT ODER|SMOOTH OR",
            "SPORTLICH?|SPORTY?",
            "Passe Schaltruck und Schaltgeräusch an.|Tune the shift feel and sound.",
        ),
        (
            86,
            "units",
            "MEILEN ODER|MILES OR",
            "KILOMETER?|KILOMETRES?",
            "Wähle km/h oder mph, Celsius oder Fahrenheit.|Choose km/h or mph, Celsius or Fahrenheit.",
        ),
        (
            90,
            "synthesis",
            "JEDE ZÜNDUNG.|EVERY SPARK.",
            "IN ECHTZEIT.|IN REAL TIME.",
            "Hör, wie sich der Klang beim Gasgeben ändert.|Hear the sound change with the throttle.",
        ),
        (
            94,
            "target",
            "0 AUF 100?|0 TO 100?",
            "DU BESTIMMST.|YOU DECIDE.",
            "Wähle dein Ziel. Freier Start oder Ampel?|Set a target. Free start or start lights?",
        ),
    ]
    return sorted([(t, *scene[1:]) for t, scene in zip(times, cuts)] + extra)


def script(en, extended=False):
    return [
        (t, k, *[v.split("|")[en] if v else "" for v in words])
        for t, k, *words in timeline(extended)
    ]


def label(t, k, en, extended=False):
    if k.startswith("e") and k[1:].isdigit():
        return engines[int(k[1])]
    if t < (94 if extended else 42):
        return ["Null Zylinder, voll Karacho", "Zero Cylinders, Full Throttle"][en]
    return ["Ich gegen mich", "Me Versus Me"][en]


def audio(en, path, extended):
    duration, change = (120, 94) if extended else (60, 42)
    out = np.zeros((duration * R, 2), np.float32)

    def mix(t, secs, a, level, fade=0.1, start=0, attack=0.03):
        n = round(secs * R)
        v = a[round(start * R) : round(start * R) + n].copy()
        assert len(v) == n
        v *= level / (np.std(v) + 1e-8)
        m = round(attack * R)
        v[:m] *= np.linspace(0, 1, m)[:, None]
        m = round(fade * R)
        v[-m:] *= np.linspace(1, 0, m)[:, None]
        out[round(t * R) : round(t * R) + n] += v

    for name, t, d in [("theme", 0, change), ("sprint", change, duration - change)]:
        song = res / ("raw" if en else "raw-de") / (name + "_song.ogg")
        buf = sp.check_output(
            [
                "ffmpeg",
                "-v",
                "error",
                "-i",
                str(song),
                "-ar",
                str(R),
                "-ac",
                "2",
                "-f",
                "f32le",
                "-",
            ]
        )
        mix(t, d, np.frombuffer(buf, np.float32).reshape(-1, 2), 0.148, 0.65 if t else 0.46)
    ix = np.arange(len(out)) / R
    if extended:
        out *= np.interp(
            ix,
            [
                0,
                4,
                5,
                10,
                11,
                33.5,
                34,
                47.8,
                48.3,
                60.6,
                61,
                66,
                67,
                73,
                74,
                81.7,
                82,
                89.8,
                90,
                93.8,
                94,
                101,
                102,
                109,
                110,
                120,
            ],
            [
                1,
                1,
                0.48,
                0.48,
                1,
                1,
                0.16,
                0.16,
                1,
                1,
                0.45,
                0.45,
                1,
                1,
                0.45,
                0.45,
                1,
                1,
                0.26,
                0.26,
                1,
                1,
                0.5,
                0.5,
                1,
                1,
            ],
        )[:, None]
    else:
        out *= np.interp(
            ix,
            [
                0,
                3,
                4,
                7,
                8,
                16,
                16.5,
                26.8,
                27.4,
                32.6,
                33,
                36,
                37,
                38.8,
                39,
                41.8,
                42,
                45,
                46,
                50.5,
                51.2,
                60,
            ],
            [
                1,
                1,
                0.6,
                0.6,
                1,
                1,
                0.19,
                0.19,
                1,
                1,
                0.49,
                0.49,
                1,
                1,
                0.46,
                0.46,
                1,
                1,
                0.54,
                0.54,
                1,
                1,
            ],
        )[:, None]

    def motor(t, d, key, start, gain):
        mix(t, d, samples(key)[:, None], gain, 0.13, start, 0.05)

    motor(4 if extended else 2.9, 6 if extended else 4.2, "classic-v8/4-fahrt-full", 3, 0.11)
    for i, engine in enumerate(engines):
        t, d = (34 + 2 * i, 2) if extended else (16.5 + 1.5 * i, 1.5)
        motor(t, d, engine + "/2", 0.32, 0.172)
    motor(61 if extended else 33, 5 if extended else 3, "classic-v8/3", 1, 0.123)
    motor(74 if extended else 39, 4 if extended else 3, "classic-v8/4-fahrt-full", 3, 0.127)
    if extended:
        motor(78, 4, "classic-v8/6", 1, 0.11)
        motor(90, 4, "classic-v8/2", 0.25, 0.16)
    motor(102 if extended else 45.5, 7 if extended else 5.5, "classic-v8/6", 2, 0.11)
    motor(duration - 2.4, 2.4, "rumble-v8/2", 0.9, 0.095)
    out = np.tanh(out * 1.1) * 0.92
    wavfile.write(path, R, out.astype("f"))
    return np.std(out.reshape(duration * 30, 80, 40), axis=2)


def movie_frames(path, begin, end, count, preview):
    cap = cv.VideoCapture(str(path))
    assert cap.isOpened(), path
    ok, frame = cap.read()
    assert ok
    for j in [count // 2] if preview else range(count):
        target = 1000 * (begin + (end - begin) * j / count)
        while cap.get(cv.CAP_PROP_POS_MSEC) < target:
            ok, f = cap.read()
            if not ok:
                break
            frame = f
        yield j, frame
    cap.release()


def photo(p):
    a = cv.imread(str(p))
    assert a is not None, p
    return a


def footage(lang, key, n, preview):
    folder = raw / lang
    src = Path("../PlayStore-0.9.8/source/phone")
    stills = {"gps":3, "mix":5, "workshop":4, "trips":8}
    if lang == "en" and key == "drive":
        stills[key] = 1
    if key in stills:
        a = photo(src / f"{lang}{stills[key]}.png")
        for j in [n // 2] if preview else range(n):
            yield j, a
        return
    from takes import clips
    filename, ranges = clips[lang]
    if lang == "en" and key in ("manual", "dyno"):
        filename = "drive098.mp4"
        ranges = {"manual": (22.15,32.95), "dyno": (13.05,20.6)}
    if key in ranges:
        yield from movie_frames(folder / filename, *ranges[key], n, preview)
        return
    if key == "synthesis":
        a = photo(res / "drawable-nodpi/engine_classic_v8.webp")
    elif key == "intro":
        a = photo("cover.png")
    elif key == "end":
        a = driver
    elif key.startswith("e") and key[1:].isdigit():
        a = photo(res / "drawable-nodpi" / ("engine_" + art[int(key[1])] + ".webp"))
    elif key == "auto":
        a = photo("../../docs/android-auto.png")
    elif key == "logs":
        a = photo(folder / "diag.png")
    else:
        a = photo(folder / (key + ".png"))
    for j in [n // 2] if preview else range(n):
        yield j, a


def title(im, x, y, s, size, width, color):
    # Slanted type with an upright baseline.
    from redline import mask

    m = mask(s, size, width, "impact")[:, :, 0]
    h, w = m.shape
    m = cv.warpAffine(
        m, np.float32([[1, -0.114, 0.114 * h], [0, 1, 0]]), (w + int(0.114 * h) + 1, h)
    )[:, :, None]
    z = im[y : y + h, x : x + m.shape[1]]
    z[:] = z * (1 - m) + np.float32(color) * m


def meter(im, x, y, levels, color=lime):
    for i, b in enumerate(levels):
        v = min(47, round(250 * b) + 1)
        cv.line(im, (x + 8 * i, y - v), (x + 8 * i, y + v), color, 4)


def panel(im, frame, cx, y, w, top=64, bottom=1850):
    a = frame[top:bottom]
    h = round(w * len(a) / a.shape[1])
    left = cx - w // 2
    for pad, col in [(6, (19, 20, 19)), (3, (77, 81, 76))]:
        cv.rectangle(im, (left - pad, y - pad), (left + w + pad, y + h + pad), col, -1)
    lo = max(0, -y)
    hi = min(h, 1080 - y)
    im[y + lo : y + hi, left : left + w] = cv.resize(a, (w, h), interpolation=cv.INTER_AREA)[lo:hi]


def base_for(k):
    src = {
        "gps": 4,
        "auto": 1,
        "obd": 0,
        "logs": 1,
        "mix": 0,
        "workshop": 0,
        "dyno": 2,
        "trips": 4,
        "drive": 2,
        "lights": 1,
        "race": 2,
        "analysis": 0,
        "board": 1,
    }
    bg = cover(pics[src.get(k, 1)], 1920, 1080)
    bg = cv.GaussianBlur(bg, (17, 17), 0)
    # A dark print of the garage extends behind the cockpit.
    blend = np.linspace(0.09, 0.48, 1920, dtype="f")[None, :, None]
    bg = np.uint8(bg * blend + np.float32(black) * (1 - blend))
    for x in (995, 1026, 1057):
        cv.line(bg, (x + 290, 0), (x - 120, 1080), (37, 40, 36), 12)
    return bg


def render(en, preview=False, extended=False):
    duration = 120 if extended else 60
    lang = "en" if en else "de"
    name = f"Final-M24-Redline-{duration}-" + lang.upper()
    wav = raw / (name + ".wav")
    levels = np.std(wavfile.read(wav)[1].reshape(duration * 30, 80, 40), axis=2) if wav.exists() else audio(en, wav, extended)
    if not preview:
        proc = sp.Popen(
            (
                "ffmpeg -v error -y -f rawvideo -pix_fmt bgr24 -s 1920x1080 -r 30 -i - -i "
                + str(wav)
                + " -c:v h264_nvenc -preset p4 -cq 17 -b:v 0 -g 60 -pix_fmt yuv420p -c:a aac -b:a 224k -movflags +faststart "
                + str(raw / (name + ".mp4"))
            ).split(),
            stdin=sp.PIPE,
        )
    sheet = []
    srt = ""

    def stamp(t):
        return f"00:{int(t // 60):02d}:{int(t % 60):02d},{round(t % 1 * 1000):03d}"

    def loc(de, english):
        return english if en else de

    prev = None
    for i, ((start, k, a, b, desc), end) in enumerate(
        zip(script(en, extended), [s[0] for s in timeline(extended)[1:]] + [duration])
    ):
        count = round((end - start) * 30)
        srt += (
            f"{i + 1}\n{stamp(start)} --> {stamp(end)}\n{a} {b}\n"
            + (desc + "\n" if desc else "")
            + "\n"
        )
        engine = k.startswith("e") and k[1:].isdigit()
        bg = base_for(k)

        for j, f in footage(lang, k, count, preview):
            p = j / count
            ix = int(start * 30) + j
            t = j / 30
            shift = round(84 * max(0, 1 - t * 6) ** 3)
            if k == "intro":
                im = cover(f, 1920, 1080, 0.065 * p)
                im[610:] = np.uint8(im[610:] * np.linspace(1, 0.08, 470, dtype="f")[:, None, None])
                logo(im, 730, 58)
                txt(im, 1430, 64, loc("VORSCHAU 0.9.8", "PREVIEW 0.9.8"), 39, 408, lime, "consolab")
                title(im, 112 - shift, 727, a, 157, 1500, white)
                title(im, 112 - shift, 878, b, 166, 1510, lime)
                txt(im, 116, 656, desc, 49, 1500, white, "arialbd")
            elif k == "end":
                im = cover(driver, 1920, 1080, 0.04 * p)
                title(im, 921 - shift, 270, a, 195, 790, white)
                title(im, 921 - shift, 450, b, 212, 850, lime)
                txt(im, 933, 701, desc, 53, 880, white, "arialbd")
                meter(im, 940, 867, levels[ix])
                if j >= count - 10:
                    im = cv.convertScaleAbs(im, alpha=(count - j) / 10)
            elif engine:
                im = np.full((1080, 1920, 3), black, np.uint8)
                im[:, 840:] = cover(f, 1080, 1080, 0.12 * p)
                cv.fillConvexPoly(im, np.int32([[830, 0], [984, 0], [830, 1080]]), black)
                cv.line(im, (984, 0), (829, 1080), lime, 6)
                logo(im, 87, 70)
                num = int(k[1]) + 1
                txt(
                    im,
                    96,
                    258,
                    loc("MOTOR", "ENGINE") + f"  0{num} / 07",
                    45,
                    720,
                    lime,
                    "consolab",
                )
                title(im, 92 - shift, 354, a, 170, 736, white)
                title(im, 92 - shift, 526, b, 182, 740, lime)
                meter(im, 98, 847, levels[ix])
                for q in range(7):
                    cv.rectangle(
                        im,
                        (97 + q * 93, 973),
                        (178 + q * 93, 981),
                        lime if q < num else (62, 64, 62),
                        -1,
                    )
            else:
                im = bg.copy()
                logo(im, 93, 76)
                tag = (
                    "LIVE"
                    if k in ("gps", "auto", "obd", "logs")
                    else (
                        "SPRINT CHALLENGE"
                        if k in ("lights", "race", "analysis", "board", "target")
                        else (
                            "SIMULATOR"
                            if k in ("drive", "trips", "manual", "sensors")
                            else loc("WERKSTATT", "WORKSHOP")
                        )
                    )
                )
                if k in ("units", "gears", "audio"):
                    tag = "SETUP"
                if k == "export":
                    tag = "LIVE"
                if k == "dyno":
                    tag = loc("MOTORTEST", "ENGINE TEST")
                txt(im, 101, 235, tag, 42, 780, lime, "consolab")
                title(im, 98 - shift, 315, a, 141, 900, white)
                title(im, 98 - shift, 470, b, 151, 920, lime)
                words = desc.split()
                lines = [""]
                for word in words:
                    if len(lines[-1]) + len(word) > (
                        max(21, len(desc) // 2 + 3) if len(desc) > 31 else 33
                    ):
                        lines.append("")
                    lines[-1] = (lines[-1] + " " + word).lstrip()
                for q, s in enumerate(lines):
                    txt(im, 108, 690 + q * 63, s, 49, 900, white, "arialbd")
                meter(im, 109, 941, levels[ix])
                if k == "gps":
                    txt(
                        im,
                        799,
                        928,
                        loc("GPS simuliert", "Simulated GPS"),
                        27,
                        257,
                        white,
                        "arialbd",
                    )
                if k == "auto":
                    panel(im, f, 1440, 282, round(790 + 32 * p), 0, 412)
                    txt(
                        im,
                        1050,
                        778,
                        loc("Vor der Fahrt einrichten.", "Set up before driving."),
                        36,
                        817,
                        lime,
                        "arialbd",
                    )
                elif k == "synthesis":
                    im[115:965, 1020:1870] = cover(f, 850, 850, 0.09 * p)
                elif k == "trips":
                    panel(im, f, 1440, 265, round(835 + 55 * p), 0, 1080)
                elif k in ("gps", "workshop", "mix"):
                    panel(im, f, 1470, round(25 - (190 if k=="mix" else 45) * p), round(680 + 35 * p), 0, 1920)
                elif k == "logs":
                    panel(im, f, 1470, round(25 - 42 * p), round(625 + 39 * p))

                elif k in ("analysis", "board", "obd"):
                    w = round(720 + 34 * p)
                    y = {
                        "analysis": 19,
                        "board": 22,
                        "obd": -127,
                    }[k]
                    panel(im, f, 1472, y - round(33 * p), w, 66, 1850)
                else:
                    w = round(611 + 18 * p)
                    panel(im, f, 1470, round(33 - 15 * p), w)
            if not preview:
                if prev is not None and j < 6 and not engine and k != "race":
                    x = int(2220 * (j + 1) / 6)
                    poly = np.int32([[x, 0], [1920, 0], [1920, 1080], [x - 300, 1080]])
                    mask = np.zeros((1080, 1920), np.uint8)
                    cv.fillConvexPoly(mask, poly, 255)
                    cv.copyTo(prev, mask, im)
                    cv.line(im, (x, 0), (x - 300, 1080), lime, 16)
                proc.stdin.write(im)
            else:
                sheet.append(cv.resize(im, (400, 225), interpolation=cv.INTER_AREA))
        prev = im
        print(lang, start, k, flush=True)
    if preview:
        while len(sheet) % 3:
            sheet.append(sheet[0] * 0)
        cv.imwrite(
            str(raw / (lang + str(duration) + ".jpg")),
            cv.vconcat([cv.hconcat(sheet[i : i + 3]) for i in range(0, len(sheet), 3)]),
        )
    else:
        proc.stdin.close()
        assert proc.wait() == 0
        sub = raw / (name + "." + lang + ".srt")
        sub.write_text(srt.rstrip() + "\n", encoding="utf8")
        for asset in (sub, raw / (name + ".mp4")):
            shutil.copy2(asset, asset.name)


if __name__ == "__main__":
    for en in (0, 1):
        if ("en" if en else "de") in sys.argv or not {"de", "en"} & set(sys.argv):
            render(en, "preview" in sys.argv, "extended" in sys.argv)
