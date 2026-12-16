#!/usr/bin/env python3
"""Generuje paczkę zasobów (tekstury + modele 3D) dla pluginu AdwentCalendars.
Uruchom: python3 tools/generate_pack.py   (wymaga: pip install pillow)
Wynik: resourcepack/ (źródła) oraz src/main/resources/AdwentPack.zip + output/AdwentPack.zip"""
import os, json, random, zipfile, shutil, math
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PACK = os.path.join(ROOT, "resourcepack")
if os.path.isdir(PACK): shutil.rmtree(PACK)
TEX = f"{PACK}/assets/adwent/textures/item"
MOD = f"{PACK}/assets/adwent/models/item"
ITM = f"{PACK}/assets/adwent/items"
for d in (TEX, MOD, ITM): os.makedirs(d)

def clamp(v): return max(0, min(255, int(v)))
def jit(c, n): return (clamp(c[0]+n), clamp(c[1]+n), clamp(c[2]+n), 255)
def save(im, name): im.save(f"{TEX}/{name}.png")

def finish(im):
    """twarde krawędzie alfa (cutout)"""
    px = im.load()
    for x in range(im.width):
        for y in range(im.height):
            r, g, b, a = px[x, y]
            px[x, y] = (r, g, b, 255) if a > 120 else (0, 0, 0, 0)
    return im

def supersample(size, fn, k=8):
    big = Image.new("RGBA", (size*k, size*k), (0, 0, 0, 0))
    fn(ImageDraw.Draw(big), size*k)
    return finish(big.resize((size, size), Image.BOX))

# ---------------- tekstury materiałów ----------------
def wood(base, dark, seed):
    r = random.Random(seed); im = Image.new("RGBA", (16, 16)); px = im.load()
    for x in range(16):
        for y in range(16):
            c = dark if x % 5 == 0 else base
            px[x, y] = jit(c, r.randint(-9, 9) + (6 if y % 7 == 0 else 0))
    return im

