"""Promotional video: the recorded scenes (PromoVideo.kt), the voice-over and the captions -> one 1920x1080 film.

python3 tools/promo/make.py WORKDIR OUT.mp4     WORKDIR holds s1.wav ... s9.wav and rec/s2.mp4 ... rec/s7.mp4 + .tsv
Texts: script.py. Needs ffmpeg, pillow, numpy, fonttools and brotli.
"""
import subprocess, sys, wave
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from fontTools.ttLib import TTFont
from script import LINES

work, out = Path(sys.argv[1]), sys.argv[2]
root = Path(__file__).resolve().parents[2]
W, H, FPS, SRC = 1920, 1080, 30, (2560, 1440)
FRAME, SIGNAL, WHITE, MUTED = "#1e2328", "#f9a825", "#ffffff", "#aab2b8"
WIN = (160, 24, 1600, 900)          # the app in the picture: x, y, w, h
FADE, LEAD = 8, 8                   # frames: cross-fade, silence before a sentence

def font(size, bold=True):
    """IBM Plex Sans of the manual, unpacked from woff2 for pillow."""
    name = f"ibm-plex-sans-latin-{600 if bold else 400}-normal"; ttf = work / f"{name}.ttf"
    if not ttf.exists():
        t = TTFont(root / "tools/manual/fonts" / f"{name}.woff2"); t.flavor = None; t.save(ttf)
    return ImageFont.truetype(str(ttf), size)

def ease(t): t = min(1, max(0, t)); return t * t * (3 - 2 * t)

def logo(d, x, y, s):
    k = s / 30
    d.rectangle([x + k, y + k, x + 29 * k, y + 29 * k], outline=SIGNAL, width=max(2, round(2 * k)))
    d.polygon([(x + a * k, y + b * k) for a, b in [(17, 5), (9, 17), (15, 17), (13, 25), (21, 13), (15, 13)]], fill=SIGNAL)

def wrap(text, f, width):
    lines, cur = [], ""
    for w in text.split():
        t = (cur + " " + w).strip()
        if f.getlength(t) > width and cur: lines.append(cur); cur = w
        else: cur = t
    return lines + [cur]

def seconds(i):
    w = wave.open(str(work / f"{i}.wav")); return w.getnframes() / w.getframerate()

def sheet(name, w):
    im = Image.open(root / "docs/img" / name).convert("RGB"); return im.resize((w, round(im.height * w / im.width)), Image.LANCZOS)

def base(): return Image.new("RGB", (W, H), FRAME)

def app_scene(i, caption, n):
    """The recording, its camera and finger; the last picture stays when the sentence is longer."""
    ev = [l.split("\t") for l in (work / "rec" / f"{i}.tsv").read_text().splitlines()]
    cams = [(0, .5, .5, 1.0)] + [(int(e[0]), *map(float, e[2:])) for e in ev if e[1] == "camera"]
    fing = [(int(e[0]), float(e[2]), float(e[3])) for e in ev if e[1] == "finger"]
    press = [int(e[0]) for e in ev if e[1] == "press"]
    p = subprocess.Popen(["ffmpeg", "-loglevel", "error", "-i", str(work / "rec" / f"{i}.mp4"), "-f", "rawvideo", "-pix_fmt", "rgb24", "-"], stdout=subprocess.PIPE)
    size, last = SRC[0] * SRC[1] * 3, None
    f = font(40)
    bg = base(); d = ImageDraw.Draw(bg); d.rectangle([WIN[0] - 2, WIN[1] - 2, WIN[0] + WIN[2] + 1, WIN[1] + WIN[3] + 1], outline="#4a5258", width=2)
    lines = wrap(caption, f, 1700); y = 924 + (H - 924 - len(lines) * 52) // 2
    for l in lines: d.text((W / 2, y), l, font=f, fill=WHITE, anchor="ma"); y += 52
    for k in range(n):
        raw = p.stdout.read(size)
        if len(raw) == size: last = np.frombuffer(raw, np.uint8).reshape(SRC[1], SRC[0], 3)
        # camera: glide of 24 frames from wherever it is to the newest target
        c = cams[0][1:]
        for a, *to in cams:
            if k >= a: g = 1 if a == 0 else ease((k - a) / 24); c = tuple(u + (v - u) * g for u, v in zip(c, to))
        cw, ch = SRC[0] / c[2], SRC[1] / c[2]
        x0 = min(max(c[0] * SRC[0] - cw / 2, 0), SRC[0] - cw); y0 = min(max(c[1] * SRC[1] - ch / 2, 0), SRC[1] - ch)
        im = Image.fromarray(last).resize((WIN[2], WIN[3]), Image.BICUBIC, box=(x0, y0, x0 + cw, y0 + ch), reducing_gap=None)
        if fing and k >= fing[0][0]:
            pos = (.6, .8)
            for a, *to in fing:
                if k >= a: g = ease((k - a) / 14); pos = tuple(u + (v - u) * g for u, v in zip(pos, to))
            fx, fy = (pos[0] * SRC[0] - x0) * WIN[2] / cw, (pos[1] * SRC[1] - y0) * WIN[3] / ch
            since = min([k - q for q in press if k >= q] or [99])
            ov = Image.new("RGBA", (160, 160)); od = ImageDraw.Draw(ov); r = 17 if since < 5 else 22
            if since < 14: q = 22 + since * 3; od.ellipse([80 - q, 80 - q, 80 + q, 80 + q], outline=(249, 168, 37, 230 - since * 15), width=5)
            od.ellipse([80 - r, 80 - r, 80 + r, 80 + r], fill=(249, 168, 37, 150), outline=(31, 36, 40, 255), width=3)
            im.paste(ov, (round(fx) - 80, round(fy) - 80), ov)
        fr = bg.copy(); fr.paste(im, WIN[:2]); yield fr
    p.stdout.close(); p.kill(); p.wait()

