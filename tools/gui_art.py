"""Grafika okien (GUI) kalendarzy: tła w stylu "inventory", ikony dni, plakietki, czcionka z glifami tła.
Używane przez generate_pack.py"""
import os, json, math, random
from PIL import Image, ImageDraw

W = 176
def clamp(v): return max(0, min(255, int(v)))
def new(w, h): return Image.new("RGBA", (w, h), (0, 0, 0, 0))
def lerp(a, b, t): return tuple(clamp(a[i] + (b[i]-a[i])*t) for i in range(3))
def A(c, a=255): return tuple(c)[:3] + (a,)

# ---------------------------------------------------------------- czcionki pikselowe
F4 = {"A": ["0110", "1001", "1111", "1001", "1001"], "B": ["1110", "1001", "1110", "1001", "1110"],
      "D": ["1110", "1001", "1001", "1001", "1110"], "E": ["1111", "1000", "1110", "1000", "1111"],
      "I": ["1110", "0100", "0100", "0100", "1110"], "K": ["1001", "1010", "1100", "1010", "1001"],
      "L": ["1000", "1000", "1000", "1000", "1111"], "N": ["1001", "1101", "1011", "1001", "1001"],
      "O": ["0110", "1001", "1001", "1001", "0110"], "P": ["1110", "1001", "1110", "1000", "1000"],
      "R": ["1110", "1001", "1110", "1010", "1001"], "T": ["1111", "0110", "0110", "0110", "0110"],
      "V": ["1001", "1001", "1001", "0110", "0110"], "W": ["10001", "10001", "10101", "11011", "10001"],
      "Y": ["1001", "1001", "0110", "0110", "0110"], "Z": ["1111", "0001", "0110", "1000", "1111"],
      " ": ["0000"]*5}
F3 = {"0": "111101101101111", "1": "010110010010111", "2": "111001111100111", "3": "111001111001111",
      "4": "101101111001001", "5": "111100111001111", "6": "111100111101111", "7": "111001010010010",
      "8": "111101111101111", "9": "111101111001111"}

def text4(d, s, x, y, k, col, shadow=None):
    for ox, oy, c in ([(k, k, shadow)] if shadow else []) + [(0, 0, col)]:
        cx = x
        for ch in s:
            g = F4[ch]
            for j, row in enumerate(g):
                for i, b in enumerate(row):
                    if b == "1": d.rectangle((cx+ox+i*k, y+oy+j*k, cx+ox+i*k+k-1, y+oy+j*k+k-1), fill=c)
            cx += (len(g[0])+1)*k