def roof():
    r = random.Random(5); im = Image.new("RGBA", (16, 16)); px = im.load()
    for y in range(16):
        off = ((y//4) % 2)*4
        for x in range(16):
            c = (112, 70, 44)
            if y % 4 == 3 or (x+off) % 8 == 0: c = (66, 40, 28)
            elif y % 4 == 0: c = (136, 90, 58)
            px[x, y] = jit(c, r.randint(-7, 7))
    return im

def candle(base, hi):
    r = random.Random(9); im = Image.new("RGBA", (16, 16)); px = im.load()
    drips = [r.randint(2, 7) for _ in range(16)]
    for x in range(16):
        for y in range(16):
            c = hi if y < drips[x] else base
            if x in (0, 15): c = tuple(int(v*.8) for v in base)
            px[x, y] = jit(c, r.randint(-6, 6))
    return im

def bush():
    r = random.Random(3); im = Image.new("RGBA", (16, 16), (40, 150, 95, 255)); d = ImageDraw.Draw(im)
    for _ in range(14):
        x, y = r.randint(0, 15), r.randint(0, 15)
        d.ellipse((x-2, y-2, x+2, y+2), fill=r.choice([(26, 115, 75, 255), (72, 190, 118, 255)]))
    return im

def snow_tex():
    r = random.Random(11); im = Image.new("RGBA", (16, 16)); px = im.load()
    for x in range(16):
        for y in range(16):
            c = (214, 230, 250) if r.random() < .16 else (244, 249, 255)
            px[x, y] = jit(c, r.randint(-4, 3))
    return im

def solid(c, hi=True):
    im = Image.new("RGBA", (16, 16), c + (255,)); d = ImageDraw.Draw(im)
    d.rectangle((0, 0, 15, 15), outline=tuple(int(v*.7) for v in c)+(255,))
    if hi: d.rectangle((3, 3, 5, 5), fill=tuple(min(255, int(v*1.4)+40) for v in c)+(255,))
    return im

def star_tex():
    def f(d, s):
        cx, cy, ro, ri = s/2, s*0.54, s*0.47, s*0.2
        pts = [(cx+(ro if i % 2 == 0 else ri)*math.cos(math.radians(-90+i*36)),
                cy+(ro if i % 2 == 0 else ri)*math.sin(math.radians(-90+i*36))) for i in range(10)]
        d.polygon(pts, fill=(110, 10, 30, 255))
        for i in range(10):
            d.polygon([(cx, cy), pts[i], pts[(i+1) % 10]],
                      fill=(232, 52, 66, 255) if i % 2 == 0 else (178, 24, 48, 255))
        d.polygon(pts, outline=(100, 8, 28, 255), width=int(s*0.025))
    return supersample(32, f)

def flame_tex():
    def f(d, s):
        def poly(sc, col):
            pts = [(.5, .04), (.69, .35), (.78, .63), (.70, .86), (.5, .96), (.30, .86), (.22, .63), (.31, .35)]
            d.polygon([(s*(.5+(x-.5)*sc), s*(.58+(y-.58)*sc)) for x, y in pts], fill=col)
        poly(1.0, (255, 130, 20, 255)); poly(.62, (255, 215, 70, 255))
    return supersample(16, f)

# ---------------- cyfry 3x5 ----------------
FONT = {"0": "111101101101111", "1": "010110010010111", "2": "111001111100111", "3": "111001111001111",
        "4": "101101111001001", "5": "111100111001111", "6": "111100111101111", "7": "111001010010010",
        "8": "111101111101111", "9": "111101111001111", "?": "111001011000010"}

def text(d, s, x, y, k, col):
    cx = x
    for ch in s:
        bits = FONT[ch]
        for i, b in enumerate(bits):
            if b == "1":
                px, py = cx+(i % 3)*k, y+(i//3)*k
                d.rectangle((px, py, px+k-1, py+k-1), fill=col)
        cx += 4*k

def tw(s, k): return len(s)*4*k - k

def door_frame(d, base, hi, lo, bw=2):
    d.rectangle((0, 0, 31, 31), fill=base)
    d.rectangle((0, 0, 31, bw-1), fill=hi); d.rectangle((0, 0, bw-1, 31), fill=hi)
    d.rectangle((0, 32-bw, 31, 31), fill=lo); d.rectangle((32-bw, 0, 31, 31), fill=lo)

def door_closed(day):
    im = Image.new("RGBA", (32, 32)); d = ImageDraw.Draw(im); r = random.Random(day)
    for y in range(32):                                   # pionowy gradient
        t = y/31; d.line((0, y, 31, y), fill=(int(216-34*t), int(44-18*t), int(60-20*t), 255))
    px = im.load()
    for x in range(2, 30):
        for y in range(2, 30):
            if r.random() < .10: px[x, y] = jit(px[x, y], r.randint(-9, 7))
    d.rectangle((0, 0, 31, 1), fill=(246, 96, 88, 255)); d.rectangle((0, 0, 1, 31), fill=(246, 96, 88, 255))
    d.rectangle((0, 30, 31, 31), fill=(118, 12, 34, 255)); d.rectangle((30, 0, 31, 31), fill=(118, 12, 34, 255))
    d.rectangle((4, 5, 27, 28), outline=(136, 16, 38, 255))                # wpuszczony panel
    d.line((5, 28, 27, 28), fill=(238, 88, 82, 255)); d.line((27, 6, 27, 28), fill=(238, 88, 82, 255))
    for p in [(2, 2), (29, 2), (2, 29), (29, 29)]: d.point(p, fill=(255, 210, 84, 255))   # złote nity
    for x in range(2, 30):                                                  # czapka śniegu
        h = 1 + (1 if r.random() < .5 else 0) + (1 if x % 7 in (2, 3) else 0)
        for y in range(2, 2+h): d.point((x, y), fill=(246, 250, 255, 255) if y < 1+h else (200, 222, 246, 255))
        d.point((x, 1+h), fill=(196, 218, 244, 255))
    s_ = str(day); k = 4
    x0, y0 = (32-tw(s_, k))//2, 8
    text(d, s_, x0+1, y0+2, k, (132, 12, 32, 255))
    text(d, s_, x0, y0, k, (255, 126, 102, 255))
    return im

def glow_bg(d, im):
    px = im.load()
    for x in range(2, 30):
        for y in range(2, 30):
            dist = math.hypot(x-16, y-16)/16
            t = max(0, 1-dist)
            px[x, y] = (clamp(88+70*t), clamp(10+22*t), clamp(34+28*t), 255)

def key(d, main, dark, light):
    d.ellipse((11, 3, 21, 13), fill=main, outline=dark); d.ellipse((14, 6, 18, 10), fill=(70, 10, 40, 255), outline=dark)
    d.rectangle((14, 13, 17, 27), fill=main, outline=dark)
    d.rectangle((18, 19, 21, 22), fill=main, outline=dark); d.rectangle((18, 24, 20, 27), fill=main, outline=dark)
    d.line((15, 14, 15, 26), fill=light)

def key_purple(d):
    P, D = (150, 64, 205, 255), (78, 22, 130, 255)
    d.polygon([(16, 2), (24, 9), (16, 15), (8, 9)], fill=P, outline=D)
    for p in [(16, 7), (15, 8), (16, 8), (17, 8), (16, 9)]: d.point(p, fill=(255, 176, 40, 255))
    d.rectangle((14, 15, 17, 28), fill=P, outline=D)
    d.rectangle((18, 20, 22, 23), fill=P, outline=D); d.rectangle((18, 25, 21, 28), fill=P, outline=D)

def qblock(d):
    d.rectangle((6, 6, 25, 25), fill=(250, 200, 40, 255), outline=(150, 98, 8, 255))
    d.rectangle((7, 7, 24, 8), fill=(255, 232, 120, 255)); d.rectangle((7, 7, 8, 24), fill=(255, 232, 120, 255))
    for p in [(8, 8), (23, 8), (8, 23), (23, 23)]: d.rectangle((p[0], p[1], p[0]+1, p[1]+1), fill=(180, 120, 10, 255))
    text(d, "?", 11, 9, 3, (166, 106, 8, 255))

def gift(d):
    d.rectangle((7, 14, 25, 27), fill=(205, 30, 52, 255), outline=(110, 10, 30, 255))
    d.rectangle((14, 14, 17, 27), fill=(250, 200, 50, 255)); d.rectangle((7, 19, 25, 21), fill=(250, 200, 50, 255))
    d.ellipse((8, 6, 16, 14), outline=(250, 200, 50, 255), width=2); d.ellipse((16, 6, 24, 14), outline=(250, 200, 50, 255), width=2)

def door_open(day):
    im = Image.new("RGBA", (32, 32)); d = ImageDraw.Draw(im)
    door_frame(d, (60, 8, 28, 255), (122, 84, 40, 255), (70, 44, 24, 255), 2)
    glow_bg(d, im); d = ImageDraw.Draw(im)
    if day % 2 == 0: qblock(d)
    else: gift(d)
    s = str(day); text(d, s, 3, 3, 1, (255, 225, 160, 255))
    return im

# ---------------- generowanie tekstur ----------------
save(wood((166, 112, 70), (120, 78, 48), 1), "wood_light")
save(wood((104, 66, 44), (70, 42, 30), 2), "wood_dark")
save(wood((132, 92, 70), (96, 64, 50), 4), "gable")
save(wood((150, 104, 64), (112, 74, 46), 6), "bark")
save(roof(), "roof")
save(candle((176, 40, 56), (224, 86, 80)), "candle")
save(candle((236, 214, 170), (250, 238, 205)), "candle_cream")
save(flame_tex(), "flame")
save(star_tex(), "star")
save(bush(), "bush"); save(snow_tex(), "snow")
save(solid((205, 30, 62)), "orn_red"); save(solid((242, 172, 32)), "orn_gold")
for n, c in {"light_r": (235, 50, 50), "light_g": (60, 220, 80), "light_b": (60, 170, 255), "light_y": (255, 220, 60)}.items():
    save(solid(c), n)
for day in range(1, 25):
    save(door_closed(day), f"door_closed_{day}")
    save(door_open(day), f"door_open_{day}")

# ---------------- modele ----------------
FACES = ["north", "south", "east", "west", "up", "down"]
FULL_UV = {"star", "flame"}
def box(f, t, tex, rot=None):
    dx, dy, dz = abs(t[0]-f[0]), abs(t[1]-f[1]), abs(t[2]-f[2])
    dims = {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy), "up": (dx, dz), "down": (dx, dz)}
    faces = {}
    for k in FACES:
        if tex in FULL_UV: uv = [0, 0, 16, 16]
        else: uv = [0, 0, round(min(16, dims[k][0]), 3), round(min(16, dims[k][1]), 3)]  # zawsze w zakresie 0-16
        faces[k] = {"texture": "#"+tex, "uv": uv}
    e = {"from": [round(v, 3) for v in f], "to": [round(v, 3) for v in t], "faces": faces}
    if rot: e["rotation"] = {"angle": rot[0], "axis": rot[1], "origin": [round(v, 3) for v in rot[2]]}
    return e

def write_model(name, elements, display=None, extra_tex=()):
    used = {f["texture"][1:] for e in elements for f in e["faces"].values()}
    tex = {u: f"adwent:item/{u}" for u in used}
    tex["particle"] = "adwent:item/wood_dark"
    m = {"textures": tex, "elements": elements}
    if display: m["display"] = display
    with open(f"{MOD}/{name}.json", "w") as fh: json.dump(m, fh)
    with open(f"{ITM}/{name}.json", "w") as fh:
        json.dump({"model": {"type": "minecraft:model", "model": f"adwent:item/{name}"}}, fh)

# drzwiczki (cienka płytka; front = strona północna)
for day in range(1, 25):
    for st in ("closed", "open"):
        els = [{"from": [0, 0, 7.5], "to": [16, 16, 8.5], "faces": {
            "north": {"uv": [0, 0, 16, 16], "texture": "#front"},
            "south": {"uv": [0, 0, 16, 16], "texture": "#back"},
            "east": {"uv": [0, 0, 1, 16], "texture": "#back"}, "west": {"uv": [0, 0, 1, 16], "texture": "#back"},
            "up": {"uv": [0, 0, 16, 1], "texture": "#back"}, "down": {"uv": [0, 0, 16, 1], "texture": "#back"}}}]
        name = f"door_{st}_{day}"
        with open(f"{MOD}/{name}.json", "w") as fh:
            json.dump({"textures": {"front": f"adwent:item/{name}", "back": "adwent:item/wood_dark",
                                    "particle": "adwent:item/wood_dark"}, "elements": els,
                       "display": {"gui": {"scale": [1, 1, 1]}}}, fh)
        with open(f"{ITM}/{name}.json", "w") as fh:
            json.dump({"model": {"type": "minecraft:model", "model": f"adwent:item/{name}"}}, fh)

GUI = {"gui": {"rotation": [18, 168, 0], "translation": [0, -2.5, 0], "scale": [0.36, 0.36, 0.36]},
       "ground": {"scale": [0.2, 0.2, 0.2]}, "head": {"scale": [0.4, 0.4, 0.4]},
       "thirdperson_righthand": {"scale": [0.2, 0.2, 0.2]}, "firstperson_righthand": {"scale": [0.2, 0.2, 0.2]}}

def house(kind):
    E = []
    E.append(box([-9.5, 0, 2.5], [25.5, 1.2, 13.5], "wood_light"))                # podstawa
    E.append(box([-8, 0, 4], [24, 22, 12], "wood_dark"))                          # korpus
    E.append(box([-8.5, 21, 3.4], [24.5, 22.3, 4.6], "wood_light"))               # rama góra
    E.append(box([-8.5, 1.2, 3.4], [-7, 22.3, 4.6], "wood_light"))                # rama bok
    E.append(box([23, 1.2, 3.4], [24.5, 22.3, 4.6], "wood_light"))
    for (y1, y2, x1, x2) in [(22, 23.9, -8, 24), (23.9, 25.8, -3.4, 19.4), (25.8, 27.7, 1.2, 14.8), (27.7, 29.5, 5.8, 10.2)]:
        E.append(box([x1, y1, 4], [x2, y2, 12], "gable"))                         # szczyt (schodki)
    cy = 22 + 7.46/2 + 0.2; L = 19.6
    E.append(box([-1-L/2, cy-1, 3], [-1+L/2, cy+1, 13], "roof", (22.5, "z", [-1, cy, 8])))
    E.append(box([17-L/2, cy-1, 3], [17+L/2, cy+1, 13], "roof", (-22.5, "z", [17, cy, 8])))
    sn = 1.8                                                                       # czapy śniegu na dachu
    E.append(box([-1-sn-7.75, cy+1.0, 2.6], [-1-sn+7.75, cy+2.15, 13.4], "snow", (22.5, "z", [-1, cy, 8])))
    E.append(box([17+sn-7.75, cy+1.0, 2.6], [17+sn+7.75, cy+2.15, 13.4], "snow", (-22.5, "z", [17, cy, 8])))
    E.append(box([-9.5, 1.2, 2.5], [25.5, 1.7, 3.6], "snow"))                       # śnieg na podstawie
    E.append(box([6.5, 28.8, 2], [9.5, 31.8, 14], "bark"))                        # belka kalenicy
    E.append(box([2.0, 22.4, 2.3], [6.8, 27.2, 2.9], "star"))                     # gwiazdy
    E.append(box([9.2, 22.4, 2.3], [14.0, 27.2, 2.9], "star"))
    n = 9 if kind == "small" else (11 if kind == "large" else 15)
    cols = ["light_r", "light_g", "light_b", "light_y"]
    for i in range(n):
        t = (i+.5)/n
        y = 22.4+7.46*t
        E.append(box([-10+18*t-.6, y-.6, 2.4], [-10+18*t+.6, y+.6, 3.6], cols[i % 4]))
        E.append(box([26-18*t-.6, y-.6, 2.4], [26-18*t+.6, y+.6, 3.6], cols[(i+2) % 4]))
    if kind in ("large", "huge"):
        E.append(box([-15, 0, 5.5], [-10.5, 9, 10], "candle")); E.append(box([-14.2, 9, 6.4], [-11.3, 13.4, 9.1], "flame"))
        E.append(box([26, 0, 5.5], [30.5, 7, 10], "candle")); E.append(box([26.8, 7, 6.4], [29.7, 11.2, 9.1], "flame"))
    if kind == "huge":
        E.append(box([-13, 0, 10], [-9.5, 6, 13.5], "candle_cream")); E.append(box([-12.8, 6, 10.9], [-10, 10, 12.9], "flame"))
        E.append(box([-15, 0, -1], [-5, 4.5, 6], "bush")); E.append(box([21, 0, -1], [31, 4.5, 6], "bush"))
        E.append(box([-11.5, 6, 1], [-7.5, 6.7, 3.5], "snow")); E.append(box([24.5, 6, 1], [28.5, 6.7, 3.5], "snow"))
        E.append(box([-12, 4.5, 0.5], [-7, 6, 4], "bush")); E.append(box([24, 4.5, 0.5], [29, 6, 4], "bush"))
        for (x, y, z, t) in [(-13, 3.2, -1.8, "orn_red"), (-9, 2.8, -1.8, "orn_gold"), (-6.5, 4.8, 2, "orn_red"),
                             (22.5, 3.2, -1.8, "orn_gold"), (27, 2.8, -1.8, "orn_red"), (29.5, 4.8, 2, "orn_gold"),
                             (-11, 6.2, 1.5, "orn_gold"), (26, 6.2, 1.5, "orn_red")]:
            E.append(box([x-.9, y-.9, z-.9], [x+.9, y+.9, z+.9], t))
    write_model(f"house_{kind}", E, GUI)

for k in ("small", "large", "huge"): house(k)

import sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gui_art
gui_art.build(PACK)

# pack meta
with open(f"{PACK}/pack.mcmeta", "w") as fh:
    json.dump({"pack": {"pack_format": 46, "description": "§c§lKalendarze Adwentowe §7- paczka dla pluginu AdwentCalendars",
                        "supported_formats": {"min_inclusive": 46, "max_inclusive": 99},
                        "min_format": 46, "max_format": 99}}, fh, ensure_ascii=False)
ic = door_closed(24).resize((64, 64), Image.NEAREST); ic.save(f"{PACK}/pack.png")

def zip_pack(dst):
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    if os.path.exists(dst): os.remove(dst)
    with zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED) as z:
        for base, _, files in sorted(os.walk(PACK)):
            for f in sorted(files):
                full = os.path.join(base, f)
                z.write(full, os.path.relpath(full, PACK).replace(os.sep, "/"))
zip_pack(os.path.join(ROOT, "src/main/resources/AdwentPack.zip"))
zip_pack(os.path.join(ROOT, "output/AdwentPack.zip"))
print("OK: wygenerowano paczkę,", len(os.listdir(TEX)), "tekstur,", len(os.listdir(MOD)), "modeli")