def intro(n):
    a = sheet("s2_eendraadschema.jpg", 1000)
    for k in range(n):
        fr = base(); d = ImageDraw.Draw(fr)
        fr.paste(a, (860 + round(240 * (1 - ease(k / 22))) , round(190 - k * .25)))
        logo(d, 110, 120, 84)
        d.text((220, 134), "Simple ElektroCAD", font=font(44), fill=WHITE)
        for j, l in enumerate(["Keuring", "van je", "installatie?"]): d.text((110, 330 + j * 104), l, font=font(96), fill=WHITE)
        if k > 62:
            y = 700 + round(24 * (1 - ease((k - 62) / 12)))
            d.rectangle([110, y, 118, y + 124], fill=SIGNAL)
            d.text((146, y), "Dan heb je een", font=font(46, False), fill=WHITE); d.text((146, y + 60), "eendraadschema nodig.", font=font(46), fill=WHITE)
        yield fr

def sheets(caption, n):
    names = ["s1_titelblad", "s2_eendraadschema", "s3_situatieschema", "s8_kabelplan", "s4_bordaanzicht", "s6_stuklijst"]
    pics = [sheet(x + ".jpg", 580) for x in names]
    for k in range(n):
        fr = base(); d = ImageDraw.Draw(fr)
        for j, im in enumerate(pics):
            t = ease((k - j * 6) / 14)
            if t > 0: fr.paste(im, (60 + (j % 3) * 610, round(60 + (j // 3) * 440 + 300 * (1 - t) * (1 if j < 3 else 1.5))))
        d.rectangle([0, 924, W, H], fill=FRAME); d.text((W / 2, 976), caption, font=font(40), fill=WHITE, anchor="ma")
        yield fr

def outro(n):
    for k in range(n):
        fr = base(); d = ImageDraw.Draw(fr); up = round(30 * (1 - ease(k / 14)))
        logo(d, W / 2 - 90, 170 + up, 180)
        d.text((W / 2, 400 + up), "Simple ElektroCAD", font=font(104), fill=WHITE, anchor="ma")
        d.text((W / 2, 550 + up), "Gratis voor Android en Windows", font=font(52, False), fill=WHITE, anchor="ma")
        if k > 20:
            t = "simple-ecad.hvac-service.be"; f = font(56); w = f.getlength(t) / 2 + 48
            d.rectangle([W / 2 - w, 690, W / 2 + w, 800], fill=SIGNAL); d.text((W / 2, 745), t, font=f, fill=FRAME, anchor="mm")
        d.text((W / 2, 880), "AI-functies met een PRO-abonnement. De keuring zelf gebeurt door een erkend organisme.", font=font(26, False), fill=MUTED, anchor="ma")
        yield fr

plan, start = [], 0
for i, caption, _ in LINES:
    n = round((seconds(i) + .55) * FPS) + LEAD
    rec = work / "rec" / f"{i}.mp4"
    if rec.exists():
        r = float(subprocess.check_output(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", str(rec)])); n = max(n, round(r * FPS))
        gen = app_scene(i, caption, n)
    elif i == "s1": n += 6; gen = intro(n)
    elif i == "s8": gen = sheets(caption, n)
    else: n += 75; gen = outro(n)
    plan.append((i, start, n, gen)); start += n - FADE
total = start + FADE

# voice: every sentence at the same loudness, a little after its scene begins
args, flt = [], []
for j, (i, s, n, _) in enumerate(plan):
    ms = round((s + LEAD) / FPS * 1000); args += ["-i", str(work / f"{i}.wav")]
    flt.append(f"[{j}]aresample=48000,highpass=f=70,loudnorm=I=-16:TP=-2:LRA=7,aresample=48000,adelay={ms}:all=1[a{j}]")
flt.append("".join(f"[a{j}]" for j in range(len(plan))) + f"amix={len(plan)}:normalize=0,apad,atrim=0:{total / FPS:.3f}[a]")
subprocess.check_call(["ffmpeg", "-y", "-loglevel", "error", *args, "-filter_complex", ";".join(flt), "-map", "[a]", str(work / "voice.wav")])

enc = subprocess.Popen(["ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-", "-i", str(work / "voice.wav"),
                        "-c:v", "libx264", "-preset", "medium", "-crf", "18", "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", out], stdin=subprocess.PIPE)
tail = []
for i, s, n, gen in plan:
    new = []
    for k, fr in enumerate(gen):
        if k < len(tail): fr = Image.blend(tail[k], fr, (k + 1) / (FADE + 1))
        if k >= n - FADE and i != plan[-1][0]: new.append(fr)
        else: enc.stdin.write(fr.tobytes())
    tail = new; print(i, f"{s / FPS:.1f}s", n, flush=True)
enc.stdin.close(); assert enc.wait() == 0
print("total", round(total / FPS, 1))