def tw4(s, k): return sum((len(F4[ch][0])+1)*k for ch in s) - k
def text3(d, s, x, y, k, col):
    cx = x
    for ch in s:
        for i, b in enumerate(F3[ch]):
            if b == "1": d.rectangle((cx+(i % 3)*k, y+(i//3)*k, cx+(i % 3)*k+k-1, y+(i//3)*k+k-1), fill=col)
        cx += 4*k
def tw3(s, k): return len(s)*4*k - k

# ---------------------------------------------------------------- narzędzia rysunkowe
def supers(im, x, y, w, h, fn, k=8):
    big = Image.new("RGBA", (w*k, h*k), (0, 0, 0, 0)); fn(ImageDraw.Draw(big), k)
    sm = big.resize((w, h), Image.BOX); px = sm.load()
    for i in range(w):
        for j in range(h):
            r, g, b, a = px[i, j]; px[i, j] = (r, g, b, 255) if a > 110 else (0, 0, 0, 0)
    im.alpha_composite(sm, (x, y))

def wood(im, x, y, w, h, base, dark, seed=1):
    r = random.Random(seed); px = im.load()
    for i in range(x, x+w):
        st = ((i*7+seed) % 5 == 0)
        for j in range(y, y+h):
            c = dark if st else base; n = r.randint(-6, 6)
            px[i, j] = (clamp(c[0]+n), clamp(c[1]+n), clamp(c[2]+n), 255)

def bevel(d, x, y, w, h, hi, lo):
    d.line((x, y, x+w-1, y), fill=A(hi)); d.line((x, y, x, y+h-1), fill=A(hi))
    d.line((x, y+h-1, x+w-1, y+h-1), fill=A(lo)); d.line((x+w-1, y, x+w-1, y+h-1), fill=A(lo))

PAL = {
 "small": dict(wood=(188, 140, 92), wood_d=(150, 104, 66), wood_l=(228, 184, 128), pt=(34, 70, 78), pb=(22, 46, 58),
               cell=(44, 98, 104), cell_d=(18, 44, 52), cell_l=(96, 168, 164), trim=(250, 214, 110), accent=(60, 176, 120), text=(255, 236, 170), plaque=(150, 40, 48)),
 "large": dict(wood=(114, 72, 50), wood_d=(80, 48, 34), wood_l=(168, 116, 76), pt=(52, 30, 58), pb=(30, 20, 44),
               cell=(70, 44, 92), cell_d=(22, 14, 34), cell_l=(128, 92, 160), trim=(255, 210, 88), accent=(214, 54, 66), text=(255, 230, 150), plaque=(150, 30, 44)),
 "huge": dict(wood=(94, 56, 42), wood_d=(60, 34, 26), wood_l=(156, 100, 66), pt=(26, 34, 84), pb=(14, 18, 52),
              cell=(44, 56, 128), cell_d=(10, 14, 40), cell_l=(110, 130, 214), trim=(255, 220, 100), accent=(226, 62, 76), text=(255, 232, 150), plaque=(140, 28, 52)),
}

def panel(im, x, y, w, h, p, seed=0, snow=True):
    d = ImageDraw.Draw(im); r = random.Random(seed)
    for j in range(h): d.line((x, y+j, x+w-1, y+j), fill=A(lerp(p["pt"], p["pb"], j/max(1, h-1))))
    bevel(d, x, y, w, h, p["cell_d"], p["cell_l"])
    if snow:
        for _ in range(w*h//90):
            sx, sy = r.randint(x+1, x+w-2), r.randint(y+1, y+h-2); d.point((sx, sy), fill=(255, 255, 255, 255) if r.random() < .5 else (190, 210, 240, 255))

def cell(im, x, y, p, glow=False, wood_btn=False):
    """komórka 18x18; (x,y) = lewy górny róg komórki (slot-1)"""
    d = ImageDraw.Draw(im)
    if wood_btn:
        d.rectangle((x, y, x+17, y+17), fill=A(p["wood_d"])); d.rectangle((x+1, y+1, x+16, y+16), fill=A(p["wood"]))
        bevel(d, x+1, y+1, 16, 16, p["wood_l"], p["wood_d"]); d.rectangle((x+3, y+3, x+14, y+14), fill=A(lerp(p["wood"], p["wood_d"], .5)))
        return
    d.rectangle((x, y, x+17, y+17), fill=A(p["cell_d"])); d.rectangle((x+1, y+1, x+16, y+16), fill=A(p["cell"]))
    d.line((x+1, y+16, x+16, y+16), fill=A(p["cell_l"])); d.line((x+16, y+1, x+16, y+16), fill=A(p["cell_l"]))
    d.line((x+1, y+1, x+15, y+1), fill=A(lerp(p["cell"], p["cell_d"], .6)))
    if glow: d.rectangle((x+1, y+1, x+16, y+16), outline=A(p["trim"]))

def garland(im, x0, x1, y, amp, period, seed=3):
    d = ImageDraw.Draw(im); pts = []
    for x in range(x0, x1):
        yy = y + int(round(amp*math.sin((x-x0)/period*2*math.pi))); pts.append((x, yy))
        d.point((x, yy), fill=(30, 120, 70, 255)); d.point((x, yy+1), fill=(18, 84, 52, 255)); d.point((x, yy-1), fill=(60, 170, 100, 255))
    cols = [(255, 80, 80), (255, 214, 80), (90, 206, 255), (130, 236, 120)]
    for i, (x, yy) in enumerate(pts[3::8]):
        c = cols[i % 4]; d.rectangle((x, yy+2, x+1, yy+3), fill=A(c))
        for dx, dy in ((-1, 2), (2, 2), (0, 4), (1, 4)): d.point((x+dx, yy+dy), fill=A(lerp(c, (20, 20, 40), .55)))

def star(im, cx, cy, r, col=(255, 214, 90), dark=(190, 120, 20)):
    sz = int(r*2+3)
    def f(d, k):
        c = sz*k/2
        pts = [(c+(r*k if i % 2 == 0 else r*k*.45)*math.cos(math.radians(-90+i*36)), c+(r*k if i % 2 == 0 else r*k*.45)*math.sin(math.radians(-90+i*36))) for i in range(10)]
        d.polygon(pts, fill=A(dark))
        inner = [(c+(r*.78*k if i % 2 == 0 else r*k*.35)*math.cos(math.radians(-90+i*36)), c+(r*.78*k if i % 2 == 0 else r*k*.35)*math.sin(math.radians(-90+i*36))) for i in range(10)]
        d.polygon(inner, fill=A(col))
    supers(im, int(cx-sz/2), int(cy-sz/2), sz, sz, f)

def gift(im, x, y, w, h, body, ribbon, seed=0):
    d = ImageDraw.Draw(im); dark = lerp(body, (0, 0, 0), .35); lt = lerp(body, (255, 255, 255), .3)
    d.rectangle((x, y+3, x+w-1, y+h-1), fill=A(body)); d.line((x, y+3, x+w-1, y+3), fill=A(lt)); d.line((x, y+h-1, x+w-1, y+h-1), fill=A(dark)); d.line((x+w-1, y+3, x+w-1, y+h-1), fill=A(dark))
    d.rectangle((x-1, y, x+w, y+3), fill=A(lt)); d.rectangle((x-1, y+3, x+w, y+3), fill=A(dark))
    rx = x + w//2 - 1
    d.rectangle((rx, y, rx+2, y+h-1), fill=A(ribbon)); d.rectangle((x-1, y+h//2+1, x+w, y+h//2+3), fill=A(ribbon))
    d.rectangle((rx-3, y-3, rx-1, y-1), fill=A(ribbon)); d.rectangle((rx+3, y-3, rx+5, y-1), fill=A(ribbon)); d.rectangle((rx, y-2, rx+2, y), fill=A(lerp(ribbon, (0, 0, 0), .25)))

def candle(im, x, y, h, wax=(214, 46, 60)):
    d = ImageDraw.Draw(im); d.rectangle((x, y, x+4, y+h), fill=A(wax)); d.rectangle((x, y, x+1, y+h), fill=A(lerp(wax, (255, 255, 255), .25)))
    d.rectangle((x+4, y, x+4, y+h), fill=A(lerp(wax, (0, 0, 0), .35))); d.rectangle((x-1, y+h, x+5, y+h+1), fill=A((255, 214, 90)))
    def fl(dd, k):
        dd.polygon([(2.5*k, 0), (4.2*k, 3.4*k), (2.5*k, 6.8*k), (.8*k, 3.4*k)], fill=(255, 140, 30, 255)); dd.polygon([(2.5*k, 2.2*k), (3.5*k, 4*k), (2.5*k, 5.8*k), (1.5*k, 4*k)], fill=(255, 226, 110, 255))
    supers(im, x, y-8, 5, 7, fl)

def tree(im, cx, base, h, w, seed=0, star_r=7):
    r = random.Random(seed)
    def f(d, k):
        ox = w*k/2
        for t in range(4):
            top = (h*t*.24); bot = h*(.28+t*.24)
            hw = w*(.32+t*.22)/2
            col = [(30, 130, 78), (24, 112, 68), (20, 98, 60), (16, 84, 52)][t]
            d.polygon([(ox, top*k), (ox+hw*k, bot*k), (ox-hw*k, bot*k)], fill=A(col))
            d.line([(ox-hw*k, bot*k), (ox+hw*k, bot*k)], fill=A((12, 60, 40)), width=int(k*.8))
    trunk_h = 5 if h < 40 else 14; trunk_w = 2 if h < 40 else 4
    wid, hei = int(w)+2, int(h)+trunk_h
    layer = new(wid, hei); supers(layer, 0, 0, wid, hei, f)
    d = ImageDraw.Draw(layer); d.rectangle((wid//2-trunk_w, hei-trunk_h, wid//2+trunk_w-1, hei-1), fill=A((90, 54, 36)))
    cols = [(240, 60, 70), (255, 210, 80), (90, 190, 255), (240, 130, 220)]
    for _ in range(int(h*w/130)):
        ox, oy = r.randint(6, wid-7), r.randint(int(h*.3), hei-18)
        if layer.getpixel((ox, oy))[3]: d.ellipse((ox-1, oy-1, ox+1, oy+1), fill=A(r.choice(cols)))
    im.alpha_composite(layer, (int(cx-wid/2), int(base-hei)))
    star(im, cx, base-hei+2, star_r)

def snow_strip(im, y, w=None, seed=1, h=12):
    r = random.Random(seed); d = ImageDraw.Draw(im); w = w or im.width
    for x in range(w):
        top = y + int(2*math.sin(x/7.0) + r.randint(-1, 1))
        for j in range(top, y+h): d.point((x, j), fill=A(lerp((246, 250, 255), (206, 224, 248), (j-top)/max(1, h))))

def plaque(im, cx, y, w, h, label, scale, p, tier):
    d = ImageDraw.Draw(im); x = cx - w//2
    d.rectangle((x, y, x+w-1, y+h-1), fill=A(p["trim"])); d.rectangle((x+1, y+1, x+w-2, y+h-2), fill=A(p["plaque"]))
    for j in range(h-4): d.line((x+2, y+2+j, x+w-3, y+2+j), fill=A(lerp(lerp(p["plaque"], (255, 255, 255), .12), lerp(p["plaque"], (0, 0, 0), .25), j/max(1, h-5))))
    tx = cx - tw4(label, scale)//2; ty = y + (h - 5*scale)//2
    text4(d, label, tx, ty, scale, A(p["text"]), A((60, 10, 20)))
    d.point((x, y), fill=(0, 0, 0, 0)); d.point((x+w-1, y), fill=(0, 0, 0, 0)); d.point((x, y+h-1), fill=(0, 0, 0, 0)); d.point((x+w-1, y+h-1), fill=(0, 0, 0, 0))

# ---------------------------------------------------------------- kontener
def container(R, tier, seed):
    p = PAL[tier]; H = 114 + 18*R; im = new(W, H); wood(im, 0, 0, W, H, p["wood"], p["wood_d"], seed)
    d = ImageDraw.Draw(im); bevel(d, 0, 0, W, H, p["wood_l"], p["wood_d"]); bevel(d, 1, 1, W-2, H-2, lerp(p["wood_l"], p["wood"], .5), lerp(p["wood_d"], (0, 0, 0), .3))
    # złota listwa
    d.rectangle((3, 17+18*R+1+1, 3, 17+18*R+1+1), fill=A(p["trim"]))
    top_h = 18*R + 3
    panel(im, 6, 16, 164, top_h, p, seed)
    inv_y = 32 + 18*R
    panel(im, 6, inv_y-3, 164, 81, p, seed+1, snow=False)
    for r_ in range(3):
        for c_ in range(9): cell(im, 7+18*c_, inv_y-1+18*r_, dict(p, cell=lerp(p["cell"], p["pb"], .55)))
    for c_ in range(9): cell(im, 7+18*c_, inv_y+57, dict(p, cell=lerp(p["cell"], p["pb"], .55)))
    garland(im, 8, 168, 18*R+24, 2, 40, seed)
    return im, p

def slot_xy(c, r): return 8+18*c, 18+18*r

def finish_tile(im, adv_col=True):
    if adv_col and im.getpixel((im.width-1, 0))[3] == 0:
        im.putpixel((im.width-1, 0), (0, 0, 0, 1))
    return im

# ---------------------------------------------------------------- tła kalendarza
def cottage(im, x, y):
    d = ImageDraw.Draw(im)
    d.rectangle((x, y+12, x+27, y+25), fill=A((120, 78, 52))); d.rectangle((x, y+12, x+27, y+13), fill=A((150, 100, 66)))
    for j in range(0, 14, 4): d.line((x, y+14+j, x+27, y+14+j), fill=A((96, 60, 40)))
    d.polygon([(x-3, y+13), (x+13, y), (x+30, y+13)], fill=A((176, 50, 58)), outline=A((100, 24, 34)))
    d.polygon([(x-1, y+12), (x+13, y+2), (x+28, y+12), (x+25, y+12), (x+13, y+5), (x+2, y+12)], fill=A((246, 250, 255)))
    d.rectangle((x+20, y+1, x+23, y+7), fill=A((110, 70, 58))); d.rectangle((x+20, y, x+23, y), fill=A((246, 250, 255)))
    d.rectangle((x+11, y+17, x+16, y+25), fill=A((70, 40, 30))); d.point((x+15, y+21), fill=A((255, 214, 90)))
    d.rectangle((x+3, y+16, x+8, y+21), fill=A((255, 214, 100)), outline=A((90, 56, 30))); d.line((x+5, y+16, x+5, y+21), fill=A((90, 56, 30)))
    d.rectangle((x+19, y+16, x+24, y+21), fill=A((255, 214, 100)), outline=A((90, 56, 30)))

def bg_small():
    im, p = container(5, "small", 11); d = ImageDraw.Draw(im)
    plaque(im, 88, 2, 90, 14, "ADWENT", 2, p, "small")
    star(im, 22, 9, 5); star(im, 154, 9, 5)
    for r_ in range(3):
        for c_ in range(8): cell(im, 7+18*c_, 17+18*r_, p, glow=True)
        cell(im, 7+18*8, 17+18*r_, p, wood_btn=True)
    # zimowa scenka w dolnych dwóch rzędach (y 72..106)
    d.rectangle((7, 71, 168, 106), fill=A(lerp(p["pt"], (12, 30, 56), .6)))
    r = random.Random(7)
    for _ in range(26):
        sx, sy = r.randint(9, 166), r.randint(73, 90); d.point((sx, sy), fill=(255, 255, 255, 255) if r.random() < .6 else (190, 220, 255, 255))
    d.ellipse((146, 75, 156, 85), fill=A((250, 244, 210))); d.ellipse((149, 75, 158, 84), fill=A(lerp(p["pt"], (12, 30, 56), .6)))
    for x in range(7, 169):
        top = 96 + int(3*math.sin(x/11.0) + 2*math.sin(x/5.0))
        for j in range(top, 107): d.point((x, j), fill=A(lerp((246, 250, 255), (200, 220, 246), (j-top)/12)))
    tree(im, 24, 102, 26, 18, 1, 3); tree(im, 46, 101, 20, 14, 2, 2)
    tree(im, 128, 101, 20, 14, 3, 2); tree(im, 148, 102, 26, 18, 4, 3)
    cottage(im, 74, 74)
    for cx_ in (64, 108): candle(im, cx_, 94, 5, (214, 46, 60))
    star(im, 88, 78, 0.5) if False else None
    return finish_tile(im)

def bg_large():
    im, p = container(6, "large", 21); d = ImageDraw.Draw(im)
    plaque(im, 88, 3, 150, 12, "KALENDARZ ADWENTOWY", 1, p, "large")
    star(im, 10, 9, 5); star(im, 166, 9, 5)
    for br in range(3):
        for c_ in range(8):
            cell(im, 7+18*c_, 17+36*br, p, glow=False)
            sx, sy = slot_xy(c_, 2*br+1)
            d.rectangle((sx-1, sy-1, sx+16, sy+16), fill=A(lerp(p["pt"], p["pb"], .5)))
            d.line((sx-1, sy-1, sx+16, sy-1), fill=A(p["trim"]))
        cell(im, 7+18*8, 17+36*br, p, wood_btn=True)
        sx, sy = slot_xy(8, 2*br+1)
        if br == 0: candle(im, sx+5, sy+4, 8)
        elif br == 1: star(im, sx+8, sy+9, 6)
        else: gift(im, sx+3, sy+6, 10, 9, (214, 54, 66), (255, 214, 90))
    return finish_tile(im)

def bg_huge_center():
    cont, p = container(6, "huge", 31); d = ImageDraw.Draw(cont)
    plaque(cont, 88, 3, 70, 12, "ADWENT", 1, p, "huge")
    star(cont, 10, 9, 5); star(cont, 166, 9, 5)
    for br in range(3):
        for c_ in range(8):
            cell(cont, 7+18*c_, 17+36*br, p, glow=True)
            sx, sy = slot_xy(c_, 2*br+1)
            d.rectangle((sx-1, sy-1, sx+16, sy+16), fill=A(lerp(p["pt"], p["pb"], .5))); d.line((sx-1, sy-1, sx+16, sy-1), fill=A(p["trim"]))
        cell(cont, 7+18*8, 17+36*br, p, wood_btn=True)
        sx, sy = slot_xy(8, 2*br+1)
        if br == 0: candle(cont, sx+5, sy+4, 8)
        elif br == 1: star(cont, sx+8, sy+9, 6)
        else: gift(cont, sx+3, sy+6, 10, 9, (150, 70, 220), (255, 214, 90))
    tile = new(W, 256); tile.alpha_composite(cont, (0, 24))
    td = ImageDraw.Draw(tile)
    # duży szyld nad oknem
    sign = new(124, 26); sd = ImageDraw.Draw(sign)
    sd.rectangle((0, 0, 123, 25), fill=A(p["trim"])); sd.rectangle((2, 2, 121, 23), fill=A((92, 34, 40)))
    for j in range(20): sd.line((3, 3+j, 120, 3+j), fill=A(lerp((140, 40, 50), (80, 26, 36), j/20)))
    text4(sd, "KALENDARZ", 62-tw4("KALENDARZ", 2)//2, 2, 2, A(p["text"]), A((50, 8, 16)))
    text4(sd, "ADWENTOWY", 62-tw4("ADWENTOWY", 2)//2, 13, 2, A((255, 255, 255)), A((50, 8, 16)))
    tile.alpha_composite(sign, (26, 0))
    star(tile, 22, 14, 4); star(tile, 154, 14, 4)
    candle(tile, 6, 12, 14); candle(tile, 165, 12, 14); candle(tile, 14, 16, 10, (240, 230, 200)); candle(tile, 157, 16, 10, (240, 230, 200))
    snow_strip(tile, 244, W, 5, 12)
    return finish_tile(tile)

def bg_huge_side(flip, seed):
    t = new(96, 256); r = random.Random(seed)
    tree(t, 48, 232, 168, 86, seed)
    cols = [((150, 70, 220), (255, 214, 90)), ((214, 54, 66), (60, 200, 110)), ((60, 130, 230), (255, 214, 90)), ((250, 160, 40), (214, 54, 66))]
    if flip: cols.reverse()
    gift(t, 52, 200, 34, 30, *cols[0]); gift(t, 14, 210, 26, 20, *cols[1]); gift(t, 60, 178, 20, 17, *cols[2]); gift(t, 4, 196, 14, 13, *cols[3])
    snow_strip(t, 230, 96, seed, 26)
    for _ in range(30):
        x, y = r.randint(0, 95), r.randint(30, 250)
        if t.getpixel((x, y))[3] == 0: ImageDraw.Draw(t).point((x, y), fill=(255, 255, 255, 255))
    if flip: t = t.transpose(Image.FLIP_LEFT_RIGHT)
    return finish_tile(t)

# ---------------------------------------------------------------- tło okna nagrody
def bg_claim(tier):
    seed = {"small": 41, "large": 42, "huge": 43}[tier]
    im, p = container(3, tier, seed); d = ImageDraw.Draw(im)
    plaque(im, 88, 2, 90, 14, "PREZENT", 2, p, tier)
    star(im, 22, 9, 5); star(im, 154, 9, 5)
    for c_ in range(1, 8): cell(im, 7+18*c_, 17, p, glow=(tier != "small"))
    # scena z prezentami w środkowym rzędzie
    d.rectangle((9, 36, 167, 52), fill=A(lerp(p["pt"], p["pb"], .6)))
    gcols = [((214, 54, 66), (255, 214, 90)), ((60, 170, 110), (255, 90, 90)), ((150, 70, 220), (255, 214, 90)), ((60, 130, 230), (255, 214, 90))]
    xs = [20, 46, 70, 104, 130, 150] if tier != "small" else [30, 74, 118, 146]
    for i, gx in enumerate(xs): gift(im, gx, 41+(i % 2)*2, 12 if i % 2 == 0 else 10, 10 if i % 2 == 0 else 8, *gcols[i % 4])
    star(im, 88, 44, 6)
    for c_ in (0, 8): cell(im, 7+18*c_, 17+36, p, wood_btn=True)
    cell(im, 7+18*4, 17+36, p, glow=True)
    return finish_tile(im)

# ---------------------------------------------------------------- ikony przedmiotów
def num_overlay(im, n, corner="br"):
    d = ImageDraw.Draw(im); s = str(n); w = tw3(s, 1); x = 16 - w - 0; y = 10
    for ox, oy in ((-1, 0), (1, 0), (0, -1), (0, 1), (1, 1), (-1, -1), (1, -1), (-1, 1)): text3(d, s, x+ox, y+oy, 1, (20, 10, 10, 255))
    text3(d, s, x, y, 1, (255, 255, 255, 255))

def gray(im):
    px = im.load()
    for i in range(im.width):
        for j in range(im.height):
            r, g, b, a = px[i, j]
            if a: l = int(.3*r+.59*g+.11*b); px[i, j] = (l, l, int(l*1.05), a)
    return im

GIFT_COLS = [((214, 54, 66), (255, 214, 90)), ((46, 160, 100), (255, 90, 90)), ((140, 70, 214), (255, 214, 90)), ((236, 170, 40), (214, 54, 66))]
def gift_icon(day, state):
    im = new(16, 16); body, rib = GIFT_COLS[day % 4]; d = ImageDraw.Draw(im)
    if state == "claimed":
        d.rectangle((2, 7, 13, 14), fill=A(lerp(body, (0, 0, 0), .25)), outline=A(lerp(body, (0, 0, 0), .5)))
        d.rectangle((3, 8, 12, 10), fill=A((255, 226, 120)))                      # blask w środku
        d.rectangle((7, 7, 8, 14), fill=A(rib))
        d.polygon([(2, 5), (11, 1), (14, 3), (5, 7)], fill=A(lerp(body, (255, 255, 255), .2)), outline=A(lerp(body, (0, 0, 0), .4)))   # odchylone wieko
        d.line((4, 5, 12, 2), fill=A(rib))
    else:
        gift(im, 3, 4, 10, 10, body, rib)
        if state == "avail":
            for p_ in ((1, 2), (14, 1), (13, 7), (2, 9)): d.point(p_, fill=(255, 255, 220, 255)); 
            for p_ in ((1, 1), (1, 3), (0, 2), (2, 2), (14, 0), (14, 2), (13, 1), (15, 1)): d.point(p_, fill=(255, 240, 150, 255))
        if state == "locked":
            d.rectangle((5, 6, 10, 11), fill=A((70, 74, 90)), outline=A((24, 26, 36))); d.arc((5, 1, 10, 8), 180, 360, fill=A((200, 204, 214)), width=1)
            d.rectangle((7, 8, 8, 9), fill=A((255, 214, 90)))
        if state == "missed": gray(im)
    num_overlay(im, day)
    return im

BADGE = {"avail": ((250, 196, 60), (150, 96, 10), (70, 36, 0)), "claimed": ((60, 184, 96), (20, 100, 50), (255, 255, 255)),
         "locked": ((196, 52, 64), (96, 20, 32), (255, 220, 220)), "missed": ((116, 116, 128), (62, 62, 74), (214, 214, 224))}
def badge_icon(day, state):
    im = new(16, 16); d = ImageDraw.Draw(im); fill, edge, txt = BADGE[state]
    d.rectangle((0, 1, 15, 14), fill=A(edge)); d.rectangle((1, 2, 14, 13), fill=A(fill))
    d.line((1, 2, 14, 2), fill=A(lerp(fill, (255, 255, 255), .35)))
    for p_ in ((0, 1), (15, 1), (0, 14), (15, 14)): im.putpixel(p_, (0, 0, 0, 0))
    s = str(day); w = tw3(s, 2); text3(d, s, (16-w)//2, 3, 2, A(txt))
    if state == "claimed": d.point((13, 3), fill=(255, 255, 255, 255)); d.point((14, 2), fill=(255, 255, 255, 255)); d.point((12, 4), fill=(255, 255, 255, 255))
    if state == "locked": d.rectangle((1, 12, 2, 13), fill=A((255, 214, 90)))
    return im

def ui_icon(name):
    im = new(16, 16); d = ImageDraw.Draw(im)
    if name == "close":
        d.rectangle((1, 1, 14, 14), fill=A((170, 30, 44)), outline=A((90, 10, 22))); 
        for i in range(4, 12): d.point((i, i), fill=(255, 255, 255, 255)); d.point((15-i, i), fill=(255, 255, 255, 255)); d.point((i+1, i), fill=(255, 220, 220, 255)); d.point((14-i, i), fill=(255, 220, 220, 255))
    elif name == "back":
        d.rectangle((1, 1, 14, 14), fill=A((40, 120, 170)), outline=A((16, 60, 100)))
        d.polygon([(4, 8), (9, 3), (9, 6), (12, 6), (12, 10), (9, 10), (9, 13)], fill=(255, 255, 255, 255))
    elif name.startswith("claim_"):
        st = name.split("_")[1]; col = {"avail": ((60, 190, 110), (20, 110, 60)), "claimed": ((60, 150, 90), (20, 80, 50)), "locked": ((190, 60, 70), (100, 20, 34)), "missed": ((120, 120, 132), (64, 64, 76))}[st]
        d.rectangle((0, 2, 15, 13), fill=A(col[1])); d.rectangle((1, 3, 14, 12), fill=A(col[0])); d.line((1, 3, 14, 3), fill=A(lerp(col[0], (255, 255, 255), .4)))
        if st == "avail":
            gift(im, 5, 5, 6, 6, (214, 54, 66), (255, 214, 90))
            for p_ in ((1, 1), (14, 1), (1, 13), (14, 13)): d.point(p_, fill=(255, 240, 150, 255))
        elif st == "claimed":
            for p_ in [(4, 8), (5, 9), (6, 10), (7, 9), (8, 8), (9, 7), (10, 6), (11, 5)]: d.point(p_, fill=(255, 255, 255, 255)); d.point((p_[0], p_[1]+1), fill=(255, 255, 255, 255))
        elif st == "locked":
            d.rectangle((5, 7, 10, 12), fill=A((230, 230, 240)), outline=A((60, 60, 70))); d.arc((5, 3, 10, 9), 180, 360, fill=A((230, 230, 240)), width=1); d.rectangle((7, 9, 8, 10), fill=A((100, 30, 40)))
        else:
            for i in range(5, 11): d.point((i, i+1), fill=(230, 230, 240, 255)); d.point((15-i, i+1), fill=(230, 230, 240, 255))
    return im

# ---------------------------------------------------------------- zapis wszystkiego do paczki
def build(PACK, MOD_ITEM_PARENT="minecraft:item/generated"):
    NS = f"{PACK}/assets/adwent"
    tex_font = f"{NS}/textures/font"; tex_ui = f"{NS}/textures/item/ui"; mod_ui = f"{NS}/models/item/ui"; itm_ui = f"{NS}/items/ui"; fnt = f"{NS}/font"
    for d_ in (tex_font, tex_ui, mod_ui, itm_ui, fnt): os.makedirs(d_, exist_ok=True)
    tiles = {"gui_small": bg_small(), "gui_large": bg_large(), "gui_huge_c": bg_huge_center(), "gui_huge_l": bg_huge_side(False, 5), "gui_huge_r": bg_huge_side(True, 8),
             "claim_small": bg_claim("small"), "claim_large": bg_claim("large"), "claim_huge": bg_claim("huge")}
    for n, im in tiles.items(): im.save(f"{tex_font}/{n}.png")
    prov = [{"type": "space", "advances": {**{chr(0xE100+i): -(1 << i) for i in range(10)}, **{chr(0xE200+i): (1 << i) for i in range(10)}}}]
    chars = {"gui_small": (0xE000, 13), "gui_large": (0xE001, 13), "gui_huge_l": (0xE002, 37), "gui_huge_c": (0xE003, 37), "gui_huge_r": (0xE004, 37),
             "claim_small": (0xE010, 13), "claim_large": (0xE011, 13), "claim_huge": (0xE012, 13)}
    for n, (cp, asc) in chars.items():
        prov.append({"type": "bitmap", "file": f"adwent:font/{n}.png", "ascent": asc, "height": tiles[n].height, "chars": [chr(cp)]})
    json.dump({"providers": prov}, open(f"{fnt}/gui.json", "w"))
    names = []
    for day in range(1, 25):
        for st in ("avail", "claimed", "locked", "missed"):
            gift_icon(day, st).save(f"{tex_ui}/gift_{st}_{day}.png"); names.append(f"gift_{st}_{day}")
            badge_icon(day, st).save(f"{tex_ui}/badge_{st}_{day}.png"); names.append(f"badge_{st}_{day}")
    for n in ("close", "back", "claim_avail", "claim_claimed", "claim_locked", "claim_missed"):
        ui_icon(n).save(f"{tex_ui}/{n}.png"); names.append(n)
    for n in names:
        json.dump({"parent": MOD_ITEM_PARENT, "textures": {"layer0": f"adwent:item/ui/{n}"}}, open(f"{mod_ui}/{n}.json", "w"))
        json.dump({"model": {"type": "minecraft:model", "model": f"adwent:item/ui/{n}"}}, open(f"{itm_ui}/{n}.json", "w"))
    return tiles
